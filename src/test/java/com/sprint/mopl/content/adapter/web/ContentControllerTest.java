package com.sprint.mopl.content.adapter.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sprint.mopl.content.adapter.web.dto.request.ContentCreateRequest;
import com.sprint.mopl.content.adapter.web.dto.request.ContentSearchRequest;
import com.sprint.mopl.content.adapter.web.dto.response.ContentDto;
import com.sprint.mopl.content.application.provided.ContentUseCase;
import com.sprint.mopl.content.domain.exception.ContentErrorType;
import com.sprint.mopl.global.config.SecurityConfig;
import com.sprint.mopl.global.dto.CursorResponse;
import com.sprint.mopl.global.exception.GlobalExceptionHandler;
import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.global.exception.SecurityErrorResponder;
import com.sprint.mopl.global.type.ContentType;
import com.sprint.mopl.global.type.SortDirection;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.multipart.MultipartFile;

@WebMvcTest(ContentController.class)
// 기본은 관리자로 요청 — 권한 검사를 통과해야 컨트롤러 동작을 볼 수 있음 (권한 자체는 Authorization에서 확인)
@Import({SecurityConfig.class, SecurityErrorResponder.class, GlobalExceptionHandler.class})
@WithMockUser(roles = "ADMIN")
class ContentControllerTest {

    private static final String VALID_REQUEST =
            """
            {"type":"movie","title":"인셉션","description":"꿈속의 꿈","tags":["SF","스릴러"]}
            """;

    @Autowired private MockMvc mockMvc;

    @MockitoBean private ContentUseCase contentUseCase;

    @Nested
    @DisplayName("GET /api/contents — 목록 조회")
    class FindAll {

        private static final String REQUIRED = "limit=10&sortBy=createdAt&sortDirection=DESCENDING";

        @Test
        @DisplayName("UseCase가 준 목록을 커서 응답 형식 그대로 200으로 응답한다")
        void returnsCursorResponse() throws Exception {
            UUID id = UUID.randomUUID();
            given(contentUseCase.findAll(any()))
                    .willReturn(
                            new CursorResponse<>(
                                    List.of(
                                            new ContentDto(
                                                    id,
                                                    ContentType.movie,
                                                    "인셉션",
                                                    "꿈속의 꿈",
                                                    "https://cdn.example.com/contents/poster.png",
                                                    List.of("SF"),
                                                    4.5,
                                                    10,
                                                    3L)),
                                    null,
                                    null,
                                    true,
                                    5,
                                    "createdAt",
                                    SortDirection.DESCENDING));

            mockMvc.perform(get("/api/contents?" + REQUIRED))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[0].id").value(id.toString()))
                    .andExpect(jsonPath("$.data[0].title").value("인셉션"))
                    .andExpect(jsonPath("$.hasNext").value(true))
                    .andExpect(jsonPath("$.totalCount").value(5))
                    .andExpect(jsonPath("$.sortBy").value("createdAt"))
                    .andExpect(jsonPath("$.sortDirection").value("DESCENDING"));
        }

        @Test
        @DisplayName("쿼리 파라미터 8개를 요청 DTO에 담아 UseCase에 넘긴다")
        void bindsQueryParameters() throws Exception {
            UUID idAfter = UUID.randomUUID();

            mockMvc.perform(
                            get("/api/contents")
                                    .param("typeEqual", "movie")
                                    .param("keywordLike", "인셉")
                                    .param("tagsIn", "SF", "스릴러")
                                    .param("cursor", "2026-12-01T00:00:00Z")
                                    .param("idAfter", idAfter.toString())
                                    .param("limit", "20")
                                    .param("sortBy", "rate")
                                    .param("sortDirection", "ASCENDING"))
                    .andExpect(status().isOk());

            ArgumentCaptor<ContentSearchRequest> captor =
                    ArgumentCaptor.forClass(ContentSearchRequest.class);
            then(contentUseCase).should().findAll(captor.capture());
            ContentSearchRequest request = captor.getValue();
            assertThat(request.typeEqual()).isEqualTo(ContentType.movie);
            assertThat(request.keywordLike()).isEqualTo("인셉");
            assertThat(request.tagsIn()).containsExactly("SF", "스릴러");
            assertThat(request.cursor()).isEqualTo("2026-12-01T00:00:00Z");
            assertThat(request.idAfter()).isEqualTo(idAfter);
            assertThat(request.limit()).isEqualTo(20);
            assertThat(request.sortBy()).isEqualTo("rate");
            assertThat(request.sortDirection()).isEqualTo(SortDirection.ASCENDING);
        }

