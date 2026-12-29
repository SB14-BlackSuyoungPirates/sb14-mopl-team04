package com.sprint.mopl.dm.application.provided.query;

import com.sprint.mopl.dm.adapter.web.dto.request.DirectMessageListRequest;
import com.sprint.mopl.dm.adapter.web.dto.response.DirectMessageDto;
import com.sprint.mopl.global.dto.CursorResponse;
import java.util.UUID;

public interface DirectMessageQueryUseCase {

    CursorResponse<DirectMessageDto> getMessages(
            UUID currentUserId, UUID conversationId, DirectMessageListRequest request);
}
