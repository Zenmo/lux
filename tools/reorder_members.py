#!/usr/bin/env python3
"""Template-driven member reordering - stage 2 of the Track C formatter.

Implements EXACTLY section 3 (M1-M7) of lux2-vault/Plans/"Readable Java template - Track C.md" and
nothing else. Every rule it does not implement, it refuses to guess at.

The order it produces, top to bottom, inside a top-level type body:

    1  static fields          (relative order among themselves FROZEN - template F2)
    2  instance fields        (relative order among themselves FROZEN - template F2)
    3  constructors           (source order)
    4  public methods         (source order, stable)
    5  protected methods      (source order, stable)
    6  package-private methods(source order, stable)
    7  private methods        (source order, stable)
    8  nested types           (source order)

Why fields may be partitioned but never sorted
----------------------------------------------
Class-variable initializers and static blocks run in textual order at class initialization
(JLS 12.4.2 step 9); instance-variable initializers and instance blocks run in textual order at
construction (JLS 12.5 step 4). The two sequences are disjoint phases, so hoisting all statics above
all instance fields - each group keeping its own relative order - preserves both sequences exactly.
Any other field movement is a behaviour change and this script will not make one.

Refusals (the file is left byte-identical and the reason is printed):
  * the top-level type is an enum                       - template M7 / frozen floor F1
  * the type body contains a static or instance
    initializer block                                   - it interleaves with field initializers
  * an overload group would be split across visibility
    buckets                                             - Google Java Style 3.4.2.1 (template M3)
  * the parse does not round-trip (the concatenation of
    the extracted members is not the original body)     - the tool does not guess

Safety net, always on: after reordering, the multiset of member texts must equal the multiset before.
The real gate is tools/order_check.py plus the anchors; this is only the cheap first tripwire.

Usage
-----
  python tools/reorder_members.py --apply  @tools/format-targets.txt
  python tools/reorder_members.py --dry-run FILE [FILE ...]
  python tools/reorder_members.py --self-test          red/green, from the tool itself

Comments are skipped on the RAW text, never on the masked text
--------------------------------------------------------------
mask() blanks every comment to spaces, so a probe like `mbody[i:i+2] == "//"` is a branch that can
never be taken. Until wave 2 unit U3 both comment-skips in this file were written that way, and the
consequence was not cosmetic: the modifier run of any member preceded by a comment was read starting
at the comment, came back empty, and the member scored package-private and non-static. That produced
the four interface refusals wave 1 hit (all methods `;`-terminated, so all named '?', half of them
behind a comment and therefore reading package-private while the rest read public -> M3), one
member pair placed in the wrong bucket in GCHouse.java, a closing comment classified as a phantom
instance field, and a silently missed initializer-block freeze. _is_comment_start() now requires the
RAW text to carry the marker AND the mask to be blank there, so a `//` inside a string stays code.
"""

import argparse
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from comment_verifier import read_java  # noqa: E402

MODIFIERS = {"public", "protected", "private", "abstract", "default", "static", "final",
             "transient", "volatile", "synchronized", "native", "strictfp", "sealed"}
TYPE_KW = ("class ", "interface ", "enum ", "record ", "@interface ")


# ------------------------------------------------------------------------------ masking

def mask(src):
    """Return a same-length string with comments and string/char literal bodies blanked out, so
    brace/paren counting and regex probing cannot be fooled by text inside them."""
    out = list(src)
    i, n = 0, len(src)
    while i < n:
        c = src[i]
        if c == "/" and i + 1 < n and src[i + 1] == "/":
            while i < n and src[i] != "\n":
                out[i] = " "
                i += 1
        elif c == "/" and i + 1 < n and src[i + 1] == "*":
            out[i] = out[i + 1] = " "
            i += 2
            while i < n and not (src[i] == "*" and i + 1 < n and src[i + 1] == "/"):
                if src[i] != "\n":
                    out[i] = " "
                i += 1
            if i < n:
                out[i] = out[i + 1] = " "
                i += 2
        elif c in "\"'":
            q = c
            triple = q == '"' and src[i:i + 3] == '"""'
            i += 3 if triple else 1
            while i < n:
                if src[i] == "\\":
                    out[i] = " "
                    if i + 1 < n:
                        out[i + 1] = " " if src[i + 1] != "\n" else "\n"
                    i += 2
                    continue
                if triple and src[i:i + 3] == '"""':
                    out[i] = out[i + 1] = out[i + 2] = " "
                    i += 3
                    break
                if not triple and src[i] == q:
                    out[i] = " "
                    i += 1
                    break
                if src[i] != "\n":
                    out[i] = " "
                i += 1
        else:
            i += 1
    return "".join(out)


