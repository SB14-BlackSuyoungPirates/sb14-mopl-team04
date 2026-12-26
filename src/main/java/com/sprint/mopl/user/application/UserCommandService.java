package com.sprint.mopl.user.application;

import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.user.adapter.persistence.UserJpaRepository;
import com.sprint.mopl.user.application.provided.command.CreateUserCommand;
import com.sprint.mopl.user.application.provided.command.UserCommandUseCase;
import com.sprint.mopl.user.application.required.PasswordHasher;
import com.sprint.mopl.user.domain.User;
import com.sprint.mopl.user.domain.exception.UserErrorType;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class UserCommandService implements UserCommandUseCase {

    // PostgreSQL이 V1__init.sql의 컬럼 UNIQUE 제약에 자동으로 붙인 이름
    private static final String EMAIL_UNIQUE_CONSTRAINT = "users_email_key";
    private static final String NAME_UNIQUE_CONSTRAINT = "users_name_key";
    private static final String DEFAULT_SOCIAL_NAME = "mopl_user";
    private static final int NAME_MAX_LENGTH = 50;

    private final UserJpaRepository userJpaRepository;
    private final PasswordHasher passwordHasher;

    @Override
    public User create(CreateUserCommand command) {
        String normalizedEmail = User.normalizeEmail(command.email());
        String trimmedName = command.name().strip();

        if (userJpaRepository.existsByEmail(normalizedEmail)) {
            throw new MoplException(UserErrorType.EMAIL_ALREADY_EXISTS);
        }
        if (userJpaRepository.existsByName(trimmedName)) {
            throw new MoplException(UserErrorType.NAME_ALREADY_EXISTS);
        }

        String encodedPassword = passwordHasher.hash(command.password());
        User user = User.create(normalizedEmail, encodedPassword, trimmedName);

        // 사전 검사를 동시에 통과한 요청은 DB UNIQUE 제약에서 걸리므로, 즉시 flush해 여기서 400으로 번역한다.
        try {
            return userJpaRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw translateDuplicateConstraint(e);
        }
    }

    @Override
    public User createSocialUser(String email, String name, String profileImageUrl) {
        String normalizedEmail = User.normalizeEmail(email);
        if (userJpaRepository.existsByEmail(normalizedEmail)) {
            throw new MoplException(UserErrorType.EMAIL_ALREADY_EXISTS);
        }

        String uniqueName = resolveUniqueSocialName(name);
        User socialUser = User.createSocial(normalizedEmail, uniqueName, profileImageUrl);

        try {
            return userJpaRepository.saveAndFlush(socialUser);
        } catch (DataIntegrityViolationException e) {
            throw translateDuplicateConstraint(e);
        }
    }

    // 소셜 제공자의 닉네임은 비어 있거나 기존 이름과 겹칠 수 있어, 50자 안에서 "_숫자" 접미사로 고유하게 만든다.
    private String resolveUniqueSocialName(String name) {
        String base = (name == null || name.isBlank()) ? DEFAULT_SOCIAL_NAME : name.strip();
        String candidate = truncate(base, NAME_MAX_LENGTH);
        int suffix = 1;
        while (userJpaRepository.existsByName(candidate)) {
            String tail = "_" + suffix++;
            candidate = truncate(base, NAME_MAX_LENGTH - tail.length()) + tail;
        }
        return candidate;
    }

    private static String truncate(String value, int maxLength) {
        if (value.length() <= maxLength) {
            return value;
        }
        int end = maxLength;
        // 이모지처럼 두 칸을 쓰는 문자가 잘려 깨지지 않도록 한 칸 앞에서 자른다.
        if (Character.isHighSurrogate(value.charAt(end - 1))) {
            end--;
        }
        return value.substring(0, end);
    }

    private RuntimeException translateDuplicateConstraint(DataIntegrityViolationException e) {
        String message = String.valueOf(e.getMostSpecificCause().getMessage());
        if (message.contains(EMAIL_UNIQUE_CONSTRAINT)) {
            return new MoplException(UserErrorType.EMAIL_ALREADY_EXISTS, e);
        }
        if (message.contains(NAME_UNIQUE_CONSTRAINT)) {
            return new MoplException(UserErrorType.NAME_ALREADY_EXISTS, e);
        }
        return e;
    }
}
