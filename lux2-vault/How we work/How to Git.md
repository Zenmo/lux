# How to Git

We loosely follow [Conventional Commits](https://www.conventionalcommits.org/en/v1.0.0/#specification). This is a template:

```
<type>(<scope>[/subscope]): <description>

[<description>]

[<issue>]
```

Example:

```
feature(loader): load weather from excel

Ambient temperature used to be loaded from an H2 SQL script.
This is now loaded from an excel file.

Closes #4
```

The title has a soft limit at 50 characters.

---

# How we work with this — Claude's reading, written under Erik's text

## The rule, in one line

Nothing lands on `main` by pushing. We commit and push as freely as before, but onto a **working branch**; that branch reaches `main` through a pull request that a **second person approves**.

That model is sound and it is what most teams do. It does not slow the building down, because the gate sits at the end of a unit of work, not in front of every commit. Four things on our side are still pointed the old way, and one of them will re-create today's collision if it is not fixed.

## What happened on 27 July, measured

- Erik reset `main` back to `8da4a83` — the state before our work — **four times** today: 12:46, 12:53, 13:00 and 13:08 UTC. Each time an automatic timer on this machine pushed it forward again within minutes. That is what the back-and-forth was; it was not a merge conflict.
- The timer was `C:\dev\lux2\tools\board.sh`, a script that committed and pushed to `main` on a clock. It was deleted in commit `17c0c07`, so it will not push again.
- **Nothing was lost.** Erik put the work on the branch `ui-remake` and opened [pull request #65](https://github.com/Zenmo/lux2/pull/65) for it. Locally everything is still here as well: 503 commits.
- **GitHub cannot enforce this rule on this repository.** Asking for the branch-protection settings answers *"Upgrade to GitHub Pro or make this repository public"* (HTTP 403). So no server-side block exists on pushing to `main`; the rule holds because we hold it. Ten people have push rights.

## Four things to change on our side

**1 — The local `main` is a loaded gun.** The `main` branch on this machine is 503 commits ahead of GitHub's. Any session that happens to sit on `main` and pushes re-runs today exactly. Because GitHub cannot block it, the only reliable stop is local: a `pre-push` hook that refuses to push `main`, plus resetting local `main` to GitHub's version once #65 is merged. Until that is done, "don't push main" is a thing to remember, and remembering is what failed today.

**2 — Our own working agreement says "merge" without saying where.** [[Workflow]] makes committing *and merging* a standing mandate, says a merge must never hang, and calls a session finished only when its branch is merged. All of that stays true and stays free — it only has to name its target. **Merging between our own branches does not change at all**: a session branch goes into the working branch the moment it is done and green, without asking anyone, exactly as now. That is what keeps parallel sessions from jamming, and it is still right. **Only the last hop is no longer ours** — working branch into `main` — and that one becomes a pull request a second person approves. Written down today, [[Workflow]] never says which branch it means, so a session will read it as `main`. Naming the target is the whole change.

**3 — The timer script is still inside pull request #65.** `tools/board.sh` is present on the `ui-remake` branch; it is only deleted in local commit `17c0c07`, which is not in the pull request. If #65 merges as it stands, the script that caused the four resets lands on `main`. Adding that one commit to the branch before the merge fixes it.

**4 — The push reminder counts against the wrong branch.** A reminder fires on every turn here: *"503 local commits not yet on GitHub… good moment for the joint push ritual."* It measures the distance to `main`. Under the new rule that number is meaningless and the nudge points at the forbidden action. It should measure the distance to the working branch, or go.

## The routine — two levels, and only the top one is gated

**Inside our own work — unchanged, nothing to ask anyone:**

1. Never work on `main`. A session branches off the working branch.
2. Commit as often as it helps.
3. Push the branch whenever. Pushing a branch disturbs nobody.
4. Finished and green → **merge it into the working branch yourself, straight away**, delete the branch, remove the worktree. Same mandate as before, same reason: it is how the other sessions see the way is clear.

**From the working branch to `main` — the new gate:**

5. When a piece of meaning is finished, open a pull request from the working branch to `main`, squashed into one commit titled in Erik's format above.
6. A second person approves and merges it. We never merge our own into `main`.
7. After the merge, the working branch starts fresh off the new `main`.

Because every pull request now goes to a teammate, the rule in [[Workflow]] that a pull request someone else reads must be green on its pushed head — `bash tools/wait-for-ci.sh <pr>` — applies to all of them, not just the occasional one.

## Is this the best approach? Opinion, marked as opinion

**In favour, and it is strong.** Erik is the only developer on this repository besides the work here, and the code arrives at a pace no one can follow commit by commit. A review gate at `main` gives him one readable surface instead of a stream, and it makes `main` a place he can trust without watching it. Today he was reduced to resetting the branch by hand four times; a pull request is the civil version of the same act.

**Against, honestly.** Two approvals is a rule shaped for a larger team. With one full-time developer, the second approval tends to become a signature rather than a reading, and a rule that is performed rather than used decays. One coder's review plus a green build catches nearly everything the second reader would. I would comply without arguing — the cost is genuinely low here — and only revisit it if waiting for approvals actually becomes what holds the work up.

**The real risk is not the rule, it is pull-request size.** Under the old regime this repository saw dozens of merges a day. Aimed at one reviewer that becomes either a rubber stamp or a queue. The lever is **one pull request per finished piece of meaning, not per commit** — which is exactly the squashing you already proposed, and it fits Erik's commit template, since the squashed title *is* the conventional header.

**On Erik's commit format itself:** low cost, widely used, and it composes with our own rule that a message must be auditable by a non-coder. Put the `type(scope): description` line first and keep the numbers in the body:

> `fix(tools): remove the board.sh timer`
>
> `The script committed and pushed to main on a clock.`
> `5 copies on disk to 0.`

## Is anything still able to push on its own? Swept 27 July

Seven checks on this machine, all read-only:

| Checked                                                              | Result                                                                                 |
| -------------------------------------------------------------------- | -------------------------------------------------------------------------------------- |
| Every file under `C:\dev\lux2` containing `git push` or `gh pr merge` | None. Only a deny-list line in settings, a git sample file, and prose in these notes.  |
| `tools\board.sh`, the timer                                          | Gone. Zero copies on disk, worktrees included.                                          |
| Active git hooks                                                     | One: `.githooks\post-commit`. It prints a warning and exits.                            |
| GitHub Actions workflows (`ci.yml`, `ui-strings.yml`)                | Read-only: checkout, setup-java, setup-node, upload-artifact. No write right, no push.  |
| Cron jobs and scheduled tasks (Claude and Windows)                   | None.                                                                                   |
| Running processes looping                                            | None.                                                                                   |
| The two reminders that fire each turn                                | Both only print. `tools\push-nudge.ps1` reads git and writes one line; it never pushes.  |

**So nothing automatic pushes any more.** What is left is a person or a session typing `git push` while standing on the local `main`, which is some five hundred commits ahead of GitHub's. GitHub cannot block that on this plan.

### The gun is unloaded — done 27 July

Two moves, solving different halves of it. Both are in place:

1. **The local `main` points back at GitHub's.** It held 503 commits GitHub's did not; it now sits on the same commit, ahead 0 and behind 0. Nothing was lost — the old tip is on the working branch, checked before the move. Standing on `main` and pushing now sends nothing, because there is nothing to send. That was the big accident: five hundred commits landing at once, which is what Erik reset four times.
2. **A `pre-push` hook refuses `main`** — `.githooks\pre-push`. `core.hooksPath` already pointed at that folder, so it needs no setting to remember. Measured: a push aimed at `main` is refused with exit 1 and an explanation; a push of the working branch goes through untouched. That is the small accident covered: someone commits *new* work on `main` and pushes it.

Honest about the limits: a hook is a guard rail, not a lock. `git push --no-verify` walks straight past it, and it only protects a clone that uses this hooks folder. The actual lock is GitHub's branch protection, and that needs either a paid plan or a public repository. Until then the rule rests on the two moves above plus attention.

## What is loose right now — surveyed 27 July

A branch named `ui-remake-part2` sitting on top of `ui-remake` is the right shape, and it already exists under another name: **`auke` is exactly that branch** — everything `ui-remake` has plus the commits made since, and nothing else. It has never been pushed, so this is a rename rather than a new branch: `git branch -m auke ui-remake-part2`. One second, no content moves, the working tree is untouched. Building a fresh branch and moving commits across reaches the identical result with more steps and more ways to slip. (The name will mislabel the branch if it also carries non-UI work, which is a matter of taste, not of safety.)

**Nothing from the last few hours is sitting outside it.** Everything worked on today is already in. Three branches do hold work that is not:

| Branch                        | Not yet in the working branch                                  | Age  | What happened                                               |
| ----------------------------- | -------------------------------------------------------------- | ---- | ------------------------------------------------------------ |
| `sun/shadows-c`               | 2 commits — real cast shadows in 3D, plus two measured bug fixes | 15 h | **merged in**, see below                                     |
| `e3b/overlays-legend`         | 1 commit — colour literals replaced by tokens                    | 27 h | **left alone — superseded**, see below                       |
| `trackf/loader-split-for-ate` | 8 commits — the loader split                                    | 2 d  | left alone; that is pull request #39, waiting for Ate       |

**The shadows merged, with two files to reconcile by hand.** The clock was rebuilt into the top bar while the shadow work was being written, so both sides had changed the same two files. Both sides were kept: `sunLight.js` keeps the sun-off switch *and* the shadow value; `SunClock.svelte` keeps the map/bar split *and* the shadow read-out. One thing had to be added to make that true rather than merely conflict-free: the bar draws the clock but never sees the map's props, so the shadow now travels through the shared map state next to the phase — without it the read-out would have said 0.00 for ever while the shadows themselves worked. Frontend build green afterwards: 796 modules, 2.5 s.

**The colour-token branch was not merged, because the same job was already done better on this branch.** Both set out to stop the legend and the map drifting apart; they arrived at different mechanisms. That branch threads token names through the bucket builder and gets `overlays.ts` down to 5 colour literals. This branch had already introduced a lookup table, `lib/map/overlayPalette.ts`, that both the map and the legend read — and `overlays.ts` is down to **zero** colours, `App.svelte` likewise (its one remaining hex sits inside a comment). Merging would mean re-introducing the losing design and rebuilding the file around it. The branch is left standing; nothing is lost, and if something in it turns out to be missing here it can be taken out one piece at a time.

**Two loose ends a rename does not touch, and does not endanger.** Six files in the main checkout are changed but not committed — five vault notes and a new Obsidian graph setting. A rename does not move the working tree, so they simply stay where they are. Separately, `tools\board.sh` shows as deleted-but-uncommitted inside three worktrees; harmless, and the deletion is already committed on the working branch, so merging those branches in will not bring the timer script back.

## Etiquette for the next pull request

Continuing on the working branch and opening a pull request works — with one trap that is worth a sentence, because it is the sort of thing that annoys a reviewer.

**The trap: a pull request from the working branch to `main` today shows 507 commits**, not the handful you just made, because `main` on GitHub does not have any of the earlier work yet. That is all of pull request #65 a second time, and Erik would be asked to review the same thing twice. Against `ui-remake` as base the same branch shows **9 commits** — the real new work. So either:

- **Wait for #65 to merge**, then open the pull request against the new `main`. It will then show only what is new. Simplest.
- **Or open it now with `ui-remake` as the base.** GitHub moves it over to `main` by itself once #65 is merged.

The rest is ordinary courtesy:

- **Squash when merging.** Four `board: heartbeat` commits are sitting in the history; a squash keeps them out of `main` and gives the merge one readable title.
- **Write the pull-request title in Erik's format**, because a squash merge takes that title as the commit subject.
- **Green before you ask.** `bash tools/wait-for-ci.sh` on the pull request number, on the head you actually pushed.
- **Never force-push a branch someone is reading.**
- **Bring the loose worktrees in first.** They hold 8, 2 and 1 commits that are not on the working branch yet; left behind, they are orphaned.
- One thing already in our favour: the working branch contains the commit that deletes the timer script, which is still present in #65.

## Where the work stands, and where to carry on

- Pull request #65 is Erik's review target. **Do not commit onto `ui-remake`** while he is reading it — the thing under review would move under him.
- The local branch `auke` already contains everything `ui-remake` has, plus the commits made since. It is the natural working branch; carrying on there costs nothing and needs no new branch. Its name says nothing about its content, though — renaming it is free until the first push and a nuisance after.
- Three worktrees still hold work that has not reached it: 8 commits on `trackf/loader-split-for-ate`, 2 on `sun/shadows-c`, 1 on `e3b/overlays-legend`. Those merge into the working branch in the ordinary, unasked way.

## Open, not for me to settle

- Erik's example writes `feature(loader)`, the specification he links uses `feat`. "Loosely follow" covers it, but one of the two should become the habit if a changelog tool is ever pointed at this.
- One shared working branch, or one per session? With several sessions on one machine a single long-lived branch is the simplest thing that works; a branch per session is cleaner in theory and costs merges in practice.
- Does the vault ride along in the same pull requests as the code? It works, and it means Erik sees note changes in every review. Prefixing them `docs(vault):` lets him skip them in one glance.