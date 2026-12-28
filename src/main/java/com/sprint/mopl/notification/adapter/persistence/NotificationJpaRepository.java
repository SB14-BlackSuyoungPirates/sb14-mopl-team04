package com.sprint.mopl.notification.adapter.persistence;

import com.sprint.mopl.notification.domain.Notification;
import java.util.Collection;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationJpaRepository
        extends JpaRepository<Notification, UUID>, NotificationQuerydslRepository {

    long countByReceiverId(UUID receiverId);

    // 기본 delete()는 다른 요청이 먼저 지운 행이면 예외가 나므로(중복 클릭 등), 0건이어도 정상 종료되는 삭제문을 사용
    @Modifying
    @Query("delete from Notification n where n.id = :id")
    int deleteOneById(@Param("id") UUID id);

    // 후보 중 같은 이벤트 알림을 이미 받은 사용자
    @Query(
            """
            select n.receiver.id
            from Notification n
            where n.eventId = :eventId and n.receiver.id in :receiverIds
            """)
    Set<UUID> findNotifiedReceiverIds(
            @Param("eventId") String eventId, @Param("receiverIds") Collection<UUID> receiverIds);
}
