package com.sprint.mopl.dm.adapter.persistence;

import com.sprint.mopl.dm.domain.Conversation;
import com.sprint.mopl.global.type.SortDirection;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface ConversationQuerydslRepository {

    List<Conversation> findPageByUser(
            UUID currentUserId,
            String keywordLike,
            Instant cursorTime,
            UUID idAfter,
            int limit,
            SortDirection sortDirection);

    long countByUser(UUID currentUserId, String keywordLike);
}
