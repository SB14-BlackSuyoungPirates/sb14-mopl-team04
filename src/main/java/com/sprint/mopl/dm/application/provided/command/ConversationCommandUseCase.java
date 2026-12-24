package com.sprint.mopl.dm.application.provided.command;

import com.sprint.mopl.dm.adapter.web.dto.request.ConversationCreateRequest;
import com.sprint.mopl.dm.adapter.web.dto.response.ConversationDto;
import java.util.UUID;

public interface ConversationCommandUseCase {
    ConversationDto create(UUID currentUserId, ConversationCreateRequest request);
}
