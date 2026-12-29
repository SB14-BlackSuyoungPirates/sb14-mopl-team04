package com.sprint.mopl.dm.adapter.persistence;

import com.sprint.mopl.dm.domain.Conversation;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ConversationJpaRepository
        extends JpaRepository<Conversation, UUID>, ConversationQuerydslRepository {
    @Query(
            """
             select c
             from Conversation c
             join fetch c.user1
             join fetch c.user2
             where c.user1.id = :user1Id
                and c.user2.id = :user2Id
            """)
    Optional<Conversation> findByUser1IdAndUser2Id(
            @Param("user1Id") UUID user1Id, @Param("user2Id") UUID user2Id);

    @Query(
            """
            select c
            from Conversation c
            join fetch c.user1
            join fetch c.user2
            where c.id = :id
            """)
    Optional<Conversation> findWithUsersById(@Param("id") UUID id);
}
