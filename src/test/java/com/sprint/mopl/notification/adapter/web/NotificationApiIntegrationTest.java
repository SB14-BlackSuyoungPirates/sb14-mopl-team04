package com.sprint.mopl.notification.adapter.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.sprint.mopl.global.security.LoginUser;
import com.sprint.mopl.global.type.Role;
import com.sprint.mopl.support.DatabaseCleaner;
import com.sprint.mopl.support.IntegrationTest;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@IntegrationTest
@AutoConfigureMockMvc
class NotificationApiIntegrationTest {

    private static final Instant BASE_TIME = Instant.parse("2026-12-28T00:00:00.123456Z");

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private DatabaseCleaner databaseCleaner;

    private UUID woody;
    private UUID buzz;

    @BeforeEach
    void setUp() {
        databaseCleaner.clean();
        woody = insertUser("woody");
        buzz = insertUser("buzz");
    }

    @AfterEach
    void tearDown() {
        databaseCleaner.clean();
    }

    @ParameterizedTest
    @CsvSource({"DESCENDING, DESC", "ASCENDING, ASC"})
    @DisplayName("생성 시각이 같은 알림이 섞여 있어도 끝까지 넘기면 안 읽은 본인 알림만 빠짐·중복 없이 순서대로 나온다")
    void pagesThroughOwnNotifications(String sortDirection, String sqlDirection) throws Exception {
        insertNotification(woody, BASE_TIME.minusSeconds(1));
        for (int i = 0; i < 4; i++) {
            insertNotification(woody, BASE_TIME); // 페이지 경계(2개)에 같은 시각이 걸리도록 4개
        }
        insertNotification(woody, BASE_TIME.plusSeconds(1));
        insertNotification(buzz, BASE_TIME);
        markAsRead(insertNotification(woody, BASE_TIME)); // 읽은 알림은 목록·개수에서 빠져야 함

        List<String> ids = new ArrayList<>();
        String cursor = null;
        String idAfter = null;
        boolean hasNext = true;
        while (hasNext && ids.size() < 10) {
            MockHttpServletRequestBuilder request =
                    get("/api/notifications")
                            .with(user(loginUser(woody)))
                            .param("limit", "2")
                            .param("sortDirection", sortDirection)
                            .param("sortBy", "createdAt");
            if (cursor != null) {
                request.param("cursor", cursor).param("idAfter", idAfter);
            }
            String body =
                    mockMvc.perform(request)
                            .andExpect(status().isOk())
                            .andExpect(jsonPath("$.totalCount").value(6))
                            .andReturn()
                            .getResponse()
                            .getContentAsString();
            ids.addAll(JsonPath.<List<String>>read(body, "$.data[*].id"));
            cursor = JsonPath.read(body, "$.nextCursor");
            idAfter = JsonPath.read(body, "$.nextIdAfter");
            hasNext = JsonPath.read(body, "$.hasNext");
        }

        List<String> expected =
                jdbcTemplate.queryForList(
                        "SELECT id::text FROM notifications WHERE receiver_id = ? AND read_at IS NULL ORDER BY created_at %s, id %s"
                                .formatted(sqlDirection, sqlDirection),
                        String.class,
                        woody);
        assertThat(ids).containsExactlyElementsOf(expected);
    }

    @ParameterizedTest
    @CsvSource({
        "0, DESCENDING, createdAt",
        "101, DESCENDING, createdAt",
        "20, SIDEWAYS, createdAt",
        "20, DESCENDING, title"
    })
    @DisplayName("limit·sortDirection·sortBy가 허용 범위를 벗어나면 400")
    void rejectsInvalidParameters(String limit, String sortDirection, String sortBy)
            throws Exception {
        mockMvc.perform(
                        get("/api/notifications")
                                .with(user(loginUser(woody)))
                                .param("limit", limit)
                                .param("sortDirection", sortDirection)
                                .param("sortBy", sortBy))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.exceptionName").value("INVALID_REQUEST"));
    }

    @Test
    @DisplayName("필수 파라미터가 없으면 400")
    void rejectsMissingParameters() throws Exception {
        mockMvc.perform(get("/api/notifications").with(user(loginUser(woody))))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("본인 알림을 읽음 처리하면 204이고, 다시 요청하면 404")
    void readsOwnNotification() throws Exception {
        UUID notificationId = insertNotification(woody, BASE_TIME);

        mockMvc.perform(
                        delete("/api/notifications/{id}", notificationId)
                                .with(user(loginUser(woody))))
                .andExpect(status().isNoContent());
        assertThat(countUnread()).isZero();

        mockMvc.perform(
                        delete("/api/notifications/{id}", notificationId)
                                .with(user(loginUser(woody))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.exceptionName").value("NOTIFICATION_NOT_FOUND"));
    }

    @Test
    @DisplayName("다른 사용자의 알림을 읽음 처리하면 403이고 안 읽은 상태로 남는다")
    void cannotReadOthersNotification() throws Exception {
        UUID notificationId = insertNotification(woody, BASE_TIME);

        mockMvc.perform(
                        delete("/api/notifications/{id}", notificationId)
                                .with(user(loginUser(buzz))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.exceptionName").value("NOTIFICATION_FORBIDDEN"));
        assertThat(countUnread()).isEqualTo(1);
    }

    @Test
    @DisplayName("로그인하지 않으면 401")
    void requiresLogin() throws Exception {
        mockMvc.perform(
                        get("/api/notifications")
                                .param("limit", "20")
                                .param("sortDirection", "DESCENDING")
                                .param("sortBy", "createdAt"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/notifications/{id}", UUID.randomUUID()))
                .andExpect(status().isUnauthorized());
    }

    private static LoginUser loginUser(UUID userId) {
        return new LoginUser(userId, "user@mopl.io", Role.USER);
    }

    private long countUnread() {
        return jdbcTemplate.queryForObject(
                "SELECT count(*) FROM notifications WHERE read_at IS NULL", Long.class);
    }

    private UUID insertUser(String name) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO users (id, email, name, created_at, updated_at) VALUES (?, ?, ?, now(), now())",
                id,
                name + "@mopl.io",
                name);
        return id;
    }

    private void markAsRead(UUID notificationId) {
        jdbcTemplate.update(
                "UPDATE notifications SET read_at = now() WHERE id = ?", notificationId);
    }

    private UUID insertNotification(UUID receiverId, Instant createdAt) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO notifications (id, receiver_id, title, content, created_at, event_id) VALUES (?, ?, '제목', '내용', ?, ?)",
                id,
                receiverId,
                Timestamp.from(createdAt),
                "test:" + id);
        return id;
    }
}
