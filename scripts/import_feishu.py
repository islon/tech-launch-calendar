#!/usr/bin/env python3
"""从飞书日历导出 JSON（一次性 / 定期更新用）。

用法：
    lark-cli calendar +agenda --start 2026-10-01 --end 2027-12-31 > /tmp/agenda.json
    python3 scripts/import_feishu.py /tmp/agenda.json

输出覆盖 data/events.json。已存在的条目（按 id 判断）会保留人工维护的字段，
只更新 agenda 里能拿到的部分：title / start / end / all_day / details / sources。
"""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "data" / "events.json"

# key(event_id 前 8 位) -> 人工维护的元数据
META = {
    "e77adecc": ("oneplus-16-2026", "phone", "一加", "ended", "线上"),
    "6a3b2475": ("honor-win2-2026", "phone", "荣耀", "ended", "杭州"),
    "0c11c8c6": ("gdf-2026-shanghai", "ai", "上海市政府", "ended", "上海"),
    "7a7e5503": ("redmi-k100-2026", "phone", "小米 / REDMI", "ended", "线上"),
    "af3f84fc": ("iqoo-neo12-padpro-2026", "phone", "iQOO / vivo", "ended", "线上"),
    "e752426a": ("samsung-w27-2026", "phone", "三星 / 中国电信", "ended", "线上"),
    "21b098f0": ("wuzhen-summit-2026", "internet", "国家网信办", "ended", "浙江乌镇"),
    "1e6eabfb": ("honor-magic9-hk-2026", "phone", "荣耀", "ended", "中国香港"),
    "152b9fb7": ("baidu-world-2026", "ai", "百度", "ended", "北京"),
    "2394fc4a": ("aito-m8-2026", "auto", "问界 / 华为", "ended", "线上"),
    "7ae2a205": ("honor-700-2026", "phone", "荣耀", "ended", "武汉"),
    "31ddbd6f": ("bmw-ix3-neue-klasse-2026", "auto", "宝马", "ended", "线上"),
    "e5178293": ("guangzhou-auto-show-2026", "auto", "广州市政府 / 中汽协", "ended", "广州"),
    "5cef5518": ("xiaomi-18-2026", "phone", "小米", "ended", "线上"),
    "f87f947b": ("im-ls9-2026", "auto", "智己汽车", "ended", "线上"),
    "225b7468": ("vivo-s70-2026", "phone", "vivo", "ended", "线上"),
    "50a82167": ("oneplus-turbo7-2026", "phone", "一加", "ended", "线上"),
    "ad619a80": ("nio-day-2026", "auto", "蔚来", "ended", "武汉"),
    "9714b6ee": ("redmi-note18-2026", "phone", "小米 / REDMI", "confirmed", "线上直播"),
    "e2664f7b": ("oppo-a7-ultra-2026", "phone", "OPPO", "confirmed", "线上"),
    "32e3fae1": ("zeekr-001-2027-presale", "auto", "极氪", "confirmed", "线上"),
    "1056cb2f": ("baic-xingtan-5x-ice-2026", "auto", "北京越野", "confirmed", "线上"),
    "edc45e79": ("aion-n60-510-pro-2026", "auto", "广汽埃安", "confirmed", "线上"),
    "b997fff8": ("xiaomi-ultra-night-2026", "auto", "小米汽车", "confirmed", "上海国际赛车场"),
    "1dd109c4": ("chery-arrizo7-2026", "auto", "奇瑞", "confirmed", "线上"),
    "292c241a": ("denza-z-2026", "auto", "腾势 / 比亚迪", "confirmed", "深圳"),
    "58fb6e60": ("moto-razr-x-ces-2027", "phone", "摩托罗拉 / 联想", "confirmed", "拉斯维加斯"),
    "6cc74a4e": ("moto-razr-x-china-2027", "phone", "摩托罗拉 / 联想", "unconfirmed", "国内"),
    "028e42bf": ("ces-2027-media-days", "event", "CTA", "confirmed", "拉斯维加斯"),
    "35651dc6": ("samsung-first-look-2027", "event", "三星", "confirmed", "拉斯维加斯"),
    "43745eb7": ("lenovo-tech-world-2027", "event", "联想", "confirmed", "拉斯维加斯"),
    "06889b98": ("ces-2027-opening", "event", "CTA", "confirmed", "拉斯维加斯"),
    "0d6790f8": ("zeekr-001-2027-launch", "auto", "极氪", "unconfirmed", "线上"),
    "77db7919": ("honor-power3-2027-reserve", "phone", "荣耀", "confirmed", "线上"),
}

