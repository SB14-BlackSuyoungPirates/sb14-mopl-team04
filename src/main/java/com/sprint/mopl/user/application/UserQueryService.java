package com.sprint.mopl.user.application;

import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.user.adapter.persistence.UserJpaRepository;
import com.sprint.mopl.user.application.provided.query.UserQueryUseCase;
import com.sprint.mopl.user.application.required.PasswordHasher;
import com.sprint.mopl.user.domain.User;
import com.sprint.mopl.user.domain.exception.UserErrorType;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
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
        // -> id 기준 Map에 담아 Map.copyOf로 반환

        if (userIds == null || userIds.isEmpty()) {
            return Map.of();
        }

        Set<UUID> uniqueIds = new HashSet<>(userIds);
        List<User> users = userJpaRepository.findAllById(uniqueIds);

        Map<UUID, User> result = new HashMap<>();
        for (User user : users) {
            result.put(user.getId(), user);
        }

        return Map.copyOf(result);
    }

    public boolean existsById(UUID userId) {
        return userJpaRepository.existsById(userId);
    }

    public boolean matchesPassword(User user, String rawPassword) {
        if (user == null) {
            return false;
        }
        return passwordHasher.matches(rawPassword, user.getPassword());
    }
}
