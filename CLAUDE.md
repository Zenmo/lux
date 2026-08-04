# LUX Energy Twin v2 — the rules of this repo

<!-- PROJ-03 data fence -->
**Data fence.** Only the two demo data sets under `backend\merged\data\` belong in this repo. Real site, customer or grid data stays outside git — its path goes into `.git\info\exclude` before the first commit — and is never pasted into a note, a chat reply or a pull request: ten people have push rights here, and what is committed once stays in the history.

<!-- PROJ-04 one file per kind of truth -->
**One file decides per kind of truth. If another file disagrees with it, that other file is the wrong one.**
- Where the project stands today → `C:\dev\lux2\lux2-vault\Start here.md`
- Anything waiting on Auke → `C:\dev\lux2\lux2-vault\Personal (Auke)\Auke's board.md` (nowhere else, ever)
- What is in flight → `C:\dev\lux2\lux2-vault\Working now\Task board.md`
- What was decided and is closed → `C:\dev\lux2\lux2-vault\How we work\Decision archive.md`
- What happened when, and how it was checked → `C:\dev\lux2\lux2-vault\Working now\Log.md`
- Where the code lives and what talks to what → `C:\dev\lux2\lux2-vault\About the code\Repo map.md`

<!-- session ritual -->
**Every session** starts by reading Auke's board, the Task board and the Decision archive and processing what he moved or typed. A finished unit of work — in the same moment as the commit — moves its card, refreshes `Start here`, adds the output to `Delivered` and writes three to five lines with measured values in `Log`.
Every board card carries a stable ID (`A-01 ·`), never reused, kept when the card moves; refer to a card by its ID plus its exact title words, never by paraphrase.

<!-- PROJ-05 canonical names -->
**Canonical names.** The product is **LUX Energy Twin** (lux.energy); the Java packages and classes keep the older **Zero** name on purpose — do not rename them. **HolonFlex** is the steering mechanism, not the name of the model. Dutch KPI terms (GTO, netbelasting, gelijktijdigheid) are domain terms: never translate those identifiers. A name that is missing goes into this list before it goes into code, folder names or text.

<!-- WERK-10 working language -->
**Working language: English** — chat, notes, plans, commit messages and code comments, also when Auke writes Dutch. Some code comments and a handful of engine-sent labels are still Dutch; that is a known open item, not something to fix unasked.

<!-- WERK-09 the check -->
**The check.** Before opening or updating a pull request, run `bash tools/gate-commit.sh`, which compiles the tree **as committed** in a throwaway worktree (measured: 3 s green, 6 s red), and name the measured outcome plus its commit in your summary. Red → keep committing with a `wip:` subject and open no pull request. Frontend-only work is checked with `npm run build` and svelte-check in `frontend\`.

<!-- untouchable — the rules Erik set, 27 July -->
**Untouchable.** These are not ours to relax:
- Never work on `main` and never push it. `.githooks\pre-push` refuses it, but a hook is a guard rail, not a lock: GitHub cannot enforce branch protection on this plan.
- `main` is reached only by a pull request that a **second person** approves and merges. Merging your own branch into the working branch stays free and unasked; the last hop is not ours.
- One pull request per finished piece of meaning, squashed, title in Erik's `type(scope): description` form, and green on the pushed head (`bash tools/wait-for-ci.sh <pr>`) before a teammate is asked to read it.

<!-- project pitfalls -->
**Pitfalls that already cost us once.**
- Six things may never be claimed about this port — that it is finished, that it is at parity with AnyLogic, that the randomness problem is solved, and three more: check any summary, pull-request body or demo text against `C:\dev\lux2\lux2-vault\How we work\What must never be claimed about this port.md`.
- Parallel sessions share this one working tree, so its index can hold someone else's staged work: stage by name and commit with `git commit --only <the same paths>`. A bare commit once swept in another session's deletion and pushed `main` red.
- Nothing here pushes on a timer, in a loop or unattended; a push is a deliberate act at the end of a unit of work. A heartbeat script once fast-forwarded `main` over a teammate's reset and GitHub auto-closed his pull request as merged.

<!-- PROJ-06 dossier index — read one only when its subject comes up; never copy its content here -->
**Dossiers.** Open at most two per task, and only when the subject actually comes up:
- `C:\dev\lux2\lux2-vault\Workflow.md` — how a session runs here: the board ritual, where a note goes, what belongs in the vault instead of the chat. Keywords: workflow, working agreement, board, kanban, card, note, vault, pvn.
- `C:\dev\lux2\lux2-vault\How we work\How to Git.md` — branches, pull requests, Erik's commit template, the local guard on `main`. Keywords: git, branch, pull request, PR, merge, squash, push, main, hook, rebase.
- `C:\dev\lux2\lux2-vault\About the code\Index - the code notes.md` — the coder-facing half: repo map, the nine API endpoints, the engine, the AnyLogic original, the screens. Keywords: code, backend, frontend, API, endpoint, engine, loader, AnyLogic, screen, chart.
- `C:\dev\lux2\lux2-vault\How we work\Dossiers\Project dossier - closed decisions.md` — what is settled and may not be reopened, and the standing answers that keep coming back. Keywords: decision, closed, parity, L9.2, sign-off, permission, gate, language.
- `C:\dev\lux2\lux2-vault\How we work\Dossiers\Project dossier - the team.md` — Erik, Ate and the three reviewers: who reads what, whose pull request is whose, how issues are used. Keywords: Erik, Ate, Naud, Bas, Peter, team, review, issue, teammate.

<!-- note for human readers of this repo -->
*Auke's machine loads two further instruction layers from outside this repo (his personal one and the Zenmo team one), so everything that is not specific to LUX2 has been removed from this file. It is not missing; it lives there.*
