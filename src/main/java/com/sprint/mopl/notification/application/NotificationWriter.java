package com.sprint.mopl.notification.application;

import com.sprint.mopl.notification.adapter.persistence.NotificationJpaRepository;
import com.sprint.mopl.notification.domain.Notification;
import com.sprint.mopl.notification.domain.NotificationMessage;
import com.sprint.mopl.user.domain.User;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

// 알림 한 묶음을 하나의 트랜잭션으로 저장
// NotificationCommandService 안에 두면 자기 호출이라 @Transactional이 적용되지 않아 클래스를 나눔
@Component
@RequiredArgsConstructor
public class NotificationWriter {

    private final NotificationJpaRepository notificationJpaRepository;
    private final EntityManager entityManager;

    // 이미 받은 사용자를 빼고 저장한 뒤, 새로 저장한 개수를 반환
    @Transactional
    public int saveNew(List<UUID> receiverIds, NotificationMessage message) {
        if (receiverIds.isEmpty()) {
            return 0;
        }
        Set<UUID> notifiedIds =
                notificationJpaRepository.findNotifiedReceiverIds(message.eventId(), receiverIds);
        List<Notification> notifications =
                receiverIds.stream()
                        .filter(receiverId -> !notifiedIds.contains(receiverId))
                        // FK 값만 필요하므로 사용자를 한 명씩 조회하지 않고 참조만 사용
                        .map(receiverId -> entityManager.getReference(User.class, receiverId))
                        .map(receiver -> Notification.create(receiver, message))
                        .toList();
        notificationJpaRepository.saveAllAndFlush(notifications);
        return notifications.size();
    }
}
