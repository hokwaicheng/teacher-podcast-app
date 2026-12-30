#!/usr/bin/env python3
"""podctl — computer-side companion CLI for 老师播客 (Teacher Podcast).

Manages an OPML subscription file and drives the phone app through
adb deep links / broadcasts (see docs/CLI-API.md). Stdlib only.

Examples:
  podctl.py list
  podctl.py add https://example.com/feed.xml --title "某节目"
  podctl.py add --search 半拿铁            # iTunes search, pick first hit
  podctl.py add --bilibili 23947287       # Bilibili UP主 by UID
  podctl.py add --ximalaya 5574153        # Ximalaya album by id
  podctl.py export backup.opml
  podctl.py import backup.opml            # print adb commands
  podctl.py import backup.opml --adb      # actually subscribe on phone
  podctl.py play / pause / next / prev
  podctl.py search 半拿铁                  # open search in the app via adb
"""
import argparse
import json
import subprocess
import sys
import urllib.parse
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path

DEFAULT_OPML = Path(__file__).with_name("subscriptions.opml")
PKG = "com.hokwaicheng.teacherpodcast"


def load_opml(path: Path):
    """Return list of dicts {title, xmlUrl, htmlUrl}."""
    if not path.exists():
        return []
    root = ET.parse(path).getroot()
    out = []
    for el in root.iter("outline"):
        url = el.get("xmlUrl")
        if url:
            out.append({
                "title": el.get("title") or el.get("text") or url,
                "xmlUrl": url,
                "htmlUrl": el.get("htmlUrl") or "",
            })
    return out


def save_opml(path: Path, subs):
    opml = ET.Element("opml", {"version": "2.0"})
    head = ET.SubElement(opml, "head")
    ET.SubElement(head, "title").text = "老师播客订阅"
    body = ET.SubElement(opml, "body")
    for s in subs:
        ET.SubElement(body, "outline", {
            "type": "rss",
            "text": s["title"],
            "title": s["title"],
            "xmlUrl": s["xmlUrl"],
            "htmlUrl": s.get("htmlUrl", ""),
        })
    ET.indent(opml)
    ET.ElementTree(opml).write(path, encoding="utf-8", xml_declaration=True)


def normalize(raw: str):
    """Same normalization as the app: RSS / Bilibili UID / Ximalaya album."""
    import re
    text = raw.strip()
    m = re.search(r"space\.bilibili\.com/(\d+)", text) or re.fullmatch(r"(\d{4,})", text)
    if m:
        return f"bilibili://user/{m.group(1)}"
    m = re.search(r"ximalaya\.com/album/(\d+)", text)
    if m:
        return f"https://www.ximalaya.com/album/{m.group(1)}.xml"
    if text.startswith(("http://", "https://")):
        return text.replace("http://", "https://", 1)
    return None


def itunes_search(term: str):
    q = urllib.parse.quote(term)
    url = (f"https://itunes.apple.com/search?term={q}"
           "&media=podcast&entity=podcast&limit=10&country=TW")
    with urllib.request.urlopen(url, timeout=20) as r:
        data = json.load(r)
    return [x for x in data.get("results", []) if x.get("feedUrl")]


def adb(*args):
    cmd = ["adb", "shell", *args]
    print("+", " ".join(cmd))
    return subprocess.run(cmd).returncode


def subscribe_via_adb(xml_url: str):
    link = "teacherpod://subscribe?rss=" + urllib.parse.quote(xml_url, safe="")
    return adb("am", "start", "-a", "android.intent.action.VIEW",
               "-d", f"'{link}'", PKG)


