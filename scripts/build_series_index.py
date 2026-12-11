#!/usr/bin/env python3
"""
Step one of "Internet Archive in Browse and Search".

Lists the items of the Internet Archive collection "oldtimeradio", works out which show each item belongs to from
its title, groups them, and writes:
  series_index.json       the shows found (name, number of items, downloads, a few sample titles)
  series_index_report.md  a plain report so we can see how many shows there are and how messy the names are

Nothing in the app reads these files yet. Run with --selftest to check the name-guessing without any network.
"""
import collections
import json
import os
import re
import sys
import time
import urllib.parse
import urllib.request

COLLECTION = "oldtimeradio"
MAX_ITEMS = 60000          # stop after this many items so the build stays short
PER_REQUEST = 5000
UA = "RadioEchoesPersonalApp/1.0 (family use)"
HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)

# Where a title stops being the show's name: " - ", a bracket, a date, an episode marker, a run number.
CUT = re.compile(
    r"\s[-\u2013\u2014:|]\s"
    r"|\s[-\u2013\u2014:|]$"
    r"|\s*[\(\[#]"
    r"|\s\d{4}[-._/ ]?\d{2}[-._/ ]?\d{2}\b"
    r"|\s\d{2}[-._]\d{2}[-._]\d{2}\b"
    r"|\s\d{6}\b"
    r"|\s(?:ep|episode|no|number|part|vol|volume|disc|cd|show)\.?\s*\d"
    r"|\s\d{1,3}\s*[-\u2013\u2014:.]\s",
    re.I,
)


def show_name(title):
    """Guess the show's name from an item title or identifier; '' when nothing sensible comes out."""
    t = (title or "").replace("_", " ")
    t = re.sub(r"\s+", " ", t).strip()
    m = CUT.search(t)
    name = t[: m.start()] if m and m.start() >= 3 else t
    name = re.sub(r"[^A-Za-z]+$", "", name).strip()
    if len(name) < 3 or len(name) > 60 or len(re.findall(r"[A-Za-z]", name)) < 3:
        return ""
    if re.fullmatch(r"[0-9a-fA-F]{8,}", name.replace(" ", "")):
        return ""
    return name


def norm(name):
    n = re.sub(r"[^a-z0-9 ]", "", (name or "").lower())
    n = re.sub(r"^(the|a|an) ", "", n.strip())
    return re.sub(r"\s+", " ", n).strip()


def group(items):
    """items: dicts with title, identifier, downloads. Returns (groups sorted by size, unnamed titles)."""
    by = {}
    unnamed = []
    for it in items:
        title = it.get("title") or it.get("identifier") or ""
        name = show_name(title)
        key = norm(name)
        if not key:
            unnamed.append(title)
            continue
        g = by.setdefault(key, {"key": key, "forms": collections.Counter(), "items": 0, "downloads": 0, "samples": []})
        g["forms"][name] += 1
        g["items"] += 1
        try:
            g["downloads"] += int(it.get("downloads") or 0)
        except (TypeError, ValueError):
            pass
        if len(g["samples"]) < 3:
            g["samples"].append(title)
    out = []
    for g in by.values():
        out.append({
            "name": g["forms"].most_common(1)[0][0],
            "key": g["key"],
            "items": g["items"],
            "downloads": g["downloads"],
            "samples": g["samples"],
        })
    out.sort(key=lambda g: (-g["items"], g["name"].lower()))
    return out, unnamed


def get_json(url, tries=3):
    last = None
    for i in range(tries):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": UA})
            with urllib.request.urlopen(req, timeout=90) as r:
                return json.loads(r.read().decode("utf-8", "replace"))
        except Exception as e:  # network trouble: wait and try again
            last = e
            time.sleep(3 * (i + 1))
    raise RuntimeError("request failed: %s (%s)" % (url[:120], last))


def fetch_items():
    """Pages through the Archive's scrape API; falls back to the older search API if that fails."""
    q = "collection:%s AND mediatype:audio" % COLLECTION
    items, cursor, total = [], None, None
    try:
        while len(items) < MAX_ITEMS:
            params = {"q": q, "fields": "identifier,title,downloads", "count": str(PER_REQUEST)}
            if cursor:
                params["cursor"] = cursor
            d = get_json("https://archive.org/services/search/v1/scrape?" + urllib.parse.urlencode(params))
            total = d.get("total", total)
            items.extend(d.get("items", []))
            cursor = d.get("cursor")
            print("scraped %d items so far (collection total %s)" % (len(items), total), flush=True)
            if not cursor or not d.get("items"):
                break
            time.sleep(1)
        return items, total, "scrape API"
    except Exception as e:
        print("scrape API failed (%s); trying the search API" % e, flush=True)
    items, page = [], 1
    while len(items) < MAX_ITEMS:
        params = {"q": q, "fl[]": ["identifier", "title", "downloads"], "rows": "1000", "page": str(page), "output": "json"}
        d = get_json("https://archive.org/advancedsearch.php?" + urllib.parse.urlencode(params, doseq=True))
        docs = d.get("response", {}).get("docs", [])
        total = d.get("response", {}).get("numFound", total)
        if not docs:
            break
        items.extend(docs)
        page += 1
        time.sleep(1)
    return items, total, "search API"


