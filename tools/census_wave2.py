#!/usr/bin/env python3
"""Wave-2 census - measure the cleanup ground BEFORE editing any of it.

This is unit U0 of lux-vault/Plans/"Plan - AnyLogic cleanup wave 2.md": measurement, no edits.
It is read-only by construction (it opens files for reading and writes nothing but stdout), so it
is safe to run at any time, on any machine, including while other sessions work.

Why a committed script instead of numbers typed into a note: the plan's own rule is that every
number names the command that produced it. Re-run this and you get the same table, or a diff you
can explain.

  python tools/census_wave2.py                # the full census
  python tools/census_wave2.py --json         # same, machine-readable
  python tools/census_wave2.py --bucket agents

Buckets (derived from the tree + the committed target list, NOT from the _alp export - see
the note on list_targets.py at the bottom of this docstring):

  agents     model-package files with no Java twin in the AnyLogic export: the ones wave 1
             deliberately left alone. Derived here as "under energy/lux/model, absent from
             tools/format-targets-fullrun.txt, not an OL_* enum, not one of the 3 carve-outs".
  carveouts  the 3 files named in the target-list header as carved out.
  held       the 3 loader files held back for Ate's PR #39.
  formatted  the 138 files wave 1 ran the pipeline over (the committed target list).
  enums      the 41 OL_* enums - frozen floor F1, permanently excluded, reported for completeness.
  scaffold   everything else: port scaffolding and the zeroPackage the team owns.

NOTE on provenance: tools/list_targets.py derives the same buckets from the AnyLogic `_alp`
export at C:\\dev\\lux-refactor and refuses to run without it (list_targets.py:57). That export
exists only on machine 1, so this census derives the buckets from the committed target list
instead. The two agree wherever both can run; where they cannot, this script says so rather than
guessing.
"""

import argparse
import json
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(HERE)
SRC = "backend/merged/src/main/java"
TARGET_LIST = "tools/format-targets-fullrun.txt"

CARVE_OUTS = {"J_AVGC_data", "J_AssetsMetaData", "J_EAFuelVehicle"}
HELD = {
    "backend/merged/src/main/java/energy/lux/loader/J_PBLUtil.java",
    "backend/merged/src/main/java/energy/lux/loader/J_RemainingTotals.java",
    "backend/merged/src/main/java/energy/lux/loader/J_RemainingTotalsManager.java",
}

# tab = 4 columns, the width the readable-Java template measured at. The raw count (tab = 1
# column) reads lower on tab-indented files, which is why the plan's agent figures differ.
TABSTOP = 4
LONG = 100


def read(rel):
    with open(os.path.join(REPO, rel), encoding="utf-8", errors="replace") as fh:
        return fh.read()


def lines_of(text):
    ls = text.split("\n")
    if ls and ls[-1] == "":
        ls.pop()
    return ls


def buckets():
    targets = [l.strip() for l in read(TARGET_LIST).split("\n")
               if l.strip() and not l.startswith("#")]
    tset = set(targets)
    allj = []
    for dp, _d, ns in os.walk(os.path.join(REPO, SRC)):
        for n in sorted(ns):
            if n.endswith(".java"):
                allj.append(os.path.relpath(os.path.join(dp, n), REPO).replace(os.sep, "/"))
    b = {k: [] for k in ("agents", "carveouts", "held", "formatted", "enums", "scaffold")}
    for f in sorted(allj):
        base = os.path.basename(f)[:-len(".java")]
        pkg = os.path.dirname(f).split("/java/", 1)[-1]
        if f in tset:
            b["formatted"].append(f)
        elif base.startswith("OL_"):
            b["enums"].append(f)
        elif base in CARVE_OUTS:
            b["carveouts"].append(f)
        elif f in HELD:
            b["held"].append(f)
        elif pkg == "energy/lux/model":
            b["agents"].append(f)
        else:
            b["scaffold"].append(f)
    return b, targets


IMPORT_RE = re.compile(r"^import\s+(static\s+)?([\w.]+?)(?:\.(\*))?\s*;", re.M)


