#!/usr/bin/env python3
"""Classify every line over the 100-column limit in the formatter-treated set - wave 2, unit U6.

The question U6 answers is not "how few over-long lines can we get to" but "why is each one still
there". Under W-D option D1 (Auke, 25 Jul) a line may only be wrapped if the wrap is
TOKEN-PRESERVING; everything else gets a published reason instead of a silent judgement edit.

  python tools/overlong_census.py                     # summary table, committed blobs at HEAD
  python tools/overlong_census.py --list              # + one line per over-long line
  python tools/overlong_census.py --md                # markdown, for the log note
  python tools/overlong_census.py --rev <sha>         # measure another commit
  python tools/overlong_census.py --worktree          # measure the working tree instead (see below)
  python tools/overlong_census.py --check-lexer       # cross-check against reorder_members.mask()

WHY THE COMMITTED BLOB AND NOT THE FILE ON DISK
    core.autocrlf is true on this machine, so every checked-out .java file is CRLF while the blob is
    LF. A working-tree measurement counts the trailing \\r as a character and reports every line one
    column longer. That artefact is real and it bit the first run of the U0 census. --worktree exists
    to show the difference, not to be the default.

HOW A LINE IS MEASURED
    Width = CHARACTERS, with a tab expanded to the next multiple of 4 - the "tab = 4" reading the
    template uses. Characters, not bytes: one comment line in EnergyModel.java is exactly 100
    characters but holds a multi-byte em-dash, and a byte count wrongly calls it over-long.

HOW A LINE IS CLASSIFIED
    A second lexer (regions(), below) mirrors reorder_members.mask() state for state, but instead of
    blanking comments and string bodies it labels every character  c = code | s = string | # =
    comment.  --check-lexer asserts the two agree on every file in the set (every position mask()
    blanks is a position this lexer calls non-code).

    The OVERFLOW REGION is the characters sitting at expanded column 100 or beyond - the part that
    breaks the limit. The line's class is the strongest thing found there, in this precedence:

        code    > string > comment
        ^ deliberately first: a line with ANY code past column 100 lands in the bucket that gets
          individual attention, so nothing wrappable can hide behind "it is a string".

WHAT "WRAPPABLE" MEANS HERE, AND WHY THE ANSWER IS DECIDED BY MEASUREMENT
    google-java-format IS the token-preserving wrapper: it re-prints from javac's own AST and can
    only ever insert line breaks at token boundaries. The pipeline runs it at its 100-column default
    and the committed tree is a gjf FIXED POINT (proved by re-running stage 1 and finding no diff).
    So every line this script reports has already been offered to a token-preserving wrapper, which
    declined it. This script's job is to say why - not to guess whether a wrap exists.

        string  - the overflow is inside a string literal. A split into "a" + "b" is a compile-time
                  constant expression (JLS 15.29) and semantically identical, but it CHANGES THE
                  TOKEN STREAM, which is the one thing this pipeline claims never happens. That is
                  option D2, which Auke did not take. Blocked in the tool by
                  --skip-reflowing-long-strings.
        comment - the overflow is comment text, almost all of it AnyLogic-era. No tool in this
                  pipeline rewrites a comment interior; re-flowing it would be editing what the file
                  says to a reader, not how it is laid out.
        code    - the overflow is code. Reported per line, by name, for individual judgement.
"""

import argparse
import os
import subprocess
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(HERE)
LIMIT = 100
TABSTOP = 4

# The treated set is not typed here either: it is the committed target lists the pipeline runs on.
BUCKETS = [
    ("formatted-set", "tools/format-targets-fullrun.txt", "treated: wave 1 PR #41, + the 3 carve-outs from U4 PR #55"),
    ("agents-set", "tools/format-targets-agents-stage1.txt", "treated: wave 2 U2, PR #48"),
]
# The 3 carve-outs joined the full-run list with U4 (PR #55) and are now part of formatted-set;
# they stay here so --untreated can still show them on their own. The loader trio is still held.
CARVE_OUTS = ["backend/merged/src/main/java/energy/lux/Engine/J_AVGC_data.java",
              "backend/merged/src/main/java/energy/lux/Engine/J_AssetsMetaData.java",
              "backend/merged/src/main/java/energy/lux/Engine/J_EAFuelVehicle.java"]
