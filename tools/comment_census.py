#!/usr/bin/env python3
"""Comment census - measures how much of the AnyLogic-era commentary survived the port, per file.

The comment verifier (tools/comment_verifier.py) answers "did the CODE survive?". This tool answers the
complementary question Track A needs before it edits anything: "did the COMMENTS survive, and where did
they not?". It is a measuring instrument only - it never writes a Java file.

Two source layouts, because the AnyLogic export stores them differently:

  classes  <alp-Classes-dir> <lux2-dir>
           `Class.X.java` in the export vs `X.java` in lux2. One file in, one file out.

  agents   <alp-Agents-dir> <lux2-dir>
           `<Agent>/Code/*.java` in the export (Functions.java, AdditionalClassCode.java, Events.java)
           vs the single `<Agent>.java` in lux2. Many files in, one file out.

Per pair it reports three numbers, and the third is the one that matters:

  cmtO / cmtL   comment LINES in original / in lux2. A blunt count - a file can score equal here while
                the texts differ, so it is never used alone.
  MISS          authored comment TEXTS (whitespace-normalised, compared as a multiset) present in the
                original and absent from the lux2 twin. This is the actual restoration backlog.
  gen           the same difference, for AnyLogic's machine-written ALCODESTART/ALCODEEND region markers.
                Reported separately and never added to MISS: the port was right to drop them.
  tok%          lux2 code tokens as a percentage of the original's, comments stripped. The disambiguator:
                MISS on a file at ~100% tok% is comment abridgement and therefore Track A work; MISS on a
                file at 1-10% tok% means the CODE was never ported, so its comments are missing for a
                reason no comment edit can fix - that belongs in the port completeness register, not here.

Measured on this repo, 2026-07-25 (Track A phase 1):

    python tools/comment_census.py classes \
        --exclude J_EAFuelVehicle.java --exclude J_AssetsMetaData.java --exclude J_AVGC_data.java \
        --exclude-prefix OL_ \
        C:/dev/lux-refactor/zero_engine-main/zero_engine-main/_alp/Classes \
        backend/merged/src/main/java/energy/lux/model

    135 pairs, 0 files with any missing comment text. The port did not abridge the Classes: every
    comment of every `Class.*.java` original is present verbatim in its lux2 twin, in the same order.
    Track A phase 1 therefore restores nothing - there is nothing to restore. (Without the excludes:
    138 pairs, 2 missing texts, both in J_EAFuelVehicle - the one file the provenance verifier also
    reports as code-different, and another track's to fix.)

    python tools/comment_census.py agents  (same trees, _alp/Agents)

    17 pairs, 326 missing authored texts + 494 ALCODE markers. Of the 326, 208 sit on agents that were
    never really ported (GCIndustry 75 @ 1% tok%, GCDistrictHeating 71 @ 10%, EnergyDataViewer 56 @ 1%,
    UI_EnergyAsset 6 @ 4%) and are port-completeness work, not comment work. The genuine comment
    backlog is 118 texts across five agents whose code IS ported: EnergyCoop 54 @ 83%,
    GCNeighborhood 26 @ 85%, ConnectionOwner 22 @ 73%, EnergyModel 12 @ 138%, GridConnection 4 @ 103%.
    Eight further agents - GridNode, GridOperator, GIS_Object, EnergySupplier, NationalEnergyMarket,
    GCHouse, UI_GridNode, Actor - lost no authored comment at all.

Exit code is always 0: this tool measures, it does not gate. The gate is comment_verifier.py.
"""

import argparse
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from comment_verifier import read_java, strip_comments, tokenize  # noqa: E402


# ------------------------------------------------------------------------------ comment extraction
#
# Both functions below walk Java with the same lexer discipline comment_verifier uses: a `//` inside a
# string literal is code, not a comment, and an escaped quote does not end a string. They differ from
# strip_comments only in keeping what it throws away.


def _scan(src, on_comment, on_newline=None):
    """Walk src, calling on_comment(text, start_line) for every comment and on_newline(line) per line."""
    i, n, line = 0, len(src), 0
    while i < n:
        if src.startswith('"""', i):  # text block
            i += 3
            while i < n and not src.startswith('"""', i):
                if src[i] == "\n":
                    line += 1
                if src[i] == "\\":
                    i += 1
                i += 1
            i += 3
            continue
        c = src[i]
        if c == '"' or c == "'":
            i += 1
            while i < n and src[i] != c:
                if src[i] == "\\":
                    i += 1
                    i += 1
                    continue
                if src[i] == "\n":
                    line += 1
                i += 1
            i += 1
            continue
        if src.startswith("//", i):
            start, at = i, line
            while i < n and src[i] != "\n":
                i += 1
            on_comment(src[start:i], at)
            continue
        if src.startswith("/*", i):
            start, at = i, line
            i += 2
            while i < n and not src.startswith("*/", i):
                if src[i] == "\n":
                    line += 1
                    if on_newline:
                        on_newline(line)
                i += 1
            i += 2
            on_comment(src[start:i], at)
            continue
        if c == "\n":
            line += 1
        i += 1


