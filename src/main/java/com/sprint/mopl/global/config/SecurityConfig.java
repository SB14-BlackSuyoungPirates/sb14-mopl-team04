package com.sprint.mopl.global.config;

import com.sprint.mopl.auth.adapter.security.JwtAuthenticationFilter;
import com.sprint.mopl.auth.application.provided.AuthTokenUseCase;
import com.sprint.mopl.global.exception.SecurityErrorResponder;
import jakarta.servlet.DispatcherType;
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
                        auth.dispatcherTypeMatchers(
                                        DispatcherType.FORWARD,
                                        DispatcherType.ERROR,
                                        DispatcherType.ASYNC)
                                .permitAll()
                                .requestMatchers(
                                        HttpMethod.POST,
                                        "/api/auth/sign-in",
                                        "/api/auth/sign-out",
                                        "/api/auth/refresh",
                                        "/api/auth/reset-password",
                                        "/api/users")
                                .permitAll()
                                .requestMatchers(HttpMethod.GET, "/api/auth/csrf-token")
                                .permitAll()
                                .requestMatchers(
                                        "/ws/**",
                                        "/oauth2/**",
                                        "/login/oauth2/**",
                                        "/actuator/health",
                                        "/swagger-ui/**",
                                        "/swagger-ui.html",
                                        "/v3/api-docs/**")
                                .permitAll()
                                .requestMatchers(HttpMethod.GET, "/api/users")
                                .hasRole("ADMIN")
                                .requestMatchers(
                                        HttpMethod.PATCH,
                                        "/api/users/*/role",
                                        "/api/users/*/locked")
                                .hasRole("ADMIN")
                                .requestMatchers(HttpMethod.POST, "/api/contents")
                                .hasRole("ADMIN")
                                .requestMatchers("/api/**")
                                .authenticated()
                                .anyRequest()
                                .permitAll());

        authTokenUseCaseProvider.ifAvailable(authTokenUseCase ->
                http.addFilterBefore(
                        new JwtAuthenticationFilter(authTokenUseCase),
                        UsernamePasswordAuthenticationFilter.class));
        return http.build();
    }
}
