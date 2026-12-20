const fs = require('fs');
const { isTeamMember } = require('./issue-triage.js');

const CATEGORY = process.env.TS_CATEGORY || 'Troubleshooting';
const CARDS_FILE = 'ts-cards.json';
const CONTEXT_FILE = 'ts-context.md';
const WRITTEN_FILE = 'ts-written.json';
const DIFF_LIMIT = 12000;
const CODE_LINE_LIMIT = 60;
const MARKER = (key) => `<!-- ts-source: ${key} -->`;
const COMMENT_MARKER = '<!-- ts-discussion-link -->';
const RESYNC_LABEL = 'resync:재연동';
const SYNC_MARKER = '<!-- ts-sync-record -->';

const kstDate = (iso) => new Date(new Date(iso).getTime() + 9 * 3600 * 1000).toISOString().slice(0, 10);

const kstDateTime = (time) => new Date(new Date(time).getTime() + 9 * 3600 * 1000).toISOString().slice(0, 16).replace('T', ' ');

function duration(fromIso, toIso) {
  const minutes = Math.max(0, Math.round((new Date(toIso) - new Date(fromIso)) / 60000));
  const days = Math.floor(minutes / 1440);
  const hours = Math.floor((minutes % 1440) / 60);
  if (days > 0) return `약 ${days}일${hours > 0 ? ` ${hours}시간` : ''}`;
  if (hours > 0) return `약 ${hours}시간`;
  return `약 ${minutes}분`;
}

const cleanTitle = (title) => title.replace(/^[^\[\p{L}\p{N}]*\[[^\]]+\]\s*:?\s*/u, '').replace(/^\w+(\([^)]*\))?:\s*/, '');

const withoutBranchKeyword = (body) =>
  (body || '')
    .replace(/\r\n/g, '\n')
    .replace(/(^|\n)#{1,6}[^\n]*Branch Keyword[^\n]*\n[\s\S]*?(?=\n#{1,6}\s|$)/, '$1')
    .trim();

function images(body) {
  const found = [];
  for (const m of (body || '').matchAll(/!\[[^\]]*\]\([^)]+\)|<img[^>]+>/g)) found.push(m[0]);
  return found;
}

function teamConfig() {
  try {
    return JSON.parse(fs.readFileSync('.github/team.json', 'utf8'));
  } catch {
    return {};
  }
}

const names = () => teamConfig().names || {};
const domains = () => teamConfig().domains || {};
const FALLBACK_DOMAIN = '공통';

function matchesRule(filePath, rule) {
  const normalized = String(filePath || '').replace(/\\/g, '/').toLowerCase();
  const pattern = String(rule || '').toLowerCase();
  if (!pattern) return false;
  if (pattern.startsWith('/')) return normalized.includes(pattern);
  if (pattern.includes('/')) return normalized.startsWith(pattern);
  const basename = normalized.split('/').pop();
  return basename === pattern || basename.startsWith(pattern);
}

function classifyFile(filePath, domainRules) {
  for (const [name, rules] of Object.entries(domainRules || {})) {
    if (Array.isArray(rules) && rules.some((rule) => matchesRule(filePath, rule))) return name;
  }
  return null;
}

function resolveDomain(filenames, domainRules, fromClaude) {
  const allowed = new Set([...Object.keys(domainRules || {}), FALLBACK_DOMAIN]);
  const claudeDomain = allowed.has(fromClaude) ? fromClaude : null;
  const score = {};
  for (const file of filenames || []) {
    const matched = classifyFile(file, domainRules);
    if (matched) score[matched] = (score[matched] || 0) + 1;
  }
  const entries = Object.entries(score);
  if (entries.length === 0) return claudeDomain || FALLBACK_DOMAIN;
  const max = Math.max(...entries.map(([, count]) => count));
  const tied = entries.filter(([, count]) => count === max).map(([name]) => name);
  if (tied.length === 1) return tied[0];
  if (claudeDomain && tied.includes(claudeDomain)) return claudeDomain;
  return tied[0];
}

