package com.sprint.mopl.global.config;

import com.sprint.mopl.global.exception.SecurityErrorResponder;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

// Security 기본 설정 — 모든 요청 허용 (JWT 인증·인가 및 쿠키 기반 CSRF 보호는 인증 도메인에서 구현)
@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

    private final SecurityErrorResponder securityErrorResponder;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(
                        session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .exceptionHandling(ex ->
                        ex.authenticationEntryPoint(securityErrorResponder)
                                .accessDeniedHandler(securityErrorResponder))
                .authorizeHttpRequests(auth ->
                        auth.requestMatchers(HttpMethod.POST, "/api/contents")
                                .hasRole("ADMIN")
                                .requestMatchers(HttpMethod.GET, "/api/contents", "/api/contents/*")
                                .authenticated()
                                .anyRequest()
                                .permitAll());

        // TODO: 인증 도메인에서 JWT 인증 필터와 쿠키 기반 CSRF 보호를 여기에 등록
        return http.build();
    }
}
