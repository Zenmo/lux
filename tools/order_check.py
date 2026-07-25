#!/usr/bin/env python3
"""Order check - proves that a formatting pass changed LAYOUT ONLY, and that the frozen physics floor
did not move.

Why this exists
---------------
The anchors (backend/gradlew.bat :merged:test) compare four totals bit-for-bit and are the merge gate
for anything that runs. They are blind to code that the two demo datasets never execute, and the repo
has a live proof of that blindness: OL_GridNodeType carries a deliberate MID-INSERT matching upstream
(PR #23), and neither demo database contains a single row with a shifted literal - so reordering that
enum in either direction leaves every anchor green. A static check is the only instrument that sees it.

Track A's comment verifier (tools/comment_verifier.py, gate mode) cannot be that instrument either: it
requires the token STREAM to be identical before and after, which member reordering breaks by design.
This tool is its counterpart for layout work - same philosophy (total, no whitelist, self-tested),
different invariant.

What it compares, per file
--------------------------
  1. enums        every enum's literal sequence, in order, per enum (frozen floor F1)
  2. initorder    per type: the sequence of STATIC field declarations that carry an initializer, and
                  - as a SEPARATE sequence - the INSTANCE ones. Static and instance initializer blocks
                  appear as positional entries so nothing can hop over them (frozen floor F2, JLS
                  12.4.2 step 9 and 12.5 step 4).
                  DECLARED RELAXATION: because the two sequences are compared separately, moving a
                  static field past an instance field passes. That is the ONE reordering the template
                  permits, and it is semantics-preserving for every program: class initialization and
                  instance initialization are disjoint phases. Any reorder WITHIN either sequence fails.
  3. calls        per method (keyed by name+arity, NOT by position, so method reordering is allowed):
                  the COMPLETE ordered token sequence of the body. Nothing inside a method may move.
                  Achievable because neither pipeline stage touches a body: google-java-format
                  re-prints the same AST, reorder_members.py moves whole members only.
  4. loopcalls    per method: the ordered sequence of QUALIFIED call names inside every loop body
                  (for / enhanced-for / while / do) - frozen floor F3 and F4, reported separately
                  because that is the invariant a reviewer wants named. Qualified, because
                  `ds_daytime_kW.add(...)` and `ds_nighttime_kW.add(...)` are both called `add`.
  5. tokens       the multiset of all code tokens in the file, comments and the package/import section
                  excluded. Catches any token added, removed or altered anywhere, including a changed
                  numeric literal.

A file that yields no type at all is reported as a FAILURE, never as a pass: a green result that is
green because the walker saw nothing is worse than a red one.

Usage
-----
  python tools/order_check.py <pre> <post>              two files, or two directories compared by name
  python tools/order_check.py --self-test               red-check, from the tool itself

Exit code 0 when every comparison passes, 1 otherwise.
"""

import argparse
import collections
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from comment_verifier import read_java, strip_comments, tokenize  # noqa: E402

# --------------------------------------------------------------------------------------- lexing

KEYWORDS = {
    "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char", "class", "const",
    "continue", "default", "do", "double", "else", "enum", "extends", "final", "finally", "float",
    "for", "goto", "if", "implements", "import", "instanceof", "int", "interface", "long", "native",
    "new", "package", "private", "protected", "public", "return", "short", "static", "strictfp",
    "super", "switch", "synchronized", "this", "throw", "throws", "transient", "try", "void",
    "volatile", "while", "record", "sealed", "permits", "yield", "var",
}
MODIFIERS = {"public", "protected", "private", "abstract", "default", "static", "final",
             "transient", "volatile", "synchronized", "native", "strictfp", "sealed",
             "non", "sealed"}
TYPE_KEYWORDS = {"class", "interface", "enum", "record", "@interface"}
LOOP_KEYWORDS = {"for", "while", "do"}
# things written as `name (` that are not method calls
NOT_A_CALL = {"if", "while", "for", "switch", "catch", "synchronized", "return", "assert",
              "instanceof", "do", "try", "else", "new", "case", "yield"}


