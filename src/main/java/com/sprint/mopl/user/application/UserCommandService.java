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
        throw new UnsupportedOperationException();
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
