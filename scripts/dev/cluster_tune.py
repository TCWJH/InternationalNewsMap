#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
聚类阈值离线标定工具（开发用，不参与运行）。

做的事：从 MySQL 读出全部有效新闻（标题/国家/标签/发布时间），用与
EventClusterService 相同的词元提取与相似度规则在内存里重放一遍聚类，
输出不同阈值下的事件分布（事件数、平均报道数、单条报道占比、最大簇成员）。

用途：改聚类参数前先在这里试，几秒钟看结果，不用重启后端跑全量重建。

    python scripts/dev/cluster_tune.py 0.30 0.35 0.40 0.45 0.50
"""
import re
import subprocess
import sys
from collections import defaultdict, OrderedDict

DB = "international_news_map"
MYSQL = ["mysql", "-uroot", "-p123456", DB, "--default-character-set=utf8mb4", "-N", "-B", "-e"]

W_TITLE = 2.0
W_SUMMARY = 1.5
W_QUOTED = 2.5
W_NUMBER = 2.0
W_CJK = 1.0

WINDOW_DAYS = 14
MAX_KEYWORDS = 40
MAX_CANDIDATES = 120

EN_STOPWORDS = set("""
the and for with from that this these those will would says said say told tell after before amid over into onto
has have had been being are was were its their they you your our his her them but not nor yet also than
new news report reports reported today now more most less about against between during under while what when where
who whom how why ahead set may might can could should one two three first last next day days week weeks
year years month time times top key major global world minister government official officials country state plan plans
deal talks warns urges calls seeks gets make makes made take takes took give gives gave come comes
just like still even back down out off here there
live latest breaking update updates watch video photos explainer analysis opinion recap preview review guide
strategy unveil unveils announce announces announced launch launches launched reveal reveals revealed
set sets poised amid says claim claims reportedly likely could might
""".split())

# 国家派生词：与国名一样从词元中剔除，否则「澳大利亚的天气」会和「澳大利亚的世界杯」
# 因为共享 australia's/australian 而误并
DEMONYMS = {
    "CHINA": ["chinese", "beijing", "shanghai"],
    "USA": ["american", "americans", "washington", "pentagon"],
    "RUSSIA": ["russian", "russians", "moscow", "kremlin"],
    "JAPAN": ["japanese", "tokyo"],
    "INDIA": ["indian", "indians", "delhi"],
    "SOUTHKOREA": ["korean", "koreans", "seoul"],
    "GERMANY": ["german", "germans", "berlin"],
    "FRANCE": ["french", "paris"],
    "UK": ["british", "britain", "london", "england", "scottish", "welsh"],
    "ITALY": ["italian", "italians", "rome"],
    "SPAIN": ["spanish", "madrid"],
    "BRAZIL": ["brazilian", "brazilians", "brasilia"],
    "CANADA": ["canadian", "canadians", "ottawa"],
    "MEXICO": ["mexican", "mexicans"],
    "AUSTRALIA": ["australian", "australians", "sydney", "canberra"],
    "SAUDI": ["saudi", "riyadh"],
    "TURKEY": ["turkish", "ankara", "istanbul"],
    "EGYPT": ["egyptian", "egyptians", "cairo"],
    "SOUTHAFRICA": ["johannesburg"],
    "ARGENTINA": ["argentine", "argentinian", "argentinians"],
    "INDONESIA": ["indonesian", "indonesians", "jakarta"],
}


def norm_token(w):
    """复数/所有格归一：missiles→missile、australia's→australia；不做完整词干化，避免过度合并。"""
    if w.endswith("'s"):
        w = w[:-2]
    if len(w) >= 5 and w.endswith("s") and not w.endswith("ss"):
        return w[:-1]
    return w


def add(tokens, key, weight):
    if tokens.get(key, 0.0) < weight:
        tokens[key] = weight


