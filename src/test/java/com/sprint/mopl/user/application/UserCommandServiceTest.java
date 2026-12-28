package com.sprint.mopl.user.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;

import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.global.exception.errortype.CommonErrorType;
import com.sprint.mopl.user.adapter.persistence.UserJpaRepository;
import com.sprint.mopl.user.application.provided.command.CreateUserCommand;
import com.sprint.mopl.user.application.required.PasswordHasher;
import com.sprint.mopl.user.domain.User;
import com.sprint.mopl.user.domain.exception.UserErrorType;
import java.sql.SQLException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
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

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t\n", "\u3000"})
    @DisplayName("소셜 가입 시 이메일이 없거나 공백이면 DB 조회 전에 INVALID_REQUEST 예외를 던진다")
    void createSocialUser_rejectsBlankEmail(String email) {
        assertThatThrownBy(() -> userCommandService.createSocialUser(email, "닉네임", null))
                .isInstanceOf(MoplException.class)
                .extracting("errorType")
                .isEqualTo(CommonErrorType.INVALID_REQUEST);

        verifyNoInteractions(userJpaRepository);
    }

    @Test
    @DisplayName("소셜 가입 시 이미 가입된 이메일이면 EMAIL_ALREADY_EXISTS 예외를 던진다")
    void createSocialUser_throwsOnDuplicateEmail() {
        given(userJpaRepository.existsByEmail("dup@kakao.com")).willReturn(true);

        assertThatThrownBy(
                        () -> userCommandService.createSocialUser(" Dup@Kakao.com ", "닉네임", null))
                .isInstanceOf(MoplException.class)
                .extracting("errorType")
                .isEqualTo(UserErrorType.EMAIL_ALREADY_EXISTS);
    }

    @Test
    @DisplayName("소셜 가입 시 이름이 겹치면 _숫자 접미사를 붙이고 비밀번호 없이 저장한다")
    void createSocialUser_appendsSuffixWhenNameTaken() {
        given(userJpaRepository.existsByEmail("k@kakao.com")).willReturn(false);
        given(userJpaRepository.existsByName("닉네임")).willReturn(true);
        given(userJpaRepository.existsByName("닉네임_1")).willReturn(true);
        given(userJpaRepository.existsByName("닉네임_2")).willReturn(false);
        given(userJpaRepository.saveAndFlush(any(User.class)))
                .willAnswer(inv -> inv.getArgument(0));

        User created =
                userCommandService.createSocialUser("k@kakao.com", " 닉네임 ", "https://cdn/p.png");

        assertThat(created.getName()).isEqualTo("닉네임_2");
        assertThat(created.getPassword()).isNull();
        assertThat(created.getProfileImageUrl()).isEqualTo("https://cdn/p.png");
    }
}
