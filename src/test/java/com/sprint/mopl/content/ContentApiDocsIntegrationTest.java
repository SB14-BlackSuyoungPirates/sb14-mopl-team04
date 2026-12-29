package com.sprint.mopl.content;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import com.sprint.mopl.content.application.required.ThumbnailStorage;
import com.sprint.mopl.support.IntegrationTest;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

// Swagger 문서(/v3/api-docs)에 목록 조회 조건이 명세와 같은 모양으로 나오는지 확인
// 프런트가 이 문서를 보고 호출하므로, 조건이 request 한 덩어리로 묶여 나오면 안 된다
@IntegrationTest
@AutoConfigureMockMvc
class ContentApiDocsIntegrationTest {

    private static final String LIST_PARAMETERS = "$.paths['/api/contents'].get.parameters";

    @Autowired private MockMvc mockMvc;

    // 다른 콘텐츠 통합 테스트와 같은 스프링 컨텍스트를 재사용하기 위해 동일하게 선언
    @MockitoBean private ThumbnailStorage thumbnailStorage;

    private DocumentContext docs;

    @BeforeEach
    void loadDocs() throws Exception {
        String body =
                mockMvc.perform(get("/v3/api-docs"))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString(StandardCharsets.UTF_8);
        docs = JsonPath.parse(body);
    }

    @Test
    @DisplayName("목록 조회 조건 8개가 각각 쿼리 파라미터로 표시된다")
    void showsEachSearchConditionAsQueryParameter() {
        List<String> names = docs.read(LIST_PARAMETERS + "[*].name");
        List<String> locations = docs.read(LIST_PARAMETERS + "[*].in");

        assertThat(names)
                .containsExactlyInAnyOrder(
                        "typeEqual",
                        "keywordLike",
                        "tagsIn",
                        "cursor",
                        "idAfter",
                        "limit",
                        "sortBy",
                        "sortDirection");
        assertThat(locations).containsOnly("query");
    }

    @Test
    @DisplayName("limit·sortBy·sortDirection만 필수로 표시된다")
    void marksOnlyRequiredParameters() {
        List<String> required = docs.read(LIST_PARAMETERS + "[?(@.required == true)].name");

        assertThat(required).containsExactlyInAnyOrder("limit", "sortBy", "sortDirection");
    }

    // 요청 정렬명은 엔티티 필드명(averageRating)이 아니라 rate다
    @Test
    @DisplayName("sortBy에 고를 수 있는 값으로 createdAt·watcherCount·rate가 표시된다")
    void showsAllowedSortByValues() {
        List<List<String>> values =
                docs.read(LIST_PARAMETERS + "[?(@.name == 'sortBy')].schema.enum");

        assertThat(values).hasSize(1);
        assertThat(values.get(0)).containsExactlyInAnyOrder("createdAt", "watcherCount", "rate");
    }
}