def toks_of(path_or_src, is_src=False):
    src = path_or_src if is_src else read_java(path_or_src)
    return tokenize(strip_comments(src))


def _is_ident(t):
    return t and (t[0].isalpha() or t[0] in "_$")


# ------------------------------------------------------------------------------- generic walking


def _skip_annotations(t, i):
    """Advance past a run of annotations starting at i. Returns the new index.

    The name is `Ident ( '.' Ident )*` and STOPS there. An earlier version consumed any run of
    identifiers, which silently swallowed `public class ZeroTimeSeries implements Serializable`
    after `@JsonIgnoreType` - the walker then found no type at all and every check passed
    vacuously. Caught by the red-check on a real annotated file, which is why the red-check runs
    on real files and not only on the synthetic self-test sample.
    """
    while i < len(t) and t[i] == "@":
        i += 1
        if i < len(t) and _is_ident(t[i]):
            i += 1
            while i + 1 < len(t) and t[i] == "." and _is_ident(t[i + 1]):
                i += 2
        if i < len(t) and t[i] == "(":
            d = 0
            while i < len(t):
                if t[i] == "(":
                    d += 1
                elif t[i] == ")":
                    d -= 1
                    if d == 0:
                        i += 1
                        break
                i += 1
    return i


def _match(t, i, open_tok, close_tok):
    """i points at open_tok. Returns the index just past the matching close_tok."""
    d = 0
    while i < len(t):
        if t[i] == open_tok:
            d += 1
        elif t[i] == close_tok:
            d -= 1
            if d == 0:
                return i + 1
        i += 1
    return len(t)


# ------------------------------------------------------------------------------------- extractors


def _enum_literals(t, i):
    """i points just past the enum body's `{`. Returns (literals, index of the body's `}`)."""
    lits, expect = [], True
    while i < len(t):
        c = t[i]
        if c == "}":
            return lits, i
        if c == ";":
            # the constant list is over; skip the rest of the body
            return lits, _match(t, i, "{", "}") if False else _skip_to_close(t, i)
        if c == "@":
            i = _skip_annotations(t, i)
            continue
        if expect and _is_ident(c) and c not in KEYWORDS:
            lits.append(c)
            expect = False
            i += 1
            if i < len(t) and t[i] == "(":
                i = _match(t, i, "(", ")")
            if i < len(t) and t[i] == "{":       # constant with a body
                i = _match(t, i, "{", "}")
            continue
        if c == ",":
            expect = True
        i += 1
    return lits, i


def _skip_to_close(t, i):
    """From i (inside a body, depth 1 relative to its `{`), return the index of the body's `}`."""
    d = 1
    while i < len(t):
        if t[i] == "{":
            d += 1
        elif t[i] == "}":
            d -= 1
            if d == 0:
                return i
        i += 1
    return len(t)


