package com.sprint.mopl.dm.adapter.web.dto.request;

import com.sprint.mopl.global.dto.CursorRequest;
import com.sprint.mopl.global.type.SortDirection;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;

public record ConversationListRequest(
        String keywordLike,
        String cursor,
        UUID idAfter,
        @Min(1) @Max(100) int limit,
        String sortBy,
        SortDirection sortDirection)
        implements CursorRequest {

    public static final int DEFAULT_LIMIT = 20;
    public static final String DEFAULT_SORT_BY = "createdAt";

    public ConversationListRequest {
        keywordLike = (keywordLike == null || keywordLike.isBlank()) ? null : keywordLike.trim();
        cursor = (cursor == null || cursor.isBlank()) ? null : cursor.trim();
        sortBy = (sortBy == null || sortBy.isBlank()) ? DEFAULT_SORT_BY : sortBy.trim();
        sortDirection = sortDirection == null ? SortDirection.DESCENDING : sortDirection;
    }
}