def file_stats(rel):
    text = read(rel)
    ls = lines_of(text)
    indent_tabs = sum(1 for l in ls if "\t" in l[:len(l) - len(l.lstrip())])
    trailing = sum(1 for l in ls if l != l.rstrip())
    # carry the block-comment state along the file, so each over-long line can be classified
    over, in_block, states = [], False, []
    for i, l in enumerate(ls):
        states.append(in_block)
        if len(l.expandtabs(TABSTOP)) > LONG:
            over.append((i + 1, l, in_block))
        _c, _s, _cm, in_block = split_line(l, in_block)

    # imports: duplicates are certain; "unused" is a candidate only - a name can appear in
    # javadoc or in a string, so this list is evidence to check, never an instruction to delete.
    imports = IMPORT_RE.findall(text)
    names, dupes, unused = [], [], []
    seen = set()
    body = IMPORT_RE.sub("", text)
    for _static, path, star in imports:
        full = path + (".*" if star else "")
        if full in seen:
            dupes.append(full)
        seen.add(full)
        names.append(full)
        if not star:
            simple = path.rsplit(".", 1)[-1]
            if not re.search(r"\b%s\b" % re.escape(simple), body):
                unused.append(full)
    return {
        "file": rel,
        "lines": len(ls),
        "tab_indented": indent_tabs,
        "trailing_ws": trailing,
        "over_long": len(over),
        "over_long_lines": over,
        "imports": len(names),
        "dupe_imports": dupes,
        "unused_import_candidates": unused,
        "reflective": "java.lang.reflect" in text,
    }


def split_line(raw, in_block):
    """Split one source line into (code, string_bodies, comment, still_in_block).

    A real scan, not a regex: a `//` inside a string literal is not a comment, and a `"` inside a
    comment does not open a string. The first version of this file used `line.strip().startswith`
    tests and got the kind-split wrong by 8 lines out of 3389 - hence the scan.
    """
    code, strings, comment = [], [], []
    i, n = 0, len(raw)
    while i < n:
        if in_block:
            end = raw.find("*/", i)
            if end < 0:
                comment.append(raw[i:])
                return "".join(code), "".join(strings), "".join(comment), True
            comment.append(raw[i:end + 2])
            i, in_block = end + 2, False
            continue
        c = raw[i]
        if c == "/" and i + 1 < n and raw[i + 1] == "/":
            comment.append(raw[i:])
            break
        if c == "/" and i + 1 < n and raw[i + 1] == "*":
            comment.append("/*")
            i, in_block = i + 2, True
            continue
        if c in "\"'":
            q, j = c, i + 1
            body = []
            while j < n:
                if raw[j] == "\\":
                    body.append(raw[j:j + 2])
                    j += 2
                    continue
                if raw[j] == q:
                    j += 1
                    break
                body.append(raw[j])
                j += 1
            strings.append("".join(body))
            code.append(q + q)                       # keep the quotes, drop the body
            i = j
            continue
        code.append(c)
        i += 1
    return "".join(code), "".join(strings), "".join(comment), in_block


def width(s):
    return len(s.expandtabs(TABSTOP))


def classify_long(raw, in_block):
    """Why is this line over %d columns? - the question unit U6 has to answer per line.""" % LONG
    code, strings, comment, _ = split_line(raw, in_block)
    if not code.strip():
        return "comment"                              # the whole line is comment text
    if code.lstrip().startswith("@"):
        return "annotation"
    if width(code) <= LONG:
        # the code alone fits; something that was blanked pushed it over
        return "string" if strings and width(code) + len("".join(strings)) > LONG else "comment"
    return "other"                                    # genuinely long code


DECL_RE = re.compile(r"^[ \t]*(?:@\w+[^\n]*\n[ \t]*)*"
                     r"(?P<mods>(?:public|protected|private|static|final|abstract|default|"
                     r"synchronized|native|strictfp|sealed|non-sealed)\s+)*"
                     r"(?P<rest>[\w<>\[\],.?\s]*?\b(?P<name>\w+)\s*[({;=])", re.M)


