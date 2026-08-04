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

# How we work with this — written under Erik's text

## The rule, in one line

Nothing lands on `main` by pushing. We commit and push as freely as before, but onto a **working branch**; that branch reaches `main` through a pull request that a **second person** approves and merges.

## The routine — two levels, and only the top one is gated

**Inside our own work — nothing to ask anyone:**

1. Never work on `main`. A session branches off the working branch.
2. Commit as often as it helps.
3. Push the branch whenever. Pushing a branch disturbs nobody.
4. Finished and green → **merge it into the working branch yourself, straight away**, delete the branch, remove the worktree. That is how the other sessions see the way is clear.

**From the working branch to `main` — the gate:**

5. When a piece of meaning is finished, open a pull request from the working branch to `main`, squashed into one commit titled in Erik's format above.
6. A second person approves and merges it. We never merge our own into `main`.
7. After the merge, the working branch starts fresh off the new `main`.

## Etiquette

- **One pull request per finished piece of meaning, not per commit.** Aimed at one reviewer, a stream of merges becomes either a rubber stamp or a queue.
- **Squash when merging**, and write the title in Erik's format — a squash merge takes that title as the commit subject.
- **Green before you ask.** `bash tools/wait-for-ci.sh <pr>` on the head you actually pushed; a check against your own open files proves nothing about what you pushed.
- **Never force-push a branch someone is reading.**
- **Vault changes carry `docs(vault):`** so Erik can skip them in one glance, and stay separable from code commits.
- **Bring loose worktrees in first.** Work left on a branch nobody merges is orphaned work.

## The guard on `main`, and what it is not

GitHub cannot enforce this rule on this repository: asking for the branch-protection settings answers *"Upgrade to GitHub Pro or make this repository public"*. So the block is local — `.githooks\pre-push` refuses any push whose target is `main`, and `core.hooksPath` already points at that folder, so a clone needs one line: `git config core.hooksPath .githooks`.

A hook is a guard rail, not a lock: `git push --no-verify` walks straight past it, and it only protects a clone that uses this hooks folder. It stops the accident, not a decision — when `main` legitimately has to move by hand, `--no-verify` is the deliberate way to say so.

**Nothing here runs on a timer.** A push is a deliberate act at the end of a unit of work, never a side effect of a script, a loop or a schedule. That rule was bought the expensive way: a heartbeat script that committed and pushed on a clock fast-forwarded `main` over a teammate's deliberate reset, and GitHub auto-closed his pull request as "Merged" — which can never be undone. Before pushing, check whether the remote moved under you; a fast-forward is not proof that nobody meant something else.

## Still open, not for one session to settle

- Erik's example writes `feature(loader)`, the specification he links uses `feat`. "Loosely follow" covers it, but one of the two should become the habit if a changelog tool is ever pointed at this.
- One shared working branch, or one per session? With several sessions on one machine a single long-lived branch is the simplest thing that works; a branch per session is cleaner in theory and costs merges in practice.
- Does the vault ride along in the same pull requests as the code? It works, and it means Erik sees note changes in every review.
- **Opinion, marked as opinion:** a second approval is a rule shaped for a larger team, and with one full-time developer besides the work here it tends to become a signature rather than a reading. The cost of complying is genuinely low, so comply; revisit only if waiting for approvals becomes what holds the work up. The real lever is pull-request size, not the approval count.

*The general Zenmo git agreements — the ones that hold in every shared repo, not just this one — live outside this repo in `C:\lore\kennis\git-bij-zenmo.md` on Auke's machine. The 27 July incident that produced the rules above is recorded in [[Log]]; this note carries what is true now.*