class Walker:
    """One pass over a file's token stream that fills every extractor at once."""

    def __init__(self, tokens):
        self.t = tokens
        self.enums = []          # [(qualified name, [literals])]
        self.init_static = {}    # type -> [entry, ...]
        self.init_inst = {}      # type -> [entry, ...]
        self.calls = {}          # "Type#name/arity" -> [call names]
        self.loopcalls = {}      # "Type#name/arity" -> [call names inside loops]

    # -- public ----------------------------------------------------------------
    def run(self):
        t, i = self.t, 0
        while i < len(t):
            i = _skip_annotations(t, i)
            if i < len(t) and t[i] in TYPE_KEYWORDS:
                i = self._type(i, [])
            else:
                i += 1
        return self

    # -- type body -------------------------------------------------------------
    def _type(self, i, stack):
        t = self.t
        kind = t[i]
        i += 1
        name = t[i] if i < len(t) and _is_ident(t[i]) else "?"
        qname = ".".join(stack + [name])
        while i < len(t) and t[i] != "{":
            if t[i] == "(":              # record header
                i = _match(t, i, "(", ")")
                continue
            i += 1
        if i >= len(t):
            return len(t)
        i += 1                            # past `{`
        if kind == "enum":
            lits, close = _enum_literals(t, i)
            self.enums.append((qname, lits))
            i = close if close < len(t) and t[close] != "}" else close
            # continue parsing the enum's members (after the `;`) as an ordinary body
            return self._body(i if t[i] != "}" else i, qname, stack + [name], already_in=True)
        return self._body(i, qname, stack + [name], already_in=True)

    def _body(self, i, qname, stack, already_in):
        """i points just inside the type body. Returns the index just past the body's `}`."""
        t = self.t
        self.init_static.setdefault(qname, [])
        self.init_inst.setdefault(qname, [])
        while i < len(t):
            if t[i] == "}":
                return i + 1
            if t[i] in (";",):
                i += 1
                continue
            i = self._member(i, qname, stack)
        return i

    def _member(self, i, qname, stack):
        t = self.t
        start = i
        i = _skip_annotations(t, i)
        mods = []
        while i < len(t) and t[i] in MODIFIERS and t[i] not in TYPE_KEYWORDS:
            mods.append(t[i])
            i += 1
            i = _skip_annotations(t, i)
        is_static = "static" in mods

        if i < len(t) and t[i] == "{":                 # initializer block
            key = "static{}" if is_static else "{}"
            (self.init_static if is_static else self.init_inst)[qname].append(key)
            return _match(t, i, "{", "}")

        if i < len(t) and t[i] in TYPE_KEYWORDS:
            return self._type(i, stack)

        # scan forward to decide field vs method, at depth 0
        j, pd, bd, ad = i, 0, 0, 0
        first_paren = first_eq = None
        while j < len(t):
            c = t[j]
            if c == "(":
                pd += 1
                if pd == 1 and first_paren is None and first_eq is None:
                    first_paren = j
            elif c == ")":
                pd -= 1
            elif c == "[":
                ad += 1
            elif c == "]":
                ad -= 1
            elif pd == 0 and ad == 0 and c == "{":
                break
            elif pd == 0 and c == "=" and first_eq is None and first_paren is None:
                first_eq = j
            elif pd == 0 and bd == 0 and c == ";":
                break
            j += 1

        if first_paren is not None:                    # method or constructor
            return self._method(i, first_paren, qname)

        # field declaration (possibly several declarators)
        names, k, depth = [], i, 0
        expect_name = True
        prev = None
        while k < len(t):
            c = t[k]
            if c in "({[":
                depth += 1
            elif c in ")}]":
                depth -= 1
            elif depth == 0 and c == ";":
                break
            elif depth == 0 and c == "=" and prev and _is_ident(prev):
                names.append(prev)
            prev = c
            k += 1
        if names:
            entry = ",".join(names)
            (self.init_static if is_static else self.init_inst)[qname].append(entry)
        return k + 1 if k < len(t) else len(t)

    def _method(self, i, paren, qname):
        t = self.t
        name = t[paren - 1] if paren - 1 >= 0 else "?"
        end_params = _match(t, paren, "(", ")")
        arity = self._arity(paren, end_params)
        j = end_params
        while j < len(t) and t[j] not in ("{", ";"):
            j += 1
        if j >= len(t) or t[j] == ";":                 # abstract / interface method
            return j + 1
        body_end = _match(t, j, "{", "}")
        key = "%s#%s/%d" % (qname, name, arity)
        n = 2
        while key in self.calls:
            key = "%s#%s/%d~%d" % (qname, name, arity, n)
            n += 1
        self.calls[key] = self._body_tokens(j, body_end)
        self.loopcalls[key] = self._loop_calls_in(j, body_end)
        return body_end

    def _arity(self, paren, end):
        t, d, n, seen = self.t, 0, 0, False
        for k in range(paren, end):
            c = t[k]
            if c in "([{":
                d += 1
            elif c in ")]}":
                d -= 1
            elif d == 1 and c == ",":
                n += 1
            if d == 1 and c not in "([{":
                seen = True
        return n + 1 if seen else 0

    def _calls_in(self, a, b):
        """Ordered call names inside [a, b), QUALIFIED with their receiver.

        The qualifier is not decoration. `ds_daytime_kW.add(...)` and `ds_nighttime_kW.add(...)` are
        both called `add`; swapping the two statements inside a loop left the bare-name sequence
        identical and the check passed. Measured on J_LoadDurationCurves, which is why this method
        walks the dotted receiver back and why _body_tokens below exists as well.
        """
        t, out = self.t, []
        for k in range(a, b):
            if t[k] == "(" and k > a and _is_ident(t[k - 1]) and t[k - 1] not in NOT_A_CALL:
                j, parts = k - 1, [t[k - 1]]
                while j - 2 >= a and t[j - 1] == "." and _is_ident(t[j - 2]):
                    parts.insert(0, t[j - 2])
                    j -= 2
                name = ".".join(parts)
                if j - 1 >= a and t[j - 1] == "new":
                    name = "new " + name
                out.append(name)
        return out

    def _body_tokens(self, a, b):
        """The complete ordered token sequence of a body.

        Strictly stronger than any call-order extraction: no statement, expression or operand can
        move without this changing. It is achievable because neither stage of the pipeline touches a
        body - google-java-format re-prints the same AST, and reorder_members.py moves whole members
        only. Anything that fails here is not a formatting change.
        """
        return self.t[a:b]

    def _loop_calls_in(self, a, b):
        t, out = self.t, []
        k = a
        while k < b:
            if t[k] in LOOP_KEYWORDS and (k == a or t[k - 1] != "."):
                j = k + 1
                if t[k] != "do":
                    while j < b and t[j] != "(":
                        if t[j] == "{":
                            break
                        j += 1
                    if j < b and t[j] == "(":
                        j = _match(t, j, "(", ")")
                if j < b and t[j] == "{":
                    end = _match(t, j, "{", "}")
                else:
                    end = j
                    while end < b and t[end] != ";":
                        end += 1
                out.extend(self._calls_in(j, min(end, b)))
                k = j
            k += 1
        return out


