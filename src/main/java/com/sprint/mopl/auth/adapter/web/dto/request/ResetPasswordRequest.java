package com.sprint.mopl.auth.adapter.web.dto.request;

import jakarta.validation.constraints.NotBlank;

public record ResetPasswordRequest(@NotBlank String email) {} // 임시 비밀번호를 발급받을 이메일
