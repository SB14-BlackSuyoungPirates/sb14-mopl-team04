package com.sprint.mopl.dm.domain.exception;

import com.sprint.mopl.global.exception.ErrorType;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.slf4j.event.Level;
import org.springframework.http.HttpStatus;

// DM 에러 : 담당자가 필요할 때 한 줄씩 추가
@Getter
@RequiredArgsConstructor
public enum DmErrorType implements ErrorType {
    CONVERSATION_NOT_FOUND(HttpStatus.NOT_FOUND, Level.WARN, "대화를 찾을 수 없습니다"),
    CONVERSATION_ACCESS_DENIED(HttpStatus.FORBIDDEN, Level.WARN, "대화방에 접근할 권한이 없습니다"),
    TARGET_USER_NOT_FOUND(HttpStatus.NOT_FOUND, Level.WARN, "대화 상대를 찾을 수 없습니다"),
    DIRECT_MESSAGE_NOT_FOUND(HttpStatus.NOT_FOUND, Level.WARN, "메시지를 찾을 수 없습니다");

    private final HttpStatus status;
    private final Level level;
    private final String message;
}