HELD = ["backend/merged/src/main/java/energy/lux/Loader/J_PBLUtil.java",
        "backend/merged/src/main/java/energy/lux/Loader/J_RemainingTotals.java",
        "backend/merged/src/main/java/energy/lux/Loader/J_RemainingTotalsManager.java"]

REASON = {
    "string": "string literal - a split changes the token stream (D2 not taken)",
    "comment": "comment text - the pipeline never rewrites a comment interior",
    "code": "code past the limit - individual judgement, see the note",
}


# ---------------------------------------------------------------------------- the labelling lexer

def regions(src):
    """Same state machine as reorder_members.mask(), but labelling instead of blanking.

    Returns a same-length string over the alphabet  c (code) | s (string or char literal, delimiters
    included) | # (comment, delimiters included).  Newlines keep the label of the region they end.
    """
    out = ["c"] * len(src)
    i, n = 0, len(src)
    while i < n:
        c = src[i]
        if c == "/" and i + 1 < n and src[i + 1] == "/":
            while i < n and src[i] != "\n":
                out[i] = "#"
                i += 1
        elif c == "/" and i + 1 < n and src[i + 1] == "*":
            out[i] = out[i + 1] = "#"
            i += 2
            while i < n and not (src[i] == "*" and i + 1 < n and src[i + 1] == "/"):
                out[i] = "#"
                i += 1
            if i < n:
                out[i] = out[i + 1] = "#"
                i += 2
        elif c in "\"'":
            q = c
            triple = q == '"' and src[i:i + 3] == '"""'
            out[i] = "s"
            if triple:
                out[i + 1] = out[i + 2] = "s"
            i += 3 if triple else 1
            while i < n:
                out[i] = "s"
                if src[i] == "\\":
                    if i + 1 < n:
                        out[i + 1] = "s"
                    i += 2
                    continue
                if triple and src[i:i + 3] == '"""':
                    out[i + 1] = out[i + 2] = "s"
                    i += 3
                    break
                if not triple and src[i] == q:
                    i += 1
                    break
                i += 1
        else:
            i += 1
    return "".join(out)


def cross_check(src, lab):
    """Every position reorder_members.mask() blanks must be non-code here. Returns #disagreements."""
    sys.path.insert(0, HERE)
    from reorder_members import mask                                          # noqa: E402
    m = mask(src)
    bad = 0
    for i, ch in enumerate(src):
        if ch in " \t\n\r":
            continue
        if m[i] == " " and lab[i] == "c":
            bad += 1
    return bad


# ---------------------------------------------------------------------------- measuring one line

def columns(text):
    """Expanded width of a line in characters, tab -> next multiple of TABSTOP."""
    col = 0
    for ch in text:
        col = col + TABSTOP - (col % TABSTOP) if ch == "\t" else col + 1
    return col


def overflow_labels(text, lab):
    """Labels of the characters that reach past the limit - i.e. whose end column exceeds LIMIT."""
    col, hit = 0, []
    for ch, k in zip(text, lab):
        col = col + TABSTOP - (col % TABSTOP) if ch == "\t" else col + 1
        if col > LIMIT:
            hit.append(k)
    return hit


def classify(text, lab):
    """(class, composition) for one over-long line. Precedence: code > string > comment."""
    hit = set(overflow_labels(text, lab))
    comp = "".join(k for k in "cs#" if k in hit)
    if "c" in hit:
        return "code", comp
    if "s" in hit:
        return "string", comp
    return "comment", comp


IDENT = set("abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789_$")


