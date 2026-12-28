package com.sprint.mopl.content.adapter.web.dto.request;

import com.sprint.mopl.global.dto.CursorRequest;
import com.sprint.mopl.global.type.ContentType;
import com.sprint.mopl.global.type.SortDirection;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;

public record ContentSearchRequest(
        ContentType typeEqual,
        String keywordLike,
        List<String> tagsIn,
        String cursor,
        UUID idAfter,
        @Min(1) @Max(100) int limit,
        @NotBlank String sortBy,
        @NotNull SortDirection sortDirection)
        implements CursorRequest {}
