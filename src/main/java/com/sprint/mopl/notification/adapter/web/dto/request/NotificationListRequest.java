package com.sprint.mopl.notification.adapter.web.dto.request;

import com.sprint.mopl.global.dto.CursorRequest;
import com.sprint.mopl.global.type.SortDirection;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.UUID;

public record NotificationListRequest(
        String cursor, // 이전 응답의 nextCursor (첫 페이지는 null)
        UUID idAfter, // 이전 응답의 nextIdAfter (첫 페이지는 null)
        @Parameter(required = true) @Min(1) @Max(100) int limit, // 한 번에 가져올 개수
        @NotNull SortDirection sortDirection, // 정렬 방향
        @NotNull @Pattern(regexp = "createdAt", message = "createdAt만 사용할 수 있습니다")
                String sortBy) // 정렬 기준
        implements CursorRequest {}
