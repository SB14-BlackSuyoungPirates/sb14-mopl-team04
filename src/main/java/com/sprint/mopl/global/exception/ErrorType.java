package com.sprint.mopl.global.exception;

import org.slf4j.event.Level;
import org.springframework.http.HttpStatus;

// 에러 한 종류의 규격 (이름, 상태코드, 로그 레벨, 메시지) - 도메인별 에러 enum이 이 규격을 따름
public interface ErrorType {

    String name();

    HttpStatus getStatus();

    Level getLevel();

    String getMessage();
}
