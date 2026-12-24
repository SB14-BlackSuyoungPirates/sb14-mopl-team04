package com.sprint.mopl.user.adapter.crypto;

import com.sprint.mopl.user.application.required.PasswordHasher;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DelegatingPasswordHasher implements PasswordHasher {

    // BCrypt는 72바이트 뒤를 잘라 비교하므로, 초과 입력은 오매칭되지 않도록 미리 불일치 처리한다.
    private static final int BCRYPT_MAX_BYTES = 72;

    private final PasswordEncoder encoder;

    @Override
    public String hash(String rawPassword) {
        return encoder.encode(rawPassword);
    }

    @Override
    public boolean matches(String rawPassword, String encodedPassword) {
        // 소셜 가입 사용자는 저장된 해시가 없으므로 일반 로그인을 불일치로 처리한다.
        if (rawPassword == null || encodedPassword == null || encodedPassword.isBlank()) {
            return false;
        }
        if (rawPassword.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES) {
            return false;
        }
        return encoder.matches(rawPassword, encodedPassword);
    }
}
