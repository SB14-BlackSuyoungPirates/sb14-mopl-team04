package com.sprint.mopl.dm.domain;

import com.sprint.mopl.dm.domain.exception.DmErrorType;
import com.sprint.mopl.global.entity.BaseEntity;
import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.global.exception.errortype.CommonErrorType;
import com.sprint.mopl.user.domain.User;
import jakarta.persistence.CheckConstraint;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(
        name = "conversations",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uq_conversations",
                        columnNames = {"user1_id", "user2_id"}),
        check =
                @CheckConstraint(
                        name = "ck_conversations_order",
                        constraint = "user1_id < user2_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Conversation extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user1_id", nullable = false, updatable = false)
    private User user1;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user2_id", nullable = false, updatable = false)
    private User user2;

    private UUID lastMessageId;
    private Instant lastMessageAt;

    public record UserIdPair(UUID user1Id, UUID user2Id) {}

    public static UserIdPair orderUserIds(UUID a, UUID b) {
        UUID idA = Objects.requireNonNull(a, "대화 참여자의 ID가 없습니다");
        UUID idB = Objects.requireNonNull(b, "대화 참여자의 ID가 없습니다");
        if (idA.equals(idB)) {
            throw new MoplException(
                    CommonErrorType.INVALID_REQUEST, Map.of("withUserId", "자기 자신과는 대화할 수 없습니다."));
        }
        boolean aFirst = idA.toString().compareTo(idB.toString()) < 0;
        return aFirst ? new UserIdPair(idA, idB) : new UserIdPair(idB, idA);
    }

    // SQL의 CHECK (user1_id < user2_id)에 맞춤
    public static Conversation between(User a, User b) {
        UserIdPair ordered = orderUserIds(a.getId(), b.getId());
        boolean aFirst = ordered.user1Id().equals(a.getId());
        Conversation c = new Conversation();
        c.user1 = aFirst ? a : b;
        c.user2 = aFirst ? b : a;
        return c;
    }

    public boolean isParticipant(UUID userId) {
        if (userId == null) {
            return false;
        }
        return userId.equals(user1.getId()) || userId.equals(user2.getId());
    }

    public User getOtherUser(UUID myUserId) {
        if (myUserId != null && myUserId.equals(user1.getId())) {
            return user2;
        }
        if (myUserId != null && myUserId.equals(user2.getId())) {
            return user1;
        }

        throw new MoplException(
                DmErrorType.CONVERSATION_ACCESS_DENIED,
                Map.of("conversationId", String.valueOf(getId())));
    }
}
