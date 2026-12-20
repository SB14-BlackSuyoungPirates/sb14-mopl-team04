package com.sprint.mopl.global.exception;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Getter;

// Mopl 공통 커스텀 예외, 에러 종류는 ErrorType으로 지정
// 사용 예시 : throw new MoplException(UserErrorType.USER_NOT_FOUND)
@Getter
public class MoplException extends RuntimeException {

    private final ErrorType errorType;

    private final Map<String, String> details;

    public MoplException(ErrorType errorType) {
        this(errorType, Map.of(), null);
    }

    public MoplException(ErrorType errorType, Throwable cause) {
        this(errorType, Map.of(), cause);
    }

    public MoplException(ErrorType errorType, Map<String, String> details) {
        this(errorType, details, null);
    }

    public MoplException(ErrorType errorType, Map<String, String> details, Throwable cause) {
        super(errorType.getMessage(), cause);
        this.errorType = errorType;
        this.details =
                details == null
                        ? Map.of()
                        : Collections.unmodifiableMap(new LinkedHashMap<>(details));
    }
}
