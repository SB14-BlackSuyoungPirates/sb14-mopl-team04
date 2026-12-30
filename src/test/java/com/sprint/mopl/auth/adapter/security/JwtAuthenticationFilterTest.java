package com.sprint.mopl.auth.adapter.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.sprint.mopl.auth.application.provided.AuthTokenUseCase;
import com.sprint.mopl.global.logging.MdcKey;
import com.sprint.mopl.global.security.LoginUser;
import com.sprint.mopl.global.type.Role;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

class JwtAuthenticationFilterTest {

    private final AuthTokenUseCase authTokenUseCase = mock(AuthTokenUseCase.class);
    private final JwtAuthenticationFilter filter = new JwtAuthenticationFilter(authTokenUseCase);

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        MDC.clear();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Bearer", "bearer", "BEARER"})
    @DisplayName("Bearer 대소문자에 관계없이 같은 토큰으로 인증하고 요청 중에만 MDC userId를 남긴다")
    void validToken_setsAuthenticationAndClearsMdcAfterRequest(String scheme) throws Exception {
        LoginUser loginUser =
                new LoginUser(UUID.randomUUID(), "user@mopl.io", Role.USER, UUID.randomUUID());
        given(authTokenUseCase.authenticateAccessToken("Valid-Token"))
                .willReturn(Optional.of(loginUser));
        MockHttpServletRequest request = requestTo("/api/users/me");
        request.addHeader(HttpHeaders.AUTHORIZATION, scheme + " Valid-Token");
        AtomicReference<Authentication> seenAuthentication = new AtomicReference<>();
        AtomicReference<String> seenUserId = new AtomicReference<>();
        FilterChain chain =
                (req, res) -> {
                    seenAuthentication.set(SecurityContextHolder.getContext().getAuthentication());
                    seenUserId.set(MDC.get(MdcKey.USER_ID));
                };

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(seenAuthentication.get()).isNotNull();
        assertThat(seenAuthentication.get().getPrincipal()).isEqualTo(loginUser);
        assertThat(seenAuthentication.get().getAuthorities())
                .extracting(Object::toString)
                .containsExactly("ROLE_USER");
        assertThat(seenUserId.get()).isEqualTo(loginUser.id().toString());
        assertThat(MDC.get(MdcKey.USER_ID)).isNull();
    }

    @Test
    @DisplayName("다음 필터에서 예외가 나도 MDC userId를 제거한다")
    void chainThrows_stillClearsMdc() {
        LoginUser loginUser =
                new LoginUser(UUID.randomUUID(), "user@mopl.io", Role.USER, UUID.randomUUID());
        given(authTokenUseCase.authenticateAccessToken("valid-token"))
                .willReturn(Optional.of(loginUser));
        MockHttpServletRequest request = requestTo("/api/users/me");
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer valid-token");
        FilterChain chain =
                (req, res) -> {
                    throw new ServletException("downstream failure");
                };

        assertThatThrownBy(() -> filter.doFilter(request, new MockHttpServletResponse(), chain))
                .isInstanceOf(ServletException.class)
                .hasMessage("downstream failure");
        assertThat(MDC.get(MdcKey.USER_ID)).isNull();
    }

    @Test
    @DisplayName("/api/auth/ 하위 요청은 토큰이 있어도 검증하지 않는다")
    void authPath_skipsTokenVerification() throws Exception {
        MockHttpServletRequest request = requestTo("/api/auth/sign-out");
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer expired-token");
        AtomicReference<Boolean> chainCalled = new AtomicReference<>(false);
        FilterChain chain = (req, res) -> chainCalled.set(true);

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        verifyNoInteractions(authTokenUseCase);
        assertThat(chainCalled.get()).isTrue();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    private static MockHttpServletRequest requestTo(String path) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        request.setServletPath(path);
        return request;
    }
}
