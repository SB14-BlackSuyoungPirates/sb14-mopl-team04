import datetime as dt
import json
import os
import re
import sys
import urllib.request
from xml.sax.saxutils import escape

KST = dt.timezone(dt.timedelta(hours=9))
FONT = "'Apple SD Gothic Neo','Malgun Gothic','Noto Sans KR',sans-serif"
WEEKDAYS = "월화수목금토일"
W = 880
PINK = "#FF4A64"
MENTOR = "#38BDF8"
HINT = "클릭하면 초 단위 카운트다운이 열려요 ↗"
LOGO = json.load(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "mopl_logo_paths.json")))

C = dict(bg="#0b0b0e", line="#1f1f26", text="#f4f4f5", sub="#a1a1aa", faint="#5b5b66", track="#24242c", button="#1c1c22")


def svg(h, body, defs="", fluid=False):
    size = 'width="100%"' if fluid else f'width="{W}" height="{h}"'
    return (f'<svg xmlns="http://www.w3.org/2000/svg" {size} viewBox="0 0 {W} {h}" '
            f'font-family="{FONT}"><defs>{defs}</defs>{body}</svg>')


def logo(x, y, size):
    s = size / 30
    return f'<g transform="translate({x},{y}) scale({s:.3f})">' + "".join(f'<path d="{d}" fill="{PINK}"/>' for d in LOGO) + "</g>"


def card(y, h, c):
    return f'<rect x="1" y="{y + 1}" width="{W - 2}" height="{h - 2}" rx="20" fill="{c["bg"]}" stroke="{c["line"]}" stroke-width="2"/>'


def dday_label(target, now):
    left = target - now
    if left.total_seconds() < 0:
        days = -((-left).days)
        return (f"D+{-days}" if days else "D-DAY"), days
    days = left.days
    return (f"D-{days}" if days else "D-DAY"), days


def build_dday_svg(events, now, c):
    h, gap = 190, 16
    total_h = h * len(events) + gap * (len(events) - 1)
    defs = ""
    parts = []
    for i, event in enumerate(events):
        y = i * (h + gap)
        target = dt.datetime.fromisoformat(event["at"]).astimezone(KST)
        label, days = dday_label(target, now)
        color = PINK if days >= 0 else c["faint"]
        date_text = f"{target:%Y.%m.%d} ({WEEKDAYS[target.weekday()]}) {target:%H:%M}"
        parts.append(
            card(y, h, c)
            + logo(44, y + 38, 24)
            + f'<text x="76" y="{y + 58}" fill="{c["text"]}" font-size="20" font-weight="800">mopl</text>'
            + f'<text x="44" y="{y + 112}" fill="{c["sub"]}" font-size="20">{escape(event["label"])}'
              f'{"<tspan fill=" + chr(34) + c["faint"] + chr(34) + ">(예상)</tspan>" if event.get("tentative") else ""}까지</text>'
            + f'<text x="44" y="{y + 146}" fill="{c["text"]}" font-size="28" font-weight="700">{date_text}</text>'
            + f'<text x="{W - 40}" y="{y + 52}" fill="{c["faint"]}" font-size="13" text-anchor="end">{HINT}</text>'
            + f'<text x="{W - 40}" y="{y + 160}" fill="{color}" font-size="118" font-weight="900" '
              f'text-anchor="end" letter-spacing="-3">{label}</text>'
        )
    return svg(total_h, "".join(parts), defs)


def fetch_issues(repo, token):
    issues, page = [], 1
    while True:
        req = urllib.request.Request(
            f"https://api.github.com/repos/{repo}/issues?state=all&per_page=100&page={page}",
            headers={"Authorization": f"Bearer {token}", "Accept": "application/vnd.github+json"},
        )
        with urllib.request.urlopen(req) as res:
            batch = json.load(res)
        issues += [i for i in batch if "pull_request" not in i]
        if len(batch) < 100:
            return issues
        page += 1


