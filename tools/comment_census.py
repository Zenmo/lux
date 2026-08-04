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
  tok%          lux2 code tokens as a percentage of the original's, comments stripped. A first, crude
                separator between comment work and port-completeness work - and crude is the word: see
                --attribute below, which replaces it and contradicts it.

`--attribute` (agents only) is the column to plan against. It walks the export's per-function records and
asks, for every missing comment, whether the function it lived in exists in the lux2 twin at all:

  onPorted      the comment was dropped from a function that IS in lux2. Restorable, and the only real
                comment backlog.
  onAbsentFn    the comment belonged to a function the port never carried over. Nothing to restore it
                next to; putting it back would mean porting the function. Port-completeness work.

The two columns are consumed from the same file-level MISS multiset, so onPorted + onAbsentFn == MISS
exactly, and no comment is counted twice.

Measured on this repo, 2026-07-25 (Track A phase 1):

    python tools/comment_census.py classes \
        --exclude J_EAFuelVehicle.java --exclude J_AssetsMetaData.java --exclude J_AVGC_data.java \
        --exclude-prefix OL_ \
        C:/dev/lux-refactor/zero_engine-main/zero_engine-main/_alp/Classes \
        backend/merged/src/main/java/energy/lux/Engine

    135 pairs, 0 files with any missing comment text. The port did not abridge the Classes: every
    comment of every `Class.*.java` original is present verbatim in its lux2 twin, in the same order.
    Track A phase 1 therefore restores nothing - there is nothing to restore. (Without the excludes:
    138 pairs, 2 missing texts, both in J_EAFuelVehicle - the one file the provenance verifier also
    reports as code-different, and another track's to fix.)

    python tools/comment_census.py agents --attribute  (same trees, _alp/Agents)

    17 pairs, 326 missing authored texts + 494 ALCODE markers. Attributed per function:

        restorable (comment abridgement in a ported function) :   2
        on a function the port never carried over            : 324

    Two. Not 118. Track A phase 1 read the five high-tok% agents (EnergyCoop 54 @ 83%, GCNeighborhood
    26 @ 85%, ConnectionOwner 22 @ 73%, EnergyModel 12 @ 138%, GridConnection 4 @ 103%) as a 118-comment
    comment backlog; phase 2 measured it per function and 116 of the 118 turned out to sit on functions
    that are not in lux2 at all. EnergyCoop is missing 9 whole functions (the financial subsystem
    f_updateFinances/f_doEnergyTransaction/f_totalFinances/f_totalAssetDepreciation/f_totalMembersBalance
    /f_setInitPriceBands/f_setElectricityPriceBands plus f_returnKPIData and f_fillAnnualDatasetsOLD) and
    both nfATO events; ConnectionOwner the same financial four; GCNeighborhood one dead battery routine
    no AnyLogic code calls. tok% could not see this because the port ADDED functions of its own that
    keep the token count high while original functions are absent - which is exactly why --attribute
    exists. The 2 real ones: EnergyModel f_performEnergyBalanceCheck, UI_EnergyAsset AdditionalClassCode.

Exit code is always 0: this tool measures, it does not gate. The gate is comment_verifier.py.
"""

import argparse
import os
import re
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


# ------------------------------------------------------------------------------------ attribution
#
# MISS alone says how many comments are gone; it does not say whether they COULD be put back. A comment
# that sat inside a function the port never carried over has nowhere to go: restoring it would mean
# restoring the function, which is code work, not comment work. `--attribute` splits MISS on exactly that
# line, per function, and is the only column Track A should plan against.
#
# The tok% column was the earlier proxy for this and it is a bad one: an agent file can score 83% while a
# quarter of its functions are absent, because the port ADDED functions of its own that make up the token
# count. Measured 2026-07-25 on EnergyCoop: tok% 83, and all 54 missing comments on 9 absent functions.


def _blank_comments(src):
    """Return src with every comment character replaced by a space, length and newlines preserved.

    Needed because brace-matching a Java function must not count braces that live inside a comment or a
    string literal - `/*} else if (...) {*/` is a real pattern in this codebase and it breaks a naive
    matcher. Keeping the length means offsets found here still index into the original text."""
    out = list(src)
    i, n = 0, len(src)
    while i < n:
        c = src[i]
        if c in "\"'":
            q, j = c, i + 1
            while j < n:
                if src[j] == "\\":
                    out[j] = " "
                    if j + 1 < n:
                        out[j + 1] = " "
                    j += 2
                    continue
                if src[j] == q or src[j] == "\n":
                    break
                out[j] = " "
                j += 1
            i = j + 1
        elif src.startswith("//", i):
            j = src.find("\n", i)
            j = n if j < 0 else j
            for k in range(i, j):
                out[k] = " "
            i = j
        elif src.startswith("/*", i):
            j = src.find("*/", i + 2)
            j = n if j < 0 else j + 2
            for k in range(i, j):
                if src[k] != "\n":
                    out[k] = " "
            i = j
        else:
            i += 1
    return "".join(out)


def split_alp_functions(src):
    """Split an _alp `Functions.java` into [(name, block)].

    The export writes one function per record: a signature line, then a line that opens with
    `{/*ALCODESTART::<epoch-ms>*/`, the body, and `/*ALCODEEND*/}`. The marker line is the reliable
    delimiter - signatures span generics and varargs, the marker never does."""
    lines = src.split("\n")
    out, name, cur = [], None, []
    for i, ln in enumerate(lines):
        if ln.startswith("{/*ALCODESTART::") and i > 0:
            header = cur.pop() if cur else ""
            if name is not None:
                out.append((name, "\n".join(cur)))
            m = re.search(r"(\w+)\s*\(", header)
            name, cur = (m.group(1) if m else header.strip()), [ln]
        else:
            cur.append(ln)
    if name is not None:
        out.append((name, "\n".join(cur)))
    return out


def lux_function_body(src, fn):
    """The text of function `fn` in a lux2 file - signature through its matching close brace - or None.

    None means the port carried no function of that name, which is the whole point of the column."""
    blanked = _blank_comments(src)
    for m in re.finditer(r"^[^\n]*\b" + re.escape(fn) + r"\s*\([^;{]*\)\s*\{", blanked, re.M):
        depth, k = 0, m.end() - 1
        while k < len(blanked):
            if blanked[k] == "{":
                depth += 1
            elif blanked[k] == "}":
                depth -= 1
                if depth == 0:
                    return src[m.start():k + 1]
            k += 1
    return None


def attribute(srcs, twin_src, file_missing):
    """Split an agent's missing comments per _alp function.

    `file_missing` is the file-level MISS multiset; every text attributed here is consumed from a copy of
    it, so the two views reconcile exactly and a comment is never counted twice. A comment that the
    function-level view would call lost but whose text occurs elsewhere in the twin is therefore NOT
    counted - the file-level answer wins, because the text did survive somewhere.

    Returns (on_ported, on_absent, absent_names). `on_ported` is [(fn, [texts])] - comments lost from a
    function that DOES exist in lux2, i.e. real comment abridgement and real Track A work. `on_absent` is
    the same shape for functions with no lux2 twin: port-completeness work, not comment work.

    The split is driven by the ALCODESTART marker, not by the file name: `Functions.java` and
    `Events.java` both carry one marked record per member and are split per member. Files without a
    marker - `AdditionalClassCode.java` - are raw class body that the extractor merges into the lux2 class
    whole (under its `// ---- AdditionalClassCode ----` header), so they are compared against the whole
    twin and never reported as an absent function."""
    pool = list(file_missing)
    on_ported, on_absent, absent = [], [], []
    for path in srcs:
        src = read_java(path)
        whole_file = "{/*ALCODESTART::" not in src
        blocks = [(os.path.basename(path), src)] if whole_file else split_alp_functions(src)
        for name, block in blocks:
            body = twin_src if whole_file else lux_function_body(twin_src, name)
            texts = [t for t in comment_texts(block) if not is_generated(t)]
            if body is None:
                absent.append(name)
            have = list(comment_texts(body)) if body is not None else []
            miss = []
            for t in texts:
                if t in have:
                    have.remove(t)
                elif t in pool:
                    pool.remove(t)
                    miss.append(t)
            if miss:
                (on_absent if body is None else on_ported).append((name, miss))
    return on_ported, on_absent, absent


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


# -------------------------------------------------------------------------------------- self-test


_ALP_FIXTURE = '''double f_kept(double x)
{/*ALCODESTART::1600000000001*/
// a note the port dropped
return x * 2;
/*ALCODEEND*/}

double f_gone()
{/*ALCODESTART::1600000000002*/
// a note on code that is not in lux2
/*if (old) {
	traceln("brace trap");
}*/
return 0;
/*ALCODEEND*/}

double f_bracetrap()
{/*ALCODESTART::1600000000003*/
// kept in lux2
return 1;
/*ALCODEEND*/}
'''

_LUX_FIXTURE = '''package energy.lux.Engine;

public class Fixture {

double f_kept(double x) {
return x * 2;
}

double f_bracetrap() {
	String s = "a } inside a string";   // and a } inside a line comment
	/* and a } inside a block comment */
	// kept in lux2
	return 1;
}
}
'''


def _self_test():
    """Red-check the attribution, because the whole ported/absent verdict rests on one brace matcher.

    Four traps in one fixture: a comment dropped from a function that IS ported (must be restorable);
    a comment on a function that is NOT ported (must not be); and a ported function whose body carries
    a `}` inside a string literal, a line comment and a block comment - a naive matcher closes the body
    early there and would report the function's own comments as lost."""
    import tempfile

    tmp = tempfile.mkdtemp(prefix="comment_census_selftest_")
    alp = os.path.join(tmp, "Functions.java")
    open(alp, "w", encoding="utf-8").write(_ALP_FIXTURE)
    lux = _LUX_FIXTURE

    miss, _ = missing_texts(_ALP_FIXTURE, lux)
    ported, on_absent, absent = attribute([alp], lux, miss)
    got_ported = sorted((fn, len(t)) for fn, t in ported)
    got_absent = sorted((fn, len(t)) for fn, t in on_absent)

    cases = [
        # f_gone carries two authored comments: the line note and the commented-out `if (old) { ... }`.
        ("file-level MISS", len(miss), 3),
        ("restorable (f_kept only)", got_ported, [("f_kept", 1)]),
        ("on an absent function (f_gone only)", got_absent, [("f_gone", 2)]),
        ("absent functions named", sorted(absent), ["f_gone"]),
        ("f_bracetrap body found whole", "kept in lux2" in (lux_function_body(lux, "f_bracetrap") or ""), True),
        ("onPorted + onAbsentFn == MISS", sum(n for _, n in got_ported) + sum(n for _, n in got_absent), len(miss)),
    ]
    failures = 0
    for label, got, want in cases:
        ok = got == want
        failures += 0 if ok else 1
        print("%-4s %-40s expected %-20r got %r" % ("ok" if ok else "FAIL", label, want, got))
    print("\nself-test: %d case(s), %d failure(s)   (scratch: %s)" % (len(cases), failures, tmp))
    return 1 if failures else 0


# ------------------------------------------------------------------------------------------- main


def main():
    if "--self-test" in sys.argv[1:]:
        return _self_test()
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
    ap.add_argument("--attribute", action="store_true",
                    help="agents only: split MISS into comments lost from a PORTED function (restorable, "
                         "Track A work) and comments belonging to a function with no lux2 twin (register "
                         "work). Also names the absent functions.")
    args = ap.parse_args()
    if args.attribute and args.layout != "agents":
        ap.error("--attribute is agents-only (the Classes are one file in, one file out)")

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
        row = {
            "name": name, "miss": miss, "gen": gen,
            "cmtO": len(comment_lines(original)), "cmtL": len(comment_lines(lux2)),
            "tokO": to, "tokL": tl, "tokpct": (100.0 * tl / to) if to else 0.0,
        }
        if args.attribute:
            row["ported"], row["onAbsent"], row["absent"] = attribute(srcs, lux2, miss)
        rows.append(row)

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

    if args.attribute:
        print(f"\n{'file':{width}s} {'MISS':>5s} {'onPorted':>9s} {'onAbsentFn':>11s} | functions with no lux2 twin")
        tp = ta = 0
        for r in rows:
            p = sum(len(t) for _, t in r["ported"])
            a = sum(len(t) for _, t in r["onAbsent"])
            tp, ta = tp + p, ta + a
            absent = ", ".join(r["absent"]) if r["absent"] else "-"
            print(f"{r['name']:{width}s} {len(r['miss']):5d} {p:9d} {a:11d} | {absent}")
            for fn, texts in r["ported"]:
                print(f"      restorable, in {fn}: {len(texts)}")
                for t in texts[:args.show]:
                    print(f"          - {t[:140]}")
        print(f"\nrestorable (comment abridgement in a ported function) : {tp}")
        print(f"on a function the port never carried over             : {ta}")
        print(f"                                                sum   : {tp + ta}  (= MISS {total})")
        print("The second number is port-completeness work: the comment cannot be put next to code that")
        print("is not there. Only the first number is a comment backlog.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