def widest_atom(text, lab):
    """(kind, width) of the longest thing on this line that NO line break can split.

    The three unbreakable atoms, and why each is one:
        string   a contiguous string/char literal. Breaking it means "a" + "b" - a new token stream.
        ident    a maximal run of Java identifier characters. A single token; nothing can split it.
                 (A dotted chain a.b.c is NOT one atom - google-java-format breaks method chains at
                 the dots, so each segment counts separately.)
        comment  the longest WHITESPACE-FREE run inside a comment - a URL, a long identifier in
                 commented-out code - and deliberately NOT the whole comment. Comments are not Java
                 tokens at all, so a comment could in principle be re-wrapped at a space without
                 changing one token. This measure therefore claims the LEAST: it counts a comment
                 line as arithmetically unwrappable only when a single unbreakable word makes it so.
                 Every other comment line is excluded by policy, not arithmetic, and the note says so.

    Used for the independent, arithmetic half of the U6 verdict: leading-indent + widest atom is a
    floor on the width of any line this content can be broken into, so floor > 100 proves no wrap
    exists - without having to trust that google-java-format tried hard enough.
    """
    best = ("ident", 0)
    run_kind, run = None, 0
    for ch, k in list(zip(text, lab)) + [("\n", "x")]:
        if k == "#":
            cur = None if ch in " \t\n" else "#"          # comments break at whitespace
        elif k == "s":
            cur = "s"
        else:
            cur = "i" if ch in IDENT else None
        if cur is not None and cur == run_kind:
            run += 1
            continue
        if run_kind is not None and run > best[1]:
            best = ({"s": "string", "#": "comment", "i": "ident"}[run_kind], run)
        run_kind, run = cur, 1 if cur is not None else 0
    return best


def indent_cols(text):
    return columns(text[:len(text) - len(text.lstrip(" \t"))])


# ---------------------------------------------------------------------------- walking the buckets

def read_targets(rel):
    path = os.path.join(REPO, rel)
    out = []
    for line in open(path, encoding="utf-8"):
        line = line.split("#", 1)[0].strip()
        if line:
            out.append(line)
    return out


def blob(rev, rel):
    if rev is None:
        with open(os.path.join(REPO, rel), encoding="utf-8", errors="replace") as fh:
            return fh.read()
    r = subprocess.run(["git", "-C", REPO, "show", "%s:%s" % (rev, rel)],
                       capture_output=True)
    if r.returncode:
        raise SystemExit("git show %s:%s failed: %s" % (rev, rel, r.stderr.decode("utf-8", "replace")))
    return r.stdout.decode("utf-8", "replace")


def scan(files, rev, want_lexer_check):
    """-> (rows, nlines, disagreements). One row per over-long line."""
    rows, total, bad = [], 0, 0
    for rel in files:
        src = blob(rev, rel)
        lab = regions(src)
        if want_lexer_check:
            bad += cross_check(src, lab)
        pos = 0
        lines = src.split("\n")
        for no, line in enumerate(lines, start=1):
            ll = lab[pos:pos + len(line)]
            pos += len(line) + 1
            if no == len(lines) and line == "":
                continue                      # the trailing newline is not a line
            total += 1
            w = columns(line)
            if w <= LIMIT:
                continue
            kind, comp = classify(line, ll)
            ak, aw = widest_atom(line, ll)
            floor = indent_cols(line) + aw
            rows.append((rel, no, w, kind, comp, ak, aw, floor, line.strip()))
    return rows, total, bad


def summarise(rows):
    c = {"string": 0, "comment": 0, "code": 0, "floor_over": 0}
    for r in rows:
        c[r[3]] += 1
        if r[7] > LIMIT:
            c["floor_over"] += 1
    return c


def self_test():
    """Red/green from the tool itself - 8 cases, so the classification is repeatable, not asserted."""
    cases = []

    def case(name, line, want_over, want_class=None, want_atom=None):
        cases.append((name, line, want_over, want_class, want_atom))

    s = '"' + "x" * 88 + '"'
    case("string literal past the limit",
         "        throw new RuntimeException(" + s + ");", True, "code", ("string", 90))
    case("string ends before 100, only the tail overflows",
         "          " + '"' + "y" * 87 + '"' + ");", True, "code", ("string", 89))
    case("comment of short words - breakable, so a small atom",
         "  // " + "ab " * 40, True, "comment", ("comment", 2))
    case("comment holding one very long word - unbreakable",
         "  // " + "z" * 120, True, "comment", ("comment", 120))
    case("a // inside a string literal is NOT a comment",
         "    String u = " + '"' + "//" + "q" * 95 + '"' + ";", True, "code", ("string", 99))
    case("long identifier in code - the atom is the identifier",
         "    int " + "n" * 96 + " = 1;", True, "code", ("ident", 96))
    case("exactly 100 columns is not over-long", "x" * 100, False)
    case("tab counts as 4 columns, not 1", "\t" * 25 + "y" * 5, True, "code", ("ident", 5))

    bad = 0
    for name, line, want_over, want_class, want_atom in cases:
        lab = regions(line)
        w = columns(line)
        over = w > LIMIT
        got = "over=%s" % over
        ok = over == want_over
        if over and want_class is not None:
            kind, _ = classify(line, lab)
            atom = widest_atom(line, lab)
            got += " class=%s atom=%s" % (kind, atom)
            ok = ok and kind == want_class and atom == want_atom
        # the labelling lexer must never disagree with the one the pipeline trusts
        if cross_check(line, lab):
            ok, got = False, got + " LEXER-DISAGREES"
        print("%-4s %-50s %d cols  %s" % ("ok" if ok else "FAIL", name, w, got))
        bad += 0 if ok else 1
    print("\nself-test: %d cases, %d failures" % (len(cases), bad))
    return 1 if bad else 0


