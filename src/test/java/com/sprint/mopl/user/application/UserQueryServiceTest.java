package com.sprint.mopl.user.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.user.adapter.persistence.UserJpaRepository;
import com.sprint.mopl.user.application.required.PasswordHasher;
import com.sprint.mopl.user.domain.User;
import com.sprint.mopl.user.domain.exception.UserErrorType;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class UserQueryServiceTest {

    @Mock private UserJpaRepository userJpaRepository;
    @Mock private PasswordHasher passwordHasher;
    @InjectMocks private UserQueryService userQueryService;

    @Test
    @DisplayName("ID로 단건 조회에 성공하면 User를 반환한다")
    void getUser_returnsUserWhenFound() {
        UUID userId = UUID.randomUUID();
        User user = User.create("user@mopl.io", "{bcrypt}hash", "유저");
        given(userJpaRepository.findById(userId)).willReturn(Optional.of(user));

        User found = userQueryService.getUser(userId);

        assertThat(found).isSameAs(user);
    }

    @Test
    @DisplayName("존재하지 않는 ID 조회 시 USER_NOT_FOUND 예외를 던진다")
    void getUser_throwsWhenNotFound() {
        UUID userId = UUID.randomUUID();
        given(userJpaRepository.findById(userId)).willReturn(Optional.empty());

        assertThatThrownBy(() -> userQueryService.getUser(userId))
                .isInstanceOf(MoplException.class)
                .extracting("errorType")
                .isEqualTo(UserErrorType.USER_NOT_FOUND);
    }

    @Test
    @DisplayName("findById는 존재하지 않을 때 예외 대신 Optional.empty를 반환한다")
    void findById_returnsEmptyOptional() {
        UUID userId = UUID.randomUUID();
        given(userJpaRepository.findById(userId)).willReturn(Optional.empty());

        Optional<User> result = userQueryService.findById(userId);

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("이메일 조회 시 대소문자·공백을 정규화해 리포지토리를 조회한다")
    void findByEmail_normalizesInput() {
        User user = User.create("user@mopl.io", "{bcrypt}hash", "유저");
        given(userJpaRepository.findByEmail("user@mopl.io")).willReturn(Optional.of(user));

        Optional<User> result = userQueryService.findByEmail("  USER@MOPL.IO  ");

        assertThat(result).contains(user);
        verify(userJpaRepository).findByEmail("user@mopl.io");
    }

    @Test
    @DisplayName("이메일이 null이면 DB를 조회하지 않고 Optional.empty를 반환한다")
    void findByEmail_returnsEmptyWithoutQueryWhenNull() {
        Optional<User> result = userQueryService.findByEmail(null);

        assertThat(result).isEmpty();
        verifyNoInteractions(userJpaRepository);
    }

    @Test
    @DisplayName("matchesPassword는 사용자의 저장 해시로 비밀번호 비교를 위임한다")
    void matchesPassword_delegatesToHasher() {
        User user = User.create("user@mopl.io", "{bcrypt}hash", "유저");
        given(passwordHasher.matches("Pass1234!", "{bcrypt}hash")).willReturn(true);

        assertThat(userQueryService.matchesPassword(user, "Pass1234!")).isTrue();
    }

    @Test
    @DisplayName("matchesPassword는 사용자가 null이면 비교하지 않고 false를 반환한다")
    void matchesPassword_returnsFalseWhenUserIsNull() {
        assertThat(userQueryService.matchesPassword(null, "Pass1234!")).isFalse();

        verifyNoInteractions(passwordHasher);
    }
}
