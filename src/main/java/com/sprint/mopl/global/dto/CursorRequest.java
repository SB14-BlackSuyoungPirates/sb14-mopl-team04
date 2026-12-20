package com.sprint.mopl.global.dto;

import com.sprint.mopl.global.type.SortDirection;
import java.util.UUID;

// 커서 목록 조회 요청의 공통 조건
// 구현: 사용자·리뷰·콘텐츠·플레이리스트·대화·DM 메시지·알림·시청 세션 목록 조회 요청 DTO에서 사용
public interface CursorRequest {

    String cursor(); // 이전 응답의 nextCursor (첫 페이지는 null)

    UUID idAfter(); // 이전 응답의 nextIdAfter (첫 페이지는 null)

    int limit(); // 한 번에 가져올 개수

    String sortBy(); // 정렬 기준 (도메인마다 허용 값이 다름)

    SortDirection sortDirection(); // 정렬 방향
}
