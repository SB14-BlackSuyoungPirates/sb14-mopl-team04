package com.sprint.mopl.user.domain.exception;

import com.sprint.mopl.global.exception.ErrorType;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.slf4j.event.Level;
import org.springframework.http.HttpStatus;

// 사용자 에러 : 담당자가 필요할 때 한 줄씩 추가
@Getter
@RequiredArgsConstructor
public enum UserErrorType implements ErrorType {
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, Level.WARN, "사용자를 찾을 수 없습니다"),
    USER_FORBIDDEN(HttpStatus.FORBIDDEN, Level.WARN, "본인의 정보만 변경할 수 있습니다"),
    EMAIL_ALREADY_EXISTS(HttpStatus.BAD_REQUEST, Level.WARN, "이미 사용 중인 이메일입니다"),
    NAME_ALREADY_EXISTS(HttpStatus.BAD_REQUEST, Level.WARN, "이미 사용 중인 이름입니다");

    private final HttpStatus status;
    private final Level level;
    private final String message;
}
