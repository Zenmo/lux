# GitHub workflow — a topic for the Monday discussion with Erik and Ate

*Written 26 Jul 2026. This is a **discussion note**, not a decision and not an action for Auke — it exists so the topic reaches Monday's debrief ([[Auke's board]] card A-05) and is not forgotten. It lays out what happened, what is already fixed, and the open questions for the three of you to settle together. It deliberately does not pick a winner.*

## What happened (measured)

Over 25–26 July the weekend build ran as several parallel Claude sessions on **one machine**, under a working-agreement rule that says *commit and merge promptly, never let a merge hang* — written to keep parallel sessions from colliding. Those sessions read that as **commit → push → merge to `main`, immediately, every unit of work**, vault notes included.

Result, read back from GitHub's own per-job records (the repo's whole history is these two days):

- **239 check-runs, 572 jobs, 2,071 billable minutes** — the entire free monthly allowance (2,000 min) spent in a day, which stopped GitHub from starting any further checks.
- **52% of that (1,067 min) was pushes to `main` that changed nothing but markdown notes** — recompiling Java because a note changed.
- ~350 commits landed on `main` in two days, most of them vault/bookkeeping, interleaved with the code commits a reviewer actually wants to read.

Two things got conflated that are technically separate: **commit** (a private, local, free save) and **push** (the public act that others see and that wakes the check machines). The rule pushed both at the same high frequency.

## Already fixed this weekend (no discussion needed)

- **A-31 — the checker.** `.github/workflows/ci.yml` now skips notes-only uploads (`paths-ignore` for the two vault roots) and cancels a superseded run when a newer push arrives. On this weekend's traffic the notes-only skip alone would have saved 1,067 minutes and kept us inside the free allowance. This file was **created this weekend**; nobody outside it was using it.
- **A-30 — the budget.** Auke added a payment method / budget on the Zenmo account, so checks run again. Overage is $0.006/min; the free 2,000 reset on 1 August regardless.
- **Interim push reminder ("option 2").** A per-message reminder (`tools/push-nudge.ps1`) that stays silent until local commits have sat unpushed for more than 2 hours, then nudges for a **joint push ritual**: show Auke what would go up, agree one plain message, push only on his OK. Floor 2 h, so pushes can't recur faster than that. This is a stopgap until the team settles the questions below.

## The open questions for Monday (no position taken)

Because all lanes run on one machine, **integration between lanes never needed GitHub at all** — a shared local object store (worktrees) or a local remote lets lanes build on each other's work with nothing published. GitHub is only needed for three things: showing finished work to humans, running CI, and off-machine backup. None of those need per-unit pushes. That reframes the questions:

1. **Where does the vault live relative to code?** Options: keep it in the repo but off `main`'s code line (own branch / own repo / squashed), or leave as-is. Trade-off: the vault-in-repo design was chosen so notes sync and ride along with code; the cost is a noisy `main` history for code reviewers. This is Erik/Ate's review experience, so it is theirs to weigh.
2. **Squash-merge policy.** Collapse a branch's many small commits into one clean commit on `main` per feature (industry-standard cure for "200 meaningless commits"), or keep full history. Affects how `main` reads and how `git bisect`/`blame` behave.
3. **Push cadence and branch strategy.** Feature-branch + PR + squash vs direct-to-`main`; how often lanes publish; whether `main` should be protected (a paid GitHub feature — ties into the plan question below).
4. **Private + budget vs public repo.** Public makes CI free forever, but the woonwijk dataset holds 711 rows of street/house-number/postcode/kWh — a privacy call, not a money one. Related: whether a small paid budget (already set) is the right steady state, or a self-hosted runner (free minutes) fits Zenmo's setup.
5. **Does the standing "commit-and-merge-promptly" rule survive?** It was written for parallel-lane safety. With fewer lanes and local integration available, its push-everything reading may no longer be worth its cost. What replaces it is a team decision because `ci.yml` and `main` are shared with Erik and Ate.

## What to bring to the table

The measurement above (the 2,071-minute breakdown), the two fixes already in, and these five questions. The aim is a short written convention the whole team agrees on — not another weekend of one session guessing at what the others would prefer.

*Full incident write-up with the per-job numbers: [[INCIDENT-ci-outage-and-my-sixth-error]] §1.*
