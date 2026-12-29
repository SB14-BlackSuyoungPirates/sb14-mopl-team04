package com.sprint.mopl.content.adapter.web.dto.request;

import com.sprint.mopl.global.dto.CursorRequest;
import com.sprint.mopl.global.type.ContentType;
import com.sprint.mopl.global.type.SortDirection;
import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import java.util.UUID;

public record ContentSearchRequest(
        @Parameter(description = "콘텐츠 타입") ContentType typeEqual,
        @Parameter(description = "제목·설명 검색어") String keywordLike,
        @Parameter(description = "태그 (하나라도 일치)") List<String> tagsIn,
        @Parameter(description = "이전 응답의 nextCursor") String cursor,
        @Parameter(description = "이전 응답의 nextIdAfter") UUID idAfter,
        @Parameter(description = "한 번에 가져올 개수", required = true) @Min(1) @Max(100) int limit,
        @Parameter(
                        description = "정렬 기준",
                        required = true,
                        schema = @Schema(allowableValues = {"createdAt", "watcherCount", "rate"}))
                @NotBlank
                @Pattern(regexp = "createdAt|watcherCount|rate")
                String sortBy,
        @Parameter(description = "정렬 방향", required = true) @NotNull SortDirection sortDirection)
        implements CursorRequest {
    @AssertTrue(message = "cursor와 idAfter는 함께 보내야 합니다")
    @Hidden
    public boolean isCursorPaired() {
        return (cursor == null) == (idAfter == null);
    }
}
