#!/usr/bin/env python3
"""校验 data/events.json，并生成订阅用的 .ics / .csv / index.html。

用法：
    python3 scripts/build.py                        # 自动从 git remote 推断仓库地址
    python3 scripts/build.py --repo owner/name      # 手动指定

零第三方依赖，Python 3.9+ 即可运行。
"""
from __future__ import annotations

import argparse
import csv
import json
import re
import subprocess
import sys
from datetime import date, datetime, timedelta, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DATA = ROOT / "data" / "events.json"
DIST = ROOT / "dist"
TEMPLATE = ROOT / "templates" / "index.html"
TZID = "Asia/Shanghai"
TZOFFSET = "+08:00"
CAL_NAME = "科技发布会日历"

CATEGORIES = {
    "phone": "手机 / 终端",
    "gadget": "数码 / 消费电子",
    "ai": "AI",
    "auto": "汽车",
    "internet": "互联网",
    "chip": "芯片 / 半导体",
    "event": "综合展会",
}
REGIONS = {"cn": "国内", "global": "海外"}
STATUSES = {"confirmed": "已定档", "unconfirmed": "待官方确认", "ended": "已举办"}
ID_RE = re.compile(r"^[a-z0-9]+(?:-[a-z0-9]+)*$")


# ---------------------------------------------------------------- 校验
def load() -> list[dict]:
    events = json.loads(DATA.read_text(encoding="utf-8"))
    errors, warnings = [], []

    seen = set()
    for i, ev in enumerate(events):
        tag = f"[{i}] {ev.get('id', '?')}"

        for field in ("id", "title", "category", "company", "start", "end", "all_day", "status", "region"):
            if field not in ev:
                errors.append(f"{tag} 缺少字段 {field}")

        eid = ev.get("id", "")
        if not ID_RE.match(eid):
            errors.append(f"{tag} id 必须是小写字母/数字/连字符")
        if eid in seen:
            errors.append(f"{tag} id 重复")
        seen.add(eid)

        if ev.get("category") not in CATEGORIES:
            errors.append(f"{tag} category 不在枚举内：{ev.get('category')}")
        if ev.get("region") not in REGIONS:
            errors.append(f"{tag} region 不在枚举内（cn/global）：{ev.get('region')}")
        if ev.get("status") not in STATUSES:
            errors.append(f"{tag} status 不在枚举内：{ev.get('status')}")

        start, end = ev.get("start", ""), ev.get("end", "")
        if ev.get("all_day"):
            for f, v in (("start", start), ("end", end)):
                try:
                    date.fromisoformat(v)
                except ValueError:
                    errors.append(f"{tag} {f} 应为 YYYY-MM-DD：{v}")
            try:
                if date.fromisoformat(end) < date.fromisoformat(start):
                    errors.append(f"{tag} end 早于 start")
            except ValueError:
                pass
        else:
            for f, v in (("start", start), ("end", end)):
                if not v.endswith(TZOFFSET):
                    errors.append(f"{tag} {f} 必须带 {TZOFFSET} 时区偏移：{v}")
                try:
                    datetime.fromisoformat(v)
                except ValueError:
                    errors.append(f"{tag} {f} 不是合法 ISO 8601：{v}")
            try:
                if datetime.fromisoformat(end) < datetime.fromisoformat(start):
                    errors.append(f"{tag} end 早于 start")
            except ValueError:
                pass

        for s in ev.get("sources", []):
            if s.get("url") and not s["url"].startswith("http"):
                errors.append(f"{tag} 来源 URL 不合法：{s['url']}")

        if ev.get("source_pending"):
            warnings.append(f"{tag} 待补可点击来源（仅有文字来源）")

    if errors:
        print("✗ 校验失败：")
        for e in errors:
            print("   -", e)
        sys.exit(1)

    print(f"✓ 校验通过：{len(events)} 条事件")
    if warnings:
        print(f"⚠ {len(warnings)} 条仅有文字来源（不阻断构建）")
    return events


# ---------------------------------------------------------------- ICS
MD_BOLD = re.compile(r"\*\*(.+?)\*\*")
MD_HEAD = re.compile(r"^\s*#{1,6}\s*", re.M)
MD_BULLET = re.compile(r"^\s*[-*•]\s+", re.M)
NOISE = ("(由豆包工作创建)", "（由豆包工作创建）")


def to_plain(md: str) -> str:
    """日历客户端不渲染 Markdown，这里转成朴素文本。"""
    text = md or ""
    for n in NOISE:
        text = text.replace(n, "")
    text = MD_HEAD.sub("", text)
    text = MD_BOLD.sub(r"\1", text)
    text = MD_BULLET.sub("· ", text)
    text = re.sub(r"\n{3,}", "\n\n", text)
    return text.strip()


