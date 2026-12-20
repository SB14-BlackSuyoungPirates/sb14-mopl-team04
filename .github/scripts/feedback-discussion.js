'use strict';

const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토'];
const KST_OFFSET_MS = 9 * 60 * 60 * 1000;

const DATE_HEADINGS = ['📆 일시', '📆 날짜·시간'];
const ROUND_HEADINGS = ['🔢 회차'];

const PLACEHOLDER_TITLE_PATTERNS = [
  /^제목을 수정하지\s*않으면.*자동\s*제목으로 채워집니다\.?$/,
  /^\[[0-9]{2}\.1N\.NN\([^)]+\)\]\s*N회차\s*:?\s*$/,
];

const ALREADY_DATED_TITLE = /^\[(?:\d{2}|\d{4})[.-]?\d{2}[.-]?\d{2}\([^)]+\)\]/;

function pad2(n) {
  return String(n).padStart(2, '0');
}

function getKstParts(isoString) {
  const ms = Date.parse(isoString);
  if (Number.isNaN(ms)) {
    throw new Error(`Invalid createdAt timestamp: ${isoString}`);
  }
  const d = new Date(ms + KST_OFFSET_MS);
  return {
    year: d.getUTCFullYear(),
    month: d.getUTCMonth() + 1,
    day: d.getUTCDate(),
    weekday: WEEKDAYS[d.getUTCDay()],
    hour: d.getUTCHours(),
    minute: d.getUTCMinutes(),
  };
}

