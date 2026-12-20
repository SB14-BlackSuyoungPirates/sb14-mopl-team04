package com.sprint.mopl.global.security;

import com.sprint.mopl.global.type.Role;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

// 로그인한 사용자 정보(id·이메일·권한)를 모든 도메인이 같은 타입으로 받기 위한 인증 객체
// 사용 예시: 컨트롤러 파라미터에 @AuthenticationPrincipal LoginUser
public record LoginUser(UUID id, String email, Role role) implements UserDetails {

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getPassword() {
        return null;
    }

    @Override
    public String getUsername() {
        return email;
    }
}
