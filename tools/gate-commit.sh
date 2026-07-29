#!/bin/sh
# C2 — gate the commit, not the desk.
#   usage:  bash tools/gate-commit.sh [commit-ish]        (default: HEAD)
#
# Compiles the tree AS COMMITTED, in a throwaway worktree, so a file that was edited but never
# staged cannot make the check pass.  This is the difference that turned PR #39 red on 25 Jul:
# the session's own gate was green against its working files while the pushed commit was missing one.
#
# Cheap on purpose: compileJava + compileTestJava only, no tests, no anchors — the anchors are the
# merge gate and cost ~61 s plus 6 GB of heap, which the RAM mutex limits to two sessions at a time.
# Exit 0 = the commit builds.  Exit 1 = it does not (javac output above).  Exit 2 = usage/setup problem.

set -u
rev=${1:-HEAD}

root=$(git rev-parse --show-toplevel 2>/dev/null) || { echo "not in a git repo"; exit 2; }
sha=$(git rev-parse --verify --quiet "$rev^{commit}") || { echo "no such commit: $rev"; exit 2; }
short=$(git rev-parse --short "$sha")

wt="$root/.claude/worktrees/gate-$short"          # .claude/worktrees/ is gitignored
cleanup() { git -C "$root" worktree remove --force "$wt" >/dev/null 2>&1; }
trap cleanup EXIT INT TERM

echo "gate-commit: building commit $short as committed ($(git log -1 --format=%s "$sha" | cut -c1-70))"
git -C "$root" worktree add --detach --quiet "$wt" "$sha" || { echo "could not create worktree"; exit 2; }

start=$(date +%s)
( cd "$wt/backend" && ./gradlew :merged:compileJava :merged:compileTestJava --console=plain -q )
rc=$?
echo "gate-commit: $(( $(date +%s) - start )) s"

if [ $rc -eq 0 ]; then
	echo "gate-commit: GREEN — commit $short compiles"
else
	echo "gate-commit: RED — commit $short does NOT compile (exit $rc). Do not push this as done."
	exit 1
fi
