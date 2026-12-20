'use strict';

const fs = require('fs');
const path = require('path');

const CONTEXT_FILE = 'triage-context.md';
const RESULT_FILE = 'triage-result.json';

const CATEGORIES = {
  etc: {
    key: 'etc',
    parentPrefix: ':: 13.',
    issueType: '🥰 common:공통',
    summary: '초기 세팅·공통 설정 변경, GitHub Actions 워크플로·협업 자동화·템플릿·훅·린트/AI 리뷰 도구 수정',
    labels: ['workflow:워크플로'],
    titleTag: /(?:^\s*\[?\s*(?:workflow|기타\s*수정)\s*\]?\s*[:;]?|^\s*w\s*[:;])/i,
    strongKeywords: [
      '.github/workflows',
      '.github/scripts',
      '.github/issue_template',
      '.github/discussion_template',
      '.github/team.json',
      '.githooks',
      '.coderabbit.yaml',
      '.teamai',
      'pull_request_target',
      'issue-auto-setup',
      'pr-auto-setup',
      'board-pr-status',
      'board-in-progress',
      'create-branch',
      'issue-triage',
      'claude-code-review',
      'coderabbit',
      '워크플로',
      'github actions',
      '이슈 템플릿',
      'pr 템플릿',
      '브랜치 자동',
      '보드 자동',
      '마일스톤 자동',
      '이슈 자동',
      'spotless',
      'checkstyle',
      'spotbugs',
      'pre-commit',
      'pre-push',
      'team-ai',
      'teamai',
      'claude.md',
    ],
    keywords: [
      'workflow',
      'githook',
      '훅',
      '자동화',
      '디스커션',
      'discussion',
      '디스코드 알림',
      '라벨 자동',
      '제목 변환',
      '템플릿',
      '리뷰봇',
      '협업 도구',
    ],
  },
  setup: {
    key: 'setup',
    parentPrefix: ':: 1.',
    issueType: '🛠️ setup:개발 도구·문서',
    summary: '초기 세팅, ERD·V1__init.sql 스키마 확정, 헥사고날 구조, S3 공통 저장 모듈, 도메인 이벤트 공통 계약, SPA 404 방지, README 배지',
    labels: [],
    titleTag: /\[셋업\d*\]/i,
    strongKeywords: [
      'v1__init.sql',
      '초기 세팅',
      '헥사고날',
      'architecturetest',
      'schemamigrationtest',
      'spaforwardcontroller',
      'spa 새로고침',
      '404 라우팅',
      's3 파일 저장 공통',
      '도메인 이벤트 공통 계약',
      '도메인 이벤트(알림 연동)',
      'readme ci',
      '배지 추가',
    ],
    keywords: [
      '셋업',
      'erd',
      'flyway',
      '마이그레이션',
      '패키지 구조',
      's3',
      '공통 규약',
      '정적 리소스',
    ],
  },
  infra: {
    key: 'infra',
    parentPrefix: ':: 2.',
    issueType: '🚀 infra:배포·인프라',
    summary: 'AWS 운영 인프라(ECS·ECR·RDS·Redis·S3·Cloud Map), CD 배포(deploy.yml), 도메인·HTTPS(ACM/ALB), 로컬 분산 Compose, Nginx, 모니터링(Prometheus·Grafana)',
    labels: ['deploy:배포'],
    titleTag: /(?:^\s*\[?\s*(?:deploy|인프라\d*)\s*\]?\s*[:;]?|^\s*(?:dp|y)\s*[:;]|\[인프라\d*\])/i,
    strongKeywords: [
      'deploy.yml',
      'dockerfile',
      'docker-compose',
      'docker compose',
      'compose.yaml',
      'nginx',
      'prometheus',
      'grafana',
      'cloud map',
      'elasticache',
      'confluent cloud',
      'actuatoraccessfilter',
      '스케일아웃',
      '리버스 프록시',
      '무중단 배포',
      '운영 배포',
      'cd 배포',
    ],
    keywords: [
      'aws',
      'ecs',
      'ecr',
      'rds',
      'alb',
      'acm',
      'https',
      '인프라',
      '모니터링',
      'actuator',
      '배포',
      '도커',
      'docker',
      '리전',
      '헬스체크',
      '롤백',
    ],
  },
  user: {
    key: 'user',
    parentPrefix: ':: 3.',
    issueType: '👫 user:사용자',
    summary: '회원가입, 사용자 프로필 조회·수정, 비밀번호 변경, 어드민 계정 초기화, 사용자 목록·권한(Role)·계정 잠금(Lock) 관리',
    labels: ['user:사용자'],
    titleTag: /\[사용자\d*\]/i,
    strongKeywords: [
      '/api/users',
      'userdto',
      'usersummary',
      'usercreaterequest',
      'userupdaterequest',
      'userroleupdaterequest',
      'userlockupdaterequest',
      'changepasswordrequest',
      '회원가입',
      '프로필 수정',
      '프로필 이미지',
      '계정 잠금',
      '권한 변경',
      '어드민 초기화',
      '비밀번호 변경',
    ],
    keywords: [
      '사용자',
      '유저',
      '프로필',
      '닉네임',
      '잠금',
      'user',
    ],
  },
  auth: {
    key: 'auth',
    parentPrefix: ':: 4.',
    issueType: '🔐 auth:인증',
    summary: 'JWT 로그인·로그아웃·재발급, 토큰 로테이션·강제 로그아웃, CSRF 쿠키·토큰 발급, 임시 비밀번호 메일 발송, OAuth2 소셜 로그인(Google·Kakao)',
    labels: ['auth:인증'],
    titleTag: /\[인증\d*\]/i,
    strongKeywords: [
      '/api/auth',
      'securityconfig',
      'jwtdto',
      'signinrequest',
      'resetpasswordrequest',
      'refresh token',
      'access token',
      '리프레시 토큰',
      '액세스 토큰',
      '토큰 재발급',
      '토큰 로테이션',
      '강제 로그아웃',
      'csrf',
      'xsrf-token',
      'oauth2',
      'oauth',
      '소셜 로그인',
      '임시 비밀번호',
      'jwt',
    ],
    keywords: [
      '로그인',
      '로그아웃',
      '인증',
      '인가',
      '토큰',
      'google',
      'kakao',
      '카카오',
      '구글',
      '블랙리스트',
      'auth',
    ],
  },
  content: {
    key: 'content',
    parentPrefix: ':: 5.',
    issueType: '🎬 content:콘텐츠',
    summary: '콘텐츠 CRUD·목록 커서 조회, 태그 관리, TMDB·The Sports DB Spring Batch 정기 수집, 배치 커스텀 메트릭, Redis 캐시, Elasticsearch(nori) 검색',
    labels: ['content:콘텐츠'],
    titleTag: /\[콘텐츠\d*\]/i,
    strongKeywords: [
      '/api/contents',
      'contentdto',
      'contentsummary',
      'contentcreaterequest',
      'contentupdaterequest',
      'tmdb',
      'sports db',
      'sportsdb',
      'thesportsdb',
      'spring batch',
      'shedlock',
      'elasticsearch',
      'nori',
      '커스텀 메트릭',
      '콘텐츠 수집',
      '콘텐츠 검색',
    ],
    keywords: [
      '콘텐츠',
      '컨텐츠',
      '배치',
      'batch',
      '태그',
      '썸네일',
      '캐시',
      'es',
      'content',
    ],
  },
  review: {
    key: 'review',
    parentPrefix: ':: 6.',
    issueType: '⭐ review:리뷰·평점',
    summary: '리뷰 작성·수정·삭제, 리뷰 목록 커서 조회, 콘텐츠 평균 평점(averageRating)·리뷰 수(reviewCount) 집계 정합성',
    labels: ['review:리뷰'],
    titleTag: /\[리뷰\d*\]/i,
    strongKeywords: [
      '/api/reviews',
      'reviewdto',
      'reviewcreaterequest',
      'reviewupdaterequest',
      'average_rating',
      'averagerating',
      'review_count',
      'reviewcount',
      '평점 집계',
      '평균 평점',
      '리뷰 작성',
      '리뷰 삭제',
      '리뷰 수정',
    ],
    keywords: [
      '리뷰',
      '평점',
      '별점',
      'review',
    ],
  },
  playlist: {
    key: 'playlist',
    parentPrefix: ':: 7.',
    issueType: '🎧 playlist:플레이리스트',
    summary: '플레이리스트 CRUD·커서 조회, 플레이리스트 내 콘텐츠 추가·제거, 플레이리스트 구독·구독 취소 및 구독자 수 집계',
    labels: ['playlist:플레이리스트'],
    titleTag: /\[(?:플레이리스트|플리)\d*\]/i,
    strongKeywords: [
      '/api/playlists',
      'playlistdto',
      'playlistcreaterequest',
      'playlistupdaterequest',
      '플레이리스트',
      '구독 취소',
      '구독자 수',
      'subscribercount',
    ],
    keywords: [
      '플리',
      '구독',
      'playlist',
    ],
  },
  follow: {
    key: 'follow',
    parentPrefix: ':: 8.',
    issueType: '🤝 follow:팔로우',
    summary: '사용자 팔로우·언팔로우(취소), 팔로우 여부 조회(followed-by-me), 팔로워 수 조회',
    labels: ['follow:팔로우'],
    titleTag: /\[팔로우\d*\]/i,
    strongKeywords: [
      '/api/follows',
      'followdto',
      'followrequest',
      'followed-by-me',
      '팔로우',
      '언팔로우',
      '팔로워',
    ],
    keywords: [
      'follow',
      'follower',
      'followee',
    ],
  },
  watch: {
    key: 'watch',
    parentPrefix: ':: 9.',
    issueType: '👀 watch:실시간 시청',
    summary: '실시간 같이 보기 세션 조회·입장·퇴장, 실시간 시청자 수, 콘텐츠 채팅, WebSocket(STOMP) 설정·인증 및 다중 서버 메시지 브로커',
    labels: ['watch:시청'],
    titleTag: /\[시청\d*\]/i,
    strongKeywords: [
      '/api/watching',
      'watchingsession',
      'contentchat',
      '같이 보기',
      '시청 세션',
      '시청자 수',
      '콘텐츠 채팅',
      'websocket',
      '웹소켓',
      'stomp',
      '/ws',
      'redis pub/sub',
    ],
    keywords: [
      '시청',
      '채팅',
      'watching',
      'watch',
      'ws',
    ],
  },
  dm: {
    key: 'dm',
    parentPrefix: ':: 10.',
    issueType: '💌 dm:다이렉트 메시지',
    summary: '1:1 대화방 생성·단건/목록 커서 조회, DM 메시지 송수신·읽음 처리, 미읽음(hasUnread) 집계 및 비활성 사용자 SSE 알림',
    labels: ['dm:DM'],
    titleTag: /\[dm\d*\]/i,
    strongKeywords: [
      '/api/conversations',
      'conversationdto',
      'directmessagedto',
      'directmessagesendrequest',
      'conversationcreaterequest',
      'lastestmessage',
      'hasunread',
      '다이렉트 메시지',
      '1:1 대화',
      '대화방',
      '직접 메시지',
    ],
    keywords: [
      'dm',
      'conversation',
      'directmessage',
      '읽음 처리',
      '대화',
    ],
  },
  notification: {
    key: 'notification',
    parentPrefix: ':: 11.',
    issueType: '📣 notification:알림',
    summary: '도메인 이벤트 기반 6종 알림 생성·커서 조회·읽음 처리, SSE(/api/sse) 연결·하트비트·Last-Event-ID 유실 재전송, Kafka 전환 및 다중 서버 SSE 전파',
    labels: ['notification:알림'],
    titleTag: /\[알림\d*\]/i,
    strongKeywords: [
      '/api/notifications',
      '/api/sse',
      'notificationdto',
      'last-event-id',
      'lasteventid',
      'sseemitter',
      '유실 이벤트',
      '하트비트',
      'kafka',
      '카프카',
      '알림 생성',
      '실시간 알림',
    ],
    keywords: [
      '알림',
      'notification',
      'sse',
      '재전송',
      '이벤트 리스너',
    ],
  },
  common: {
    key: 'common',
    parentPrefix: ':: 12.',
    issueType: '🥰 common:공통',
    summary: '전체 API Swagger 최종 검수, 프론트엔드 전체 E2E 통합 테스트, 테스트 커버리지 80% 달성·CI 강제 전환, k6 부하 테스트·성능 개선, README 최종 마감, 공통 예외·MDC 로깅',
    labels: ['common:공통'],
    titleTag: /\[공통\d*\]/i,
    strongKeywords: [
      '커버리지 80%',
      '테스트 커버리지',
      'jacoco',
      'k6',
      '부하 테스트',
      '성능 개선',
      'e2e',
      '통합 테스트 점검',
      'swagger 문서화 최종',
      'readme.md 최종',
      'globalexceptionhandler',
      'moplexception',
      'mdcloggingfilter',
    ],
    keywords: [
      '커버리지',
      '부하',
      '공통 예외',
      'mdc',
      '성능',
    ],
  },
};

