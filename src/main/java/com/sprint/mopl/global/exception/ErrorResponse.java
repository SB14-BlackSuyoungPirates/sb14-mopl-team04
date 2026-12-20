package com.sprint.mopl.global.exception;

import java.util.Map;

// 에러가 났을 때 프론트에 돌려주는 JSON의 응답 형태 모양
// Mopl Swagger 명세와 같은 3칸: 에러 이름, 메시지, 추가 정보

public record ErrorResponse(String exceptionName, String message, Map<String, String> details) {

    public static ErrorResponse of(ErrorType errorType, Map<String, String> details) {
        return new ErrorResponse(errorType.name(), errorType.getMessage(), details);
    }
}
