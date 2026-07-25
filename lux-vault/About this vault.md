# About this vault (for the team)

This folder is an **Obsidian vault**: plain markdown files that link to each other. Open it in [Obsidian](https://obsidian.md) as a folder-vault at `lux-vault\`, or just read the files on GitHub — they are ordinary markdown and readable without any tooling.

## Why it exists

Auke uses Claude (an AI coding agent) intensively on this project. Claude produces a lot of markdown — plans, analyses, status reports, logs. Without a fixed home those files end up scattered through the repo root (the predecessor repo `lux-refactor` collected seven loose `*_PROMPT.md`/`*_RESULTS.md` files before they were swept into `docs\`). This vault is the fixed home: **everything Claude writes that is worth keeping lands here, connected and findable.** Naud uses a similar setup with Claude projects, so it's not a one-person habit.

It is also how Auke steers Claude: [[Task board]] and [[Choices and questions]] are read by Claude at the start of every session, and [[Workflow]] is the working agreement that gets loaded automatically via `CLAUDE.md`.

## What's where

| Note | What it is |
|---|---|
| [[Start here]] | Cockpit: where the work stands right now |
| [[Repo map]] | The code tree, measured and described |
| [[Plans]] + `Plans\` | All plans, one note each, with status |
| [[Delivered]] | What exists and where; which version is "the good one" |
| [[Log]] | What happened when, and how it was checked |
| [[Task board]] / [[Choices and questions]] | Claude-side work tracking and open decisions |
| `Personal (Auke)\` | **Auke's personal planning area** — see below |

## How it relates to GitHub issues

**GitHub issues are the team's system of record.** Anything that matters to the team graduates from this vault into an issue or into project output (code, docs); the vault note then links to it. The vault is the workbench, not the archive of team decisions.

## The personal area

`Personal (Auke)\` is Auke's own planning space for structuring his work on this project with Claude. It lives in the repo only so it syncs between his machines — **nothing in it is team process, nothing in it binds anyone**, and anything in it that becomes team-relevant will surface as a GitHub issue. Feel free to ignore that folder entirely.

## If you don't like it

This vault is an experiment Auke finds valuable for keeping track of Claude and structuring their interactions. If it's in the way, say so — it can be moved out of the repo or removed; nothing in the codebase depends on it. The only hooks into the repo are this folder, the four-line `CLAUDE.md` in the root, and three `.gitignore` lines.
