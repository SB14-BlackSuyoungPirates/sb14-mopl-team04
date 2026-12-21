package com.sprint.mopl.user.application;

import com.sprint.mopl.user.adapter.persistence.UserJpaRepository;
import com.sprint.mopl.user.application.provided.command.UserCommandUseCase;
import com.sprint.mopl.user.application.required.PasswordHasher;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserCommandService implements UserCommandUseCase {
    private final UserJpaRepository userJpaRepository;
    private final PasswordHasher passwordHasher;
}
