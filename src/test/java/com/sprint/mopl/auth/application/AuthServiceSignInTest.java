package com.sprint.mopl.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.sprint.mopl.auth.application.provided.AuthTokens;
import com.sprint.mopl.auth.application.required.TokenProvider;
import com.sprint.mopl.auth.domain.exception.AuthErrorType;
import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.global.type.Role;
import com.sprint.mopl.user.application.provided.UserUseCase;
import com.sprint.mopl.user.domain.User;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AuthServiceSignInTest {

    @Mock private UserUseCase userUseCase;
    @Mock private TokenProvider tokenProvider;
    @InjectMocks private AuthService authService;

    @Test
    @DisplayName("정상 로그인 시 로그인마다 새 sessionId로 Access·Refresh 한 쌍을 발급한다")
    void signInIssuesTokenPairWithNewSessionIdEachTime() {
        User admin = User.createAdmin("system@mopl.io", "hashed", "sys");
        UUID userId = UUID.randomUUID();
        ReflectionTestUtils.setField(admin, "id", userId);
        given(userUseCase.findByEmail("system@mopl.io")).willReturn(Optional.of(admin));
        given(userUseCase.matchesPassword(admin, "mopl1!")).willReturn(true);
        given(
                        tokenProvider.generateAccessToken(
                                eq(userId), eq("system@mopl.io"), eq(Role.ADMIN), any()))
                .willReturn("access-token");
        given(
                        tokenProvider.generateRefreshToken(
                                eq(userId), eq("system@mopl.io"), eq(Role.ADMIN), any()))
                .willReturn("refresh-token");
        given(tokenProvider.refreshTokenExpiration()).willReturn(Duration.ofDays(7));

        AuthTokens first = authService.signIn("system@mopl.io", "mopl1!");
        authService.signIn("system@mopl.io", "mopl1!");

        assertThat(first.user()).isSameAs(admin);
        assertThat(first.accessToken()).isEqualTo("access-token");
        assertThat(first.refreshToken()).isEqualTo("refresh-token");
        assertThat(first.refreshTokenTtl()).isEqualTo(Duration.ofDays(7));

        ArgumentCaptor<UUID> accessSid = ArgumentCaptor.forClass(UUID.class);
        ArgumentCaptor<UUID> refreshSid = ArgumentCaptor.forClass(UUID.class);
        verify(tokenProvider, times(2))
                .generateAccessToken(
                        eq(userId), eq("system@mopl.io"), eq(Role.ADMIN), accessSid.capture());
        verify(tokenProvider, times(2))
                .generateRefreshToken(
                        eq(userId), eq("system@mopl.io"), eq(Role.ADMIN), refreshSid.capture());
        List<UUID> accessSids = accessSid.getAllValues();
        assertThat(accessSids.get(0)).isNotNull().isNotEqualTo(accessSids.get(1));
        assertThat(refreshSid.getAllValues()).isEqualTo(accessSids);
    }

    @Test
    @DisplayName("가입하지 않은 이메일은 401 INVALID_CREDENTIALS로 거부한다")
    void signInRejectsUnknownEmail() {
        given(userUseCase.findByEmail("none@mopl.io")).willReturn(Optional.empty());

        assertThatThrownBy(() -> authService.signIn("none@mopl.io", "Pass1234!"))
                .isInstanceOf(MoplException.class)
                .extracting("errorType")
                .isEqualTo(AuthErrorType.INVALID_CREDENTIALS);
    }

    @Test
    @DisplayName("비밀번호가 틀리면 잠긴 계정이어도 같은 401 INVALID_CREDENTIALS로 거부한다")
    void signInRejectsWrongPasswordBeforeLockCheck() {
        User locked = User.create("lock@mopl.io", "hashed", "잠김");
        ReflectionTestUtils.setField(locked, "locked", true);
        given(userUseCase.findByEmail("lock@mopl.io")).willReturn(Optional.of(locked));
        given(userUseCase.matchesPassword(locked, "wrong")).willReturn(false);

        assertThatThrownBy(() -> authService.signIn("lock@mopl.io", "wrong"))
                .isInstanceOf(MoplException.class)
                .extracting("errorType")
                .isEqualTo(AuthErrorType.INVALID_CREDENTIALS);
        verify(tokenProvider, never()).generateAccessToken(any(), any(), any(), any());
    }

    @Test
    @DisplayName("비밀번호가 맞아도 잠긴 계정은 401 ACCOUNT_LOCKED로 차단하고 토큰을 발급하지 않는다")
    void signInRejectsLockedAccount() {
        User locked = User.create("lock@mopl.io", "hashed", "잠김");
        ReflectionTestUtils.setField(locked, "locked", true);
        given(userUseCase.findByEmail("lock@mopl.io")).willReturn(Optional.of(locked));
        given(userUseCase.matchesPassword(locked, "Pass1234!")).willReturn(true);

        assertThatThrownBy(() -> authService.signIn("lock@mopl.io", "Pass1234!"))
                .isInstanceOf(MoplException.class)
                .extracting("errorType")
                .isEqualTo(AuthErrorType.ACCOUNT_LOCKED);
        verify(tokenProvider, never()).generateAccessToken(any(), any(), any(), any());
    }
}
