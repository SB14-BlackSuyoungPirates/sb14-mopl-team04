package com.sprint.mopl.global.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.sprint.mopl.global.type.Role;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LoginUserTest {

    @Test
    @DisplayName("getUsername은 이메일이 아닌 사용자 id 문자열을 반환한다")
    void usernameIsUserId() {
        UUID id = UUID.randomUUID();
        LoginUser loginUser = new LoginUser(id, "u@mopl.io", Role.USER, UUID.randomUUID());

        assertThat(loginUser.getUsername()).isEqualTo(id.toString());
    }

    @Test
    @DisplayName("3인자 생성자는 sessionId를 null로 채운다")
    void threeArgConstructorLeavesSessionIdNull() {
        LoginUser loginUser = new LoginUser(UUID.randomUUID(), "u@mopl.io", Role.ADMIN);

        assertThat(loginUser.sessionId()).isNull();
        assertThat(loginUser.getAuthorities())
                .extracting(Object::toString)
                .containsExactly("ROLE_ADMIN");
    }
}
