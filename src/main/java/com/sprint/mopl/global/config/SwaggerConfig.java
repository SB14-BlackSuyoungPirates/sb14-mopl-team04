package com.sprint.mopl.global.config;

import com.sprint.mopl.global.exception.ErrorResponse;
import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// Swagger 화면(/swagger-ui.html)의 API 문서 제목·설명·버전과 JWT 인증 버튼
@Configuration
public class SwaggerConfig {

    private static final String BEARER_AUTH = "bearerAuth";
    private static final String ERROR_RESPONSE = "ErrorResponse";
    private static final String ERROR_RESPONSE_REF = "#/components/schemas/" + ERROR_RESPONSE;
    private static final String API_DESCRIPTION =
            """
            영화·드라마·스포츠 콘텐츠를 평가하고, 나만의 플레이리스트를 만들어 공유하며, 실시간으로 함께 볼 수 있는 콘텐츠 큐레이션 서비스 **모두의 플리(MOPL)** 의 API 문서입니다.
            ### 주요 기능
            - **사용자·인증**: 회원가입, 로그인(JWT), 임시 비밀번호, 권한·계정 잠금 관리
            - **콘텐츠**: 콘텐츠 조회, 어드민 등록·수정·삭제, TMDB·The Sports DB 수집
            - **리뷰·플레이리스트**: 리뷰 작성, 플레이리스트 생성·구독, 팔로우
            - **실시간**: 같이 보기(시청 세션·채팅), DM, 알림(SSE)
            ### 공통 규칙
            | 항목 | 내용 |
            |---|---|
            | 인증 | 로그인 후 받은 액세스 토큰을 우측 상단 **Authorize** 에 넣어 주세요 |
            | 목록 조회 | 커서 기반 페이지네이션 |
            | 에러 응답 | 모든 에러는 **ErrorResponse** 형식 (exceptionName, message, details) |
            """;

    @Bean
    public OpenAPI openApi() {
        return new OpenAPI()
                .info(
                        new Info()
                                .title("MOPL API · SB14 Team04")
                                .description(API_DESCRIPTION)
                                .version("v1.0.0"))
                .components(
                        new Components()
                                .addSecuritySchemes(
                                        BEARER_AUTH,
                                        new SecurityScheme()
                                                .type(SecurityScheme.Type.HTTP)
                                                .scheme("bearer")
                                                .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH));
    }

    // 모든 API에 500 응답을 넣고, 4xx·5xx 응답 본문은 ErrorResponse 형식으로 표시
    @Bean
    public OpenApiCustomizer errorResponseCustomizer() {
        return openApi -> {
            openApi.getComponents().addSchemas(ERROR_RESPONSE, errorResponseSchema());
            openApi.getPaths().values().stream()
                    .flatMap(path -> path.readOperations().stream())
                    .forEach(operation -> addErrorResponses(operation.getResponses()));
        };
    }

    private Schema<?> errorResponseSchema() {
        return ModelConverters.getInstance()
                .resolveAsResolvedSchema(new AnnotatedType(ErrorResponse.class))
                .schema;
    }

    private void addErrorResponses(ApiResponses responses) {
        responses.computeIfAbsent("500", code -> new ApiResponse().description("서버 내부 오류"));
        Schema<?> errorSchemaRef = new Schema<>().$ref(ERROR_RESPONSE_REF);
        Content errorContent =
                new Content().addMediaType("*/*", new MediaType().schema(errorSchemaRef));
        responses.forEach((code, response) -> {
            if (code.startsWith("4") || code.startsWith("5")) {
                response.setContent(errorContent);
            }
        });
    }
}
