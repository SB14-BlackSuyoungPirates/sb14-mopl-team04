package com.sprint.mopl.follow.domain.exception;

import com.sprint.mopl.global.exception.ErrorType;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.slf4j.event.Level;
import org.springframework.http.HttpStatus;

// 팔로우 에러 : 담당자가 필요할 때 한 줄씩 추가
@Getter
@RequiredArgsConstructor
public enum FollowErrorType implements ErrorType {
    FOLLOW_NOT_FOUND(HttpStatus.NOT_FOUND, Level.WARN, "팔로우 정보를 찾을 수 없습니다"),
    FOLLOW_FORBIDDEN(HttpStatus.FORBIDDEN, Level.WARN, "본인의 팔로우만 취소할 수 있습니다");

    private final HttpStatus status;
    private final Level level;
    private final String message;
}
