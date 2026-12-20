# k6 부하테스트

모플 API와 실시간 기능(WebSocket·SSE)의 성능을 측정하기 위한 k6 스크립트 모음입니다.

## 설치

```bash
# macOS
brew install k6

# Windows (winget)
winget install k6 --source winget
```

## 실행

로컬 서버(`http://localhost:8080`)가 실행된 상태에서 기본 동작 확인 테스트를 실행합니다.

```bash
k6 run k6/health-check.js
```

대상 서버 주소를 바꾸려면 `BASE_URL` 환경변수를 넘깁니다.

```bash
k6 run -e BASE_URL=https://your-domain.com k6/health-check.js
```

## 구성

- `config.js`: 대상 서버 주소(`BASE_URL`) 등 공통 설정
- `health-check.js`: `/actuator/health`가 정상 응답하는지 확인하는 기본 테스트 (서버 연동 확인용)
- 도메인별 부하테스트 시나리오(콘텐츠 검색, 동시 시청, DM, SSE 등)는 각 API 구현 후 추가 예정
