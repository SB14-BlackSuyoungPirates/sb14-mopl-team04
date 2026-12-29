package com.sprint.mopl.dm.application.event;

import java.util.UUID;

public record DirectMessageSentEvent(
        UUID messageId, UUID senderId, String senderName, UUID receiverId, String content) {}