def ics_escape(text: str) -> str:
    text = (text or "").replace("\r\n", "\n").replace("\r", "\n")
    text = text.replace("\\", "\\\\").replace(";", r"\;").replace(",", r"\,")
    return text.replace("\n", r"\n")


def ics_fold(line: str) -> str:
    """按 RFC 5545 折行：每行不超过 75 字节，且不切断多字节字符。"""
    raw = line.encode("utf-8")
    if len(raw) <= 75:
        return line
    out, cur, size = [], [], 0
    limit = 75
    for ch in line:
        b = len(ch.encode("utf-8"))
        if size + b > limit:
            out.append("".join(cur))
            cur, size, limit = [ch], b, 74  # 续行首个空格占 1 字节
        else:
            cur.append(ch)
            size += b
    out.append("".join(cur))
    return "\r\n ".join(out)


VTIMEZONE_LINES = [
    "BEGIN:VTIMEZONE",
    "TZID:Asia/Shanghai",
    "X-LIC-LOCATION:Asia/Shanghai",
    "BEGIN:STANDARD",
    "TZOFFSETFROM:+0800",
    "TZOFFSETTO:+0800",
    "TZNAME:CST",
    "DTSTART:19700101T000000",
    "END:STANDARD",
    "END:VTIMEZONE",
]


def build_ics(events: list[dict], cal_name: str, repo: str) -> str:
    stamp = datetime.now(timezone.utc).strftime("%Y%m%dT%H%M%SZ")
    lines = [
        "BEGIN:VCALENDAR",
        "VERSION:2.0",
        f"PRODID:-//tech-launch-calendar//{repo}//CN",
        "CALSCALE:GREGORIAN",
        "METHOD:PUBLISH",
        ics_fold(f"X-WR-CALNAME:{ics_escape(cal_name)}"),
        "X-WR-TIMEZONE:Asia/Shanghai",
        ics_fold("X-WR-CALDESC:中文科技发布会日历 手机/数码/AI/汽车/互联网/芯片 · 国内+海外"),
        "REFRESH-INTERVAL;VALUE=DURATION:PT12H",
        "X-PUBLISHED-TTL:PT12H",
        *VTIMEZONE_LINES,
    ]
    for ev in events:
        start, end = ev["start"], ev["end"]
        if ev["all_day"]:
            dtstart = f"DTSTART;VALUE=DATE:{start.replace('-', '')}"
            dtend_date = date.fromisoformat(end) + timedelta(days=1)
            dtend = f"DTEND;VALUE=DATE:{dtend_date.strftime('%Y%m%d')}"
        else:
            dtstart = f"DTSTART;TZID={TZID}:{start.replace('-', '').replace(':', '')[:15]}"
            dtend = f"DTEND;TZID={TZID}:{end.replace('-', '').replace(':', '')[:15]}"

        desc_parts = [to_plain(ev.get("details", ""))]
        if ev.get("source_note"):
            desc_parts.append(f"来源：{ev['source_note']}")
        for s in ev.get("sources", []):
            if s.get("url"):
                desc_parts.append(s["url"])
        description = "\n\n".join([p for p in desc_parts if p])
        lines += [
            "BEGIN:VEVENT",
            f"UID:{ev['id']}@tech-launch-calendar",
            f"DTSTAMP:{stamp}",
            ics_fold(dtstart),
            ics_fold(dtend),
            ics_fold(f"SUMMARY:{ics_escape(ev['title'])}"),
            ics_fold(f"LOCATION:{ics_escape(ev.get('location') or '线上')}"),
            ics_fold(f"DESCRIPTION:{ics_escape(description)}"),
            f"CATEGORIES:{ics_escape(CATEGORIES[ev['category']])}",
            f"STATUS:{'TENTATIVE' if ev['status'] == 'unconfirmed' else 'CONFIRMED'}",
            "TRANSP:TRANSPARENT",
            "SEQUENCE:0",
        ]
        if ev.get("sources"):
            lines.append(ics_fold(f"URL:{ev['sources'][0]['url']}"))
        lines.append("END:VEVENT")
    lines.append("END:VCALENDAR")
    return "\r\n".join(lines) + "\r\n"


# ---------------------------------------------------------------- CSV
def build_csv(events: list[dict]) -> str:
    import io

    buf = io.StringIO()
    w = csv.writer(buf, lineterminator="\n")
    w.writerow(
        ["id", "title", "category", "category_label", "company", "start", "end",
         "all_day", "status", "region", "location", "source_url", "source_note"]
    )
    for ev in events:
        w.writerow([
            ev["id"], ev["title"], ev["category"], CATEGORIES[ev["category"]],
            ev.get("company", ""), ev["start"], ev["end"],
            "true" if ev["all_day"] else "false", ev["status"],
            ev.get("region", ""),
            ev.get("location", ""),
            ev["sources"][0]["url"] if ev.get("sources") else "",
            ev.get("source_note", ""),
        ])
    return buf.getvalue()


