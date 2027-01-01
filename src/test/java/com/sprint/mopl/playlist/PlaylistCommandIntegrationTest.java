package com.sprint.mopl.playlist;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.sprint.mopl.content.domain.Content;
import com.sprint.mopl.global.security.LoginUser;
import com.sprint.mopl.global.type.ContentType;
import com.sprint.mopl.global.type.Role;
import com.sprint.mopl.playlist.application.event.PlaylistCreatedEvent;
import com.sprint.mopl.playlist.domain.Playlist;
import com.sprint.mopl.playlist.domain.PlaylistContent;
import com.sprint.mopl.playlist.domain.Subscription;
import com.sprint.mopl.support.DatabaseCleaner;
import com.sprint.mopl.support.IntegrationTest;
import com.sprint.mopl.user.domain.User;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

@IntegrationTest
@AutoConfigureMockMvc
@RecordApplicationEvents
class PlaylistCommandIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private EntityManager entityManager;
    @Autowired private TransactionTemplate transactionTemplate;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private DatabaseCleaner databaseCleaner;
    @Autowired private ApplicationEvents applicationEvents;

    @AfterEach
    void tearDown() {
        databaseCleaner.clean();
    }

    private User saveUser(String email, String name) {
        return transactionTemplate.execute(status -> {
            User user = User.createSocial(email, name, "https://cdn.mopl.test/" + name + ".png");
            entityManager.persist(user);
            entityManager.flush();
            return user;
        });
    }

    private Playlist savePlaylist(User owner, String title, String description) {
        return transactionTemplate.execute(status -> {
            User managedOwner = entityManager.find(User.class, owner.getId());
            Playlist playlist = Playlist.create(managedOwner, title, description);
            entityManager.persist(playlist);
            entityManager.flush();
            return playlist;
        });
    }

    private Content saveContent(String title) {
        return transactionTemplate.execute(status -> {
            Content content =
                    Content.createManual(
                            ContentType.movie,
                            title,
                            title + " 설명",
                            "https://cdn.mopl.test/" + title + ".png",
                            Set.of("SF"));
            entityManager.persist(content);
            entityManager.flush();
            return content;
        });
    }

    private void addContent(UUID playlistId, UUID contentId) {
        transactionTemplate.executeWithoutResult(status -> {
            Playlist playlist = entityManager.find(Playlist.class, playlistId);
            Content content = entityManager.find(Content.class, contentId);
            PlaylistContent mapping = BeanUtils.instantiateClass(PlaylistContent.class);
            ReflectionTestUtils.setField(mapping, "playlist", playlist);
            ReflectionTestUtils.setField(mapping, "content", content);
            entityManager.persist(mapping);
            entityManager.flush();
        });
    }

    private void subscribe(UUID userId, UUID playlistId) {
        transactionTemplate.executeWithoutResult(status -> {
            User subscriber = entityManager.find(User.class, userId);
            Playlist playlist = entityManager.find(Playlist.class, playlistId);
            Subscription subscription = BeanUtils.instantiateClass(Subscription.class);
            ReflectionTestUtils.setField(subscription, "user", subscriber);
            ReflectionTestUtils.setField(subscription, "playlist", playlist);
            entityManager.persist(subscription);
            entityManager.flush();
        });
    }

    private LoginUser loginUser(User user) {
        return new LoginUser(user.getId(), user.getEmail(), Role.USER);
    }

    @Test
    @DisplayName("POST /api/playlists — 201로 플레이리스트를 생성하고 PlaylistCreatedEvent를 발행한다")
    void createPlaylist_returns201AndPublishesEvent() throws Exception {
        User owner = saveUser("creator@mopl.test", "크리에이터");

        String response =
                mockMvc.perform(
                                post("/api/playlists")
                                        .with(user(loginUser(owner)))
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                """
                                                {
                                                  "title": "  비 오는 날 영화  ",
                                                  "description": "  잔잔한 영화 추천 모음  "
                                                }
                                                """))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.id").isNotEmpty())
                        .andExpect(jsonPath("$.owner.userId").value(owner.getId().toString()))
                        .andExpect(jsonPath("$.owner.name").value("크리에이터"))
                        .andExpect(jsonPath("$.title").value("비 오는 날 영화"))
                        .andExpect(jsonPath("$.description").value("잔잔한 영화 추천 모음"))
                        .andExpect(jsonPath("$.updatedAt").isNotEmpty())
                        .andExpect(jsonPath("$.subscriberCount").value(0))
                        .andExpect(jsonPath("$.subscribedByMe").value(false))
                        .andExpect(jsonPath("$.contents.length()").value(0))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();

        UUID createdId = UUID.fromString(JsonPath.read(response, "$.id"));
        List<PlaylistCreatedEvent> events =
                applicationEvents.stream(PlaylistCreatedEvent.class).toList();
        assertThat(events).hasSize(1);
        assertThat(events.getFirst().playlistId()).isEqualTo(createdId);
        assertThat(events.getFirst().playlistTitle()).isEqualTo("비 오는 날 영화");
        assertThat(events.getFirst().ownerId()).isEqualTo(owner.getId());
        assertThat(events.getFirst().ownerName()).isEqualTo("크리에이터");
    }

    @Test
    @DisplayName("POST /api/playlists — 잘못된 입력은 400, 없는 사용자는 404, 비로그인은 401이며 이벤트를 발행하지 않는다")
    void createPlaylist_validationAuthAndMissingUser() throws Exception {
        User owner = saveUser("invalid-creator@mopl.test", "유저");

        mockMvc.perform(
                        post("/api/playlists")
                                .with(user(loginUser(owner)))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"title": "   ", "description": "설명"}
                                        """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(
                        post("/api/playlists")
                                .with(user(loginUser(owner)))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"title": "%s", "description": "설명"}
                                        """
                                                .formatted("가".repeat(101))))
                .andExpect(status().isBadRequest());

        LoginUser ghostUser = new LoginUser(UUID.randomUUID(), "ghost@mopl.test", Role.USER);
        mockMvc.perform(
                        post("/api/playlists")
                                .with(user(ghostUser))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"title": "제목", "description": "설명"}
                                        """))
                .andExpect(status().isNotFound());

        mockMvc.perform(
                        post("/api/playlists")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"title": "제목", "description": "설명"}
                                        """))
                .andExpect(status().isUnauthorized());

        assertThat(applicationEvents.stream(PlaylistCreatedEvent.class).toList()).isEmpty();
    }

    @Test
    @DisplayName("PATCH /api/playlists/{id} — 소유자는 부분·전체 수정이 가능하고 타인은 403, 없는 ID는 404, 비로그인은 401이다")
    void updatePlaylist_ownerPartialUpdateAndGuards() throws Exception {
        User owner = saveUser("patch-owner@mopl.test", "소유자");
        User other = saveUser("patch-other@mopl.test", "타인");
        Playlist playlist = savePlaylist(owner, "원래 제목", "원래 설명");
        Content content = saveContent("인터스텔라");
        addContent(playlist.getId(), content.getId());

        mockMvc.perform(
                        patch("/api/playlists/{id}", playlist.getId())
                                .with(user(loginUser(owner)))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"title": "수정된 제목"}
                                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("수정된 제목"))
                .andExpect(jsonPath("$.description").value("원래 설명"))
                .andExpect(jsonPath("$.contents.length()").value(1));

        mockMvc.perform(
                        patch("/api/playlists/{id}", playlist.getId())
                                .with(user(loginUser(owner)))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"description": "수정된 설명"}
                                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("수정된 제목"))
                .andExpect(jsonPath("$.description").value("수정된 설명"));

        mockMvc.perform(
                        patch("/api/playlists/{id}", playlist.getId())
                                .with(user(loginUser(owner)))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("수정된 제목"))
                .andExpect(jsonPath("$.description").value("수정된 설명"));

        mockMvc.perform(
                        patch("/api/playlists/{id}", playlist.getId())
                                .with(user(loginUser(owner)))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"title": "   "}
                                        """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(
                        patch("/api/playlists/{id}", playlist.getId())
                                .with(user(loginUser(other)))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"title": "탈취 시도"}
                                        """))
                .andExpect(status().isForbidden());

        mockMvc.perform(
                        patch("/api/playlists/{id}", UUID.randomUUID())
                                .with(user(loginUser(owner)))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"title": "없는 플리"}
                                        """))
                .andExpect(status().isNotFound());

        mockMvc.perform(
                        patch("/api/playlists/{id}", playlist.getId())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"title": "비로그인"}
                                        """))
                .andExpect(status().isUnauthorized());

        String persistedTitle =
                jdbcTemplate.queryForObject(
                        "SELECT title FROM playlists WHERE id = ?", String.class, playlist.getId());
        assertThat(persistedTitle).isEqualTo("수정된 제목");
        assertThat(applicationEvents.stream(PlaylistCreatedEvent.class).toList()).isEmpty();
    }

    @Test
    @DisplayName("DELETE /api/playlists/{id} — 소유자가 삭제하면 200과 함께 연관 구독·콘텐츠 매핑을 정리하고 다른 플리는 유지한다")
    void deletePlaylist_cleansRelationsAndGuards() throws Exception {
        User owner = saveUser("del-owner@mopl.test", "삭제소유자");
        User other = saveUser("del-other@mopl.test", "구독자");
        Playlist target = savePlaylist(owner, "삭제 대상", "설명");
        Playlist survivor = savePlaylist(owner, "유지 대상", "설명");
        Playlist emptyPlaylist = savePlaylist(owner, "빈 플리", "설명");

        Content c1 = saveContent("영화1");
        Content c2 = saveContent("영화2");
        addContent(target.getId(), c1.getId());
        addContent(target.getId(), c2.getId());
        addContent(survivor.getId(), c1.getId());
        subscribe(other.getId(), target.getId());
        subscribe(other.getId(), survivor.getId());

        mockMvc.perform(delete("/api/playlists/{id}", target.getId()).with(user(loginUser(other))))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/playlists/{id}", target.getId()))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(
                        delete("/api/playlists/{id}", UUID.randomUUID())
                                .with(user(loginUser(owner))))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/playlists/{id}", target.getId()).with(user(loginUser(owner))))
                .andExpect(status().isOk());

        assertThat(
                        jdbcTemplate.queryForObject(
                                "SELECT count(*) FROM playlists WHERE id = ?",
                                Long.class,
                                target.getId()))
                .isZero();
        assertThat(
                        jdbcTemplate.queryForObject(
                                "SELECT count(*) FROM playlist_contents WHERE playlist_id = ?",
                                Long.class,
                                target.getId()))
                .isZero();
        assertThat(
                        jdbcTemplate.queryForObject(
                                "SELECT count(*) FROM subscriptions WHERE playlist_id = ?",
                                Long.class,
                                target.getId()))
                .isZero();

        assertThat(
                        jdbcTemplate.queryForObject(
                                "SELECT count(*) FROM playlists WHERE id = ?",
                                Long.class,
                                survivor.getId()))
                .isEqualTo(1L);
        assertThat(
                        jdbcTemplate.queryForObject(
                                "SELECT count(*) FROM playlist_contents WHERE playlist_id = ?",
                                Long.class,
                                survivor.getId()))
                .isEqualTo(1L);
        assertThat(
                        jdbcTemplate.queryForObject(
                                "SELECT count(*) FROM subscriptions WHERE playlist_id = ?",
                                Long.class,
                                survivor.getId()))
                .isEqualTo(1L);

        mockMvc.perform(get("/api/playlists/{id}", target.getId()).with(user(loginUser(owner))))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/playlists/{id}", target.getId()).with(user(loginUser(owner))))
                .andExpect(status().isNotFound());

        mockMvc.perform(
                        delete("/api/playlists/{id}", emptyPlaylist.getId())
                                .with(user(loginUser(owner))))
                .andExpect(status().isOk());

        assertThat(applicationEvents.stream(PlaylistCreatedEvent.class).toList()).isEmpty();
    }

    @Test
    @DisplayName("생성·수정 시 널 문자(\\u0000)나 제어 문자만 있으면 400을 반환하고 500이 나지 않는다")
    void createAndUpdate_rejectNullAndControlCharacters() throws Exception {
        User owner = saveUser("ctrl-owner@mopl.test", "제어문자유저");
        Playlist playlist = savePlaylist(owner, "정상 제목", "정상 설명");

        for (String payload :
                List.of(
                        "{\"title\":\"\\u0000\",\"description\":\"설명\"}",
                        "{\"title\":\"가\\u0000나\",\"description\":\"설명\"}",
                        "{\"title\":\"\\u0001\",\"description\":\"설명\"}",
                        "{\"title\":\"제목\",\"description\":\"가\\u0000나\"}")) {
            mockMvc.perform(
                            post("/api/playlists")
                                    .with(user(loginUser(owner)))
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(payload))
                    .andExpect(status().isBadRequest());
        }

        for (String payload :
                List.of(
                        "{\"title\":\"\\u0000\"}",
                        "{\"title\":\"가\\u0000나\"}",
                        "{\"title\":\"\\u0001\"}",
                        "{\"description\":\"가\\u0000나\"}")) {
            mockMvc.perform(
                            patch("/api/playlists/{id}", playlist.getId())
                                    .with(user(loginUser(owner)))
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(payload))
                    .andExpect(status().isBadRequest());
        }

        Map<String, Object> row =
                jdbcTemplate.queryForMap(
                        "SELECT title, description FROM playlists WHERE id = ?", playlist.getId());
        assertThat(row.get("title")).isEqualTo("정상 제목");
        assertThat(row.get("description")).isEqualTo("정상 설명");
    }

    @Test
    @DisplayName("동시 PATCH 요청이 서로 다른 필드를 수정해도 양쪽 변경이 모두 유지된다")
    void updatePlaylist_concurrentPartialUpdatesPreserveBothFields() throws Exception {
        User owner = saveUser("concurrent-patch@mopl.test", "동시수정유저");
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            for (int round = 0; round < 5; round++) {
                Playlist playlist = savePlaylist(owner, "원래 제목 " + round, "원래 설명 " + round);
                String newTitle = "새 제목 " + round;
                String newDescription = "새 설명 " + round;
                CountDownLatch ready = new CountDownLatch(2);
                CountDownLatch start = new CountDownLatch(1);

                Future<Integer> titleFuture =
                        executor.submit(() -> {
                            ready.countDown();
                            start.await();
                            return mockMvc.perform(
                                            patch("/api/playlists/{id}", playlist.getId())
                                                    .with(user(loginUser(owner)))
                                                    .contentType(MediaType.APPLICATION_JSON)
                                                    .content("{\"title\":\"" + newTitle + "\"}"))
                                    .andReturn()
                                    .getResponse()
                                    .getStatus();
                        });

                Future<Integer> descFuture =
                        executor.submit(() -> {
                            ready.countDown();
                            start.await();
                            return mockMvc.perform(
                                            patch("/api/playlists/{id}", playlist.getId())
                                                    .with(user(loginUser(owner)))
                                                    .contentType(MediaType.APPLICATION_JSON)
                                                    .content(
                                                            "{\"description\":\""
                                                                    + newDescription
                                                                    + "\"}"))
                                    .andReturn()
                                    .getResponse()
                                    .getStatus();
                        });

                ready.await();
                start.countDown();
                assertThat(titleFuture.get()).isEqualTo(200);
                assertThat(descFuture.get()).isEqualTo(200);

                Map<String, Object> row =
                        jdbcTemplate.queryForMap(
                                "SELECT title, description FROM playlists WHERE id = ?",
                                playlist.getId());
                assertThat(row.get("title")).isEqualTo(newTitle);
                assertThat(row.get("description")).isEqualTo(newDescription);
            }
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    @DisplayName("같은 플레이리스트에 동시 DELETE 요청이 와도 500 없이 200과 404로 처리된다")
    void deletePlaylist_concurrentDeletesReturn200And404() throws Exception {
        User owner = saveUser("concurrent-del@mopl.test", "동시삭제유저");
        Playlist playlist = savePlaylist(owner, "동시 삭제 플리", "설명");
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch start = new CountDownLatch(1);

            Future<Integer> first =
                    executor.submit(() -> {
                        ready.countDown();
                        start.await();
                        return mockMvc.perform(
                                        delete("/api/playlists/{id}", playlist.getId())
                                                .with(user(loginUser(owner))))
                                .andReturn()
                                .getResponse()
                                .getStatus();
                    });

            Future<Integer> second =
                    executor.submit(() -> {
                        ready.countDown();
                        start.await();
                        return mockMvc.perform(
                                        delete("/api/playlists/{id}", playlist.getId())
                                                .with(user(loginUser(owner))))
                                .andReturn()
                                .getResponse()
                                .getStatus();
                    });

            ready.await();
            start.countDown();
            assertThat(List.of(first.get(), second.get())).containsExactlyInAnyOrder(200, 404);
        } finally {
            executor.shutdownNow();
        }
    }
}
