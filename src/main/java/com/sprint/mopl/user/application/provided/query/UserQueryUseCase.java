package com.sprint.mopl.user.application.provided.query;

import com.sprint.mopl.user.domain.User;
import java.util.UUID;

public interface UserQueryUseCase {

    User getUser(UUID userId);
}
