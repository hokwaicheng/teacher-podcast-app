#!/usr/bin/env python3
"""Refresh bundled YouTube hot-view data for 《欸！我說到哪裡了？》.

Usage:
  PYTHONPATH=~/workspace/tools/pylibs python3 -m yt_dlp --flat-playlist \
    --print "%(title)s\t%(view_count)s" \
    "https://www.youtube.com/playlist?list=PLEnJD0ANVhtWzq5LlypPRexVjqwScFraD" \
    > /tmp/hot/yt.tsv
  python3 cli/update_hot.py   # writes android/.../assets/hot_views.json

Matches playlist titles to RSS episodes by date + title overlap.
2026-12-31 run: 782/787 matched (99.4%).
"""
import re, json, urllib.request, xml.etree.ElementTree as ET, collections
rss=urllib.request.urlopen("https://feed.firstory.me/rss/user/cl11qxv0101fe0h1jgg2zc2n2",timeout=60).read()
root=ET.fromstring(rss)
eps=[]
for it in root.iter("item"):
    t=it.findtext("title") or ""; g=it.findtext("guid") or ""
    eps.append((t,g))
print("rss",len(eps))
yt=[]
for line in open("/tmp/hot/yt.tsv",encoding="utf-8"):
    parts=line.rstrip("\n").split("\\t")
    if len(parts)!=2: continue
    title,views=parts
    if views=="NA" or title=="NA": continue
    m=re.search(r"(\d{4})\.(\d{1,2})\.(\d{1,2})",title)
    date=f"{m.group(1)}.{int(m.group(2)):02d}.{int(m.group(3)):02d}" if m else ""
    yt.append((title,int(views),date))
print("yt",len(yt))
def norm(s):
    s=re.sub(r"\d{4}\.\d{1,2}\.\d{1,2}","",s)
    s=s.replace("欸！我說到哪裡了？","").replace("欸！我說到哪裡了","")
    return re.sub(r"[\s【】《》｜|專訪专访、，,。！!？?：:·\-—…]","",s)
bydate=collections.defaultdict(list)
for t,v,d in yt: bydate[d].append((t,v))
out={}; matched=0; examples=[]
for title,guid in eps:
    m=re.search(r"(\d{4})\.(\d{1,2})\.(\d{1,2})",title)
    date=f"{m.group(1)}.{int(m.group(2)):02d}.{int(m.group(3)):02d}" if m else ""
    cands=bydate.get(date,[])
    best=None
    nt=norm(title)
    for t,v in cands:
        ny=norm(t)
        # overlap score: longest common substring approx via token chars
        score=sum(1 for ch in set(nt) if ch in ny)
        if best is None or score>best[0]: best=(score,v,t)
    if best and best[0]>=4:
        out[guid]=best[1]; matched+=1
        if len(examples)<3: examples.append((title,best[2],best[1]))
print("matched",matched,"/",len(eps),f"{matched/len(eps):.1%}")
for e in examples: print(e)
top=sorted(out.items(),key=lambda x:-x[1])[:3]; print("top",top)
json.dump({"generated":"2026-12-31","source":"YouTube 中廣流行網 playlist PLEnJD0ANVhtWzq5LlypPRexVjqwScFraD","viewsByGuid":out},open("android/app/src/main/assets/hot_views.json","w",encoding="utf-8"),ensure_ascii=False)
