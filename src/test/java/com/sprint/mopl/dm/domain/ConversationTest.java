package com.sprint.mopl.dm.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sprint.mopl.dm.domain.exception.DmErrorType;
import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.global.exception.errortype.CommonErrorType;
import com.sprint.mopl.user.domain.User;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

public class ConversationTest {

    private User createUser(UUID id) {
        User user = BeanUtils.instantiateClass(User.class);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    @Test
    @DisplayName("between()은 어떤 순서로 넣어도 문자열 기준 작은 UUID를 user1에 배치한다")
    void between_ordersUsersByUuidString() {
        // given: 문자열 비교 시 smallId < largeId가 확실한 두 UUID 준비
        UUID smallId = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID largeId = UUID.fromString("ffffffff-ffff-ffff-ffff-ffffffffffff");
        User smallUser = createUser(smallId);
        User largeUser = createUser(largeId);

        // when: 큰 ID를 먼저 넣어서 생성해 봄
        Conversation conversation = Conversation.between(largeUser, smallUser);

        // then: 내부적으로 작은 ID가 user1, 큰 ID가 user2로 자동 정렬되어야 함
        assertThat(conversation.getUser1().getId()).isEqualTo(smallId);
        assertThat(conversation.getUser2().getId()).isEqualTo(largeId);
    }

    @Test
    @DisplayName("between()에 자기 자신을 넣으면 INVALID_REQUEST(400) 예외가 발생한다")
    void between_sameUser_throwsInvalidRequest() {
        // given
        UUID sameId = UUID.randomUUID();
        User user = createUser(sameId);

        // when & then: 같은 ID로 대화방 생성 시 400 예외 발생 확인
        assertThatThrownBy(() -> Conversation.between(user, user))
                .isInstanceOf(MoplException.class)
                .extracting("errorType")
                .isEqualTo(CommonErrorType.INVALID_REQUEST);
    }

    @Test
    @DisplayName("isParticipant()는 참여자에게 true, 제3자나 null에게는 false를 반환한다")
    void isParticipant_checksMembership() {
        // given
        User userA = createUser(UUID.randomUUID());
        User userB = createUser(UUID.randomUUID());
        UUID outsiderId = UUID.randomUUID();
        Conversation conversation = Conversation.between(userA, userB);

        // when & then
        assertThat(conversation.isParticipant(userA.getId())).isTrue();
        assertThat(conversation.isParticipant(userB.getId())).isTrue();
        assertThat(conversation.isParticipant(outsiderId)).isFalse();
        assertThat(conversation.isParticipant(null)).isFalse();
    }

    @Test
    @DisplayName("getOtherUser()는 내 ID를 넣으면 상대방을 반환하고, 제3자면 403 예외를 던진다")
    void getOtherUser_returnsPartnerOrThrowsForbidden() {
        // given
        User userA = createUser(UUID.randomUUID());
        User userB = createUser(UUID.randomUUID());
        UUID outsiderId = UUID.randomUUID();
        Conversation conversation = Conversation.between(userA, userB);

        // when & then: A 입장에서는 B, B 입장에서는 A가 나와야 함
        assertThat(conversation.getOtherUser(userA.getId())).isSameAs(userB);
        assertThat(conversation.getOtherUser(userB.getId())).isSameAs(userA);

        // 제3자가 호출하면 403(CONVERSATION_ACCESS_DENIED) 예외 발생
        assertThatThrownBy(() -> conversation.getOtherUser(outsiderId))
                .isInstanceOf(MoplException.class)
                .extracting("errorType")
                .isEqualTo(DmErrorType.CONVERSATION_ACCESS_DENIED);
    }
}
