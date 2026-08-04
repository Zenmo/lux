# Workflow — chat steers, the vault shows

The chat is for talking; Auke reads back here, in Obsidian. Anything that has to stay findable lives in this vault (the `lux2-vault\` folder in the repo). So a chat reply is one line — "it's here", with a link — and nothing more; the chat may be forgotten afterwards.

*This note is the vault half of the working agreement: the places, the names and the rhythm that are true of **this project**. The rules a session must have in mind before it opens anything are in `C:\dev\lux2\CLAUDE.md`, which is short on purpose and points back here. Everything that is true of every project Auke runs — tone, decision questions, measuring, git doctrine, how a note is written — is no longer repeated here; it is loaded from his own instruction layers outside this repo (`C:\spock` for him, `C:\lore` for Zenmo).*

**Language: English.** This project is English throughout — notes, commit messages, plans, chat. When Auke slips into Dutch, answer in English anyway; don't switch the project over.

## The fixed places

| Note                 | Answers                                                                        |
| -------------------- | ------------------------------------------------------------------------------ |
| [[Start here]]       | Where does the *project* stand now? (project cockpit, always current)          |
| [[Auke's board]]     | **The only cockpit for what Auke has to do** (kanban, in `Personal (Auke)\`)   |
| [[Task board]]       | What still needs doing, what's in progress, what's done? (Claude/project work) |
| [[Plans]]            | Which plans exist, and what is their status? (one note per plan in `Working now\Plans\`) |
| [[Delivered]]        | Which output exists and where (full path)? Which version is "the good one"?    |
| [[Log]]              | What happened when, and how was it checked?                                    |
| [[Repo map]]         | What lives where in the code, and what talks to what?                          |
| [[Decision archive]] | Decision archive — nothing open for Auke lives there.                          |

**These eight names are fixed forever** — they keep those exact names whichever folder they sit in. Answering a choice happens on the active worksheet the board card links to (type after **Answer:**) or just in the chat.

## Where things live

Five areas, and a note sits in exactly one of them. Which one a new note goes in, case by case: [[Where a new note goes]].

- **`About the code\`** — how LUX2 itself works, for whoever touches the code: the repo map, the API contract, the engine, the original AnyLogic app.
- **`Working now\`** — what is live: the boards, the open plans (in `Working now\Plans\`), the worksheets being filled in.
- **`How we work\`** — orientation, the rules, and the research and lessons behind them. Its `Dossiers\` subfolder holds the two reference files `CLAUDE.md` names: the closed decisions and the team.
- **`Personal (Auke)\`** — Auke's own space; binds nobody.
- **`Archive\`** — finished; nothing is deleted, and nobody has to read it.

The root holds only [[Start here]], this note and [[About this vault]].

**A note cools by being moved to `Archive\`, never by being renamed or retitled** — the title and every link to it stay exactly as they were.

## Auke's board is the only cockpit for Auke

**Everything Auke has to do — decide, answer, veto, perform — lives as a card on [[Auke's board]] and nowhere else.** No other note carries "waiting on Auke" / "what's waiting on you" prose; at most a one-line pointer to the board. Worksheets ([[Decision archive]], review checklists) keep their content and Answer-fields, but only the board *tracks* them. When a session creates something Auke must act on: one card on the board (with a link to the worksheet) + one sentence in chat — nothing else.

**Card IDs:** every card starts with a stable ID (`A-01 ·`, `A-02 ·`, …; next free number, never reused, kept when a card moves or is reworded). Chat and notes refer to cards **by ID plus the exact title words** — never by paraphrase, so Auke can grep them.

## What every Claude session does

1. **At the start of a turn**: read [[Auke's board]], [[Task board]] and [[Decision archive]]; process moved cards and typed-in answers first.
2. **Job picked up** → card to *In progress*.
3. **A unit of work done** (the same moment as the commit): move the card, refresh [[Start here]], add the output to [[Delivered]], three to five lines in [[Log]] — what, how checked, with which measured values.
4. **A question or choice for Auke** → a card on [[Auke's board]] (linking the worksheet) plus one sentence in the chat.
5. **Analyses, proposals, designs and reports** become a note in the vault (attachments such as images and screenshots go to `assets`, kept out of git); the chat gets one line: what it is and the link — never repeat the content.
6. **A plan** is a note in `Working now\Plans\` plus a row in [[Plans]] — never a loose `*_PROMPT.md` or `*_RESULTS.md` in the repo root. That is what the predecessor repo drowned in.
7. Vault changes ride along in the commit of the work they belong to, and stay separable from code commits: this repo is shared with Erik and Ate, so vault-only commits carry `docs(vault):`.

## The vault is the team's documentation home

Everything Claude produces in markdown that is worth keeping lands in this vault — that is where the team can find it (see [[About this vault]], written for them). **GitHub issues are the team's system of record**: anything that matters to the team graduates from the vault to an issue or to project output, and the vault note links to it.

**Name a note with the folder it sits in, every time.** Whenever a vault note is mentioned in the chat, write the path inside the vault in front of it — `Working now\ → [[Some note]]`, `About the code\ → [[Another note]]`. Without it, finding the note means widening the preview or a full-text search. Inside the vault, links stay bare `[[Name]]` as Obsidian expects; this is a chat rule.

**Never write a bare placeholder between angle brackets in vault prose.** Obsidian reads it as an unclosed HTML tag and renders the rest of the file as raw text; put templates and arguments in backticks or a fenced code block.

## Personal area

`Personal (Auke)\` is Auke's own planning space, committed only so it syncs between his machines. It is clearly demarcated as personal: not team process, binds nobody, and its team-relevant items graduate to GitHub issues. Claude maintains **[[Auke's board]]** in it (the kanban that is his only cockpit — see above) but treats its content as Auke's voice, not the team's. Everything in the vault is readable by the whole team — nothing confidential goes in it, personal area included; truly private notes belong outside this repo.

## Where the rest went

These rules were in this note until 4 August 2026 and still hold — they moved to where they belong, so they apply in every project instead of only this one, and so this note stays about LUX2:

- **Git**: branching, pull requests, squashing, the commit template and the check before a pull request → [[How to Git]] plus `C:\lore\kennis\git-bij-zenmo.md`.
- **The commit gates** (`gate-commit.sh`, `gate-chain.sh`, `wait-for-ci.sh`): the reasoning stays in [[Proposal — gate the commit, not the desk]]; which one to run when is in `C:\dev\lux2\CLAUDE.md`.
- **Tone, decision questions, "a proposal is not permission", "pvn", sign-off sentences, time notation (AT / HT / lead time), numbers-first reporting, notes carrying state instead of process** → Auke's own instruction layers on his machine, `C:\spock` and `C:\lore`. Nothing was dropped; it is simply no longer repeated per project.
