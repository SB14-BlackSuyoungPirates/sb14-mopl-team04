package com.sprint.mopl.global.config;

import com.sprint.mopl.auth.adapter.security.JwtAuthenticationFilter;
import com.sprint.mopl.auth.application.provided.AuthTokenUseCase;
import com.sprint.mopl.global.exception.SecurityErrorResponder;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

    private final SecurityErrorResponder securityErrorResponder;
    private final ObjectProvider<AuthTokenUseCase> authTokenUseCaseProvider;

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
                                .anyRequest()
                                .permitAll());

        authTokenUseCaseProvider.ifAvailable(authTokenUseCase ->
                http.addFilterBefore(
                        new JwtAuthenticationFilter(authTokenUseCase),
                        UsernamePasswordAuthenticationFilter.class));
        return http.build();
    }
}