async function domainFromFiles(card, github, owner, repo, fromClaude) {
  const filenames = [];
  for (const pr of card.prs) {
    const files = await github.paginate(github.rest.pulls.listFiles, { owner, repo, pull_number: pr.number, per_page: 100 });
    for (const f of files) filenames.push(f.filename);
  }
  return resolveDomain(filenames, domains(), fromClaude);
}

const isTrustedAuthor = (login, authorAssociation, cfg) =>
  isTeamMember({ author: login || '', authorAssociation: authorAssociation || '', teamConfig: cfg });

const PR_FIELDS = 'number title body url createdAt mergedAt merged authorAssociation author { login }';

async function loadIssueCard(github, owner, repo, number) {
  const q = await github.graphql(
    `query($o: String!, $r: String!, $n: Int!) { repository(owner: $o, name: $r) { issue(number: $n) {
      number title body url createdAt closedAt authorAssociation author { login } assignees(first: 10) { nodes { login } }
      closedByPullRequestsReferences(first: 10, includeClosedPrs: true) { nodes { ${PR_FIELDS} } }
    } } }`,
    { o: owner, r: repo, n: number },
  );
  const issue = q.repository.issue;
  return { issue, prs: issue.closedByPullRequestsReferences.nodes.filter((pr) => pr.merged) };
}

async function loadPrCards(github, owner, repo, number) {
  const q = await github.graphql(
    `query($o: String!, $r: String!, $n: Int!) { repository(owner: $o, name: $r) { pullRequest(number: $n) {
      ${PR_FIELDS} closingIssuesReferences(first: 10) { nodes { number } }
    } } }`,
    { o: owner, r: repo, n: number },
  );
  const pr = q.repository.pullRequest;
  const issueNumbers = pr.closingIssuesReferences.nodes.map((n) => n.number);
  if (issueNumbers.length === 0) return [{ issue: null, prs: [pr] }];
  const cards = [];
  for (const n of issueNumbers) {
    const card = await loadIssueCard(github, owner, repo, n);
    if (pr.merged && !card.prs.some((p) => p.number === pr.number)) card.prs.push(pr);
    cards.push(card);
  }
  return cards;
}

const cardKey = ({ issue, prs }) => (issue || prs[0]).url;
const cardClosedAt = ({ issue, prs }) =>
  [issue?.closedAt, ...prs.map((p) => p.mergedAt)].filter(Boolean).sort().pop() || new Date().toISOString();

