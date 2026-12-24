package com.sprint.mopl.user.adapter.web.dto.response;

import com.sprint.mopl.user.domain.User;
import java.util.UUID;

public record UserSummary(
        UUID userId, // 사용자 ID
        String name, // 사용자 이름
        String profileImageUrl // 사용자 프로필 이미지 URL
        ) {

    public static UserSummary from(User user) {
        return new UserSummary(user.getId(), user.getName(), user.getProfileImageUrl());
    }
}
