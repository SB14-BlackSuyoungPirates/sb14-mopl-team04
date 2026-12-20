package com.sprint.mopl.user.adapter.web.dto.request;

import com.sprint.mopl.global.type.Role;
import jakarta.validation.constraints.NotNull;

public record UserRoleUpdateRequest(@NotNull Role role) {} // 권한
