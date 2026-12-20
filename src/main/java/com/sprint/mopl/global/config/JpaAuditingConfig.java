package com.sprint.mopl.global.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

// JPA Auditing 켜기 — BaseEntity를 상속한 엔티티는 저장·수정할 때
// createdAt(생성 시각), updatedAt(수정 시각)이 자동으로 채워짐
// 엔티티마다 Instant.now()를 직접 쓰지 않아도 되게 하려고 넣음 (빠뜨리거나 시각이 제각각인 실수 방지)
@Configuration
@EnableJpaAuditing
public class JpaAuditingConfig {}
