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
MAX_SECONDS = 420          # ...or after this long, using whatever has been read by then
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
    r"|\s(?:19[2-9]\d|20[0-2]\d)\b"
    r"|[\s-]page\b"
    r"|\s\d+\s*(?:eps?|episodes)\b"
    r"|\s(?:ep|episode|no|number|part|vol|volume|disc|cd)\.?\s*\d"
    r"|\s\d{1,3}\s*[-\u2013\u2014:.]\s",
    re.I,
)


PREFIX = re.compile(r"^(?:OTRR|OTR|Old Time Radio)\s+", re.I)
SUFFIX = re.compile(r"\s+(?:\d+\s+)?(?:Singles|Episodes?|Collection|Complete|Series|Radio Show|OTR|Old Time Radio)$", re.I)


def show_name(title):
    """Guess the show's name from an item title or identifier; '' when nothing sensible comes out."""
    t = (title or "").replace("_", " ")
    t = re.sub(r"\s+", " ", t).strip()
    if " " not in t:
        t = re.sub(r"(?<=[a-z])(?=[A-Z])", " ", t)      # TheSaintVincentPriceOTR -> The Saint Vincent Price OTR
    m = CUT.search(t)
    name = t[: m.start()] if m and m.start() >= 3 else t
    for _ in range(4):                                  # peel off "OTRR ", " Singles", " 190 Episodes", " OTR" ...
        before = name
        name = PREFIX.sub("", name.strip())
        name = re.sub(r"[^A-Za-z0-9]+$", "", name).strip()
        name = re.sub(r"\s+\d{2,}$", "", name).strip()
        name = SUFFIX.sub("", name).strip()
        if name == before:
            break
    name = re.sub(r"[^A-Za-z0-9]+$", "", name).strip()
    name = re.sub(r"[\s-]+(?:page|eps?|episodes?)$", "", name, flags=re.I).strip()
    if len(name) < 3 or len(name) > 60 or len(re.findall(r"[A-Za-z]", name)) < 3:
        return ""
    if norm(name) in NOT_A_SHOW:
        return ""
    if re.fullmatch(r"[0-9a-fA-F]{8,}", name.replace(" ", "")):
        return ""
    return name


def norm(name):
    n = re.sub(r"[^a-z0-9 ]", "", (name or "").lower())
    n = re.sub(r"^(the|a|an) ", "", n.strip())
    return re.sub(r"\s+", " ", n).strip()


NOT_A_SHOW = {"removed", "untitled", "unknown", "test", "episode", "episodes", "audio", "mp3"}


def group_key(name):
    """What makes two names the same show: 'The Fred Allen Show' and 'Fred Allen' belong together."""
    k = norm(name)
    k2 = re.sub(r"( radio)? (show|program)$", "", k).strip()
    k2 = re.sub(r"\bminus 1$", "minus one", k2)       # X Minus 1 / X Minus One
    return k2 or k


def as_text(v):
    """The Archive sometimes sends a field as a list (e.g. several titles); use the first non-empty one."""
    if isinstance(v, (list, tuple)):
        for x in v:
            t = as_text(x)
            if t:
                return t
        return ""
    return "" if v is None else str(v).strip()


def group(items):
    """items: dicts with title, identifier, downloads. Returns (groups sorted by size, unnamed titles)."""
    by = {}
    unnamed = []
    for it in items:
        title = as_text(it.get("title")) or as_text(it.get("identifier"))
        name = show_name(title)
        key = group_key(name)
        if not key:
            unnamed.append(title)
            continue
        g = by.setdefault(key, {"key": key, "forms": collections.Counter(), "items": 0, "downloads": 0, "samples": []})
        g["forms"][name] += 1
        g["items"] += 1
        try:
            g["downloads"] += int(float(as_text(it.get("downloads")) or 0))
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


def fetch_items(notes):
    """Pages through the Archive's scrape API; falls back to the older search API. Keeps partial results on trouble."""
    t0 = time.time()
    q = "collection:%s AND mediatype:audio" % COLLECTION
    items, cursor, total = [], None, None
    try:
        while len(items) < MAX_ITEMS and time.time() - t0 < MAX_SECONDS:
            params = {"q": q, "fields": "identifier,title,downloads", "count": str(PER_REQUEST)}
            if cursor:
                params["cursor"] = cursor
            d = get_json("https://archive.org/services/search/v1/scrape?" + urllib.parse.urlencode(params))
            if total is None:
                total = d.get("total")      # later pages report how many are left, so keep the first number
            items.extend(d.get("items", []))
            cursor = d.get("cursor")
            print("scraped %d items so far (collection total %s)" % (len(items), total), flush=True)
            if not cursor or not d.get("items"):
                break
            time.sleep(1)
        return items, total, "scrape API"
    except Exception as e:
        notes.append("The scrape API stopped after %d items: %s" % (len(items), e))
        print(notes[-1], flush=True)
        if items:
            return items, total, "scrape API (partial)"
    page = 1
    try:
        while len(items) < MAX_ITEMS and time.time() - t0 < MAX_SECONDS:
            params = {"q": q, "fl[]": ["identifier", "title", "downloads"], "rows": "1000", "page": str(page), "output": "json"}
            d = get_json("https://archive.org/advancedsearch.php?" + urllib.parse.urlencode(params, doseq=True))
            docs = d.get("response", {}).get("docs", [])
            total = d.get("response", {}).get("numFound", total)
            if not docs:
                break
            items.extend(docs)
            print("search API: %d items so far (total %s)" % (len(items), total), flush=True)
            page += 1
            time.sleep(1)
    except Exception as e:
        notes.append("The search API stopped after %d items: %s" % (len(items), e))
        print(notes[-1], flush=True)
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
        hit = next((keyed[group_key(x)] for x in spellings if group_key(x) in keyed), None)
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


