package com.sprint.mopl.dm.adapter.persistence;

import com.sprint.mopl.dm.application.required.DmUserReader;
import com.sprint.mopl.user.domain.User;
import jakarta.persistence.EntityManager;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class DmUserPersistenceAdapter implements DmUserReader {
    private final EntityManager entityManager;

    @Override
    public Optional<User> findById(UUID userId) {
        if (userId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(entityManager.find(User.class, userId));
    }
}
