'use strict';

const fs = require('fs');
const path = require('path');

const MAX_BULLETS = 2;
const MAX_BULLET_WIDTH = 88;
const MAX_PROSE_WIDTH = 160;
const MAX_TITLE_CHARS = 256;
const MAX_DESCRIPTION_CHARS = 4000;
const MAX_ISSUES = 3;
const COLOR_OPEN = 3447003;
const COLOR_MERGE = 5763719;

const SUMMARY_HEADING_RE = /작업\s*내용|요약|개요|설명|summary/i;
const CHANGES_HEADING_RE = /주요\s*변경|변경\s*사항|changes/i;
const ISSUE_HEADING_RE = /관련\s*이슈|related\s*issue/i;

const SKIP_LINE_RE = [
  /^[-*+]\s*\[[ xX]\]/,
  /^\|.*\|$/,
  /^[-*_]{3,}$/,
  /^(?:close[sd]?|fix(?:e[sd])?|resolve[sd]?|related|refs?)\s*:?\s*#(?:\d+|이슈번호)/i,
  /^[-*+]\s*(?:close[sd]?|fix(?:e[sd])?|resolve[sd]?|related|refs?)\s*:?\s*#(?:\d+|이슈번호)/i,
  /Generated with \[Claude Code\]/i,
  /중점적으로 봐줬으면 하는 부분/,
  /이번 PR이 어떤 변경을 하는지/,
  /branch\s*keyword/i,
];

function loadNames(teamPath = path.join('.github', 'team.json')) {
  try {
    const parsed = JSON.parse(fs.readFileSync(teamPath, 'utf8'));
    return parsed && typeof parsed.names === 'object' ? parsed.names : {};
  } catch {
    return {};
  }
}

function displayName(login, names) {
  if (!login) return 'unknown';
  return (names && names[login]) || login;
}

function truncate(text, maxChars) {
  const chars = [...String(text || '')];
  if (chars.length <= maxChars) return chars.join('');
  return `${chars.slice(0, Math.max(0, maxChars - 1)).join('').trimEnd()}…`;
}

function charWidth(ch) {
  const code = ch.codePointAt(0);
  if (code <= 0x7f) return 1;
  if (code >= 0x1100) return 2;
  return 1;
}

function truncateWidth(text, maxWidth) {
  let width = 0;
  let out = '';
  for (const ch of String(text || '')) {
    const w = charWidth(ch);
    if (width + w > maxWidth) {
      let cut = out.trimEnd();
      const lastSpace = cut.lastIndexOf(' ');
      if (lastSpace >= cut.length * 0.6) cut = cut.slice(0, lastSpace);
      return `${cut.replace(/[,:·(\[\-]+$/, '').trimEnd()}…`;
    }
    out += ch;
    width += w;
  }
  return out;
}

function stripComments(body) {
  return String(body || '').replace(/\r\n?/g, '\n').replace(/<!--[\s\S]*?-->/g, '');
}

