package com.sprint.mopl;

import static org.assertj.core.api.Assertions.assertThat;

import com.sprint.mopl.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.health.contributor.Status;

// Testcontainers로 DB·Redis 등 컨테이너를 띄워 앱이 오류 없이 뜨는지 테스트함.
@IntegrationTest
class MoplApplicationTests {

    @Autowired private HealthEndpoint healthEndpoint;

    @Test
    void contextLoads() {}

    @Test
    @DisplayName("Elasticsearch·메일 미연결 기본 환경에서도 /actuator/health 상태는 UP이다")
    void actuatorHealthIsUpWithoutElasticsearchAndMail() {
        assertThat(healthEndpoint.health().getStatus()).isEqualTo(Status.UP);
    }
}