def progress_rows(issues, names, exclude, order=None):
    stats, uniq = {}, [0, 0]
    for issue in issues:
        if {l["name"] for l in issue["labels"]} & set(exclude):
            continue
        if issue.get("state_reason") == "not_planned":
            continue
        uniq[0] += issue["state"] == "closed"
        uniq[1] += 1
        logins = [a["login"] for a in issue["assignees"]] or ["공통"]
        for login in logins:
            done, total = stats.get(login, (0, 0))
            stats[login] = (done + (issue["state"] == "closed"), total + 1)
    for login in [*names, "공통"]:
        stats.setdefault(login, (0, 0))
    order = order or list(names)
    rows = sorted(stats.items(), key=lambda kv: (kv[0] not in order, order.index(kv[0]) if kv[0] in order else 0, kv[0]))
    return [(names.get(login, login), done, total) for login, (done, total) in rows], tuple(uniq)


def build_progress_svg(rows, overall_counts, now, c):
    row_h, top = 60, 118
    h = top + row_h * max(len(rows), 1) + 40
    done_all, total_all = overall_counts
    overall = done_all / total_all if total_all else 0
    b = [card(0, h, c), logo(40, 34, 26),
         f'<text x="78" y="56" fill="{c["text"]}" font-size="24" font-weight="800">담당자별 진행률</text>',
         f'<text x="{W - 40}" y="60" fill="{PINK}" font-size="34" font-weight="800" text-anchor="end">{round(overall * 100)}%</text>',
         f'<text x="{W - 40}" y="84" fill="{c["faint"]}" font-size="14" text-anchor="end">{done_all}/{total_all}곡 재생</text>',
         f'<line x1="40" y1="100" x2="{W - 40}" y2="100" stroke="{c["line"]}" stroke-width="1.5"/>']
    if not rows:
        b.append(f'<text x="40" y="{top + 30}" fill="{c["sub"]}" font-size="18">아직 집계할 이슈가 없어요</text>')
    bx, bw = 180, 520
    for i, (name, done, total) in enumerate(rows):
        cy = top + i * row_h + 22
        p = done / total if total else 0
        finished = p >= 1
        b += [f'<circle cx="62" cy="{cy}" r="21" fill="{PINK if finished else c["button"]}"/>',
              (f'<path d="M53 {cy} l6 6 l11 -12" stroke="#ffffff" stroke-width="3.5" fill="none" stroke-linecap="round" stroke-linejoin="round"/>'
               if finished else
               f'<path d="M55 {cy - 10} l16 10 l-16 10 z" fill="{PINK}" stroke="{PINK}" stroke-width="2" stroke-linejoin="round"/>'),
              f'<text x="98" y="{cy + 7}" fill="{c["text"]}" font-size="19" font-weight="700">{escape(name)}</text>',
              f'<rect x="{bx}" y="{cy - 3}" width="{bw}" height="6" rx="3" fill="{c["track"]}"/>',
              f'<rect x="{bx}" y="{cy - 3}" width="{bw * p:.0f}" height="6" rx="3" fill="{PINK}"/>',
              f'<circle cx="{bx + bw * p:.0f}" cy="{cy}" r="9" fill="#ffffff"/>',
              f'<text x="{W - 40}" y="{cy + 7}" fill="{c["faint"]}" font-size="16" text-anchor="end">{done}/{total}  '
              f'<tspan fill="{PINK if finished else c["text"]}" font-size="18" font-weight="800">'
              f'{"완료" if finished else str(round(p * 100)) + "%"}</tspan></text>']
    b.append(f'<text x="40" y="{h - 16}" fill="{c["faint"]}" font-size="13">'
             f'{now:%m/%d %H:%M} 기준 · 닫힌 이슈 ÷ 전체 이슈 · 회의 등 일부 라벨 제외</text>')
    return svg(h, "".join(b))


def graphql(query, variables, token):
    req = urllib.request.Request(
        "https://api.github.com/graphql",
        data=json.dumps({"query": query, "variables": variables}).encode(),
        headers={"Authorization": f"Bearer {token}", "Content-Type": "application/json"},
    )
    with urllib.request.urlopen(req) as res:
        data = json.load(res)
    if data.get("errors"):
        raise RuntimeError(data["errors"])
    return data["data"]


