package com.sprint.mopl.auth.application;

import com.sprint.mopl.auth.application.provided.AuthTokens;
import com.sprint.mopl.auth.application.provided.AuthUseCase;
import com.sprint.mopl.auth.application.required.TokenProvider;
import com.sprint.mopl.user.application.provided.UserUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService implements AuthUseCase {

    private final UserUseCase userUseCase;
    private final TokenProvider tokenProvider;

    @Override
    public AuthTokens signIn(String email, String password) {
        throw new UnsupportedOperationException();
    }
}
