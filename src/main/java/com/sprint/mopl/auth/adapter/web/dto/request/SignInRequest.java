package com.sprint.mopl.auth.adapter.web.dto.request;

import jakarta.validation.constraints.NotBlank;

public record SignInRequest(
        @NotBlank String username, // 이메일
        @NotBlank String password) {} // 비밀번호
