package com.sprint.mopl.content;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sprint.mopl.content.application.required.ThumbnailStorage;
import com.sprint.mopl.support.DatabaseCleaner;
import com.sprint.mopl.support.IntegrationTest;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

// GET /api/contents — 요청 → 컨트롤러 → 서비스 → QueryDSL → 실제 PostgreSQL까지 확인
// 등록 API가 ADMIN 전용이라 테스트 데이터는 DB에 직접 넣는다
@IntegrationTest
@AutoConfigureMockMvc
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
