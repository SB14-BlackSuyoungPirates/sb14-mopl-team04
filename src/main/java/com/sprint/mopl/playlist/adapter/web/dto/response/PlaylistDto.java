package com.sprint.mopl.playlist.adapter.web.dto.response;

import com.sprint.mopl.content.adapter.web.dto.response.ContentSummary;
import com.sprint.mopl.user.adapter.web.dto.response.UserSummary;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record PlaylistDto(
        UUID id, // 플레이리스트 ID
        UserSummary owner, // 플레이리스트 소유자
        String title, // 플레이리스트 제목
        String description, // 플레이리스트 설명
        Instant updatedAt, // 수정된 시간
        long subscriberCount, // 구독자 수
        boolean subscribedByMe, // 구독 여부
        List<ContentSummary> contents) {} // 플레이리스트에 포함된 콘텐츠 목록