function contextHeader() {
  const domainList = [...new Set([...Object.keys(domains()), FALLBACK_DOMAIN])];
  return [
    '# 트러블슈팅 기록 작성 자료',
    '',
    '아래 이슈·PR·커밋·코드 변경을 읽고, 카드마다 트러블슈팅 기록을 한국어로 써 주세요. 읽는 사람은 같은 팀 개발자입니다.',
    `결과는 이 저장소 루트의 \`${WRITTEN_FILE}\` 파일에 JSON으로만 써 주세요. 다른 파일은 만들거나 고치지 마세요.`,
    '',
    '형식(카드 키는 아래 "카드 키" 값 그대로, 값 안에서는 마크다운 목록·코드 블록을 써도 됩니다):',
    '```json',
    '{ "<카드 키>": {',
    '  "environment": "OS·런타임·프레임워크 등 한 줄",',
    '  "tech": "관련 기술 한 줄",',
    '  "symptom": "어떤 상황에서 무엇이 잘못 보였는지",',
    '  "reproduce": "재현 순서(번호 목록)",',
    '  "error_log": "에러 메시지·로그를 그대로, 자료에 없으면 빈 문자열",',
    '  "attempts": ["시도한 것과 결과 1", "..."],',
    '  "root_cause": "근본 원인 2~4문장",',
    '  "solution": "최종 해결 방법을 단계별로",',
    '  "core_code": "핵심 변경 코드와 설명 주석, 코드 변경이 있으면 반드시 작성하고 없으면 빈 문자열",',
    '  "lessons": ["배운 점·개선 사항 1", "..."],',
    '  "summary": "문제와 해결을 2~3문장으로",',
    '  "references": ["자료에 실제로 나온 참고 문서·링크 1", "..."],',
    `  "domain": "가장 관련 있는 도메인 하나 (${domainList.join(' / ')} 중에서 그대로)"`,
    '} }',
    '```',
    '- domain 분류 기준: GitHub Actions·스크립트·템플릿·훅은 "워크플로", 빌드·YAML·DB 마이그레이션·코드스타일·테스트 환경 설정은 "설정", Docker·배포(deploy.yml)·AWS·Nginx·모니터링은 "인프라", 여러 도메인 공통 코드(예외·로깅·BaseEntity 등)는 "공통", 개별 기능은 해당 도메인으로 고르세요.',
    '- 자료에 근거가 없는 내용은 지어내지 말고, 추측이면 "(추정)"이라고 붙여 주세요. 모르면 빈 문자열로 두세요.',
    '- references에는 외부 문서나 다른 이슈·PR만 넣어 주세요. 카드의 원본 이슈·PR은 자동으로 붙으니 넣지 마세요.',
    '- core_code는 핵심 부분만 1~3곳 골라, 곳마다 "`파일 경로`: 어떤 상황이었는지 한 줄" 아래에 코드 블록 하나를 두고 그 안을 "수정 전"과 "수정 후"로 나눠 주세요.',
    '- 코드는 아래 변경 파일의 diff에 있는 그대로 옮기고 설명 주석만 덧붙여 주세요. 주석에는 그 줄이 어떤 상황에서 왜 문제였는지, 어떻게 바뀌었는지를 짧게 써 주세요.',
    '- 주석은 그 언어의 형식을 써 주세요(YAML·셸·Python은 #, Java·JavaScript는 //, SQL은 --). JSON처럼 주석을 쓸 수 없는 형식은 코드 블록 위에 설명해 주세요.',
    '- 비밀번호·토큰·API 키처럼 보이는 값은 옮기지 말고 ***로 가려 주세요.',
    '- attempts는 PR 커밋·본문에 드러난 시도 순서대로, 근거가 없으면 최종 해결 방법 한 줄만 써 주세요.',
    '',
  ];
}

async function appendCardContext(contextMd, { issue, prs }, github, owner, repo) {
  contextMd.push(`## 카드 키: ${cardKey({ issue, prs })}`, '');
  if (issue) contextMd.push(`### 이슈 #${issue.number} ${issue.title}`, '', withoutBranchKeyword(issue.body) || '(본문 없음)', '');
  let diffBudget = DIFF_LIMIT;
  for (const pr of prs) {
    contextMd.push(`### PR #${pr.number} ${pr.title}`, '', pr.body || '(본문 없음)', '');
    const commits = await github.paginate(github.rest.pulls.listCommits, { owner, repo, pull_number: pr.number, per_page: 100 });
    contextMd.push('커밋:', ...commits.map((c) => `- ${c.commit.message.split('\n')[0]}`), '');
    const files = await github.paginate(github.rest.pulls.listFiles, { owner, repo, pull_number: pr.number, per_page: 100 });
    pr.diffs = files.filter((f) => f.patch).map(({ filename, patch }) => ({ filename, patch }));
    for (const f of files) {
      const patch = (f.patch || '').slice(0, Math.max(0, diffBudget));
      diffBudget -= patch.length;
      contextMd.push(`변경 파일: ${f.filename} (+${f.additions} -${f.deletions})`, ...(patch ? ['```diff', patch, '```'] : []), '');
    }
  }
}

async function loadCategory(github, owner, repo) {
  const q = await github.graphql(
    `query($o: String!, $r: String!) { repository(owner: $o, name: $r) { id
      discussionCategories(first: 50) { nodes { id name } } } }`,
    { o: owner, r: repo },
  );
  const category = q.repository.discussionCategories.nodes.find((c) => c.name.toLowerCase().includes(CATEGORY.toLowerCase()));
  if (!category) throw new Error(`디스커션 카테고리 "${CATEGORY}"가 없어요. 저장소 Discussions에서 먼저 만들어 주세요.`);
  return { repositoryId: q.repository.id, categoryId: category.id };
}