def configured_series():
    names = []
    try:
        cfg = json.load(open(os.path.join(ROOT, "channels.json"), encoding="utf-8"))
        chans = cfg.get("channels", cfg)
        chans = chans.values() if isinstance(chans, dict) else chans
        for ch in chans:
            for e in ch.get("series", []):
                if isinstance(e, str):
                    names.append((e, [e]))
                else:
                    s = e.get("series") or e.get("name")
                    names.append((s, [s] + list(e.get("also", []))))
    except Exception:
        pass
    return names


def write_report(groups, unnamed, scanned, total, how):
    big = [g for g in groups if g["items"] >= 20]
    mid = [g for g in groups if g["items"] >= 5]
    named_items = sum(g["items"] for g in groups)
    lines = [
        "# Archive series index report",
        "",
        "Collection `%s`, read with the %s." % (COLLECTION, how),
        "",
        "- Items read: %d (the collection reports %s in total)" % (scanned, total if total is not None else "an unknown number"),
        "- Items given a show name: %d; no usable name: %d" % (named_items, len(unnamed)),
        "- Different show names found: %d" % len(groups),
        "- Shows with 5 or more items: %d; with 20 or more: %d" % (len(mid), len(big)),
        "- Items belonging to shows with 5 or more items: %d" % sum(g["items"] for g in mid),
        "",
        "## Your channel shows, found in this index",
        "",
    ]
    keyed = {g["key"]: g for g in groups}
    found = 0
    rows = []
    for s, spellings in configured_series():
        hit = next((keyed[norm(x)] for x in spellings if norm(x) in keyed), None)
        if hit:
            found += 1
        rows.append("- %s: %s" % (s, ("%d items" % hit["items"]) if hit else "not found under that name"))
    lines.append("%d of %d configured shows were found by name." % (found, len(rows)))
    lines.append("")
    lines += rows
    lines += ["", "## The 80 biggest shows", "", "| Show | Items | Downloads | Sample titles |", "|---|---|---|---|"]
    for g in groups[:80]:
        smp = "; ".join(s.replace("|", "/")[:50] for s in g["samples"][:2])
        lines.append("| %s | %d | %d | %s |" % (g["name"].replace("|", "/"), g["items"], g["downloads"], smp))
    tail = [g for g in groups if g["items"] <= 2]
    lines += ["", "## A sample of the long tail (shows with only 1-2 items)", ""]
    for g in sorted(tail, key=lambda g: -g["downloads"])[:30]:
        lines.append("- %s (%d): %s" % (g["name"], g["items"], g["samples"][0][:70]))
    lines += ["", "## Titles that gave no usable show name (first 30)", ""]
    lines += ["- " + t[:90] for t in unnamed[:30]] or ["- none"]
    open(os.path.join(ROOT, "series_index_report.md"), "w", encoding="utf-8").write("\n".join(lines) + "\n")


def main():
    items, total, how = fetch_items()
    groups, unnamed = group(items)
    keep = groups[:6000]
    json.dump(
        {"collection": COLLECTION, "scanned": len(items), "total": total, "shows": keep},
        open(os.path.join(ROOT, "series_index.json"), "w", encoding="utf-8"),
        ensure_ascii=False,
    )
    write_report(groups, unnamed, len(items), total, how)
    print("done: %d items, %d shows" % (len(items), len(groups)))


def selftest():
    cases = {
        "Suspense - 1949-08-04 - Ep 123 - The Title": "Suspense",
        "Suspense 490804 The Title": "Suspense",
        "The Shadow - 380102 - Title": "The Shadow",
        "Lux Radio Theatre 1938-06-12 Title": "Lux Radio Theatre",
        "Gunsmoke_520426_001_Billy_the_Kid": "Gunsmoke",
        "Dragnet (1951) Big Girl": "Dragnet",
        "Escape - 2 - The Title": "Escape",
        "Calling All Cars 37-11-11 Title": "Calling All Cars",
        "X1": "",
        "0123456789abcdef0123": "",
    }
    bad = [(k, show_name(k), v) for k, v in cases.items() if show_name(k) != v]
    assert not bad, bad
    assert norm("The Shadow") == norm("Shadow") == "shadow"
    items = [
        {"title": "Suspense - 1949-08-04 - A", "downloads": 10},
        {"title": "Suspense 490811 B", "downloads": "5"},
        {"title": "The Shadow - 380102 - C"},
        {"title": "12345"},
    ]
    groups, unnamed = group(items)
    assert groups[0]["name"] == "Suspense" and groups[0]["items"] == 2 and groups[0]["downloads"] == 15, groups
    assert len(groups) == 2 and unnamed == ["12345"], (groups, unnamed)
    print("self-test passed")


if __name__ == "__main__":
    if "--selftest" in sys.argv:
        selftest()
    else:
        main()
