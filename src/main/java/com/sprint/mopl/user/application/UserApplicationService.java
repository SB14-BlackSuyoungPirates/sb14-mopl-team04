package com.sprint.mopl.user.application;

import com.sprint.mopl.user.application.provided.UserUseCase;
import com.sprint.mopl.user.domain.User;
import java.util.Collection;
import java.util.Map;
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

    @Override
    public Map<UUID, User> getUsersByIds(Collection<UUID> userIds) {
        return userQueryService.getUsersByIds(userIds);
    }

    @Override
    public boolean existsById(UUID userId) {
        return userQueryService.existsById(userId);
    }

    @Override
    public boolean matchesPassword(User user, String rawPassword) {
        return userQueryService.matchesPassword(user, rawPassword);
    }

    @Override
    public User createSocialUser(String email, String name, String profileImageUrl) {
        return userCommandService.createSocialUser(email, name, profileImageUrl);
    }
}
