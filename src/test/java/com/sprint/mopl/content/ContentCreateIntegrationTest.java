package com.sprint.mopl.content;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.sprint.mopl.content.application.required.ThumbnailStorage;
import com.sprint.mopl.support.DatabaseCleaner;
import com.sprint.mopl.support.IntegrationTest;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

// 요청 → 컨트롤러 → 서비스 → 실제 PostgreSQL까지 한 번에 확인 (S3만 가짜로 대체)
@IntegrationTest
@AutoConfigureMockMvc
@WithMockUser(roles = "ADMIN")
class ContentCreateIntegrationTest {

    private static final String UPLOADED_URL =
            "https://test-bucket.s3.ap-northeast-2.amazonaws.com/contents/uploaded";

    private static final String VALID =
            """
            {"type":"movie","title":"인셉션","description":"꿈속의 꿈","tags":["SF"]}
            """;

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private DatabaseCleaner databaseCleaner;

    // 테스트가 실제 AWS에 파일을 올리지 않도록 저장소 포트만 가짜로 바꿈
    @MockitoBean private ThumbnailStorage thumbnailStorage;

    @AfterEach
    void tearDown() {
        // 요청 안에서 커밋되어 자동 롤백이 안 되므로 직접 비움
        databaseCleaner.clean();
    }

    @Test
    @DisplayName("썸네일과 함께 등록하면 contents·tags 테이블에 저장되고 201로 응답한다")
    void createsContentWithThumbnail() throws Exception {
        given(thumbnailStorage.upload(any())).willReturn(UPLOADED_URL);

        String body =
                mockMvc.perform(
                                multipart("/api/contents")
                                        .file(
                                                requestPart(
                                                        """
                                                        {"type":"movie","title":"인셉션","description":"꿈속의 꿈","tags":["SF","스릴러"]}
                                                        """))
                                        .file(
                                                new MockMultipartFile(
                                                        "thumbnail",
                                                        "poster.png",
                                                        MediaType.IMAGE_PNG_VALUE,
                                                        new byte[] {1, 2, 3})))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.thumbnailUrl").value(UPLOADED_URL))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(StandardCharsets.UTF_8);

        UUID id = UUID.fromString(JsonPath.read(body, "$.id"));
        Map<String, Object> row =
                jdbcTemplate.queryForMap("SELECT * FROM contents WHERE id = ?", id);
        assertThat(row.get("type")).isEqualTo("movie");
        assertThat(row.get("title")).isEqualTo("인셉션");
        assertThat(row.get("description")).isEqualTo("꿈속의 꿈");
        assertThat(row.get("thumbnail_url")).isEqualTo(UPLOADED_URL);
        assertThat(row.get("external_source")).isEqualTo("MANUAL");
        assertThat(row.get("external_id")).isNull();
        assertThat(row.get("review_count")).isEqualTo(0);
        assertThat(row.get("watcher_count")).isEqualTo(0L);
        assertThat(row.get("average_rating")).isEqualTo(0.0);
        assertThat(row.get("created_at")).isNotNull();
        assertThat(row.get("deleted_at")).isNull();
        assertThat(tagsOf(id)).containsExactlyInAnyOrder("SF", "스릴러");
        then(thumbnailStorage).should(never()).delete(any());
    }

    @Test
    @DisplayName("썸네일 없이 등록하면 저장소를 부르지 않고 빈 썸네일 URL로 저장된다")
    void createsContentWithoutThumbnail() throws Exception {
        String body =
                mockMvc.perform(
                                multipart("/api/contents")
                                        .file(
                                                requestPart(
                                                        """
                                                        {"type":"sport","title":"결승전","description":"경기 요약","tags":[]}
                                                        """)))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.thumbnailUrl").value(""))
                        .andExpect(jsonPath("$.tags").isEmpty())
                        .andReturn()
                        .getResponse()
                        .getContentAsString(StandardCharsets.UTF_8);

        UUID id = UUID.fromString(JsonPath.read(body, "$.id"));
        then(thumbnailStorage).should(never()).upload(any());
        assertThat(
                        jdbcTemplate.queryForObject(
                                "SELECT thumbnail_url FROM contents WHERE id = ?",
                                String.class,
                                id))
                .isEmpty();
        assertThat(tagsOf(id)).isEmpty();
    }

