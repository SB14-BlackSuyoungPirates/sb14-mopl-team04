package com.sprint.mopl.user.adapter.web.dto.response;

import com.sprint.mopl.user.domain.User;
import java.util.UUID;

public record UserSummary(UUID userId, String name, String profileImageUrl) {

    public static UserSummary from(User user) {
        return new UserSummary(user.getId(), user.getName(), user.getProfileImageUrl());
    }
}
