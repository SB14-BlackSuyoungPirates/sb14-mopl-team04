package com.sprint.mopl.user.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.user.adapter.persistence.UserJpaRepository;
import com.sprint.mopl.user.application.provided.command.CreateUserCommand;
import com.sprint.mopl.user.application.required.PasswordHasher;
import com.sprint.mopl.user.domain.User;
import com.sprint.mopl.user.domain.exception.UserErrorType;
import java.sql.SQLException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(MockitoExtension.class)
class UserCommandServiceTest {

    @Mock private UserJpaRepository userJpaRepository;
    @Mock private PasswordHasher passwordHasher;
    @InjectMocks private UserCommandService userCommandService;

    @Test
    @DisplayName("정상 가입 시 이메일 정규화·이름 공백 제거·비밀번호 해싱 후 저장한다")
    void create_normalizesAndHashes() {
        CreateUserCommand cmd = new CreateUserCommand("  홍길동  ", "  Hong@MOPL.IO  ", "Password1!");
        given(userJpaRepository.existsByEmail("hong@mopl.io")).willReturn(false);
        given(userJpaRepository.existsByName("홍길동")).willReturn(false);
        given(passwordHasher.hash("Password1!")).willReturn("{bcrypt}encoded");
        given(userJpaRepository.saveAndFlush(any(User.class)))
                .willAnswer(inv -> inv.getArgument(0));

        User created = userCommandService.create(cmd);

        assertThat(created.getEmail()).isEqualTo("hong@mopl.io");
        assertThat(created.getName()).isEqualTo("홍길동");
        assertThat(created.getPassword()).isEqualTo("{bcrypt}encoded");
    }

    @Test
    @DisplayName("중복 이메일 가입 시 EMAIL_ALREADY_EXISTS 예외를 던진다")
    void create_throwsOnDuplicateEmail() {
        CreateUserCommand cmd = new CreateUserCommand("홍길동", "dup@mopl.io", "Password1!");
        given(userJpaRepository.existsByEmail("dup@mopl.io")).willReturn(true);

        assertThatThrownBy(() -> userCommandService.create(cmd))
                .isInstanceOf(MoplException.class)
                .extracting("errorType")
                .isEqualTo(UserErrorType.EMAIL_ALREADY_EXISTS);
    }

    @Test
    @DisplayName("중복 이름 가입 시 NAME_ALREADY_EXISTS 예외를 던진다")
    void create_throwsOnDuplicateName() {
        CreateUserCommand cmd = new CreateUserCommand("중복닉", "new@mopl.io", "Password1!");
        given(userJpaRepository.existsByEmail("new@mopl.io")).willReturn(false);
        given(userJpaRepository.existsByName("중복닉")).willReturn(true);

        assertThatThrownBy(() -> userCommandService.create(cmd))
                .isInstanceOf(MoplException.class)
                .extracting("errorType")
                .isEqualTo(UserErrorType.NAME_ALREADY_EXISTS);
    }

    @Test
    @DisplayName("저장 시 이름 UNIQUE 제약 위반은 NAME_ALREADY_EXISTS로 번역한다")
    void create_translatesNameConstraintViolation() {
        CreateUserCommand cmd = new CreateUserCommand("경합닉", "race@mopl.io", "Password1!");
        given(userJpaRepository.existsByEmail("race@mopl.io")).willReturn(false);
        given(userJpaRepository.existsByName("경합닉")).willReturn(false);
        given(passwordHasher.hash("Password1!")).willReturn("{bcrypt}encoded");
        given(userJpaRepository.saveAndFlush(any(User.class)))
                .willThrow(
                        new DataIntegrityViolationException(
                                "duplicate",
                                new SQLException(
                                        "duplicate key value violates unique constraint \"users_name_key\"")));

        assertThatThrownBy(() -> userCommandService.create(cmd))
                .isInstanceOf(MoplException.class)
                .extracting("errorType")
                .isEqualTo(UserErrorType.NAME_ALREADY_EXISTS);
    }

    @Test
    @DisplayName("알 수 없는 제약 위반은 번역하지 않고 원래 예외를 그대로 던진다")
    void create_rethrowsUnknownConstraintViolation() {
        CreateUserCommand cmd = new CreateUserCommand("유저", "user@mopl.io", "Password1!");
        given(userJpaRepository.existsByEmail("user@mopl.io")).willReturn(false);
        given(userJpaRepository.existsByName("유저")).willReturn(false);
        given(passwordHasher.hash("Password1!")).willReturn("{bcrypt}encoded");
        DataIntegrityViolationException unknown =
                new DataIntegrityViolationException("other", new SQLException("other_constraint"));
        given(userJpaRepository.saveAndFlush(any(User.class))).willThrow(unknown);

        assertThatThrownBy(() -> userCommandService.create(cmd)).isSameAs(unknown);
    }
}
