package com.sprint.mopl.support;

import com.sprint.mopl.global.type.Role;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import org.springframework.security.test.context.support.WithSecurityContext;

@Retention(RetentionPolicy.RUNTIME)
@WithSecurityContext(factory = WithLoginUserSecurityContextFactory.class)
public @interface WithLoginUser {

    String id() default "00000000-0000-0000-0000-000000000001";

    String email() default "user@mopl.io";

    Role role() default Role.USER;

    String sessionId() default "00000000-0000-0000-0000-000000000099";
}