function sanitizePlain(line) {
  return String(line || '')
    .trim()
    .replace(/!\[[^\]]*\]\([^)]*\)/g, '')
    .replace(/<[^>]+>/g, '')
    .replace(/\[([^\]]+)\]\([^)]*\)/g, '$1')
    .replace(/^>\s*/, '')
    .replace(/^(?:[-*+•]|\d+\.)\s+/, '')
    .replace(/(\*\*|__|~~|`)/g, '')
    .replace(/(?:^|\s)(?:[\w.-]+\/)+([\w.-]+\.[a-z0-9]+)/gi, (m, file) => (m.startsWith(' ') ? ` ${file}` : file))
    .replace(/:\s*$/, '')
    .replace(/\s+/g, ' ')
    .trim();
}

function isSkippable(rawLine) {
  const trimmed = rawLine.trim();
  if (!trimmed) return true;
  if (/^>\s*(?:⚠️|merge 되면|\d+\.\s)/.test(trimmed)) return true;
  return SKIP_LINE_RE.some((re) => re.test(trimmed));
}

function collectSectionLines(cleanBody, headingRe, { stopAtSubheading = true } = {}) {
  const lines = cleanBody.split('\n');
  let activeLevel = null;
  let inCode = false;
  const out = [];

  for (const line of lines) {
    const trimmed = line.trim();
    if (/^```/.test(trimmed)) {
      inCode = !inCode;
      continue;
    }
    if (inCode) continue;

    const heading = trimmed.match(/^(#{1,6})\s+(.+)$/);
    if (heading) {
      const level = heading[1].length;
      if (activeLevel !== null) {
        if (level <= activeLevel || (stopAtSubheading && level <= 3)) break;
        continue;
      }
      if (headingRe.test(heading[2])) activeLevel = level;
      continue;
    }

    if (activeLevel !== null) {
      if (/^[-*_]{3,}$/.test(trimmed) && out.length > 0) break;
      out.push(line);
    }
  }
  return out;
}

function extractBullets(rawLines, maxBullets = MAX_BULLETS) {
  const items = [];
  let expandChildren = false;

  for (const raw of rawLines) {
    if (isSkippable(raw)) continue;
    const m = raw.match(/^(\s*)(?:[-*+]|\d+\.)\s+(.+)$/);
    if (!m) continue;
    const isTop = m[1].length === 0;
    const rawText = m[2].trim();
    const cleaned = sanitizePlain(raw);
    if (!cleaned) continue;

    if (isTop) {
      const isFileHeader = rawText.endsWith(':') && !/[가-힣]/.test(cleaned);
      expandChildren = isFileHeader;
      if (!isFileHeader) items.push(cleaned);
    } else if (expandChildren) {
      items.push(cleaned);
    }
  }
  if (items.length === 0) return '';

  const shown = items.slice(0, maxBullets).map((item, idx) => {
    const extra = items.length - maxBullets;
    const suffix = idx === maxBullets - 1 && extra > 0 ? ` (외 ${extra}건)` : '';
    const limit = suffix ? Math.max(28, MAX_BULLET_WIDTH - 10) : MAX_BULLET_WIDTH;
    return `- ${truncateWidth(item, limit)}${suffix}`;
  });
  return shown.join('\n');
}

function extractSummary(body) {
  const clean = stripComments(body);
  if (!clean.trim()) return '';

  const changeLines = collectSectionLines(clean, CHANGES_HEADING_RE, { stopAtSubheading: false });
  const bullets = extractBullets(changeLines, MAX_BULLETS);
  if (bullets) return bullets;

  const summaryLines = collectSectionLines(clean, SUMMARY_HEADING_RE);
  const summaryBullets = extractBullets(summaryLines, MAX_BULLETS);
  if (summaryBullets) return summaryBullets;

  const prose = [];
  for (const raw of summaryLines) {
    if (isSkippable(raw)) continue;
    const cleaned = sanitizePlain(raw);
    if (cleaned) prose.push(cleaned);
    if (prose.length >= 2) break;
  }
  if (prose.length > 0) return truncateWidth(prose.join(' '), MAX_PROSE_WIDTH);

  const free = [];
  let inCode = false;
  for (const line of clean.split('\n')) {
    const trimmed = line.trim();
    if (/^```/.test(trimmed)) {
      inCode = !inCode;
      continue;
    }
    if (inCode || /^#{1,6}\s+/.test(trimmed) || isSkippable(line)) continue;
    const cleaned = sanitizePlain(line);
    if (cleaned) free.push(cleaned);
    if (free.length >= 2) break;
  }
  return free.length > 0 ? truncateWidth(free.join(' '), MAX_PROSE_WIDTH) : '';
}

function extractIssues(body, headBranch) {
  const clean = stripComments(body);
  const found = [];
  const add = (num) => {
    const n = String(num);
    if (n && !found.includes(n) && found.length < MAX_ISSUES) found.push(n);
  };

  for (const m of clean.matchAll(/\b(?:close[sd]?|fix(?:e[sd])?|resolve[sd]?|related|refs?)\s*:?\s*#(\d+)\b/gi)) {
    add(m[1]);
  }
  const issueSection = collectSectionLines(clean, ISSUE_HEADING_RE, { stopAtSubheading: false }).join('\n');
  for (const m of issueSection.matchAll(/#(\d+)\b/g)) {
    add(m[1]);
  }
  if (found.length === 0 && headBranch) {
    const bm = String(headBranch).match(/(?:^|\/)(?:[a-z]+-)?(\d+)(?:-|$)/i);
    if (bm) add(bm[1]);
  }
  return found;
}

function buildPayload({ mode = 'open', pr, repo, names = {} }) {
  const isMerge = mode === 'merge';
  const title = String(pr?.title || '').replace(/\r?\n/g, ' ').replace(/\s+/g, ' ').trim();
  const number = pr?.number;
  const url = pr?.html_url || '';
  const head = String(pr?.head?.ref || '').replace(/`/g, '');
  const base = String(pr?.base?.ref || '').replace(/`/g, '');
  const authorLogin = pr?.user?.login || '';
  const mergedByLogin = pr?.merged_by?.login || '';

  const authorName = displayName(authorLogin, names);
  const who =
    isMerge && mergedByLogin && mergedByLogin !== authorLogin
      ? `${authorName} (머지: ${displayName(mergedByLogin, names)})`
      : authorName;

  const issues = extractIssues(pr?.body, head);
  const prLink = number && url ? `[#${number}](${url})` : number ? `#${number}` : '-';
  const issueLinks =
    issues.length > 0 && repo
      ? issues.map((n) => `[#${n}](https://github.com/${repo}/issues/${n})`).join(', ')
      : '';

  const fields = [
    { name: '👤 작성자', value: `${who}\n\u200b`, inline: true },
    {
      name: issueLinks ? '🔗 PR · 이슈' : '🔗 PR',
      value: issueLinks ? `${prLink} · ${issueLinks}` : prLink,
      inline: true,
    },
  ];
  if (typeof pr?.changed_files === 'number' && typeof pr?.additions === 'number' && typeof pr?.deletions === 'number') {
    fields.push({
      name: '📊 변경',
      value: `${pr.changed_files}개 (+${pr.additions} -${pr.deletions})`,
      inline: true,
    });
  }
  if (head && base) {
    fields.push({
      name: '🌿 브랜치',
      value: `\`${head}\` → \`${base}\``,
      inline: false,
    });
  }

  const embed = {
    title: truncate(title, MAX_TITLE_CHARS),
    url,
    color: isMerge ? COLOR_MERGE : COLOR_OPEN,
    fields,
    footer: { text: 'Mopl Bot' },
  };
  const summary = extractSummary(pr?.body);
  if (summary) embed.description = `${truncate(summary, MAX_DESCRIPTION_CHARS)}\n\u200b`;

  const ts = isMerge ? pr?.merged_at : pr?.created_at;
  if (ts) embed.timestamp = ts;

  return {
    embeds: [embed],
    allowed_mentions: { parse: [] },
  };
}

function main() {
  const mode = process.env.NOTIFY_MODE || 'open';
  const repo = process.env.GITHUB_REPOSITORY || '';
  const prJsonPath = process.env.PR_JSON_PATH;
  const eventPath = process.env.GITHUB_EVENT_PATH;

  let pr;
  if (prJsonPath && fs.existsSync(prJsonPath) && fs.statSync(prJsonPath).size > 0) {
    pr = JSON.parse(fs.readFileSync(prJsonPath, 'utf8'));
  } else if (eventPath && fs.existsSync(eventPath)) {
    pr = JSON.parse(fs.readFileSync(eventPath, 'utf8')).pull_request;
  } else {
    throw new Error('PR JSON payload not found (PR_JSON_PATH / GITHUB_EVENT_PATH)');
  }

  const payload = buildPayload({ mode, pr, repo, names: loadNames() });
  process.stdout.write(JSON.stringify(payload));
}

if (require.main === module) {
  main();
}

module.exports = {
  loadNames,
  displayName,
  truncate,
  truncateWidth,
  extractSummary,
  extractIssues,
  buildPayload,
};