# ---------------------------------------------------------------- 英文文案
EN_FILE = ROOT / "data" / "i18n" / "en.json"


def load_en() -> dict:
    """英文标题与一句话摘要。缺失不阻断构建，页面会回退到中文。"""
    if not EN_FILE.exists():
        return {"events": {}}
    try:
        data = json.loads(EN_FILE.read_text(encoding="utf-8"))
        return {"events": data.get("events", {})}
    except Exception as exc:  # noqa: BLE001
        print(f"[warn] en.json 解析失败，英文版本将回退中文：{exc}")
        return {"events": {}}


# ---------------------------------------------------------------- HTML
def build_html(events: list[dict], repo: str) -> str:
    now = datetime.now(timezone.utc).astimezone(timezone(timedelta(hours=8)))
    payload = {
        "generated_at": now.strftime("%Y-%m-%d %H:%M"),
        "repo": repo,
        "categories": CATEGORIES,
        "regions": REGIONS,
        "statuses": STATUSES,
        "events": events,
        "en": load_en(),
    }
    html = TEMPLATE.read_text(encoding="utf-8")
    return (
        html.replace("/*__DATA__*/", json.dumps(payload, ensure_ascii=False))
        .replace("__GENERATED_AT__", payload["generated_at"])
        .replace("__REPO__", repo)
        .replace("__TOTAL__", str(len(events)))
    )


# ---------------------------------------------------------------- 自检
def check_ics(text: str, expected: int) -> list[str]:
    """粗检 .ics 结构：CRLF 换行、行宽、事件数、必须的组件。"""
    problems = []
    if "\r\n" not in text:
        problems.append("缺少 CRLF 换行")
    if text.count("BEGIN:VEVENT") != expected:
        problems.append(f"VEVENT 数量 {text.count('BEGIN:VEVENT')} != {expected}")
    for i, line in enumerate(text.split("\r\n")):
        if len(line.encode("utf-8")) > 75:
            problems.append(f"第 {i} 行超过 75 字节且未折行")
        if line and line[0].isspace() and not line.startswith(" "):
            problems.append(f"第 {i} 行续行符不是空格")
    for need in ("BEGIN:VCALENDAR", "END:VCALENDAR", "BEGIN:VTIMEZONE"):
        if need not in text:
            problems.append(f"缺少 {need}")
    return problems


# ---------------------------------------------------------------- main
def detect_repo() -> str:
    try:
        url = subprocess.check_output(
            ["git", "remote", "get-url", "origin"], cwd=ROOT, stderr=subprocess.DEVNULL, text=True
        ).strip()
    except Exception:
        return "YOUR_GITHUB/tech-launch-calendar"
    m = re.search(r"github\.com[:/]([^/]+/[^/.]+)", url)
    return m.group(1) if m else "YOUR_GITHUB/tech-launch-calendar"


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--repo", default=None, help="GitHub 仓库，形如 owner/name")
    args = ap.parse_args()
    repo = args.repo or detect_repo()

    events = load()
    today = datetime.now(timezone(timedelta(hours=8))).date().isoformat()
    upcoming = [e for e in events if e["end"] >= today]
    books = [
        ("all", CAL_NAME, events),
        ("upcoming", f"{CAL_NAME} · 未举办", upcoming),
        ("cn", f"{CAL_NAME} · 国内", [e for e in events if e["region"] == "cn"]),
        ("global", f"{CAL_NAME} · 海外", [e for e in events if e["region"] == "global"]),
    ] + [
        (slug, f"{CAL_NAME} · {label}", [e for e in events if e["category"] == slug])
        for slug, label in CATEGORIES.items()
    ]

    DIST.mkdir(exist_ok=True)
    for slug, name, subset in books:
        f = DIST / f"{slug}.ics"
        text = build_ics(subset, name, repo)
        problems = check_ics(text, len(subset))
        if problems:
            print(f"✗ dist/{f.name} 自检失败：{problems[:3]}")
            sys.exit(1)
        f.write_text(text, encoding="utf-8", newline="")
        print(f"  dist/{f.name}  {len(subset)} 场  {f.stat().st_size} B")

    (ROOT / "data" / "events.csv").write_text(build_csv(events), encoding="utf-8")
    (ROOT / "index.html").write_text(build_html(events, repo), encoding="utf-8")
    print(f"  data/events.csv / index.html 已更新（repo={repo}）")


if __name__ == "__main__":
    main()
