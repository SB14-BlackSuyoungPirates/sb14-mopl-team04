package com.sprint.mopl.global.entity;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import java.time.Instant;
import lombok.Getter;
import org.springframework.data.annotation.LastModifiedDate;

// 수정 API가 있는 엔티티의 부모 — updatedAt(수정 시각)을 추가로 물려줌
// 적용 도메인
// - 사용자 : 수정 API는 있지만 삭제(탈퇴) API가 없음 (계정 잠금으로 제어)
// - 리뷰 : 수정 가능, 삭제 시 물리 삭제 (삭제 후 같은 콘텐츠에 재작성 가능)
// - 플레이리스트 : 수정 가능, 삭제 시 물리 삭제 (연관 구독·콘텐츠 연결 함께 정리)

@Getter
@MappedSuperclass
public abstract class BaseUpdatableEntity extends BaseEntity {

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
