package com.sprint.mopl.global.exception.errortype;

import com.sprint.mopl.global.exception.ErrorType;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.slf4j.event.Level;
import org.springframework.http.HttpStatus;

// 공통 에러 : 여러 도메인이 같이 쓰는 에러, 필요한 사람이 추가

@Getter
@RequiredArgsConstructor
public enum CommonErrorType implements ErrorType {
    INVALID_REQUEST(HttpStatus.BAD_REQUEST, Level.WARN, "잘못된 요청입니다"),
    INVALID_CURSOR(HttpStatus.BAD_REQUEST, Level.WARN, "유효하지 않은 커서입니다"),
    DUPLICATE_RESOURCE(HttpStatus.BAD_REQUEST, Level.WARN, "이미 존재하는 데이터입니다"),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, Level.WARN, "로그인이 필요합니다"),
    FORBIDDEN(HttpStatus.FORBIDDEN, Level.WARN, "권한이 없습니다"),
    RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, Level.WARN, "요청한 리소스를 찾을 수 없습니다"),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, Level.WARN, "허용되지 않는 요청 방식입니다"),
    PAYLOAD_TOO_LARGE(HttpStatus.CONTENT_TOO_LARGE, Level.WARN, "업로드 파일 크기가 허용 한도를 초과했습니다"),
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, Level.WARN, "지원하지 않는 요청 형식입니다"),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, Level.ERROR, "서버 내부 오류입니다");

    private final HttpStatus status;
    private final Level level;
    private final String message;
}
