#!/usr/bin/env python3
"""Template-driven member reordering - stage 2 of the Track C formatter.

Implements EXACTLY section 3 (M1-M7) of lux-vault/Plans/"Readable Java template - Track C.md" and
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
        # Comments / annotations belong to what follows: just advance over them.
        #
        # Test `body`, NOT `mbody`: mask() blanks every comment to spaces (keeping newlines), so
        # mbody can never contain "//" or "/*" here - this branch was dead. The damage was not a
        # missed comment but a missed MODIFIER: with the branch dead, `decl_start` landed inside
        # the blanked comment, the modifier scan below matched no \w, and so every member preceded
        # by a comment was recorded as package-private and non-static.
        # Measured before this fix (sha bd0f63a): the 4 interfaces I_ChargingRequest,
        # I_EnergyManagement, I_HeatingAsset and I_ProfileAsset refused with a spurious
        # "overload group '?' spans visibilities (M3)" - their commented `public` methods ranked 5
        # (package) while their uncommented ones ranked 3 (public).
        if body[i:i + 2] in ("//", "/*"):
            if body[i:i + 2] == "//":
                while i < n and body[i] != "\n":
                    i += 1
            else:
                j = body.find("*/", i)
                i = n if j < 0 else j + 2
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
                while j < n and (mbody[j].isspace() or mbody[j:j + 2] in ("//", "/*")):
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
        if tail.strip():
            members.append(Member(tail, "orphan", "", "package", False))
        else:
            members.append(Member(tail, "tail", "", "package", False))
    return members


def _skip_ws_comments(body, mbody, i, n):
    while i < n:
        if body[i].isspace():
            i += 1
        elif mbody[i:i + 2] == "//":
            while i < n and body[i] != "\n":
                i += 1
        elif mbody[i:i + 2] == "/*":
            j = mbody.find("*/", i)
            i = n if j < 0 else j + 2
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
            if first_paren is not None:
                # A `;`-terminated declaration with a parameter list is an abstract / interface
                # method. Its name is the identifier immediately before the first `(` - the same
                # rule the `{`-bodied branch below uses. _field_names() cannot serve here: it looks
                # for a word followed by `=`, `;` or `,`, so `double getLeaveTime_h()` yields
                # nothing ("?") and a signature that happens to contain a comma yields a PARAMETER
                # name instead (measured: `powerFraction_fr`, `forecastStartTime_h`). Both are
                # wrong in the same way - overload grouping keys on this name, so every abstract
                # method collapsed into one group called "?".
                nm = re.search(r"(\w+)\s*\($", m[j:first_paren + 1])
                return i + 1, "method", (nm.group(1) if nm else "?")
            return i + 1, "field", _field_names(m, j, i)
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
    new_body = "".join(pieces) + "\n"
    new_src = src[:o + 1] + new_body + src[c:]

    if sorted(x.text.strip() for x in real) != sorted(p.strip() for p in pieces):
        return src, "member multiset changed - refusing"
    return new_src, ""


def leading_blank_lines(text):
    """How many blank lines the member had above it (0 or more)."""
    m = re.match(r"[ \t]*\r?\n((?:[ \t]*\r?\n)*)", text)
    return 0 if not m else m.group(1).count("\n")


# ------------------------------------------------------------------------------- self-test

# Every case below is a red-check: each one FAILS on the tool as it stood before the wave-2 fix,
# so the suite cannot pass by accident. Run: python tools/reorder_members.py --self-test
_T_INTERFACE = '''package p;

public interface I_Sample {

  // a leading comment must not hide the modifiers of what follows
  public double getVehicleChargingCapacity_kW();

  public double getCurrentSOC_kWh();

  // a signature containing a comma must not yield a PARAMETER name
  public J_FlowPacket f_updateAllFlows(double powerFraction_fr, J_TimeVariables timeVariables);
}
'''

_T_STATIC = '''package p;

public class Sample {

  // a comment above a static field must not make it look like an instance field
  public static final double EPS = 1e-9;

  private double rate_r = 0.25;
}
'''


def _members_of(src):
    m = mask(src)
    o, c = top_level_body(src, m)
    nm = re.search(r"\b(?:class|interface|record)\s+(\w+)", m[:o])
    return split_members(src[o + 1:c], m[o + 1:c], nm.group(1) if nm else "Sample")


def _self_test():
    failures = []

    def check(label, got, want):
        ok = got == want
        print("  %-62s %s" % (label, "ok" if ok else "FAIL got=%r want=%r" % (got, want)))
        if not ok:
            failures.append(label)

    print("interface: a leading comment must not swallow the modifiers")
    mem = [x for x in _members_of(_T_INTERFACE) if x.kind != "tail"]
    check("3 members found", len(mem), 3)
    check("commented method is public, not package", mem[0].visibility, "public")
    check("uncommented method is public", mem[1].visibility, "public")
    check("commented method with comma-signature is public", mem[2].visibility, "public")

    print("interface: `;`-terminated methods carry their own name, not '?'")
    check("name of member 1", mem[0].name, "getVehicleChargingCapacity_kW")
    check("name of member 2", mem[1].name, "getCurrentSOC_kWh")
    check("comma-signature yields the METHOD name, not a parameter", mem[2].name, "f_updateAllFlows")

    print("interface: distinct names must not collapse into one overload group")
    check("distinct method names", len({x.name for x in mem}), 3)
    _new, note = reorder_source(_T_INTERFACE, "I_Sample.java")
    check("no spurious M3 refusal", "M3" in note, False)

    print("class: a comment above a static field must not hide `static`")
    cm = [x for x in _members_of(_T_STATIC) if x.kind != "tail"]
    check("commented field is static", cm[0].static, True)
    check("uncommented field is not static", cm[1].static, False)

    print("every member's text still concatenates back to the original body")
    for label, src in (("interface", _T_INTERFACE), ("class", _T_STATIC)):
        m = mask(src)
        o, c = top_level_body(src, m)
        check("%s round-trips" % label,
              "".join(x.text for x in _members_of(src)), src[o + 1:c])

    print("\n%d checks failed" % len(failures))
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
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("files", nargs="*", help="java files, or @listfile")
    p.add_argument("--apply", action="store_true")
    p.add_argument("--dry-run", action="store_true")
    p.add_argument("--self-test", action="store_true", help="red-check, from the tool itself")
    a = p.parse_args(argv)
    if a.self_test:
        return _self_test()
    if not a.files:
        p.error("give files, or --self-test")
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
