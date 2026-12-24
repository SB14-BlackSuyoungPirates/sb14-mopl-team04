package com.sprint.mopl.user.application;

import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.user.adapter.persistence.UserJpaRepository;
import com.sprint.mopl.user.application.provided.query.UserQueryUseCase;
import com.sprint.mopl.user.application.required.PasswordHasher;
import com.sprint.mopl.user.domain.User;
import com.sprint.mopl.user.domain.exception.UserErrorType;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserQueryService implements UserQueryUseCase {

    private final UserJpaRepository userJpaRepository;
    private final PasswordHasher passwordHasher;

    @Override
    public User getUser(UUID userId) {
        return userJpaRepository
                .findById(userId)
                .orElseThrow(() -> new MoplException(UserErrorType.USER_NOT_FOUND));
    }

    public Optional<User> findById(UUID userId) {
        return userJpaRepository.findById(userId);
    }

    public Optional<User> findByEmail(String email) {
        String normalizedEmail = User.normalizeEmail(email);

        if (normalizedEmail == null) {
            return Optional.empty();
        }
        return userJpaRepository.findByEmail(normalizedEmail);
    }

    public Map<UUID, User> getUsersByIds(Collection<UUID> userIds) {
        throw new UnsupportedOperationException();
    }

    public boolean existsById(UUID userId) {
        throw new UnsupportedOperationException();
    }
}