        @Test
        @DisplayName("필터와 커서 없이 필수 값만 보내도 된다")
        void allowsOnlyRequiredParameters() throws Exception {
            mockMvc.perform(get("/api/contents?" + REQUIRED)).andExpect(status().isOk());

            ArgumentCaptor<ContentSearchRequest> captor =
                    ArgumentCaptor.forClass(ContentSearchRequest.class);
            then(contentUseCase).should().findAll(captor.capture());
            assertThat(captor.getValue().typeEqual()).isNull();
            assertThat(captor.getValue().keywordLike()).isNull();
            assertThat(captor.getValue().cursor()).isNull();
            assertThat(captor.getValue().idAfter()).isNull();
        }

        @Test
        @WithAnonymousUser
        @DisplayName("비로그인이면 401이고 UseCase를 부르지 않는다")
        void rejectsAnonymous() throws Exception {
            mockMvc.perform(get("/api/contents?" + REQUIRED))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.exceptionName").value("UNAUTHORIZED"));

            then(contentUseCase).should(never()).findAll(any());
        }

        // 등록과 달리 조회는 역할을 따지지 않는다
        @Test
        @WithMockUser(roles = "USER")
        @DisplayName("관리자가 아닌 일반 사용자도 조회할 수 있다")
        void allowsUser() throws Exception {
            mockMvc.perform(get("/api/contents?" + REQUIRED)).andExpect(status().isOk());
        }

        @ParameterizedTest(name = "sortBy={0}")
        @ValueSource(strings = {"createdAt", "watcherCount", "rate"})
        @DisplayName("명세의 정렬 이름 3가지는 모두 받는다")
        void acceptsSupportedSortBy(String sortBy) throws Exception {
            mockMvc.perform(
                            get("/api/contents?limit=10&sortDirection=DESCENDING")
                                    .param("sortBy", sortBy))
                    .andExpect(status().isOk());
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("invalidQueries")
        @DisplayName("잘못된 값이면 400이고 UseCase를 부르지 않는다")
        void rejectsInvalidQuery(String reason, String query) throws Exception {
            mockMvc.perform(get("/api/contents?" + query)).andExpect(status().isBadRequest());

            then(contentUseCase).should(never()).findAll(any());
        }

        static Stream<Arguments> invalidQueries() {
            return Stream.of(
                    Arguments.of("limit이 0", "limit=0&sortBy=createdAt&sortDirection=DESCENDING"),
                    Arguments.of(
                            "limit이 100 초과", "limit=101&sortBy=createdAt&sortDirection=DESCENDING"),
                    Arguments.of(
                            "limit이 숫자가 아님", "limit=abc&sortBy=createdAt&sortDirection=DESCENDING"),
                    Arguments.of("sortBy 없음", "limit=10&sortDirection=DESCENDING"),
                    Arguments.of("sortBy가 공백", "limit=10&sortBy= &sortDirection=DESCENDING"),
                    Arguments.of(
                            "sortBy가 지원하지 않는 값", "limit=10&sortBy=title&sortDirection=DESCENDING"),
                    // 엔티티 필드명이 아니라 명세의 이름(rate)만 받는다
                    Arguments.of(
                            "sortBy가 엔티티 필드명",
                            "limit=10&sortBy=averageRating&sortDirection=DESCENDING"),
                    Arguments.of("sortDirection 없음", "limit=10&sortBy=createdAt"),
                    Arguments.of(
                            "sortDirection이 없는 값", "limit=10&sortBy=createdAt&sortDirection=UP"),
                    Arguments.of("typeEqual이 없는 값", REQUIRED + "&typeEqual=book"),
                    Arguments.of("idAfter가 UUID가 아님", REQUIRED + "&idAfter=not-a-uuid"),
                    // cursor와 idAfter는 한 쌍이어야 위치를 가리킬 수 있다
                    Arguments.of(
                            "cursor만 있고 idAfter 없음", REQUIRED + "&cursor=2026-12-01T00:00:00Z"),
                    Arguments.of(
                            "idAfter만 있고 cursor 없음",
                            REQUIRED + "&idAfter=00000000-0000-0000-0000-000000000001"));
        }
    }

