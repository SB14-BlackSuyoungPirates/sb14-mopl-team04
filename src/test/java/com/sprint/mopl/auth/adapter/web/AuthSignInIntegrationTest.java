package com.sprint.mopl.auth.adapter.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.sprint.mopl.support.DatabaseCleaner;
import com.sprint.mopl.support.IntegrationTest;
import com.sprint.mopl.user.application.provided.command.CreateUserCommand;
import com.sprint.mopl.user.application.provided.command.UserCommandUseCase;
import com.sprint.mopl.user.domain.User;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@IntegrationTest
@AutoConfigureMockMvc
class AuthSignInIntegrationTest {

    private static final String EMAIL = "signin@mopl.io";
    private static final String PASSWORD = "Password1!";
    private static final String SIGN_IN = "/api/auth/sign-in";

    @Autowired private MockMvc mockMvc;
    @Autowired private UserCommandUseCase userCommandUseCase;
    @Autowired private DatabaseCleaner databaseCleaner;

    private User user;

    @BeforeEach
    void setUp() {
        databaseCleaner.clean();
        user = userCommandUseCase.create(new CreateUserCommand("로그인유저", EMAIL, PASSWORD));
    }

    @AfterEach
    void tearDown() {
        databaseCleaner.clean();
    }

    @Test
    @DisplayName("폼 로그인은 200과 함께 본문에 액세스 토큰·사용자 정보, 헤더에 HttpOnly 리프레시 쿠키를 준다")
    void signInWithForm() throws Exception {
        MockHttpServletResponse response = signIn().andReturn().getResponse();

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat((String) JsonPath.read(response.getContentAsString(), "$.accessToken"))
                .isNotBlank();
        assertThat((String) JsonPath.read(response.getContentAsString(), "$.userDto.email"))
                .isEqualTo(EMAIL);
        assertThat(response.getHeader(HttpHeaders.SET_COOKIE))
                .startsWith("REFRESH_TOKEN=")
                .contains("HttpOnly", "Path=/api/auth", "SameSite=Lax", "Max-Age=");
    }

    @Test
    @DisplayName("토큰 없이 보호 API를 부르면 401 JSON, 로그인 토큰을 붙이면 200이다")
    void protectedApiRequiresAccessToken() throws Exception {
        mockMvc.perform(get("/api/users/{userId}", user.getId()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.exceptionName").value("UNAUTHORIZED"));

        String body = signIn().andReturn().getResponse().getContentAsString();
        String accessToken = JsonPath.read(body, "$.accessToken");

        mockMvc.perform(
                        get("/api/users/{userId}", user.getId())
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(EMAIL));
    }

    @Test
    @DisplayName("Swagger에 로그인은 사전 인증 없이 폼 본문으로 요청하도록 표시된다")
    void documentsSignInAsFormBody() throws Exception {
        String operation = "$.paths['" + SIGN_IN + "'].post";
        String form = operation + ".requestBody.content['application/x-www-form-urlencoded']";

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(operation + ".requestBody.required").value(true))
                .andExpect(jsonPath(operation + ".parameters[?(@.in == 'query')]").doesNotExist())
                .andExpect(jsonPath(operation + ".security").isEmpty())
                .andExpect(
                        jsonPath(form + ".schema['$ref']")
                                .value("#/components/schemas/SignInRequest"));
    }

    @ParameterizedTest
    @MethodSource("formsWithQueryCredentials")
    @DisplayName("로그인 정보의 일부라도 쿼리로 보내면 400으로 거절하고 쿠키를 발급하지 않는다")
    void rejectsQueryCredentials(MockHttpServletRequestBuilder request) throws Exception {
        mockMvc.perform(request)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.exceptionName").value("INVALID_REQUEST"))
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
    }

    private static Stream<MockHttpServletRequestBuilder> formsWithQueryCredentials() {
        return Stream.of(
                loginForm().queryParam("username", EMAIL).queryParam("password", PASSWORD),
                loginForm().formField("username", EMAIL).queryParam("password", PASSWORD),
                loginForm().queryParam("username", EMAIL).formField("password", PASSWORD));
    }

    @ParameterizedTest
    @MethodSource("invalidForms")
    @DisplayName("필수값이 없거나 이메일 형식이 잘못되면 400과 필드 오류를 반환한다")
    void rejectsInvalidForm(MockHttpServletRequestBuilder request, String field) throws Exception {
        mockMvc.perform(request)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.exceptionName").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.details." + field).exists())
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
    }

    private static Stream<Arguments> invalidForms() {
        return Stream.of(
                Arguments.of(loginForm().formField("password", PASSWORD), "username"),
                Arguments.of(loginForm().formField("username", EMAIL), "password"),
                Arguments.of(loginForm("", PASSWORD), "username"),
                Arguments.of(loginForm(EMAIL, ""), "password"),
                Arguments.of(loginForm("  ", PASSWORD), "username"),
                Arguments.of(loginForm(EMAIL, "  "), "password"),
                Arguments.of(loginForm("invalid", PASSWORD), "username"));
    }

    @Test
    @DisplayName("JSON으로 로그인하면 415로 거절한다")
    void signInWithJsonIsUnsupported() throws Exception {
        mockMvc.perform(
                        post(SIGN_IN)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"username":"%s","password":"%s"}
                                        """
                                                .formatted(EMAIL, PASSWORD)))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    @DisplayName("로그인 화면(/sign-in)은 토큰 없이도 200이다")
    void signInPageIsPublic() throws Exception {
        mockMvc.perform(get("/sign-in")).andExpect(status().isOk());
    }

    private ResultActions signIn() throws Exception {
        return mockMvc.perform(loginForm(EMAIL, PASSWORD));
    }

    private static MockHttpServletRequestBuilder loginForm(String username, String password) {
        return loginForm().formField("username", username).formField("password", password);
    }

    private static MockHttpServletRequestBuilder loginForm() {
        return post(SIGN_IN).contentType(MediaType.APPLICATION_FORM_URLENCODED);
    }
}
