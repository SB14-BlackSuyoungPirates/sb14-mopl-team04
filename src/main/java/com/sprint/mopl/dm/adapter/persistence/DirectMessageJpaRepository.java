package com.sprint.mopl.dm.adapter.persistence;

import com.sprint.mopl.dm.domain.DirectMessage;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DirectMessageJpaRepository
        extends JpaRepository<DirectMessage, UUID>, DirectMessageQuerydslRepository {

    @Query(
            """
            select dm
            from DirectMessage dm
            join fetch dm.sender
            join fetch dm.receiver
            where dm.id = :id
              and dm.conversation.id = :conversationId
            """)
    Optional<DirectMessage> findWithUsersByIdAndConversationId(
            @Param("id") UUID id, @Param("conversationId") UUID conversationId);

    @Query(
            """
            select dm
            from DirectMessage dm
            join fetch dm.sender
            join fetch dm.receiver
            where dm.id in :ids
            """)
    List<DirectMessage> findAllWithUsersByIdIn(@Param("ids") Collection<UUID> ids);

    @Query(
            """
            select distinct dm.conversation.id
            from DirectMessage dm
            where dm.conversation.id in :conversationIds
              and dm.receiver.id = :receiverId
              and dm.read = false
            """)
    List<UUID> findUnreadConversationIds(
            @Param("conversationIds") Collection<UUID> conversationIds,
            @Param("receiverId") UUID receiverId);

    boolean existsByConversationIdAndReceiverIdAndReadFalse(UUID conversationId, UUID receiverId);

    long countByConversationId(UUID conversationId);

    Optional<DirectMessage> findByIdAndConversationId(UUID id, UUID conversationId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
            """
            update DirectMessage dm
            set dm.read = true
            where dm.conversation.id = :conversationId
              and dm.receiver.id = :receiverId
              and dm.read = false
              and (dm.createdAt < :targetCreatedAt
                   or (dm.createdAt = :targetCreatedAt and dm.id <= :targetId))
            """)
    int markAsReadUpTo(
            @Param("conversationId") UUID conversationId,
            @Param("receiverId") UUID receiverId,
            @Param("targetCreatedAt") Instant targetCreatedAt,
            @Param("targetId") UUID targetId);
}
