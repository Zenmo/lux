#!/bin/sh
# C3 — gate every commit in a chain, for pull requests whose commit-by-commit story IS the deliverable.
#   usage:  bash tools/gate-chain.sh [branch-or-commit] [base]     (defaults: HEAD, origin/main)
#
# Replays the chain in a throwaway detached worktree and compiles after each commit, so an
# intermediate step that does not build is caught before a human reads it one commit at a time.
# The branch itself is never moved: the rebase runs on a detached HEAD in a copy.
#
# Measured on the PR #39 chain (25 Jul): stops at commit 4/7 on the red version, 7/7 green on the fixed one.
# Exit 0 = every commit compiles.  Exit 1 = a commit does not (its subject is printed).  Exit 2 = setup problem.

set -u
tip=${1:-HEAD}
base=${2:-origin/main}

root=$(git rev-parse --show-toplevel 2>/dev/null) || { echo "not in a git repo"; exit 2; }
tipsha=$(git rev-parse --verify --quiet "$tip^{commit}") || { echo "no such commit: $tip"; exit 2; }
basesha=$(git rev-parse --verify --quiet "$base^{commit}") || { echo "no such base: $base"; exit 2; }
short=$(git rev-parse --short "$tipsha")
n=$(git rev-list --count "$basesha..$tipsha")
[ "$n" -eq 0 ] && { echo "nothing to gate: $tip is not ahead of $base"; exit 0; }

wt="$root/.claude/worktrees/gate-chain-$short"     # .claude/worktrees/ is gitignored
cleanup() {
	git -C "$wt" rebase --abort >/dev/null 2>&1
	git -C "$root" worktree remove --force "$wt" >/dev/null 2>&1
}
trap cleanup EXIT INT TERM

echo "gate-chain: $n commits, $(git rev-parse --short "$basesha")..$short, compiling after each"
git -C "$root" worktree add --detach --quiet "$wt" "$tipsha" || { echo "could not create worktree"; exit 2; }

start=$(date +%s)
( cd "$wt" && git rebase --exec '(cd backend && ./gradlew :merged:compileJava --console=plain -q)' "$basesha" )
rc=$?
echo "gate-chain: $(( $(date +%s) - start )) s for $n commits"

if [ $rc -eq 0 ]; then
	echo "gate-chain: GREEN — all $n commits compile"
else
	stopped=$(git -C "$wt" log -1 --format='%h %s' 2>/dev/null)
	echo "gate-chain: RED — the chain stops after: $stopped"
	echo "gate-chain: that commit, or the one right after it, is missing a file it needs."
	exit 1
fi