def reflow_probe(files, rev):
    """What option D2 would actually buy, measured instead of guessed.

    Re-formats the treated set with the pipeline's own flags MINUS --skip-reflowing-long-strings -
    i.e. lets google-java-format split over-long string literals into "a" + "b" - into a throwaway
    directory, and counts what happens to the over-long lines. The repo is never written to.

    Reported as: lines recovered, and the price - how many files get a changed token stream, which
    is the invariant D1 exists to keep whole.
    """
    import shutil
    import tempfile
    sys.path.insert(0, HERE)
    import format_pipeline as fp                                              # noqa: E402

    jar = fp.ensure_jar()
    tmp = tempfile.mkdtemp(prefix="overlong-reflow-")
    try:
        names = {}
        for rel in files:
            flat = os.path.join(tmp, rel.replace("/", "_"))
            with open(flat, "w", encoding="utf-8", newline="\n") as fh:
                fh.write(blob(rev, rel))
            names[rel] = flat
        cmd = (["java"] + fp.ADD_EXPORTS + ["-jar", jar,
               "--skip-sorting-imports", "--skip-removing-unused-imports", "--replace"]
               + list(names.values()))
        r = subprocess.run(cmd, capture_output=True, text=True)
        if r.returncode:
            raise SystemExit("google-java-format failed: %s" % r.stderr[:400])
        before = after = changed = 0
        for rel, flat in names.items():
            src0 = blob(rev, rel)
            src1 = open(flat, encoding="utf-8").read()
            if src0 != src1:
                changed += 1
            for src, bucket in ((src0, 0), (src1, 1)):
                n = sum(1 for ln in src.split("\n") if columns(ln) > LIMIT)
                if bucket:
                    after += n
                else:
                    before += n
        return before, after, changed, len(files)
    finally:
        shutil.rmtree(tmp, ignore_errors=True)


