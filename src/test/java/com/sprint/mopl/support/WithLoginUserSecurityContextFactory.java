package com.sprint.mopl.support;

import com.sprint.mopl.global.security.LoginUser;
import java.util.UUID;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.context.support.WithSecurityContextFactory;

public class WithLoginUserSecurityContextFactory
        implements WithSecurityContextFactory<WithLoginUser> {

    @Override
    public SecurityContext createSecurityContext(WithLoginUser annotation) {
        LoginUser loginUser =
                new LoginUser(
                        UUID.fromString(annotation.id()),
                        annotation.email(),
                        annotation.role(),
                        UUID.fromString(annotation.sessionId()));
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        loginUser, null, loginUser.getAuthorities()));
        return context;
    }
}
