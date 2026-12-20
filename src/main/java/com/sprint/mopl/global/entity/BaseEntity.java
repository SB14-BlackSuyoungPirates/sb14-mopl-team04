package com.sprint.mopl.global.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

// 모든 엔티티의 공통 부모 — id(UUID)·createdAt(생성 시각)을 물려줌
// 적용 도메인 : 소셜 계정, 팔로우, 시청 세션, 플레이리스트 구독, 플레이리스트-콘텐츠 연결, 알림, DM 대화·메시지 — 수정 API가 없고 삭제 시 DB에서 바로 지움

@Getter
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
