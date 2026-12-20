package com.sprint.mopl.auth.domain.exception;

import com.sprint.mopl.global.exception.ErrorType;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.slf4j.event.Level;
import org.springframework.http.HttpStatus;

// 인증 에러 : 담당자가 필요할 때 한 줄씩 추가
@Getter
@RequiredArgsConstructor
public enum AuthErrorType implements ErrorType {
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, Level.WARN, "이메일 또는 비밀번호가 올바르지 않습니다"),
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, Level.WARN, "유효하지 않은 리프레시 토큰입니다"),
    ACCOUNT_LOCKED(HttpStatus.UNAUTHORIZED, Level.WARN, "잠긴 계정입니다");

    private final HttpStatus status;
    private final Level level;
    private final String message;
}
