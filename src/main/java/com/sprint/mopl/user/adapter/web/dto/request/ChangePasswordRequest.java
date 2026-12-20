package com.sprint.mopl.user.adapter.web.dto.request;

import jakarta.validation.constraints.NotBlank;

public record ChangePasswordRequest(@NotBlank String password) {} // 새 비밀번호
