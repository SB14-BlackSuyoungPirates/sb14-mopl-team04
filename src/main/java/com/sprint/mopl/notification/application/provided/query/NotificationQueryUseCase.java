package com.sprint.mopl.notification.application.provided.query;

import com.sprint.mopl.global.dto.CursorResponse;
import com.sprint.mopl.notification.adapter.web.dto.request.NotificationListRequest;
import com.sprint.mopl.notification.adapter.web.dto.response.NotificationDto;
import java.util.UUID;

public interface NotificationQueryUseCase {

    CursorResponse<NotificationDto> getList(UUID receiverId, NotificationListRequest request);
}