# ------------------------------------------------------------------------------ body location

def top_level_body(src, m):
    """Return (open_index, close_index) of the top-level type's body braces, or None."""
    depth, i, n = 0, 0, len(src)
    start = None
    while i < n:
        c = m[i]
        if c == "{":
            if depth == 0:
                start = i
            depth += 1
        elif c == "}":
            depth -= 1
            if depth == 0 and start is not None:
                return start, i
        i += 1
    return None


def top_level_kind(src, m, open_idx):
    """`class` / `interface` / `enum` / `record` of the top-level type."""
    head = m[:open_idx]
    for kw in ("enum", "record", "interface", "class"):
        mt = re.search(r"(?:^|[\s;}])" + kw + r"\s+\w", head)
        if mt:
            return kw
    return "class"


# ------------------------------------------------------------------------------ member split

class Member:
    def __init__(self, text, kind, name, visibility, static):
        self.text = text
        self.kind = kind                # field | ctor | method | type | block | orphan
        self.name = name
        self.visibility = visibility    # public | protected | package | private
        self.static = static

    def __repr__(self):
        return "<%s %s %s%s>" % (self.kind, self.visibility, "static " if self.static else "", self.name)


def split_members(body, mbody, type_name):
    """Split a type body (text between the braces) into Members, preserving every character.

    Leading blank lines/whitespace and any comment or annotation immediately preceding a member
    travel WITH that member (template M5).
    """
    members, i, n = [], 0, len(body)
    pending_start = 0
    while i < n:
        # skip whitespace
        while i < n and body[i].isspace():
            i += 1
        if i >= n:
            break
        # a stray semicolon (enum constant terminator, empty declaration)
        if mbody[i] == ";":
            i += 1
            continue
        # comments / annotations belong to what follows: just advance over them
        if _is_comment_start(body, mbody, i):
            i = _comment_end(body, i, n)
            continue
        if body[i] == "@":
            i += 1
            while i < n and (body[i].isalnum() or body[i] in "_$."):
                i += 1
            while i < n and body[i].isspace():
                i += 1
            if i < n and mbody[i] == "(":
                d = 0
                while i < n:
                    if mbody[i] == "(":
                        d += 1
                    elif mbody[i] == ")":
                        d -= 1
                        if d == 0:
                            i += 1
                            break
                    i += 1
            continue

        # here starts the declaration proper; find where the member ends
        decl_start = i
        mods, j = set(), i
        while True:
            mt = re.match(r"(\w+)", mbody[j:])
            if mt and mt.group(1) in MODIFIERS:
                mods.add(mt.group(1))
                j += mt.end()
                j = _skip_ws_comments(body, mbody, j, n)
                continue
            break

        if j < n and mbody[j] == "{":                       # initializer block
            end = _match(mbody, j, "{", "}", n)
            kind, name = "block", "static{}" if "static" in mods else "{}"
        else:
            kw = None
            for k in TYPE_KW:
                if mbody[j:].startswith(k):
                    kw = k.strip()
                    break
            if kw:
                b = mbody.find("{", j)
                end = _match(mbody, b, "{", "}", n) if b >= 0 else _stmt_end(mbody, j, n)
                kind = "type"
                nm = re.match(r"\w+\s+(\w+)", mbody[j:])
                name = nm.group(1) if nm else "?"
            else:
                end, kind, name = _decl_end(body, mbody, j, n, type_name)

        text = body[pending_start:end]
        vis = ("public" if "public" in mods else "protected" if "protected" in mods
               else "private" if "private" in mods else "package")
        members.append(Member(text, kind, name, vis, "static" in mods))
        pending_start = end
        i = end

    if pending_start < n:                                   # trailing whitespace/comments
        tail = body[pending_start:]
        # A closing comment is layout, not a member. The MASK decides: if nothing but whitespace is
        # left once comments are blanked, the text is a `tail`, which reorder_source pins at the end
        # of the body and never moves. Anything else really is an unattached code fragment - orphan,
        # and the file is refused. (Before the :170 fix this branch was unreachable for comments:
        # a closing comment was swallowed by the declaration scanner and became a phantom
        # package-private instance field named '?', which the sort was then free to hoist into the
        # field region. Measured on Actor.java, old tool: `// ---- Functions ----` classified
        # kind=field, and the file came back REORDERED.)
        if mbody[pending_start:].strip():
            members.append(Member(tail, "orphan", "", "package", False))
        else:
            members.append(Member(tail, "tail", "", "package", False))
    return members


