package com.sprint.mopl.user.adapter.web.dto.response;

import com.sprint.mopl.global.type.Role;
import com.sprint.mopl.user.domain.User;
import java.time.Instant;
import java.util.UUID;

public record UserDto(
        UUID id,
        Instant createdAt,
        String email,
        String name,
        String profileImageUrl,
        Role role,
        boolean locked) {

    public static UserDto from(User user) {
        return new UserDto(
                user.getId(),
                user.getCreatedAt(),
                user.getEmail(),
                user.getName(),
                user.getProfileImageUrl(),
                user.getRole(),
                user.isLocked());
    }
}
