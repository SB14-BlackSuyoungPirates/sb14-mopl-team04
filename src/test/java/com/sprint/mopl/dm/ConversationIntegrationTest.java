package com.sprint.mopl.dm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sprint.mopl.dm.adapter.persistence.ConversationJpaRepository;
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
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

@IntegrationTest
@AutoConfigureMockMvc
class ConversationIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ConversationCommandUseCase conversationCommandUseCase;
    @Autowired private ConversationJpaRepository conversationJpaRepository;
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
            // 대화방의 lastMessageId를 방금 저장한 메시지로 연결
            ReflectionTestUtils.setField(conversation, "lastMessageId", message.getId());
            entityManager.flush();
            return message;
        });
    }

    private LoginUser loginUser(User user) {
        return new LoginUser(user.getId(), user.getEmail(), Role.USER);
    }

    @Test
    @DisplayName("POST /api/conversations — 새 대화방 생성 후 중복 호출해도 같은 방을 200으로 반환한다")
    void createConversation_andReturnExistingOnDuplicate() throws Exception {
        User userA = saveUser("a@mopl.test", "철수");
        User userB = saveUser("b@mopl.test", "영희");
        String requestBody =
                """
                {"withUserId": "%s"}
                """
                        .formatted(userB.getId());

        // 1. 첫 생성 요청 → 200 OK, lastestMessage(오타 원문 유지) null, hasUnread false
        mockMvc.perform(
                        post("/api/conversations")
                                .with(user(loginUser(userA)))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.with.userId").value(userB.getId().toString()))
                .andExpect(jsonPath("$.with.name").value("영희"))
                .andExpect(jsonPath("$.lastestMessage").doesNotExist())
                .andExpect(jsonPath("$.hasUnread").value(false));

        // 2. 반대 방향(영희 → 철수)으로 다시 생성 요청해도 새 방이 생기지 않고 기존 방 1개 유지
        String reverseBody =
                """
                {"withUserId": "%s"}
                """
                        .formatted(userA.getId());
        mockMvc.perform(
                        post("/api/conversations")
                                .with(user(loginUser(userB)))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(reverseBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.with.userId").value(userA.getId().toString()));

        assertThat(conversationJpaRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("POST /api/conversations — 자기 자신과는 400, 존재하지 않는 사용자는 404를 반환한다")
    void createConversation_validationErrors() throws Exception {
        User userA = saveUser("self@mopl.test", "본인");

        // 자기 자신과 대화방 생성 → 400
        mockMvc.perform(
                        post("/api/conversations")
                                .with(user(loginUser(userA)))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"withUserId": "%s"}
                                        """
                                                .formatted(userA.getId())))
                .andExpect(status().isBadRequest());

        // 존재하지 않는 사용자 → 404
        mockMvc.perform(
                        post("/api/conversations")
                                .with(user(loginUser(userA)))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"withUserId": "%s"}
                                        """
                                                .formatted(UUID.randomUUID())))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/conversations/{id} — 참여자는 200, 제3자는 403, 없는 방은 404를 반환한다")
    void getById_accessControl() throws Exception {
        User userA = saveUser("part-a@mopl.test", "참여자A");
        User userB = saveUser("part-b@mopl.test", "참여자B");
        User outsider = saveUser("outsider@mopl.test", "제3자");

        ConversationDto created =
                conversationCommandUseCase.create(
                        userA.getId(), new ConversationCreateRequest(userB.getId()));

        // 참여자 B 조회 → 200 OK, 상대방은 A
        mockMvc.perform(get("/api/conversations/{id}", created.id()).with(user(loginUser(userB))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(created.id().toString()))
                .andExpect(jsonPath("$.with.userId").value(userA.getId().toString()));

        // 비참여자(제3자) 조회 → 403 Forbidden
        mockMvc.perform(
                        get("/api/conversations/{id}", created.id())
                                .with(user(loginUser(outsider))))
                .andExpect(status().isForbidden());

        // 존재하지 않는 대화방 ID → 404 Not Found
        mockMvc.perform(
                        get("/api/conversations/{id}", UUID.randomUUID())
                                .with(user(loginUser(userA))))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/conversations/with — 기존 대화가 없으면 404, 있으면 200을 반환한다")
    void getWithUser_notFoundThenFound() throws Exception {
        User userA = saveUser("with-a@mopl.test", "유저A");
        User userB = saveUser("with-b@mopl.test", "유저B");

        // 아직 대화가 없을 때는 반드시 404 반환 (프론트 1.0.5 자동 생성 트리거 조건)
        mockMvc.perform(
                        get("/api/conversations/with")
                                .param("userId", userB.getId().toString())
                                .with(user(loginUser(userA))))
                .andExpect(status().isNotFound());

        // 대화방 생성 후 조회하면 200 OK
        ConversationDto created =
                conversationCommandUseCase.create(
                        userA.getId(), new ConversationCreateRequest(userB.getId()));

        mockMvc.perform(
                        get("/api/conversations/with")
                                .param("userId", userB.getId().toString())
                                .with(user(loginUser(userA))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(created.id().toString()))
                .andExpect(jsonPath("$.with.userId").value(userB.getId().toString()));
    }

    @Test
    @DisplayName("동시에 두 사용자가 서로 대화방 생성을 요청해도 1개만 생성되고 같은 ID를 반환한다")
    void createConversation_concurrentDuplicateSafe() throws Exception {
        User userA = saveUser("conc-a@mopl.test", "동시유저A");
        User userB = saveUser("conc-b@mopl.test", "동시유저B");

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Future<ConversationDto> futureA =
                    executor.submit(() -> {
                        ready.countDown();
                        start.await();
                        return conversationCommandUseCase.create(
                                userA.getId(), new ConversationCreateRequest(userB.getId()));
                    });
            Future<ConversationDto> futureB =
                    executor.submit(() -> {
                        ready.countDown();
                        start.await();
                        return conversationCommandUseCase.create(
                                userB.getId(), new ConversationCreateRequest(userA.getId()));
                    });

            ready.await();
            start.countDown();

            ConversationDto dtoA = futureA.get();
            ConversationDto dtoB = futureB.get();

            // 두 요청 모두 성공하고, 같은 대화방 ID를 돌려받으며, DB에는 딱 1개만 저장되어야 함
            assertThat(dtoA.id()).isEqualTo(dtoB.id());
            assertThat(conversationJpaRepository.count()).isEqualTo(1);
        }
    }

    @Test
    @DisplayName("필수 파라미터(withUserId, userId)가 누락되면 400을 반환한다")
    void missingRequiredParams_returnsBadRequest() throws Exception {
        User userA = saveUser("valid@mopl.test", "유효성유저");

        // POST /api/conversations 에 withUserId 없이 빈 JSON({}) 전송 → @Valid @NotNull 위반으로 400
        mockMvc.perform(
                        post("/api/conversations")
                                .with(user(loginUser(userA)))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}"))
                .andExpect(status().isBadRequest());

        // GET /api/conversations/with 에 필수 쿼리 파라미터 userId 없이 요청 → 400
        mockMvc.perform(get("/api/conversations/with").with(user(loginUser(userA))))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("메시지가 있는 방은 lastestMessage와 hasUnread를 반환하고, 다른 방 메시지는 차단한다")
    void getById_returnsLastestMessageAndBlocksCrossConversationMessage() throws Exception {
        User userA = saveUser("msg-a@mopl.test", "유저A");
        User userB = saveUser("msg-b@mopl.test", "유저B");
        User userC = saveUser("msg-c@mopl.test", "유저C");

        ConversationDto roomAB =
                conversationCommandUseCase.create(
                        userA.getId(), new ConversationCreateRequest(userB.getId()));
        ConversationDto roomBC =
                conversationCommandUseCase.create(
                        userB.getId(), new ConversationCreateRequest(userC.getId()));

        // A가 B에게 안 읽은(read=false) 메시지 1건 전송
        DirectMessage msgInAB = saveDirectMessage(roomAB.id(), userA, userB, "안녕 영희!", false);

        // B 입장에서 roomAB 조회 → lastestMessage.id, content, hasUnread=true 정확히 반환!
        mockMvc.perform(get("/api/conversations/{id}", roomAB.id()).with(user(loginUser(userB))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastestMessage.id").value(msgInAB.getId().toString()))
                .andExpect(jsonPath("$.lastestMessage.content").value("안녕 영희!"))
                .andExpect(jsonPath("$.hasUnread").value(true));

        // B방(roomBC)의 메시지를 강제로 A방(roomAB)의 lastMessageId로 잘못 연결해 봄
        DirectMessage msgInBC = saveDirectMessage(roomBC.id(), userB, userC, "비밀 메시지", false);
        transactionTemplate.executeWithoutResult(status -> {
            Conversation ab = entityManager.find(Conversation.class, roomAB.id());
            ReflectionTestUtils.setField(ab, "lastMessageId", msgInBC.getId());
            entityManager.flush();
        });

        // roomAB 조회 시 conversationId 불일치로 B방 비밀 메시지는 절대 내려오지 않아야 함!
        mockMvc.perform(get("/api/conversations/{id}", roomAB.id()).with(user(loginUser(userA))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastestMessage").doesNotExist());
    }
}
