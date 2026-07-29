# Proposal — gate the commit, not the desk

*Status: **IMPLEMENTED 25 Jul 17:45** — Auke's go-ahead was "implement them all, but make sure not to frustrate running sessions". All six landed; what was built and what it measures is in the last section. Written after the first red of the marathon ([PR #39](https://github.com/Zenmo/lux2/pull/39), 25 Jul 15:15–15:36), in answer to Auke's question: "do you expect this will happen more often?"*

## The incident in four numbers

| | |
|---|---|
| Wrong lines | **4**, all in `CreateCompanies.java` — four method calls pointing at the old address |
| Broke at | commit `676cc5c`, **15:03** (split 4/7), inherited by 5/7, 6/7, 7/7 |
| Red on GitHub | **15:15:45 → ~15:36** (≈20 min); CI said "failure" at **15:17:17** — **92 seconds** after the pull request opened |
| Reached `main` | **0**. 26 merges today, 0 reverts, 0 red merges |

The refactor itself was never wrong. The session's *working files* were correct the whole time. The mistake was in what went into the commit: the split moved four methods into a new class and corrected the four call sites, but the commit staged files by name (the `git add path/name` rule in [[Workflow]]) and left the corrected `CreateCompanies.java` out. The gate — compile, 12 tests, the two anchor numbers — was then run **against the working files, not against the commit**. So every number in the pull-request text was true of a state that was never pushed.

Plain version: the session checked its desk and shipped a box that was missing a page.

## Whose mistake was it — measured, not diplomatic

**A Claude session's. Ate has never touched this code.**

- All seven split commits, including the breaking one (`676cc5c`, 15:03), are authored `Auke Hoekstra <auke@aukehoekstra.nl>` with the trailer `Co-Authored-By: Claude Fable 5`. That identity is what a Claude session commits under on this machine.
- Repo-wide authorship: **146 commits Auke Hoekstra (= Claude sessions), 7 Erik van Velzen, 0 Ate Hempenius.** Ate has committed nothing to lux2.
- Ate's involvement is upstream and downstream of the mistake, never in it: he **wrote issue #10** ("Loader.java class needs to be refactored into smaller classes", 23 Jul), and PR #39 is addressed **to** him to review, rename and merge. The pull request itself was opened by the session, under Auke's account.
- The pre-existing loader code Ate is responsible for was not the problem either. The four methods were fine before and after; only their address changed, and one file was not told.

So: this is a self-inflicted Claude-session error inside work that Ate had asked for, on a branch he had not seen yet. Nothing to prevent on his side.

**Which means the cures split in two, and only one half can ever bind a human:**

| | Binds whom | Why |
|---|---|---|
| C1, C2, C3, C6 (leftover-file warning, gate the commit, gate each commit, numbers name their sha) | **Claude sessions only** | They live in [[Workflow]], which is the agreement between Auke and Claude. Their root cause is session-specific: the hand-written `git add path/name` list plus a session running its own gate and then self-certifying the result. A human in an IDE sees leftover modified files in the changes panel — that is C1, already built into the tools he uses |
| C4/C5 (green check before it counts as done) | **Everyone, if enforced at the repo** | This is the only lever that reaches Ate and Erik — "GitHub blocks the merge until `ci` is green". **Measured constraint: we cannot switch it on.** `GET /repos/Zenmo/lux2/branches/main/protection` returns **403 — "Upgrade to GitHub Pro or make this repository public"**. Branch protection is unavailable for a private repo on the current plan, so a required check is a convention for now, not a rule the platform enforces |

Honest read: gating the commit is **housekeeping for Claude sessions**, not a lesson for the team. Ate's protection against this exact failure is CI on `pull_request` — which already works, already runs for him, and already answered in 92 seconds.

## Do I expect it again? Yes — the class of mistake, not the same file

**Structural, i.e. built into how we work right now:**