def main(argv=None):
    ap = argparse.ArgumentParser(prog="podctl", description="老师播客电脑端 CLI")
    ap.add_argument("--opml", default=str(DEFAULT_OPML), help="OPML 文件路径")
    sub = ap.add_subparsers(dest="cmd", required=True)

    sub.add_parser("list", help="列出订阅")

    p_add = sub.add_parser("add", help="添加订阅到 OPML")
    p_add.add_argument("url", nargs="?", help="RSS / B站链接或UID / 喜马拉雅专辑链接")
    p_add.add_argument("--title", default="", help="节目名（缺省用地址）")
    p_add.add_argument("--search", metavar="词", help="按节目名搜 Apple Podcasts 并添加第一条")
    p_add.add_argument("--bilibili", metavar="UID", help="按 B站 UP主 UID 添加")
    p_add.add_argument("--ximalaya", metavar="专辑ID", help="按喜马拉雅专辑 ID 添加")

    p_exp = sub.add_parser("export", help="导出 OPML 到指定文件")
    p_exp.add_argument("file")

    p_imp = sub.add_parser("import", help="从 OPML 导入（打印或执行 adb 订阅）")
    p_imp.add_argument("file")
    p_imp.add_argument("--adb", action="store_true", help="通过 adb 在手机上逐个订阅")

    for name in ["play", "pause", "toggle", "next", "prev"]:
        sub.add_parser(name, help=f"广播控制：{name}")
    p_search = sub.add_parser("search", help="在手机 App 里搜节目名")
    p_search.add_argument("term")

    args = ap.parse_args(argv)
    opml_path = Path(args.opml)
    subs = load_opml(opml_path)

    if args.cmd == "list":
        if not subs:
            print("（暂无订阅，先 podctl.py add …）")
        for i, s in enumerate(subs, 1):
            print(f"{i}. {s['title']}\n   {s['xmlUrl']}")
        return 0

    if args.cmd == "add":
        title, url = args.title, None
        if args.search:
            hits = itunes_search(args.search)
            if not hits:
                print(f"没搜到「{args.search}」", file=sys.stderr)
                return 1
            for h in hits:
                print(f"- {h.get('collectionName')} | {h.get('artistName')} | {h['feedUrl']}")
            url = hits[0]["feedUrl"]
            title = title or hits[0].get("collectionName", "")
            print(f"添加第一条：{title}")
        elif args.bilibili:
            url = f"bilibili://user/{args.bilibili}"
            title = title or f"B站 UP主 {args.bilibili}"
        elif args.ximalaya:
            url = f"https://www.ximalaya.com/album/{args.ximalaya}.xml"
            title = title or f"喜马拉雅专辑 {args.ximalaya}"
        elif args.url:
            url = normalize(args.url)
            if not url:
                print("没认出这个地址", file=sys.stderr)
                return 1
        else:
            print("add 需要 url 或 --search/--bilibili/--ximalaya", file=sys.stderr)
            return 1
        if any(s["xmlUrl"] == url for s in subs):
            print("已在订阅列表里：", url)
            return 0
        subs.append({"title": title or url, "xmlUrl": url, "htmlUrl": ""})
        save_opml(opml_path, subs)
        print(f"已添加：{title or url}\n  {url}\n  写入 {opml_path}")
        return 0

    if args.cmd == "export":
        save_opml(Path(args.file), subs)
        print(f"已导出 {len(subs)} 个订阅到 {args.file}")
        return 0

    if args.cmd == "import":
        incoming = load_opml(Path(args.file))
        print(f"OPML 里有 {len(incoming)} 个订阅")
        for s in incoming:
            if args.adb:
                subscribe_via_adb(s["xmlUrl"])
            else:
                link = "teacherpod://subscribe?rss=" + urllib.parse.quote(s["xmlUrl"], safe="")
                print(f"# {s['title']}\nadb shell am start -a android.intent.action.VIEW "
                      f"-d '{link}' {PKG}")
        if not args.adb:
            print("（加 --adb 直接在手机上逐个订阅）")
        return 0

    if args.cmd in ("play", "pause", "toggle", "next", "prev"):
        return adb("am", "broadcast", "-a", f"{PKG}.{args.cmd.upper()}")

    if args.cmd == "search":
        link = "teacherpod://search?q=" + urllib.parse.quote(args.term, safe="")
        return adb("am", "start", "-a", "android.intent.action.VIEW",
                   "-d", f"'{link}'", PKG)

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
