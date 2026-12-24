package com.sprint.mopl.content.domain.exception;

import com.sprint.mopl.global.exception.ErrorType;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.slf4j.event.Level;
import org.springframework.http.HttpStatus;

// 콘텐츠 에러 : 담당자가 필요할 때 한 줄씩 추가
@Getter
@RequiredArgsConstructor
public enum ContentErrorType implements ErrorType {
    CONTENT_NOT_FOUND(HttpStatus.NOT_FOUND, Level.WARN, "콘텐츠를 찾을 수 없습니다"),
    INVALID_THUMBNAIL_TYPE(HttpStatus.BAD_REQUEST, Level.WARN, "썸네일은 이미지 파일만 등록할 수 있습니다"),
    THUMBNAIL_UPLOAD_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, Level.ERROR, "썸네일 업로드에 실패했습니다");

    private final HttpStatus status;
    private final Level level;
    private final String message;
}
