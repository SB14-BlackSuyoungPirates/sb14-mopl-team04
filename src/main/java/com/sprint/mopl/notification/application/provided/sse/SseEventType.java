package com.sprint.mopl.notification.application.provided.sse;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

// 프론트가 이 이름으로 이벤트를 구독하므로 값을 바꾸면 실시간 수신이 끊김
@Getter
@RequiredArgsConstructor
public enum SseEventType {
    NOTIFICATIONS("notifications"), // data: NotificationDto
    DIRECT_MESSAGES("direct-messages"); // data: DirectMessageDto

    private final String eventName;
}
