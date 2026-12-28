package com.sprint.mopl.dm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.sprint.mopl.dm.adapter.web.dto.request.ConversationCreateRequest;
import com.sprint.mopl.dm.adapter.web.dto.response.ConversationDto;
import com.sprint.mopl.dm.application.provided.command.ConversationCommandUseCase;
import com.sprint.mopl.dm.domain.Conversation;
import com.sprint.mopl.dm.domain.DirectMessage;
import com.sprint.mopl.global.security.LoginUser;
import com.sprint.mopl.global.type.Role;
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
class ConversationListIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ConversationCommandUseCase conversationCommandUseCase;
    @Autowired private EntityManager entityManager;
    @Autowired private TransactionTemplate transactionTemplate;
    @Autowired private DatabaseCleaner databaseCleaner;

    @AfterEach
    void tearDown() {
        databaseCleaner.clean();
    }

    private User saveUser(String email, String name) {
        return transactionTemplate.execute(status -> {
            User user = BeanUtils.instantiateClass(User.class);
            ReflectionTestUtils.setField(user, "email", email);
            ReflectionTestUtils.setField(user, "name", name);
            entityManager.persist(user);
            entityManager.flush();
            return user;
        });
    }

    private DirectMessage saveDirectMessage(
            UUID conversationId, User sender, User receiver, String content, boolean read) {
        return transactionTemplate.execute(status -> {
            Conversation conversation = entityManager.find(Conversation.class, conversationId);
            DirectMessage message = BeanUtils.instantiateClass(DirectMessage.class);
            ReflectionTestUtils.setField(message, "conversation", conversation);
            ReflectionTestUtils.setField(message, "sender", sender);
            ReflectionTestUtils.setField(message, "receiver", receiver);
            ReflectionTestUtils.setField(message, "content", content);
            ReflectionTestUtils.setField(message, "read", read);
            entityManager.persist(message);
            entityManager.flush();
            ReflectionTestUtils.setField(conversation, "lastMessageId", message.getId());
            entityManager.flush();
            return message;
        });
    }

    private void updateCreatedAt(UUID conversationId, Instant createdAt) {
        transactionTemplate.executeWithoutResult(status ->
                entityManager
                        .createNativeQuery(
                                "UPDATE conversations SET created_at = :createdAt WHERE id = :id")
                        .setParameter("createdAt", createdAt)
                        .setParameter("id", conversationId)
                        .executeUpdate());
    }

    private LoginUser loginUser(User user) {
        return new LoginUser(user.getId(), user.getEmail(), Role.USER);
    }

    private MockHttpServletRequestBuilder listConversations(User me) {
        return get("/api/conversations")
                .param("limit", "20")
                .param("sortBy", "createdAt")
                .param("sortDirection", "DESCENDING")
                .with(user(loginUser(me)));
    }

    @Test
    @DisplayName("GET /api/conversations — 본인 참여 방만 조회되고 상대방 이름·이메일 대소문자 무시 검색이 동작한다")
    void getConversations_filtersByParticipantAndKeywordIgnoreCase() throws Exception {
        User me = saveUser("meuser@mopl.test", "MeUser");
        User alice = saveUser("alice@mopl.test", "AliceKim");
        User bob = saveUser("bob@mopl.test", "BobPark");
        User charlie = saveUser("charlie@mopl.test", "Charlie");

        ConversationDto roomAlice =
                conversationCommandUseCase.create(
                        me.getId(), new ConversationCreateRequest(alice.getId()));
        ConversationDto roomBob =
                conversationCommandUseCase.create(
                        me.getId(), new ConversationCreateRequest(bob.getId()));
        conversationCommandUseCase.create(
                alice.getId(), new ConversationCreateRequest(charlie.getId()));

        mockMvc.perform(listConversations(me))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.totalCount").value(2))
                .andExpect(jsonPath("$.hasNext").value(false));

        mockMvc.perform(listConversations(me).param("keywordLike", "alice"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.totalCount").value(1))
                .andExpect(jsonPath("$.data[0].id").value(roomAlice.id().toString()))
                .andExpect(jsonPath("$.data[0].with.name").value("AliceKim"));

        mockMvc.perform(listConversations(me).param("keywordLike", "BOB@MOPL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.totalCount").value(1))
                .andExpect(jsonPath("$.data[0].id").value(roomBob.id().toString()));

        mockMvc.perform(listConversations(me).param("keywordLike", "meuser"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0))
                .andExpect(jsonPath("$.totalCount").value(0));
    }

    @Test
    @DisplayName("GET /api/conversations — 각 방의 lastestMessage와 hasUnread가 정확히 계산된다")
    void getConversations_returnsLastestMessageAndHasUnread() throws Exception {
        User me = saveUser("unread-me@mopl.test", "나");
        User senderPartner = saveUser("unread-p1@mopl.test", "안읽음상대");
        User receiverPartner = saveUser("unread-p2@mopl.test", "내가보낸상대");
        User emptyPartner = saveUser("unread-p3@mopl.test", "빈방상대");

        ConversationDto unreadRoom =
                conversationCommandUseCase.create(
                        me.getId(), new ConversationCreateRequest(senderPartner.getId()));
        ConversationDto sentByMeRoom =
                conversationCommandUseCase.create(
                        me.getId(), new ConversationCreateRequest(receiverPartner.getId()));
        ConversationDto emptyRoom =
                conversationCommandUseCase.create(
                        me.getId(), new ConversationCreateRequest(emptyPartner.getId()));

        Instant base = Instant.parse("2026-12-20T10:00:00Z");
        updateCreatedAt(emptyRoom.id(), base);
        updateCreatedAt(sentByMeRoom.id(), base.plusSeconds(10));
        updateCreatedAt(unreadRoom.id(), base.plusSeconds(20));

        DirectMessage receivedMsg =
                saveDirectMessage(unreadRoom.id(), senderPartner, me, "안 읽은 메시지", false);
        DirectMessage sentMsg =
                saveDirectMessage(sentByMeRoom.id(), me, receiverPartner, "내가 보낸 메시지", false);

        mockMvc.perform(listConversations(me))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(3))
                .andExpect(jsonPath("$.data[0].id").value(unreadRoom.id().toString()))
                .andExpect(
                        jsonPath("$.data[0].lastestMessage.id")
                                .value(receivedMsg.getId().toString()))
                .andExpect(jsonPath("$.data[0].lastestMessage.content").value("안 읽은 메시지"))
                .andExpect(jsonPath("$.data[0].hasUnread").value(true))
                .andExpect(jsonPath("$.data[1].id").value(sentByMeRoom.id().toString()))
                .andExpect(
                        jsonPath("$.data[1].lastestMessage.id").value(sentMsg.getId().toString()))
                .andExpect(jsonPath("$.data[1].hasUnread").value(false))
                .andExpect(jsonPath("$.data[2].id").value(emptyRoom.id().toString()))
                .andExpect(jsonPath("$.data[2].lastestMessage").doesNotExist())
                .andExpect(jsonPath("$.data[2].hasUnread").value(false));
    }

    @Test
    @DisplayName("GET /api/conversations — 커서(createdAt + idAfter)로 끝까지 조회해도 중복·누락이 없다")
    void getConversations_cursorPaginationContinuityAndTieBreaker() throws Exception {
        User me = saveUser("cursor-me@mopl.test", "커서유저");
        Instant sameTime = Instant.parse("2026-12-25T12:00:00Z");
        List<UUID> expectedIds = new ArrayList<>();

        for (int i = 0; i < 5; i++) {
            User partner = saveUser("cursor-p" + i + "@mopl.test", "상대" + i);
            ConversationDto room =
                    conversationCommandUseCase.create(
                            me.getId(), new ConversationCreateRequest(partner.getId()));
            Instant createdAt = (i < 2) ? sameTime : sameTime.plusSeconds(i);
            updateCreatedAt(room.id(), createdAt);
            expectedIds.add(room.id());
        }

        List<UUID> collectedDesc = new ArrayList<>();
        String cursor = null;
        String idAfter = null;
        boolean hasNext = true;
        int pages = 0;

        while (hasNext) {
            var requestBuilder =
                    get("/api/conversations")
                            .param("limit", "2")
                            .param("sortBy", "createdAt")
                            .param("sortDirection", "DESCENDING")
                            .with(user(loginUser(me)));
            if (cursor != null) {
                requestBuilder.param("cursor", cursor);
            }
            if (idAfter != null) {
                requestBuilder.param("idAfter", idAfter);
            }

            String json =
                    mockMvc.perform(requestBuilder)
                            .andExpect(status().isOk())
                            .andExpect(jsonPath("$.totalCount").value(5))
                            .andReturn()
                            .getResponse()
                            .getContentAsString();

            List<String> pageIds = JsonPath.read(json, "$.data[*].id");
            pageIds.forEach(id -> collectedDesc.add(UUID.fromString(id)));
            hasNext = JsonPath.read(json, "$.hasNext");
            cursor = JsonPath.read(json, "$.nextCursor");
            idAfter = JsonPath.read(json, "$.nextIdAfter");
            pages++;
        }

        assertThat(pages).isEqualTo(3);
        assertThat(cursor).isNull();
        assertThat(idAfter).isNull();
        assertThat(collectedDesc).hasSize(5);
        assertThat(new HashSet<>(collectedDesc)).isEqualTo(Set.copyOf(expectedIds));

        String ascFirstJson =
                mockMvc.perform(
                                get("/api/conversations")
                                        .param("limit", "5")
                                        .param("sortBy", "createdAt")
                                        .param("sortDirection", "ASCENDING")
                                        .with(user(loginUser(me))))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.hasNext").value(false))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        List<String> ascIds = JsonPath.read(ascFirstJson, "$.data[*].id");
        List<UUID> collectedAsc = ascIds.stream().map(UUID::fromString).toList();
        assertThat(collectedAsc).isEqualTo(collectedDesc.reversed());
    }

    @Test
    @DisplayName("GET /api/conversations — 필수 파라미터 누락 및 잘못된 cursor·idAfter·sortBy·limit은 400을 반환한다")
    void getConversations_invalidOrMissingParamsReturnBadRequest() throws Exception {
        User me = saveUser("invalid@mopl.test", "검증유저");

        mockMvc.perform(
                        get("/api/conversations")
                                .param("sortBy", "createdAt")
                                .param("sortDirection", "DESCENDING")
                                .with(user(loginUser(me))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(
                        get("/api/conversations")
                                .param("limit", "20")
                                .param("sortDirection", "DESCENDING")
                                .with(user(loginUser(me))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(
                        get("/api/conversations")
                                .param("limit", "20")
                                .param("sortBy", "   ")
                                .param("sortDirection", "DESCENDING")
                                .with(user(loginUser(me))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(
                        get("/api/conversations")
                                .param("limit", "20")
                                .param("sortBy", "createdAt")
                                .with(user(loginUser(me))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(listConversations(me).param("cursor", "not-a-date"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(listConversations(me).param("idAfter", UUID.randomUUID().toString()))
                .andExpect(status().isBadRequest());

        mockMvc.perform(
                        get("/api/conversations")
                                .param("limit", "20")
                                .param("sortBy", "unknown")
                                .param("sortDirection", "DESCENDING")
                                .with(user(loginUser(me))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(
                        get("/api/conversations")
                                .param("limit", "0")
                                .param("sortBy", "createdAt")
                                .param("sortDirection", "DESCENDING")
                                .with(user(loginUser(me))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(
                        get("/api/conversations")
                                .param("limit", "101")
                                .param("sortBy", "createdAt")
                                .param("sortDirection", "DESCENDING")
                                .with(user(loginUser(me))))
                .andExpect(status().isBadRequest());
    }
}
