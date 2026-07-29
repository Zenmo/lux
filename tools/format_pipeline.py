#!/usr/bin/env python3
"""The Track C formatter pipeline - the whole of it, so it reruns mechanically.

Two stages, matching Erik's 2-commit workflow from issue #12:

  stage 1  google-java-format only.  An AST-preserving pretty-printer: it parses with javac's own
           parser and re-prints, so it cannot move a declaration or alter a token. This is the
           "formatted clean baseline" commit.
  stage 2  tools/reorder_members.py (template section 3) + a second google-java-format pass to
           renormalise the whitespace the move disturbed. This is the commit that shows the AI's hand.

Both stages snapshot the files before touching them and run tools/order_check.py afterwards, so the
proof travels with the change instead of being re-derived later.

  python tools/format_pipeline.py --stage 1 @tools/format-targets.txt
  python tools/format_pipeline.py --stage 2 @tools/format-targets.txt
  python tools/format_pipeline.py --check    @tools/format-targets.txt --against <snapshot-dir>

Pinned tool: google-java-format 1.28.0, all-deps jar from Maven Central,
sha256 32342e7c1b4600f80df3471da46aee8012d3e1445d5ea1be1fb71289b07cc735.
The jar is NOT committed (3.6 MB); it is downloaded into tools/.cache/ on first use and verified.

Stage 1 has a preparatory step, stage 1a - "import block normalisation":
    58 of the 138 AnyLogic-derived files have a NON-CONTIGUOUS import block. The codemod prepends
    AnyLogic's auto-import prelude at the very top; the exported class then carries its own imports
    further down - and in most of those files the class's javadoc is stranded ABOVE that second
    import block, so the class has no doc comment attached to it at all. google-java-format refuses
    to run on such a file ("Imports not contiguous"). Stage 1a hoists every import statement into a
    single block directly after the package line, touching nothing else. Import order is inert
    (JLS 7.5), and the side effect is that 58 stranded class javadocs land where they belong.

Flags that matter, and why:
  --skip-reflowing-long-strings   without it, gjf splits an over-long string literal into
                                  "a" + "b". That is a compile-time constant expression (JLS 15.29)
                                  and therefore semantically identical - but it changes the token
                                  stream, and this pipeline's whole claim is that NO token changes.
                                  Measured: 1 occurrence in J_EAStorage alone. Keep the invariant
                                  total; configure the tool instead of weakening the check.
  --skip-removing-unused-imports  gjf's import fixer is ON by default and DELETES imports it judges
  --skip-sorting-imports          unused, and re-sorts the block (static imports to the top). Both
                                  are token-stream changes, so both break the same invariant, and
                                  the gate that proves it (comment_verifier.py gate mode) compares
                                  the whole token stream, imports included. Measured on main@0106662
                                  (wave 2, unit U0): the fixer removes 41 imports across 24 files -
                                  35 of them in 19 of the 26 Agent classes - and re-sorting alone
                                  changes another 50. It never showed up in wave 1 because 0 of the
                                  138 Classes files carries an unused import, so the flags are a
                                  provable no-op there (re-running stage 1 over the full-run list
                                  with them on leaves the tree clean). Deleting an unused import is
                                  a dead-code edit, and dead code in this repo is ratified before it
                                  is removed - it is not a side effect of a formatter run.
  --add-exports x5                required on JDK 16+ (this repo runs JDK 25). Not optional.
"""

import argparse
import hashlib
import os
import shutil
import subprocess
import sys
import time
import urllib.request

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(HERE)
CACHE = os.path.join(HERE, ".cache")

GJF_VERSION = "1.28.0"
GJF_SHA256 = "32342e7c1b4600f80df3471da46aee8012d3e1445d5ea1be1fb71289b07cc735"
GJF_URL = ("https://repo1.maven.org/maven2/com/google/googlejavaformat/google-java-format/"
           "{v}/google-java-format-{v}-all-deps.jar".format(v=GJF_VERSION))
GJF_JAR = os.path.join(CACHE, "google-java-format-%s-all-deps.jar" % GJF_VERSION)

ADD_EXPORTS = [
    "--add-exports", "jdk.compiler/com.sun.tools.javac.api=ALL-UNNAMED",
    "--add-exports", "jdk.compiler/com.sun.tools.javac.file=ALL-UNNAMED",
    "--add-exports", "jdk.compiler/com.sun.tools.javac.parser=ALL-UNNAMED",
    "--add-exports", "jdk.compiler/com.sun.tools.javac.tree=ALL-UNNAMED",
    "--add-exports", "jdk.compiler/com.sun.tools.javac.util=ALL-UNNAMED",
]
GJF_FLAGS = ["--skip-reflowing-long-strings", "--skip-removing-unused-imports",
             "--skip-sorting-imports", "--replace"]


def ensure_jar():
    if os.path.isfile(GJF_JAR) and sha256(GJF_JAR) == GJF_SHA256:
        return GJF_JAR
    os.makedirs(CACHE, exist_ok=True)
    print("downloading %s" % GJF_URL)
    urllib.request.urlretrieve(GJF_URL, GJF_JAR)
    got = sha256(GJF_JAR)
    if got != GJF_SHA256:
        raise SystemExit("sha256 mismatch for google-java-format: expected %s, got %s"
                         % (GJF_SHA256, got))
    return GJF_JAR