def form_fields(body):
    fields, key = {}, None
    for line in (body or "").splitlines():
        if line.startswith("### "):
            key = plain(line[4:])
            fields[key] = ""
        elif key is not None:
            fields[key] = (fields[key] + "\n" + line).strip()
    return {k: ("" if v == "_No response_" else plain(v)) for k, v in fields.items()}


def plain(text):
    return re.sub(r"^[^\w(]+", "", text.strip())


def parse_date(text, today):
    nums = [int(n) for n in re.findall(r"\d+", text or "")]
    if len(nums) >= 3 and nums[0] > 31:
        y, m, d = nums[:3]
    elif len(nums) >= 2:
        m, d = nums[:2]
        y = min((today.year - 1, today.year, today.year + 1),
                key=lambda yy: abs((dt.date(yy, m, d) - today).days) if 1 <= m <= 12 else 9999)
    else:
        return None
    try:
        return dt.date(y, m, d)
    except ValueError:
        return None


def fetch_schedule(repo, token, category, today):
    owner, name = repo.split("/")
    events, after = [], None
    cats = graphql("query($o:String!,$n:String!){repository(owner:$o,name:$n){discussionCategories(first:50){nodes{id name}}}}",
                   {"o": owner, "n": name}, token)["repository"]["discussionCategories"]["nodes"]
    norm = lambda t: " ".join(t.lower().split())
    cat = next((c for c in cats if norm(category) in norm(c["name"])), None)
    if not cat:
        print(f"디스커션 카테고리 {category}가 없어 달력에는 발표 일정만 넣어요")
        return events
    while True:
        q = graphql("query($o:String!,$n:String!,$c:ID!,$a:String){repository(owner:$o,name:$n){"
                    "discussions(first:100,after:$a,categoryId:$c){nodes{title body url}pageInfo{hasNextPage endCursor}}}}",
                    {"o": owner, "n": name, "c": cat["id"], "a": after}, token)["repository"]["discussions"]
        for d in q["nodes"]:
            f = form_fields(d["body"])
            start = parse_date(f.get("날짜", ""), today)
            if not start:
                print(f"날짜를 못 읽어 건너뜀: {d['title']} ({d['url']})")
                continue
            end = parse_date(f.get("끝나는 날", ""), today) or start
            if f.get("반복") == "매주":
                events += weekly(d["title"], start, max(start, end), f.get("시간", ""), f.get("종류", ""),
                                 date_list(f.get("빠지는 날", ""), today), date_list(f.get("조정 중인 날", ""), today))
                continue
            events.append({"title": d["title"], "start": start, "end": max(start, end),
                           "time": f.get("시간", ""), "kind": f.get("종류", "")})
        if not q["pageInfo"]["hasNextPage"]:
            return events
        after = q["pageInfo"]["endCursor"]


def weekly(title, start, until, time, kind, skip=(), pending=()):
    out, d = [], start
    while d <= until:
        if d not in skip:
            hold = d in pending
            out.append({"title": title + ("(조정 중)" if hold else ""), "start": d, "end": d, "time": time,
                        "kind": "미정" if hold else kind, "repeat": None if hold else f"매주 {WEEKDAYS[d.weekday()]}"})
        d += dt.timedelta(7)
    return out


def date_list(text, today):
    return {d for d in (parse_date(part, today) for part in re.split(r"[,\n]", text or "")) if d}


def config_events(config):
    out = []
    for m in config.get("milestones", []):
        d = dt.date.fromisoformat(m["date"])
        out.append({"title": m["title"], "start": d, "end": d, "time": "", "kind": m.get("kind", "발표")})
    for e in config["events"]:
        t = dt.datetime.fromisoformat(e["at"]).astimezone(KST)
        title = e["label"] + ("(예상)" if e.get("tentative") else "")
        out.append({"title": title, "start": t.date(), "end": t.date(), "time": f"{t:%H:%M}", "kind": "발표"})
    return out


