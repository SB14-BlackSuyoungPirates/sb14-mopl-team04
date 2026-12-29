package com.sprint.mopl.dm.adapter.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sprint.mopl.dm.application.required.DmUserReader;
import com.sprint.mopl.dm.domain.Conversation;
import com.sprint.mopl.dm.domain.Conversation.UserIdPair;
import com.sprint.mopl.support.RepositoryTest;
import com.sprint.mopl.user.domain.User;
import jakarta.persistence.EntityManager;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

@RepositoryTest
@Import(DmUserPersistenceAdapter.class)
class ConversationJpaRepositoryTest {
    @Autowired private ConversationJpaRepository conversationJpaRepository;
    @Autowired private DmUserReader dmUserReader;
    @Autowired private EntityManager entityManager;

    private User persistUser(String email, String name) {
        User user = BeanUtils.instantiateClass(User.class);
        ReflectionTestUtils.setField(user, "email", email);
        ReflectionTestUtils.setField(user, "name", name);
        entityManager.persist(user);
        return user;
    }

    @Test
    @DisplayName("대화방 저장 후 정렬된 ID 쌍과 대화방 ID로 참여자 정보까지 함께 조회된다")
    void saveAndFindWithUsers() {
        User userA = persistUser("a@test.com", "유저A");
        User userB = persistUser("b@test.com", "유저B");
        Conversation saved = conversationJpaRepository.save(Conversation.between(userA, userB));

        entityManager.flush();
        entityManager.clear();

        UserIdPair ordered = Conversation.orderUserIds(userB.getId(), userA.getId());
        Optional<Conversation> foundByUsers =
                conversationJpaRepository.findByUser1IdAndUser2Id(
                        ordered.user1Id(), ordered.user2Id());
        Optional<Conversation> foundById =
                conversationJpaRepository.findWithUsersById(saved.getId());

        assertThat(foundByUsers).isPresent();
        assertThat(foundByUsers.get().getId()).isEqualTo(saved.getId());
        assertThat(foundByUsers.get().getUser1().getName()).isNotNull();
        assertThat(foundByUsers.get().getUser2().getName()).isNotNull();

        assertThat(foundById).isPresent();
        assertThat(foundById.get().getId()).isEqualTo(saved.getId());
    }

    @Test
    @DisplayName("같은 두 사용자로 대화방을 중복 저장하면 DB 유니크 제약(DataIntegrityViolationException)이 발생한다")
    void saveDuplicateConversation_throwsDataIntegrityViolation() {
        User userA = persistUser("dup-a@test.com", "중복유저A");
        User userB = persistUser("dup-b@test.com", "중복유저B");
        conversationJpaRepository.saveAndFlush(Conversation.between(userA, userB));

        assertThatThrownBy(() ->
                        conversationJpaRepository.saveAndFlush(Conversation.between(userB, userA)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("DmUserReader는 존재하는 사용자를 반환하고, 없는 ID나 null이면 빈 Optional을 반환한다")
    void dmUserReader_findById() {
        User user = persistUser("reader@test.com", "조회유저");
        entityManager.flush();
        entityManager.clear();

        assertThat(dmUserReader.findById(user.getId()))
                .isPresent()
                .get()
                .extracting(User::getName)
                .isEqualTo("조회유저");
        assertThat(dmUserReader.findById(UUID.randomUUID())).isEmpty();
        assertThat(dmUserReader.findById(null)).isEmpty();
    }
}
