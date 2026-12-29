package com.sprint.mopl.notification.adapter.persistence;

import com.sprint.mopl.notification.domain.Notification;
import java.util.Collection;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationJpaRepository
        extends JpaRepository<Notification, UUID>, NotificationQuerydslRepository {

    Optional<Notification> findByIdAndReadAtIsNull(UUID id);

    long countByReceiverIdAndReadAtIsNull(UUID receiverId);

    // 후보 중 같은 이벤트 알림을 이미 받은 사용자 (읽은 알림도 포함해야 다시 보내지 않음)
    @Query(
            """
            select n.receiver.id
            from Notification n
            where n.eventId = :eventId and n.receiver.id in :receiverIds
            """)
    Set<UUID> findNotifiedReceiverIds(
            @Param("eventId") String eventId, @Param("receiverIds") Collection<UUID> receiverIds);
}
