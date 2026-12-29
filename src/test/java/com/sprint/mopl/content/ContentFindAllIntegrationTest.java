package com.sprint.mopl.content;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.Configuration;
import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import com.jayway.jsonpath.Option;
import com.sprint.mopl.content.application.required.ThumbnailStorage;
import com.sprint.mopl.support.DatabaseCleaner;
import com.sprint.mopl.support.IntegrationTest;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

// GET /api/contents — 요청 → 컨트롤러 → 서비스 → QueryDSL → 실제 PostgreSQL까지 확인
// 등록 API가 ADMIN 전용이라 테스트 데이터는 DB에 직접 넣는다
@IntegrationTest
@AutoConfigureMockMvc
// 조회는 로그인한 사용자면 누구나 가능 — 기본은 일반 사용자(USER)로 요청
@WithMockUser
class ContentFindAllIntegrationTest {

    private static final String LATEST_FIRST = "&sortBy=createdAt&sortDirection=DESCENDING";
    private static final Instant BASE = Instant.parse("2026-12-01T00:00:00Z");

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private DatabaseCleaner databaseCleaner;

    // 다른 콘텐츠 통합 테스트와 같은 스프링 컨텍스트를 재사용하기 위해 동일하게 선언
    @MockitoBean private ThumbnailStorage thumbnailStorage;

    @AfterEach
    void tearDown() {
        databaseCleaner.clean();
    }

    @Test
    @WithAnonymousUser
    @DisplayName("비로그인이면 401 UNAUTHORIZED다")
    void rejectsAnonymous() throws Exception {
        insertContent("인셉션", BASE);

        mockMvc.perform(get("/api/contents?limit=10" + LATEST_FIRST))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.exceptionName").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("콘텐츠가 없으면 빈 목록과 totalCount 0, hasNext false를 응답한다")
    void returnsEmptyPage() throws Exception {
        mockMvc.perform(get("/api/contents?limit=10" + LATEST_FIRST))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isEmpty())
                .andExpect(jsonPath("$.totalCount").value(0))
                .andExpect(jsonPath("$.hasNext").value(false));
    }

