#!/usr/bin/env python3
"""Comment verifier - proves that an edit changed ONLY comments, and that a lux2 file still carries the
code of its AnyLogic-era original.

Two modes (marathon plan 0.6):

  gate        <before.java> <after.java>
              The merge invariant for comment work. Strips comments from both, tokenizes, and requires the
              token streams to be identical. Total: no whitelist, no declared rules. This is the only mode
              that covers the agent classes which cannot be compared to _alp by construction.

  provenance  <original.java> <lux2.java>
              For SOURCING comment text from the AnyLogic export. Same comparison, plus two symmetric
              relaxations that are declared, not silent:
                * package and import statements are dropped from both sides;
                * the zero_engine.-qualifier rule: the original may write `zero_engine.Foo` where lux2
                  writes `Foo` (the export qualifies against its own model package; the port does not).
              A pair that needs the qualifier rule is reported as such, never as "identical".

  provenance --batch <alp-classes-dir> <lux2-dir>
              Runs provenance over every `Class.X.java` in the directory that has an `X.java` twin, and
              prints the counts: identical / qualifier-rule-only / really different / no twin.
              `--known-different Class.X.java` (repeatable) excuses a pair from the exit code; its diff is
              still printed in full, and the tool complains if a named file turns out not to differ.

  --self-test
              Red-check, from the tool itself: 7 cases covering a comments-only edit (must pass), a changed
              type, a changed numeric literal, a `//` that lives inside a string literal (all must fail),
              and the two provenance relaxations. Repeatable proof instead of a claim in a log.

Measured on this repo, 2026-07-25:

    python tools/comment_verifier.py provenance --batch \
        --known-different Class.J_AVGC_data.java \
        C:/dev/lux-refactor/zero_engine-main/zero_engine-main/_alp/Classes \
        backend/merged/src/main/java/energy/lux/Engine

    pairs compared      : 138   (of 151 Class.*.java, 13 without a lux2 twin)
    identical           : 119
    qualifier-rule only : 18
    really different    : 0
    declared different  : 1   (Class.J_AVGC_data.java - two reconstructed fields)

Exit code: 0 when every pair compared is code-identical (under the mode's declared rules), 1 otherwise.

Comment stripping is a real Java lexer pass: `//` and block comments are removed, but not when they sit
inside a string literal, a character literal or a triple-quoted text block, and an escaped quote inside a
string does not end it.
"""

import argparse
import os
import sys

# --------------------------------------------------------------------------------------- reading


def read_java(path):
    """Java sources here are ASCII/UTF-8; the AnyLogic export occasionally carries cp1252 bytes."""
    data = open(path, "rb").read()
    for enc in ("utf-8", "cp1252"):
        try:
            return data.decode(enc)
        except UnicodeDecodeError:
            continue
    return data.decode("utf-8", errors="replace")


# --------------------------------------------------------------------------------- comment strip


def strip_comments(src):
    """Remove // and /* */ comments. String literals, char literals and text blocks are preserved
    verbatim - including any // or /* they contain, which is the whole point of doing this with a lexer
    instead of a regex."""
    out = []
    i, n = 0, len(src)
    while i < n:
        c = src[i]
        # text block """ ... """
        if c == '"' and src.startswith('"""', i):
            j = i + 3
            while j < n:
                if src[j] == "\\":
                    j += 2
                    continue
                if src.startswith('"""', j):
                    j += 3
                    break
                j += 1
            out.append(src[i:j])
            i = j
        elif c == '"':
            j = i + 1
            while j < n:
                if src[j] == "\\":
                    j += 2
                    continue
                if src[j] == '"':
                    j += 1
                    break
                if src[j] == "\n":  # unterminated literal - do not run off the end of the file
                    break
                j += 1
            out.append(src[i:j])
            i = j
        elif c == "'":
            j = i + 1
            while j < n:
                if src[j] == "\\":
                    j += 2
                    continue
                if src[j] == "'":
                    j += 1
                    break
                if src[j] == "\n":
                    break
                j += 1
            out.append(src[i:j])
            i = j
        elif c == "/" and i + 1 < n and src[i + 1] == "/":
            j = src.find("\n", i)
            i = n if j < 0 else j          # keep the newline: it separates tokens
        elif c == "/" and i + 1 < n and src[i + 1] == "*":
            j = src.find("*/", i + 2)
            i = n if j < 0 else j + 2
            out.append(" ")                 # a block comment between two tokens must not fuse them
        else:
            out.append(c)
            i += 1
    return "".join(out)


