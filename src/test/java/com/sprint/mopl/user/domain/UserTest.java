package com.sprint.mopl.user.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.sprint.mopl.global.type.Role;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class UserTest {

    @Test
    @DisplayName("이메일 정규화는 앞뒤 공백을 제거하고 소문자로 변환한다")
    void normalizeEmail_trimsAndLowercases() {
        String normalized = User.normalizeEmail("  Admin.User@MOPL.IO  ");

        assertThat(normalized).isEqualTo("admin.user@mopl.io");
    }

    @Test
    @DisplayName("이메일이 null이면 정규화 결과도 null이다")
    void normalizeEmail_returnsNullWhenNull() {
        assertThat(User.normalizeEmail(null)).isNull();
    }

    @Test
    @DisplayName("일반 사용자 생성 시 기본 역할은 USER이고 잠금 해제 상태다")
    void create_setsDefaultUserRoleAndUnlocked() {
        User user = User.create("  Test@Mopl.IO ", "{bcrypt}encoded", "  승현  ");

        assertThat(user.getEmail()).isEqualTo("test@mopl.io");
        assertThat(user.getPassword()).isEqualTo("{bcrypt}encoded");
        assertThat(user.getName()).isEqualTo("승현");
        assertThat(user.getProfileImageUrl()).isNull();
        assertThat(user.getRole()).isEqualTo(Role.USER);
        assertThat(user.isLocked()).isFalse();
    }

    @Test
    @DisplayName("관리자 생성 시 역할은 ADMIN이고 잠금 해제 상태다")
    void createAdmin_setsAdminRole() {
        User admin = User.createAdmin("SYSTEM@MOPL.IO", "{bcrypt}encoded", "system");

        assertThat(admin.getEmail()).isEqualTo("system@mopl.io");
        assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
        assertThat(admin.isLocked()).isFalse();
    }

    @Test
    @DisplayName("소셜 사용자 생성 시 비밀번호는 null이고 프로필 이미지 URL을 보관한다")
    void createSocial_allowsNullPassword() {
        User socialUser =
                User.createSocial("Kakao_123@Kakao.COM", "카카오유저", "https://cdn.example.com/p.png");

        assertThat(socialUser.getEmail()).isEqualTo("kakao_123@kakao.com");
        assertThat(socialUser.getPassword()).isNull();
        assertThat(socialUser.getName()).isEqualTo("카카오유저");
        assertThat(socialUser.getProfileImageUrl()).isEqualTo("https://cdn.example.com/p.png");
        assertThat(socialUser.getRole()).isEqualTo(Role.USER);
        assertThat(socialUser.isLocked()).isFalse();
    }
}
