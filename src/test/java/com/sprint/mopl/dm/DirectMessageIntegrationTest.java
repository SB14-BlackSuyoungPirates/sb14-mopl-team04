package com.sprint.mopl.dm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.sprint.mopl.dm.adapter.persistence.DirectMessageJpaRepository;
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
class DirectMessageIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ConversationCommandUseCase conversationCommandUseCase;
    @Autowired private DirectMessageJpaRepository directMessageJpaRepository;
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
            UUID conversationId,
            User sender,
            User receiver,
            String content,
            boolean read,
            Instant createdAt) {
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
            entityManager
                    .createNativeQuery(
                            "UPDATE direct_messages SET created_at = :createdAt WHERE id = :id")
                    .setParameter("createdAt", createdAt)
                    .setParameter("id", message.getId())
                    .executeUpdate();
            ReflectionTestUtils.setField(conversation, "lastMessageId", message.getId());
            entityManager.flush();
            return message;
        });
    }

    private LoginUser loginUser(User user) {
        return new LoginUser(user.getId(), user.getEmail(), Role.USER);
    }

    private MockHttpServletRequestBuilder listMessages(UUID conversationId, User me) {
        return get("/api/conversations/{conversationId}/direct-messages", conversationId)
                .param("limit", "20")
                .param("sortBy", "createdAt")
                .param("sortDirection", "DESCENDING")
                .with(user(loginUser(me)));
    }

    @Test
    @DisplayName(
            "GET /api/conversations/{id}/direct-messages — 빈 방 조회 및 커서 연속성(동일 시각 idAfter 포함)이 보장된다")
    void getMessages_emptyAndCursorPaginationContinuity() throws Exception {
        User me = saveUser("dm-list-me@mopl.test", "나");
        User partner = saveUser("dm-list-partner@mopl.test", "상대");
        ConversationDto room =
                conversationCommandUseCase.create(
                        me.getId(), new ConversationCreateRequest(partner.getId()));

        mockMvc.perform(listMessages(room.id(), me))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0))
                .andExpect(jsonPath("$.totalCount").value(0))
                .andExpect(jsonPath("$.hasNext").value(false))
                .andExpect(jsonPath("$.nextCursor").doesNotExist())
                .andExpect(jsonPath("$.nextIdAfter").doesNotExist());

        Instant sameTime = Instant.parse("2026-12-27T10:00:00Z");
        List<UUID> expectedIds = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            Instant createdAt = (i < 2) ? sameTime : sameTime.plusSeconds(i);
            DirectMessage msg =
                    saveDirectMessage(room.id(), partner, me, "메시지 " + i, false, createdAt);
            expectedIds.add(msg.getId());
        }

        List<UUID> collectedDesc = new ArrayList<>();
        String cursor = null;
        String idAfter = null;
        boolean hasNext = true;
        int pages = 0;

        while (hasNext) {
            var requestBuilder =
                    get("/api/conversations/{conversationId}/direct-messages", room.id())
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

        String ascJson =
                mockMvc.perform(
                                get(
                                                "/api/conversations/{conversationId}/direct-messages",
                                                room.id())
                                        .param("limit", "5")
                                        .param("sortBy", "createdAt")
                                        .param("sortDirection", "ASCENDING")
                                        .with(user(loginUser(me))))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.hasNext").value(false))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        List<String> ascIds = JsonPath.read(ascJson, "$.data[*].id");
        List<UUID> collectedAsc = ascIds.stream().map(UUID::fromString).toList();
        assertThat(collectedAsc).isEqualTo(collectedDesc.reversed());
    }

    @Test
    @DisplayName(
            "GET /api/conversations/{id}/direct-messages — 미인증 401, 비참여자 403, 없는 방 404, 잘못된 파라미터 400")
    void getMessages_authAndValidationErrors() throws Exception {
        User me = saveUser("dm-auth-me@mopl.test", "나");
        User partner = saveUser("dm-auth-partner@mopl.test", "상대");
        User outsider = saveUser("dm-auth-outsider@mopl.test", "제3자");
        ConversationDto room =
                conversationCommandUseCase.create(
                        me.getId(), new ConversationCreateRequest(partner.getId()));

        mockMvc.perform(
                        get("/api/conversations/{conversationId}/direct-messages", room.id())
                                .param("limit", "20")
                                .param("sortBy", "createdAt")
                                .param("sortDirection", "DESCENDING"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(listMessages(room.id(), outsider)).andExpect(status().isForbidden());

        mockMvc.perform(listMessages(UUID.randomUUID(), me)).andExpect(status().isNotFound());

        mockMvc.perform(
                        get("/api/conversations/{conversationId}/direct-messages", room.id())
                                .param("sortBy", "createdAt")
                                .param("sortDirection", "DESCENDING")
                                .with(user(loginUser(me))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(
                        get("/api/conversations/{conversationId}/direct-messages", room.id())
                                .param("limit", "20")
                                .param("sortDirection", "DESCENDING")
                                .with(user(loginUser(me))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(
                        get("/api/conversations/{conversationId}/direct-messages", room.id())
                                .param("limit", "20")
                                .param("sortBy", "   ")
                                .param("sortDirection", "DESCENDING")
                                .with(user(loginUser(me))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(
                        get("/api/conversations/{conversationId}/direct-messages", room.id())
                                .param("limit", "20")
                                .param("sortBy", "createdAt")
                                .with(user(loginUser(me))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(listMessages(room.id(), me).param("cursor", "invalid-date"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(listMessages(room.id(), me).param("idAfter", UUID.randomUUID().toString()))
                .andExpect(status().isBadRequest());

        mockMvc.perform(
                        get("/api/conversations/{conversationId}/direct-messages", room.id())
                                .param("limit", "20")
                                .param("sortBy", "unknown")
                                .param("sortDirection", "DESCENDING")
                                .with(user(loginUser(me))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(
                        get("/api/conversations/{conversationId}/direct-messages", room.id())
                                .param("limit", "0")
                                .param("sortBy", "createdAt")
                                .param("sortDirection", "DESCENDING")
                                .with(user(loginUser(me))))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /read — 기준 메시지 이전의 미읽음 메시지를 일괄 읽음 처리하고 재입장 시 hasUnread=false를 유지한다")
    void markAsRead_marksUpToTargetAndPersistsOnReentry() throws Exception {
        User me = saveUser("read-me@mopl.test", "나");
        User partner = saveUser("read-partner@mopl.test", "상대");
        ConversationDto room =
                conversationCommandUseCase.create(
                        me.getId(), new ConversationCreateRequest(partner.getId()));

        Instant base = Instant.parse("2026-12-27T11:00:00Z");
        DirectMessage msg1 = saveDirectMessage(room.id(), partner, me, "첫째", false, base);
        DirectMessage msg2 =
                saveDirectMessage(room.id(), partner, me, "둘째", false, base.plusSeconds(10));
        DirectMessage msg3 =
                saveDirectMessage(room.id(), partner, me, "셋째", false, base.plusSeconds(20));

        mockMvc.perform(
                        post(
                                        "/api/conversations/{conversationId}/direct-messages/{directMessageId}/read",
                                        room.id(),
                                        msg2.getId())
                                .with(user(loginUser(me))))
                .andExpect(status().isOk());

        assertThat(directMessageJpaRepository.findById(msg1.getId()).orElseThrow().isRead())
                .isTrue();
        assertThat(directMessageJpaRepository.findById(msg2.getId()).orElseThrow().isRead())
                .isTrue();
        assertThat(directMessageJpaRepository.findById(msg3.getId()).orElseThrow().isRead())
                .isFalse();

        mockMvc.perform(
                        post(
                                        "/api/conversations/{conversationId}/direct-messages/{directMessageId}/read",
                                        room.id(),
                                        msg3.getId())
                                .with(user(loginUser(me))))
                .andExpect(status().isOk());

        mockMvc.perform(
                        post(
                                        "/api/conversations/{conversationId}/direct-messages/{directMessageId}/read",
                                        room.id(),
                                        msg3.getId())
                                .with(user(loginUser(me))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/conversations/{id}", room.id()).with(user(loginUser(me))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasUnread").value(false));
    }

    @Test
    @DisplayName("POST /read — 발신자 본인 메시지 ID로 호출해도 200 OK를 반환하고 이전 상대 미읽음 메시지를 일괄 읽음 처리한다")
    void markAsRead_bySenderOwnMessageReturnsOkAndMarksPriorPartnerUnread() throws Exception {
        User me = saveUser("sender-me@mopl.test", "나");
        User partner = saveUser("sender-partner@mopl.test", "상대");
        ConversationDto room =
                conversationCommandUseCase.create(
                        me.getId(), new ConversationCreateRequest(partner.getId()));

        Instant base = Instant.parse("2026-12-27T12:00:00Z");
        DirectMessage partnerMsg1 = saveDirectMessage(room.id(), partner, me, "상대1", false, base);
        DirectMessage partnerMsg2 =
                saveDirectMessage(room.id(), partner, me, "상대2", false, base.plusSeconds(10));
        DirectMessage myLastMsg =
                saveDirectMessage(room.id(), me, partner, "내 마지막 답장", false, base.plusSeconds(20));

        mockMvc.perform(
                        post(
                                        "/api/conversations/{conversationId}/direct-messages/{directMessageId}/read",
                                        room.id(),
                                        myLastMsg.getId())
                                .with(user(loginUser(me))))
                .andExpect(status().isOk());

        assertThat(directMessageJpaRepository.findById(partnerMsg1.getId()).orElseThrow().isRead())
                .isTrue();
        assertThat(directMessageJpaRepository.findById(partnerMsg2.getId()).orElseThrow().isRead())
                .isTrue();
        assertThat(directMessageJpaRepository.findById(myLastMsg.getId()).orElseThrow().isRead())
                .isFalse();

        mockMvc.perform(get("/api/conversations/{id}", room.id()).with(user(loginUser(me))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasUnread").value(false));
    }

    @Test
    @DisplayName("POST /read — 미인증 401, 비참여자 403, 없는 방·없는 메시지·다른 방 메시지는 404를 반환한다")
    void markAsRead_accessAndNotFoundErrors() throws Exception {
        User me = saveUser("read-err-me@mopl.test", "나");
        User partner = saveUser("read-err-partner@mopl.test", "상대");
        User other = saveUser("read-err-other@mopl.test", "제3자");

        ConversationDto roomAB =
                conversationCommandUseCase.create(
                        me.getId(), new ConversationCreateRequest(partner.getId()));
        ConversationDto roomAC =
                conversationCommandUseCase.create(
                        me.getId(), new ConversationCreateRequest(other.getId()));

        Instant now = Instant.parse("2026-12-27T13:00:00Z");
        DirectMessage msgInAB = saveDirectMessage(roomAB.id(), partner, me, "AB메시지", false, now);
        DirectMessage msgInAC = saveDirectMessage(roomAC.id(), other, me, "AC메시지", false, now);

        mockMvc.perform(
                        post(
                                "/api/conversations/{conversationId}/direct-messages/{directMessageId}/read",
                                roomAB.id(),
                                msgInAB.getId()))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(
                        post(
                                        "/api/conversations/{conversationId}/direct-messages/{directMessageId}/read",
                                        roomAB.id(),
                                        msgInAB.getId())
                                .with(user(loginUser(other))))
                .andExpect(status().isForbidden());

        mockMvc.perform(
                        post(
                                        "/api/conversations/{conversationId}/direct-messages/{directMessageId}/read",
                                        UUID.randomUUID(),
                                        msgInAB.getId())
                                .with(user(loginUser(me))))
                .andExpect(status().isNotFound());

        mockMvc.perform(
                        post(
                                        "/api/conversations/{conversationId}/direct-messages/{directMessageId}/read",
                                        roomAB.id(),
                                        UUID.randomUUID())
                                .with(user(loginUser(me))))
                .andExpect(status().isNotFound());

        mockMvc.perform(
                        post(
                                        "/api/conversations/{conversationId}/direct-messages/{directMessageId}/read",
                                        roomAB.id(),
                                        msgInAC.getId())
                                .with(user(loginUser(me))))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("POST /read — createdAt이 같은 DM이 여러 건이면 기준 메시지 ID 이후 DM은 미읽음으로 남는다")
    void markAsRead_sameCreatedAtRespectsMessageIdOrder() throws Exception {
        User me = saveUser("same-time-me@mopl.test", "나");
        User partner = saveUser("same-time-partner@mopl.test", "상대");
        ConversationDto room =
                conversationCommandUseCase.create(
                        me.getId(), new ConversationCreateRequest(partner.getId()));

        Instant sameTime = Instant.parse("2026-12-27T14:00:00Z");
        DirectMessage m1 = saveDirectMessage(room.id(), partner, me, "동시1", false, sameTime);
        DirectMessage m2 = saveDirectMessage(room.id(), partner, me, "동시2", false, sameTime);
        DirectMessage m3 = saveDirectMessage(room.id(), partner, me, "동시3", false, sameTime);

        List<DirectMessage> ordered =
                List.of(m1, m2, m3).stream()
                        .sorted((a, b) -> a.getId().toString().compareTo(b.getId().toString()))
                        .toList();
        DirectMessage first = ordered.get(0);
        DirectMessage second = ordered.get(1);
        DirectMessage third = ordered.get(2);

        mockMvc.perform(
                        post(
                                        "/api/conversations/{conversationId}/direct-messages/{directMessageId}/read",
                                        room.id(),
                                        second.getId())
                                .with(user(loginUser(me))))
                .andExpect(status().isOk());

        assertThat(directMessageJpaRepository.findById(first.getId()).orElseThrow().isRead())
                .isTrue();
        assertThat(directMessageJpaRepository.findById(second.getId()).orElseThrow().isRead())
                .isTrue();
        assertThat(directMessageJpaRepository.findById(third.getId()).orElseThrow().isRead())
                .isFalse();
        mockMvc.perform(get("/api/conversations/{id}", room.id()).with(user(loginUser(me))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasUnread").value(true));

        mockMvc.perform(
                        post(
                                        "/api/conversations/{conversationId}/direct-messages/{directMessageId}/read",
                                        room.id(),
                                        third.getId())
                                .with(user(loginUser(me))))
                .andExpect(status().isOk());

        assertThat(directMessageJpaRepository.findById(third.getId()).orElseThrow().isRead())
                .isTrue();
        mockMvc.perform(get("/api/conversations/{id}", room.id()).with(user(loginUser(me))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasUnread").value(false));
    }
}