async function findDiscussion(github, owner, repo, categoryId, key) {
  let after = null;
  for (;;) {
    const q = await github.graphql(
      `query($o: String!, $r: String!, $c: ID!, $a: String) { repository(owner: $o, name: $r) {
        discussions(first: 100, after: $a, categoryId: $c) { nodes { id url body } pageInfo { hasNextPage endCursor } } } }`,
      { o: owner, r: repo, c: categoryId, a: after },
    );
    const page = q.repository.discussions;
    const hit = page.nodes.find((d) => d.body.includes(MARKER(key)));
    if (hit) return hit;
    if (!page.pageInfo.hasNextPage) return null;
    after = page.pageInfo.endCursor;
  }
}

async function loadResyncCards(github, owner, repo, body) {
  const key = (body || '').match(/<!-- ts-source: (\S+) -->/)?.[1];
  const source = key?.match(new RegExp(`^https://github\\.com/${owner}/${repo}/(issues|pull)/(\\d+)$`, 'i'));
  if (!source) return [];
  const number = Number(source[2]);
  const cards =
    source[1] === 'issues'
      ? [await loadIssueCard(github, owner, repo, number)]
      : await loadPrCards(github, owner, repo, number);
  return cards.filter((card) => cardKey(card) === key);
}

async function loadEventCards(github, context) {
  const { owner, repo } = context.repo;
  if (context.eventName === 'discussion') return loadResyncCards(github, owner, repo, context.payload.discussion.body);
  if (context.eventName === 'issues') return [await loadIssueCard(github, owner, repo, context.payload.issue.number)];
  return loadPrCards(github, owner, repo, context.payload.pull_request.number);
}

const isResync = (context) => context.payload.action === 'labeled';

function blockedReason({ eventName, payload }) {
  if (eventName === 'issues' && payload.action === 'labeled' && payload.issue.state !== 'closed') return '이슈가 완료로 닫혀 있어야';
  if (eventName === 'pull_request' && payload.action === 'labeled' && !payload.pull_request.merged) return 'PR이 머지돼 있어야';
  return null;
}

async function prepare({ github, context, core }) {
  const { owner, repo } = context.repo;
  const cfg = teamConfig();
  const eventTarget =
    context.eventName === 'discussion'
      ? context.payload.discussion
      : context.eventName === 'issues'
        ? context.payload.issue
        : context.payload.pull_request;
  const isBotDiscussion = context.eventName === 'discussion' && eventTarget?.user?.type === 'Bot';
  const senderLogin = context.payload.sender?.login || '';
  const eventAllowed = isBotDiscussion
    ? isTrustedAuthor(senderLogin, '', cfg)
    : isTrustedAuthor(eventTarget?.user?.login, eventTarget?.author_association, cfg);
  if (!eventAllowed) {
    const who = isBotDiscussion ? senderLogin : eventTarget?.user?.login;
    const assoc = isBotDiscussion ? 'BOT_DISCUSSION_SENDER' : eventTarget?.author_association || 'NONE';
    core.info(`외부 작성자(${who || 'unknown'}, ${assoc}) 이벤트라 트러블슈팅 자동 작성을 건너뜁니다.`);
    core.setOutput('is_team_member', 'false');
    core.setOutput('need_write', 'false');
    return;
  }
  core.setOutput('is_team_member', 'true');

  const blocked = blockedReason(context);
  if (blocked) {
    core.setFailed(`${blocked} 다시 반영할 수 있어요. 조건을 맞춘 뒤 ${RESYNC_LABEL} 라벨을 뗐다가 다시 달아 주세요.`);
    core.setOutput('need_write', 'false');
    return;
  }
  const cards = await loadEventCards(github, context);
  if (context.eventName === 'discussion' && cards.length === 0) {
    core.setFailed('원본 이슈·PR을 찾지 못했어요. 자동으로 작성된 트러블슈팅 글만 다시 작성할 수 있어요.');
  }

  const contextMd = contextHeader();
  const out = [];
  for (const card of cards) {
    const untrustedIssue = card.issue && !isTrustedAuthor(card.issue.author?.login, card.issue.authorAssociation, cfg);
    const untrustedPr = card.prs.some((p) => !isTrustedAuthor(p.author?.login, p.authorAssociation, cfg));
    if (untrustedIssue || untrustedPr) {
      core.info(`외부 작성자의 이슈·PR이 포함돼 건너뜁니다: ${cardKey(card)}`);
      continue;
    }
    if (!card.issue?.closedAt && !card.prs.some((p) => p.merged)) {
      core.warning(`아직 해결되지 않아 건너뜁니다: ${cardKey(card)}`);
      continue;
    }
    out.push({ ...card, key: cardKey(card), closedAt: cardClosedAt(card) });
    await appendCardContext(contextMd, card, github, owner, repo);
  }
  fs.writeFileSync(CARDS_FILE, JSON.stringify(out));
  fs.writeFileSync(CONTEXT_FILE, contextMd.join('\n'));
  core.setOutput('need_write', String(out.length > 0));
}

