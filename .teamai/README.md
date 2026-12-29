# team-ai 사용 안내

같은 파일을 동시에 고치는 상황을 PR 전에 알려 주고, 팀원별 작업·AI 세션 요약을 웹에서 모아 보는 도구

- 웹: https://teamai04.duckdns.org
- 키트 출처: https://github.com/kim-yejunn/team-ai (김예준·김어진 님이 만든 원작)
- 우리 팀용으로 일부 고쳐 쓰는 포크: https://github.com/Hanna-log/team-ai-team04

## 처음 한 번 설정

1. DM으로 받은 키 파일(`teamai-key-본인이름.txt`)을 다운로드 폴더에 저장
2. develop을 pull 받고 저장소 맨 위 폴더에서 실행 (`본인이름`만 바꿈, 연결이 끝나면 받은 키 파일은 지워짐)

```bash
bash .teamai/setup.sh --server https://teamai04.duckdns.org --web https://teamai04.duckdns.org --key-file ~/Downloads/teamai-key-본인이름.txt --delete-key-file
```

3. 진단: `bash .teamai/setup.sh --check` → `서버 연결: 성공`이 나오면 끝
4. 쓰는 에이전트별로 한 번 더
   - Claude Code: 할 일 없음
   - Codex: 저장소 맨 위에서 `codex` 실행 → 폴더 신뢰 → `/hooks`에서 이 저장소 훅 신뢰 (안 하면 오류 없이 기록이 하나도 안 남음, 키트가 바뀌면 다시 신뢰)
   - Antigravity: 저장소 맨 위에서 `agy` 실행 → `/hooks`에서 team-ai 훅이 보이는지 확인
5. (선택) 웹 **설정 → 팀·키 관리 → AI별 요약 모델**에서 요약 모델과 요약 횟수 고르기
   - 작업 모델은 건드리지 않음 (각자 쓰던 모델·`/model` 그대로)
   - 요약 모델을 안 고르면 가벼운 기본 모델로 요약 (Claude Code haiku, Codex gpt-6-luna, Antigravity gemini-4-hydrogen-low)
   - 요약 횟수: 답변마다·세션 끝(기본) / 줄이기(30분마다·브랜치 바꿀 때·세션 끝) / 최소(1시간마다·브랜치 바꿀 때·세션 끝)
6. (선택) IntelliJ 확장: setup 끝에 나오는 주소에서 zip을 받아 Settings → Plugins → ⚙ → Install Plugin from Disk

## 지키기

- 꼭 본인 이름의 키 파일로 연결 (다른 사람 키로 연결하면 기록이 그 사람 이름으로 쌓임)
- 개인 키는 본인만 사용 (키를 가진 사람은 본인과 똑같이 기록을 봄), 다른 사람이 쓴 것 같으면 팀 키로 웹 팀·키 관리에서 재발급

## 이 저장소에서 키트와 다르게 바꾼 것

- AI의 `git push` 등을 막는 훅 제거 (`.claude/settings.json`, `.codex/hooks.json`, `.agents/hooks.json`의 `block-dangerous-git.sh` 항목)
- 키트를 다시 설치하면 위 훅이 되돌아오므로 다시 지울 것

## 자주 쓰는 설정

- 대화 중 명령 (Claude Code, Codex·Antigravity는 괄호 안 명령을 AI에게 실행해 달라고 하기)
  - 이 세션 기록 끄기: `/teamai-summary-off` (`bash .teamai/hooks/summary-session.sh off`), 요약·프롬프트·도구·응답·바뀐 파일 모두 안 보냄 (그동안 고친 파일은 겹침 경고에서도 빠짐)
  - 다시 켜기: `/teamai-summary-on` (`bash .teamai/hooks/summary-session.sh on`, 켠 시점부터), `/teamai-summary-on all` (`bash .teamai/hooks/summary-session.sh on all`, 처음·끈 동안 대화까지 요약)
  - 요약 횟수 바꾸기: `/teamai-summary-frequency every|reduced|minimal` (`bash .teamai/hooks/summary-frequency.sh 값`)
  - 요약 모델 바꾸기: `/teamai-summary-model 모델` (`bash .teamai/hooks/summary-model.sh codex 모델`)
  - 새 세션은 기본적으로 기록이 켜진 채로 시작
