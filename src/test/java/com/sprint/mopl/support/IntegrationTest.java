package com.sprint.mopl.support;

import com.sprint.mopl.TestcontainersConfiguration;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

// 통합 테스트용 어노테이션 — 테스트 클래스에 @IntegrationTest 하나만 붙이면 아래 3개가 같이 적용됨
// @SpringBootTest : 스프링 앱 전체를 띄워서 테스트
// @Import : 테스트용 PostgreSQL·Redis 컨테이너 띄우기
// @ActiveProfiles : test 프로파일 고정 (IntelliJ 단독 실행 시 local 프로파일 오동작 방지)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
public @interface IntegrationTest {}