const EXCLUDED_LABELS = new Set([
  'meeting:팀미팅',
  'question:질문',
  'scrum:데일리스크럼',
  'mentoring:멘토링',
  'feedback:피드백',
  'adr:설계논의',
]);

const BOILERPLATE_PATTERNS = [
  /<!--[\s\S]*?-->/g,
  /^아래 키워드를 복사해서.*$/gm,
  /^구현할 기능을 한 문장으로 요약해주세요\.?$/gm,
  /^왜 이 기능이 필요한지 작성해주세요\.?$/gm,
  /^사용할 기술,\s*설계 방향,\s*주의사항 등을 작성해주세요\..*$/gm,
  /^추가하거나 수정할 워크플로 내용을 한 문장으로 작성해주세요\.?$/gm,
  /^어떤 문제가 발생했는지 한 문장으로 작성해주세요\.?$/gm,
  /^정상적으로 동작한다면 어떤 결과가 나와야 하는지 작성해주세요\.?$/gm,
  /^실제로 어떤 결과가 나왔는지 작성해주세요\.?$/gm,
  /^에러 로그를 붙여넣어 주세요\.?$/gm,
  /^-\s*\[ \]\s*작업\s*\d+\s*$/gm,
];

function loadTeamConfig() {
  const filePath = path.join(process.cwd(), '.github', 'team.json');
  try {
    return JSON.parse(fs.readFileSync(filePath, 'utf8'));
  } catch (_) {
    return {};
  }
}

