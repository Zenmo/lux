*A note about a tool that runs only on Auke's machine. It is not in this repo and nobody has to install anything. Index: [[Index - how we work]].*

# Local automation — git-bewaker

Since 1 August 2026 a small program on Auke's machine watches the git state of this repo and of the worktrees under `.claude\worktrees\`. It lives in `C:\dev\git-bewaker`, **outside every repository**, so it can never end up in a commit and never reaches anyone else. The `.bewaker\` folder you may see mentioned is listed in `.git/info/exclude`, which is per clone and never travels.

## What it does here

| Where | What it does |
|---|---|
| `C:\dev\lux2` (the shared working tree) | **measures only, never commits.** On a shared tree the index can hold another session's staged work — that is what `git commit --only <names>` exists for, and a program cannot make that distinction. It reports the distance to `origin/main` and warns when vault notes and code are staged together. |
| each worktree under `.claude\worktrees\` | commits after the tree goes quiet, brings `origin/ui-remake-part2` in with an explicit merge, pushes the branch, and opens a **draft** pull request. |

## Why you may see draft pull requests appear

A draft pull request is opened automatically when either the working lane reports itself finished, or the branch passes about **1000 changed lines** outside the vault — the guideline from the API design document. It runs `tools/gate-commit.sh` first; red means no pull request.

**A draft requests review from nobody.** It sits there until Auke reads it and marks it ready. So if you see one appear, no action is expected from you until that happens.

The base branch is `ui-remake-part2`, not `main`. Measured on 1 August: the same branch sits 84,819 changed lines ahead of `main` and 0 ahead of `ui-remake-part2`, because the integration branch itself is that far ahead. A pull request against `main` would therefore carry the whole integration branch. Only the integration branch itself goes to `main`, and that stays Auke's decision.

## What it never does

Merge a pull request, push to `main`, force-push a published branch, or use `git pull --rebase --autostash` — that last one is what silently grew [PR #52](https://github.com/Zenmo/lux2/pull/52) from 3 files to 14 on 26 July. It fetches and merges a named ref instead, and after every push it asks GitHub for the actual file list and compares it against what the lane claimed.

## The description you get as a reviewer

Assembled from what the session left behind: what changed and why, size in files and lines, which two or three files carry the decision, what is mechanical, and how it was checked. If a session leaves nothing behind, that description is thin — that is a limitation of the tool, not of the reviewer.

Full documentation: `C:\dev\git-bewaker\README.md`. Design and background: `working-with-llms-vault\wiki\git-buiten-claude.md` in Auke's own knowledge repo.
