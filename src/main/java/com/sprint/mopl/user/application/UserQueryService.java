package com.sprint.mopl.user.application;

import com.sprint.mopl.user.adapter.persistence.UserJpaRepository;
import com.sprint.mopl.user.application.provided.query.UserQueryUseCase;
import com.sprint.mopl.user.application.required.PasswordHasher;
import com.sprint.mopl.user.domain.User;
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
        throw new UnsupportedOperationException();
    }

    public Optional<User> findById(UUID userId) {
        throw new UnsupportedOperationException();
    }

    public Optional<User> findByEmail(String email) {
        throw new UnsupportedOperationException();
    }
}