    @Test
    @DisplayName("수동 등록은 외부 ID가 없어도 여러 건 저장된다 — uq_contents_external에 걸리지 않음")
    void allowsMultipleManualContents() throws Exception {
        String request =
                """
                {"type":"movie","title":"인셉션","description":"꿈속의 꿈","tags":["SF"]}
                """;

        mockMvc.perform(multipart("/api/contents").file(requestPart(request)))
                .andExpect(status().isCreated());
        mockMvc.perform(multipart("/api/contents").file(requestPart(request)))
                .andExpect(status().isCreated());

        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM contents", Long.class))
                .isEqualTo(2L);
    }

    @Test
    @DisplayName("검증에 실패한 요청은 아무것도 저장하지 않는다")
    void savesNothingWhenValidationFails() throws Exception {
        mockMvc.perform(
                        multipart("/api/contents")
                                .file(
                                        requestPart(
                                                """
                                                {"type":"movie","title":"","description":"꿈속의 꿈","tags":["SF"]}
                                                """)))
                .andExpect(status().isBadRequest());

        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM contents", Long.class))
                .isZero();
    }

    @Test
    @DisplayName("save()는 통과했지만 커밋 때 DB 제약에 걸려 롤백되면, 올린 썸네일을 한 번 지우고 아무것도 저장하지 않는다")
    void deletesUploadedThumbnailWhenCommitFails() throws Exception {
        // thumbnail_url은 varchar(500) — 501자 URL은 INSERT가 실제로 나가는 커밋 시점에야 실패한다
        String tooLongUrl = "https://cdn.example.com/contents/" + "a".repeat(468);
        assertThat(tooLongUrl).hasSize(501);
        given(thumbnailStorage.upload(any())).willReturn(tooLongUrl);

        mockMvc.perform(multipart("/api/contents").file(requestPart(VALID)).file(thumbnailPart()))
                .andExpect(status().is5xxServerError());

        then(thumbnailStorage).should().delete(tooLongUrl);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM contents", Long.class))
                .isZero();
    }

    @Test
    @WithAnonymousUser
    @DisplayName("로그인하지 않은 요청은 401이고, 썸네일 업로드도 DB 저장도 일어나지 않는다")
    void rejectsAnonymousWithoutSideEffects() throws Exception {
        mockMvc.perform(multipart("/api/contents").file(requestPart(VALID)).file(thumbnailPart()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.exceptionName").value("UNAUTHORIZED"));

        then(thumbnailStorage).should(never()).upload(any());
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM contents", Long.class))
                .isZero();
    }

    @Test
    @WithMockUser(roles = "USER")
    @DisplayName("관리자가 아닌 사용자의 요청은 403이고, 썸네일 업로드도 DB 저장도 일어나지 않는다")
    void rejectsNonAdminWithoutSideEffects() throws Exception {
        mockMvc.perform(multipart("/api/contents").file(requestPart(VALID)).file(thumbnailPart()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.exceptionName").value("FORBIDDEN"));

        then(thumbnailStorage).should(never()).upload(any());
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM contents", Long.class))
                .isZero();
    }

    private List<String> tagsOf(UUID contentId) {
        return jdbcTemplate.queryForList(
                "SELECT name FROM tags WHERE content_id = ?", String.class, contentId);
    }

    private static MockMultipartFile requestPart(String json) {
        return new MockMultipartFile(
                "request",
                "",
                MediaType.APPLICATION_JSON_VALUE,
                json.getBytes(StandardCharsets.UTF_8));
    }

    private static MockMultipartFile thumbnailPart() {
        return new MockMultipartFile(
                "thumbnail", "poster.png", MediaType.IMAGE_PNG_VALUE, new byte[] {1, 2, 3});
    }
}
