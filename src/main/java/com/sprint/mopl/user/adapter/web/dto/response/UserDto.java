package com.sprint.mopl.user.adapter.web.dto.response;

import com.sprint.mopl.global.type.Role;
import com.sprint.mopl.user.domain.User;
import java.time.Instant;
import java.util.UUID;

public record UserDto(
        UUID id, // 사용자 ID
        Instant createdAt, // 사용자 생성 시간
        String email, // 이메일
        String name, // 사용자 이름
        String profileImageUrl, // 프로필 이미지 URL
        Role role, // 사용자 역할
        boolean locked // 계정 잠금 여부
        ) {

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
