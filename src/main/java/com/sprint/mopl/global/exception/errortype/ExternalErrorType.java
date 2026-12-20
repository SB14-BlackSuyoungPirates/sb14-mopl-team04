package com.sprint.mopl.global.exception.errortype;

import com.sprint.mopl.global.exception.ErrorType;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.slf4j.event.Level;
import org.springframework.http.HttpStatus;

// 외부 서비스 호출 실패 에러 : 외부 연동을 구현하는 도메인 담당자가 필요할 때 추가
@Getter
@RequiredArgsConstructor
public enum ExternalErrorType implements ErrorType {
    EXTERNAL_API_CALL_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, Level.ERROR, "외부 서비스 호출에 실패했습니다"),
    FILE_UPLOAD_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, Level.ERROR, "파일 업로드에 실패했습니다"),
    EMAIL_SEND_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, Level.ERROR, "이메일 전송에 실패했습니다");

    private final HttpStatus status;
    private final Level level;
    private final String message;
}