def short(text, n):
    return text if len(text) <= n else text[: n - 1] + "…"


def text_width(text, size=11):
    return sum(size * (0.9 if ord(ch) > 0x2E80 else 0.55) for ch in text)


def wrap(text, width, max_lines, size=11):
    lines, cur = [], ""
    for word in text.split(" "):
        cand = f"{cur} {word}".strip()
        if text_width(cand, size) <= width:
            cur = cand
            continue
        if cur:
            lines.append(cur)
        cur = ""
        for ch in word:
            if text_width(cur + ch, size) > width and cur:
                lines.append(cur)
                cur = ""
            cur += ch
    lines.append(cur)
    if len(lines) > max_lines:
        lines = lines[:max_lines]
        lines[-1] += "…"
    out = []
    for line in lines:
        while text_width(line, size) > width and len(line) > 2:
            line = line[:-2] + "…"
        out.append(line)
    return out


def list_title(title, width):
    head, sep, rest = title.partition(": ")
    if sep and rest:
        return [wrap(head + ":", width, 1, 15)[0], *wrap(rest, width, 2, 15)]
    return wrap(title, width, 2, 15)


COURSE_STYLE = {
    "이론": dict(text="#e4e4e7", fill="#e4e4e7", fill_op=0.13, stroke="none"),
    "실습": dict(text="#a1a1aa", fill="#a1a1aa", fill_op=0.0, stroke="#3f3f46"),
    "휴강": dict(text="#FACC15", fill="#FACC15", fill_op=0.14, stroke="none"),
}


def course_segments(courses, weeks, month, gx, cw):
    rows = {}
    for co in courses:
        start, end = dt.date.fromisoformat(co["start"]), dt.date.fromisoformat(co["end"])
        style = COURSE_STYLE.get(co["kind"], COURSE_STYLE["휴강"])
        for r, week in enumerate(weeks):
            cols = [i for i, d in enumerate(week) if d.month == month and start <= d <= end and d.weekday() < 5]
            if not cols:
                continue
            x1, x2 = gx + cols[0] * cw + 4, gx + (cols[-1] + 1) * cw - 10
            rows.setdefault(r, []).append((x1, x2, wrap(co["title"], x2 - x1 - 14, 2), style))
    return rows


def draw_segment(x1, x2, y, lines, st):
    bh = 8 + 13 * len(lines)
    stroke = f' stroke="{st["stroke"]}" stroke-width="1.2"' if st["stroke"] != "none" else ""
    out = [f'<rect x="{x1}" y="{y}" width="{x2 - x1}" height="{bh}" rx="6" fill="{st["fill"]}" fill-opacity="{st["fill_op"]}"{stroke}/>']
    out += [f'<text x="{x1 + 8}" y="{y + 14 + 13 * k}" fill="{st["text"]}" font-size="11" font-weight="600">{escape(line)}</text>'
            for k, line in enumerate(lines)]
    return out


