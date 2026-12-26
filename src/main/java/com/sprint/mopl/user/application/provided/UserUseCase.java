package com.sprint.mopl.user.application.provided;

import com.sprint.mopl.user.domain.User;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface UserUseCase {

    User getUser(UUID userId);

    Optional<User> findById(UUID userId);

    Optional<User> findByEmail(String email);

    Map<UUID, User> getUsersByIds(Collection<UUID> userIds);

    boolean existsById(UUID userId);

    boolean matchesPassword(User user, String rawPassword);

    User createSocialUser(String email, String name, String profileImageUrl);
}
