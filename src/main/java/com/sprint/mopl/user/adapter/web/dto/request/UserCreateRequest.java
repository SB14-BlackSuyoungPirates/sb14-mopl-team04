package com.sprint.mopl.user.adapter.web.dto.request;

import jakarta.validation.constraints.NotBlank;

public record UserCreateRequest(
        @NotBlank String name, // 이름
        @NotBlank String email, // 이메일
        @NotBlank String password) {} // 비밀번호