# ------------------------------------------------------------------------------------- comparison


def profile(src):
    w = Walker(toks_of(src, is_src=True)).run()
    body = tokenize(strip_comments(src))
    # drop the package statement and the import block: import order is inert (JLS 7.5) and the
    # formatter is allowed to sort and de-duplicate it.
    out, k = [], 0
    while k < len(body):
        if body[k] in ("package", "import"):
            while k < len(body) and body[k] != ";":
                k += 1
            k += 1
            continue
        out.append(body[k])
        k += 1
    return dict(enums=w.enums, init_static=w.init_static, init_inst=w.init_inst,
                calls=w.calls, loopcalls=w.loopcalls, tokens=collections.Counter(out))


def compare(pre_src, post_src, label="file"):
    """Returns (ok, [problem strings])."""
    a, b = profile(pre_src), profile(post_src)
    bad = []

    # A file that yields no type at all would pass every comparison below vacuously. That is exactly
    # what the annotation-skipping bug did (see _skip_annotations), and a green result is worse than
    # a red one when it is green for the wrong reason. Refuse to certify.
    for side, prof in (("pre", a), ("post", b)):
        if not prof["init_static"] and not prof["init_inst"] and not prof["enums"]:
            bad.append("walker found no type in the %s file - refusing to certify a vacuous pass" % side)
    if bad:
        return False, bad

    if [n for n, _ in a["enums"]] != [n for n, _ in b["enums"]]:
        bad.append("enums: the set/order of enum declarations changed: %s -> %s"
                   % ([n for n, _ in a["enums"]], [n for n, _ in b["enums"]]))
    else:
        for (n, la), (_, lb) in zip(a["enums"], b["enums"]):
            if la != lb:
                bad.append("enums: literal sequence of %s changed\n    pre : %s\n    post: %s"
                           % (n, la, lb))

    for key, human in (("init_static", "static field-initializer order"),
                       ("init_inst", "instance field-initializer order")):
        if set(a[key]) != set(b[key]):
            bad.append("%s: the set of types changed: %s -> %s"
                       % (human, sorted(a[key]), sorted(b[key])))
            continue
        for tname in sorted(a[key]):
            if a[key][tname] != b[key][tname]:
                bad.append("%s in %s changed\n    pre : %s\n    post: %s"
                           % (human, tname, a[key][tname], b[key][tname]))

    for key, human in (("calls", "token sequence of body"), ("loopcalls", "call order inside loops")):
        if set(a[key]) != set(b[key]):
            only_a = sorted(set(a[key]) - set(b[key]))
            only_b = sorted(set(b[key]) - set(a[key]))
            bad.append("%s: the set of methods changed\n    only pre : %s\n    only post: %s"
                       % (human, only_a, only_b))
            continue
        for m in sorted(a[key]):
            if a[key][m] != b[key][m]:
                x, y = a[key][m], b[key][m]
                at = next((n for n in range(min(len(x), len(y))) if x[n] != y[n]), min(len(x), len(y)))
                bad.append("%s of %s changed at position %d\n    pre : %s\n    post: %s"
                           % (human, m, at,
                              " ".join(map(str, x[max(0, at - 6):at + 8])),
                              " ".join(map(str, y[max(0, at - 6):at + 8]))))

    if a["tokens"] != b["tokens"]:
        diff = (a["tokens"] - b["tokens"]), (b["tokens"] - a["tokens"])
        bad.append("tokens: the code-token multiset changed\n    lost : %s\n    gained: %s"
                   % (dict(diff[0]), dict(diff[1])))

    return (not bad), bad