function codeChanges(prs) {
  const blocks = [];
  let left = CODE_LINE_LIMIT;
  let omitted = false;
  for (const f of prs.flatMap((pr) => pr.diffs || [])) {
    const lines = f.patch.split('\n');
    const shown = lines.slice(0, left).map((l) => (l.length > 200 ? `${l.slice(0, 200)}…` : l));
    left -= shown.length;
    if (shown.length < lines.length) omitted = true;
    if (shown.length) blocks.push(`**${f.filename}**`, '````diff', ...shown, '````', '');
  }
  if (blocks.length === 0) return '';
  return [...blocks, ...(omitted ? ['(길어서 일부만 표시했어요. 전체 변경은 PR에서 확인해 주세요)'] : [])].join('\n');
}

function codeSection(prs, coreCode) {
  const core = typeof coreCode === 'string' ? coreCode.trim() : '';
  if (core) return ['', '## 핵심 코드', core];
  const diff = codeChanges(prs);
  return diff ? ['', '## 변경 코드', diff] : [];
}

function extraReferences(references, sources) {
  if (!Array.isArray(references)) return [];
  const urls = sources.map((s) => s.url.toLowerCase());
  const mentionsSource = new RegExp(`(^|PR|[^\\w/&-])#(${sources.map((s) => s.number).join('|')})(?!\\d)`);
  return [...new Set(references.filter((r) => typeof r === 'string').map((r) => r.replace(/^\s*-\s+/, '').trim()))].filter((text) => {
    if (!text) return false;
    const links = (text.match(/https?:\/\/[^\s)\]>]+/g) || []).map((link) => link.replace(/[.,]+$/, '').toLowerCase());
    if (links.some((link) => !urls.includes(link))) return true;
    return links.length === 0 && !mentionsSource.test(text);
  });
}

function buildBody({ issue, prs, key, closedAt }, written) {
  const userNames = names();
  const base = issue || prs[0];
  const people = [...new Set([...prs.map((p) => p.author?.login), ...(issue?.assignees?.nodes || []).map((a) => a.login)].filter(Boolean))];
  const solver = people.map((login) => userNames[login] || login).join(', ') || '-';
  const list = (items, numbered) =>
    Array.isArray(items) && items.length ? items.map((t, i) => `${numbered ? `${i + 1}.` : '-'} ${t}`).join('\n') : '-';
  const raw = (text) => (text || '').replace(/<!--[\s\S]*?-->/g, '').trim() || '-';
  const [firstShot, ...restShots] = [...images(issue?.body), ...prs.flatMap((p) => images(p.body))];
  const cover =
    firstShot ||
    `<img src="https://github.com/${process.env.GITHUB_REPOSITORY}/blob/develop/.github/assets/troubleshooting-cover.png?raw=true" alt="트러블슈팅" width="100%">`;
  const w = written || {};

  return [
    cover,
    '',
    `> 🔧 이슈·PR을 바탕으로 자동 작성된 트러블슈팅 기록이에요.${written ? '' : ' (요약 없이 원문으로 작성됨)'}`,
    '',
    '| 항목 | 내용 |',
    '|---|---|',
    `| 발생일 | ${kstDate(base.createdAt)} |`,
    `| 해결일 | ${kstDate(closedAt)} |`,
    `| 해결 소요 시간 | ${duration(base.createdAt, closedAt)} |`,
    `| 해결한 사람 | ${solver} |`,
    `| 환경 | ${w.environment || '-'} |`,
    `| 관련 기술 | ${w.tech || '-'} |`,
    '',
    '## 문제 상황',
    '### 증상',
    w.symptom || raw(withoutBranchKeyword(issue?.body)),
    '### 재현 방법',
    w.reproduce || '-',
    '### 에러 메시지 / 로그',
    w.error_log ? ['```txt', w.error_log, '```'].join('\n') : '-',
    '',
    '## 원인 분석',
    '### 시도한 것들',
    list(w.attempts, true),
    '### 근본 원인',
    w.root_cause || '-',
    '',
    '## 해결 방법',
    w.solution || (prs.length ? prs.map((p) => `### PR #${p.number} ${p.title}\n${raw(p.body)}`).join('\n\n') : '(연결된 PR 없음)'),
    ...codeSection(prs, w.core_code),
    ...(restShots.length ? ['', '## 스크린샷', ...restShots] : []),
    '',
    '## 배운 점 및 개선 사항',
    list(w.lessons),
    '',
    '## 전체 요약',
    w.summary || `- 문제: ${cleanTitle(base.title)}`,
    '',
    '## 참고 자료',
    ...extraReferences(w.references, [...(issue ? [issue] : []), ...prs]).map((r) => `- ${r}`),
    ...(issue ? [`- 이슈 #${issue.number}`] : []),
    ...prs.map((p) => `- PR #${p.number}`),
    '',
    MARKER(key),
  ].join('\n');
}

