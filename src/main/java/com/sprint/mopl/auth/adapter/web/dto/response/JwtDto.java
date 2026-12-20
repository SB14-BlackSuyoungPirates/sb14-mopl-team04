package com.sprint.mopl.auth.adapter.web.dto.response;

import com.sprint.mopl.user.adapter.web.dto.response.UserDto;

public record JwtDto(
        UserDto userDto, // 로그인한 사용자 정보
        String accessToken) {} // 액세스 토큰
