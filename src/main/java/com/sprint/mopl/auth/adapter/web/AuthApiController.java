package com.sprint.mopl.auth.adapter.web;

import com.sprint.mopl.auth.adapter.security.RefreshTokenCookie;
import com.sprint.mopl.auth.adapter.web.dto.request.SignInRequest;
import com.sprint.mopl.auth.adapter.web.dto.response.JwtDto;
import com.sprint.mopl.auth.application.provided.AuthUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "인증 관리")
@RequiredArgsConstructor
@RequestMapping("/api/auth")
public class AuthApiController {

    private final AuthUseCase authUseCase;
    private final RefreshTokenCookie refreshTokenCookie;

    @PostMapping(value = "/sign-in", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    @Operation(summary = "로그인")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "성공"),
        @ApiResponse(responseCode = "400", description = "잘못된 요청"),
        @ApiResponse(responseCode = "401", description = "이메일 또는 비밀번호 불일치·잠긴 계정")
    })
    public ResponseEntity<JwtDto> signIn(@Valid @ModelAttribute SignInRequest request) {
        throw new UnsupportedOperationException();
    }
}
