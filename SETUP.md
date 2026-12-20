# 🚀 모두의 플리(mopl) 팀원 시작 가이드

![Java](https://img.shields.io/badge/Java-25-ED8B00?style=flat-square&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2-6DB33F?style=flat-square&logo=springboot&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-18-4169E1?style=flat-square&logo=postgresql&logoColor=white)
![Redis](https://img.shields.io/badge/Redis-7-DC382D?style=flat-square&logo=redis&logoColor=white)
![Docker](https://img.shields.io/badge/Docker%20Compose-Auto-2496ED?style=flat-square&logo=docker&logoColor=white)

> 처음 클론해서 로컬 서버 띄우기까지 **약 5분**이면 끝나요. 위에서부터 차례대로 따라 해주세요!
>
> **전체 흐름**: `0. 준비물` → `1. 클론` → `2. IntelliJ 열기` → `3. .env 생성` → `4. 실행 확인` → `5. 포맷·테스트` → `6. team-ai 연결`

---

### 0. 사전 준비물

- **JDK 25**: `build.gradle`이 25 버전으로 고정돼 있어요. 터미널에서 `java -version`을 확인하거나 IntelliJ `File > Project Structure > SDK`에서 설치해 주세요.
- **Docker Desktop**: 로컬 인프라(PostgreSQL·Redis 및 선택 서비스인 Elasticsearch·Kafka)와 통합 테스트(Testcontainers) 실행에 꼭 필요해요. 앱을 켜기 전에 먼저 실행해 두세요. *(Windows는 **WSL 2 백엔드** 권장)*

---

### 1. 저장소 클론받기

GitHub 저장소 상단의 **Code** 버튼에서 주소를 복사해 클론합니다.

```bash
git clone <복사한 저장소 주소>
cd <클론된 폴더>
```

기본 브랜치는 `develop`이에요. 혹시 다른 브랜치로 열려 있다면 아래 명령으로 전환해 주세요.

```bash
git switch develop
```

---

### 2. IntelliJ에서 프로젝트 열기

1. IntelliJ에서 `File > Open`으로 클론한 폴더를 열면 자동으로 Gradle sync가 진행돼요.
2. sync가 끝나면 **Git 커밋 훅**(`.git/hooks`)과 **팀 코드 스타일**(`.idea/codeStyles`)이 자동으로 설치됩니다.
3. `Settings > Build, Execution, Deployment > Build Tools > Gradle`에서 **Gradle JVM**이 **JDK 25**인지 한 번만 확인해 주세요.

> [!TIP]
> 훅이 안 깔렸을 때만 터미널에서 `./gradlew installGitHooks`를 직접 실행하면 돼요.

---

### 3. 환경 변수 파일(`.env`) 만들기

예시 파일을 복사해 `.env`를 만들고, 팀 공지·DM으로 받은 값을 채워 주세요.

```bash
cp .env.example .env        # Mac · Linux
copy .env.example .env      # Windows (cmd)
```

- **모르는 값은 빈칸으로 둬도 서버는 정상 실행돼요.** (해당 외부 연동 기능만 동작하지 않음)
- 값에 따옴표(`"` `'`)는 빼고 입력해 주세요. `.env`는 `.gitignore` 대상이라 절대 커밋하면 안 돼요.
- **`TMDB_ACCESS_TOKEN` / `SPORTS_DB_API_KEY`**: 콘텐츠 수집 외부 API 키
- **`AWS_ACCESS_KEY_ID` / `AWS_SECRET_ACCESS_KEY` / `AWS_S3_BUCKET`**: 프로필·썸네일 업로드용 로컬 개발 S3 버킷 키
- **`MAIL_USERNAME` / `MAIL_PASSWORD`**: 임시 비밀번호 발송용 메일 계정

> [!NOTE]
> 로컬 PostgreSQL 접속 정보(`mydatabase` / `myuser` / `secret`)는 `compose.yaml`에 이미 들어 있어요. `local` 프로파일(`application-local.yaml`)이 `.env`를 자동으로 읽으므로 IntelliJ 실행 설정에 환경변수를 따로 등록할 필요도 없어요. *(테스트 실행 시에는 개인 `.env`를 읽지 않아요. 외부 API를 직접 부르는 `./gradlew externalTest`만 예외예요)*

---

### 4. 서버 실행 및 동작 확인

**Docker Desktop이 켜진 상태**에서 `MoplApplication`의 ▶️ 실행 버튼을 누르세요. (`./gradlew bootRun`도 동일해요)

Spring Boot가 `compose.yaml`을 감지해 **PostgreSQL + Redis를 자동으로 함께 띄워 주므로**, `docker compose up`을 미리 칠 필요 없어요.

실행이 끝나면 브라우저에서 아래 3가지를 확인해 보세요:
- [ ] **모플 화면 (내장 프론트엔드)**: http://localhost:8080
- [ ] **서버 헬스체크**: http://localhost:8080/actuator/health → `{"status":"UP"}`
- [ ] **API 문서 (Swagger)**: http://localhost:8080/swagger-ui.html

> [!WARNING]
> **Flyway 마이그레이션 주의**
> 로컬·테스트·운영 **모든 환경**에서 Flyway가 켜져 있고 JPA는 `ddl-auto: validate`로 동작해요. **엔티티를 추가·수정하면 `src/main/resources/db/migration/`에 Flyway SQL 파일도 함께 작성해야** 로컬 실행과 PR CI(`SchemaMigrationTest`)가 통과해요!
> - **파일명 규칙**: `V{YYMMDD}.{순번}__설명.sql` 형식으로 작성해 주세요 (예: `V261222.1__add_batch_tables.sql`). 이미 `V261221.1`이 적용돼 있어 `V2__*.sql`처럼 더 작은 번호를 쓰면 Flyway 오류가 나요.
> - **번호가 겹치거나 밀릴 때**: 같은 번호가 이미 있으면 순번을 올리고(`.2`, `.3`), 머지 전에 `develop`의 가장 큰 번호보다 큰지 확인해 주세요. 더 작으면 내 SQL 파일의 번호를 올려 주세요.
> - *(기존 로컬 DB가 있거나, 내 브랜치에서 아직 머지되지 않은 SQL을 고쳐 체크섬 오류가 나면 `docker compose down -v`로 로컬 DB 볼륨을 초기화한 뒤 다시 실행해 주세요.)*

- **DB 툴 접속**: 로컬 컨테이너 포트는 매번 무작위로 열려요. DBeaver 등으로 직접 붙을 때는 `docker ps`로 포트를 확인하세요.
- **Actuator 접근**: `/actuator/health` 외 경로(`/actuator/prometheus` 등)는 로컬·내부망에서만 열리고 외부에선 404가 정상이에요.
- **선택 서비스 실행**: 평소엔 끄고 개발하다가 필요할 때만 따로 띄워 쓰세요.
  ```bash
  docker compose -f compose-elasticsearch.yaml up -d   # Elasticsearch(9200)
  docker compose -f compose-kafka.yaml up -d           # Kafka(9092)
  ```

> [!NOTE]
> **Spring Boot 4.2 작업 시 주의 3가지** *(구버전 예제 복붙 주의)*
> - **Redis · Kafka 직렬화 (Jackson 3)**: 구버전 Jackson 2 직렬화기(`GenericJackson2JsonRedisSerializer`, Kafka `JsonSerializer`)는 `Instant` 같은 날짜 저장에서 오류가 나고 삭제 예정이에요. Redis는 `GenericJacksonJsonRedisSerializer`, Kafka는 `JacksonJsonSerializer` / `JacksonJsonDeserializer`를 쓰고, `enum`의 `toString()`은 재정의하지 마세요.
> - **Java `record` Redis 저장**: `record`는 `final` 클래스라 Redis 기본 타입 정보 직렬화와 충돌할 수 있어요. `record`를 캐싱할 때는 직렬화·역직렬화 통합 테스트를 꼭 확인하세요.
> - **ShedLock 테이블 시간 컬럼**: `usingDbTime()`을 쓸 때 `lock_until` · `locked_at` 컬럼은 `timestamptz`가 아니라 **`TIMESTAMP` 형식**(WITHOUT TIME ZONE)으로 만들어야 해요. (`Asia/Seoul` 환경에서 `timestamptz`를 쓰면 락 시각이 9시간 어긋나요)

---

### 5. 포맷팅 · 테스트 · 커버리지

**저장 시 자동 포맷팅 (선택)**
- `Settings > Tools > Actions on Save`에서 **Reformat code**, **Optimize imports** 두 가지만 체크해 두면 편해요. *(안 켜도 커밋할 때 `pre-commit` 훅이 Spotless로 자동 정리해 줘요)*

**자주 쓰는 명령어** *(Windows cmd는 `gradlew.bat` 사용)*
```bash
./gradlew test                                   # 테스트 실행 + 커버리지 리포트 생성 (Docker 필요)
open build/reports/jacoco/test/html/index.html   # 커버리지 리포트 열기 (Windows는 start)
./gradlew build                                  # 컴파일 + 테스트 + Checkstyle·SpotBugs (PR CI와 동일)
./gradlew externalTest                           # 외부 API 테스트만 실행 (.env 자동 로드)
./gradlew archTest                               # 패키지 규칙 검사 (경고만 출력, 빌드 안 막힘)
```

- 커버리지는 `dto/`, `config/`, `exception/`, `MoplApplication`, QueryDSL `Q`클래스를 빼고 **도메인 로직만 줄(LINE) 기준**으로 계산해요.
- 초기에는 빌드 실패를 막아 두었고, 팀 커버리지가 80%를 넘어 안정되면 강제 검사를 켤 예정이에요. PR에서는 JaCoCo 커버리지 알림 댓글로 변경 코드의 커버리지를 바로 볼 수 있어요.

---

### 6. team-ai 연결 (최초 1회)

같은 파일 동시 수정을 PR 전에 알려 주고, 팀원별 AI 작업 내역을 웹([teamai04.duckdns.org](https://teamai04.duckdns.org))에 모아 주는 협업 도구예요.

1. DM으로 받은 본인 키 파일(`teamai-key-본인이름.txt`)을 **다운로드 폴더(`~/Downloads`)**에 저장하세요.
2. `develop` 최신 상태에서 저장소 루트로 이동해 실행하세요. *(`본인이름`만 변경, 완료 후 키 파일은 자동 삭제돼요. Windows는 cmd 대신 **Git Bash**에서 실행)*
   ```bash
   bash .teamai/setup.sh --server https://teamai04.duckdns.org --web https://teamai04.duckdns.org --key-file ~/Downloads/teamai-key-본인이름.txt --delete-key-file
   ```
3. `bash .teamai/setup.sh --check` 결과에 **`서버 연결: 성공`**이 뜨면 끝!
4. 사용 중인 AI 도구별 마무리 확인:
   - **Claude Code**: 추가 작업 없음
   - **Codex**: 저장소 루트에서 `codex` 실행 → 폴더 신뢰 → `/hooks`에서 이 저장소 훅 신뢰 *(안 하면 기록 누락)*
   - **Antigravity**: 저장소 루트에서 `agy` 실행 → `/hooks`에서 team-ai 훅 확인
5. 웹에 본인 개인 키로 로그인하면 내 이슈가 맨 위에 보여요. *(받은 키 파일은 지워지므로, 키는 저장소의 `.teamai/key` 파일에서 확인)*

> [!IMPORTANT]
> 반드시 **본인 이름의 키 파일**로 연결하고, 키 파일은 저장소·단톡방에 올리지 마세요. 기존 커밋 훅(`.git/hooks`)은 team-ai 설치 후에도 그대로 함께 동작하며, 세부 옵션은 `.teamai/README.md`에서 볼 수 있어요.

---

### 🎉 세팅 끝! 평소 작업 순서

```text
① 이슈 생성  →  ② 자동 브랜치 체크아웃  →  ③ 단축키 커밋  →  ④ PR 생성  →  ⑤ CI 통과 후 일반 머지
```

1. **이슈 만들기**: 템플릿을 골라 작성하고 `Branch Keyword`에 영어 키워드를 적어요.
2. **브랜치 받기**: 이슈 생성 시 브랜치가 자동 생성돼요 (`타입/도메인-이슈번호-키워드` 또는 `타입/이슈번호-키워드`).
   ```bash
   git fetch origin
   git switch feat/user-12-signup
   ```
3. **단축키로 커밋**: `f; 회원가입 API 추가`처럼 치면 도메인과 `[#이슈번호]`가 자동으로 붙어요. *(커밋 전 Spotless 정리, push 전 컴파일 검사 자동 실행)*
4. **PR & 머지**: 대상 브랜치 `develop`, PR 제목 `[타입] : 설명`, 본문 `Closes #이슈번호`로 올리고 CI 통과 후 **Create a merge commit**으로 머지해요.

작업 도중 `develop`이 업데이트되면 `git pull origin develop`으로 최신 코드를 받아 주세요.

---

### 📎 필요할 때 펼쳐보는 참고 자료

<details>
<summary><strong>커밋 단축키 & Git 훅 전체 보기</strong></summary>

커밋 제목 형식: `타입(도메인) : [TDD 단계] 설명 [#이슈번호]` *(도메인·이슈번호 자동 부착)*

| 입력 | 변환 결과 (`feat/user-12-signup`에서 `user/` 수정 시) |
| --- | --- |
| `f; 회원가입 API 추가` | `feat(user) : 회원가입 API 추가 [#12]` |
| `x; 중복 가입 오류 수정` | `fix(user) : 중복 가입 오류 수정 [#12]` |
| `r;` `c;` `d;` `t;` `dp;` | refactor, chore, docs, test, deploy |
| `t1;` `f1;` `x1;` `r1;` | TDD 단계 `[red]` `[green]` `[green]` `[blue]` 포함 |
| `f(playlist); 재생목록 추가` | 도메인 직접 지정 |
| 제목 끝에 `;c` `;r` `;t` | (클로드 리뷰 / 코드래빗 리뷰 / 팀원 피드백) 반영 수정 |

- `pre-commit`: 커밋 직전 `spotlessApply`로 스테이징된 파일 포맷 자동 정리
- `commit-msg`: 단축키 변환 및 커밋 규칙 검증 (틀리면 예시를 보여 주며 차단)
- `pre-push`: push 직전 `spotlessCheck` + `compileJava` 실행 (실패 시 push 차단)

</details>

<details>
<summary><strong>IntelliJ Checkstyle 플러그인 연결 (선택)</strong></summary>

1. `Settings > Plugins > Marketplace`에서 **CheckStyle-IDEA** 설치 후 IntelliJ 재시작
2. `Settings > Tools > Checkstyle` 이동
3. **Checkstyle version**: `14.5.0` 선택 (`build.gradle`의 `toolVersion`과 동일)
4. **Scan Scope**: `Only Java sources (but not tests)` 선택
5. **Configuration File**의 `+` 클릭 → Description: `mopl`, `Use a local Checkstyle file` → `config/checkstyle/checkstyle.xml` 추가 후 **Active** 체크

설정하면 규칙 위반이 에디터에 노란 밑줄(경고)로 표시돼요. 경고는 빌드를 막지 않아요.

</details>

<details>
<summary><strong>Windows · Mac에서 자주 막히는 문제 해결</strong></summary>

- **커밋 시 `/bin/sh^M: bad interpreter`**: 훅 파일 줄바꿈이 CRLF로 바뀐 경우예요. Git Bash에서 아래 명령으로 복구하세요:
  ```bash
  rm .githooks/* scripts/pre-commit && git checkout -- .githooks scripts && ./gradlew installGitHooks
  ```
- **`./gradlew: Permission denied`**: `chmod +x gradlew` 실행
- **앱 실행·테스트 시 Docker 오류**: Docker Desktop이 실행 중인지 확인 후 재시도
- **`.env` 값이 안 읽힘**: 파일명이 `.env.txt`로 저장됐을 수 있어요. 탐색기에서 확장자 표시를 켜고 이름 확인
- **커밋했더니 관련 없는 파일이 바뀜**: `pre-commit`의 `spotlessApply`가 전체 파일을 정리해서 생겨요. 스테이징한 파일만 커밋에 들어가니 나머지는 `git restore <파일>`로 되돌리면 돼요
- **SpotBugs XML 리포트의 `total_classes`가 `0`으로 표시됨**: HTML과 XML 리포트를 동시에 생성할 때 XML 요약 숫자만 `0`으로 기록되는 SpotBugs 플러그인 표시 오류예요. 실제 클래스 분석은 정상 실행되며, PR 댓글 스크립트(`.github/scripts/spotbugs-report.py`)가 `0`일 때 분석 대상 클래스 수로 자동 보정해요. *(정확한 수치는 `build/reports/spotbugs/main.html`에서도 확인할 수 있어요)*

</details>
