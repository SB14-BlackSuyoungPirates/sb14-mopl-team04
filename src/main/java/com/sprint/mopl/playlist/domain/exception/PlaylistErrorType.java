package com.sprint.mopl.playlist.domain.exception;

import com.sprint.mopl.global.exception.ErrorType;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.slf4j.event.Level;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum PlaylistErrorType implements ErrorType {
    PLAYLIST_NOT_FOUND(HttpStatus.NOT_FOUND, Level.WARN, "플레이리스트를 찾을 수 없습니다"),
    PLAYLIST_FORBIDDEN(HttpStatus.FORBIDDEN, Level.WARN, "플레이리스트 소유자만 변경할 수 있습니다"),
    PLAYLIST_CONTENT_ALREADY_EXISTS(HttpStatus.BAD_REQUEST, Level.WARN, "이미 플레이리스트에 추가된 콘텐츠입니다"),
    PLAYLIST_CONTENT_NOT_FOUND(HttpStatus.NOT_FOUND, Level.WARN, "플레이리스트에 해당 콘텐츠가 없습니다");

    private final HttpStatus status;
    private final Level level;
    private final String message;
}