# ------------------------------------------------------------------------------------- tokenizing

_ID_START = set("abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ_$")
_ID_PART = _ID_START | set("0123456789")
_DIGITS = set("0123456789")
_NUM_PART = set("0123456789abcdefABCDEFxXlLfFdDpP_.")


def tokenize(src):
    """Java tokens, comments already gone. Identifiers, numbers, string/char literals and single
    punctuation characters. `.` is its own token so the zero_engine.-qualifier rule can act on it."""
    toks = []
    i, n = 0, len(src)
    while i < n:
        c = src[i]
        if c.isspace():
            i += 1
        elif c == '"' and src.startswith('"""', i):
            j = i + 3
            while j < n:
                if src[j] == "\\":
                    j += 2
                    continue
                if src.startswith('"""', j):
                    j += 3
                    break
                j += 1
            toks.append(src[i:j])
            i = j
        elif c in "\"'":
            q = c
            j = i + 1
            while j < n:
                if src[j] == "\\":
                    j += 2
                    continue
                if src[j] == q:
                    j += 1
                    break
                if src[j] == "\n":
                    break
                j += 1
            toks.append(src[i:j])
            i = j
        elif c in _ID_START:
            j = i + 1
            while j < n and src[j] in _ID_PART:
                j += 1
            toks.append(src[i:j])
            i = j
        elif c in _DIGITS or (c == "." and i + 1 < n and src[i + 1] in _DIGITS):
            j = i + 1
            while j < n and (src[j] in _NUM_PART
                             or (src[j] in "+-" and src[j - 1] in "eEpP")):
                j += 1
            toks.append(src[i:j])
            i = j
        else:
            toks.append(c)
            i += 1
    return toks


def drop_package_and_imports(toks):
    """Remove `package ... ;` and `import [static] ... ;`. Both are keywords, so they cannot occur anywhere
    else in a token stream."""
    out = []
    i, n = 0, len(toks)
    while i < n:
        if toks[i] in ("package", "import"):
            while i < n and toks[i] != ";":
                i += 1
            i += 1  # the ';'
        else:
            out.append(toks[i])
            i += 1
    return out


def code_tokens(src, drop_imports=False):
    toks = tokenize(strip_comments(src))
    return drop_package_and_imports(toks) if drop_imports else toks


# ------------------------------------------------------------------------------------- comparison

QUALIFIER = "zero_engine"


def first_diff(a, b, qualifier_rule=False):
    """Return None when the streams match, else a human-readable description of the first divergence.
    With qualifier_rule, a leading `zero_engine .` on the LEFT may be dropped to match the right."""
    i = j = 0
    used_rule = 0
    while i < len(a) and j < len(b):
        if a[i] == b[j]:
            i += 1
            j += 1
            continue
        if qualifier_rule and a[i] == QUALIFIER and i + 1 < len(a) and a[i + 1] == "." and b[j] != QUALIFIER:
            i += 2
            used_rule += 1
            continue
        return ("token %d: original %r vs lux2 %r  (context original: %s | lux2: %s)"
                % (i, a[i], b[j], " ".join(a[max(0, i - 4):i + 4]), " ".join(b[max(0, j - 4):j + 4])), used_rule)
    while qualifier_rule and i + 1 < len(a) and a[i] == QUALIFIER and a[i + 1] == ".":
        i += 2
        used_rule += 1
    if i != len(a) or j != len(b):
        return ("length: original has %d tokens left, lux2 has %d left"
                % (len(a) - i, len(b) - j), used_rule)
    return (None, used_rule)


def compare_files(left, right, provenance):
    a = code_tokens(read_java(left), drop_imports=provenance)
    b = code_tokens(read_java(right), drop_imports=provenance)
    strict_msg, _ = first_diff(a, b, qualifier_rule=False)
    if strict_msg is None:
        return "IDENTICAL", None, 0
    if not provenance:
        return "DIFFERENT", strict_msg, 0
    rule_msg, used = first_diff(a, b, qualifier_rule=True)
    if rule_msg is None:
        return "QUALIFIER_ONLY", None, used
    return "DIFFERENT", rule_msg, used