# ------------------------------------------------------------------------------------------- cli


def run_paths(pre, post, verbose):
    pairs = []
    if os.path.isdir(pre) and os.path.isdir(post):
        for name in sorted(os.listdir(pre)):
            if name.endswith(".java") and os.path.isfile(os.path.join(post, name)):
                pairs.append((name, os.path.join(pre, name), os.path.join(post, name)))
        missing = [n for n in sorted(os.listdir(pre))
                   if n.endswith(".java") and not os.path.isfile(os.path.join(post, n))]
        if missing:
            print("MISSING in post: %s" % ", ".join(missing))
            return 1
    else:
        pairs.append((os.path.basename(pre), pre, post))

    failed = 0
    for name, l, r in pairs:
        ok, bad = compare(read_java(l), read_java(r))
        if ok:
            if verbose:
                print("OK    %s" % name)
        else:
            failed += 1
            print("FAIL  %s" % name)
            for p in bad:
                print("    " + p.replace("\n", "\n    "))
    print("\nfiles compared : %d\npassed         : %d\nfailed         : %d"
          % (len(pairs), len(pairs) - failed, failed))
    return 1 if failed else 0


# ------------------------------------------------------------------------------------- self-test

_BASE = '''package energy.lux.model;

import java.util.ArrayList;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;

/** Frozen-floor sample. */
@JsonAutoDetect(
    fieldVisibility = Visibility.ANY,
    getterVisibility = Visibility.NONE)
public class Sample {

    public static final double EPS = 1e-9;
    private static int counter = 0;

    protected double rate_r = 0.25;
    protected double base_kW = 3.7;
    protected double total_kWh = 0;
    protected List<Double> daySeries = new ArrayList<>();
    protected List<Double> nightSeries = new ArrayList<>();

    public Sample(List<Double> xs) {
        this.total_kWh = accumulate(xs);
    }

    public double accumulate(List<Double> xs) {
        double s = 0;
        for (double x : xs) {
            s += scale(x);
            s -= loss(x);
            daySeries.add(x);
            nightSeries.add(x);
        }
        return s;
    }

    private double scale(double x) { return x * rate_r; }

    private double loss(double x) { return x * EPS; }

    public enum Mode { OFF, PEAK_SHAVING, PRICE, PROFILE }
}
'''


