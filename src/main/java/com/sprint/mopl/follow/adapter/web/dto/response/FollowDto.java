package com.sprint.mopl.follow.adapter.web.dto.response;

import java.util.UUID;

public record FollowDto(
        UUID id, // 팔로우 ID
        UUID followeeId, // 팔로우 대상 사용자 ID
        UUID followerId) {} // 팔로워 사용자 ID
