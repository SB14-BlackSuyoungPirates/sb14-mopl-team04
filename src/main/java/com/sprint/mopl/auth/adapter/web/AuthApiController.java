package com.sprint.mopl.auth.adapter.web;

import com.sprint.mopl.auth.adapter.security.RefreshTokenCookie;
import com.sprint.mopl.auth.adapter.web.dto.request.SignInRequest;
import com.sprint.mopl.auth.adapter.web.dto.response.JwtDto;
import com.sprint.mopl.auth.application.provided.AuthTokens;
import com.sprint.mopl.auth.application.provided.AuthUseCase;
import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.global.exception.errortype.CommonErrorType;
import com.sprint.mopl.user.adapter.web.dto.response.UserDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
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
    @SecurityRequirements
    @Operation(summary = "로그인")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "성공"),
        @ApiResponse(responseCode = "400", description = "잘못된 요청"),
        @ApiResponse(responseCode = "401", description = "이메일 또는 비밀번호 불일치·잠긴 계정")
    })
    public ResponseEntity<JwtDto> signIn(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true)
                    @Valid
                    @ModelAttribute
                    SignInRequest request,
            HttpServletRequest httpRequest) {
        if (StringUtils.hasText(httpRequest.getQueryString())) {
            throw new MoplException(CommonErrorType.INVALID_REQUEST);
        }

        AuthTokens tokens = authUseCase.signIn(request.username(), request.password());
        ResponseCookie cookie =
                refreshTokenCookie.create(tokens.refreshToken(), tokens.refreshTokenTtl());
        JwtDto body = new JwtDto(UserDto.from(tokens.user()), tokens.accessToken());
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, cookie.toString()).body(body);
    }
}
