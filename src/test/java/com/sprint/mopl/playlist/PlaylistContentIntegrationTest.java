package com.sprint.mopl.playlist;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sprint.mopl.content.domain.Content;
import com.sprint.mopl.global.security.LoginUser;
import com.sprint.mopl.global.type.ContentType;
import com.sprint.mopl.global.type.Role;
import com.sprint.mopl.playlist.application.event.PlaylistContentAddedEvent;
import com.sprint.mopl.playlist.domain.Playlist;
import com.sprint.mopl.playlist.domain.PlaylistContent;
import com.sprint.mopl.support.DatabaseCleaner;
import com.sprint.mopl.support.IntegrationTest;
import com.sprint.mopl.user.domain.User;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

@IntegrationTest
@AutoConfigureMockMvc
@RecordApplicationEvents
class PlaylistContentIntegrationTest {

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
            User user = User.createSocial(email, name, null);
            entityManager.persist(user);
            entityManager.flush();
            return user;
        });
    }

    private Playlist savePlaylist(User owner, String title) {
        return transactionTemplate.execute(status -> {
            User managedOwner = entityManager.find(User.class, owner.getId());
            Playlist playlist = Playlist.create(managedOwner, title, title + " 설명");
            entityManager.persist(playlist);
            entityManager.flush();
            return playlist;
        });
    }

    private Content saveContent(String title, Instant deletedAt) {
        return transactionTemplate.execute(status -> {
            Content content =
                    Content.createManual(
                            ContentType.movie,
                            title,
                            title + " 설명",
                            "https://cdn.mopl.test/" + title + ".png",
                            Set.of("SF"));
            if (deletedAt != null) {
                ReflectionTestUtils.setField(content, "deletedAt", deletedAt);
            }
            entityManager.persist(content);
            entityManager.flush();
            return content;
        });
    }

    private void addMapping(UUID playlistId, UUID contentId) {
        transactionTemplate.executeWithoutResult(status -> {
            Playlist playlist = entityManager.find(Playlist.class, playlistId);
            Content content = entityManager.find(Content.class, contentId);
            entityManager.persist(PlaylistContent.of(playlist, content));
            entityManager.flush();
        });
    }

    private LoginUser loginUser(User user) {
        return new LoginUser(user.getId(), user.getEmail(), Role.USER);
    }

    @Test
    @DisplayName("소유자가 콘텐츠를 추가하면 204와 알림 이벤트를 발행하고, 삭제하면 해당 매핑만 제거된다")
    void addAndRemoveContent_worksAndPublishesEvent() throws Exception {
        User owner = saveUser("pc-owner@mopl.test", "작성자");
        Playlist myPlaylist = savePlaylist(owner, "SF 모음");
        Playlist otherPlaylist = savePlaylist(owner, "다른 플리");
        Content content = saveContent("인터스텔라", null);
        addMapping(otherPlaylist.getId(), content.getId());

        mockMvc.perform(
                        post(
                                        "/api/playlists/{playlistId}/contents/{contentId}",
                                        myPlaylist.getId(),
                                        content.getId())
                                .with(user(loginUser(owner))))
                .andExpect(status().isNoContent());

        List<PlaylistContentAddedEvent> events =
                applicationEvents.stream(PlaylistContentAddedEvent.class).toList();
        assertThat(events).hasSize(1);
        assertThat(events.getFirst().playlistId()).isEqualTo(myPlaylist.getId());
        assertThat(events.getFirst().playlistTitle()).isEqualTo("SF 모음");
        assertThat(events.getFirst().ownerId()).isEqualTo(owner.getId());
        assertThat(events.getFirst().contentId()).isEqualTo(content.getId());
        assertThat(events.getFirst().contentTitle()).isEqualTo("인터스텔라");

        mockMvc.perform(get("/api/playlists/{id}", myPlaylist.getId()).with(user(loginUser(owner))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contents.length()").value(1))
                .andExpect(jsonPath("$.contents[0].id").value(content.getId().toString()));

        mockMvc.perform(
                        delete(
                                        "/api/playlists/{playlistId}/contents/{contentId}",
                                        myPlaylist.getId(),
                                        content.getId())
                                .with(user(loginUser(owner))))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/playlists/{id}", myPlaylist.getId()).with(user(loginUser(owner))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contents.length()").value(0));

        assertThat(
                        jdbcTemplate.queryForObject(
                                "SELECT count(*) FROM contents WHERE id = ?",
                                Long.class,
                                content.getId()))
                .isEqualTo(1L);
        assertThat(
                        jdbcTemplate.queryForObject(
                                "SELECT count(*) FROM playlist_contents WHERE playlist_id = ?",
                                Long.class,
                                otherPlaylist.getId()))
                .isEqualTo(1L);
    }

    @Test
    @DisplayName("콘텐츠 추가 시 중복은 400, 비로그인은 401, 타인은 403, 없는 플리·없는/삭제된 콘텐츠는 404다")
    void addContent_guardsAndErrorCases() throws Exception {
        User owner = saveUser("add-owner@mopl.test", "소유자");
        User other = saveUser("add-other@mopl.test", "타인");
        Playlist playlist = savePlaylist(owner, "내 플리");
        Content existing = saveContent("이미추가된영화", null);
        Content another = saveContent("새영화", null);
        Content deleted = saveContent("삭제된영화", Instant.parse("2027-01-01T00:00:00Z"));
        addMapping(playlist.getId(), existing.getId());

        mockMvc.perform(
                        post(
                                        "/api/playlists/{playlistId}/contents/{contentId}",
                                        playlist.getId(),
                                        existing.getId())
                                .with(user(loginUser(owner))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(
                        post(
                                "/api/playlists/{playlistId}/contents/{contentId}",
                                playlist.getId(),
                                another.getId()))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(
                        post(
                                        "/api/playlists/{playlistId}/contents/{contentId}",
                                        playlist.getId(),
                                        another.getId())
                                .with(user(loginUser(other))))
                .andExpect(status().isForbidden());

        mockMvc.perform(
                        post(
                                        "/api/playlists/{playlistId}/contents/{contentId}",
                                        UUID.randomUUID(),
                                        another.getId())
                                .with(user(loginUser(owner))))
                .andExpect(status().isNotFound());

        mockMvc.perform(
                        post(
                                        "/api/playlists/{playlistId}/contents/{contentId}",
                                        playlist.getId(),
                                        UUID.randomUUID())
                                .with(user(loginUser(owner))))
                .andExpect(status().isNotFound());

        mockMvc.perform(
                        post(
                                        "/api/playlists/{playlistId}/contents/{contentId}",
                                        playlist.getId(),
                                        deleted.getId())
                                .with(user(loginUser(owner))))
                .andExpect(status().isNotFound());

        assertThat(applicationEvents.stream(PlaylistContentAddedEvent.class).toList()).isEmpty();
    }

    @Test
    @DisplayName("콘텐츠 삭제 시 비로그인은 401, 타인은 403, 없는 플리·미연결/재삭제는 404다")
    void removeContent_guardsAndErrorCases() throws Exception {
        User owner = saveUser("rem-owner@mopl.test", "삭제소유자");
        User other = saveUser("rem-other@mopl.test", "삭제타인");
        Playlist playlist = savePlaylist(owner, "삭제 플리");
        Content linked = saveContent("연결된영화", null);
        Content unlinked = saveContent("안연결영화", null);
        addMapping(playlist.getId(), linked.getId());

        mockMvc.perform(
                        delete(
                                "/api/playlists/{playlistId}/contents/{contentId}",
                                playlist.getId(),
                                linked.getId()))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(
                        delete(
                                        "/api/playlists/{playlistId}/contents/{contentId}",
                                        playlist.getId(),
                                        linked.getId())
                                .with(user(loginUser(other))))
                .andExpect(status().isForbidden());

        assertThat(
                        jdbcTemplate.queryForObject(
                                "SELECT count(*) FROM playlist_contents WHERE playlist_id = ?",
                                Long.class,
                                playlist.getId()))
                .isEqualTo(1L);

        mockMvc.perform(
                        delete(
                                        "/api/playlists/{playlistId}/contents/{contentId}",
                                        UUID.randomUUID(),
                                        linked.getId())
                                .with(user(loginUser(owner))))
                .andExpect(status().isNotFound());

        mockMvc.perform(
                        delete(
                                        "/api/playlists/{playlistId}/contents/{contentId}",
                                        playlist.getId(),
                                        unlinked.getId())
                                .with(user(loginUser(owner))))
                .andExpect(status().isNotFound());

        mockMvc.perform(
                        delete(
                                        "/api/playlists/{playlistId}/contents/{contentId}",
                                        playlist.getId(),
                                        linked.getId())
                                .with(user(loginUser(owner))))
                .andExpect(status().isNoContent());

        mockMvc.perform(
                        delete(
                                        "/api/playlists/{playlistId}/contents/{contentId}",
                                        playlist.getId(),
                                        linked.getId())
                                .with(user(loginUser(owner))))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("같은 콘텐츠를 동시에 2번 추가해도 500 없이 204와 400으로 처리되고 이벤트는 1회만 발행된다")
    void addContent_concurrentDuplicateReturns204And400() throws Exception {
        User owner = saveUser("conc-add@mopl.test", "동시추가유저");
        Playlist playlist = savePlaylist(owner, "동시 추가 플리");
        Content content = saveContent("동시영화", null);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch start = new CountDownLatch(1);

            Future<Integer> first =
                    executor.submit(() -> {
                        ready.countDown();
                        start.await();
                        return mockMvc.perform(
                                        post(
                                                        "/api/playlists/{playlistId}/contents/{contentId}",
                                                        playlist.getId(),
                                                        content.getId())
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
                                        post(
                                                        "/api/playlists/{playlistId}/contents/{contentId}",
                                                        playlist.getId(),
                                                        content.getId())
                                                .with(user(loginUser(owner))))
                                .andReturn()
                                .getResponse()
                                .getStatus();
                    });

            ready.await();
            start.countDown();
            assertThat(List.of(first.get(), second.get())).containsExactlyInAnyOrder(204, 400);
            assertThat(
                            jdbcTemplate.queryForObject(
                                    "SELECT count(*) FROM playlist_contents WHERE playlist_id = ? AND content_id = ?",
                                    Long.class,
                                    playlist.getId(),
                                    content.getId()))
                    .isEqualTo(1L);
            assertThat(applicationEvents.stream(PlaylistContentAddedEvent.class).toList())
                    .hasSize(1);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    @DisplayName("같은 콘텐츠를 동시에 2번 삭제해도 500 없이 204와 404로 처리된다")
    void removeContent_concurrentDeletesReturn204And404() throws Exception {
        User owner = saveUser("conc-rem@mopl.test", "동시삭제유저");
        Playlist playlist = savePlaylist(owner, "동시 삭제 플리");
        Content content = saveContent("동시삭제영화", null);
        addMapping(playlist.getId(), content.getId());
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch start = new CountDownLatch(1);

            Future<Integer> first =
                    executor.submit(() -> {
                        ready.countDown();
                        start.await();
                        return mockMvc.perform(
                                        delete(
                                                        "/api/playlists/{playlistId}/contents/{contentId}",
                                                        playlist.getId(),
                                                        content.getId())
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
                                        delete(
                                                        "/api/playlists/{playlistId}/contents/{contentId}",
                                                        playlist.getId(),
                                                        content.getId())
                                                .with(user(loginUser(owner))))
                                .andReturn()
                                .getResponse()
                                .getStatus();
                    });

            ready.await();
            start.countDown();
            assertThat(List.of(first.get(), second.get())).containsExactlyInAnyOrder(204, 404);
            assertThat(
                            jdbcTemplate.queryForObject(
                                    "SELECT count(*) FROM playlist_contents WHERE playlist_id = ?",
                                    Long.class,
                                    playlist.getId()))
                    .isZero();
        } finally {
            executor.shutdownNow();
        }
    }
}