def write_app_file(groups):
    """A small version for the app to bundle: name, key and item count of shows with at least 5 items."""
    shows = [{"name": g["name"], "key": g["key"], "items": g["items"]} for g in groups if g["items"] >= 5][:3000]
    json.dump({"shows": shows}, open(os.path.join(ROOT, "series_index_app.json"), "w", encoding="utf-8"), ensure_ascii=False)


def write_failure(notes):
    open(os.path.join(ROOT, "series_index_report.md"), "w", encoding="utf-8").write(
        "# Archive series index report\n\nNo shows could be listed this time.\n\n"
        + "\n".join("- " + n for n in notes) + "\n\n"
        "Nothing is broken: the app simply shows the RadioEchoes series only until a build succeeds.\n"
    )


def main():
    notes = []
    items, total, how = [], None, "none"
    try:
        items, total, how = fetch_items(notes)
    except Exception as e:  # never stop the build
        notes.append("Unexpected problem: %r" % (e,))
    if not items:
        notes.append("No items were read from the Internet Archive.")
        write_failure(notes)
        json.dump({"collection": COLLECTION, "scanned": 0, "total": total, "shows": []},
                  open(os.path.join(ROOT, "series_index.json"), "w", encoding="utf-8"))
        write_app_file([])
        print("no items; wrote a failure report")
        return
    try:
        groups, unnamed = group(items)
        keep = groups[:6000]
        json.dump(
            {"collection": COLLECTION, "scanned": len(items), "total": total, "shows": keep},
            open(os.path.join(ROOT, "series_index.json"), "w", encoding="utf-8"),
            ensure_ascii=False,
        )
        write_report(groups, unnamed, len(items), total, how)
        write_app_file(groups)
        if notes:
            with open(os.path.join(ROOT, "series_index_report.md"), "a", encoding="utf-8") as f:
                f.write("\n## Notes\n\n" + "\n".join("- " + n for n in notes) + "\n")
        print("done: %d items, %d shows" % (len(items), len(groups)))
    except Exception:
        import traceback
        notes.append("The %d items were read, but sorting them into shows failed:" % len(items))
        notes.append("`" + traceback.format_exc().strip().splitlines()[-1] + "`")
        print(traceback.format_exc(), flush=True)
        write_failure(notes)
        write_app_file([])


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
        "OTRR_Boston_Blackie_Singles": "Boston Blackie",
        "Our_Miss_Brooks_190_Episodes": "Our Miss Brooks",
        "TheSaintVincentPriceOTR": "The Saint Vincent Price",
        "OTRR Gunsmoke Singles": "Gunsmoke",
        "Fibber_McGee_and_Molly_410102": "Fibber McGee and Molly",
        "The Fred Allen Show 1948-11-28 George Jessel": "The Fred Allen Show",
        "Paul Harvey 1959 Manfred Von Richthofen": "Paul Harvey",
        "Texas Forest Service of a and M College 1956 Cool Clean Water": "Texas Forest Service of a and M College",
        "Suspense page 2": "Suspense",
        "Jack Benny 143 Eps": "Jack Benny",
        "Our Miss Brooks 178 Eps + 2 Auditions": "Our Miss Brooks",
        "CBS Radio Mystery Theater 10 Episodes Page": "CBS Radio Mystery Theater",
        "Removed": "",
        "1940s Home Service": "1940s Home Service",
        "X Minus 1": "X Minus 1",
        "X Minus 1 page 2": "X Minus 1",
        "X1": "",
        "0123456789abcdef0123": "",
    }
    bad = [(k, show_name(k), v) for k, v in cases.items() if show_name(k) != v]
    assert not bad, bad
    assert norm("The Shadow") == norm("Shadow") == "shadow"
    assert group_key("The Fred Allen Show") == group_key("Fred Allen") == "fred allen"
    assert group_key("Bob Hope Radio Show") == "bob hope"
    assert group_key("X Minus 1") == group_key("X Minus One")
    items = [
        {"title": "Suspense - 1949-08-04 - A", "downloads": 10},
        {"title": "Suspense 490811 B", "downloads": "5"},
        {"title": "The Shadow - 380102 - C"},
        {"title": "12345"},
    ]
    groups, unnamed = group(items)
    assert groups[0]["name"] == "Suspense" and groups[0]["items"] == 2 and groups[0]["downloads"] == 15, groups
    assert len(groups) == 2 and unnamed == ["12345"], (groups, unnamed)
    # the Archive sometimes sends a title (or other field) as a list, or leaves it out
    odd = [
        {"title": ["Dragnet - 490804 - A", "other"], "identifier": "d1", "downloads": ["12"]},
        {"title": [], "identifier": "OTRR_Dragnet_Singles", "downloads": None},
        {"title": None, "identifier": None},
        {"identifier": ["x"], "title": [None, "Dragnet 490811 B"]},
    ]
    g2, u2 = group(odd)
    assert g2[0]["name"] == "Dragnet" and g2[0]["items"] == 3 and g2[0]["downloads"] == 12, (g2, u2)
    assert len(u2) == 1, u2
    print("self-test passed")


if __name__ == "__main__":
    if "--selftest" in sys.argv:
        selftest()
    else:
        main()