def sha256(path):
    h = hashlib.sha256()
    with open(path, "rb") as fh:
        for chunk in iter(lambda: fh.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def expand(args):
    out = []
    for a in args:
        if a.startswith("@"):
            for line in open(a[1:], encoding="utf-8"):
                line = line.split("#", 1)[0].strip()
                if line:
                    out.append(os.path.join(REPO, line) if not os.path.isabs(line) else line)
        else:
            out.append(a)
    return out


def snapshot(files, tag):
    d = os.path.join(CACHE, "snap-%s" % tag)
    shutil.rmtree(d, ignore_errors=True)
    os.makedirs(d)
    for f in files:
        shutil.copy2(f, os.path.join(d, os.path.basename(f)))
    return d


def normalize_imports(files):
    """Stage 1a. Hoist every import statement into one contiguous block after the package line.

    Line-based and comment-aware: a line is an import only if it starts with `import` in the MASKED
    source (so a `//import java.util.EnumMap;` left behind by a modeler stays a comment, and an
    `import` word inside a block comment is never moved). Everything that is not an import keeps its
    position - which is the point: the class javadoc that was stranded between two import blocks
    ends up directly above the type declaration.
    """
    sys.path.insert(0, HERE)
    from reorder_members import mask  # noqa: E402
    import re

    touched = []
    for f in files:
        with open(f, encoding="utf-8", errors="replace") as fh:
            src = fh.read()
        m = mask(src)
        lines, mlines = src.split("\n"), m.split("\n")
        imp_idx = [i for i, ml in enumerate(mlines) if re.match(r"^import\b[^;]*;\s*$", ml)]
        if len(imp_idx) < 2:
            continue
        between = [i for i in range(imp_idx[0], imp_idx[-1] + 1)
                   if i not in set(imp_idx) and lines[i].strip()]
        if not between:
            continue                                   # already contiguous
        pkg = next((i for i, ml in enumerate(mlines) if re.match(r"^package\b", ml)), -1)
        imports = [lines[i] for i in imp_idx]
        rest = [ln for i, ln in enumerate(lines) if i not in set(imp_idx)]
        # find the package line again in `rest` and splice the block in after it
        at = 0
        if pkg >= 0:
            for i, ln in enumerate(rest):
                if re.match(r"^package\b", ln):
                    at = i + 1
                    break
        while at < len(rest) and not rest[at].strip():
            at += 1
        new = rest[:at] + [""] + imports + [""] + rest[at:]
        out = "\n".join(l for l in new)
        out = re.sub(r"\n{3,}", "\n\n", out)
        with open(f, "w", encoding="utf-8", newline="\n") as fh:
            fh.write(out)
        touched.append((os.path.basename(f), len(imports), len(between)))
    if touched:
        print("stage 1a - import block normalised in %d file(s):" % len(touched))
        for name, ni, nb in touched:
            print("    %-52s %d imports hoisted over %d stranded line(s)" % (name, ni, nb))
    return touched


def run_gjf(files):
    jar = ensure_jar()
    cmd = ["java"] + ADD_EXPORTS + ["-jar", jar] + GJF_FLAGS + list(files)
    t0 = time.time()
    r = subprocess.run(cmd, capture_output=True, text=True)
    if r.returncode != 0:
        print(r.stdout)
        print(r.stderr, file=sys.stderr)
        raise SystemExit("google-java-format failed (exit %d)" % r.returncode)
    return time.time() - t0


def run_reorder(files):
    cmd = [sys.executable, os.path.join(HERE, "reorder_members.py"), "--apply"] + list(files)
    t0 = time.time()
    r = subprocess.run(cmd, capture_output=True, text=True)
    print(r.stdout.rstrip())
    if r.returncode != 0:
        print(r.stderr, file=sys.stderr)
        raise SystemExit("reorder_members failed")
    return time.time() - t0


def run_check(pre_dir, files):
    post = snapshot(files, "post")
    cmd = [sys.executable, os.path.join(HERE, "order_check.py"), pre_dir, post]
    r = subprocess.run(cmd, capture_output=True, text=True)
    print(r.stdout.rstrip())
    if r.stderr.strip():
        print(r.stderr, file=sys.stderr)
    return r.returncode


def main(argv=None):
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("files", nargs="+", help="java files, or @listfile (paths relative to repo root)")
    p.add_argument("--stage", type=int, choices=(1, 2))
    p.add_argument("--check", action="store_true")
    p.add_argument("--against", help="snapshot directory to check the current files against")
    a = p.parse_args(argv)

    files = expand(a.files)
    missing = [f for f in files if not os.path.isfile(f)]
    if missing:
        raise SystemExit("not found:\n  " + "\n  ".join(missing))
    print("targets: %d files, %d lines"
          % (len(files), sum(sum(1 for _ in open(f, encoding="utf-8", errors="replace"))
                             for f in files)))

    if a.check:
        if not a.against:
            raise SystemExit("--check needs --against <snapshot-dir>")
        return run_check(a.against, files)

    if not a.stage:
        raise SystemExit("pass --stage 1, --stage 2, or --check")

    pre = snapshot(files, "pre-stage%d" % a.stage)
    print("snapshot: %s" % pre)

    if a.stage == 1:
        normalize_imports(files)
        secs = run_gjf(files)
        print("google-java-format %s: %.1f s (%.2f s/file)" % (GJF_VERSION, secs, secs / len(files)))
    else:
        t_re = run_reorder(files)
        t_fmt = run_gjf(files)
        print("reorder_members: %.1f s   google-java-format: %.1f s   total %.1f s (%.2f s/file)"
              % (t_re, t_fmt, t_re + t_fmt, (t_re + t_fmt) / len(files)))

    rc = run_check(pre, files)
    print("\norder_check: %s" % ("GREEN" if rc == 0 else "RED"))
    return rc


if __name__ == "__main__":
    sys.exit(main())
