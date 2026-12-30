package com.sprint.mopl.auth.application;

import com.sprint.mopl.auth.application.provided.AuthTokenUseCase;
import com.sprint.mopl.auth.application.provided.AuthTokens;
import com.sprint.mopl.auth.application.provided.AuthUseCase;
import com.sprint.mopl.auth.application.required.TokenProvider;
import com.sprint.mopl.auth.application.required.VerifiedToken;
import com.sprint.mopl.auth.domain.exception.AuthErrorType;
import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.global.security.LoginUser;
import com.sprint.mopl.user.application.provided.UserUseCase;
import com.sprint.mopl.user.domain.User;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService implements AuthUseCase, AuthTokenUseCase {

    private final UserUseCase userUseCase;
    private final TokenProvider tokenProvider;

    @Override
    public AuthTokens signIn(String email, String password) {
        User user =
                userUseCase
                        .findByEmail(email)
                        .filter(found -> userUseCase.matchesPassword(found, password))
                        .orElseThrow(() -> new MoplException(AuthErrorType.INVALID_CREDENTIALS));

        if (user.isLocked()) {
            throw new MoplException(AuthErrorType.ACCOUNT_LOCKED);
        }

        UUID sessionId = UUID.randomUUID();
        String accessToken =
                tokenProvider.generateAccessToken(
                        user.getId(), user.getEmail(), user.getRole(), sessionId);
        String refreshToken =
                tokenProvider.generateRefreshToken(
                        user.getId(), user.getEmail(), user.getRole(), sessionId);
        return new AuthTokens(
                user, accessToken, refreshToken, tokenProvider.refreshTokenExpiration());
    }

    @Override
    public Optional<LoginUser> authenticateAccessToken(String accessToken) {
        return tokenProvider.parseAccessToken(accessToken).map(VerifiedToken::toLoginUser);
    }
}