    @Nested
    @DisplayName("POST /api/contents — 정상 요청")
    class Success {

        @Test
        @DisplayName("request(JSON)와 thumbnail(파일)을 받으면 201과 생성된 콘텐츠를 응답한다")
        void returnsCreatedContent() throws Exception {
            UUID id = UUID.randomUUID();
            given(contentUseCase.create(any(), any()))
                    .willReturn(
                            new ContentDto(
                                    id,
                                    ContentType.movie,
                                    "인셉션",
                                    "꿈속의 꿈",
                                    "https://cdn.example.com/contents/poster.png",
                                    List.of("SF", "스릴러"),
                                    0.0,
                                    0,
                                    0L));

            mockMvc.perform(
                            multipart("/api/contents")
                                    .file(requestPart(VALID_REQUEST))
                                    .file(thumbnailPart()))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id").value(id.toString()))
                    .andExpect(jsonPath("$.type").value("movie"))
                    .andExpect(jsonPath("$.title").value("인셉션"))
                    .andExpect(jsonPath("$.description").value("꿈속의 꿈"))
                    .andExpect(
                            jsonPath("$.thumbnailUrl")
                                    .value("https://cdn.example.com/contents/poster.png"))
                    .andExpect(jsonPath("$.tags[0]").value("SF"))
                    .andExpect(jsonPath("$.tags[1]").value("스릴러"))
                    .andExpect(jsonPath("$.averageRating").value(0.0))
                    .andExpect(jsonPath("$.reviewCount").value(0))
                    .andExpect(jsonPath("$.watcherCount").value(0));
        }

        @Test
        @DisplayName("request 파트의 JSON과 thumbnail 파일을 그대로 UseCase에 넘긴다")
        void passesRequestAndThumbnailToUseCase() throws Exception {
            mockMvc.perform(
                            multipart("/api/contents")
                                    .file(requestPart(VALID_REQUEST))
                                    .file(thumbnailPart()))
                    .andExpect(status().isCreated());

            ArgumentCaptor<ContentCreateRequest> request =
                    ArgumentCaptor.forClass(ContentCreateRequest.class);
            ArgumentCaptor<MultipartFile> thumbnail = ArgumentCaptor.forClass(MultipartFile.class);
            then(contentUseCase).should().create(request.capture(), thumbnail.capture());

            assertThat(request.getValue())
                    .isEqualTo(
                            new ContentCreateRequest(
                                    ContentType.movie, "인셉션", "꿈속의 꿈", List.of("SF", "스릴러")));
            assertThat(thumbnail.getValue().getOriginalFilename()).isEqualTo("poster.png");
            assertThat(thumbnail.getValue().getContentType()).isEqualTo("image/png");
            assertThat(thumbnail.getValue().getBytes()).containsExactly(1, 2, 3);
        }

        @Test
        @DisplayName("thumbnail 파트는 선택이라 없어도 201이고, UseCase에는 null로 넘어간다")
        void acceptsRequestWithoutThumbnail() throws Exception {
            mockMvc.perform(multipart("/api/contents").file(requestPart(VALID_REQUEST)))
                    .andExpect(status().isCreated());

            then(contentUseCase).should().create(any(ContentCreateRequest.class), isNull());
        }
    }

    @Nested
    @DisplayName("POST /api/contents — 요청 검증 실패 (400)")
    class ValidationFailure {

