package com.sprint.mopl.user.application;

import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.global.exception.errortype.CommonErrorType;
import com.sprint.mopl.user.adapter.persistence.UserJpaRepository;
import com.sprint.mopl.user.application.provided.command.CreateUserCommand;
import com.sprint.mopl.user.application.provided.command.UserCommandUseCase;
import com.sprint.mopl.user.application.required.PasswordHasher;
import com.sprint.mopl.user.domain.User;
import com.sprint.mopl.user.domain.exception.UserErrorType;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class UserCommandService implements UserCommandUseCase {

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

        try {
            return userJpaRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw translateDuplicateConstraint(e);
        }
    }

    @Override
    public User createSocialUser(String email, String name, String profileImageUrl) {
        String normalizedEmail = User.normalizeEmail(email);
        if (normalizedEmail == null || normalizedEmail.isBlank()) {
            throw new MoplException(CommonErrorType.INVALID_REQUEST, Map.of("email", "이메일은 필수입니다"));
        }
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
