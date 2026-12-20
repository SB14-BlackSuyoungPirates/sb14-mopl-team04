package com.sprint.mopl;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

// 테스트용 PostgreSQL·Redis를 Docker 컨테이너로 띄움 — @IntegrationTest가 불러와서 씀
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    // Elasticsearch·Kafka 컨테이너는 무거워서 CI가 오래 걸리므로 지금은 비활성화함
    // 심화(Elasticsearch, Kafka) 구현 시 다시 켤 것
    // @Bean
    // @ServiceConnection
    // @Ssl
    // ElasticsearchContainer elasticsearchContainer() {
    // 	return new
    // ElasticsearchContainer(DockerImageName.parse("docker.elastic.co/elasticsearch/elasticsearch:9.3.3"));
    // }
    //
    // @Bean
    // @ServiceConnection
    // KafkaContainer kafkaContainer() {
    // 	return new KafkaContainer(DockerImageName.parse("apache/kafka-native:4.3.1"));
    // }

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer(DockerImageName.parse("postgres:18"));
    }

    @Bean
    @ServiceConnection(name = "redis")
    GenericContainer<?> redisContainer() {
        return new GenericContainer<>(DockerImageName.parse("redis:7")).withExposedPorts(6379);
    }
}
