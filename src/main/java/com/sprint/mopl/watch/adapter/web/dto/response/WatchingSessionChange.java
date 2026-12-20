package com.sprint.mopl.watch.adapter.web.dto.response;

public record WatchingSessionChange(
        ChangeType type, // 변경 유형 (JOIN / LEAVE)
        WatchingSessionDto watchingSession, // 시청 세션 정보
        long watcherCount) {} // 현재 시청자 수
