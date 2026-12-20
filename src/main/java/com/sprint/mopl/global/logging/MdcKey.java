package com.sprint.mopl.global.logging;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

// MDC(요청별 로그 부가정보) 키와 헤더 이름 상수 — 필터·인증 코드가 같은 이름을 쓰도록 한곳에서 관리
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class MdcKey {

    public static final String REQUEST_ID = "requestId";
    public static final String USER_ID = "userId";
    public static final String REQUEST_ID_HEADER = "X-Request-Id";
}
