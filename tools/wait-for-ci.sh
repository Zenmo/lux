#!/bin/sh
# C4/C5 — "done" means green on the commit that was actually pushed.
#   usage:  bash tools/wait-for-ci.sh [pr-number]      (default: the PR for the current branch)
#
# Waits for GitHub's checks on the PR's head commit and prints the verdict per job together with
# the sha it ran on — so the sentence you write afterwards ("12/12 green") names a commit and can
# be audited (C6).  On 25 Jul CI knew PR #39 was red 92 seconds after it opened; the session had
# already declared the work done and moved on.  This script is that 92 seconds, spent deliberately.
#
# Measured cost on this repo (25 Jul): compile + fast tests ~3 m 11 s, full run incl. anchors ~6 m 35 s.
# Exit 0 = all checks passed.  Exit 1 = a check failed.  Exit 2 = setup problem / no checks found.

set -u
pr=${1:-}

if [ -z "$pr" ]; then
	pr=$(gh pr view --json number -q .number 2>/dev/null) || true
	[ -z "$pr" ] && { echo "no PR for this branch; pass a number: bash tools/wait-for-ci.sh 39"; exit 2; }
fi

head=$(gh pr view "$pr" --json headRefOid -q .headRefOid 2>/dev/null) || { echo "cannot read PR #$pr"; exit 2; }
echo "wait-for-ci: PR #$pr, head $head"

# Checks can take a few seconds to appear after a push.
i=0
while [ $i -lt 12 ]; do
	gh pr checks "$pr" >/dev/null 2>&1 && break
	i=$((i + 1))
	sleep 10
done

start=$(date +%s)
gh pr checks "$pr" --watch --interval 15
rc=$?
echo "wait-for-ci: $(( $(date +%s) - start )) s waited"

gh pr checks "$pr" 2>/dev/null | sed 's/^/    /'
now=$(gh pr view "$pr" --json headRefOid -q .headRefOid 2>/dev/null)
if [ "$now" != "$head" ]; then
	echo "wait-for-ci: WARNING — the PR head moved while waiting ($head -> $now). Re-run against the new head."
	exit 2
fi

if [ $rc -eq 0 ]; then
	echo "wait-for-ci: GREEN on $head — this PR may be called done."
else
	echo "wait-for-ci: RED on $head — not done. Fix on the branch before anyone is told about it."
	exit 1
fi