const SUMMARY_FAILED = '- AI 요약 실패, 원문으로 반영';

const createdMessage = (url, summaryFailed) =>
  [`🔧 트러블슈팅 기록을 디스커션에 올렸어요: ${url}`, ...(summaryFailed ? [SUMMARY_FAILED] : [])].join('\n');

const resyncMessage = (url, { now, count }, summaryFailed) =>
  [`🔧 트러블슈팅 글 재연동이 완료됐어요: ${url}`, `- 마지막 반영: ${now} (재연동 ${count}회)`, ...(summaryFailed ? [SUMMARY_FAILED] : [])].join('\n');

async function commentLink(github, owner, repo, number, message, keepExisting) {
  const body = `${COMMENT_MARKER}\n${message}`;
  const comments = await github.paginate(github.rest.issues.listComments, { owner, repo, issue_number: number, per_page: 100 });
  const old = comments.find((c) => c.body?.includes(COMMENT_MARKER));
  if (!old) await github.rest.issues.createComment({ owner, repo, issue_number: number, body });
  else if (!keepExisting) await github.rest.issues.updateComment({ owner, repo, comment_id: old.id, body });
}

const syncRecordBody = ({ first, now, count, summaryFailed }) =>
  [
    SYNC_MARKER,
    '🔧 트러블슈팅 글 자동 작성됨',
    `- 처음 작성: ${first}`,
    ...(count ? [`- 마지막 반영: ${now} (재연동 ${count}회)`] : []),
    ...(summaryFailed ? [SUMMARY_FAILED] : []),
    '',
    `다시 작성하려면 이 디스커션이나 원본 이슈·PR에 \`${RESYNC_LABEL}\` 라벨을 붙여 주세요. 본문에 직접 고친 내용은 덮어써져요.`,
  ].join('\n');

async function addDiscussionComment(github, discussionId, body) {
  await github.graphql(
    `mutation($id: ID!, $b: String!) { addDiscussionComment(input: { discussionId: $id, body: $b }) { comment { id } } }`,
    { id: discussionId, b: body },
  );
}

async function recordResync(github, discussionId, summaryFailed) {
  const q = await github.graphql(
    `query($id: ID!) { node(id: $id) { ... on Discussion { createdAt comments(first: 100) { nodes { id body author { __typename } } } } } }`,
    { id: discussionId },
  );
  const old = q.node.comments.nodes.find((c) => c.author?.__typename === 'Bot' && c.body.startsWith(SYNC_MARKER));
  const record = {
    first: old?.body.match(/^- 처음 작성: (.+)$/m)?.[1] || kstDateTime(q.node.createdAt),
    now: kstDateTime(Date.now()),
    count: Number(old?.body.match(/\(재연동 (\d+)회\)/)?.[1] || 0) + 1,
  };
  const body = syncRecordBody({ ...record, summaryFailed });
  if (!old) await addDiscussionComment(github, discussionId, body);
  else {
    await github.graphql(
      `mutation($id: ID!, $b: String!) { updateDiscussionComment(input: { commentId: $id, body: $b }) { comment { id } } }`,
      { id: old.id, b: body },
    );
  }
  return record;
}

