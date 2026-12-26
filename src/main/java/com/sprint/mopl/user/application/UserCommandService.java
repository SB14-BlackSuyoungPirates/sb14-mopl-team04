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
