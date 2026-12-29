package com.sprint.mopl.dm.application.provided.command;

import java.util.UUID;

public interface DirectMessageCommandUseCase {

    void markAsRead(UUID currentUserId, UUID conversationId, UUID directMessageId);
}