def _is_comment_start(body, mbody, i):
    """True when a real comment begins at `i`.

    Both halves are load-bearing. The RAW text has to carry the marker, because mask() blanks every
    comment to spaces - so `mbody[i:i+2]` can never itself be `//` or `/*`, and a probe against the
    masked text is a branch that can never be taken. The MASKED text has to be blank there, because
    a `//` inside a string literal is code, not a comment (comment_verifier's own self-test carries
    that trap: "http://example.com/a//b").
    """
    return body[i:i + 2] in ("//", "/*") and mbody[i:i + 2] == "  "


def _comment_end(body, i, n):
    """Index just past the comment that starts at `i`. Searched in the RAW text: mask() blanks the
    closing `*/` as well, so `mbody.find("*/")` would run off the end of the file."""
    if body[i + 1] == "/":
        while i < n and body[i] != "\n":
            i += 1
        return i
    j = body.find("*/", i + 2)
    return n if j < 0 else j + 2


def _skip_ws_comments(body, mbody, i, n):
    while i < n:
        if body[i].isspace():
            i += 1
        elif _is_comment_start(body, mbody, i):
            i = _comment_end(body, i, n)
        else:
            break
    return i


def _match(m, i, o, c, n):
    d = 0
    while i < n:
        if m[i] == o:
            d += 1
        elif m[i] == c:
            d -= 1
            if d == 0:
                return i + 1
        i += 1
    return n


def _stmt_end(m, i, n):
    d = 0
    while i < n:
        ch = m[i]
        if ch in "({[":
            d += 1
        elif ch in ")}]":
            d -= 1
        elif ch == ";" and d == 0:
            return i + 1
        i += 1
    return n


def _decl_end(body, m, j, n, type_name):
    """Decide field vs constructor vs method, and find the member's last character."""
    i, pd, ad, first_paren = j, 0, 0, None
    while i < n:
        ch = m[i]
        if ch == "(":
            if pd == 0 and first_paren is None:
                first_paren = i
            pd += 1
        elif ch == ")":
            pd -= 1
        elif ch == "[":
            ad += 1
        elif ch == "]":
            ad -= 1
        elif pd == 0 and ad == 0 and ch == "=" and first_paren is None:
            return _stmt_end(m, i, n), "field", _field_names(m, j, i)
        elif pd == 0 and ad == 0 and ch == ";":
            return i + 1, ("method" if first_paren is not None else "field"), _field_names(m, j, i)
        elif pd == 0 and ad == 0 and ch == "{":
            nm = re.search(r"(\w+)\s*\($", m[j:first_paren + 1]) if first_paren else None
            name = nm.group(1) if nm else "?"
            return _match(m, i, "{", "}", n), ("ctor" if name == type_name else "method"), name
        i += 1
    return n, "field", "?"


def _field_names(m, a, b):
    return ",".join(re.findall(r"\b(\w+)\s*(?:=|;|,)", m[a:b])[-1:]) or "?"


# ------------------------------------------------------------------------------ the reorder

RANK = {("field", True): 0, ("field", False): 1, "ctor": 2,
        "public": 3, "protected": 4, "package": 5, "private": 6, "type": 7}


