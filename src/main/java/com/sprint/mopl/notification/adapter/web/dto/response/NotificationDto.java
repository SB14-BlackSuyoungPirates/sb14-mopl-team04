package com.sprint.mopl.notification.adapter.web.dto.response;

import com.sprint.mopl.global.type.NotificationLevel;
import com.sprint.mopl.notification.domain.Notification;
import java.time.Instant;
import java.util.UUID;

public record NotificationDto(
        UUID id, // 알림 ID
        Instant createdAt, // 알림 생성 시간
        UUID receiverId, // 수신자 ID
        String title, // 알림 제목
        String content, // 알림 내용
        NotificationLevel level // 알림 수준
        ) {

    public static NotificationDto from(Notification notification) {
        return new NotificationDto(
                notification.getId(),
                notification.getCreatedAt(),
                notification.getReceiver().getId(),
                notification.getTitle(),
                notification.getContent(),
                notification.getLevel());
    }
}
