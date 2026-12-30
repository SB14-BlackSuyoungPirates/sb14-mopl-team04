package com.sprint.mopl.user.adapter.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.sprint.mopl.support.DatabaseCleaner;
import com.sprint.mopl.support.IntegrationTest;
import com.sprint.mopl.support.WithLoginUser;
import com.sprint.mopl.user.application.provided.UserUseCase;
import com.sprint.mopl.user.domain.User;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
@AutoConfigureMockMvc
class UserSignUpIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserUseCase userUseCase;
    @Autowired private DatabaseCleaner databaseCleaner;

    @BeforeEach
    void setUp() {
        databaseCleaner.clean();
    }

    @AfterEach
    void tearDown() {
        databaseCleaner.clean();
    }

    @Test
    @DisplayName("회원가입은 201과 함께 비밀번호 없이 응답하고, 발급된 ID로 단건 조회하면 200이다")
    @WithLoginUser
    void signUpAndGetUser() throws Exception {
        String body =
                """
                {"name":"홍길동","email":"Hong@MOPL.IO","password":"Password1!"}
                """;

        String response =
                mockMvc.perform(
                                post("/api/users")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(body))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.email").value("hong@mopl.io"))
                        .andExpect(jsonPath("$.name").value("홍길동"))
                        .andExpect(jsonPath("$.role").value("USER"))
                        .andExpect(jsonPath("$.locked").value(false))
                        .andExpect(jsonPath("$.password").doesNotExist())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        String id = JsonPath.read(response, "$.id");

        mockMvc.perform(get("/api/users/{userId}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    @DisplayName("이미 가입된 이메일로 다시 가입하면 400 EMAIL_ALREADY_EXISTS를 반환한다")
    void signUp_rejectsDuplicateEmail() throws Exception {
        userUseCase.createSocialUser("dup@mopl.io", "기존유저", null);
        String body =
                """
                {"name":"새유저","email":"DUP@mopl.io","password":"Password1!"}
                """;

        mockMvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.exceptionName").value("EMAIL_ALREADY_EXISTS"));
    }

    @Test
    @DisplayName("한글 25자(75바이트) 비밀번호로 가입하면 400과 password 상세 오류를 반환한다")
    void signUp_rejectsOver72Utf8Bytes() throws Exception {
        String body =
                """
                {"name":"테스트","email":"k@mopl.io","password":"%s"}
                """
                        .formatted("가".repeat(25));

        mockMvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.password").exists());
    }

    @Test
    @DisplayName("존재하지 않는 사용자를 단건 조회하면 404를 반환한다")
    @WithLoginUser
    void getUser_returns404WhenNotFound() throws Exception {
        mockMvc.perform(get("/api/users/{userId}", UUID.randomUUID()))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("소셜 가입은 빈 이름 기본값·중복 접미사·50자 제한을 처리하고 비밀번호는 비워 둔다")
    void createSocialUser_handlesBlankDuplicateAndLongName() {
        User u1 = userUseCase.createSocialUser("k1@kakao.com", "   ", null);
        User u2 = userUseCase.createSocialUser("k2@kakao.com", "mopl_user", "https://cdn/p.png");
        User u3 = userUseCase.createSocialUser("k3@kakao.com", "가".repeat(60), null);
        User u4 = userUseCase.createSocialUser("k4@kakao.com", "가".repeat(60), null);

        assertThat(u1.getName()).isEqualTo("mopl_user");
        assertThat(u1.getPassword()).isNull();
        assertThat(u2.getName()).isEqualTo("mopl_user_1");
        assertThat(u2.getProfileImageUrl()).isEqualTo("https://cdn/p.png");
        assertThat(u3.getName()).isEqualTo("가".repeat(50));
        assertThat(u4.getName()).isEqualTo("가".repeat(48) + "_1");
    }
}
