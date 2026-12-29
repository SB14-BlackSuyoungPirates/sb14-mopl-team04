package com.sprint.mopl.playlist;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.sprint.mopl.content.domain.Content;
import com.sprint.mopl.global.security.LoginUser;
import com.sprint.mopl.global.type.ContentType;
import com.sprint.mopl.global.type.Role;
import com.sprint.mopl.playlist.domain.Playlist;
import com.sprint.mopl.playlist.domain.PlaylistContent;
import com.sprint.mopl.playlist.domain.Subscription;
import com.sprint.mopl.support.DatabaseCleaner;
import com.sprint.mopl.support.IntegrationTest;
import com.sprint.mopl.user.domain.User;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

@IntegrationTest
@AutoConfigureMockMvc
class PlaylistQueryIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private EntityManager entityManager;
    @Autowired private TransactionTemplate transactionTemplate;
    @Autowired private DatabaseCleaner databaseCleaner;

    @AfterEach
    void tearDown() {
        databaseCleaner.clean();
    }

    private User saveUser(String email, String name, String profileImageUrl) {
        return transactionTemplate.execute(status -> {
            User user = User.createSocial(email, name, profileImageUrl);
            entityManager.persist(user);
            entityManager.flush();
            return user;
        });
    }

    private Playlist savePlaylist(
            User owner, String title, String description, long subscriberCount, Instant updatedAt) {
        return transactionTemplate.execute(status -> {
            User managedOwner = entityManager.find(User.class, owner.getId());
            Playlist playlist = BeanUtils.instantiateClass(Playlist.class);
            ReflectionTestUtils.setField(playlist, "owner", managedOwner);
            ReflectionTestUtils.setField(playlist, "title", title);
            ReflectionTestUtils.setField(playlist, "description", description);
            ReflectionTestUtils.setField(playlist, "subscriberCount", subscriberCount);
            entityManager.persist(playlist);
            entityManager.flush();
            if (updatedAt != null) {
                entityManager
                        .createNativeQuery(
                                "UPDATE playlists SET updated_at = :updatedAt WHERE id = :id")
                        .setParameter("updatedAt", updatedAt)
                        .setParameter("id", playlist.getId())
                        .executeUpdate();
            }
            return playlist;
        });
    }

    private Content saveContent(String title, Set<String> tags, Instant deletedAt) {
        return transactionTemplate.execute(status -> {
            Content content =
                    Content.createManual(
                            ContentType.movie,
                            title,
                            title + " 설명",
                            "https://cdn.mopl.test/" + title + ".png",
                            tags);
            if (deletedAt != null) {
                ReflectionTestUtils.setField(content, "deletedAt", deletedAt);
            }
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

    private MockHttpServletRequestBuilder listPlaylists(User me, String sortBy) {
        return get("/api/playlists")
                .param("limit", "20")
                .param("sortBy", sortBy)
                .param("sortDirection", "DESCENDING")
                .with(user(loginUser(me)));
    }

    @Test
    @DisplayName("GET /api/playlists/{id} — 소유자 프로필·구독 여부·활성 콘텐츠와 태그를 반환하고 없는 ID는 404다")
    void getPlaylist_returnsDetailAndExcludesDeletedContent() throws Exception {
        User owner = saveUser("owner@mopl.test", "작성자", "https://cdn.mopl.test/owner.png");
        User viewer = saveUser("viewer@mopl.test", "구독자", null);
        Playlist playlist =
                savePlaylist(
                        owner,
                        "주말 영화 모음",
                        "비 오는 날 보기 좋은 영화",
                        7L,
                        Instant.parse("2026-12-28T10:00:00Z"));
        Content activeContent = saveContent("인터스텔라", Set.of("SF", "우주"), null);
        Content deletedContent =
                saveContent("삭제된영화", Set.of("스릴러"), Instant.parse("2026-12-28T09:00:00Z"));
        addContent(playlist.getId(), activeContent.getId());
        addContent(playlist.getId(), deletedContent.getId());
        subscribe(viewer.getId(), playlist.getId());

        mockMvc.perform(get("/api/playlists/{id}", playlist.getId()).with(user(loginUser(viewer))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(playlist.getId().toString()))
                .andExpect(jsonPath("$.owner.userId").value(owner.getId().toString()))
                .andExpect(jsonPath("$.owner.name").value("작성자"))
                .andExpect(
                        jsonPath("$.owner.profileImageUrl")
                                .value("https://cdn.mopl.test/owner.png"))
                .andExpect(jsonPath("$.title").value("주말 영화 모음"))
                .andExpect(jsonPath("$.subscriberCount").value(7))
                .andExpect(jsonPath("$.subscribedByMe").value(true))
                .andExpect(jsonPath("$.contents.length()").value(1))
                .andExpect(jsonPath("$.contents[0].id").value(activeContent.getId().toString()))
                .andExpect(jsonPath("$.contents[0].tags.length()").value(2));

        mockMvc.perform(get("/api/playlists/{id}", playlist.getId()).with(user(loginUser(owner))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subscribedByMe").value(false));

        mockMvc.perform(get("/api/playlists/{id}", UUID.randomUUID()).with(user(loginUser(viewer))))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/playlists — keywordLike·ownerIdEqual·subscriberIdEqual 동적 필터가 동작한다")
    void getPlaylists_dynamicFiltersWork() throws Exception {
        User ownerA = saveUser("owner-a@mopl.test", "유저A", null);
        User ownerB = saveUser("owner-b@mopl.test", "유저B", null);
        User subUser = saveUser("sub@mopl.test", "구독유저", null);

        Instant t = Instant.parse("2026-12-28T10:00:00Z");
        Playlist p1 = savePlaylist(ownerA, "Sci-Fi Classics", "우주 명작 모음", 5L, t);
        Playlist p2 = savePlaylist(ownerB, "힐링 드라마", "잔잔한 sci-fi 감성", 3L, t.plusSeconds(10));
        savePlaylist(ownerB, "스포츠 하이라이트", "축구 명경기", 1L, t.plusSeconds(20));
        subscribe(subUser.getId(), p1.getId());

        mockMvc.perform(listPlaylists(subUser, "updatedAt").param("keywordLike", "SCI-FI"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.totalCount").value(2));

        mockMvc.perform(
                        listPlaylists(subUser, "updatedAt")
                                .param("ownerIdEqual", ownerA.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(p1.getId().toString()))
                .andExpect(jsonPath("$.data[0].subscribedByMe").value(true));

        mockMvc.perform(
                        listPlaylists(subUser, "updatedAt")
                                .param("subscriberIdEqual", subUser.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(p1.getId().toString()));

        mockMvc.perform(
                        listPlaylists(subUser, "updatedAt")
                                .param("keywordLike", "감성")
                                .param("ownerIdEqual", ownerB.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(p2.getId().toString()));
    }

    @Test
    @DisplayName("GET /api/playlists — updatedAt 및 subscribeCount 커서(동일 값 idAfter 포함) 연속성이 보장된다")
    void getPlaylists_cursorPaginationForUpdatedAtAndSubscribeCount() throws Exception {
        User owner = saveUser("cursor-owner@mopl.test", "커서작성자", null);
        Instant sameTime = Instant.parse("2026-12-28T12:00:00Z");
        List<UUID> expectedIds = new ArrayList<>();

        long[] counts = {10L, 10L, 5L, 5L, 1L};
        for (int i = 0; i < 5; i++) {
            Instant updatedAt = (i < 2) ? sameTime : sameTime.plusSeconds(i);
            Playlist p = savePlaylist(owner, "플리 " + i, "설명 " + i, counts[i], updatedAt);
            expectedIds.add(p.getId());
        }

        List<UUID> collectedBySub = new ArrayList<>();
        String cursor = null;
        String idAfter = null;
        boolean hasNext = true;
        int pages = 0;

        while (hasNext) {
            var req =
                    get("/api/playlists")
                            .param("limit", "2")
                            .param("sortBy", "subscribeCount")
                            .param("sortDirection", "DESCENDING")
                            .with(user(loginUser(owner)));
            if (cursor != null) {
                req.param("cursor", cursor);
            }
            if (idAfter != null) {
                req.param("idAfter", idAfter);
            }

            String json =
                    mockMvc.perform(req)
                            .andExpect(status().isOk())
                            .andExpect(jsonPath("$.sortBy").value("subscribeCount"))
                            .andExpect(jsonPath("$.totalCount").value(5))
                            .andReturn()
                            .getResponse()
                            .getContentAsString();

            List<String> pageIds = JsonPath.read(json, "$.data[*].id");
            pageIds.forEach(id -> collectedBySub.add(UUID.fromString(id)));
            hasNext = JsonPath.read(json, "$.hasNext");
            cursor = JsonPath.read(json, "$.nextCursor");
            idAfter = JsonPath.read(json, "$.nextIdAfter");
            pages++;
        }

        assertThat(pages).isEqualTo(3);
        assertThat(cursor).isNull();
        assertThat(idAfter).isNull();
        assertThat(collectedBySub).hasSize(5);
        assertThat(new HashSet<>(collectedBySub)).isEqualTo(Set.copyOf(expectedIds));

        String ascSubJson =
                mockMvc.perform(
                                get("/api/playlists")
                                        .param("limit", "5")
                                        .param("sortBy", "subscribeCount")
                                        .param("sortDirection", "ASCENDING")
                                        .with(user(loginUser(owner))))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.sortBy").value("subscribeCount"))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        List<String> ascSubIds = JsonPath.read(ascSubJson, "$.data[*].id");
        assertThat(ascSubIds.stream().map(UUID::fromString).toList())
                .isEqualTo(collectedBySub.reversed());

        List<UUID> collectedByUpdatedAt = new ArrayList<>();
        cursor = null;
        idAfter = null;
        hasNext = true;
        while (hasNext) {
            var req =
                    get("/api/playlists")
                            .param("limit", "2")
                            .param("sortBy", "updatedAt")
                            .param("sortDirection", "DESCENDING")
                            .with(user(loginUser(owner)));
            if (cursor != null) {
                req.param("cursor", cursor);
            }
            if (idAfter != null) {
                req.param("idAfter", idAfter);
            }
            String json =
                    mockMvc.perform(req)
                            .andExpect(status().isOk())
                            .andExpect(jsonPath("$.sortBy").value("updatedAt"))
                            .andReturn()
                            .getResponse()
                            .getContentAsString();
            List<String> pageIds = JsonPath.read(json, "$.data[*].id");
            pageIds.forEach(id -> collectedByUpdatedAt.add(UUID.fromString(id)));
            hasNext = JsonPath.read(json, "$.hasNext");
            cursor = JsonPath.read(json, "$.nextCursor");
            idAfter = JsonPath.read(json, "$.nextIdAfter");
        }
        assertThat(collectedByUpdatedAt).hasSize(5);
        assertThat(new HashSet<>(collectedByUpdatedAt)).isEqualTo(Set.copyOf(expectedIds));
    }

    @Test
    @DisplayName("GET /api/playlists — 필수 파라미터 누락 및 잘못된 cursor·sortBy·limit은 400을 반환한다")
    void getPlaylists_invalidOrMissingParamsReturnBadRequest() throws Exception {
        User me = saveUser("invalid-pl@mopl.test", "검증유저", null);

        mockMvc.perform(
                        get("/api/playlists")
                                .param("sortBy", "updatedAt")
                                .param("sortDirection", "DESCENDING")
                                .with(user(loginUser(me))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(
                        get("/api/playlists")
                                .param("limit", "20")
                                .param("sortDirection", "DESCENDING")
                                .with(user(loginUser(me))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(
                        get("/api/playlists")
                                .param("limit", "20")
                                .param("sortBy", "   ")
                                .param("sortDirection", "DESCENDING")
                                .with(user(loginUser(me))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(
                        get("/api/playlists")
                                .param("limit", "20")
                                .param("sortBy", "updatedAt")
                                .with(user(loginUser(me))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(listPlaylists(me, "subscriberCount")).andExpect(status().isBadRequest());

        mockMvc.perform(listPlaylists(me, "updatedAt").param("cursor", "not-a-date"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(listPlaylists(me, "subscribeCount").param("cursor", "not-a-number"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(
                        listPlaylists(me, "updatedAt")
                                .param("idAfter", UUID.randomUUID().toString()))
                .andExpect(status().isBadRequest());

        mockMvc.perform(
                        get("/api/playlists")
                                .param("limit", "0")
                                .param("sortBy", "updatedAt")
                                .param("sortDirection", "DESCENDING")
                                .with(user(loginUser(me))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(
                        get("/api/playlists")
                                .param("limit", "101")
                                .param("sortBy", "updatedAt")
                                .param("sortDirection", "DESCENDING")
                                .with(user(loginUser(me))))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("비로그인 조회·빈 검색 결과·태그가 없는 콘텐츠도 정상 반환된다")
    void getPlaylists_anonymousEmptyResultAndTaglessContent() throws Exception {
        User owner = saveUser("anon-owner@mopl.test", "작성자", null);
        Playlist playlist =
                savePlaylist(owner, "태그없는 플리", "설명", 0L, Instant.parse("2026-12-28T15:00:00Z"));
        Content taglessContent = saveContent("태그없는영화", Set.of(), null);
        addContent(playlist.getId(), taglessContent.getId());

        mockMvc.perform(get("/api/playlists/{id}", playlist.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subscribedByMe").value(false))
                .andExpect(jsonPath("$.contents.length()").value(1))
                .andExpect(jsonPath("$.contents[0].id").value(taglessContent.getId().toString()))
                .andExpect(jsonPath("$.contents[0].tags.length()").value(0));

        mockMvc.perform(
                        get("/api/playlists")
                                .param("limit", "20")
                                .param("sortBy", "updatedAt")
                                .param("sortDirection", "DESCENDING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].subscribedByMe").value(false));

        mockMvc.perform(
                        get("/api/playlists")
                                .param("keywordLike", "존재하지않는키워드")
                                .param("limit", "20")
                                .param("sortBy", "updatedAt")
                                .param("sortDirection", "DESCENDING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0))
                .andExpect(jsonPath("$.totalCount").value(0))
                .andExpect(jsonPath("$.hasNext").value(false))
                .andExpect(jsonPath("$.nextCursor").doesNotExist());
    }
}
