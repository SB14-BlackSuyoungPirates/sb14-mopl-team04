package com.sprint.mopl.follow.adapter.web.dto.request;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record FollowRequest(@NotNull UUID followeeId) {} // 팔로우 대상 사용자 ID
