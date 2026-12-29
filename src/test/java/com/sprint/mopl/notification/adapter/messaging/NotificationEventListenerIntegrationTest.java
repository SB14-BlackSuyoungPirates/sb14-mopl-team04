package com.sprint.mopl.notification.adapter.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.sprint.mopl.dm.application.event.DirectMessageSentEvent;
import com.sprint.mopl.follow.application.event.UserFollowedEvent;
import com.sprint.mopl.global.type.Role;
import com.sprint.mopl.notification.application.provided.command.NotificationCommandUseCase;
import com.sprint.mopl.playlist.application.event.PlaylistContentAddedEvent;
import com.sprint.mopl.playlist.application.event.PlaylistCreatedEvent;
import com.sprint.mopl.playlist.application.event.PlaylistSubscribedEvent;
import com.sprint.mopl.support.DatabaseCleaner;
import com.sprint.mopl.support.IntegrationTest;
import com.sprint.mopl.user.application.event.UserRoleChangedEvent;
import com.sprint.mopl.watch.application.event.WatchingStartedEvent;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

// 커밋 후 비동기 실행을 확인해야 하므로 테스트에 @Transactional을 붙이지 않고 DatabaseCleaner로 정리
@IntegrationTest
class NotificationEventListenerIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(10);
    private static final Duration QUIET_PERIOD = Duration.ofMillis(700);

    @Autowired private ApplicationEventPublisher eventPublisher;
    @Autowired private TransactionTemplate transactionTemplate;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private DatabaseCleaner databaseCleaner;
    @Autowired private NotificationCommandUseCase notificationCommandUseCase;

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
    @DisplayName("이벤트 6종이 각각 정해진 수신자에게 알림으로 저장된다")
    void savesAllEventTypes() {
        UUID playlistId = insertPlaylist(woody);
        insertSubscription(buzz, playlistId);
        insertFollow(buzz, woody);

        publishInTransaction(UserRoleChangedEvent.of(buzz, Role.USER, Role.ADMIN));
        publishInTransaction(
                new PlaylistContentAddedEvent(
                        playlistId, "주말 영화", woody, UUID.randomUUID(), "토이 스토리"));
        publishInTransaction(new PlaylistCreatedEvent(playlistId, "주말 영화", woody, "woody"));
        publishInTransaction(
                new WatchingStartedEvent(
                        woody, "woody", UUID.randomUUID(), "토이 스토리", Instant.now()));
        publishInTransaction(
                new DirectMessageSentEvent(UUID.randomUUID(), woody, "woody", buzz, "안녕"));
        publishInTransaction(new PlaylistSubscribedEvent(playlistId, "주말 영화", woody, buzz, "buzz"));
        publishInTransaction(new UserFollowedEvent(buzz, "buzz", woody));

        awaitCount(buzz, 5);
        awaitCount(woody, 2);
    }

    @Test
    @DisplayName("같은 사용자가 팔로우와 취소를 반복해도 알림은 하나다")
    void savesOnceForRepeatedFollow() {
        publishInTransaction(new UserFollowedEvent(buzz, "buzz", woody));
        publishInTransaction(new UserFollowedEvent(buzz, "buzz", woody));
        publishInTransaction(new UserFollowedEvent(buzz, "buzz", woody));

        awaitCount(woody, 1);
        assertCountStays(woody, 1);
    }

    @Test
    @DisplayName("팔로우 알림을 읽은 뒤 다시 팔로우해도 알림이 또 오지 않는다")
    void doesNotRecreateReadFollowNotification() {
        publishInTransaction(new UserFollowedEvent(buzz, "buzz", woody));
        awaitCount(woody, 1);
        readAll(woody);

        publishInTransaction(new UserFollowedEvent(buzz, "buzz", woody));

        assertCountStays(woody, 1);
    }

    @Test
    @DisplayName("시청 알림을 읽으면 같은 날에는 다시 오지 않고, 다음 날에는 온다")
    void recreatesReadWatchingNotificationOnlyOnNextDay() {
        insertFollow(buzz, woody);
        UUID contentId = UUID.randomUUID();
        Instant startedAt = Instant.parse("2026-12-28T03:00:00Z"); // 한국 시간 28일 12:00
        publishInTransaction(watching(contentId, startedAt));
        awaitCount(buzz, 1);
        readAll(buzz);

        publishInTransaction(watching(contentId, startedAt.plus(Duration.ofHours(1))));
        assertCountStays(buzz, 1);

        publishInTransaction(watching(contentId, startedAt.plus(Duration.ofDays(1))));
        awaitCount(buzz, 2);
    }

    @Test
    @DisplayName("원본 트랜잭션이 롤백되면 알림을 만들지 않는다")
    void ignoresRolledBackEvent() {
        transactionTemplate.executeWithoutResult(status -> {
            eventPublisher.publishEvent(new UserFollowedEvent(buzz, "buzz", woody));
            status.setRollbackOnly();
        });

        assertCountStays(woody, 0);
    }

    @Test
    @DisplayName("알림 저장이 실패해도 원본 트랜잭션은 커밋된다")
    void failureDoesNotAffectOriginalTransaction() {
        UUID unknownReceiver = UUID.randomUUID(); // 없는 사용자라 FK 위반으로 알림 저장이 실패함

        UUID jessie =
                transactionTemplate.execute(status -> {
                    UUID userId = insertUser("jessie");
                    eventPublisher.publishEvent(
                            new UserFollowedEvent(userId, "jessie", unknownReceiver));
                    return userId;
                });

        assertCountStays(unknownReceiver, 0);
        assertThat(
                        jdbcTemplate.queryForObject(
                                "SELECT count(*) FROM users WHERE id = ?", Long.class, jessie))
                .isEqualTo(1L);
    }

    @Test
    @DisplayName("팔로워가 한 묶음(500명)보다 많아도 빠짐없이 한 번씩 저장된다")
    void savesForManyFollowers() {
        int followerCount = 1201;
        jdbcTemplate.update(
                """
                INSERT INTO users (id, email, name, created_at, updated_at)
                SELECT gen_random_uuid(), 'fan' || i || '@mopl.io', 'fan' || i, now(), now()
                FROM generate_series(1, ?) AS i
                """,
                followerCount);
        jdbcTemplate.update(
                """
                INSERT INTO follows (id, follower_id, followee_id, created_at)
                SELECT gen_random_uuid(), id, ?, now() FROM users WHERE name LIKE 'fan%'
                """,
                woody);

        publishInTransaction(new PlaylistCreatedEvent(UUID.randomUUID(), "주말 영화", woody, "woody"));

        await().atMost(Duration.ofSeconds(30))
                .untilAsserted(() ->
                        assertThat(
                                        jdbcTemplate.queryForObject(
                                                "SELECT count(DISTINCT receiver_id) FROM notifications",
                                                Long.class))
                                .isEqualTo(followerCount));
    }

    private WatchingStartedEvent watching(UUID contentId, Instant startedAt) {
        return new WatchingStartedEvent(woody, "woody", contentId, "토이 스토리", startedAt);
    }

    private void readAll(UUID receiverId) {
        jdbcTemplate
                .queryForList(
                        "SELECT id FROM notifications WHERE receiver_id = ?",
                        UUID.class,
                        receiverId)
                .forEach(id -> notificationCommandUseCase.read(receiverId, id));
    }

    private void publishInTransaction(Object event) {
        transactionTemplate.executeWithoutResult(status -> eventPublisher.publishEvent(event));
    }

    private void awaitCount(UUID receiverId, long expected) {
        await().atMost(TIMEOUT)
                .untilAsserted(
                        () -> assertThat(countNotifications(receiverId)).isEqualTo(expected));
    }

    // 비동기라 "생기지 않음"은 잠시 지켜봐야 확인할 수 있음
    private void assertCountStays(UUID receiverId, long expected) {
        await().during(QUIET_PERIOD)
                .atMost(TIMEOUT)
                .until(() -> countNotifications(receiverId) == expected);
    }

    private long countNotifications(UUID receiverId) {
        return jdbcTemplate.queryForObject(
                "SELECT count(*) FROM notifications WHERE receiver_id = ?", Long.class, receiverId);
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

    private UUID insertPlaylist(UUID ownerId) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO playlists (id, owner_id, title, description, created_at, updated_at) VALUES (?, ?, '주말 영화', '설명', now(), now())",
                id,
                ownerId);
        return id;
    }

    private void insertSubscription(UUID userId, UUID playlistId) {
        jdbcTemplate.update(
                "INSERT INTO subscriptions (id, user_id, playlist_id, created_at) VALUES (?, ?, ?, now())",
                UUID.randomUUID(),
                userId,
                playlistId);
    }

    private void insertFollow(UUID followerId, UUID followeeId) {
        jdbcTemplate.update(
                "INSERT INTO follows (id, follower_id, followee_id, created_at) VALUES (?, ?, ?, now())",
                UUID.randomUUID(),
                followerId,
                followeeId);
    }
}
