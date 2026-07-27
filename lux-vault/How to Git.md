We loosely follow [Conventional Commits](https://www.conventionalcommits.org/en/v1.0.0/#specification). This is a template:

> <type>(<scope>[/subscope]): <description>
> 
> [<description>]
> 
> [<issue>]

Example:

> feature(loader): load weather from excel
> 
> Ambient temperature used to be loaded from an H2 SQL script.  
> This is now loaded from an excel file.
> 
> Closes #4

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

**So nothing automatic pushes any more.** What is left is a person or a session typing `git push` while standing on the local `main`, which is 505 commits ahead of GitHub's. GitHub cannot block that on this plan. Two things close it, both cheap: point the local `main` back at GitHub's (`git branch -f main origin/main` — checked, nothing is lost, every commit on it is also on the working branch), and a `pre-push` hook that refuses `main`.

## Where the work stands, and where to carry on

- Pull request #65 is Erik's review target. **Do not commit onto `ui-remake`** while he is reading it — the thing under review would move under him.
- The local branch `auke` already contains everything `ui-remake` has, plus seven commits. It is the natural working branch; carrying on there costs nothing and needs no new branch.
- Three worktrees still hold work that has not reached it: 8 commits on `trackf/loader-split-for-ate`, 2 on `sun/shadows-c`, 1 on `e3b/overlays-legend`. Those merge into the working branch in the ordinary, unasked way.

## Open, not for me to settle

- Erik's example writes `feature(loader)`, the specification he links uses `feat`. "Loosely follow" covers it, but one of the two should become the habit if a changelog tool is ever pointed at this.
- One shared working branch, or one per session? With several sessions on one machine a single long-lived branch is the simplest thing that works; a branch per session is cleaner in theory and costs merges in practice.
- Does the vault ride along in the same pull requests as the code? It works, and it means Erik sees note changes in every review. Prefixing them `docs(vault):` lets him skip them in one glance.