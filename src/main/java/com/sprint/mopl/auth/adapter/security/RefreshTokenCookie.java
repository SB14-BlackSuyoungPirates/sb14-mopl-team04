package com.sprint.mopl.auth.adapter.security;

import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RefreshTokenCookie {

    public static final String COOKIE_NAME = "REFRESH_TOKEN";
    private static final String COOKIE_PATH = "/api/auth";

    private final JwtProperties jwtProperties;

    public ResponseCookie create(String refreshToken, Duration maxAge) {
        throw new UnsupportedOperationException();
    }

    public ResponseCookie expire() {
        return create("", Duration.ZERO);
    }
}
