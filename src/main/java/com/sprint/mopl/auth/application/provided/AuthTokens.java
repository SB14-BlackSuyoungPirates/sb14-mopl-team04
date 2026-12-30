package com.sprint.mopl.auth.application.provided;

import com.sprint.mopl.user.domain.User;
import java.time.Duration;

public record AuthTokens(
        User user, String accessToken, String refreshToken, Duration refreshTokenTtl) {}