1. **Staging is a hand-written list.** [[Workflow]] forbids `git add -A` (rightly — parallel sessions would swallow each other's files). Every commit is therefore a manual enumeration. This split moved 78 members across 7 commits and 9 files; a list that long goes wrong eventually.
2. **Nothing gates the commit.** The agreement says "build it first; red → don't commit". It does not say *build what you committed*. Desk-versus-box divergence is invisible to the session's own measurement, by construction.
3. **Multi-commit stories create states nobody looks at.** The whole point of PR #39 is that Ate can read it one step at a time — which means 7 intermediate trees, of which the session only ever ran the last one.
4. **Rebase and force-push re-roll the dice.** The corrected chain was re-applied and re-gated four times before it went out.

**Exposure today:** 139 commits on `main`, of which **31** touch compilable code; 26 merges. One red pull request. So the observed rate is roughly **1 in 26 units**, and the marathon still has the overnight fan-out (Track C rewrites 128 files unattended) and Sunday's screens ahead of it.

**What limits the damage, measured:** CI (`.github/workflows/ci.yml`) runs on every pull request and answered in **92 s**. `main` was never touched. Notably, the manual gate that "caught" this at 15:17 found what GitHub had already found at 15:17:17 — the real gap was not detection, it was that the session declared the work done and handed the PR to a human **before waiting 92 seconds**.

## Five candidate cures, with measured costs

All timings measured today on this machine (warm Gradle daemon) or read from the CI run log.

| # | Cure | What it catches | Wall-time cost | Side effects / what it does not do |
|---|---|---|---|---|
| **C1** | **"Clean tree" assertion**: after each commit, `git status --porcelain` must be empty, or every leftover file is named out loud in the commit message | Exactly this incident — after commit 4/7 the corrected file was still lying there, modified and uncommitted | **~0.1 s** | Noisy: scratch files and build leftovers trip it; a session legitimately mid-task has a dirty tree. So it is a *warning that must be answered*, not a hard stop. Does not catch the reverse (committing something never gated) |
| **C2** | **Gate the commit**: before opening a pull request, compile from a throwaway checkout of the pushed head, not from the working files | Any desk-vs-box divergence at the tip | **~3 s** for `:merged:compileJava` (measured: 2.7 s no-op, 3.3 s forced full recompile). Full anchors add **61 s** (plan v4 figure, not re-measured today) | A second build directory per session (disk); Gradle daemon contention when sessions build at once. The plan already treats RAM as the merge mutex (6 GB heap, ≤2 anchor-gated sessions) |
| **C3** | **Gate every commit in a chain**: `git rebase --exec './gradlew :merged:compileJava' main` | Every intermediate step, which is the *stated product* of a story-shaped PR | **~25–40 s** for a 7-commit chain (7 × ~3 s + rebase overhead) | Makes every rebase that much more expensive, and rebases are frequent on a branch racing a 139-commit day. Compile only — running the full tests per commit would be 7 × 61 s+ and is not worth it |
| **C4** | **"Not done until CI is green on the pushed head"** — no code to write, CI already runs on `pull_request`; what changes is the definition of done | Everything the CI job covers, on the exact commit a human will read | **3 m 11 s** for the compile + fast-tests job; **6 m 35 s** for the full run including anchors (both measured on today's runs) | This is *waiting*, not working. Strictly serial across 26 units it would add ~1.5–3 h of wall time in a day; spread over 3–4 parallel sessions most of it is absorbed. The temptation to overlap is exactly what caused this incident |
| **C5** | **Hands-to-human rule**: a PR left open for a teammate is not "done" until its check is green. C4, narrowed to the rare case | The one case where being red costs trust rather than minutes | **~3–6.5 m, once** (1 such PR today) | Almost free because it is rare. Does nothing for self-merged work — but self-merged work already has CI on `main` as referee |
| **C6** | **Numbers name their commit**: any figure in a log note or PR text is written as "measured on `<sha>`" | Nothing technically — it makes the divergence *visible in the artifact* | **0** (a wording rule) | Only works if someone reads it. But it would have made "12/12 tests on a tree that was never pushed" impossible to write down without noticing |

## What I would recommend, and what I would not

**Recommend as the baseline: C1 + C5 + C6.** Combined cost is roughly zero (0.1 s per commit, one 3–6 minute wait per teammate-facing PR, a wording rule), and together they close this incident's exact path: the leftover file gets flagged, the false number cannot be written cleanly, and the one PR that a human touches is proven green before he is told about it.

**Add C3 for story-shaped PRs only** — where the commit-by-commit reading *is* the deliverable, ~30 s to prove all seven steps compile is proportionate.

**I would not make C4 universal during the marathon.** At 26 units a day the waiting is real, and its benefit over C2 is small since `main` already has CI as referee and today's score is 0 red merges. Overnight is the exception: nobody is waiting, so the strict version is free there and the fan-out is exactly where an unread red would sit longest.

**Counter-argument, stated honestly:** all of this fixes a failure that the existing nets already caught in 92 seconds, with zero damage to `main`. A reasonable reading is "the system worked, change nothing". The case for acting anyway is narrow and specific — the one artifact that goes to a teammate is the one the current process protects least, because the session's own gate and the session's own hand-off are the same step.

## Implemented — what was built, and what it measured

Go-ahead 25 Jul ~17:40, with one condition: **do not frustrate the running sessions** (phase-2 orchestrator, Track C wrapping up). How that condition was honoured is the last table.

| Cure | Landed as | Red/green proof, measured 25 Jul |
|---|---|---|
| **C1** leftover warning | `C:\dev\lux2\.githooks\post-commit` + `git config core.hooksPath` (local, not committed — each clone opts in) | **Fires** on the incident's shape: two tracked `.java` edited, one committed → names the other. **Silent** on a docs-only commit with another doc left behind, and on a `.java` commit with only a `.md` left behind. Cost ~0.1 s; git ignores a post-commit exit code, so it cannot block anything |
| **C2** gate the commit | `C:\dev\lux2\tools\gate-commit.sh` | **RED on `e1cd085` in 6 s**, reproducing all four `cannot find symbol` errors CI found. **GREEN on `main` (`1f8ca9e`) in 3 s** |
| **C3** gate every commit | `C:\dev\lux2\tools\gate-chain.sh` | **RED on the original chain: stops exactly at `676cc5c` (split 4/7)**, 9 commits in 10 s — the tool names the breaking commit by itself. **GREEN 8/8 in 19 s** on the fixed chain |
| **C4/C5** done = green on the pushed head | `C:\dev\lux2\tools\wait-for-ci.sh` + the rule in [[Workflow]] | Run against PR #39: **GREEN on `f6a6f5247c6cc28e3b7933226d2ca213f9eaec79`** — compile + fast tests **3 m 11 s**, anchors **7 m 22 s**. (Side finding: PR #39 is now genuinely green and ready for Ate) |
| **C6** numbers name their commit | Rule in [[Workflow]]; `wait-for-ci.sh` prints the sha it verified, so the sentence writes itself | This note and this table follow it |

Also landed: `C:\dev\lux2\.gitattributes` — `*.sh` and `.githooks\*` pinned to LF, because `core.autocrlf` is `true` here and a CRLF script dies with `/bin/sh^M: bad interpreter`. Deliberately narrow: **no `* text=auto`**, which would renormalize the whole tree under running sessions' feet.

**How the running sessions were kept out of it** — the condition Auke set:

| Risk | What was done instead |
|---|---|
| A hook that blocks or breaks other sessions' commits | Only a **post-commit** hook, whose exit code git ignores by construction. No `pre-commit`, no `pre-push`. Tested from a throwaway worktree, never from a session's worktree |
| Line-ending churn across the tree | `.gitattributes` limited to two patterns matching **only files that did not exist before**; zero existing files renormalized |
| Build contention (RAM mutex: 6 GB heap, ≤2 anchor-gated sessions) | Every gate is **compile-only** — no tests, no anchors. Measured 3–19 s. Verification ran in throwaway worktrees under `.claude\worktrees\` (gitignored), all removed afterwards |
| Touching branches or worktrees in use | Nothing outside `main` was written. PR #39's branch, the `a16-bilingual` worktree and the G4-5 worktree were read only. `gate-chain` rebases a **detached copy**, never the branch |
| Rules invalidating work in flight | [[Workflow]] states the rules apply to units started after 25 Jul 17:45; nothing in flight restarts or is re-gated |