function extractSectionValue(body, headings) {
  const lines = String(body || '').replace(/\r/g, '').split('\n');
  let active = false;
  const collected = [];

  for (const line of lines) {
    const headingMatch = line.match(/^#{1,6}\s+(.+?)\s*$/);
    if (headingMatch) {
      if (active) break;
      if (headings.includes(headingMatch[1].trim())) {
        active = true;
      }
      continue;
    }
    if (active) {
      const trimmed = line.trim();
      if (trimmed) collected.push(trimmed);
    }
  }

  const value = collected.join(' ').trim();
  if (!value || value === '_No response_') return '';
  return value;
}

function parseDateOverride(raw) {
  if (!raw) return null;
  const match =
    raw.match(/(?:^|[^\d])((?:20)?\d{2})[.\-/](\d{1,2})[.\-/](\d{1,2})(?!\d)/) ||
    raw.match(/(?:^|[^\d])((?:20)?\d{2})\s*년\s*(\d{1,2})\s*월\s*(\d{1,2})\s*일/) ||
    raw.match(/(?:^|[^\d])(20\d{2})(\d{2})(\d{2})(?!\d)/) ||
    raw.match(/(?:^|[^\d])(\d{2})(\d{2})(\d{2})(?!\d)/);
  if (!match) return null;

  let year = Number(match[1]);
  if (year < 100) year += 2000;
  const month = Number(match[2]);
  const day = Number(match[3]);
  if (month < 1 || month > 12 || day < 1 || day > 31) return null;

  const check = new Date(Date.UTC(year, month - 1, day));
  if (
    check.getUTCFullYear() !== year ||
    check.getUTCMonth() + 1 !== month ||
    check.getUTCDate() !== day
  ) {
    return null;
  }

  return {
    year,
    month,
    day,
    weekday: WEEKDAYS[check.getUTCDay()],
  };
}

function normalizeRound(raw) {
  if (!raw) return '';
  const cleaned = raw.trim();
  if (!cleaned || /^n회차$/i.test(cleaned)) return '';
  const numOnly = cleaned.match(/^(\d+)$/);
  if (numOnly) return `${numOnly[1]}회차`;
  return cleaned;
}

function formatTitleDate({ year, month, day, weekday }) {
  return `[${pad2(year % 100)}.${pad2(month)}.${pad2(day)}(${weekday})]`;
}

function formatBodyDateTime({ year, month, day, weekday, hour, minute }) {
  return `${year}-${pad2(month)}-${pad2(day)} (${weekday}) ${pad2(hour)}:${pad2(minute)}`;
}

function isPlaceholderTitle(title) {
  const trimmed = String(title || '').trim();
  if (!trimmed) return true;
  return PLACEHOLDER_TITLE_PATTERNS.some((re) => re.test(trimmed));
}

function buildTitle({ categorySlug, currentTitle, body, createdAt }) {
  const trimmedTitle = String(currentTitle || '').trim();
  if (ALREADY_DATED_TITLE.test(trimmedTitle)) {
    return { title: trimmedTitle, changed: false };
  }

  const createdKst = getKstParts(createdAt);
  const dateRaw = extractSectionValue(body, DATE_HEADINGS);
  const dateParts = parseDateOverride(dateRaw) || createdKst;
  const dateTag = formatTitleDate(dateParts);

  let baseLabel;
  if (categorySlug === 'i-instructor-feedback') {
    baseLabel = `${dateTag} 강사님 피드백`;
  } else if (categorySlug === 'h-mentoring') {
    const round = normalizeRound(extractSectionValue(body, ROUND_HEADINGS));
    baseLabel = round ? `${dateTag} ${round} 멘토링` : `${dateTag} 멘토링`;
  } else {
    return { title: trimmedTitle, changed: false };
  }

  let nextTitle;
  if (isPlaceholderTitle(trimmedTitle)) {
    nextTitle = baseLabel;
  } else {
    // 사용자가 "강사님 피드백 : 주제" 또는 "멘토링 : 주제"처럼 앞 문구를 중복 입력한 경우 정리
    const topic = trimmedTitle
      .replace(/^(?:강사님\s*피드백|(?:\d+회차\s*)?멘토링)\s*[:：-]\s*/, '')
      .trim();
    nextTitle = topic ? `${baseLabel} : ${topic}` : baseLabel;
  }

  return { title: nextTitle, changed: nextTitle !== currentTitle };
}

function fillEmptyDateField(body, createdAt) {
  const normalized = String(body || '').replace(/\r/g, '');
  const lines = normalized.split('\n');
  const fillValue = formatBodyDateTime(getKstParts(createdAt));
  let inDate = false;
  let filled = false;

  const out = lines.map((line) => {
    const headingMatch = line.match(/^#{1,6}\s+(.+?)\s*$/);
    if (headingMatch) {
      inDate = DATE_HEADINGS.includes(headingMatch[1].trim());
      return line;
    }
    if (inDate && !filled && line.trim() === '_No response_') {
      filled = true;
      return fillValue;
    }
    return line;
  });

  return { body: out.join('\n'), changed: filled };
}

function addSectionDividers(body) {
  const normalized = String(body || '').replace(/\r/g, '');
  const lines = normalized.split('\n');
  const out = [];
  let inCode = false;
  let lastNonEmpty = '';
  let changed = false;

  for (const line of lines) {
    if (/^```/.test(line)) inCode = !inCode;
    if (!inCode && /^### (📝|📑) /.test(line) && lastNonEmpty !== '---') {
      out.push('---', '');
      changed = true;
    }
    out.push(line);
    if (line.trim() !== '') {
      lastNonEmpty = line.trim();
    }
  }

  return { body: out.join('\n'), changed };
}

function formatDiscussion({ categorySlug, currentTitle, body, createdAt }) {
  const titleResult = buildTitle({ categorySlug, currentTitle, body, createdAt });
  const dateResult = fillEmptyDateField(body, createdAt);
  const dividerResult = addSectionDividers(dateResult.body);
  const normalizedOriginal = String(body || '').replace(/\r/g, '');

  return {
    title: titleResult.title,
    titleChanged: titleResult.changed,
    body: dividerResult.body,
    bodyChanged: dividerResult.body !== normalizedOriginal,
  };
}

module.exports = {
  getKstParts,
  extractSectionValue,
  parseDateOverride,
  normalizeRound,
  buildTitle,
  fillEmptyDateField,
  addSectionDividers,
  formatDiscussion,
};
