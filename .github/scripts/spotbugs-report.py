import os
import re
from urllib.parse import quote
import xml.etree.ElementTree as ET

REPORT = "build/reports/spotbugs/main.xml"
MAX_ROWS_MINE = 100
MAX_ROWS_OLD = 50
MAX_BODY = 60000

PRIORITY_LABEL = {
    "1": "🔴 높음",
    "2": "🟠 보통",
    "3": "🟡 낮음",
}


def parse_added_lines(diff_path):
    added, current, in_header = {}, None, False
    if not os.path.exists(diff_path):
        return added
    with open(diff_path, encoding="utf-8", errors="ignore") as f:
        for line in f:
            if line.startswith("diff --git "):
                in_header, current = True, None
            elif in_header and line.startswith("+++ "):
                path = line[4:].strip()
                current = path[2:] if path.startswith("b/") else None
            elif line.startswith("@@"):
                in_header = False
                if not current:
                    continue
                m = re.search(r"\+(\d+)(?:,(\d+))?", line)
                start, length = int(m.group(1)), int(m.group(2) or 1)
                added.setdefault(current, set()).update(range(start, start + length))
    return added


def resolve_source_path(sourcepath):
    if not sourcepath:
        return ""
    for prefix in ("src/main/java/", "src/main/resources/"):
        candidate = prefix + sourcepath
        if os.path.exists(candidate):
            return candidate
    return "src/main/java/" + sourcepath


def cell(text):
    text = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    return text.replace("|", "\\|").replace("\n", " ")


def build_table(items, base_url, max_rows):
    rows = ["| 위치 | 심각도 | 유형 | 내용 |", "|---|---|---|---|"]
    for v in sorted(items, key=lambda x: (int(x["priority"]), x["path"], x["line"]))[:max_rows]:
        name = v["path"].rsplit("/", 1)[-1]
        if v["line"] > 0:
            where = f"[{name}:{v['line']}]({base_url}/{quote(v['path'])}#L{v['line']})"
        else:
            where = f"[{name}]({base_url}/{quote(v['path'])})"
        prio = PRIORITY_LABEL.get(v["priority"], v["priority"])
        rows.append(
            f"| {where} | {prio} | `{cell(v['type'])}` | {cell(v['message'])} |"
        )
    if len(items) > max_rows:
        rows.append(
            f"\n외 {len(items) - max_rows}건은 CI 아티팩트 `spotbugs-report` 또는 로그에서 확인하세요."
        )
    return "\n".join(rows)


def main():
    if not os.path.exists(REPORT):
        print("pr_count=0")
        print("total=0")
        print("analyzed_classes=0")
        return

    added = parse_added_lines("pr.diff")
    root = ET.parse(REPORT).getroot()
    summary = root.find("FindBugsSummary")
    analyzed_classes = int(summary.get("total_classes", "0")) if summary is not None else 0
    if analyzed_classes == 0:
        # SpotBugs 오류로 검사 수가 0으로 찍힐 때(HTML·XML 동시 출력) 실제 파일 목록 개수로 대신 셈
        analyzed_classes = len(root.findall("./Project/Jar"))

    mine, old = [], []
    for bug in root.findall("BugInstance"):
        bug_type = bug.get("type", "UNKNOWN")
        priority = bug.get("priority", "2")
        msg_el = bug.find("ShortMessage")
        long_el = bug.find("LongMessage")
        message = (
            (long_el.text if long_el is not None and long_el.text else "")
            or (msg_el.text if msg_el is not None and msg_el.text else bug_type)
        ).strip()

        sl = bug.find("SourceLine")
        if sl is None:
            sl = bug.find(".//SourceLine")
        sourcepath = sl.get("sourcepath", "") if sl is not None else ""
        start_line = int(sl.get("start", "0")) if sl is not None and sl.get("start") else 0
        end_line = int(sl.get("end", str(start_line))) if sl is not None and sl.get("end") else start_line
        path = resolve_source_path(sourcepath)

        item = {
            "path": path,
            "line": start_line,
            "type": bug_type,
            "priority": priority,
            "message": message,
        }
        changed_set = added.get(path, ())
        is_mine = False
        if changed_set:
            if start_line > 0:
                bug_lines = range(start_line, max(start_line, end_line) + 1)
                is_mine = any(ln in changed_set for ln in bug_lines)
            else:
                is_mine = True
        (mine if is_mine else old).append(item)

    total = len(mine) + len(old)
    repo = os.environ.get("GITHUB_REPOSITORY", "")
    sha = os.environ.get("GITHUB_SHA", "")
    base_url = f"https://github.com/{repo}/blob/{sha}"

    head = [
        f"⚠️ **이 PR에서 SpotBugs 잠재 버그 {len(mine)}건**이 감지됐어요 (전체 미해결 {total}건 · 분석 클래스 {analyzed_classes}개)",
        "",
        build_table(mine, base_url, MAX_ROWS_MINE),
    ]
    tail = [
        "",
        "<sub>빌드·머지는 막지 않아요. 위치를 누르면 해당 줄로 이동하고, 자세한 설명은 CI 아티팩트 `spotbugs-report`에서 볼 수 있어요.</sub>",
    ]
    old_part = []
    if old:
        old_part = [
            "",
            f"<details><summary>📋 기존에 쌓여 있던 잠재 버그 {len(old)}건 (이 PR과 무관 · 펼쳐 보기)</summary>",
            "",
            build_table(old, base_url, MAX_ROWS_OLD),
            "",
            "</details>",
        ]
    body = "\n".join(head + old_part + tail) + "\n"
    if len(body) > MAX_BODY:
        note = f"📋 기존에 쌓여 있던 잠재 버그 {len(old)}건은 너무 많아 생략했어요. CI 아티팩트 `spotbugs-report`에서 확인하세요."
        body = "\n".join(head + ["", note] + tail) + "\n"

    with open("spotbugs-comment.md", "w", encoding="utf-8") as f:
        f.write(body)

    print(f"pr_count={len(mine)}")
    print(f"total={total}")
    print(f"analyzed_classes={analyzed_classes}")


if __name__ == "__main__":
    main()
