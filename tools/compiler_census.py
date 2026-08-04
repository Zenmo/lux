#!/usr/bin/env python3
"""Compiler convergence census - does Erik's `anylogic-compiler` emit the same Java as our port?

Unit U9 of AnyLogic cleanup wave 2. Erik's tool (github.com/Zenmo/anylogic-compiler, private) drives
AnyLogic's own code generator over `Zero_engine.alpx` and writes ~215 `.java` files. The port took a
different route entirely: AnyLogic's IDE export on disk (`_alp\\Classes`) plus a codemod. This script
compares the two routes file by file, with `comment_verifier.py`'s provenance mode as the referee, so
the claim "different route, same Java" is a measurement instead of an impression.

Two comparisons per emitted file:

  (a) vs the `_alp\\Classes` export   - both sides unformatted, so the comparison is fair.
  (b) vs lux2 at a git ref           - defaults to the pre-format blobs at `c62baf6^`, because the
                                       formatted working tree no longer token-matches by design
                                       (wave 1 ran google-java-format over 138 of these files).

Verdicts per pair, from `comment_verifier.compare_files(..., provenance=True)`:

  IDENTICAL        code token streams equal after comments, package and imports are dropped
  QUALIFIER_ONLY   equal under the declared `zero_engine.`-qualifier relaxation, and only that
  DIFFERENT        a real divergence; the first one is printed with its token index and context
  NO_TWIN          the other side has no file of that name at all

Usage:

    python tools/compiler_census.py --emitted <dir> [--alp <dir>] [--ref c62baf6^] [--json out.json]

Nothing here writes to the repo; the emitted tree and the AnyLogic jars stay outside it.
"""

import argparse
import importlib.util
import json
import os
import re
import subprocess
import sys
import tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(HERE)

_spec = importlib.util.spec_from_file_location("comment_verifier", os.path.join(HERE, "comment_verifier.py"))
_cv = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(_cv)


def git_files(ref, repo):
    out = subprocess.run(["git", "-C", repo, "ls-tree", "-r", "--name-only", ref, "--", "backend"],
                         capture_output=True, text=True, check=True).stdout
    index = {}
    for path in out.splitlines():
        if not path.endswith(".java"):
            continue
        index.setdefault(os.path.basename(path)[:-len(".java")], []).append(path)
    return index


def git_blob(ref, repo, path, dest_dir):
    data = subprocess.run(["git", "-C", repo, "show", "%s:%s" % (ref, path)],
                          capture_output=True, check=True).stdout
    dest = os.path.join(dest_dir, os.path.basename(path))
    with open(dest, "wb") as fh:
        fh.write(data)
    return dest


def pick(paths):
    """Prefer the ported engine package when a class name occurs more than once in the tree."""
    for wanted in ("energy/lux/Engine/", "energy/lux/Loader/", "zeroPackage/"):
        for p in paths:
            if wanted in p.replace("\\", "/"):
                return p
    return sorted(paths)[0]


def census(emitted_dir, alp_dir, ref, repo):
    names = sorted(n[:-len(".java")] for n in os.listdir(emitted_dir) if n.endswith(".java"))
    lux2_index = git_files(ref, repo)
    rows = []
    with tempfile.TemporaryDirectory() as tmp:
        for name in names:
            left = os.path.join(emitted_dir, name + ".java")
            row = {"name": name}

            alp = os.path.join(alp_dir, "Class." + name + ".java")
            if os.path.isfile(alp):
                verdict, msg, used = _cv.compare_files(alp, left, provenance=True)
                row["alp"] = {"verdict": verdict, "first_diff": msg, "qualifier_uses": used}
            else:
                row["alp"] = {"verdict": "NO_TWIN", "first_diff": None, "qualifier_uses": 0}

            paths = lux2_index.get(name)
            if paths:
                path = pick(paths)
                blob = git_blob(ref, repo, path, tmp)
                # The AnyLogic-generated side goes LEFT: the qualifier rule is one-directional, it
                # lets `zero_engine.Foo` on the left match a bare `Foo` on the port's side.
                verdict, msg, used = _cv.compare_files(left, blob, provenance=True)
                row["lux2"] = {"verdict": verdict, "first_diff": msg, "qualifier_uses": used, "path": path}
            else:
                row["lux2"] = {"verdict": "NO_TWIN", "first_diff": None, "qualifier_uses": 0, "path": None}

            rows.append(row)
    return rows


ORDER = ["IDENTICAL", "QUALIFIER_ONLY", "DIFFERENT", "NO_TWIN"]

# The 26 A2-bucket agent classes: `_alp\Agents\*` is XML, so these never had a Java twin to check
# against - the compiler's output is the first one they have ever had.
AGENTS = [
    "A_SubTenant", "Actor", "ConnectionOwner", "EnergyCoop", "EnergyDataViewer", "EnergyModel",
    "EnergySupplier", "GCDistrictHeating", "GCEnergyConversion", "GCEnergyProduction", "GCGridBattery",
    "GCHouse", "GCIndustry", "GCNeighborhood", "GCPublicCharger", "GCUtility", "GIS_Building",
    "GIS_Object", "GIS_Parcel", "GovernmentLayer", "GridConnection", "GridNode", "GridOperator",
    "NationalEnergyMarket", "UI_EnergyAsset", "UI_GridNode",
]


