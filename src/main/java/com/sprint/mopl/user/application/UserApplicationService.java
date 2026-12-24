package com.sprint.mopl.user.application;

import com.sprint.mopl.user.application.provided.UserUseCase;
import com.sprint.mopl.user.domain.User;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserApplicationService implements UserUseCase {

    private final UserQueryService userQueryService;
    private final UserCommandService userCommandService;

    @Override
    public User getUser(UUID userId) {
        return userQueryService.getUser(userId);
    }

    @Override
    public Optional<User> findById(UUID userId) {
        return userQueryService.findById(userId);
    }

    @Override
    public Optional<User> findByEmail(String email) {
        return userQueryService.findByEmail(email);
    }
}
