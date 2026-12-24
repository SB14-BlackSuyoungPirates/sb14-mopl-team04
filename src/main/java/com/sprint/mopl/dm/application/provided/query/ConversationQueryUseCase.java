package com.sprint.mopl.dm.application.provided.query;

import com.sprint.mopl.dm.adapter.web.dto.response.ConversationDto;
import java.util.UUID;

public interface ConversationQueryUseCase {
    ConversationDto getById(UUID currentUserId, UUID conversationId);

    ConversationDto getWithUser(UUID currentUserId, UUID targetUserId);
}
