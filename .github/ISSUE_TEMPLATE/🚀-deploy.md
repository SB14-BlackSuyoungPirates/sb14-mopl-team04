---
name: "🚀 Deploy"
about: CI/CD, AWS, Docker 등 배포·인프라 작업
title: "[Deploy] : "
labels: deploy:배포
assignees: ''
---

## 🌿 Branch Keyword
<!-- 영어 키워드(소문자·하이픈)를 적으면 이슈 등록과 동시에 브랜치가 자동으로 생깁니다. (추천)
     - 도메인 상위 이슈([인프라] 등)의 하위 이슈: deploy/{도메인}-{이슈번호}-{키워드} (예: deploy/infra-12-ecs-nginx)
     - 일반 이슈: deploy/{이슈번호}-{키워드} (예: deploy/110-ecs-deploy)
     브랜치를 직접 만들 땐 비워 두되, 이름은 같은 규칙으로 만들어 주세요. -->

## 💡 추천 브랜치 키워드
아래 키워드를 복사해서, 바로 위 `추천 브랜치 키워드` 윗줄(🌿 Branch Keyword 칸)에 붙여 넣으세요.


## 📄 개요
배포 작업 내용을 한 문장으로 작성해주세요.

## 🌐 배포 환경
- [ ] local (Docker Compose)
- [ ] production (AWS ECS · RDS · ElastiCache)

## ✅ 작업 범위
- [ ] 작업 1
- [ ] 작업 2

## ☑️ 배포 전 체크리스트
- [ ] 환경변수 확인 (로컬 `.env` / AWS SSM Parameter Store · ECS 작업 정의)
- [ ] 관련 PR 모두 `develop` → `main` 머지 완료

## 🔙 롤백 계획
배포 실패 시 롤백 방법을 작성해주세요.
<!-- 기본: 배포 실패 시 ECS가 마지막 성공 버전으로 자동 롤백 -->

## 🔗 참고 사항
- 관련 PR:
