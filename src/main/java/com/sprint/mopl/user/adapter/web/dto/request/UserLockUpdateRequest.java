package com.sprint.mopl.user.adapter.web.dto.request;

import jakarta.validation.constraints.NotNull;

public record UserLockUpdateRequest(@NotNull Boolean locked) {} // 변경할 잠금 상태