const TEAM_ASSOCIATIONS = new Set(['OWNER', 'MEMBER', 'COLLABORATOR']);

// Public 저장소에서는 조직 멤버십이 비공개(Private)인 팀원의 author_association이
// NONE/CONTRIBUTOR로 마스킹되므로, 기본 브랜치의 .github/team.json(names) 목록도 함께 인정
function isTeamMember({ author = '', authorAssociation = '', teamConfig = {} } = {}) {
  if (TEAM_ASSOCIATIONS.has(String(authorAssociation || '').toUpperCase())) {
    return true;
  }
  const names = teamConfig?.names && typeof teamConfig.names === 'object' ? Object.keys(teamConfig.names) : [];
  const memberSet = new Set(names.map((n) => n.toLowerCase()));
  return Boolean(author) && memberSet.has(String(author).toLowerCase());
}

function isExcludedIssue(issue) {
  const title = (issue.title || '').trim();
  if (title.startsWith('::') || title.startsWith('📌')) return true;
  if (/^\s*(?:\[\s*adr\s*\]|(?:adr|a)\s*[:;])/i.test(title)) return true;
  const labels = (issue.labels || []).map((l) => (typeof l === 'string' ? l : l.name));
  return labels.some((name) => EXCLUDED_LABELS.has(name));
}

