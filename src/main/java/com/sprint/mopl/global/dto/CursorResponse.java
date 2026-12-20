package com.sprint.mopl.global.dto;

import com.sprint.mopl.global.type.SortDirection;
import java.util.List;
import java.util.UUID;

// 커서 목록 조회 응답의 공통 형식 (스웨거의 CursorResponse*Dto 8개를 하나로 대신함)
// T: 목록에 담기는 항목 타입 (예: CursorResponse<UserDto>, CursorResponse<ReviewDto>)
public record CursorResponse<T>(
        List<T> data, // 데이터 목록
        String nextCursor, // 다음 커서 (다음 페이지가 없으면 null)
        UUID nextIdAfter, // 다음 요청의 보조 커서 (다음 페이지가 없으면 null)
        boolean hasNext, // 다음 데이터가 있는지 여부
        long totalCount, // 총 데이터 개수
        String sortBy, // 정렬 기준
        SortDirection sortDirection) {} // 정렬 방향