async function rewriteDiscussion(github, discussionId, title, body, summaryFailed) {
  await github.graphql(
    `mutation($id: ID!, $t: String!, $b: String!) { updateDiscussion(input: { discussionId: $id, title: $t, body: $b }) { discussion { id } } }`,
    { id: discussionId, t: title, b: body },
  );
  return recordResync(github, discussionId, summaryFailed);
}

async function write({ github, context, core }) {
  const { owner, repo } = context.repo;
  const cardsPath = process.env.TS_CARDS_PATH || CARDS_FILE;
  const writtenPath = process.env.TS_WRITTEN_PATH || WRITTEN_FILE;
  const cards = JSON.parse(fs.readFileSync(cardsPath, 'utf8'));
  let written = {};
  try {
    written = JSON.parse(fs.readFileSync(writtenPath, 'utf8'));
  } catch {
    core.warning('Claude 요약이 없어 이슈·PR 원문으로 작성합니다.');
  }
  const target = context.eventName === 'discussion' ? context.payload.discussion : null;
  const category = target ? null : await loadCategory(github, owner, repo);
  const resync = isResync(context);

  for (const card of cards) {
    const base = card.issue || card.prs[0];
    const fromClaude = written[card.key]?.domain;
    const domain = await domainFromFiles(card, github, owner, repo, fromClaude);
    const title = `[${domain}] ${cleanTitle(base.title)}`;
    const body = buildBody(card, written[card.key]);
    const summaryFailed = !written[card.key];
    let url;
    let record = null;
    let kept = false;
    if (target) {
      url = target.html_url;
      record = await rewriteDiscussion(github, target.node_id, title, body, summaryFailed);
      core.info(`글을 다시 작성: ${url}`);
    } else {
      const { repositoryId, categoryId } = category;
      const existing = await findDiscussion(github, owner, repo, categoryId, card.key);
      if (existing && resync) {
        url = existing.url;
        record = await rewriteDiscussion(github, existing.id, title, body, summaryFailed);
        core.info(`글을 다시 작성: ${url}`);
      } else if (existing) {
        url = existing.url;
        kept = true;
        core.info(`이미 있는 글이라 그대로 둡니다 (다시 쓰려면 ${RESYNC_LABEL} 라벨): ${url}`);
      } else {
        const r = await github.graphql(
          `mutation($r: ID!, $c: ID!, $t: String!, $b: String!) { createDiscussion(input: { repositoryId: $r, categoryId: $c, title: $t, body: $b }) { discussion { id url } } }`,
          { r: repositoryId, c: categoryId, t: title, b: body },
        );
        url = r.createDiscussion.discussion.url;
        await addDiscussionComment(github, r.createDiscussion.discussion.id, syncRecordBody({ first: kstDateTime(Date.now()), summaryFailed }));
        core.info(`새 글 작성: ${url}`);
      }
    }
    const message = record ? resyncMessage(url, record, summaryFailed) : createdMessage(url, !kept && summaryFailed);
    const numbers = [...(card.issue ? [card.issue.number] : []), ...card.prs.map((p) => p.number)];
    for (const number of numbers) await commentLink(github, owner, repo, number, message, kept);
  }

  if (target) {
    await github.graphql(
      `mutation($id: ID!, $labels: [ID!]!) { removeLabelsFromLabelable(input: { labelableId: $id, labelIds: $labels }) { clientMutationId } }`,
      { id: target.node_id, labels: [context.payload.label.node_id] },
    );
  } else if (resync) {
    const number = context.payload.issue?.number || context.payload.pull_request?.number;
    await github.rest.issues.removeLabel({ owner, repo, issue_number: number, name: context.payload.label.name });
  }
}

module.exports = { prepare, write, matchesRule, classifyFile, resolveDomain };