def build_calendar_svg(events, today, c, year=None, month=None, courses=()):
    import calendar
    year, month = year or today.year, month or today.month
    weeks = calendar.Calendar(firstweekday=6).monthdatescalendar(year, month)
    gx, cw, top = 40, 90, 128
    segs = course_segments(courses, weeks, month, gx, cw)

    def color_of(e):
        if e["kind"] == "미정":
            return c["faint"]
        if e["kind"] == "휴강":
            return COURSE_STYLE["휴강"]["text"]
        return PINK if e["kind"] in ("발표", "마감") else MENTOR if e["kind"] == "멘토링" else c["text"]

    def ev_lines(e):
        return wrap(e["title"], cw - 30, 2)

    def day_events(day):
        return [e for e in events if e["start"] <= day <= e["end"] and not e.get("list_only")]

    heights, bar_h, covered = [], [], []
    for r, week in enumerate(weeks):
        bh = max((8 + 13 * len(s[2]) for s in segs.get(r, [])), default=0)
        cols = {i: 8 + 13 * len(lines) for x1, x2, lines, _ in segs.get(r, []) for i in range(7)
                if x1 < gx + (i + 1) * cw and x2 > gx + i * cw}
        need = [(cols[i] + 5 if i in cols else 0) + 15 * sum(len(ev_lines(e)) for e in day_events(d)[:3])
                for i, d in enumerate(week) if d.month == month]
        bar_h.append(bh)
        covered.append(cols)
        heights.append(max(60, 40 + max(need, default=0) + 8))
    ys = [top + sum(heights[:r]) for r in range(len(weeks))]
    grid_bottom = top + sum(heights)
    h = grid_bottom + 30

    b = [card(0, h, c), logo(40, 34, 26),
         f'<text x="78" y="56" fill="{c["text"]}" font-size="24" font-weight="800">{year}년 {month}월 일정</text>']
    for i, wd in enumerate("일월화수목금토"):
        b.append(f'<text x="{gx + i * cw + 12}" y="{top - 18}" fill="{c["faint"]}" font-size="14" font-weight="700">{wd}</text>')
    for r, week in enumerate(weeks):
        y = ys[r]
        for x1, x2, lines, st in segs.get(r, []):
            b += draw_segment(x1, x2, y + 38, lines, st)
        for i, day in enumerate(week):
            x = gx + i * cw
            b.append(f'<line x1="{x}" y1="{y}" x2="{x + cw - 6}" y2="{y}" stroke="{c["line"]}" stroke-width="1.5"/>')
            if day.month != month:
                b.append(f'<text x="{x + 12}" y="{y + 26}" fill="{c["track"]}" font-size="15">{day.day}</text>')
                continue
            if day == today:
                b.append(f'<circle cx="{x + 18}" cy="{y + 21}" r="13" fill="{PINK}"/>'
                         f'<text x="{x + 18}" y="{y + 26}" fill="#ffffff" font-size="15" font-weight="800" text-anchor="middle">{day.day}</text>')
            else:
                b.append(f'<text x="{x + 12}" y="{y + 26}" fill="{c["sub"] if day >= today else c["faint"]}" font-size="15" font-weight="700">{day.day}</text>')
            todays = day_events(day)
            ly = y + 38 + (covered[r][i] + 5 if i in covered[r] else 0)
            for e in todays[:3]:
                color = color_of(e)
                b.append(f'<circle cx="{x + 15}" cy="{ly + 8}" r="3" fill="{color}"/>')
                for line in ev_lines(e):
                    b.append(f'<text x="{x + 22}" y="{ly + 12}" fill="{color}" font-size="11.5">{escape(line)}</text>')
                    ly += 15
                ly += 2
            if len(todays) > 3:
                b.append(f'<text x="{x + 60}" y="{y + 26}" fill="{c["faint"]}" font-size="11" text-anchor="end">+{len(todays) - 3}</text>')
    lx = gx + cw * 7 + 14
    b.append(f'<text x="{lx + 10}" y="{top - 18}" fill="{c["faint"]}" font-size="14" font-weight="700">'
             f'{month}월 일정</text>')
    events = list(events) + [
        {"title": co["title"], "start": dt.date.fromisoformat(co["start"]), "end": dt.date.fromisoformat(co["end"]),
         "time": "", "kind": "휴강", "list_only": True} for co in courses if co["kind"] == "휴강"]
    picked = [e for e in events if (e["start"].year, e["start"].month) <= (year, month) <= (e["end"].year, e["end"].month)]
    offs = sorted((e for e in picked if e["kind"] == "휴강"), key=lambda e: e["start"])
    picked = [e for e in picked if e["kind"] != "휴강"]
    if offs:
        picked.append({**offs[0], "title": "휴강", "when": " · ".join(f'{e["start"]:%m.%d}' for e in offs)})
    seen, upcoming = set(), []
    for e in sorted(picked, key=lambda e: (e["start"], e["time"])):
        if e.get("repeat"):
            if e["title"] in seen:
                continue
            seen.add(e["title"])
        upcoming.append(e)
    if not upcoming:
        b.append(f'<text x="{lx + 10}" y="{top + 30}" fill="{c["faint"]}" font-size="14">아직 없어요</text>')
    ly = top + 10
    for e in upcoming:
        when = f'{e["start"]:%m.%d} ({WEEKDAYS[e["start"].weekday()]})' + (f' ~ {e["end"]:%m.%d}' if e["end"] != e["start"] else "")
        if e.get("repeat"):
            when = f'{e["repeat"]} · 다음 {e["start"]:%m.%d}'
        if e.get("when"):
            when = e["when"]
        color = color_of(e)
        b.append(f'<text x="{lx + 10}" y="{ly + 16}" fill="{c["faint"]}" font-size="12">{when} {escape(e["time"])}</text>')
        title_lines = list_title(e["title"], W - 40 - (lx + 10))
        for k, line in enumerate(title_lines):
            b.append(f'<text x="{lx + 10}" y="{ly + 37 + 19 * k}" fill="{color}" font-size="15" font-weight="700">{escape(line)}</text>')
        ly += 46 + 19 * (len(title_lines) - 1)
    h = max(grid_bottom, ly) + 30
    b[0] = card(0, h, c)
    b.append(f'<line x1="{lx - 14}" y1="{top - 40}" x2="{lx - 14}" y2="{h - 30}" stroke="{c["line"]}" stroke-width="1.5"/>')
    b.append(f'<text x="{W - 40}" y="{h - 12}" fill="{c["faint"]}" font-size="12" text-anchor="end">일정 추가: Discussions › Schedule</text>')
    b.append(f'<text x="40" y="{h - 12}" fill="{c["faint"]}" font-size="12"><tspan fill="{PINK}">●</tspan> 발표·마감 '
             f'<tspan fill="{MENTOR}">●</tspan> 멘토링  '
             f'<tspan fill="#e4e4e7">■</tspan> 이론  <tspan fill="#a1a1aa">□</tspan> 실습  <tspan fill="#FACC15">■</tspan> 휴강</text>')
    return svg(h, "".join(b), fluid=True)