def tokenize(title, summary, code, country_cn, country_en):
    tokens = OrderedDict()
    low = (title or "").lower()

    for w in re.findall(r"[a-z][a-z0-9']{3,}", low):
        if w.endswith("'s"):
            w = w[:-2]
        if w in EN_STOPWORDS:
            continue
        t = norm_token(w)
        if t in EN_STOPWORDS:
            continue
        add(tokens, t, W_TITLE)

    for n in re.findall(r"\d+(?:\.\d+)?", low):
        add(tokens, "n:" + n, W_NUMBER)

    # 引号内专名/引语：换措辞的后续报道常共享人名
    for seg in re.findall(r"[\"\u201c]([^\"\u201d]{2,60})[\"\u201d]", title or ""):
        for w in re.findall(r"[a-zA-Z0-9]{3,}", seg.lower()):
            if w in EN_STOPWORDS or w.isdigit():
                continue
            add(tokens, "q:" + norm_token(w), W_QUOTED)

    # 中文：连续汉字段切二元组
    for seg in re.findall(r"[\u4e00-\u9fa5]{2,}", title or ""):
        for i in range(len(seg) - 1):
            add(tokens, seg[i:i + 2], W_CJK)

    # 摘要只取「高区分度」词元：专有名词（原文大写）与数字，噪声词不进
    for w in re.findall(r"(?<![.!?]\s)(?<!^)\b([A-Z][a-zA-Z0-9]{2,})\b", summary or ""):
        lw = w.lower()
        if lw in EN_STOPWORDS:
            continue
        add(tokens, norm_token(lw), W_SUMMARY)
    for n in re.findall(r"\d+(?:\.\d+)?", summary or ""):
        add(tokens, "n:" + n, W_NUMBER)

    # 国家名与派生词不参与相似度：否则「澳大利亚天气」会因共享 australia's/australian
    # 被并进「澳大利亚世界杯」，这是实测里最主要的误并来源
    drop = set()
    for name in (country_en or "").lower().split():
        if len(name) >= 3:
            drop.add(name)
    drop.update(DEMONYMS.get((code or "").upper(), []))
    cn = country_cn or ""
    for i in range(len(cn) - 1):
        drop.add(cn[i:i + 2])
    if len(cn) == 2:
        drop.add(cn)
    for tok in drop:
        tokens.pop(tok, None)
        tokens.pop(norm_token(tok), None)
    return tokens


def weight_of(tok):
    if tok.startswith("q:"):
        return W_QUOTED
    if tok.startswith("n:"):
        return W_NUMBER
    if re.match(r"^[a-z0-9:'-]+$", tok):
        return W_TITLE
    return W_CJK


def similarity(item, event):
    """加权 overlap 系数：交集权重 / 较小一侧总权重。"""
    if not item or not event:
        return 0.0
    shared = 0.0
    shared_cnt = 0
    for tok, w in item.items():
        if tok in event:
            shared += min(w, event[tok])
            shared_cnt += 1
    if shared_cnt < 2:
        return 0.0
    denom = min(sum(item.values()), sum(event.values()))
    if denom <= 0:
        return 0.0
    return shared / denom


def load():
    sql = ("SELECT n.id, REPLACE(REPLACE(n.title,'\\t',' '),'\\n',' '), "
           "co.code, co.name_cn, co.name_en, n.tag, DATE_FORMAT(n.published_at,'%Y-%m-%d %H:%i:%s') "
           "FROM news_item n JOIN country co ON n.country_id=co.id "
           "WHERE n.is_active=1 AND n.published_at IS NOT NULL "
           "ORDER BY n.published_at ASC, n.id ASC")
    out = subprocess.run(MYSQL + [sql], capture_output=True, text=True).stdout
    rows = []
    for line in out.splitlines():
        parts = line.split("\t")
        if len(parts) < 7:
            continue
        rows.append({
            "id": parts[0], "title": parts[1], "code": parts[2],
            "cn": parts[3], "en": parts[4], "tag": parts[5], "at": parts[6],
        })
    return rows


def run(rows, threshold, tag_filter=True):
    events = defaultdict(list)   # country -> [event]
    for r in rows:
        toks = tokenize(r["title"], None, r["code"], r["cn"], r["en"])
        if not toks:
            continue
        best, best_score = None, 0.0
        for ev in events[r["code"]][-MAX_CANDIDATES:]:
            if tag_filter and ev["tag"] != r["tag"] and "GENERAL" not in (ev["tag"], r["tag"]):
                continue
            s = similarity(toks, ev["tokens"])
            if s > best_score:
                best, best_score = ev, s
        if best is not None and best_score >= threshold:
            best["members"].append((r["title"], round(best_score, 2)))
            for tok, w in toks.items():
                if len(best["tokens"]) >= MAX_KEYWORDS:
                    break
                best["tokens"].setdefault(tok, w)
        else:
            events[r["code"]].append({
                "tag": r["tag"], "tokens": OrderedDict(toks),
                "members": [(r["title"], 1.0)],
            })
    return [ev for lst in events.values() for ev in lst]


def report(label, evs):
    counts = sorted((len(ev["members"]) for ev in evs), reverse=True)
    total = sum(counts)
    single = sum(1 for c in counts if c == 1)
    print(f"\n{label}: 事件 {len(counts)}  平均 {total/len(counts):.2f} 条/事件  "
          f"单条事件 {single} ({single/len(counts)*100:.0f}%)  最大簇 {counts[0]}")
    multi = [ev for ev in evs if len(ev["members"]) >= 3]
    multi.sort(key=lambda e: -len(e["members"]))
    for ev in multi[:6]:
        print(f"  [{len(ev['members'])}] {ev['members'][0][0][:78]}")
    return len(counts), total / len(counts), single / len(counts)


if __name__ == "__main__":
    rows = load()
    print(f"载入 {len(rows)} 条有效新闻")
    thresholds = [float(x) for x in sys.argv[1:]] or [0.30, 0.35, 0.40, 0.45, 0.50]
    for th in thresholds:
        report(f"阈值 {th:.2f}", run(rows, th))
