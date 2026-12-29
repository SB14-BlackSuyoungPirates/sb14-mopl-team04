package com.sprint.mopl.dm.adapter.persistence;

import com.sprint.mopl.dm.domain.DirectMessage;
import com.sprint.mopl.global.type.SortDirection;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface DirectMessageQuerydslRepository {

    List<DirectMessage> findPageByConversation(
            UUID conversationId,
            Instant cursorTime,
            UUID idAfter,
            int limit,
            SortDirection sortDirection);
}
