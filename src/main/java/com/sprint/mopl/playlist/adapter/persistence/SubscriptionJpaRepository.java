package com.sprint.mopl.playlist.adapter.persistence;

import com.sprint.mopl.playlist.domain.Subscription;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SubscriptionJpaRepository extends JpaRepository<Subscription, UUID> {

    @Query(
            """
            select s.playlist.id
            from Subscription s
            where s.playlist.id in :playlistIds
              and s.user.id = :userId
            """)
    List<UUID> findSubscribedPlaylistIds(
            @Param("playlistIds") Collection<UUID> playlistIds, @Param("userId") UUID userId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from Subscription s where s.playlist.id = :playlistId")
    int deleteAllByPlaylistId(@Param("playlistId") UUID playlistId);
}
