package com.sprint.mopl.content;

import static org.assertj.core.api.Assertions.assertThat;

import com.sprint.mopl.content.adapter.web.dto.response.ContentSummary;
import com.sprint.mopl.content.application.provided.ContentUseCase;
import com.sprint.mopl.content.application.required.ThumbnailStorage;
import com.sprint.mopl.global.type.ContentType;
import com.sprint.mopl.support.DatabaseCleaner;
import com.sprint.mopl.support.IntegrationTest;
import jakarta.persistence.EntityManagerFactory;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

// 다른 도메인(플레이리스트·리뷰·시청)이 부르는 콘텐츠 조회 — 실제 PostgreSQL로 확인
// 다른 도메인처럼 트랜잭션 밖에서 호출한다 (테스트에 @Transactional을 붙이지 않음)
@IntegrationTest
class ContentPortIntegrationTest {

    @Autowired private ContentUseCase contentUseCase;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private DatabaseCleaner databaseCleaner;
    @Autowired private EntityManagerFactory entityManagerFactory;

    // 다른 콘텐츠 통합 테스트와 같은 스프링 컨텍스트를 재사용하기 위해 동일하게 선언
    @MockitoBean private ThumbnailStorage thumbnailStorage;

    @AfterEach
    void tearDown() {
        databaseCleaner.clean();
    }

    @Nested
    @DisplayName("existsById — 콘텐츠 존재 확인")
    class ExistsById {

        @Test
        @DisplayName("있는 콘텐츠면 true다")
        void returnsTrueForExistingContent() {
            UUID id = insertContent("인셉션");

            assertThat(contentUseCase.existsById(id)).isTrue();
        }

        @Test
        @DisplayName("없는 ID면 false다")
        void returnsFalseForUnknownId() {
            assertThat(contentUseCase.existsById(UUID.randomUUID())).isFalse();
        }

        // Content에는 @SQLRestriction이 없어 기본 existsById는 삭제된 행도 있다고 답한다
        @Test
        @DisplayName("논리 삭제된 콘텐츠는 없는 것으로 보고 false다")
        void returnsFalseForSoftDeletedContent() {
            UUID id = insertContent("인셉션");
            softDelete(id);

            assertThat(contentUseCase.existsById(id)).isFalse();
        }
    }

    @Nested
    @DisplayName("getSummariesByIds — ID별 요약 일괄 조회")
    class GetSummariesByIds {

        @Test
        @DisplayName("요청한 ID의 요약을 ID로 찾을 수 있게 돌려준다")
        void returnsSummariesKeyedById() {
            UUID inception = insertContent("인셉션");
            UUID interstellar = insertContent("인터스텔라");
            insertContent("요청하지 않은 콘텐츠");

            Map<UUID, ContentSummary> result =
                    contentUseCase.getSummariesByIds(List.of(inception, interstellar));

            assertThat(result).containsOnlyKeys(inception, interstellar);
            assertThat(result.get(inception).title()).isEqualTo("인셉션");
            assertThat(result.get(interstellar).title()).isEqualTo("인터스텔라");
        }

        // 태그는 지연 로딩이라, 서비스가 트랜잭션 안에서 미리 꺼내 담지 않으면 여기서 읽을 때 예외가 난다
        @Test
        @DisplayName("요약에는 태그와 평점·리뷰 수가 들어 있고, 트랜잭션 밖에서도 읽을 수 있다")
        void returnsTagsAndStatisticsReadableOutsideTransaction() {
            UUID id = insertContent("인셉션");
            jdbcTemplate.update("INSERT INTO tags (content_id, name) VALUES (?, 'SF')", id);
            jdbcTemplate.update("INSERT INTO tags (content_id, name) VALUES (?, '스릴러')", id);
            jdbcTemplate.update(
                    "UPDATE contents SET average_rating = 4.5, review_count = 10 WHERE id = ?", id);

            ContentSummary summary = contentUseCase.getSummariesByIds(List.of(id)).get(id);

            assertThat(summary.id()).isEqualTo(id);
            assertThat(summary.type()).isEqualTo(ContentType.movie);
            assertThat(summary.description()).isEqualTo("꿈속의 꿈");
            assertThat(summary.thumbnailUrl()).isEqualTo("https://cdn.example.com/poster.png");
            assertThat(summary.tags()).containsExactlyInAnyOrder("SF", "스릴러");
            assertThat(summary.averageRating()).isEqualTo(4.5);
            assertThat(summary.reviewCount()).isEqualTo(10);
        }

        @Test
        @DisplayName("논리 삭제된 콘텐츠와 없는 ID는 결과에서 빠진다")
        void excludesSoftDeletedAndUnknown() {
            UUID alive = insertContent("남은 것");
            UUID deleted = insertContent("지운 것");
            softDelete(deleted);

            Map<UUID, ContentSummary> result =
                    contentUseCase.getSummariesByIds(List.of(alive, deleted, UUID.randomUUID()));

            assertThat(result).containsOnlyKeys(alive);
        }

        @Test
        @DisplayName("같은 ID가 여러 번 와도 한 번만 담긴다")
        void handlesDuplicateIds() {
            UUID id = insertContent("인셉션");

            Map<UUID, ContentSummary> result =
                    contentUseCase.getSummariesByIds(List.of(id, id, id));

            assertThat(result).containsOnlyKeys(id);
        }

        @Test
        @DisplayName("빈 목록이나 null이면 빈 결과다")
        void returnsEmptyForNoIds() {
            assertThat(contentUseCase.getSummariesByIds(List.of())).isEmpty();
            assertThat(contentUseCase.getSummariesByIds(null)).isEmpty();
        }

        // 콘텐츠마다 따로 조회하거나 태그를 하나씩 가져오면(N+1) 쿼리 수가 콘텐츠 수만큼 늘어난다
        @Test
        @DisplayName("콘텐츠 30개를 태그까지 조회해도 쿼리는 2번을 넘지 않는다")
        void loadsManyContentsWithoutNPlusOne() {
            List<UUID> ids = new ArrayList<>();
            for (int i = 0; i < 30; i++) {
                UUID id = insertContent("콘텐츠 " + i);
                jdbcTemplate.update("INSERT INTO tags (content_id, name) VALUES (?, 'SF')", id);
                ids.add(id);
            }
            Statistics statistics =
                    entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
            statistics.setStatisticsEnabled(true);
            statistics.clear();

            Map<UUID, ContentSummary> result;
            try {
                result = contentUseCase.getSummariesByIds(ids);
            } finally {
                statistics.setStatisticsEnabled(false);
            }

            assertThat(result).hasSize(30);
            assertThat(result.values()).allSatisfy(s -> assertThat(s.tags()).containsExactly("SF"));
            assertThat(statistics.getPrepareStatementCount()).isLessThanOrEqualTo(2);
        }
    }

    private void softDelete(UUID id) {
        jdbcTemplate.update("UPDATE contents SET deleted_at = now() WHERE id = ?", id);
    }

    private UUID insertContent(String title) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO contents (id, type, title, description, thumbnail_url,"
                        + " created_at, updated_at, external_source)"
                        + " VALUES (?, 'movie', ?, '꿈속의 꿈', 'https://cdn.example.com/poster.png',"
                        + " now(), now(), 'MANUAL')",
                id,
                title);
        return id;
    }
}
