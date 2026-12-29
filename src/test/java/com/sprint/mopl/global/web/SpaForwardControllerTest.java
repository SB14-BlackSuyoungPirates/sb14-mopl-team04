package com.sprint.mopl.global.web;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sprint.mopl.global.config.SecurityConfig;
import com.sprint.mopl.global.exception.GlobalExceptionHandler;
import com.sprint.mopl.global.exception.SecurityErrorResponder;
import com.sprint.mopl.support.WithLoginUser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(SpaForwardController.class)
@Import({SecurityConfig.class, SecurityErrorResponder.class, GlobalExceptionHandler.class})
class SpaForwardControllerTest {

    @Autowired private MockMvc mockMvc;

    @ParameterizedTest
    @ValueSource(
            strings = {
                "/sign-in",
                "/sign-up",
                "/reset-password",
                "/contents",
                "/contents/550e8400-e29b-41d4-a716-446655440000",
                "/playlists",
                "/playlists/550e8400-e29b-41d4-a716-446655440000",
                "/profiles",
                "/profiles/550e8400-e29b-41d4-a716-446655440000",
                "/conversations",
                "/conversations/with",
                "/conversations/550e8400-e29b-41d4-a716-446655440000",
                "/admin/users",
                "/not-found-page",
                "/unknown/nested/path"
            })
    @DisplayName("SPA 화면 경로 GET 요청은 index.html로 포워딩된다")
    void forwardSpaRoutesToIndexHtml(String path) throws Exception {
        mockMvc.perform(get(path))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "/api",
                "/api/non-existent",
                "/api/contents/unknown",
                "/ws",
                "/ws/info",
                "/oauth2/authorization/google",
                "/login/oauth2/code/kakao",
                "/actuator/prometheus",
                "/swagger-ui/index",
                "/v3/api-docs"
            })
    @DisplayName("백엔드 전용 경로는 index.html로 가로채지 않고 404를 반환한다")
    // 로그인이 필요한 경로(/api/contents/*)는 비로그인이면 401이 먼저 나와, 포워딩 여부를 보려면 로그인 상태여야 함
    @WithMockUser
    void doNotForwardBackendRoutes(String path) throws Exception {
        mockMvc.perform(get(path)).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/assets/missing.js", "/missing.css", "/favicon.ico"})
    @DisplayName("확장자가 포함된 없는 정적 리소스는 index.html로 포워딩하지 않고 404를 반환한다")
    void doNotForwardStaticResourcePaths(String path) throws Exception {
        mockMvc.perform(get(path)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("실제 정적 리소스(/favicon.svg)는 포워딩 없이 정상 서빙된다")
    void serveExistingStaticResourceWithoutForward() throws Exception {
        mockMvc.perform(get("/favicon.svg"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl(null));
    }

    @Test
    @WithLoginUser
    @DisplayName("없는 API POST 요청은 index.html로 가로채지 않고 404를 반환한다")
    void doNotForwardApiPostRequest() throws Exception {
        mockMvc.perform(post("/api/non-existent").with(csrf())).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api", "/api/non-existent", "/api/contents/unknown"})
    @DisplayName("로그인하지 않고 API 경로를 부르면 401 JSON을 반환한다")
    void anonymousApiRequestIsUnauthorized(String path) throws Exception {
        mockMvc.perform(get(path))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.exceptionName").value("UNAUTHORIZED"));
    }
}
