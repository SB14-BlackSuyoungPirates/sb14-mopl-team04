#!/bin/bash
set -euo pipefail

BODY="$(cat)"
CLEAN="$(printf '%s\n' "$BODY" | tr -d '\r')"

FIELD_HEADINGS='📌 회의 종류|📆 회의 날짜(요일) · 회의 시간|😄 참여자 목록|⚠️ 특이사항|📝 댓글 양식 (복사해서 쓰세요)'

extract_heading() {
  local heading="$1"
  printf '%s\n' "$CLEAN" | awk -v h="$heading" -v fields="$FIELD_HEADINGS" '
    BEGIN { n = split(fields, list, "|"); for (i = 1; i <= n; i++) is_field[list[i]] = 1 }
    /^#+[[:space:]]*/ {
      title = $0; sub(/^#+[[:space:]]*/, "", title); sub(/[[:space:]]+$/, "", title)
      if (length(title) == length(h) && index(title, h) == 1) { capture = 1; next }
      if (capture && (title in is_field)) { capture = 0; next }
    }
    capture { print }
  '
}

MEETING_TYPE="$(extract_heading "📌 회의 종류" | sed '/^[[:space:]]*$/d' | head -1 | sed -E 's/^[[:space:]]+|[[:space:]]+$//g')"
if [[ "$MEETING_TYPE" != "데일리 스크럼" && "$MEETING_TYPE" != "팀 미팅" ]]; then
  MEETING_TYPE="데일리 스크럼"
fi

DATE_OVERRIDE="$(extract_heading "📆 회의 날짜(요일) · 회의 시간" | sed '/^[[:space:]]*$/d' | head -1 | sed -E 's/^[[:space:]]+|[[:space:]]+$//g')"
DATE_OVERRIDE="$(printf '%s' "$DATE_OVERRIDE" | sed -E 's/[[:space:]]+[0-9]{1,2}:[0-9]{2}$//; s/[[:space:]]*\([^)]*\)$//')"
if [[ "$DATE_OVERRIDE" =~ ^([0-9]{2})[.-]?([0-9]{2})[.-]?([0-9]{2})$ ]]; then
  DATE_OVERRIDE="20${BASH_REMATCH[1]}-${BASH_REMATCH[2]}-${BASH_REMATCH[3]}"
elif [[ ! "$DATE_OVERRIDE" =~ ^[0-9]{4}-[0-9]{2}-[0-9]{2}$ ]]; then
  DATE_OVERRIDE=""
fi

jq -n --arg date_override "$DATE_OVERRIDE" --arg meeting_type "$MEETING_TYPE" \
  '{date_override: $date_override, meeting_type: $meeting_type}'
