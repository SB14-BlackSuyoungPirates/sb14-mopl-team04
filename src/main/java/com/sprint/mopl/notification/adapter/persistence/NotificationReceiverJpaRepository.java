package com.sprint.mopl.notification.adapter.persistence;

import com.sprint.mopl.notification.domain.Notification;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

// 알림을 받을 사용자 ID만 나눠 읽는 조회 전용 Repository
// OFFSET은 뒤로 갈수록 느리고 도중에 구독·취소가 생기면 누락이 나므로, 마지막으로 읽은 ID 다음부터 읽음
public interface NotificationReceiverJpaRepository extends Repository<Notification, UUID> {

    @Query(
            """
            select f.follower.id
            from Follow f
            where f.followee.id = :followeeId and f.follower.id > :lastId
            order by f.follower.id
            """)
    List<UUID> findFollowerIds(
            @Param("followeeId") UUID followeeId, @Param("lastId") UUID lastId, Pageable pageable);

    @Query(
            """
            select s.user.id
            from Subscription s
            where s.playlist.id = :playlistId and s.user.id > :lastId
            order by s.user.id
            """)
    List<UUID> findSubscriberIds(
            @Param("playlistId") UUID playlistId, @Param("lastId") UUID lastId, Pageable pageable);
}
