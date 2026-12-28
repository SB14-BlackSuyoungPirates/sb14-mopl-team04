package com.sprint.mopl.user.application.provided.command;

import com.sprint.mopl.user.domain.User;

public interface UserCommandUseCase {

    User create(CreateUserCommand command);

    User createSocialUser(String email, String name, String profileImageUrl);
}