def reorder_source(src, path):
    """Returns (new_src, note). note is '' when the file was reordered, else the refusal reason."""
    m = mask(src)
    span = top_level_body(src, m)
    if not span:
        return src, "no top-level type body found"
    o, c = span
    kind = top_level_kind(src, m, o)
    if kind == "enum":
        return src, "top-level type is an enum - frozen (template M7 / F1)"

    nm = re.search(r"\b(?:class|interface|record)\s+(\w+)", m[:o])
    type_name = nm.group(1) if nm else os.path.basename(path)[:-5]

    body, mbody = src[o + 1:c], m[o + 1:c]
    members = split_members(body, mbody, type_name)
    if "".join(x.text for x in members) != body:
        return src, "parse did not round-trip - refusing to reorder"
    if any(x.kind == "orphan" for x in members):
        return src, "a comment or fragment could not be attached to a member - refusing"
    if any(x.kind == "block" for x in members):
        return src, "type has an initializer block - field region frozen (template M1 row 4)"

    real = [x for x in members if x.kind != "tail"]
    tail = [x for x in members if x.kind == "tail"]

    # nested enums must not be reordered internally; moving the whole nested type is fine.
    def rank(x):
        if x.kind == "field":
            return RANK[("field", x.static)]
        if x.kind in ("ctor", "type"):
            return RANK[x.kind]
        return RANK[x.visibility]

    # overload groups: every method sharing a name must land in one bucket (Google 3.4.2.1)
    byname = {}
    for x in real:
        if x.kind == "method":
            byname.setdefault(x.name, []).append(x)
    for name, group in byname.items():
        if len({rank(g) for g in group}) > 1:
            return src, "overload group '%s' spans visibilities - would be split (template M3)" % name

    ordered = sorted(range(len(real)), key=lambda k: (rank(real[k]), k))
    if ordered == list(range(len(real))):
        return src, "already in template order"

    # Vertical rhythm (template section 7): a member carries its ORIGINAL number of leading blank
    # lines, capped at one. Fields never move relative to each other, so the modeler's own grouping
    # inside the field block survives intact (V3); everything that does move lands with exactly one
    # blank line above it (V1). google-java-format runs straight after and fixes the indentation.
    pieces = []
    for n, k in enumerate(ordered):
        text = real[k].text
        lead = min(leading_blank_lines(text), 1)
        sep = "\n" * (lead + 1) if n else "\n" * max(lead + 1, 1)
        pieces.append(sep + text.strip())
    # Whatever trailed the last member (blank lines, and any closing comment) stays trailing.
    closing = "".join(x.text for x in tail).strip()
    new_body = "".join(pieces) + ("\n\n" + closing + "\n" if closing else "\n")
    new_src = src[:o + 1] + new_body + src[c:]

    # Safety net over EVERY member, tail included - a dropped closing comment would otherwise be
    # invisible to order_check and to comment_verifier, both of which compare tokens only.
    if (sorted(t for t in (x.text.strip() for x in members) if t)
            != sorted(t for t in (p.strip() for p in pieces + [closing]) if t)):
        return src, "member multiset changed - refusing"
    return new_src, ""


def leading_blank_lines(text):
    """How many blank lines the member had above it (0 or more)."""
    m = re.match(r"[ \t]*\r?\n((?:[ \t]*\r?\n)*)", text)
    return 0 if not m else m.group(1).count("\n")


# ------------------------------------------------------------------------------------- self-test

_ST_INTERFACE = '''package energy.lux.model;

public interface I_Demo {

  // The maximal capacity for the vehicle
  public double getCapacity_kW();

  public double getCurrentSOC_kWh();

  // The remaining energy needed before the leave time
  public double getRemainingChargeDemand_kWh();

  public J_FlowPacket f_updateAllFlows(double powerFraction_fr, J_TimeVariables t);
}
'''

_ST_COMMENTED_PRIVATE = '''package energy.lux.model;

public class Demo {

  private double rate_r = 0.25;

  /* the url is "http://x//y" */
  private void helper() {}

  void packagePrivate() {}

  public void api() {}
}
'''

_ST_TRAILING_COMMENT = '''package energy.lux.model;

public class Demo {

  public void api() {}

  private double rate_r = 0.25;

  // ---- Functions ----
}
'''