- 개인 기본 OFF (선택 세션만 켜기): `.teamai/local.json`에 `"defaultOff": true` 추가 → 새 세션(Claude Code · Codex · Antigravity/Orca)이 모두 기록 OFF로 시작하고, 기록하고 싶은 세션에서만 `/teamai-summary-on` (`on` / `on all`)으로 그 세션만 켤 수 있음 (이 옵션을 안 넣은 팀원은 기존처럼 기본 ON 유지)
- 개인 요약 필터 (`summaryExclude` · `summaryFocus`): `.teamai/local.json`에 `"summaryExclude": ["제외키워드", ...]`를 넣으면 해당 키워드가 포함된 대화·도구 줄이 요약 입력과 출력에서 자동 제외되고, `"summaryFocus": "코드 구현과 설계 결정 중심으로만 요약"`을 넣으면 요약 프롬프트 초점 규칙에 함께 반영됨 (설정하지 않은 팀원은 기존과 동일)
- 커밋 제목 자동 반영 (`summaryHeadlineFromCommit`): `.teamai/local.json`에 `"summaryHeadlineFromCommit": true`를 넣으면 AI 세션 중 새 커밋이 생겼을 때 요약 본문(학습·결정 등)은 그대로 유지하면서 한 줄 제목(`headline`)만 최근 커밋 메시지로 자동 채움 (설정하지 않은 팀원은 기존과 동일)
- 모든 세션 요약 끄기: `.teamai/local.json`에 `"summary": false` 추가
- 이벤트 타임라인(프롬프트 제출·도구 실행·응답 완료와 시각)은 본인만 봄, 다른 팀원에게는 요약·바뀐 파일·테스트 결과만 보임
- 다른 팀원의 세션은 날짜만 보임 (시작·끝 시각, 프롬프트·도구 횟수, 어떤 AI를 썼는지는 안 보임, 내 화면에서는 모두 보임)
- 기존 커밋 훅(커밋 메시지 규칙, 이슈 번호 자동 삽입)은 그대로 돌아감
  - setup이 git 훅 경로를 `.teamai/githooks`로 바꾸지만, 거기서 원래 훅(`.git/hooks`)을 먼저 실행함
- team-ai git 훅 끄기: `git config --unset core.hooksPath`

## 계획판

- 개인 키로 들어가면 내 이슈가 맨 위에 보임
- 이슈 카드의 상태는 손으로 옮기지 않아도 자동으로 바뀜

| 하는 일 | 카드 상태 |
|---|---|
| 이슈 번호가 든 브랜치에서 AI 세션을 시작하거나 커밋 | 진행 중 |
| 본문에 `Closes #이슈번호`가 있는 Draft PR | 진행 중 |
| 본문에 `Closes #이슈번호`가 있는 PR (Draft 해제 포함) | 리뷰 중 |
| 이슈 닫힘 | 완료 |
| PR을 머지하지 않고 닫음 | 다시 진행 중 |

- team-ai를 연결하지 않았거나 기록을 끈 팀원은 PR을 올릴 때부터 반영됨
- 제목·번호(`#302`)로 검색, 담당자별로 보기, 담당자를 골라 이슈 가져오기 가능
- 가져오기 취소: 시작 안 한 이슈만 계획판에서 빠짐 (팀 전체 화면에 적용, GitHub 이슈는 그대로, 다시 가져오거나 작업을 시작하면 돌아옴)
- 담당자 **공통 (팀원 모두)**: GitHub 이슈 담당자에 팀원 모두가 들어감
- 카드에서 담당자를 바꾸면 GitHub 이슈 담당자도 같이 바뀜

## 공용 규칙 알림

- 감시 대상: `CLAUDE.md`, `AGENTS.md`, `.teamai/standards.md` (`.teamai/rules.json`에서 정함)
- 웹 위쪽에 "숨은 지시 의심" 경고가 뜨면 내용을 보고, 문제없으면 **확인 완료** 누르기 (한 명이 누르면 팀 전체에서 사라지고, 내용이 바뀌면 다시 확인)

## GitHub 연동 (Actions)

- `.github/workflows/teamai-pr-summary.yml`: PR에 연결된 카드의 AI 세션 요약 코멘트를 붙임
- `.github/workflows/teamai-review-sync.yml`: PR 리뷰를 카드 대화로 보내고, 수정 요청은 다음 AI 세션에 전달
- `.github/workflows/teamai-issue-sync.yml`: 이슈를 열면 계획판 카드가 생기고, 제목·담당자·닫힘이 카드에 같이 반영
- 서버도 5분마다 이슈와 PR을 읽어 카드를 맞춤 (삭제한 이슈의 카드도 정리, 바로 맞추려면 계획판의 **최신 이슈 가져오기**)
- 브랜치 이름의 이슈 번호(예: `feat/playlist-165-create-api`의 165)로 카드와 이어짐
- 저장소 시크릿 `TEAMAI_URL`, `TEAMAI_INTEGRATION_KEY`(연동 키)는 등록 완료, 팀 키는 GitHub에 넣지 않음
