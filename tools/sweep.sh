#!/bin/sh
# sweep.sh — end-of-day janitor for this repo. Auke runs it.
# The chat Run button is POWERSHELL, and `bash` is not on the PATH there (Git for Windows keeps
# bash.exe in Git\bin, off the PATH on purpose, so its find/sort don't shadow the Windows ones).
# So from the Run button or any PowerShell prompt, in the repo folder:
#   & "$env:ProgramFiles\Git\bin\bash.exe" tools/sweep.sh
# From a Git Bash window, the short form still works:
#   bash tools/sweep.sh
# What it does, in order, printing a number for each step:
#   1. kills every vite dev server AND every design-lab file server on this machine (LUX is
#      the only vite project here; narrow the match if that ever changes) — wrappers included,
#      they hold folder locks. The design-lab servers are `node serve.mjs` on 5180/5181 and
#      match no 'vite' in their command line, so they survived every sweep before 2 Aug and
#      then made the next double-click of start.bat fail with "port already in use".
#   2. removes folders under .claude/worktrees/ that git no longer lists as worktrees
#   3. deletes local branches that are fully merged into main (safe -d only; branches
#      checked out in a live worktree are skipped automatically)
#   4. prunes stale remote refs and worktree records
# It NEVER force-deletes a branch. Squash-merged branches (upstream gone, git can't
# prove the merge) are printed as advisories with the exact command to run by hand.
# Exit 0 always — advisories are not failures.

set -u
root=$(git rev-parse --show-toplevel 2>/dev/null) || { echo "sweep: not in a git repo"; exit 2; }
cd "$root" || exit 2
[ -d lux2-vault ] || { echo "sweep: $root does not look like the lux2 repo — stopping"; exit 2; }

# --- 1. stray dev servers: vite, and the design labs' own file servers -----------------
killed=$(powershell -NoProfile -Command "Get-CimInstance Win32_Process -Filter \"Name='node.exe'\" | Where-Object { \$_.CommandLine -match 'vite|serve\.mjs' } | ForEach-Object { Stop-Process -Id \$_.ProcessId -Force; \$_.ProcessId }" | wc -l)
echo "sweep: killed $killed dev-server process(es)"

# --- 2. orphaned worktree folders (on disk but not registered with git) ---------------
git worktree prune
registered=$(git worktree list --porcelain | sed -n 's|^worktree ||p')
removed=0
for d in .claude/worktrees/*/; do
    [ -d "$d" ] || continue
    abs=$(cd "$d" && pwd -W 2>/dev/null || pwd)
    case "$registered" in
        *"$abs"*) ;;                                  # registered — keep
        *) if rm -rf "$d" 2>/dev/null; then
               echo "sweep: removed orphan folder $d"; removed=$((removed+1))
           else
               echo "sweep: COULD NOT remove $d — something still holds it open"
           fi ;;
    esac
done
echo "sweep: removed $removed orphan folder(s)"

# --- 3. local branches fully merged into main (safe delete only) ----------------------
deleted=0
for b in $(git branch --merged main --format='%(refname:short)'); do
    [ "$b" = "main" ] && continue
    git branch -d "$b" >/dev/null 2>&1 && { echo "sweep: deleted merged branch $b"; deleted=$((deleted+1)); }
done
echo "sweep: deleted $deleted merged branch(es)"

# --- 4. prune remote refs; advise on squash-merged leftovers --------------------------
git fetch --prune --quiet 2>/dev/null || echo "sweep: fetch failed — remote refs not pruned"
advis=0
for b in $(git branch --no-merged main --format='%(refname:short)'); do
    tracked=$(git branch --format='%(refname:short) %(upstream:track)' | sed -n "s|^$b ||p")
    case "$tracked" in *gone*)
        echo "sweep: ADVISORY — '$b' has no remote anymore (probably squash-merged)."
        echo "        If its PR is merged on GitHub, delete it by hand:  git branch -D $b"
        advis=$((advis+1));;
    esac
done
echo "sweep: done — killed $killed, removed $removed folder(s), deleted $deleted branch(es), $advis advisory(ies)"
exit 0
