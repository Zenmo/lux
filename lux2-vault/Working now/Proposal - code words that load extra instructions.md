# Proposal - code words that load extra instructions

*A word Auke types that makes a session go and read a particular note before it does anything. The mechanism already exists and is called a skill; the only real question is where the file lives.*

## Where the skills are today

Three places, and none of them is this vault.

| Where | What is in it |
|---|---|
| **This project** — `C:\dev\lux2\.claude\` | **No skills at all.** The folder holds `launch.json`, `settings.json`, `settings.local.json` and the worktrees folder. There is no `skills\` folder. |
| **Auke's own** — `C:\Users\auke\.claude\skills\` | **One:** `handoff`. It works in every project on this machine. |
| **The program and an installed bundle** | Everything else in the `/` list: the ones Claude Code ships with (`/review`, `/simplify`, `/run`, …) and a bundle named `anthropic-skills`, which is where the two book skills (`p2p-voice`, `p2p-stage4-tags`) come from. Searched this disk: those two have no files on it, so they are held on the account side and cannot be edited from the vault. |

## What a skill actually is

A folder with one `SKILL.md` in it. The top of that file carries a name and a one-line description. **Only the name and the description are loaded into every session; the body is read only when the skill fires** — either because Auke typed `/name`, or because the description matched what was going on.

That is precisely the thing being asked for: a word that makes a session read a markdown file with more instructions in it. So nothing needs inventing. The question is only which of four shapes to use, and each one puts the text in a different place.

## The four shapes

**A — a table in `CLAUDE.md`, the note itself in the vault.** One row per code word: the word, and the note to read. `CLAUDE.md` in the repo root is the one file every session reads before anything else, so the table arrives for free; the note behind a word is read only when the word is typed. (Until 4 August 2026 this shape pointed at [[Workflow]], which was loaded whole into every session; it is now read on demand like any other note.)

- Text lives: entirely in `lux2-vault\`. Obsidian sees all of it, links and all.
- Reaches Erik and Ate: yes, it is committed with the repo.
- Cost: minutes to set up, and about one line of always-loaded text per code word.
- Does not give: tab-completion after `/`, and no firing unless Auke types the word.

**B — a four-line stub outside, the content in the vault.** `C:\dev\lux2\.claude\skills\` + a folder named after the word + a `SKILL.md` holding only a name, a description and the sentence *read this vault note and follow it*. Everything worth reading stays a normal note in `How we work\`.

- Text lives: in the vault, apart from a stub of four lines that never changes again.
- Reaches Erik and Ate: yes, it is committed with the repo.
- Cost: a few minutes per word. A newly added skill probably needs a fresh session before it shows up — *unverified*.
- Does give: `/word` with tab-completion, and it can fire on its own when the description matches.

**C — a folder-alias (a Windows junction) from `.claude\skills` into the vault**, so the real files sit in the vault and the program reads them through the link.

- **Measured today** in a scratch folder: `mklink /J` created the link without administrator rights and a file was read straight through it, exit code 0. So the trick works.
- But **git does not store a junction.** Erik's clone, Ate's clone, every worktree and the CI machine would each have no skills at all until someone made the link by hand — and would say nothing about it.
- On top of that, every skill needs its own folder named exactly after the skill, which is a folder-per-note shape this vault does not use anywhere else. Whether Obsidian's file-watcher keeps up across a junction is *unverified*.
- Verdict: the one that looks cleanest is the one that breaks silently on someone else's machine.

**D — the personal skills folder**, `C:\Users\auke\.claude\skills\`. The only place that works in every project on this machine, and by construction outside every vault. This is where `handoff` sits.

## Project-specific or general

- **Project-specific** is easy: A or B. Both land inside the repo, both are visible in Obsidian, both travel to the team.
- **General — the same word working in the book repo too — has no vault-native answer.** The nearest thing: keep the text as a note in *this* vault and let the other repo's own `CLAUDE.md` load it by full path, `C:\dev\lux2\lux2-vault\How we work\…`. That works, at the price of the book repo depending on the lux2 folder being present. The alternative is D, a file outside every vault.

## What I would do

**A first, and B only where a word earns it.** The table in [[Workflow]] puts everything in the vault, costs nothing to build, and can be rewritten in Obsidian without touching any of the repo's machinery. Promote a single word to a real skill when it turns out to want tab-completion, or has to fire without being asked for.

Being straight about the size of the difference: both shapes end up as text a session has to follow, so neither is more binding than the other. What genuinely differs is tab-completion (B wins) and living entirely in the vault (A wins). That is a smaller gap than the amount of machinery between them suggests.

**One thing to watch.** A code word that quietly does not fire is worse than no code word, because it looks like a mechanism while being nothing. The table is the honest shape here: the word and the note it points at are both readable in Obsidian, so when a session ignores one, that is visible rather than mysterious.

Related: [[Workflow]] · [[Where a new note goes]] · [[How we build software here]]
