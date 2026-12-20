package com.sprint.mopl.support;

import com.sprint.mopl.TestcontainersConfiguration;
import com.sprint.mopl.global.config.JpaAuditingConfig;
import com.sprint.mopl.global.config.QueryDslConfig;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

// @IntegrationTest는 앱 전체를 띄워 무거우므로, DB·QueryDSL 조회/저장만 가볍게 테스트할 때 붙이는 어노테이션
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({TestcontainersConfiguration.class, QueryDslConfig.class, JpaAuditingConfig.class})
@ActiveProfiles("test")
public @interface RepositoryTest {}
