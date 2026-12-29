package com.sprint.mopl.notification.domain.exception;

import com.sprint.mopl.global.exception.ErrorType;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.slf4j.event.Level;
import org.springframework.http.HttpStatus;

// 알림 에러 : 담당자가 필요할 때 한 줄씩 추가
@Getter
@RequiredArgsConstructor
public enum NotificationErrorType implements ErrorType {
    NOTIFICATION_NOT_FOUND(HttpStatus.NOT_FOUND, Level.WARN, "알림을 찾을 수 없습니다"),
    NOTIFICATION_FORBIDDEN(HttpStatus.FORBIDDEN, Level.WARN, "본인의 알림만 읽음 처리할 수 있습니다");

    private final HttpStatus status;
    private final Level level;
    private final String message;
}
