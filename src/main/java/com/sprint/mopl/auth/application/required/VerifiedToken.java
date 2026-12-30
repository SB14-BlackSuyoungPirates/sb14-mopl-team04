package com.sprint.mopl.auth.application.required;

import com.sprint.mopl.global.security.LoginUser;
import com.sprint.mopl.global.type.Role;
import java.util.UUID;

public record VerifiedToken(UUID userId, String email, Role role, UUID sessionId, String jti) {

    public LoginUser toLoginUser() {
        return new LoginUser(userId, email, role, sessionId);
    }
}
