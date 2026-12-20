package com.sprint.mopl.global.entity;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import java.time.Instant;
import lombok.Getter;

// 논리 삭제 엔티티의 부모 — deletedAt(삭제 시각)을 추가로 물려줌 (데이터는 남기고 삭제 표시만 함)
// 적용 도메인
// - 콘텐츠 : 외부 API 배치로 자동 수집하므로 삭제 기록이 남아야 다음 수집 때 다시 등록되지 않음

@Getter
@MappedSuperclass
public abstract class BaseSoftDeleteEntity extends BaseUpdatableEntity {

    @Column(name = "deleted_at")
    private Instant deletedAt;

    public void delete() {
        this.deletedAt = Instant.now();
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }
}
