# When a program commits by itself

*Measured 2 August 2026. Auke is setting up how git should work across all Zenmo repositories in one place; this note is the LUX2 evidence for that, not a decision. Card **A-58** on [[Auke's board]] tracks it. Until he says otherwise, no session changes anything structural about git here.*

## The one confirmed self-committing program in this repository

`tools/board.sh`, 161 lines, in `watch` mode. Every 300 seconds it rewrites two vault notes between marker lines and, whenever a fact beyond the clock has changed, runs `git commit -- <the two notes>` followed by `git push origin main`, retrying through `git -c rebase.autoStash=true pull --rebase` up to three times. It produced **135** saved points prefixed `board:` and **156** carrying `[skip ci]`.

It was deleted from `ui-remake-part2` on 27 July. **It is alive again on `main`**, because Erik's fold-in carried it back, and `origin/main:.claude/settings.json` still grants it permission. On `main` today: timer present, permitted, unguarded.

Its damage record is in [[How to Git]]: on 27 July Erik reset `main` four times — 12:46, 12:53, 13:00, 13:08 — and the timer pushed it forward again within minutes each time.

**One unexplained saved point** sits on `origin/sun/shadows-c`: `51b98a7` "bewaker: 1 bestand in tools", 1 August 23:25, which deletes `tools/board.sh`. Its message shape matches the naming used by the automation in the flex-lab repository, but no `bewaker` script exists anywhere reachable — zero hits across all eight remote branches and across `C:\dev`. It was made on the desktop, which cannot be inspected from the laptop. Unresolved.

## What breaks when a program shares a working folder with a session

Each row happened here.

| Failure | Evidence |
|---|---|
| Push race, reset war | four resets of `main` in 22 minutes, 27 July, timer re-pushing each time |
| `pull --rebase` on a permanently dirty folder | the two board notes are always modified, so a plain pull aborts with "you have unstaged changes" |
| One session's staged work riding along in another's commit | a bare `git commit` took the whole index and briefly deleted a component off `main` (`85968ea`, restored in `10655d5`) |
| A commit loop feeding itself | the heartbeat commit moved `main`, the next tick read that as news, one commit per tick forever, until the detector was taught to ignore its own prefix |
| Conflicts inside machine-written blocks | two conflicts during the wave-2 run, both inside the heartbeat markers |
| Check machines burnt | 239 check runs, 572 jobs, 2,071 billable minutes over two days against a free allowance of 2,000; **1,067 of those minutes were note-only uploads** |
| The watcher dying without anyone noticing | its own honest limit: a stamp older than 15 minutes means the watcher is off, not that work stopped |
| Orphaned folders and branches | 4 extra working folders and 3 branches GitHub never had, one of them 371 saved points deep |

## The eight rules this evidence supports

1. **A self-committing program runs in its own working folder or its own copy, never in `C:\dev\lux2` itself.** If it cannot, it must not run. Path discipline alone is not enough: `board.sh` already committed exactly two named files and still caused the reset war, because the collision surface was the branch, not the path.
2. **It owns exactly one branch, `bot/<name>`, and pushes only that.** Never `main`, never a branch a person or a session is on. Its work reaches `main` the way everyone else's does.
3. **Every automatic commit names its own paths and identifies itself**: `git commit -m "<reserved prefix>: …" -- <explicit paths>`, with `[skip ci]` when only notes are involved. Never `git add`, never `-A`, never `stash`, never `rebase` on a shared folder.
4. **Its change detector must ignore its own prefix**, or it feeds itself. Measured, and fixed once already.
5. **`pull --rebase --autostash`, a bounded number of retries, then give up loudly.** Force-pushing forbidden.
6. **A liveness stamp is part of what it delivers**, and the note it writes says what a stale stamp means. "The program is dead" must never look like "no work happened".
7. **One documented switch to stop it, next to the switch that starts it**, runnable from Auke's Run button, which is PowerShell.
8. **Three things are broken here and the new setup should fix them**: `core.hooksPath` is unset in every scope, so `.githooks\pre-push` and `.githooks\post-commit` have never run on this machine despite [[Workflow]] claiming otherwise; `.githooks/pre-push` is not on `main` at all, so a fresh copy has no push guard; and `tools/board.sh` plus its permission entry are alive on `main`, with the permission entry also still on our branch, pointing at a file we deleted.

---

*Related: [[Auke's board]] card A-58 · [[How to Git]] · [[GitHub workflow - for Monday discussion]] · [[Index - how we work]]*