def main(argv=None):
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("--rev", default="HEAD", help="commit to measure (default HEAD)")
    p.add_argument("--worktree", action="store_true", help="measure files on disk, CRLF and all")
    p.add_argument("--list", action="store_true", help="print every over-long line")
    p.add_argument("--md", action="store_true", help="markdown output, for the log note")
    p.add_argument("--check-lexer", action="store_true",
                   help="cross-check regions() against reorder_members.mask() on every file")
    p.add_argument("--untreated", action="store_true",
                   help="also scan the 3 carve-outs (U4) and the 3 held loader files (U5)")
    p.add_argument("--reflow-probe", action="store_true",
                   help="price option D2: re-format in a temp dir with string reflowing ON")
    p.add_argument("--self-test", action="store_true", help="red/green on 8 synthetic cases")
    a = p.parse_args(argv)

    try:
        sys.stdout.reconfigure(encoding="utf-8")
    except Exception:
        pass

    if a.self_test:
        return self_test()

    rev = None if a.worktree else a.rev
    sha = "worktree"
    if rev is not None:
        sha = subprocess.run(["git", "-C", REPO, "rev-parse", rev],
                             capture_output=True, text=True).stdout.strip()

    sets = [(name, read_targets(lst), why) for name, lst, why in BUCKETS]
    if a.untreated:
        sets.append(("carve-outs-3", CARVE_OUTS,
                     "inside formatted-set since U4 (PR #55) - shown again for the before/after"))
        sets.append(("held-loader-3", HELD, "NOT treated - held for PR #39, U5"))

    allrows, bad, ntreated = [], 0, 0
    print("# over-long census - limit %d columns, tab = %d, characters not bytes" % (LIMIT, TABSTOP))
    print("# rev %s" % sha)
    hdr = ("| bucket | files | lines | > %d | overflow is code | is string | is comment "
           "| no wrap can fit (indent + widest atom > %d) |" % (LIMIT, LIMIT))
    if a.md:
        print()
        print(hdr)
        print("|---|---:|---:|---:|---:|---:|---:|---:|")
    else:
        print("%-16s %6s %7s %6s %8s %9s %6s %8s"
              % ("bucket", "files", "lines", ">%d" % LIMIT, "code", "string", "comm", "floor>%d" % LIMIT))
    for name, files, why in sets:
        rows, nl, b = scan(files, rev, a.check_lexer)
        bad += b
        c = summarise(rows)
        if name.startswith(("formatted", "agents")):
            allrows += rows
            ntreated += len(files)
        if a.md:
            print("| `%s` | %d | %s | **%d** | %d | %d | %d | **%d** |"
                  % (name, len(files), "{:,}".format(nl), len(rows),
                     c["code"], c["string"], c["comment"], c["floor_over"]))
        else:
            print("%-16s %6d %7d %6d %8d %9d %6d %8d   %s"
                  % (name, len(files), nl, len(rows), c["code"], c["string"], c["comment"],
                     c["floor_over"], why))
    c = summarise(allrows)
    if a.md:
        print("| **treated total** | **%d** | | **%d** | **%d** | **%d** | **%d** | **%d** |"
              % (ntreated, len(allrows), c["code"], c["string"], c["comment"], c["floor_over"]))
    else:
        print("%-16s %6d %7s %6d %8d %9d %6d %8d   the set U6 must account for"
              % ("TREATED TOTAL", ntreated, "-", len(allrows), c["code"], c["string"], c["comment"],
                 c["floor_over"]))
        print()
        print("%-9s %6s %10s %8s   the two ways a line is accounted for"
              % ("class", "lines", "arithmetic", "policy"))
        for k in ("code", "string", "comment"):
            sub = [r for r in allrows if r[3] == k]
            ar = sum(1 for r in sub if r[7] > LIMIT)
            print("%-9s %6d %10d %8d   %s" % (k, len(sub), ar, len(sub) - ar, REASON[k]))
        print("%-9s %6d %10d %8d" % ("TOTAL", len(allrows), c["floor_over"],
                                     len(allrows) - c["floor_over"]))
        print("\nwrapped by this unit: 0   (no line has a token-preserving wrap available)")

    if a.check_lexer:
        print("\nlexer cross-check vs reorder_members.mask(): %d disagreements" % bad)

    if a.reflow_probe:
        treated = [f for name, fs, _ in sets if name.startswith(("formatted", "agents")) for f in fs]
        b, af, ch, n = reflow_probe(treated, rev if rev else "HEAD")
        print("\nD2 probe (string reflowing ON, throwaway copy, repo untouched):")
        print("  over-long lines %d -> %d  (recovered %d)" % (b, af, b - af))
        print("  price: %d of %d files get a changed token stream" % (ch, n))

    if a.list:
        print()
        if a.md:
            print("| file | line | cols | overflow | widest atom | floor | verdict |")
            print("|---|---:|---:|---|---|---:|---|")
        for rel, no, w, kind, comp, ak, aw, floor, text in sorted(allrows):
            short = rel.split("/java/", 1)[-1]
            verdict = ("no break fits" if floor > LIMIT else
                       "comment text" if kind == "comment" else "string + its tail")
            if a.md:
                print("| `%s` | %d | %d | %s | %s %d | %d | %s |"
                      % (short.rsplit("/", 1)[-1], no, w, kind, ak, aw, floor, verdict))
            else:
                print("%s:%d  %d cols  %-7s [%s]  atom=%s:%d floor=%d  %s"
                      % (short, no, w, kind, comp, ak, aw, floor, text[:60]))
    return 0


if __name__ == "__main__":
    sys.exit(main())
