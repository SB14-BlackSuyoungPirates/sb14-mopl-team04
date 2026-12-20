package com.sprint.mopl.watch.domain.exception;

import com.sprint.mopl.global.exception.ErrorType;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.slf4j.event.Level;
import org.springframework.http.HttpStatus;

// 실시간 시청 에러 : 담당자가 필요할 때 한 줄씩 추가
@Getter
@RequiredArgsConstructor
public enum WatchErrorType implements ErrorType {
    ; // 예시 : WATCHING_SESSION_NOT_FOUND(HttpStatus.NOT_FOUND, Level.WARN, "시청 세션을 찾을 수 없습니다"),

    private final HttpStatus status;
    private final Level level;
    private final String message;
}