def javadoc_stats(rel):
    """Public top-level declarations carrying a /** */ immediately above them, and those without.

    Scanned on a comment- and string-masked copy so that a `public` inside a comment or a string
    cannot be counted as a declaration. Only declarations at brace depth 0 or 1 (the type itself
    and its direct members) count - locals and lambda bodies are not documentation ground.
    """
    text = read(rel)
    ls = lines_of(text)
    masked, in_block = [], False
    for raw in ls:
        code, _s, _c, in_block = split_line(raw, in_block)
        masked.append(code)

    have = miss = 0
    missing = []
    depth = 0
    for idx, code in enumerate(masked):
        stripped = code.strip()
        is_decl = (depth <= 1 and re.match(r"^(public|protected)\b", stripped)
                   and not stripped.startswith("//"))
        if is_decl:
            # Walk back over blank and annotation lines using the RAW text: a javadoc line is
            # blank once masked, so walking back over `masked` would step straight past the very
            # thing being looked for.
            j = idx - 1
            while j >= 0 and (not ls[j].strip() or masked[j].strip().startswith("@")):
                j -= 1
            if j >= 0 and ls[j].strip().endswith("*/"):
                have += 1
            else:
                miss += 1
                missing.append((idx + 1, stripped[:70]))
        depth += code.count("{") - code.count("}")
    return have, miss, missing


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--json", action="store_true")
    ap.add_argument("--bucket", help="only this bucket")
    ap.add_argument("--detail", action="store_true", help="per-file rows for the chosen bucket")
    a = ap.parse_args(argv)

    b, targets = buckets()
    out = {}
    for name, files in b.items():
        if a.bucket and name != a.bucket:
            continue
        rows = [file_stats(f) for f in files]
        jd = [javadoc_stats(f) for f in files]
        longs = [classify_long(l, blk) for r in rows for _n, l, blk in r["over_long_lines"]]
        out[name] = {
            "files": len(files),
            "lines": sum(r["lines"] for r in rows),
            "tab_indented": sum(r["tab_indented"] for r in rows),
            "files_with_tabs": sum(1 for r in rows if r["tab_indented"]),
            "trailing_ws": sum(r["trailing_ws"] for r in rows),
            "over_long": sum(r["over_long"] for r in rows),
            "over_long_kinds": {k: longs.count(k) for k in ("string", "comment", "annotation", "other")},
            "dupe_imports": sum(len(r["dupe_imports"]) for r in rows),
            "unused_import_candidates": sum(len(r["unused_import_candidates"]) for r in rows),
            "javadoc_present": sum(h for h, _m, _x in jd),
            "javadoc_missing": sum(m for _h, m, _x in jd),
            "reflective_files": [r["file"].split("/")[-1] for r in rows if r["reflective"]],
            "rows": rows if a.detail else None,
        }

    if a.json:
        print(json.dumps(out, indent=2, default=str))
        return 0

    hdr = ("bucket", "files", "lines", "tabln", "trailWS", ">100", "dupImp", "unusedImp?", "jdoc+", "jdoc-")
    print("%-10s %6s %7s %7s %8s %6s %7s %11s %6s %6s" % hdr)
    for name, d in out.items():
        print("%-10s %6d %7d %7d %8d %6d %7d %11d %6d %6d" % (
            name, d["files"], d["lines"], d["tab_indented"], d["trailing_ws"], d["over_long"],
            d["dupe_imports"], d["unused_import_candidates"], d["javadoc_present"],
            d["javadoc_missing"]))
    print("\nover-long lines by kind (tab=%d, >%d cols):" % (TABSTOP, LONG))
    for name, d in out.items():
        if d["over_long"]:
            print("  %-10s %s" % (name, d["over_long_kinds"]))
    for name, d in out.items():
        if d["reflective_files"]:
            print("\n%s: files importing java.lang.reflect (F5 - no member moves): %s"
                  % (name, ", ".join(sorted(d["reflective_files"]))))
    if a.detail:
        for name, d in out.items():
            print("\n--- %s ---" % name)
            print("%-52s %6s %6s %5s" % ("file", "lines", "tabln", ">100"))
            for r in d["rows"]:
                print("%-52s %6d %6d %5d" % (r["file"].split("/")[-1], r["lines"],
                                             r["tab_indented"], r["over_long"]))
    return 0


if __name__ == "__main__":
    sys.exit(main())