    @Test
    @DisplayName("최근에 만든 콘텐츠가 먼저 나온다")
    void returnsLatestFirst() throws Exception {
        insertContent("첫째", BASE.plusSeconds(1));
        insertContent("셋째", BASE.plusSeconds(3));
        insertContent("둘째", BASE.plusSeconds(2));

        mockMvc.perform(get("/api/contents?limit=10" + LATEST_FIRST))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].title", Matchers.contains("셋째", "둘째", "첫째")));
    }

    // 만든 시각이 같으면 DB가 순서를 아무렇게나 정하므로 id로 순서를 고정해야 페이지가 겹치지 않는다
    @Test
    @DisplayName("만든 시각이 같으면 id가 큰 것이 먼저 나온다")
    void breaksTiesById() throws Exception {
        UUID small = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID large = UUID.fromString("00000000-0000-0000-0000-000000000002");
        insertContent(small, "작은 id", BASE);
        insertContent(large, "큰 id", BASE);

        mockMvc.perform(get("/api/contents?limit=10" + LATEST_FIRST))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].title", Matchers.contains("큰 id", "작은 id")));
    }

    @Test
    @DisplayName("limit보다 콘텐츠가 많으면 limit개만 주고 hasNext는 true, totalCount는 전체 개수다")
    void cutsAtLimitAndReportsNext() throws Exception {
        insertContent("첫째", BASE.plusSeconds(1));
        insertContent("둘째", BASE.plusSeconds(2));
        insertContent("셋째", BASE.plusSeconds(3));

        mockMvc.perform(get("/api/contents?limit=2" + LATEST_FIRST))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].title", Matchers.contains("셋째", "둘째")))
                .andExpect(jsonPath("$.hasNext").value(true))
                .andExpect(jsonPath("$.totalCount").value(3));
    }

    @Test
    @DisplayName("콘텐츠가 딱 limit개면 hasNext는 false다")
    void reportsNoNextWhenExactlyLimit() throws Exception {
        insertContent("첫째", BASE.plusSeconds(1));
        insertContent("둘째", BASE.plusSeconds(2));

        mockMvc.perform(get("/api/contents?limit=2" + LATEST_FIRST))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.hasNext").value(false));
    }

    // Content에는 @SQLRestriction이 없어 쿼리에 deleted_at IS NULL 조건이 있어야 통과
    @Test
    @DisplayName("논리 삭제된 콘텐츠는 목록에도 totalCount에도 포함되지 않는다")
    void excludesSoftDeleted() throws Exception {
        insertContent("남은 것", BASE.plusSeconds(1));
        UUID deleted = insertContent("지운 것", BASE.plusSeconds(2));
        jdbcTemplate.update("UPDATE contents SET deleted_at = now() WHERE id = ?", deleted);

        mockMvc.perform(get("/api/contents?limit=10" + LATEST_FIRST))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].title", Matchers.contains("남은 것")))
                .andExpect(jsonPath("$.totalCount").value(1));
    }

    @Test
    @DisplayName("각 항목에 태그와 통계가 들어 있고, 요청한 정렬 정보를 그대로 돌려준다")
    void returnsItemDetailsAndSortInfo() throws Exception {
        UUID id = insertContent("인셉션", BASE);
        jdbcTemplate.update("INSERT INTO tags (content_id, name) VALUES (?, 'SF')", id);
        jdbcTemplate.update("INSERT INTO tags (content_id, name) VALUES (?, '스릴러')", id);
        jdbcTemplate.update(
                "UPDATE contents SET average_rating = 4.5, review_count = 10, watcher_count = 3"
                        + " WHERE id = ?",
                id);

        mockMvc.perform(get("/api/contents?limit=10" + LATEST_FIRST))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(id.toString()))
                .andExpect(jsonPath("$.data[0].type").value("movie"))
                .andExpect(jsonPath("$.data[0].tags", Matchers.containsInAnyOrder("SF", "스릴러")))
                .andExpect(jsonPath("$.data[0].averageRating").value(4.5))
                .andExpect(jsonPath("$.data[0].reviewCount").value(10))
                .andExpect(jsonPath("$.data[0].watcherCount").value(3))
                .andExpect(jsonPath("$.sortBy").value("createdAt"))
                .andExpect(jsonPath("$.sortDirection").value("DESCENDING"));
    }

    @Test
    @DisplayName("limit이 0이면 400이다")
    void rejectsZeroLimit() throws Exception {
        mockMvc.perform(get("/api/contents?limit=0" + LATEST_FIRST))
                .andExpect(status().isBadRequest());
    }

    @Nested
    @DisplayName("필터")
    class Filter {

        @Test
        @DisplayName("typeEqual을 주면 그 종류만 나오고 totalCount도 그 개수다")
        void filtersByType() throws Exception {
            insertContent("영화", "movie", "설명", BASE.plusSeconds(1));
            insertContent("드라마", "tvSeries", "설명", BASE.plusSeconds(2));
            insertContent("축구", "sport", "설명", BASE.plusSeconds(3));

            mockMvc.perform(get("/api/contents?limit=10&typeEqual=tvSeries" + LATEST_FIRST))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[*].title", Matchers.contains("드라마")))
                    .andExpect(jsonPath("$.totalCount").value(1));
        }

        @Test
        @DisplayName("keywordLike는 제목이나 설명 어느 한쪽에만 들어 있어도 찾는다")
        void searchesTitleOrDescription() throws Exception {
            insertContent("해리 포터", "movie", "마법 학교 이야기", BASE.plusSeconds(1));
            insertContent("반지의 제왕", "movie", "해리와는 상관없는 반지", BASE.plusSeconds(2));
            insertContent("인셉션", "movie", "꿈속의 꿈", BASE.plusSeconds(3));

            mockMvc.perform(get("/api/contents?limit=10" + LATEST_FIRST).param("keywordLike", "해리"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[*].title", Matchers.contains("반지의 제왕", "해리 포터")))
                    .andExpect(jsonPath("$.totalCount").value(2));
        }

        @Test
        @DisplayName("keywordLike는 대소문자를 구분하지 않는다")
        void ignoresCase() throws Exception {
            insertContent("Inception", "movie", "설명", BASE.plusSeconds(1));
            insertContent("Interstellar", "movie", "설명", BASE.plusSeconds(2));

            mockMvc.perform(
                            get("/api/contents?limit=10" + LATEST_FIRST)
                                    .param("keywordLike", "iNCEP"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[*].title", Matchers.contains("Inception")));
        }

        @Test
        @DisplayName("keywordLike가 공백뿐이면 필터를 걸지 않는다")
        void ignoresBlankKeyword() throws Exception {
            insertContent("인셉션", "movie", "설명", BASE.plusSeconds(1));
            insertContent("인터스텔라", "movie", "설명", BASE.plusSeconds(2));

            mockMvc.perform(get("/api/contents?limit=10" + LATEST_FIRST).param("keywordLike", "  "))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalCount").value(2));
        }

        @Test
        @DisplayName("tagsIn은 요청한 태그 중 하나라도 가진 콘텐츠를 찾는다")
        void filtersByAnyTag() throws Exception {
            UUID sf = insertContent("SF 영화", "movie", "설명", BASE.plusSeconds(1));
            UUID thriller = insertContent("스릴러 영화", "movie", "설명", BASE.plusSeconds(2));
            UUID comedy = insertContent("코미디 영화", "movie", "설명", BASE.plusSeconds(3));
            addTag(sf, "SF");
            addTag(thriller, "스릴러");
            addTag(comedy, "코미디");

            mockMvc.perform(
                            get("/api/contents?limit=10" + LATEST_FIRST)
                                    .param("tagsIn", "SF", "스릴러"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[*].title", Matchers.contains("스릴러 영화", "SF 영화")))
                    .andExpect(jsonPath("$.totalCount").value(2));
        }

        // 태그 테이블과 조인하는 방식이면 태그 수만큼 행이 불어나 같은 콘텐츠가 여러 번 나온다
        @Test
        @DisplayName("요청한 태그를 여러 개 가진 콘텐츠도 한 번만 나오고 한 개로 센다")
        void doesNotDuplicateContentWithSeveralMatchingTags() throws Exception {
            UUID id = insertContent("인셉션", "movie", "설명", BASE);
            addTag(id, "SF");
            addTag(id, "스릴러");

            mockMvc.perform(
                            get("/api/contents?limit=10" + LATEST_FIRST)
                                    .param("tagsIn", "SF", "스릴러"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.length()").value(1))
                    .andExpect(jsonPath("$.data[0].tags", Matchers.containsInAnyOrder("SF", "스릴러")))
                    .andExpect(jsonPath("$.totalCount").value(1));
        }

        @Test
        @DisplayName("필터를 여러 개 주면 모두 만족하는 것만 나온다")
        void combinesFiltersWithAnd() throws Exception {
            UUID target = insertContent("해리 포터", "movie", "설명", BASE.plusSeconds(1));
            UUID wrongType = insertContent("해리 포터 드라마", "tvSeries", "설명", BASE.plusSeconds(2));
            UUID wrongTag = insertContent("해리 포터 외전", "movie", "설명", BASE.plusSeconds(3));
            UUID wrongKeyword = insertContent("반지의 제왕", "movie", "설명", BASE.plusSeconds(4));
            addTag(target, "판타지");
            addTag(wrongType, "판타지");
            addTag(wrongTag, "코미디");
            addTag(wrongKeyword, "판타지");

            mockMvc.perform(
                            get("/api/contents?limit=10&typeEqual=movie" + LATEST_FIRST)
                                    .param("keywordLike", "해리")
                                    .param("tagsIn", "판타지"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[*].title", Matchers.contains("해리 포터")))
                    .andExpect(jsonPath("$.totalCount").value(1));
        }

        @Test
        @DisplayName("조건에 맞는 것이 없으면 빈 목록과 totalCount 0이다")
        void returnsEmptyWhenNothingMatches() throws Exception {
            insertContent("인셉션", "movie", "설명", BASE);

            mockMvc.perform(
                            get("/api/contents?limit=10" + LATEST_FIRST)
                                    .param("keywordLike", "없는검색어"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data").isEmpty())
                    .andExpect(jsonPath("$.totalCount").value(0))
                    .andExpect(jsonPath("$.hasNext").value(false));
        }

        @Test
        @DisplayName("필터에 맞아도 논리 삭제된 콘텐츠는 나오지 않는다")
        void excludesSoftDeletedEvenWhenMatching() throws Exception {
            UUID deleted = insertContent("해리 포터", "movie", "설명", BASE);
            jdbcTemplate.update("UPDATE contents SET deleted_at = now() WHERE id = ?", deleted);

            mockMvc.perform(
                            get("/api/contents?limit=10&typeEqual=movie" + LATEST_FIRST)
                                    .param("keywordLike", "해리"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data").isEmpty())
                    .andExpect(jsonPath("$.totalCount").value(0));
        }

        // totalCount는 이번 페이지 개수가 아니라 필터에 맞는 전체 개수여야 한다
        @Test
        @DisplayName("필터 결과가 limit보다 많으면 hasNext는 true이고 totalCount는 필터에 맞는 전체 개수다")
        void countsAllMatchesBeyondLimit() throws Exception {
            insertContent("영화1", "movie", "설명", BASE.plusSeconds(1));
            insertContent("영화2", "movie", "설명", BASE.plusSeconds(2));
            insertContent("영화3", "movie", "설명", BASE.plusSeconds(3));
            insertContent("드라마", "tvSeries", "설명", BASE.plusSeconds(4));

            mockMvc.perform(get("/api/contents?limit=2&typeEqual=movie" + LATEST_FIRST))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[*].title", Matchers.contains("영화3", "영화2")))
                    .andExpect(jsonPath("$.hasNext").value(true))
                    .andExpect(jsonPath("$.totalCount").value(3));
        }
    }

    @Nested
    @DisplayName("정렬")
    class Sort {

        @Test
        @DisplayName("createdAt 오름차순이면 오래된 콘텐츠가 먼저 나온다")
        void sortsByCreatedAtAscending() throws Exception {
            insertContent("둘째", BASE.plusSeconds(2));
            insertContent("첫째", BASE.plusSeconds(1));
            insertContent("셋째", BASE.plusSeconds(3));

            mockMvc.perform(get("/api/contents?limit=10&sortBy=createdAt&sortDirection=ASCENDING"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[*].title", Matchers.contains("첫째", "둘째", "셋째")))
                    .andExpect(jsonPath("$.sortDirection").value("ASCENDING"));
        }

        // 만든 순서와 시청자 수 순서를 일부러 반대로 넣어, 최신순으로 나오면 실패하게 한다
        @Test
        @DisplayName("watcherCount 내림차순이면 시청자가 많은 콘텐츠가 먼저 나온다")
        void sortsByWatcherCountDescending() throws Exception {
            insertWithStats("시청자 30", BASE.plusSeconds(1), 30, 0.0);
            insertWithStats("시청자 10", BASE.plusSeconds(2), 10, 0.0);
            insertWithStats("시청자 20", BASE.plusSeconds(3), 20, 0.0);

            mockMvc.perform(
                            get(
                                    "/api/contents?limit=10&sortBy=watcherCount&sortDirection=DESCENDING"))
                    .andExpect(status().isOk())
                    .andExpect(
                            jsonPath(
                                    "$.data[*].title",
                                    Matchers.contains("시청자 30", "시청자 20", "시청자 10")))
                    .andExpect(jsonPath("$.sortBy").value("watcherCount"));
        }

        @Test
        @DisplayName("watcherCount 오름차순이면 시청자가 적은 콘텐츠가 먼저 나온다")
        void sortsByWatcherCountAscending() throws Exception {
            insertWithStats("시청자 30", BASE.plusSeconds(1), 30, 0.0);
            insertWithStats("시청자 10", BASE.plusSeconds(2), 10, 0.0);
            insertWithStats("시청자 20", BASE.plusSeconds(3), 20, 0.0);

            mockMvc.perform(
                            get(
                                    "/api/contents?limit=10&sortBy=watcherCount&sortDirection=ASCENDING"))
                    .andExpect(status().isOk())
                    .andExpect(
                            jsonPath(
                                    "$.data[*].title",
                                    Matchers.contains("시청자 10", "시청자 20", "시청자 30")));
        }

        // 요청·응답의 정렬 이름은 엔티티 필드명(averageRating)이 아니라 명세의 rate다
        @Test
        @DisplayName("rate 내림차순이면 평점이 높은 콘텐츠가 먼저 나오고, 응답 sortBy도 rate다")
        void sortsByRateDescending() throws Exception {
            insertWithStats("평점 4.5", BASE.plusSeconds(1), 0, 4.5);
            insertWithStats("평점 2.0", BASE.plusSeconds(2), 0, 2.0);
            insertWithStats("평점 3.5", BASE.plusSeconds(3), 0, 3.5);

            mockMvc.perform(get("/api/contents?limit=10&sortBy=rate&sortDirection=DESCENDING"))
                    .andExpect(status().isOk())
                    .andExpect(
                            jsonPath(
                                    "$.data[*].title",
                                    Matchers.contains("평점 4.5", "평점 3.5", "평점 2.0")))
                    .andExpect(jsonPath("$.sortBy").value("rate"));
        }

        @Test
        @DisplayName("rate 오름차순이면 평점이 낮은 콘텐츠가 먼저 나온다")
        void sortsByRateAscending() throws Exception {
            insertWithStats("평점 4.5", BASE.plusSeconds(1), 0, 4.5);
            insertWithStats("평점 2.0", BASE.plusSeconds(2), 0, 2.0);
            insertWithStats("평점 3.5", BASE.plusSeconds(3), 0, 3.5);

            mockMvc.perform(get("/api/contents?limit=10&sortBy=rate&sortDirection=ASCENDING"))
                    .andExpect(status().isOk())
                    .andExpect(
                            jsonPath(
                                    "$.data[*].title",
                                    Matchers.contains("평점 2.0", "평점 3.5", "평점 4.5")));
        }

        // 평점·시청자 수는 0으로 같은 콘텐츠가 많아 id로 순서를 고정하지 않으면 페이지가 겹친다
        @Test
        @DisplayName("평점이 같으면 내림차순에서는 id가 큰 것이, 오름차순에서는 id가 작은 것이 먼저다")
        void breaksTiesByIdInSameDirection() throws Exception {
            UUID small = UUID.fromString("00000000-0000-0000-0000-000000000001");
            UUID large = UUID.fromString("00000000-0000-0000-0000-000000000002");
            // 만든 시각 순서를 id 순서와 반대로 넣어, 만든 시각으로 순서가 정해지면 실패하게 한다
            insertContent(small, "작은 id", BASE.plusSeconds(2));
            insertContent(large, "큰 id", BASE.plusSeconds(1));

            mockMvc.perform(get("/api/contents?limit=10&sortBy=rate&sortDirection=DESCENDING"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[*].title", Matchers.contains("큰 id", "작은 id")));
            mockMvc.perform(get("/api/contents?limit=10&sortBy=rate&sortDirection=ASCENDING"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[*].title", Matchers.contains("작은 id", "큰 id")));
        }

        @Test
        @DisplayName("필터와 정렬을 함께 쓰면 걸러진 것만 정렬해서 준다")
        void sortsFilteredContents() throws Exception {
            insertWithStats("영화 평점 3.0", BASE.plusSeconds(1), 0, 3.0);
            insertWithStats("영화 평점 4.0", BASE.plusSeconds(2), 0, 4.0);
            UUID drama = insertWithStats("드라마 평점 5.0", BASE.plusSeconds(3), 0, 5.0);
            jdbcTemplate.update("UPDATE contents SET type = 'tvSeries' WHERE id = ?", drama);

            mockMvc.perform(
                            get(
                                    "/api/contents?limit=10&typeEqual=movie&sortBy=rate&sortDirection=DESCENDING"))
                    .andExpect(status().isOk())
                    .andExpect(
                            jsonPath(
                                    "$.data[*].title",
                                    Matchers.contains("영화 평점 4.0", "영화 평점 3.0")));
        }

        @Test
        @DisplayName("지원하지 않는 sortBy면 400이다")
        void rejectsUnknownSortBy() throws Exception {
            mockMvc.perform(get("/api/contents?limit=10&sortBy=title&sortDirection=DESCENDING"))
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("다음 페이지 위치(nextCursor, nextIdAfter)")
    class NextCursor {

        @Test
        @DisplayName("createdAt 정렬이면 마지막 항목의 만든 시각과 id를 준다")
        void returnsCreatedAtCursor() throws Exception {
            insertContent("첫째", BASE.plusSeconds(1));
            UUID last = insertContent("둘째", BASE.plusSeconds(2));
            insertContent("셋째", BASE.plusSeconds(3));

            mockMvc.perform(get("/api/contents?limit=2" + LATEST_FIRST))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[*].title", Matchers.contains("셋째", "둘째")))
                    .andExpect(jsonPath("$.nextCursor").value(BASE.plusSeconds(2).toString()))
                    .andExpect(jsonPath("$.nextIdAfter").value(last.toString()));
        }

        @Test
        @DisplayName("watcherCount 정렬이면 마지막 항목의 시청자 수와 id를 준다")
        void returnsWatcherCountCursor() throws Exception {
            insertWithStats("시청자 30", BASE.plusSeconds(1), 30, 0.0);
            UUID last = insertWithStats("시청자 20", BASE.plusSeconds(2), 20, 0.0);
            insertWithStats("시청자 10", BASE.plusSeconds(3), 10, 0.0);

            mockMvc.perform(
                            get(
                                    "/api/contents?limit=2&sortBy=watcherCount&sortDirection=DESCENDING"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.nextCursor").value("20"))
                    .andExpect(jsonPath("$.nextIdAfter").value(last.toString()));
        }

        @Test
        @DisplayName("rate 정렬이면 마지막 항목의 평점과 id를 준다")
        void returnsRateCursor() throws Exception {
            insertWithStats("평점 4.5", BASE.plusSeconds(1), 0, 4.5);
            UUID last = insertWithStats("평점 3.5", BASE.plusSeconds(2), 0, 3.5);
            insertWithStats("평점 2.0", BASE.plusSeconds(3), 0, 2.0);

            mockMvc.perform(get("/api/contents?limit=2&sortBy=rate&sortDirection=DESCENDING"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.nextCursor").value("3.5"))
                    .andExpect(jsonPath("$.nextIdAfter").value(last.toString()));
        }

        // doesNotExist()는 값이 null이거나 필드가 아예 없을 때 통과한다
        @Test
        @DisplayName("마지막 페이지면 다음 위치를 주지 않는다")
        void returnsNoCursorOnLastPage() throws Exception {
            insertContent("첫째", BASE.plusSeconds(1));
            insertContent("둘째", BASE.plusSeconds(2));

            mockMvc.perform(get("/api/contents?limit=2" + LATEST_FIRST))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.hasNext").value(false))
                    .andExpect(jsonPath("$.nextCursor").doesNotExist())
                    .andExpect(jsonPath("$.nextIdAfter").doesNotExist());
        }
    }

    // 응답의 nextCursor·nextIdAfter를 다음 요청에 그대로 넣어 마지막 페이지까지 넘겨 본다
    @Nested
    @DisplayName("페이지 넘기기(cursor, idAfter)")
    class Paging {

        private static final UUID ID_1 = UUID.fromString("00000000-0000-0000-0000-000000000001");
        private static final UUID ID_2 = UUID.fromString("00000000-0000-0000-0000-000000000002");
        private static final UUID ID_3 = UUID.fromString("00000000-0000-0000-0000-000000000003");
        private static final UUID ID_4 = UUID.fromString("00000000-0000-0000-0000-000000000004");
        private static final UUID ID_5 = UUID.fromString("00000000-0000-0000-0000-000000000005");

        @Test
        @DisplayName("최신순으로 2개씩 넘기면 모든 콘텐츠가 순서대로 한 번씩 나온다")
        void walksAllPagesByCreatedAtDescending() throws Exception {
            for (int i = 1; i <= 5; i++) {
                insertContent(i + "번", BASE.plusSeconds(i));
            }

            List<List<String>> pages = walk("limit=2&sortBy=createdAt&sortDirection=DESCENDING");

            assertThat(pages)
                    .containsExactly(List.of("5번", "4번"), List.of("3번", "2번"), List.of("1번"));
        }

        @Test
        @DisplayName("오래된 순으로 넘겨도 순서대로 한 번씩 나온다")
        void walksAllPagesByCreatedAtAscending() throws Exception {
            for (int i = 1; i <= 5; i++) {
                insertContent(i + "번", BASE.plusSeconds(i));
            }

            List<List<String>> pages = walk("limit=2&sortBy=createdAt&sortDirection=ASCENDING");

            assertThat(pages)
                    .containsExactly(List.of("1번", "2번"), List.of("3번", "4번"), List.of("5번"));
        }

        // DB는 만든 시각을 마이크로초까지 저장한다 — 커서가 초 단위로 잘리면 같은 초의 항목이 빠지거나 겹친다
        @Test
        @DisplayName("만든 시각이 마이크로초만 달라도 빠지거나 겹치지 않는다")
        void keepsSubSecondPrecisionOfCreatedAt() throws Exception {
            insertContent("1번", BASE.plusNanos(1_000));
            insertContent("2번", BASE.plusNanos(2_000));
            insertContent("3번", BASE.plusNanos(3_000));

            List<List<String>> pages = walk("limit=1&sortBy=createdAt&sortDirection=DESCENDING");

            assertThat(pages).containsExactly(List.of("3번"), List.of("2번"), List.of("1번"));
        }

        @Test
        @DisplayName("만든 시각이 모두 같아도 id 순서로 빠짐없이 넘어간다")
        void walksThroughSameCreatedAt() throws Exception {
            insertContent(ID_1, "id1", BASE);
            insertContent(ID_2, "id2", BASE);
            insertContent(ID_3, "id3", BASE);

            List<List<String>> pages = walk("limit=2&sortBy=createdAt&sortDirection=DESCENDING");

            assertThat(pages).containsExactly(List.of("id3", "id2"), List.of("id1"));
        }

        // 평점이 같은 콘텐츠들 한가운데에서 페이지가 끊기는 경우 — 보조 커서(idAfter)가 없으면 깨진다
        @Test
        @DisplayName("평점 내림차순에서 같은 평점 중간에 페이지가 끊겨도 빠지거나 겹치지 않는다")
        void walksRateDescendingAcrossTies() throws Exception {
            insertWithStats(ID_1, "4.5-id1", 0, 4.5);
            insertWithStats(ID_2, "4.5-id2", 0, 4.5);
            insertWithStats(ID_3, "4.5-id3", 0, 4.5);
            insertWithStats(ID_4, "3.0-id4", 0, 3.0);
            insertWithStats(ID_5, "5.0-id5", 0, 5.0);

            List<List<String>> pages = walk("limit=2&sortBy=rate&sortDirection=DESCENDING");

            assertThat(pages)
                    .containsExactly(
                            List.of("5.0-id5", "4.5-id3"),
                            List.of("4.5-id2", "4.5-id1"),
                            List.of("3.0-id4"));
        }

        @Test
        @DisplayName("평점 오름차순에서도 같은 평점 중간에 페이지가 끊겨도 빠지거나 겹치지 않는다")
        void walksRateAscendingAcrossTies() throws Exception {
            insertWithStats(ID_1, "4.5-id1", 0, 4.5);
            insertWithStats(ID_2, "4.5-id2", 0, 4.5);
            insertWithStats(ID_3, "4.5-id3", 0, 4.5);
            insertWithStats(ID_4, "3.0-id4", 0, 3.0);
            insertWithStats(ID_5, "5.0-id5", 0, 5.0);

            List<List<String>> pages = walk("limit=2&sortBy=rate&sortDirection=ASCENDING");

            assertThat(pages)
                    .containsExactly(
                            List.of("3.0-id4", "4.5-id1"),
                            List.of("4.5-id2", "4.5-id3"),
                            List.of("5.0-id5"));
        }

        // 리뷰가 없는 콘텐츠는 평점이 전부 0.0이라 실제로 가장 흔한 경우
        @Test
        @DisplayName("평점이 전부 0.0이어도 모든 콘텐츠가 한 번씩 나온다")
        void walksWhenAllRatesAreZero() throws Exception {
            insertWithStats(ID_1, "id1", 0, 0.0);
            insertWithStats(ID_2, "id2", 0, 0.0);
            insertWithStats(ID_3, "id3", 0, 0.0);
            insertWithStats(ID_4, "id4", 0, 0.0);
            insertWithStats(ID_5, "id5", 0, 0.0);

            List<List<String>> pages = walk("limit=2&sortBy=rate&sortDirection=DESCENDING");

            assertThat(pages)
                    .containsExactly(List.of("id5", "id4"), List.of("id3", "id2"), List.of("id1"));
        }

        @Test
        @DisplayName("시청자 수 내림차순으로 넘겨도 같은 수 중간에서 빠지거나 겹치지 않는다")
        void walksWatcherCountDescendingAcrossTies() throws Exception {
            insertWithStats(ID_1, "10-id1", 10, 0.0);
            insertWithStats(ID_2, "10-id2", 10, 0.0);
            insertWithStats(ID_3, "10-id3", 10, 0.0);
            insertWithStats(ID_4, "99-id4", 99, 0.0);
            insertWithStats(ID_5, "0-id5", 0, 0.0);

            List<List<String>> pages = walk("limit=2&sortBy=watcherCount&sortDirection=DESCENDING");

            assertThat(pages)
                    .containsExactly(
                            List.of("99-id4", "10-id3"),
                            List.of("10-id2", "10-id1"),
                            List.of("0-id5"));
        }

        @Test
        @DisplayName("시청자 수 오름차순으로도 넘어간다")
        void walksWatcherCountAscending() throws Exception {
            insertWithStats(ID_1, "10-id1", 10, 0.0);
            insertWithStats(ID_2, "10-id2", 10, 0.0);
            insertWithStats(ID_4, "99-id4", 99, 0.0);
            insertWithStats(ID_5, "0-id5", 0, 0.0);

            List<List<String>> pages = walk("limit=3&sortBy=watcherCount&sortDirection=ASCENDING");

            assertThat(pages)
                    .containsExactly(List.of("0-id5", "10-id1", "10-id2"), List.of("99-id4"));
        }

        @Test
        @DisplayName("필터를 건 채로 넘기면 필터에 맞는 것만 이어서 나온다")
        void walksFilteredContents() throws Exception {
            insertContent("영화1", "movie", "설명", BASE.plusSeconds(1));
            insertContent("드라마1", "tvSeries", "설명", BASE.plusSeconds(2));
            insertContent("영화2", "movie", "설명", BASE.plusSeconds(3));
            insertContent("드라마2", "tvSeries", "설명", BASE.plusSeconds(4));
            insertContent("영화3", "movie", "설명", BASE.plusSeconds(5));

            List<List<String>> pages =
                    walk("limit=2&typeEqual=movie&sortBy=createdAt&sortDirection=DESCENDING");

            assertThat(pages).containsExactly(List.of("영화3", "영화2"), List.of("영화1"));
        }

        // totalCount는 조건에 맞는 전체 개수라 몇 페이지를 보든 같아야 한다 — 개수 쿼리에는 커서 조건을 넣지 않는다
        @Test
        @DisplayName("2페이지에서도 totalCount는 전체 개수 그대로다")
        void keepsTotalCountOnLaterPages() throws Exception {
            for (int i = 1; i <= 5; i++) {
                insertContent(i + "번", BASE.plusSeconds(i));
            }
            DocumentContext first =
                    fetch("limit=2&sortBy=createdAt&sortDirection=DESCENDING", null, null);

            DocumentContext second =
                    fetch(
                            "limit=2&sortBy=createdAt&sortDirection=DESCENDING",
                            first.read("$.nextCursor"),
                            first.read("$.nextIdAfter"));

            assertThat(second.<Integer>read("$.totalCount")).isEqualTo(5);
            assertThat(second.<List<String>>read("$.data[*].title")).containsExactly("3번", "2번");
        }

        // 커서는 정렬값(cursor)과 id(idAfter)가 한 쌍이어야 위치를 가리킬 수 있다
        // 한쪽만 온 요청을 조용히 넘기면 같은 첫 페이지가 반복되므로 400으로 알려 준다
        @Test
        @DisplayName("cursor만 있고 idAfter가 없으면 400이다")
        void rejectsCursorWithoutIdAfter() throws Exception {
            insertContent("1번", BASE.plusSeconds(1));

            mockMvc.perform(
                            get("/api/contents?limit=2" + LATEST_FIRST)
                                    .param("cursor", BASE.plusSeconds(2).toString()))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("idAfter만 있고 cursor가 없으면 400이다")
        void rejectsIdAfterWithoutCursor() throws Exception {
            insertContent("1번", BASE.plusSeconds(1));

            mockMvc.perform(
                            get("/api/contents?limit=2" + LATEST_FIRST)
                                    .param("idAfter", ID_1.toString()))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("마지막 항목을 가리키는 커서로 요청하면 빈 목록과 hasNext false를 준다")
        void returnsEmptyAfterLastItem() throws Exception {
            insertContent(ID_1, "하나뿐", BASE);

            mockMvc.perform(
                            get("/api/contents?limit=2" + LATEST_FIRST)
                                    .param("cursor", BASE.toString())
                                    .param("idAfter", ID_1.toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data").isEmpty())
                    .andExpect(jsonPath("$.hasNext").value(false))
                    .andExpect(jsonPath("$.totalCount").value(1));
        }

        @ParameterizedTest(name = "sortBy={0}, cursor={1}")
        // NaN·Infinity는 Double로 바꿀 때 예외가 나지 않아 따로 걸러야 한다
        @CsvSource({
            "createdAt,어제",
            "watcherCount,많이",
            "watcherCount,1.5",
            "watcherCount,NaN",
            "rate,높음",
            "rate,NaN",
            "rate,Infinity",
            "rate,-Infinity"
        })
        @DisplayName("cursor가 정렬 기준에 맞는 형식이 아니면 400이다")
        void rejectsMalformedCursor(String sortBy, String cursor) throws Exception {
            mockMvc.perform(
                            get("/api/contents?limit=2&sortDirection=DESCENDING")
                                    .param("sortBy", sortBy)
                                    .param("cursor", cursor)
                                    .param("idAfter", ID_1.toString()))
                    .andExpect(status().isBadRequest());
        }

        private UUID insertWithStats(
                UUID id, String title, long watcherCount, double averageRating) {
            insertContent(id, title, BASE);
            jdbcTemplate.update(
                    "UPDATE contents SET watcher_count = ?, average_rating = ? WHERE id = ?",
                    watcherCount,
                    averageRating,
                    id);
            return id;
        }

        // 다음 페이지가 없을 때까지 넘기면서 페이지별 제목을 모은다
        private List<List<String>> walk(String query) throws Exception {
            List<List<String>> pages = new ArrayList<>();
            String cursor = null;
            String idAfter = null;
            // 커서가 무시되면 같은 페이지가 끝없이 나오므로 횟수를 제한한다
            for (int i = 0; i < 10; i++) {
                DocumentContext page = fetch(query, cursor, idAfter);
                pages.add(page.read("$.data[*].title"));
                if (!page.<Boolean>read("$.hasNext")) {
                    return pages;
                }
                cursor = page.read("$.nextCursor");
                idAfter = page.read("$.nextIdAfter");
            }
            throw new AssertionError("10페이지를 넘겨도 끝나지 않음 — 커서가 적용되지 않는 것으로 보임: " + pages);
        }

        private DocumentContext fetch(String query, String cursor, String idAfter)
                throws Exception {
            MockHttpServletRequestBuilder request = get("/api/contents?" + query);
            if (cursor != null) {
                request.param("cursor", cursor);
            }
            if (idAfter != null) {
                request.param("idAfter", idAfter);
            }
            String body =
                    mockMvc.perform(request)
                            .andExpect(status().isOk())
                            .andReturn()
                            .getResponse()
                            .getContentAsString(StandardCharsets.UTF_8);
            // 값이 null이거나 필드가 없으면 null로 읽는다
            return JsonPath.using(
                            Configuration.defaultConfiguration()
                                    .addOptions(Option.DEFAULT_PATH_LEAF_TO_NULL))
                    .parse(body);
        }
    }

    private UUID insertWithStats(
            String title, Instant createdAt, long watcherCount, double averageRating) {
        UUID id = insertContent(title, createdAt);
        jdbcTemplate.update(
                "UPDATE contents SET watcher_count = ?, average_rating = ? WHERE id = ?",
                watcherCount,
                averageRating,
                id);
        return id;
    }

    private void addTag(UUID contentId, String name) {
        jdbcTemplate.update("INSERT INTO tags (content_id, name) VALUES (?, ?)", contentId, name);
    }

    private UUID insertContent(String title, String type, String description, Instant createdAt) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO contents (id, type, title, description, thumbnail_url,"
                        + " created_at, updated_at, external_source)"
                        + " VALUES (?, ?, ?, ?, 'https://cdn.example.com/poster.png', ?, ?, 'MANUAL')",
                id,
                type,
                title,
                description,
                Timestamp.from(createdAt),
                Timestamp.from(createdAt));
        return id;
    }

    private UUID insertContent(String title, Instant createdAt) {
        return insertContent(UUID.randomUUID(), title, createdAt);
    }

    private UUID insertContent(UUID id, String title, Instant createdAt) {
        jdbcTemplate.update(
                "INSERT INTO contents (id, type, title, description, thumbnail_url,"
                        + " created_at, updated_at, external_source)"
                        + " VALUES (?, 'movie', ?, '꿈속의 꿈', 'https://cdn.example.com/poster.png',"
                        + " ?, ?, 'MANUAL')",
                id,
                title,
                Timestamp.from(createdAt),
                Timestamp.from(createdAt));
        return id;
    }
}
