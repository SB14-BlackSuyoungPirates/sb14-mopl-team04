package com.sprint.mopl.notification.adapter.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sprint.mopl.follow.application.event.UserFollowedEvent;
import com.sprint.mopl.global.security.LoginUser;
import com.sprint.mopl.global.type.Role;
import com.sprint.mopl.notification.application.provided.sse.SseEventType;
import com.sprint.mopl.notification.application.provided.sse.SseSendUseCase;
import com.sprint.mopl.support.DatabaseCleaner;
import com.sprint.mopl.support.IntegrationTest;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.support.TransactionTemplate;

@IntegrationTest
@AutoConfigureMockMvc
class SseApiIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    @Autowired private MockMvc mockMvc;
    @Autowired private ApplicationEventPublisher eventPublisher;
    @Autowired private TransactionTemplate transactionTemplate;
    @Autowired private SseSendUseCase sseSendUseCase;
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

    @Test
    @DisplayName("연결하면 text/event-stream으로 첫 이벤트를 바로 받는다")
    void receivesFirstEventOnConnect() throws Exception {
        MvcResult connection = connect(woody);

        assertThat(received(connection)).contains("event:connect").doesNotContain("id:");
    }

    @Test
    @DisplayName("알림이 저장되면 수신자만 알림 ID와 함께 notifications 이벤트를 받는다")
    void pushesNotificationToReceiver() throws Exception {
        MvcResult woodyConnection = connect(woody);
        MvcResult buzzConnection = connect(buzz);

        transactionTemplate.executeWithoutResult(
                status -> eventPublisher.publishEvent(new UserFollowedEvent(buzz, "buzz", woody)));

        await().atMost(TIMEOUT)
                .untilAsserted(() ->
                        assertThat(received(woodyConnection)).contains("event:notifications"));
        UUID notificationId =
                jdbcTemplate.queryForObject(
                        "SELECT id FROM notifications WHERE receiver_id = ?", UUID.class, woody);
        assertThat(received(woodyConnection))
                .contains("id:" + notificationId)
                .contains("\"receiverId\":\"" + woody + "\"")
                .contains("buzz님이 나를 팔로우했어요.");
        assertThat(received(buzzConnection)).doesNotContain("event:notifications");
    }

    @Test
    @DisplayName("다른 도메인도 공통 전송 Port로 direct-messages 이벤트를 보낼 수 있다")
    void sendsDirectMessageThroughPort() throws Exception {
        MvcResult connection = connect(woody);
        UUID messageId = UUID.randomUUID();

        sseSendUseCase.send(
                woody, SseEventType.DIRECT_MESSAGES, messageId, Map.of("content", "안녕"));

        assertThat(received(connection))
                .contains("event:direct-messages")
                .contains("id:" + messageId)
                .contains("{\"content\":\"안녕\"}");
    }

    @Test
    @DisplayName("로그인하지 않으면 401")
    void requiresLogin() throws Exception {
        mockMvc.perform(get("/api/sse").accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isUnauthorized());
    }

    private MvcResult connect(UUID userId) throws Exception {
        LoginUser loginUser = new LoginUser(userId, "user@mopl.io", Role.USER);
        return mockMvc.perform(
                        get("/api/sse").with(user(loginUser)).accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isOk())
                .andExpect(request().asyncStarted())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_EVENT_STREAM))
                .andExpect(header().string("X-Accel-Buffering", "no"))
                .andReturn();
    }

    private static String received(MvcResult connection) throws Exception {
        return connection.getResponse().getContentAsString(StandardCharsets.UTF_8);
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
}
