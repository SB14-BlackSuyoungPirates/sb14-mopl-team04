package com.sprint.mopl.auth.application.provided;

public interface AuthUseCase {

    AuthTokens signIn(String email, String password);
}