def report(rows, ref, verbose):
    print("emitted files compared : %d\n" % len(rows))
    for side, label in (("alp", "(a) vs the _alp/Classes export"), ("lux2", "(b) vs lux2 at %s" % ref)):
        buckets = {v: [] for v in ORDER}
        for row in rows:
            buckets[row[side]["verdict"]].append(row)
        print("%s" % label)
        for v in ORDER:
            print("  %-16s %3d" % (v.lower().replace("_", "-"), len(buckets[v])))
        for v in ("QUALIFIER_ONLY", "DIFFERENT"):
            if buckets[v]:
                print("  %s:" % v.lower().replace("_", "-"))
                for row in buckets[v]:
                    extra = ""
                    if v == "QUALIFIER_ONLY":
                        extra = "  (%d occurrence(s))" % row[side]["qualifier_uses"]
                    print("    %-42s%s" % (row["name"], extra))
                    if verbose and row[side]["first_diff"]:
                        print("        %s" % row[side]["first_diff"])
        print()


# ------------------------------------------------------------------- per-method mode (--methods)

_ID = re.compile(r"[A-Za-z_$][A-Za-z0-9_$]*")


def methods(src):
    """{(name, arity): complete body token tuple} for the methods at class depth 1.

    A whole-file token comparison is useless on the agent classes: the port carries only the functions
    it needed, so every one of the 26 differs on file level and the verdict says nothing. Per method,
    keyed by name and arity, the question becomes answerable - of what the port DID carry, how much is
    the code AnyLogic itself generates? Deliberately a local brace walk and not `order_check.py`: that
    file belongs to another lane, and this unit touches no tool it does not own.
    """
    t = _cv.code_tokens(src)
    out, depth, i = {}, 0, 0
    while i < len(t):
        tok = t[i]
        if tok == "{":
            depth += 1
            i += 1
            continue
        if tok == "}":
            depth -= 1
            i += 1
            continue
        if depth == 1 and _ID.fullmatch(tok) and i + 1 < len(t) and t[i + 1] == "(":
            j, par = i + 1, 0
            while j < len(t):
                if t[j] == "(":
                    par += 1
                elif t[j] == ")":
                    par -= 1
                    if par == 0:
                        break
                j += 1
            params = t[i + 2:j]
            lvl, arity = 0, (0 if not params else 1)
            for prm in params:
                if prm in "(<[":
                    lvl += 1
                elif prm in ")>]":
                    lvl -= 1
                elif prm == "," and lvl == 0:
                    arity += 1
            k = j + 1
            while k < len(t) and t[k] not in ("{", ";"):
                k += 1
            if k < len(t) and t[k] == "{":
                b, d2 = k, 0
                while b < len(t):
                    if t[b] == "{":
                        d2 += 1
                    elif t[b] == "}":
                        d2 -= 1
                        if d2 == 0:
                            break
                    b += 1
                out[(tok, arity)] = tuple(t[k:b + 1])
                i = b + 1
                continue
        i += 1
    return out


def method_census(emitted_dir, ref, repo, names, verbose):
    index = git_files(ref, repo)
    tot_c = tot_l = tot_shared = tot_same = 0
    print("%-24s %9s %6s %7s %6s" % ("file", "compiler", "lux2", "shared", "same"))
    with tempfile.TemporaryDirectory() as tmp:
        for name in names:
            src = os.path.join(emitted_dir, name + ".java")
            if not (os.path.isfile(src) and index.get(name)):
                continue
            a = methods(_cv.read_java(src))
            b = methods(_cv.read_java(git_blob(ref, repo, pick(index[name]), tmp)))
            shared = sorted(set(a) & set(b))
            same = [k for k in shared if a[k] == b[k]]
            tot_c += len(a); tot_l += len(b); tot_shared += len(shared); tot_same += len(same)
            print("%-24s %9d %6d %7d %6d" % (name, len(a), len(b), len(shared), len(same)))
            if verbose:
                for k in shared:
                    if a[k] != b[k]:
                        x, y = a[k], b[k]
                        d = next((n for n, (p, q) in enumerate(zip(x, y)) if p != q), min(len(x), len(y)))
                        print("    %s/%d differs at body token %d: compiler %r vs lux2 %r"
                              % (k[0], k[1], d, x[d] if d < len(x) else "<end>", y[d] if d < len(y) else "<end>"))
    print("%-24s %9d %6d %7d %6d" % ("TOTAL", tot_c, tot_l, tot_shared, tot_same))
    return 0


def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("--emitted", required=True, help="directory of .java files emitted by anylogic-compiler")
    p.add_argument("--alp", default="C:/dev/lux-refactor/zero_engine-main/zero_engine-main/_alp/Classes")
    p.add_argument("--ref", default="c62baf6^", help="git ref for the lux2 side (default: pre-format blobs)")
    p.add_argument("--repo", default=REPO)
    p.add_argument("--json", help="write the full per-file result, first divergences included")
    p.add_argument("-v", "--verbose", action="store_true", help="print the first divergence of each pair")
    p.add_argument("--methods", metavar="NAME", nargs="*",
                   help="per-method comparison instead of per-file; no names = the 26 agent classes")
    a = p.parse_args()

    if a.methods is not None:
        names = a.methods or AGENTS
        return method_census(a.emitted, a.ref, a.repo, sorted(names), a.verbose)

    rows = census(a.emitted, a.alp, a.ref, a.repo)
    report(rows, a.ref, a.verbose)
    if a.json:
        with open(a.json, "w", encoding="utf-8") as fh:
            json.dump(rows, fh, indent=1)
        print("wrote %s" % a.json)
    return 0


if __name__ == "__main__":
    sys.exit(main())
