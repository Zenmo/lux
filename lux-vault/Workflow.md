# Workflow — chat steers, the vault shows

The chat is for talking; Auke reads back here, in Obsidian. Anything that has to stay findable lives in this vault (the `lux-vault\` folder in the repo). So a chat reply is one line — "it's here", with a link — and nothing more; the chat may be forgotten afterwards.

*This note is loaded into every Claude session via `CLAUDE.md`: change it here = change the agreement.*

**Language: English.** This project is English throughout — notes, commit messages, plans, chat. When Auke slips into Dutch, answer in English anyway; don't switch the project over.

## The fixed places

| Note | Answers |
|---|---|
| [[Start here]] | Where do we stand now? (cockpit, always current) |
| [[Task board]] | What still needs doing, what's in progress, what's waiting on Auke, what's done? |
| [[Plans]] | Which plans exist, and what is their status? (one note per plan in `Plans\`) |
| [[Delivered]] | Which output exists and where (full path)? Which version is "the good one"? |
| [[Log]] | What happened when, and how was it checked? |
| [[Repo map]] | What lives where in the code, and what talks to what? |
| [[Choices and questions]] | Everything that needs a decision from Auke. |

Answering a choice may go in the note itself (type after **Answer:**) or just in the chat.

## What every Claude session does

1. **At the start of a turn**: read [[Task board]] and [[Choices and questions]]; process moved cards and typed-in answers first.
2. **Job picked up** → card to *In progress*.
3. **A unit of work done** (the same moment as the commit): move the card, refresh [[Start here]], add the output to [[Delivered]], three to five lines in [[Log]] — what, how checked, with which measured values.
4. **A question or choice for Auke** → a card in *Waiting on Auke* (or a line in [[Choices and questions]]) plus one sentence in the chat.
5. **Analyses, proposals, designs and reports** become a note in the vault (attachments such as images and screenshots go to `assets`, kept out of git); the chat gets one line: what it is and the link — never repeat the content.
6. **A plan** is a note in `Plans\` plus a row in [[Plans]] — never a loose `*_PROMPT.md` or `*_RESULTS.md` in the repo root. That is what the predecessor repo drowned in.
7. Vault changes ride along in the commit of the work they belong to.

## A proposal is not permission

On "come up with a plan", "make a proposal", "give advice", "propose a text" or the like, Claude explicitly does **not** have permission to carry anything out. Then only a proposal note appears in the vault plus a card in *Waiting on Auke* — nothing else changes (no files edited, nothing carried through). Execution only after Auke's explicit go-ahead. When in doubt between an instruction and a question: treat it as a question.

## Committing

Committing is a standing instruction here, not something to ask about. This overrules the general "commit only when the user asks" rule.

- **A commit is the default end of a unit of work.** Finish something, commit it yourself, right away.
- **Surgical: only what you wrote this session, files by name** (`git add path/name`) — never `git add -A`.
- **Only when it is not red.** If the change touches compilable code, build it first; red → don't commit, and say in plain language what is red. Pure docs/notes/config: commit straight away.
- **Message**: numbers-first English that a non-coder can audit.
- This repo is shared (all commits so far are Erik's — see [[Repo map]]), so keep vault commits and code commits separable and obvious.

## Judgement by instruments, not by code

Auke reads instruments, not diffs. Report **numbers first**. "The code looks right" is not a result; a build that passes, a balance that closes, a screenshot of the running app — those are.

**Time notation — always split, three quantities** (carried over from the `lux-refactor` constitution; say the word and it goes):
**AT** (AI Time) = wall-clock of AI build work · **HT** (Human Time) = real human work (direction, review, sign-off) · **lead time** = calendar time driven by the waiting/meeting rhythm, a property of the rhythm and not of the work. Never human-time equivalents for AI work ("this would take a team months"), never one unsplit "X weeks of work".

## Style

Full paths for anything outside `lux-vault\` (Obsidian can't link to it). Simple language, jargon in parentheses. Claim nothing that hasn't been measured — mark anything unverified as unverified.

**In chat, tone**: no opening compliment, no closing question. No sycophancy — be direct. Facts before opinions. Stay objective: don't argue Auke toward one standpoint or another.

## The text of CLAUDE.md

`CLAUDE.md` in the repo root is only the loading hook for this note and sits outside the vault; so here is its full text:

> **Working agreement**
>
> The chat is for talking; the overview lives in Obsidian, in the `lux-vault\` folder of this repo. The agreement itself is a note in the vault, so Auke can read and adjust it there, and is auto-loaded below:
>
> `@lux-vault/Workflow.md`