TAG_RULES = [
    (r"折叠", "折叠屏"),
    (r"Pro Max", "Pro Max"),
    (r"车展|CES", "展会"),
    (r"电竞", "电竞"),
    (r"平板|Pad", "平板"),
    (r"预约", "预约"),
    (r"预售", "预售"),
]

URL_RE = re.compile(r"https?://[^\s)）】，,]+")


def clean_title(t: str) -> str:
    return t.strip()


def parse_sources(desc: str):
    """从描述里抽出来源：优先带 URL 的行，其次是「来源：xxx（日期）」文本。"""
    sources = []
    for line in desc.splitlines():
        urls = URL_RE.findall(line)
        for u in urls:
            u = u.rstrip("。.、")
            m = re.search(r"（(\d{4}-\d{2}(?:-\d{2})?[^）]*)）|\((\d{4}-\d{2}[^)]*)\)", line)
            date = (m.group(1) or m.group(2)) if m else ""
            sources.append({"title": "原始报道", "url": u, "date": date})
    # 去重
    seen, uniq = set(), []
    for s in sources:
        if s["url"] in seen:
            continue
        seen.add(s["url"])
        uniq.append(s)
    return uniq


def parse_source_note(desc: str) -> str:
    """抓「来源：xxx（日期）」这一行的人类可读描述（很多条目只写了媒体名、没给链接）。"""
    for line in desc.splitlines():
        s = line.strip()
        if s.startswith("**来源**"):
            s = s.replace("**来源**", "")
        elif not (s.startswith("来源") or s.startswith("来源：")):
            continue
        s = s.lstrip("来源：: ").strip()
        # 去掉紧随其后的 URL 行，只留文字
        s = URL_RE.sub("", s).strip(" ：，,")
        if s:
            return s
    return ""


def strip_source_block(desc: str) -> str:
    """去掉描述末尾的来源/选题角度段与内部标记，只保留事实主体。"""
    out = []
    for line in desc.splitlines():
        s = line.strip()
        norm = s.lstrip("#*-• ").strip()
        if norm.startswith("来源") or norm.startswith("回看角度") or norm.startswith("抖音选题角度"):
            break
        if s.startswith("(由豆包工作创建)") or s.startswith("（由豆包工作创建）"):
            continue
        if norm.startswith("方向**") or norm.startswith("方向：") or s.startswith("**方向**"):
            continue
        if s.startswith("**形式**"):
            continue
        out.append(line)
    # 去掉开头的空行与分隔标题
    while out and (not out[0].strip() or out[0].startswith("#")):
        out.pop(0)
    text = "\n".join(out)
    for noise in ("(由豆包工作创建)", "（由豆包工作创建）"):
        text = text.replace(noise, "")
    return text.strip()


def main(path):
    raw = json.loads(Path(path).read_text(encoding="utf-8"))
    events = raw["data"] if isinstance(raw, dict) else raw
    result = []
    for e in events:
        key = e["event_id"][:8]
        if key not in META:
            print(f"[skip] 未登记的人工元数据：{key} {e['summary']}", file=sys.stderr)
            continue
        slug, cat, company, status, loc = META[key]
        st = e["start_time"]
        if "date" in st:
            start = st["date"]
            end = e["end_time"]["date"]
            all_day = True
            # 飞书全天日程的 end.date 是「次日」，这里还原成「当天」
            if end > start:
                from datetime import date, timedelta

                end = (date.fromisoformat(end) - timedelta(days=1)).isoformat()
        else:
            start = st["datetime"]
            end = e["end_time"]["datetime"]
            all_day = False
        desc = e.get("description", "")
        result.append(
            {
                "id": slug,
                "title": clean_title(e["summary"]),
                "category": cat,
                "company": company,
                "start": start,
                "end": end,
                "all_day": all_day,
                "status": status,
                "location": loc,
                "tags": [t for pat, t in TAG_RULES if re.search(pat, e["summary"])],
                "details": strip_source_block(desc),
                "source_note": parse_source_note(desc),
                "sources": parse_sources(desc),
                "source_pending": len(parse_sources(desc)) == 0,
            }
        )
    result.sort(key=lambda x: (x["start"], x["title"]))
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"写入 {OUT} ：{len(result)} 条")


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "/tmp/agenda.json")
