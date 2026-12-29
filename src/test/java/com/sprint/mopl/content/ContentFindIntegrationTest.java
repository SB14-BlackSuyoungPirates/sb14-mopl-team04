package com.sprint.mopl.content;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sprint.mopl.content.application.required.ThumbnailStorage;
import com.sprint.mopl.support.DatabaseCleaner;
import com.sprint.mopl.support.IntegrationTest;
import java.util.UUID;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

// GET /api/contents/{contentId} — 요청 → 컨트롤러 → 서비스 → 실제 PostgreSQL까지 확인
// 등록 API가 ADMIN 전용이라 테스트 데이터는 DB에 직접 넣는다
@IntegrationTest
@AutoConfigureMockMvc
// 조회는 로그인한 사용자면 누구나 가능 — 기본은 일반 사용자(USER)로 요청
@WithMockUser
class ContentFindIntegrationTest {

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
    @DisplayName("있는 콘텐츠를 조회하면 200과 함께 내용·태그·최신 통계를 응답한다")
    void returnsContentWithTagsAndStatistics() throws Exception {
        UUID id = insertContent("인셉션");
        jdbcTemplate.update("INSERT INTO tags (content_id, name) VALUES (?, 'SF')", id);
        jdbcTemplate.update("INSERT INTO tags (content_id, name) VALUES (?, '스릴러')", id);
        jdbcTemplate.update(
                "UPDATE contents SET average_rating = 4.5, review_count = 10, watcher_count = 3"
                        + " WHERE id = ?",
                id);

        mockMvc.perform(get("/api/contents/{contentId}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.type").value("movie"))
                .andExpect(jsonPath("$.title").value("인셉션"))
                .andExpect(jsonPath("$.description").value("꿈속의 꿈"))
                .andExpect(jsonPath("$.thumbnailUrl").value("https://cdn.example.com/poster.png"))
                .andExpect(jsonPath("$.tags", Matchers.containsInAnyOrder("SF", "스릴러")))
                .andExpect(jsonPath("$.averageRating").value(4.5))
                .andExpect(jsonPath("$.reviewCount").value(10))
                .andExpect(jsonPath("$.watcherCount").value(3));
    }

    @Test
    @WithAnonymousUser
    @DisplayName("비로그인이면 401 UNAUTHORIZED다")
    void rejectsAnonymous() throws Exception {
        UUID id = insertContent("인셉션");

        mockMvc.perform(get("/api/contents/{contentId}", id))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.exceptionName").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("여러 콘텐츠 중 요청한 ID의 콘텐츠만 돌려준다")
    void returnsOnlyRequestedContent() throws Exception {
        insertContent("인터스텔라");
        UUID id = insertContent("인셉션");

        mockMvc.perform(get("/api/contents/{contentId}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("인셉션"));
    }

    @Test
    @DisplayName("없는 ID로 조회하면 404 CONTENT_NOT_FOUND다")
    void returnsNotFoundForUnknownId() throws Exception {
        mockMvc.perform(get("/api/contents/{contentId}", UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.exceptionName").value("CONTENT_NOT_FOUND"));
    }

    // Content에는 @SQLRestriction이 없어 findById는 삭제된 행도 찾는다 — 쿼리에 deleted_at IS NULL 조건이 있어야 통과
    @Test
    @DisplayName("논리 삭제된(deleted_at이 있는) 콘텐츠는 없는 것으로 보고 404다")
    void returnsNotFoundForSoftDeletedContent() throws Exception {
        UUID id = insertContent("인셉션");
        jdbcTemplate.update("UPDATE contents SET deleted_at = now() WHERE id = ?", id);

        mockMvc.perform(get("/api/contents/{contentId}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.exceptionName").value("CONTENT_NOT_FOUND"));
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