def _self_test():
    cases = []

    # --- must stay GREEN ---------------------------------------------------------------------
    reformatted = (_BASE
                   .replace("    ", "  ")
                   .replace("public double accumulate", "public double accumulate")
                   .replace("private double scale(double x) { return x * rate_r; }",
                            "private double scale(double x) {\n    return x * rate_r;\n  }")
                   .replace("/** Frozen-floor sample. */", "/** A completely different comment. */"))
    cases.append(("reformat only (indent, brace style, comment text)", reformatted, True))

    moved_method = _BASE.replace(
        "    private double scale(double x) { return x * rate_r; }\n\n"
        "    private double loss(double x) { return x * EPS; }\n",
        "    private double loss(double x) { return x * EPS; }\n\n"
        "    private double scale(double x) { return x * rate_r; }\n")
    cases.append(("two private methods swapped (template M1 permits this)", moved_method, True))

    partitioned = _BASE.replace(
        "    public static final double EPS = 1e-9;\n    private static int counter = 0;\n\n"
        "    protected double rate_r = 0.25;\n",
        "    protected double rate_r = 0.25;\n\n"
        "    public static final double EPS = 1e-9;\n    private static int counter = 0;\n")
    cases.append(("a static field moved past an instance field (declared F2 relaxation)",
                  partitioned, True))

    # --- must go RED -------------------------------------------------------------------------
    enum_swap = _BASE.replace("OFF, PEAK_SHAVING, PRICE, PROFILE",
                              "OFF, PRICE, PEAK_SHAVING, PROFILE")
    cases.append(("two enum literals swapped (F1)", enum_swap, False))

    enum_sorted = _BASE.replace("OFF, PEAK_SHAVING, PRICE, PROFILE",
                                "OFF, PEAK_SHAVING, PRICE, PROFILE, EXTRA")
    cases.append(("an enum literal appended (F1 - even an append must be seen)", enum_sorted, False))

    field_swap = _BASE.replace("    protected double rate_r = 0.25;\n    protected double base_kW = 3.7;",
                               "    protected double base_kW = 3.7;\n    protected double rate_r = 0.25;")
    cases.append(("two initialized instance fields swapped (F2)", field_swap, False))

    loop_swap = _BASE.replace("            s += scale(x);\n            s -= loss(x);",
                              "            s -= loss(x);\n            s += scale(x);")
    cases.append(("two calls swapped inside a loop (F3/F4)", loop_swap, False))

    # Same method name, different receiver - the case that slipped through a bare-name check and was
    # caught only by the red-check on J_LoadDurationCurves. Pinned here so it cannot come back.
    same_name = _BASE.replace("            daySeries.add(x);\n            nightSeries.add(x);",
                              "            nightSeries.add(x);\n            daySeries.add(x);")
    cases.append(("two SAME-NAMED calls on different receivers swapped inside a loop",
                  same_name, False))

    literal = _BASE.replace("1e-9", "1e-8")
    cases.append(("a numeric literal changed (1e-9 -> 1e-8)", literal, False))

    dropped = _BASE.replace("        s -= loss(x);\n", "")
    cases.append(("a statement deleted", dropped, False))

    failures = 0
    for label, variant, should_pass in cases:
        ok, bad = compare(_BASE, variant)
        verdict = "PASS" if ok else "FAIL"
        want = "PASS" if should_pass else "FAIL"
        good = (ok == should_pass)
        failures += 0 if good else 1
        print("%-6s %-4s (want %-4s)  %s" % ("  ok  " if good else " WRONG", verdict, want, label))
        if not good and bad:
            for p in bad:
                print("        " + p.replace("\n", "\n        "))
    print("\n%d/%d self-test cases behaved as specified" % (len(cases) - failures, len(cases)))
    return 1 if failures else 0


def main(argv=None):
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("pre", nargs="?")
    p.add_argument("post", nargs="?")
    p.add_argument("-v", "--verbose", action="store_true")
    p.add_argument("--self-test", action="store_true")
    a = p.parse_args(argv)
    if a.self_test:
        return _self_test()
    if not (a.pre and a.post):
        p.error("need <pre> <post>, or --self-test")
    return run_paths(a.pre, a.post, a.verbose)


if __name__ == "__main__":
    sys.exit(main())
