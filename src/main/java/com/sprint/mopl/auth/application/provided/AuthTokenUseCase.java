package com.sprint.mopl.auth.application.provided;

import com.sprint.mopl.global.security.LoginUser;
import java.util.Optional;

public interface AuthTokenUseCase {

    Optional<LoginUser> authenticateAccessToken(String accessToken);
}
