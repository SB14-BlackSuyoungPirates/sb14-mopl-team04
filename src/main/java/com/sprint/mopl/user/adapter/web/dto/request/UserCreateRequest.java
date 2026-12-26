package com.sprint.mopl.user.adapter.web.dto.request;

import com.sprint.mopl.global.validation.MaxUtf8Bytes;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UserCreateRequest(
        @Schema(description = "이름", example = "홍길동") @NotBlank @Size(max = 50) String name, // 이름
        @Schema(description = "이메일", example = "user@mopl.io") @NotBlank @Email @Size(max = 255)
                String email, // 이메일
        @Schema(description = "비밀번호 (UTF-8 기준 72바이트 이하)", example = "Password1!")
                @NotBlank
                @MaxUtf8Bytes(72)
                String password) {} // 비밀번호
