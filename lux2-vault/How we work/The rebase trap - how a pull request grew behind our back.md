# Incident — a standing rule I wrote had a trap that nearly shipped another lane's work

*26 Jul 2026 ~01:30. Found by the U1 lane, not by me. No damage: caught before merge, and every file is verified present on `origin/main`. Written up because the rule is mine and five lanes were following it all night.*

## The rule, and the trap in it

Standing rule 4 of [[Run plan — wave 2, unattended overnight]] §3 said, for every lane:

> Every push: `git pull --rebase --autostash` then `git push`, retry once.

The intent was fine — a board watcher pushes to `main` every few minutes, so plain pushes get rejected constantly and lanes needed a reflex that just works.

**The trap**: if a lane has already run `git rebase origin/main` on its branch, a later `git pull --rebase` rebases onto the branch's **stale recorded upstream**, not onto `origin/main`. On PR [#52](https://github.com/Zenmo/lux2/pull/52) this replayed **10 of `main`'s commits onto the feature branch**, and the pull request's diff silently grew from 3 files to **14** — including:

- `tools/order_check.py`, which belongs to a different lane and was explicitly off-limits to this one,
- a **deletion** of `lux2-vault/Log-sessions/wave2/CORRECTIONS.md`,
- reverts of two board notes another session had just written.

None of that appeared in the lane's own `git log`, which looked entirely normal.

## What caught it, and what would not have

**What caught it:** reading `gh pr view 52 --json files` — asking GitHub what the pull request actually contains.

**What would not have caught it:** the local `git log`, the local diff, `gate-commit.sh` (it compiles the committed tree, and the tree compiled fine), or the three CI jobs (the extra files were vault notes and a tool that still worked).

This is the same failure this repo already has a rule for. From [[Workflow]], after PR #39: *a gate run against your open files proves nothing about what you pushed.* The lesson generalises one step further — **your local history proves nothing about what your pull request contains.**

**The fix used:** merge `origin/main` in (`8c73147`) rather than force-push, since the branch was already published. Final diff back to **3 files**, with `tools/order_check.py` verified byte-identical to `main`.

## Verified afterwards, from outside the lane

Every file the bad diff would have removed is present on `origin/main`: `CORRECTIONS.md`, `CORRECTIONS-orchestrator.md`, `VERIFY.md`, `CHECK-frozen-floor.md`, `Auke's board.md`, the run plan. PR #52's merged diff is **3 files** — `ci.yml`, its own record, one run-plan row. The only vault file deleted anywhere tonight is `Plans/Archive/Port completeness register.md`, and that was a **move** out of `Archive` by a different session (rebuilt at `Plans/`, 377 lines), not a loss.

## The corrected rule

1. **On a feature branch, never `git pull --rebase`.** Use `git fetch origin` then an explicit `git rebase origin/main` (before publishing) or `git merge origin/main` (after publishing).
2. **`git pull --rebase --autostash` is for the shared `main` checkout only** — where it is still exactly right, and where every lane and the board watcher should keep using it.
3. **Before merging any pull request, read its file list from GitHub**: `gh pr view <n> --json files`. If a path appears that the unit does not own, stop. This is the cheap check that caught it — seconds, and it sees what the local tools cannot.

*Rule 3 is the one worth keeping even if the other two are ever forgotten.*

## Proposed, not done: an addition to [[Workflow]]

Rule 3 belongs next to the "gate the commit, not the desk" section of the working agreement, since it is the same lesson one level out. **That file is the team's agreement, so this session is not editing it — it is a proposal for Auke.** One line would do:

> **Before merging: `gh pr view <n> --json files`.** Your local history proves nothing about what the pull request contains — a stale-upstream rebase silently grew PR #52 from 3 files to 14, including another lane's tool and the deletion of a note (26 Jul, caught before merge).
