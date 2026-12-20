package com.sprint.mopl.review.domain.exception;

import com.sprint.mopl.global.exception.ErrorType;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.slf4j.event.Level;
import org.springframework.http.HttpStatus;

// 리뷰 에러 : 담당자가 필요할 때 한 줄씩 추가
@Getter
@RequiredArgsConstructor
public enum ReviewErrorType implements ErrorType {
    REVIEW_NOT_FOUND(HttpStatus.NOT_FOUND, Level.WARN, "리뷰를 찾을 수 없습니다"),
    REVIEW_FORBIDDEN(HttpStatus.FORBIDDEN, Level.WARN, "리뷰 작성자만 수정하거나 삭제할 수 있습니다");

    private final HttpStatus status;
    private final Level level;
    private final String message;
}