def comment_lines(src):
    """Set of 0-based line numbers carrying comment text (a block comment marks every line it spans)."""
    lines = set()
    _scan(src, lambda text, at: lines.add(at), lambda ln: lines.add(ln))
    return lines


def comment_texts(src):
    """Ordered list of comment texts, whitespace-normalised so reindentation is not read as a change."""
    out = []
    _scan(src, lambda text, at: out.append(" ".join(text.split())))
    return out


def is_generated(text):
    """True for AnyLogic's own code-region delimiters - `/*ALCODESTART::<epoch-ms>*/` and `/*ALCODEEND*/`.
    The IDE writes these to mark where a user-edited block begins and ends; they carry no modeller
    meaning and the port was right to drop them. Counting them as lost commentary inflates the agent
    backlog roughly two-fold, so they get their own column rather than being silently merged in."""
    t = text.strip()
    return t.startswith("/*ALCODESTART::") or t == "/*ALCODEEND*/"


def missing_texts(original, lux2):
    """Comment texts in `original` absent from `lux2`, as a multiset difference (order-insensitive, so a
    comment that merely moved is not reported as lost). Returns (authored, generated)."""
    missing = list(comment_texts(original))
    for t in comment_texts(lux2):
        if t in missing:
            missing.remove(t)
    return [t for t in missing if not is_generated(t)], [t for t in missing if is_generated(t)]


# ---------------------------------------------------------------------------------------- pairing


def pairs_classes(alp, lux):
    for fn in sorted(os.listdir(alp)):
        if not (fn.startswith("Class.") and fn.endswith(".java")):
            continue
        base = fn[len("Class."):]
        twin = os.path.join(lux, base)
        yield base[:-5], [os.path.join(alp, fn)], twin if os.path.exists(twin) else None


def pairs_agents(alp, lux):
    for name in sorted(os.listdir(alp)):
        code = os.path.join(alp, name, "Code")
        if not os.path.isdir(code):
            continue  # agent with no Java behaviour of its own (Levels/Variables only)
        srcs = [os.path.join(code, f) for f in sorted(os.listdir(code)) if f.endswith(".java")]
        twin = os.path.join(lux, name + ".java")
        yield name, srcs, twin if os.path.exists(twin) else None


# ------------------------------------------------------------------------------------------- main


def main():
    ap = argparse.ArgumentParser(description="Comment census: what survived the port, per file.")
    ap.add_argument("layout", choices=("classes", "agents"))
    ap.add_argument("alp_dir")
    ap.add_argument("lux2_dir")
    ap.add_argument("--exclude", action="append", default=[],
                    help="lux2 basename to skip, e.g. J_AVGC_data.java (repeatable)")
    ap.add_argument("--exclude-prefix", action="append", default=[],
                    help="skip lux2 basenames starting with this, e.g. OL_ (repeatable)")
    ap.add_argument("--show", type=int, default=0,
                    help="print the first N missing comment texts per file (0 = counts only)")
    args = ap.parse_args()

    pair_fn = pairs_classes if args.layout == "classes" else pairs_agents
    rows, no_twin, skipped = [], [], 0

    for name, srcs, twin in pair_fn(args.alp_dir, args.lux2_dir):
        base = name + ".java"
        if base in args.exclude or any(base.startswith(p) for p in args.exclude_prefix):
            skipped += 1
            continue
        if twin is None:
            no_twin.append(base)
            continue
        original = "\n".join(read_java(s) for s in srcs)
        lux2 = read_java(twin)
        miss, gen = missing_texts(original, lux2)
        to, tl = len(tokenize(strip_comments(original))), len(tokenize(strip_comments(lux2)))
        rows.append({
            "name": name, "miss": miss, "gen": gen,
            "cmtO": len(comment_lines(original)), "cmtL": len(comment_lines(lux2)),
            "tokO": to, "tokL": tl, "tokpct": (100.0 * tl / to) if to else 0.0,
        })

    rows.sort(key=lambda r: -len(r["miss"]))
    width = max([len(r["name"]) for r in rows] + [16])
    print(f"{'file':{width}s} {'cmtO':>5s} {'cmtL':>5s} {'MISS':>5s} {'gen':>4s} |"
          f" {'tokO':>6s} {'tokL':>6s} {'tok%':>5s}")
    for r in rows:
        print(f"{r['name']:{width}s} {r['cmtO']:5d} {r['cmtL']:5d} {len(r['miss']):5d} {len(r['gen']):4d} |"
              f" {r['tokO']:6d} {r['tokL']:6d} {r['tokpct']:4.0f}%")
        for t in r["miss"][:args.show]:
            print(f"      - {t[:150]}")

    total = sum(len(r["miss"]) for r in rows)
    dirty = sum(1 for r in rows if r["miss"])
    print(f"\npairs compared      : {len(rows)}")
    print(f"files missing text  : {dirty}")
    print(f"missing comments    : {total}   (+ {sum(len(r['gen']) for r in rows)} AnyLogic ALCODE markers, correctly dropped)")
    if skipped:
        print(f"skipped (excluded)  : {skipped}")
    if no_twin:
        print(f"no lux2 twin        : {len(no_twin)}   ({', '.join(no_twin)})")
    return 0


if __name__ == "__main__":
    sys.exit(main())
