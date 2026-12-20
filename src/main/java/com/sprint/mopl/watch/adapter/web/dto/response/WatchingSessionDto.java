package com.sprint.mopl.watch.adapter.web.dto.response;

import com.sprint.mopl.content.adapter.web.dto.response.ContentSummary;
import com.sprint.mopl.user.adapter.web.dto.response.UserSummary;
import java.time.Instant;
import java.util.UUID;

public record WatchingSessionDto(
        UUID id, // 시청 세션 ID
        Instant createdAt, // 시청 세션 생성 시간
        UserSummary watcher, // 시청자 정보
        ContentSummary content) {} // 시청 중인 콘텐츠 정보