# ------------------------------------------------------------------------------------------- CLI


def run_batch(alp_dir, lux2_dir, verbose, known_different=None):
    pairs, no_twin = [], []
    for name in sorted(os.listdir(alp_dir)):
        if not (name.startswith("Class.") and name.endswith(".java")):
            continue
        twin = os.path.join(lux2_dir, name[len("Class."):])
        if os.path.isfile(twin):
            pairs.append((name, os.path.join(alp_dir, name), twin))
        else:
            no_twin.append(name)

    known = set(known_different or ())
    buckets = {"IDENTICAL": [], "QUALIFIER_ONLY": [], "DIFFERENT": [], "KNOWN_DIFFERENT": []}
    for name, left, right in pairs:
        verdict, msg, used = compare_files(left, right, provenance=True)
        if verdict == "DIFFERENT" and name in known:
            verdict = "KNOWN_DIFFERENT"
        buckets[verdict].append((name, msg, used))
        if verbose and verdict != "IDENTICAL":
            print("%-18s %s%s" % (verdict, name, "" if msg is None else "\n    " + msg))

    print("pairs compared      : %d   (of %d Class.*.java, %d without a lux2 twin)"
          % (len(pairs), len(pairs) + len(no_twin), len(no_twin)))
    print("identical           : %d" % len(buckets["IDENTICAL"]))
    print("qualifier-rule only : %d" % len(buckets["QUALIFIER_ONLY"]))
    print("really different    : %d" % len(buckets["DIFFERENT"]))
    if known:
        print("declared different  : %d   (--known-different: %s)"
              % (len(buckets["KNOWN_DIFFERENT"]), ", ".join(sorted(known))))
    if buckets["QUALIFIER_ONLY"]:
        print("\nfiles needing the zero_engine.-qualifier rule:")
        for name, _, used in sorted(buckets["QUALIFIER_ONLY"]):
            print("  %-44s %d occurrence(s)" % (name, used))
    # Declared differences are still printed in full: an allow-list may excuse a difference, never hide it.
    for label, bucket in (("declared differences (allowed)", "KNOWN_DIFFERENT"),
                          ("real differences", "DIFFERENT")):
        if buckets[bucket]:
            print("\n%s:" % label)
            for name, msg, _ in sorted(buckets[bucket]):
                print("  %s\n    %s" % (name, msg))
    missing = sorted(n for n in known if n not in {x[0] for x in buckets["KNOWN_DIFFERENT"]})
    if missing:
        print("\nNOTE: --known-different named %s, which did NOT differ. Drop it from the allow-list."
              % ", ".join(missing))
    return 1 if buckets["DIFFERENT"] else 0


# ------------------------------------------------------------------------------------- self-test

_SELF_TEST_BASE = '''package zero_engine;

import java.util.List;

/** A doc comment. */
public class Demo {
    // a line comment
    private double rate_r = 0.25;                 /* trailing block */
    private String url = "http://example.com/a//b";   // the // inside the string is NOT a comment
    private String starslash = "/* not a comment */";
    public double scale(List<Double> xs) {
        double s = 0;
        for (double x : xs) s += x * rate_r;      // accumulate
        return s;
    }
}
'''


