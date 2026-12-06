#!/usr/bin/env python3
"""Writes CHANGELOG.md from launcher/src/com/beacon/home/Changelog.java, the same list the app's
Updates & downloads menu shows. Run from the repo root: python3 .github/scripts/changelog_md.py"""
import re, sys

SRC = "launcher/src/com/beacon/home/Changelog.java"
OUT = "CHANGELOG.md"

def tokens(text):
    """Yields ('new',), ('str', s), ('null',) and ('end',) tokens for the ENTRIES array."""
    i = 0
    while i < len(text):
        if text.startswith("new Entry(", i):
            yield ("new",); i += 10; continue
        c = text[i]
        if c == '"':
            j, buf = i + 1, []
            while text[j] != '"':
                if text[j] == "\\":
                    n = text[j + 1]
                    if n == "u":
                        buf.append(chr(int(text[j + 2:j + 6], 16))); j += 6; continue
                    buf.append({"n": "\n", "t": "\t"}.get(n, n)); j += 2; continue
                buf.append(text[j]); j += 1
            yield ("str", "".join(buf)); i = j + 1; continue
        if text.startswith("null", i):
            yield ("null",); i += 4; continue
        if text.startswith("};", i):
            yield ("end",); return
        if text.startswith("//", i):
            i = text.index("\n", i); continue
        i += 1

def entries(java):
    body = java[java.index("ENTRIES = {") + len("ENTRIES = {"):]
    out, cur = [], None
    for t in tokens(body):
        if t[0] in ("new", "end"):
            if cur: out.append(cur)
            cur = [] if t[0] == "new" else None
            if t[0] == "end": break
        elif cur is not None:
            cur.append(t[1] if t[0] == "str" else None)
    res = []
    for e in out:
        title, date, summary, image, *changes = e
        res.append(dict(title=title, date=date, summary=summary, image=image, changes=changes))
    return res

def main():
    java = open(SRC, encoding="utf-8").read()
    es = entries(java)
    if not es: sys.exit("no entries found")
    lines = [
        "# beacon changelog",
        "",
        "Every beacon update, newest first. The launcher's Menu > Updates & downloads shows the latest 10.",
        "",
        "_This page is made automatically from [Changelog.java](%s), so please don't edit it by hand._" % SRC,
        "",
    ]
    for e in es:
        lines += ["## %s" % e["title"], "", "**%s** · %s" % (e["date"], e["summary"]), ""]
        if e["image"] and e["image"].startswith("asset:"):
            lines += ['<img src="launcher/assets/%s" width="480" alt="%s">' % (e["image"][6:], e["title"]), ""]
        lines += ["- %s" % c for c in e["changes"]] + [""]
    open(OUT, "w", encoding="utf-8").write("\n".join(lines))
    print("wrote %d entries to %s" % (len(es), OUT))

main()