_ST_COMMENTED_INIT_BLOCK = '''package energy.lux.model;

public class Demo {

  private static double rate_r;

  // set the table up before anything else runs
  static {
    rate_r = 0.25;
  }

  public void api() {}
}
'''

_ST_MID_MODIFIER_COMMENT = '''package energy.lux.model;

public class Demo {

  private /* still private */ static void helper() {}

  public void api() {}
}
'''


def _self_test():
    """Red/green from the tool itself, so the proof is repeatable instead of a claim in a log.

    Every case below is a member preceded by, or interrupted by, a comment. Until this was fixed
    the comment-skip branch in split_members probed the MASKED text for `//` or `/*` - and mask()
    has already blanked every comment to spaces, so the branch could never be taken. The modifier
    run of a commented member was therefore read starting AT the comment, came back empty, and the
    member scored package-private and non-static. Run against the pre-fix tool, cases 1-4 FAIL and
    case 5 does not return at all.
    """
    cases = [
        # (label, source, expected note, extra assertion on the reordered text)
        ("interface: ';'-terminated methods behind comments (the U3 refusal)",
         _ST_INTERFACE, "already in template order", None),
        ("class: commented private method stays private, below package-private",
         _ST_COMMENTED_PRIVATE, "",
         lambda s: (s.index("packagePrivate") < s.index("helper"),
                    "helper() must sort BELOW packagePrivate(), not beside it")),
        ("class: closing comment stays closing and is never dropped",
         _ST_TRAILING_COMMENT, "",
         lambda s: ("---- Functions ----" in s and s.index("api") < s.index("---- Functions ----"),
                    "the closing comment must survive and stay last, not be hoisted into the fields")),
        ("class: commented initializer block still freezes the field region (F2)",
         _ST_COMMENTED_INIT_BLOCK,
         "type has an initializer block - field region frozen (template M1 row 4)", None),
        ("class: a comment BETWEEN modifiers is skipped (pre-fix: never returns)",
         _ST_MID_MODIFIER_COMMENT, "",
         lambda s: (s.index("api") < s.index("helper"),
                    "api() must sort above the private helper()")),
    ]

    failures = 0
    for label, src, expected, check in cases:
        new, note = reorder_source(src, "SelfTest.java")
        if note != expected:
            ok, why = False, "got note %r, expected %r" % (note, expected)
        elif expected:
            ok, why = (new == src), "a refusal must leave the source byte-identical"
        elif check:
            ok, why = check(new)
        else:
            ok, why = True, ""
        failures += 0 if ok else 1
        print("%-4s %s%s" % ("ok" if ok else "FAIL", label, "" if ok else "\n       <- " + why))
    print("\nself-test: %d case(s), %d failure(s)" % (len(cases), failures))
    return 1 if failures else 0


# ------------------------------------------------------------------------------------ cli

def expand(args):
    out = []
    for a in args:
        if a.startswith("@"):
            for line in open(a[1:], encoding="utf-8"):
                line = line.split("#", 1)[0].strip()
                if line:
                    out.append(line)
        else:
            out.append(a)
    return out


def main(argv=None):
    argv = list(sys.argv[1:] if argv is None else argv)
    if "--self-test" in argv:
        return _self_test()
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("files", nargs="+", help="java files, or @listfile")
    p.add_argument("--apply", action="store_true")
    p.add_argument("--dry-run", action="store_true")
    a = p.parse_args(argv)
    if not (a.apply or a.dry_run):
        p.error("pass --apply or --dry-run")

    changed = skipped = 0
    for f in expand(a.files):
        src = read_java(f)
        new, note = reorder_source(src, f)
        if note:
            skipped += 1
            print("SKIP   %-52s %s" % (os.path.basename(f), note))
            continue
        changed += 1
        moved = sum(1 for x, y in zip(src.splitlines(), new.splitlines()) if x != y)
        print("REORDER %-51s %d lines differ" % (os.path.basename(f), moved))
        if a.apply:
            with open(f, "w", encoding="utf-8", newline="\n") as fh:
                fh.write(new)
    print("\nreordered : %d\nskipped   : %d" % (changed, skipped))
    return 0


if __name__ == "__main__":
    sys.exit(main())