def _self_test():
    """Red-check both modes, from the tool itself, so the proof is repeatable instead of a claim in a log."""
    import tempfile

    base = _SELF_TEST_BASE
    # comments-only edit: comments added, removed and reworded; not one token of code touched
    comments_only = (base
                     .replace("/** A doc comment. */", "/** A different doc comment.\n * With a second line. */")
                     .replace("// a line comment", "")
                     .replace("// accumulate", "/* accumulate, reworded */"))
    # one changed token: double -> float on the field
    one_token = base.replace("private double rate_r", "private float rate_r")
    # one changed literal: 0.25 -> 0.26, the kind of thing a formatter must never do
    one_literal = base.replace("0.25", "0.26")
    # comment markers moved INSIDE a string literal: if the lexer were a regex, this would look identical
    string_trap = base.replace('"http://example.com/a//b"', '"http://example.com/a/b"')
    # provenance side: no package, no imports, unqualified type
    lux2_side = (base
                 .replace("package zero_engine;\n\n", "package energy.lux.Engine;\n\n")
                 .replace("import java.util.List;\n\n", "import java.util.List;\nimport java.util.Map;\n\n"))
    qualified = base.replace("public double scale(", "public double scale2(").replace(
        "double s = 0;", "zero_engine.Helper h = null; double s = 0;")
    unqualified = base.replace("public double scale(", "public double scale2(").replace(
        "double s = 0;", "Helper h = null; double s = 0;")

    cases = [
        # (label, mode, left, right, expected verdict)
        ("gate: comments-only edit", "gate", base, comments_only, "IDENTICAL"),
        ("gate: one changed token (double->float)", "gate", base, one_token, "DIFFERENT"),
        ("gate: one changed literal (0.25->0.26)", "gate", base, one_literal, "DIFFERENT"),
        ("gate: // inside a string literal is code", "gate", base, string_trap, "DIFFERENT"),
        ("provenance: package/import differ only", "provenance", base, lux2_side, "IDENTICAL"),
        ("provenance: zero_engine. qualifier rule", "provenance", qualified, unqualified, "QUALIFIER_ONLY"),
        ("provenance: one changed token", "provenance", base, one_token, "DIFFERENT"),
    ]

    tmp = tempfile.mkdtemp(prefix="comment_verifier_selftest_")
    failures = 0
    for i, (label, mode, left_src, right_src, expected) in enumerate(cases):
        lp = os.path.join(tmp, "l%d.java" % i)
        rp = os.path.join(tmp, "r%d.java" % i)
        open(lp, "w", encoding="utf-8").write(left_src)
        open(rp, "w", encoding="utf-8").write(right_src)
        verdict, msg, _ = compare_files(lp, rp, provenance=(mode == "provenance"))
        ok = verdict == expected
        failures += 0 if ok else 1
        print("%-4s %-45s expected %-15s got %s%s"
              % ("ok" if ok else "FAIL", label, expected, verdict, "" if msg is None else "  <- " + msg[:90]))
    print("\nself-test: %d case(s), %d failure(s)   (scratch: %s)" % (len(cases), failures, tmp))
    return 1 if failures else 0


# ------------------------------------------------------------------------------------------- CLI


def main(argv=None):
    # The mode word is optional and defaults to `gate`; argparse cannot disambiguate that against two more
    # positionals, so it is peeled off by hand before argparse sees the rest.
    argv = list(sys.argv[1:] if argv is None else argv)
    if "--self-test" in argv:
        return _self_test()
    mode = "gate"
    if argv and argv[0] in ("gate", "provenance"):
        mode = argv.pop(0)

    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter,
                                usage="comment_verifier.py [gate|provenance] [--batch] [-v] LEFT RIGHT")
    p.add_argument("left", help="gate: the file BEFORE the edit; provenance: the _alp original")
    p.add_argument("right", help="gate: the file AFTER the edit; provenance: the lux2 file")
    p.add_argument("--batch", action="store_true",
                   help="provenance only: left/right are directories; compare every Class.X.java to X.java")
    p.add_argument("--known-different", action="append", metavar="Class.X.java",
                   help="provenance --batch: a pair whose difference is declared elsewhere (e.g. "
                        "Class.J_AVGC_data.java, two reconstructed fields). Still printed in full; "
                        "only excused from the exit code. Repeatable.")
    p.add_argument("-v", "--verbose", action="store_true")
    a = p.parse_args(argv)

    if a.batch:
        if mode != "provenance":
            p.error("--batch is provenance-only")
        return run_batch(a.left, a.right, a.verbose, a.known_different)

    verdict, msg, used = compare_files(a.left, a.right, provenance=(mode == "provenance"))
    if verdict == "IDENTICAL":
        print("OK  code identical (comments ignored)%s"
              % (" [package/import dropped]" if mode == "provenance" else ""))
        return 0
    if verdict == "QUALIFIER_ONLY":
        print("OK  code identical under the declared zero_engine.-qualifier rule (%d occurrence(s))" % used)
        return 0
    print("FAIL code differs beyond comments:\n    %s" % msg)
    return 1


if __name__ == "__main__":
    sys.exit(main())