function cleanBody(body) {
  let text = String(body || '');
  // 참고 자료 / 관련 항목 푸터는 공통 링크나 타 이슈 언급이 많아 분류에서 제외
  const footerIdx = text.search(/\n#{1,6}\s*(?:🔗\s*)?(?:참고\s*자료|관련\s*항목)\b/);
  if (footerIdx >= 0) text = text.slice(0, footerIdx);
  for (const pattern of BOILERPLATE_PATTERNS) {
    text = text.replace(pattern, '');
  }
  return text.trim();
}

function escapeRegExp(str) {
  return str.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
}

function matchesKeyword(haystack, keyword) {
  const kw = keyword.toLowerCase();
  // 순수 영문/숫자/기호 단축어는 단어 경계를 적용해 admin→dm, test→es 같은 오탐 방지
  if (/^[a-z0-9][a-z0-9._/-]*[a-z0-9]$/.test(kw) && kw.length <= 6 && !kw.startsWith('/') && !kw.startsWith('.')) {
    const re = new RegExp(`(?<![a-z0-9_])${escapeRegExp(kw)}(?![a-z0-9_])`, 'i');
    return re.test(haystack);
  }
  return haystack.includes(kw);
}

function classifyIssue({ title = '', body = '', labels = [], author = '', assigneeDomains = {} }) {
  const labelNames = labels.map((l) => (typeof l === 'string' ? l : l.name));
  const titleLower = String(title || '').toLowerCase();
  const bodyCleaned = cleanBody(body);
  const bodyLower = bodyCleaned.toLowerCase();

  // 1) 명시적 라벨 최우선 (도메인 라벨 → workflow → deploy → common)
  const labelPriority = [
    'user',
    'auth',
    'content',
    'review',
    'playlist',
    'follow',
    'watch',
    'dm',
    'notification',
    'etc',
    'infra',
    'common',
  ];
  for (const key of labelPriority) {
    const cat = CATEGORIES[key];
    if (cat.labels.some((l) => labelNames.includes(l))) {
      return { category: key, confident: true, source: 'label', reason: `라벨(${cat.labels.join(',')}) 일치`, scores: { [key]: 100 } };
    }
  }

  // 2) 명시적 제목 태그 ([인증01], [Workflow], [인프라02], workflow:, w:, dp: 등)
  for (const cat of Object.values(CATEGORIES)) {
    if (cat.titleTag && cat.titleTag.test(title)) {
      return { category: cat.key, confident: true, source: 'title-tag', reason: `제목 태그 일치(${cat.key})`, scores: { [cat.key]: 100 } };
    }
  }

  // 3) 제목·본문 가중 키워드 스코어링
  const scores = {};
  const matchedTerms = {};
  for (const cat of Object.values(CATEGORIES)) {
    let score = 0;
    const hits = [];
    for (const kw of cat.strongKeywords) {
      if (matchesKeyword(titleLower, kw)) {
        score += 6;
        hits.push(`title:${kw}`);
      } else if (matchesKeyword(bodyLower, kw)) {
        score += 3;
        hits.push(`body:${kw}`);
      }
    }
    for (const kw of cat.keywords) {
      if (matchesKeyword(titleLower, kw)) {
        score += 3;
        hits.push(`title:${kw}`);
      } else if (matchesKeyword(bodyLower, kw)) {
        score += 1;
        hits.push(`body:${kw}`);
      }
    }
    if (score > 0) {
      scores[cat.key] = score;
      matchedTerms[cat.key] = hits;
    }
  }

  // 4) 작성자 담당 도메인 동점/근접 타이브레이커 (team.json의 assigneeDomains)
  const myDomains = Array.isArray(assigneeDomains?.[author]) ? assigneeDomains[author] : [];
  for (const key of myDomains) {
    if (scores[key] > 0) scores[key] += 1.5;
  }

  const ranked = Object.entries(scores).sort((a, b) => b[1] - a[1]);
  if (ranked.length === 0) {
    return { category: null, confident: false, source: 'none', reason: '일치하는 규칙·키워드 없음', scores };
  }

  const [topKey, topScore] = ranked[0];
  const secondScore = ranked[1] ? ranked[1][1] : 0;
  const clearMargin = secondScore === 0 || topScore - secondScore >= 2 || topScore >= secondScore * 1.5;

  if (topScore >= 3 && clearMargin) {
    return {
      category: topKey,
      confident: true,
      source: 'keyword',
      reason: `키워드 점수 ${topKey}(${topScore}) > 2위(${secondScore}) [${(matchedTerms[topKey] || []).slice(0, 4).join(', ')}]`,
      scores,
    };
  }

  return {
    category: topKey,
    confident: false,
    source: 'ambiguous',
    reason: `점수 애매함: ${ranked.slice(0, 3).map(([k, s]) => `${k}(${s})`).join(', ')}`,
    scores,
  };
}

function getTodayKst() {
  return new Intl.DateTimeFormat('en-CA', {
    timeZone: 'Asia/Seoul',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).format(new Date());
}

function selectMilestone(milestones, { envSpec = '', configSpec = '', todayKst = getTodayKst() } = {}) {
  const rawSpec = String(envSpec || configSpec || 'auto').trim();
  if (['off', 'none', 'false'].includes(rawSpec.toLowerCase())) {
    return { milestone: null, reason: 'disabled' };
  }

  const open = (milestones || []).filter((m) => m.state === 'open');
  if (open.length === 0) {
    return { milestone: null, reason: 'no-open-milestones' };
  }

  if (rawSpec.toLowerCase() !== 'auto') {
    const specLower = rawSpec.toLowerCase();
    const matched =
      open.find((m) => String(m.number) === rawSpec) ||
      open.find((m) => (m.title || '').toLowerCase().startsWith(specLower)) ||
      open.find((m) => (m.title || '').toLowerCase().includes(specLower));
    if (matched) {
      return { milestone: matched, reason: `configured:${rawSpec}` };
    }
  }

  const sortedByDue = [...open].sort((a, b) => {
    const da = a.due_on ? a.due_on.slice(0, 10) : '9999-12-31';
    const db = b.due_on ? b.due_on.slice(0, 10) : '9999-12-31';
    if (da !== db) return da.localeCompare(db);
    return a.number - b.number;
  });

  const upcoming = sortedByDue.find((m) => m.due_on && m.due_on.slice(0, 10) >= todayKst);
  if (upcoming) {
    return { milestone: upcoming, reason: `auto:due>=${todayKst}` };
  }

  const lowest = [...open].sort((a, b) => a.number - b.number)[0];
  return { milestone: lowest, reason: 'auto:earliest-open' };
}

async function restWithPatFallback(github, method, route, params, core) {
  try {
    return await github.request(`${method} ${route}`, params);
  } catch (err) {
    const pat = process.env.PROJECTS_PAT;
    if (!pat || ![403, 404].includes(err.status)) throw err;
    const url = route.replace(/\{(\w+)\}/g, (_, k) => encodeURIComponent(params[k]));
    const body = {};
    for (const [k, v] of Object.entries(params)) {
      if (!route.includes(`{${k}}`)) body[k] = v;
    }
    const res = await fetch(`https://api.github.com${url}`, {
      method,
      headers: {
        Authorization: `bearer ${pat}`,
        Accept: 'application/vnd.github+json',
        'Content-Type': 'application/json',
        'X-GitHub-Api-Version': '2022-11-28',
      },
      body: method === 'GET' ? undefined : JSON.stringify(body),
    });
    if (!res.ok) {
      const text = await res.text();
      const e = new Error(`PAT fallback ${method} ${url} failed (${res.status}): ${text}`);
      e.status = res.status;
      throw e;
    }
    core?.info(`PROJECTS_PAT 보조 토큰으로 ${method} ${url} 처리 완료`);
    return { data: await res.json() };
  }
}

async function findParentIssue(github, owner, repo, parentPrefix) {
  const issues = await github.paginate(github.rest.issues.listForRepo, {
    owner,
    repo,
    state: 'open',
    per_page: 100,
  });
  return issues.find((i) => !i.pull_request && (i.title || '').trim().startsWith(parentPrefix)) || null;
}

async function getExistingParent(github, owner, repo, issueNumber) {
  try {
    const { data } = await github.request('GET /repos/{owner}/{repo}/issues/{issue_number}/parent', {
      owner,
      repo,
      issue_number: issueNumber,
    });
    return data || null;
  } catch (err) {
    if (err.status === 404) return null;
    throw err;
  }
}

async function applyUpdates({ github, context, core, issue, categoryKey, milestone, existingParent, source }) {
  const { owner, repo } = context.repo;
  const cat = categoryKey ? CATEGORIES[categoryKey] : null;

  const patch = { owner, repo, issue_number: issue.number };
  let needPatch = false;
  if (cat && !issue.type) {
    patch.type = cat.issueType;
    needPatch = true;
  }
  if (milestone && !issue.milestone) {
    patch.milestone = milestone.number;
    needPatch = true;
  }

  if (needPatch) {
    try {
      await restWithPatFallback(github, 'PATCH', '/repos/{owner}/{repo}/issues/{issue_number}', patch, core);
      if (patch.type) core.info(`[${source}] 이슈 타입 설정: ${patch.type}`);
      if (patch.milestone) core.info(`[${source}] 마일스톤 설정: #${milestone.number} (${milestone.title})`);
    } catch (err) {
      // 혹시 org issue type 권한/이름 문제가 있어도 마일스톤은 별도 저장 시도
      if (patch.type && patch.milestone) {
        core.warning(`타입+마일스톤 동시 설정 실패(${err.message}), 마일스톤만 재시도합니다.`);
        await github.rest.issues.update({ owner, repo, issue_number: issue.number, milestone: milestone.number });
      } else {
        core.warning(`이슈 속성 업데이트 실패: ${err.message}`);
      }
    }
  }

  if (cat && !existingParent) {
    const parent = await findParentIssue(github, owner, repo, cat.parentPrefix);
    if (!parent) {
      core.warning(`부모 이슈(${cat.parentPrefix})를 찾지 못해 연결을 건너뜁니다.`);
      return;
    }
    if (parent.number === issue.number) return;
    try {
      await restWithPatFallback(
        github,
        'POST',
        '/repos/{owner}/{repo}/issues/{issue_number}/sub_issues',
        { owner, repo, issue_number: parent.number, sub_issue_id: issue.id },
        core,
      );
      core.info(`[${source}] 부모 이슈 연결: #${parent.number} (${parent.title})`);
    } catch (err) {
      if (err.status === 422) {
        core.info(`부모 이슈가 이미 연결돼 있어 건너뜁니다: ${err.message}`);
      } else {
        core.warning(`부모 이슈 연결 실패: ${err.message}`);
      }
    }
  }
}

function writeAiContext({ issue, classification, teamConfig }) {
  const author = issue.user?.login || '';
  const myDomains = Array.isArray(teamConfig.assigneeDomains?.[author]) ? teamConfig.assigneeDomains[author] : [];
  const categoryList = Object.values(CATEGORIES)
    .map((c) => `- \`${c.key}\` (${c.parentPrefix} / 타입: ${c.issueType}): ${c.summary}`)
    .join('\n');

  const cleaned = cleanBody(issue.body).slice(0, 3000);
  const labels = (issue.labels || []).map((l) => l.name).join(', ') || '(없음)';
  const hints = Object.entries(classification.scores || {})
    .sort((a, b) => b[1] - a[1])
    .map(([k, s]) => `${k}(${s})`)
    .join(', ') || '(없음)';

  const md = `# 이슈 자동 분류 요청

아래 GitHub 이슈의 제목·본문을 읽고, 13개 모플(Mopl) 프로젝트 카테고리 중 가장 적합한 **단 1개 키**를 고르세요.

## 출력 규칙 (필수)
- 저장소 루트의 \`${RESULT_FILE}\` 파일 **하나만** 작성하세요. (코드 수정·다른 파일 생성 금지)
- JSON 형식만 정확히 작성하세요:
\`\`\`json
{
  "category": "<아래 13개 키 중 하나 또는 none>",
  "reason": "<한국어 1문장 근거>"
}
\`\`\`
- GitHub Actions 워크플로·협업 자동화·템플릿·훅·린트/AI 리뷰 도구·공통 설정 수정은 반드시 \`etc\`를 고르세요.
- 정말 어느 카테고리에도 해당하지 않는 잡담/질문/공지라면 \`none\`을 고르세요.

## 13개 카테고리 목록
${categoryList}

## 분류 대상 이슈
- 이슈 번호: #${issue.number}
- 작성자: ${author} (담당 도메인: ${myDomains.join(', ') || '미지정'})
- 라벨: ${labels}
- 규칙/키워드 1차 후보: ${hints}
- 제목: ${issue.title}

### 본문
${cleaned || '(본문 없음)'}
`;

  fs.writeFileSync(path.join(process.cwd(), CONTEXT_FILE), md, 'utf8');
}

async function triage({ github, context, core }) {
  const { owner, repo } = context.repo;
  const issueNumber = context.issue.number;
  const teamConfig = loadTeamConfig();

  const { data: issue } = await github.rest.issues.get({ owner, repo, issue_number: issueNumber });
  const author = issue.user?.login || context.payload?.issue?.user?.login || '';
  const authorAssociation = issue.author_association || context.payload?.issue?.author_association || '';
  if (!isTeamMember({ author, authorAssociation, teamConfig })) {
    core.info(`외부 작성자(${author || 'unknown'}, ${authorAssociation || 'NONE'}) 이슈라 자동 분류(타입·부모·마일스톤·AI)를 건너뜁니다.`);
    core.setOutput('is_team_member', 'false');
    core.setOutput('need_ai', 'false');
    return;
  }
  core.setOutput('is_team_member', 'true');

  if (issue.pull_request || isExcludedIssue(issue)) {
    core.info(`자동 분류 제외 이슈입니다: #${issue.number} (${issue.title})`);
    core.setOutput('need_ai', 'false');
    return;
  }

  const existingParent = await getExistingParent(github, owner, repo, issueNumber);

  // 마일스톤 선택 (수동 지정 없을 때만)
  let milestone = null;
  if (!issue.milestone) {
    const milestones = await github.paginate(github.rest.issues.listMilestones, {
      owner,
      repo,
      state: 'open',
      per_page: 100,
    });
    const picked = selectMilestone(milestones, {
      envSpec: process.env.DEFAULT_MILESTONE || '',
      configSpec: teamConfig.defaultMilestone || '',
    });
    milestone = picked.milestone;
    if (milestone) core.info(`마일스톤 후보: #${milestone.number} ${milestone.title} (${picked.reason})`);
  }

  const needCategory = !issue.type || !existingParent;
  if (!needCategory) {
    if (milestone) {
      await applyUpdates({ github, context, core, issue, categoryKey: null, milestone, existingParent, source: 'milestone' });
    }
    core.info('타입과 부모 이슈가 이미 지정돼 있어 자동 분류를 건너뜁니다.');
    core.setOutput('need_ai', 'false');
    return;
  }

  const classification = classifyIssue({
    title: issue.title,
    body: issue.body,
    labels: issue.labels,
    author: issue.user?.login || '',
    assigneeDomains: teamConfig.assigneeDomains,
  });

  core.info(`1차 규칙/키워드 판별: category=${classification.category}, confident=${classification.confident} (${classification.reason})`);

  if (classification.confident && classification.category) {
    await applyUpdates({
      github,
      context,
      core,
      issue,
      categoryKey: classification.category,
      milestone,
      existingParent,
      source: classification.source,
    });
    core.setOutput('need_ai', 'false');
    return;
  }

  // 마일스톤만 먼저 반영하고, 타입·부모 이슈는 Claude AI 보조 단계로 넘김
  if (milestone) {
    await applyUpdates({ github, context, core, issue, categoryKey: null, milestone, existingParent, source: 'milestone' });
  }

  writeAiContext({ issue, classification, teamConfig });
  core.setOutput('need_ai', 'true');
}

function parseAiResult(rawText) {
  const cleaned = String(rawText || '')
    .trim()
    .replace(/^```(?:json)?\s*/i, '')
    .replace(/\s*```$/, '')
    .trim();
  const parsed = JSON.parse(cleaned);
  const category = typeof parsed.category === 'string' ? parsed.category.trim().toLowerCase() : 'none';
  const reason = typeof parsed.reason === 'string' ? parsed.reason.trim() : '';
  return { category: CATEGORIES[category] ? category : null, reason };
}

async function applyAiResult({ github, context, core }) {
  const resultPath = process.env.TRIAGE_RESULT_PATH || path.join(process.cwd(), RESULT_FILE);
  if (!fs.existsSync(resultPath)) {
    core.notice(`Claude 분류 결과 파일(${resultPath})이 없어 보조 분류를 건너뜁니다.`);
    return;
  }

  let parsed;
  try {
    parsed = parseAiResult(fs.readFileSync(resultPath, 'utf8'));
  } catch (err) {
    core.warning(`Claude 분류 결과 JSON 파싱 실패(${err.message}) — 건너뜁니다.`);
    return;
  }

  if (!parsed.category) {
    core.info(`Claude 판정: 해당 카테고리 없음 (${parsed.reason || 'none'})`);
    return;
  }

  const { owner, repo } = context.repo;
  const issueNumber = context.issue.number;
  const { data: issue } = await github.rest.issues.get({ owner, repo, issue_number: issueNumber });
  const existingParent = await getExistingParent(github, owner, repo, issueNumber);

  core.info(`Claude AI 분류 결과 적용: ${parsed.category} (${parsed.reason})`);
  await applyUpdates({
    github,
    context,
    core,
    issue,
    categoryKey: parsed.category,
    milestone: null,
    existingParent,
    source: 'claude-ai',
  });
}

async function syncPrMilestone({ github, context, core }) {
  const { owner, repo } = context.repo;
  const prNumber = context.issue.number;
  const { data: pr } = await github.rest.pulls.get({ owner, repo, pull_number: prNumber });
  if (pr.milestone) return;

  // 1) 연결된 이슈에 마일스톤이 있으면 그대로 복사
  const body = pr.body || '';
  const bodyMatch = body.match(/\b(?:close[sd]?|fix(?:e[sd])?|resolve[sd]?)\s+#(\d+)/i);
  const branchMatch = (pr.head?.ref || '').match(/^[a-z]+\/(?:[a-z]+-)?(\d+)-/);
  const linkedNumber = Number((bodyMatch && bodyMatch[1]) || (branchMatch && branchMatch[1]) || 0);

  let milestoneNumber = null;
  let milestoneTitle = '';
  let source = '';

  if (linkedNumber > 0) {
    try {
      const { data: linked } = await github.rest.issues.get({ owner, repo, issue_number: linkedNumber });
      if (linked.milestone) {
        milestoneNumber = linked.milestone.number;
        milestoneTitle = linked.milestone.title;
        source = `연결 이슈 #${linkedNumber}`;
      }
    } catch (_) {
      // 연결 이슈 조회 실패 시 기본 마일스톤으로 진행
    }
  }

  // 2) 연결 이슈 마일스톤이 없으면 기본 마일스톤 규칙 적용
  if (!milestoneNumber) {
    const teamConfig = loadTeamConfig();
    const milestones = await github.paginate(github.rest.issues.listMilestones, {
      owner,
      repo,
      state: 'open',
      per_page: 100,
    });
    const picked = selectMilestone(milestones, {
      envSpec: process.env.DEFAULT_MILESTONE || '',
      configSpec: teamConfig.defaultMilestone || '',
    });
    if (picked.milestone) {
      milestoneNumber = picked.milestone.number;
      milestoneTitle = picked.milestone.title;
      source = picked.reason;
    }
  }

  if (!milestoneNumber) return;

  await github.rest.issues.update({
    owner,
    repo,
    issue_number: prNumber,
    milestone: milestoneNumber,
  });
  core.info(`PR 마일스톤 자동 설정 (${source}): #${milestoneNumber} ${milestoneTitle}`);
}

module.exports = {
  CATEGORIES,
  cleanBody,
  isTeamMember,
  isExcludedIssue,
  classifyIssue,
  selectMilestone,
  parseAiResult,
  triage,
  applyAiResult,
  syncPrMilestone,
};