        @ParameterizedTest(name = "{0}")
        @MethodSource("com.sprint.mopl.content.adapter.web.ContentControllerTest#invalidRequests")
        @DisplayName("검증에 걸린 요청은 INVALID_REQUEST로 응답하고 UseCase를 부르지 않는다")
        void rejectsInvalidRequest(String caseName, String body) throws Exception {
            mockMvc.perform(multipart("/api/contents").file(requestPart(body)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.exceptionName").value("INVALID_REQUEST"));

            then(contentUseCase).should(never()).create(any(), any());
        }

        @Test
        @DisplayName("어느 필드가 왜 틀렸는지 details에 담아 준다")
        void reportsInvalidFieldInDetails() throws Exception {
            String blankTitle =
                    """
                    {"type":"movie","title":"","description":"꿈속의 꿈","tags":["SF"]}
                    """;

            mockMvc.perform(multipart("/api/contents").file(requestPart(blankTitle)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.details.title").exists());
        }

        @Test
        @DisplayName("명세에 없는 콘텐츠 타입(movie·tvSeries·sport 외)은 400이다")
        void rejectsUnknownContentType() throws Exception {
            String unknownType =
                    """
                    {"type":"drama","title":"인셉션","description":"꿈속의 꿈","tags":["SF"]}
                    """;

            mockMvc.perform(multipart("/api/contents").file(requestPart(unknownType)))
                    .andExpect(status().isBadRequest());

            then(contentUseCase).should(never()).create(any(), any());
        }

        @Test
        @DisplayName("필수인 request 파트가 없으면 400이다")
        void rejectsMissingRequestPart() throws Exception {
            mockMvc.perform(multipart("/api/contents").file(thumbnailPart()))
                    .andExpect(status().isBadRequest());

            then(contentUseCase).should(never()).create(any(), any());
        }
    }

    @Nested
    @DisplayName("POST /api/contents — 요청 형식 불일치 (415)")
    class UnsupportedMediaType {

        @Test
        @DisplayName("multipart가 아닌 JSON 본문으로 보내면 415다 — 명세가 multipart/form-data")
        void rejectsRawJsonBody() throws Exception {
            mockMvc.perform(
                            post("/api/contents")
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(VALID_REQUEST))
                    .andExpect(status().isUnsupportedMediaType())
                    .andExpect(jsonPath("$.exceptionName").value("UNSUPPORTED_MEDIA_TYPE"));

            then(contentUseCase).should(never()).create(any(), any());
        }

        @Test
        @DisplayName("request 파트에 application/json 표시가 없으면 415다 — Swagger·Postman에서 겪는 문제를 문서화")
        void rejectsRequestPartWithoutJsonContentType() throws Exception {
            MockMultipartFile untypedRequest =
                    new MockMultipartFile(
                            "request", "", null, VALID_REQUEST.getBytes(StandardCharsets.UTF_8));

            mockMvc.perform(multipart("/api/contents").file(untypedRequest))
                    .andExpect(status().isUnsupportedMediaType());

            then(contentUseCase).should(never()).create(any(), any());
        }
    }

    @Nested
    @DisplayName("POST /api/contents — 관리자 전용 (401·403)")
    class Authorization {

        @Test
        @WithAnonymousUser
        @DisplayName("로그인하지 않은 요청은 401이고 UseCase를 부르지 않는다")
        void rejectsAnonymous() throws Exception {
            mockMvc.perform(
                            multipart("/api/contents")
                                    .file(requestPart(VALID_REQUEST))
                                    .file(thumbnailPart()))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.exceptionName").value("UNAUTHORIZED"));

            then(contentUseCase).should(never()).create(any(), any());
        }

        @Test
        @WithMockUser(roles = "USER")
        @DisplayName("관리자가 아닌 사용자의 요청은 403이고 UseCase를 부르지 않는다")
        void rejectsNonAdmin() throws Exception {
            mockMvc.perform(
                            multipart("/api/contents")
                                    .file(requestPart(VALID_REQUEST))
                                    .file(thumbnailPart()))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.exceptionName").value("FORBIDDEN"));

            then(contentUseCase).should(never()).create(any(), any());
        }

        @Test
        @WithAnonymousUser
        @DisplayName("권한 검사가 요청 검증보다 먼저라, 내용이 틀린 요청도 비로그인이면 400이 아니라 401이다")
        void checksAuthorizationBeforeValidation() throws Exception {
            String blankTitle =
                    """
                    {"type":"movie","title":"","description":"꿈속의 꿈","tags":["SF"]}
                    """;

            mockMvc.perform(multipart("/api/contents").file(requestPart(blankTitle)))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("GET /api/contents/{contentId} — 단건 조회")
    class Find {

        @Test
        @DisplayName("경로의 ID를 UseCase에 넘기고, 받은 콘텐츠를 200으로 응답한다")
        void returnsContent() throws Exception {
            UUID id = UUID.randomUUID();
            given(contentUseCase.find(id))
                    .willReturn(
                            new ContentDto(
                                    id,
                                    ContentType.movie,
                                    "인셉션",
                                    "꿈속의 꿈",
                                    "https://cdn.example.com/contents/poster.png",
                                    List.of("SF"),
                                    4.5,
                                    10,
                                    3L));

            mockMvc.perform(get("/api/contents/{contentId}", id))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(id.toString()))
                    .andExpect(jsonPath("$.title").value("인셉션"))
                    .andExpect(jsonPath("$.tags[0]").value("SF"))
                    .andExpect(jsonPath("$.averageRating").value(4.5))
                    .andExpect(jsonPath("$.reviewCount").value(10))
                    .andExpect(jsonPath("$.watcherCount").value(3));
        }

        @Test
        @DisplayName("UseCase가 CONTENT_NOT_FOUND를 던지면 404와 공통 에러 형식으로 응답한다")
        void returnsNotFound() throws Exception {
            UUID id = UUID.randomUUID();
            given(contentUseCase.find(id))
                    .willThrow(new MoplException(ContentErrorType.CONTENT_NOT_FOUND));

            mockMvc.perform(get("/api/contents/{contentId}", id))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.exceptionName").value("CONTENT_NOT_FOUND"));
        }

        @Test
        @WithAnonymousUser
        @DisplayName("비로그인이면 401이고 UseCase를 부르지 않는다")
        void rejectsAnonymous() throws Exception {
            mockMvc.perform(get("/api/contents/{contentId}", UUID.randomUUID()))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.exceptionName").value("UNAUTHORIZED"));

            then(contentUseCase).should(never()).find(any());
        }

        // 등록과 달리 조회는 역할을 따지지 않는다
        @Test
        @WithMockUser(roles = "USER")
        @DisplayName("관리자가 아닌 일반 사용자도 조회할 수 있다")
        void allowsUser() throws Exception {
            mockMvc.perform(get("/api/contents/{contentId}", UUID.randomUUID()))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("ID가 UUID 형식이 아니면 400이고 UseCase를 부르지 않는다")
        void rejectsMalformedId() throws Exception {
            mockMvc.perform(get("/api/contents/{contentId}", "not-a-uuid"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.exceptionName").value("INVALID_REQUEST"));

            then(contentUseCase).should(never()).find(any());
        }
    }

    static Stream<Arguments> invalidRequests() {
        String longTitle = "가".repeat(256);
        String longTag = "가".repeat(51);
        return Stream.of(
                Arguments.of(
                        "type 누락",
                        """
                        {"title":"인셉션","description":"꿈속의 꿈","tags":["SF"]}
                        """),
                Arguments.of(
                        "title 빈 문자열",
                        """
                        {"type":"movie","title":"","description":"꿈속의 꿈","tags":["SF"]}
                        """),
                Arguments.of(
                        "title 공백만",
                        """
                        {"type":"movie","title":"   ","description":"꿈속의 꿈","tags":["SF"]}
                        """),
                Arguments.of(
                        "title 256자 (DB varchar(255) 초과)",
                        """
                        {"type":"movie","title":"%s","description":"꿈속의 꿈","tags":["SF"]}
                        """
                                .formatted(longTitle)),
                Arguments.of(
                        "description 빈 문자열",
                        """
                        {"type":"movie","title":"인셉션","description":"","tags":["SF"]}
                        """),
                Arguments.of(
                        "tags 누락",
                        """
                        {"type":"movie","title":"인셉션","description":"꿈속의 꿈"}
                        """),
                Arguments.of(
                        "빈 문자열 태그 포함",
                        """
                        {"type":"movie","title":"인셉션","description":"꿈속의 꿈","tags":["SF",""]}
                        """),
                Arguments.of(
                        "51자 태그 포함 (DB varchar(50) 초과)",
                        """
                        {"type":"movie","title":"인셉션","description":"꿈속의 꿈","tags":["%s"]}
                        """
                                .formatted(longTag)));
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
