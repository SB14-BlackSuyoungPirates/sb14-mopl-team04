package com.sprint.mopl.dm.adapter.persistence;

import com.sprint.mopl.dm.domain.DirectMessage;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DirectMessageJpaRepository extends JpaRepository<DirectMessage, UUID> {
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

    boolean existsByConversationIdAndReceiverIdAndReadFalse(UUID conversationId, UUID receiverId);
}
