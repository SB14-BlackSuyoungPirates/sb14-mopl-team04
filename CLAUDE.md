# CLAUDE.md — 모두의 플리 (mopl)

> 이 파일은 Claude Code 및 팀 공용 AI 도구가 **모두의 플리(mopl)** 고급 프로젝트의 규칙을 일관되게 따르도록 돕는 기준 문서입니다.

---

## 1. 프로젝트 개요

- **서비스**: 실시간 콘텐츠 같이 보기 · 플레이리스트 큐레이션 · 소셜 플랫폼 (**모두의 플리, mopl**)
- **기술 스택**: Java 25, Spring Boot 4.2, Spring Security (JWT + CSRF + OAuth2), Spring Data JPA, QueryDSL, Spring Batch, ShedLock, PostgreSQL 18, Redis 7, WebSocket(STOMP), SSE, AWS S3, Flyway
- **심화/분산 환경**: AWS 다중 서버(2대 이상 · 리버스 프록시), Redis, Kafka, Elasticsearch / OpenSearch
- **기본 브랜치**: `develop` (최종 배포 시 `main`)

---

## 2. 빌드 · 테스트 · 포맷 명령어

```bash
./gradlew spotlessApply      # 코드 포맷 자동 정리 (커밋 전 pre-commit 훅에서도 자동 실행)
./gradlew spotlessCheck      # 포맷 검사
./gradlew compileJava        # 본 코드 컴파일 확인
./gradlew test               # 테스트 실행 + JaCoCo 커버리지 리포트 생성 (Docker 필요)
./gradlew build              # 컴파일 + 테스트 + Checkstyle + SpotBugs (PR CI와 동일)
./gradlew externalTest       # 외부 API 연동 테스트 (.env 자동 로드)
./gradlew archTest           # 패키지/아키텍처 규칙 검사
```

- 커버리지 리포트: `build/reports/jacoco/test/html/index.html` (목표: 줄 기준 **80% 이상**)
- 테스트/로컬 실행 전 Docker Desktop이 켜져 있어야 합니다.

---

## 3. 브랜치 · 커밋 · PR 규칙

### 브랜치
- 기본 작업 대상 브랜치는 `develop`입니다. (`main` / `develop`에 직접 push 금지)
- 이슈 생성 시 자동 생성되는 브랜치를 체크아웃해서 작업합니다.
  - 형식: `<타입>/<도메인>-<이슈번호>-<키워드>` 또는 `<타입>/<이슈번호>-<키워드>`

### 커밋 메시지 (`.githooks/commit-msg` 검증)
- 형식: `타입(도메인) : [TDD 단계] 설명 [#이슈번호]` (100자 이내)
- 허용 타입: `feat`, `fix`, `refactor`, `docs`, `chore`, `test`, `deploy`, `merge`, `revert`
- TDD 단계(권장): `[red]`(실패 테스트) → `[green]`(최소 구현) → `[blue]`(리팩토링)
- 단축키 지원: `f; 설명`, `x; 설명`, `r; 설명`, `t1; 실패 테스트 추가`, `f1; 최소 구현` (도메인·이슈번호 자동 부착)
- 기존 `.githooks/*`와 `.claude/statusline.sh`를 훼손하지 않습니다.

### PR
- 대상 브랜치: `develop`
- PR 제목: `[타입] : 설명`
- 본문에 `Closes #이슈번호` 포함, CI(`build`) 통과 후 일반 머지(`Create a merge commit`)

---

## 4. 코드 작성 · 주석 · 예외 · 검증 규칙

### 공통 구현 원칙
- **예외 처리**: 공통 예외는 `global/exception/errortype/*ErrorType`, 도메인 예외는 `<도메인>/domain/exception/*ErrorType`과 `MoplException`을 사용합니다. (`GlobalExceptionHandler`에서 공통 `ErrorResponse`로 변환)
- **유효성 검사**: 모든 Request DTO에 Bean Validation(`@NotBlank`, `@NotNull`, `@Email`, `@Size`, `@Min`/`@Max` 등)을 적용하고, Controller 파라미터에 `@Valid`를 붙입니다.
- **분산 환경(다중 서버 2대 이상) 안전성**:
  - 서버 로컬 메모리(`Map`, `HttpSession`)나 로컬 디스크에 상태를 저장하지 않습니다.
  - 단, `SseEmitter`·WebSocket 세션처럼 각 서버에 붙어 있는 연결 객체는 예외로 서버 메모리(스레드 안전 컬렉션)에 두고, 다른 서버로 보내는 방식은 담당자가 따로 설계합니다.
  - 토큰·세션·캐시는 Redis, 파일 업로드는 AWS S3, 스케줄러는 분산 락(`@SchedulerLock` 등)을 사용합니다.
- **Flyway 동기화**: `@Entity`를 추가하거나 컬럼을 변경하면 `src/main/resources/db/migration/`에 `V{YYMMDD}.{순번}__설명.sql` 형식(예: `V261222.1__add_batch_tables.sql`)으로 Flyway SQL을 함께 반영해 `SchemaMigrationTest`가 통과하도록 합니다. (`V261221.1`이 이미 적용되어 있어 `V2__*.sql`처럼 더 작은 버전 번호를 쓰면 Flyway 오류가 발생합니다. 같은 번호가 이미 있으면 순번을 올리고, 머지 전에 `develop`의 가장 큰 번호보다 큰지 확인합니다.)
- **민감정보 금지**: `.env`, API 키, 비밀번호, 토큰 원문은 절대 코드·로그·커밋에 포함하지 않습니다.

### 주석 규칙
- 코드만 봐도 알 수 있는 자명한 설명은 쓰지 않고, **왜 이렇게 구현했는지(의도·제약·주의사항)** 위주로 한국어 주석을 간결하게 작성합니다.

---

## 5. 패키지 구조 & 도메인 규칙

- 루트 패키지: `com.sprint.mopl`
- 현재 공통 패키지:
  - `global/config`: Spring·JPA·QueryDSL·Security(초기 기본 설정)·S3Properties·Swagger 설정
  - `global/entity`: `BaseEntity`, `BaseUpdatableEntity`, `BaseSoftDeleteEntity`
  - `global/exception`: `MoplException`, `ErrorType`, `ErrorResponse`, `GlobalExceptionHandler`, `WebSocketExceptionHandler`, `SecurityErrorResponder`, `errortype/`
  - `global/dto`: `CursorRequest`, `CursorResponse`
  - `global/logging`: `MdcLoggingFilter`, `MdcKey`
  - `global/security`: `LoginUser`
  - `global/type`: 공통 Enum (`Role`, `ContentType`, `NotificationLevel`, `SortDirection`)
  - `global/web`: `ActuatorAccessFilter`, `SpaForwardController`
- 도메인별 패키지 구조(실용적 헥사고날 · 기준 예시: `user/`, 검증: `ArchitectureTest`):
  - `<도메인>/domain`: 엔티티, 도메인 규칙, `exception/*ErrorType`
  - `<도메인>/application`: 서비스, `provided/`(인바운드 UseCase), `required/`(아웃바운드 포트)
  - `<도메인>/adapter`: `web/`(컨트롤러 · `dto/request|response`), `persistence/`(JPA · QueryDSL), 외부 연동 어댑터

---

## 6. AI 도구 설정 안내

- 팀 공용 Claude 설정: `.claude/settings.json` (개인 설정은 `.claude/settings.local.json`에 두며 gitignore 대상)
- CodeRabbit 설정: `.coderabbit.yaml`
