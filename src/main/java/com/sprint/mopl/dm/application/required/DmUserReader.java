package com.sprint.mopl.dm.application.required;

import com.sprint.mopl.user.domain.User;
import java.util.Optional;
import java.util.UUID;

public interface DmUserReader {
    Optional<User> findById(UUID userId);
}
