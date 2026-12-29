package com.sprint.mopl.notification.domain;

import com.sprint.mopl.global.entity.BaseEntity;
import com.sprint.mopl.global.type.NotificationLevel;
import com.sprint.mopl.user.domain.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(
        name = "notifications",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uq_notifications_event",
                        columnNames = {"event_id", "receiver_id"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Notification extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "receiver_id", nullable = false, updatable = false)
    private User receiver;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, columnDefinition = "text")
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NotificationLevel level = NotificationLevel.INFO;

    @Column(name = "event_id", length = 100)
    private String eventId;

    @Column(name = "read_at")
    private Instant readAt; // null이면 안 읽은 알림

    public static Notification create(User receiver, NotificationMessage message) {
        Notification notification = new Notification();
        notification.receiver = Objects.requireNonNull(receiver, "알림 수신자가 없습니다");
        notification.title = message.title();
        notification.content = message.content();
        notification.level = message.level();
        notification.eventId = message.eventId();
        return notification;
    }

    public boolean isReceivedBy(UUID userId) {
        return receiver.getId().equals(userId);
    }

    // 행을 지우면 eventId도 사라져 같은 이벤트의 알림이 다시 만들어지므로, 읽은 시각만 남김
    public void markAsRead() {
        if (readAt == null) {
            readAt = Instant.now();
        }
    }
}
