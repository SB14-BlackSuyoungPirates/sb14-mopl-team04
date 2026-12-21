package com.sprint.mopl.user.adapter.crypto;

import com.sprint.mopl.user.application.required.PasswordHasher;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DelegatingPasswordHasher implements PasswordHasher {
    private final PasswordEncoder encoder;
}
