const fs = require('fs');

const AUTHOR_PREFIX = '✍️ 작성자: ';
const SOLVER_PREFIX = '👥 해결한 사람: ';
const HEADINGS = { domain: '🗂️ 도메인', solvers: '👥 해결한 사람', date: '📆 발생일', symptom: '🚨 증상' };
const TITLE_LIMIT = 60;

const kstDateTime = (time) => new Date(new Date(time).getTime() + 9 * 3600 * 1000).toISOString().slice(0, 16).replace('T', ' ');

function displayName(login) {
  try {
    return JSON.parse(fs.readFileSync('.github/team.json', 'utf8')).names?.[login] || login;
  } catch {
    return login;
  }
}

function firstLine(lines, heading) {
  const start = lines.findIndex((line) => line.trim() === `### ${heading}`);
  if (start < 0) return { index: -1, text: '' };
  for (let index = start + 1; index < lines.length && !lines[index].startsWith('### '); index += 1) {
    const text = lines[index].trim();
    if (text && !/^(```|<!--)/.test(text) && !/^([-*+]|\d+\.)$/.test(text)) return { index, text };
  }
  return { index: -1, text: '' };
}

function takeSection(lines, heading) {
  const value = firstLine(lines, heading);
  const start = lines.findIndex((line) => line.trim() === `### ${heading}`);
  if (start < 0) return '';
  let end = value.index < 0 ? start + 1 : value.index + 1;
  while (end < lines.length && !lines[end].trim()) end += 1;
  lines.splice(start, end - start);
  return ['_No response_', 'None'].includes(value.text) ? '' : value.text;
}

const plain = (text) =>
  text
    .replace(/!\[[^\]]*\]\([^)]*\)|<[^>]+>/g, '')
    .replace(/\[([^\]]*)\]\([^)]*\)/g, '$1')
    .replace(/^(#{1,6}|>|[-*+]|\d+\.)\s+/, '')
    .replace(/\*\*|`/g, '')
    .trim();

const shorten = (text) => {
  const chars = [...text];
  return chars.length > TITLE_LIMIT ? `${chars.slice(0, TITLE_LIMIT - 1).join('')}…` : text;
};

function buildUpdate({ title, body, createdAt, author }, placeholder) {
  const lines = (body || '').replace(/\r\n/g, '\n').split('\n');
  const createdLabel = kstDateTime(createdAt);
  const addAuthor = !lines.some((line) => line.startsWith(AUTHOR_PREFIX));
  const header = addAuthor
    ? [`${AUTHOR_PREFIX}${author}`, `${SOLVER_PREFIX}${takeSection(lines, HEADINGS.solvers) || author}`, '']
    : [];
  const date = firstLine(lines, HEADINGS.date);
  if (date.text === '_No response_') lines[date.index] = createdLabel;

  let nextTitle = title;
  if (title.trim() === placeholder) {
    const domain = firstLine(lines, HEADINGS.domain).text;
    const symptom = firstLine(lines, HEADINGS.symptom).text;
    const summary = symptom === '_No response_' ? '' : plain(symptom);
    const prefix = domain && domain !== '_No response_' && domain !== 'None' ? domain : '공통';
    nextTitle = `[${prefix}] ${summary ? shorten(summary) : `${createdLabel.slice(0, 10)} 트러블슈팅`}`;
  }

  const nextBody = [...header, ...lines].join('\n');
  const changed = nextTitle !== title || date.text === '_No response_' || addAuthor;
  return { changed, title: nextTitle, body: nextBody };
}

async function organize({ github, context, core }) {
  const discussion = context.payload.discussion;
  const next = buildUpdate(
    { title: discussion.title, body: discussion.body, createdAt: discussion.created_at, author: displayName(discussion.user.login) },
    process.env.PLACEHOLDER_TITLE,
  );
  if (!next.changed) {
    core.info('제목·발생일·작성자·해결한 사람이 채워져 있어 건너뜁니다.');
    return;
  }
  await github.graphql(
    `mutation($id: ID!, $t: String!, $b: String!) { updateDiscussion(input: { discussionId: $id, title: $t, body: $b }) { discussion { id } } }`,
    { id: discussion.node_id, t: next.title, b: next.body },
  );
}

module.exports = { buildUpdate, organize };
