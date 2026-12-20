package com.sprint.mopl.global.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

// S3 버킷 이름 설정 — 로컬은 .env의 AWS_S3_BUCKET(개발용), 배포는 운영 서버 환경변수에서 받음
// 비어 있어도 앱은 뜨고, S3를 부르는 순간 실패함
@ConfigurationProperties(prefix = "mopl.storage.s3")
public record S3Properties(String bucket) {}
