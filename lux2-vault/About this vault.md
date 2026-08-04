# About this vault (for the team)

This folder is an **Obsidian vault**: plain markdown files that link to each other. Open it in [Obsidian](https://obsidian.md) as a folder-vault at `lux2-vault\`, or just read the files on GitHub — they are ordinary markdown and readable without any tooling.

**If you write code, `About the code/` is the only folder you need.** `Working now/` and `Archive/` are the project talking to itself; `Personal (Auke)/` binds nobody. Nothing in this vault is a rule for you — the team's rules live in GitHub issues and in the code.

## What's where

| Folder | What it is | Its index |
|---|---|---|
| `About the code/` | How the app is built, what talks to what, what the API sends, what is still missing from it — the coder-facing half | [[Index - the code notes]] |
| `Working now/` | The live boards, the open plans and the worksheets: what is being worked on this week | [[Index - working now]] |
| `How we work/` | The working agreement, the decisions behind it, the lessons and the research; its `Dossiers/` subfolder holds the two reference notes an AI session opens on demand | [[Index - how we work]] |
| `Personal (Auke)/` | Auke's own planning space — see below | [[Auke's board]] |
| `Archive/` | Finished plans, delivered reports, session records. Nobody has to read it | [[Index - the archive]] |

In the root: [[Start here]] (where the work stands right now), [[Workflow]] (the working agreement) and this note. Which area a new note belongs in: [[Where a new note goes]]. If you knew an earlier layout and a path has moved: [[Vault reorganisation — what changed and why]].

## Why it exists

Auke uses Claude intensively on this project. Claude produces a lot of markdown — plans, analyses, status reports, logs. Without a fixed home those files end up scattered through the repo root and you can lose track of them. This vault is the fixed home: **everything Claude writes that is worth keeping lands here, connected and findable.** Naud uses a similar setup (but using .html files), so it's not a one-person habit.

It is also how Auke steers Claude. Every session starts by reading three notes — [[Auke's board]], [[Task board]] and [[Decision archive]]. What an AI session is told before it opens anything is `CLAUDE.md` in the repo root: one page of rules that are specific to LUX2, which names [[Workflow]] and a few other notes as the places to look things up rather than loading them.

[[Decision archive]] is the record of what was chosen and why; **nothing still open lives there.** Anything actually waiting on a person sits on [[Auke's board]].

## How it relates to GitHub issues

**GitHub issues are the team's system of record.** Anything that matters to the team graduates from this vault into an issue or into project output (code, docs); the vault note then links to it. The vault is the workbench, not the archive of team decisions.

## The personal area

`Personal (Auke)\` is Auke's own planning space for structuring his work on this project with Claude. It lives in the repo only so it syncs between his machines — **nothing in it is team process, nothing in it binds anyone**, and anything in it that becomes team-relevant will surface as a GitHub issue. Feel free to ignore that folder entirely.

## If you don't like it

This vault is an experiment Auke finds valuable for keeping track of Claude and structuring their interactions. If it's in the way, say so — it can be moved out of the repo or removed; nothing in the codebase depends on it. The only hooks into the repo are this folder, the four-line `CLAUDE.md` in the root, and three `.gitignore` lines.