def main():
    config = json.load(open(sys.argv[1], encoding="utf-8"))
    out = sys.argv[2]
    os.makedirs(out, exist_ok=True)
    now = dt.datetime.now(KST)
    issues = fetch_issues(os.environ["GITHUB_REPOSITORY"], os.environ["GITHUB_TOKEN"])
    rows, overall_counts = progress_rows(issues, config.get("names", {}), config.get("progressExcludeLabels", []), config.get("progressOrder"))
    for i, event in enumerate(config["events"], 1):
        with open(os.path.join(out, f"dday-{i}.svg"), "w", encoding="utf-8") as f:
            f.write(build_dday_svg([event], now, C))
    with open(os.path.join(out, "progress.svg"), "w", encoding="utf-8") as f:
        f.write(build_progress_svg(rows, overall_counts, now, C))
    schedule = config_events(config) + fetch_schedule(
        os.environ["GITHUB_REPOSITORY"], os.environ["GITHUB_TOKEN"], config.get("scheduleCategory", "Schedule"), now.date())
    try:
        courses = json.load(open(os.path.join(os.path.dirname(sys.argv[1]), "curriculum.json"), encoding="utf-8"))
    except FileNotFoundError:
        courses = []
    y, m = map(int, config.get("calendarFrom", f"{now:%Y-%m}").split("-"))
    last = max(dt.datetime.fromisoformat(e["at"]).astimezone(KST).date() for e in config["events"])
    while (y, m) <= (last.year, last.month):
        with open(os.path.join(out, f"calendar-{y}-{m:02d}.svg"), "w", encoding="utf-8") as f:
            f.write(build_calendar_svg(schedule, now.date(), C, y, m, courses))
        y, m = (y + 1, 1) if m == 12 else (y, m + 1)
    print(f"D-day {len(config['events'])}개, 진행률 {len(rows)}명 생성")

if __name__ == "__main__":
    main()
