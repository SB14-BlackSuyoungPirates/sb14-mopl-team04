package com.sprint.mopl.playlist.adapter.web.dto.request;

import com.sprint.mopl.global.dto.CursorRequest;
import com.sprint.mopl.global.type.SortDirection;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;

public record PlaylistListRequest(
        String keywordLike,
        UUID ownerIdEqual,
        UUID subscriberIdEqual,
        String cursor,
        UUID idAfter,
        @Min(1) @Max(100) int limit,
        String sortBy,
        SortDirection sortDirection)
        implements CursorRequest {

    public static final String SORT_BY_UPDATED_AT = "updatedAt";
    public static final String SORT_BY_SUBSCRIBE_COUNT = "subscribeCount";

    public PlaylistListRequest {
        keywordLike = (keywordLike == null || keywordLike.isBlank()) ? null : keywordLike.trim();
        cursor = (cursor == null || cursor.isBlank()) ? null : cursor.trim();
        sortBy = (sortBy == null || sortBy.isBlank()) ? SORT_BY_UPDATED_AT : sortBy.trim();
        sortDirection = sortDirection == null ? SortDirection.DESCENDING : sortDirection;
    }
}
