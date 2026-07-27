# Reference — the scripts in this repo

*Every script we wrote, what it is for in its own words, and whether anything still runs it. Paths are relative to the repo root `C:\dev\lux2\`. Line counts measured on `main` at `e73082d`.*

## The short answer

**25 scripts are ours**, 5.651 lines together, and they live in exactly three places: `tools\` (22), the repo root (2), and `.githooks\` (1).

**One of them is a `.bat` we wrote** — `start-lux.bat`, the double-click start — plus one `.cmd`, `tools\git-state.cmd`, a five-line double-click wrapper. Every other `.bat` and `.cmd` under this folder tree came with a tool we did not write; see *Not ours* at the bottom.

| Group | How many | What runs them |
|---|---|---|
| Start the app | 2 | a person, by hand or double-click |
| Guard a commit or a pull request | 4 | git itself (one hook) and the session, before pushing |
| Housekeeping and status | 4 | Auke, when he wants; one fires on every chat prompt |
| The interface word list | 5 | GitHub's checks, on every push and pull request |
| The interface corner shape | 1 | a session, after interface work (not in the checks) |
| The Java formatter chain | 4 | GitHub's checks, on every change under `backend\` or `tools\` |
| Measuring instruments | 4 | nothing — they produced a published number and are kept re-runnable |
| Leftover | 1 | nothing, and it is the only script without a header comment |

**Every script except one opens with a header comment that says why it exists, who runs it and how.** That is the house convention, and the entries below are those headers, condensed. The exception is `tools\deadcode_scan.py` — see *The one leftover*.

---

## Start the app

**`start-lux.bat`** — 34 lines · a person, by double-click or from a terminal.
> "LUX energy twin — one-command start (issue #6). Double-click this file, or run it from a terminal. It starts the Java engine and the web UI, each in its own window, and opens your browser as soon as both of them really answer. All the actual work lives in `start-lux.ps1`, next to this file. This wrapper only picks a PowerShell, passes your options through, and keeps the window open if something goes wrong — so you can read the message."

**`start-lux.ps1`** — 461 lines · called by the `.bat`; run directly only to pass options.
The script behind the button. It checks the prerequisites (Java, Node, npm, the project files, the two ports), **always compiles the backend first and stops on a compile error instead of running old classes** — its header names that as the one failure mode that silently lies to you — then starts the engine and the web UI each in its own window, waits until both really answer, opens the browser, and stops both cleanly on Ctrl-C. Options: `-NoBrowser`, `-BackendPort`, `-FrontendPort`, `-Stop`.

## Guard a commit or a pull request

These four exist because of one incident: the single pull request that was handed to a teammate went out red, while the session's own check was green — it had been run against the open files on the desk, and the commit that was pushed was missing one of them. The rule that follows is *gate the commit, not the desk*. Reasoning and costs: [[Proposal - gate the commit, not the desk]].

**`.githooks\post-commit`** — 55 lines · git runs it automatically after every commit (one-time setup per clone: `git config core.hooksPath .githooks`).
> "Leftover-source warning. Fires after a commit that contains source files, when OTHER source files of the same kind are still sitting modified or staged. […] ADVISORY ONLY. git ignores the exit status of post-commit, so this cannot block, fail or slow a commit (measured: ~0.1 s). It prints; you decide. A leftover file is often correct (work in progress for the next commit) — the point is that you saw it."

**`tools\gate-commit.sh`** — 37 lines · a session runs it before opening a pull request.
> "Compiles the tree AS COMMITTED, in a throwaway worktree, so a file that was edited but never staged cannot make the check pass. […] Cheap on purpose: compile only, no tests, no anchors — the anchors are the merge gate and cost ~61 s plus 6 GB of heap."

**`tools\gate-chain.sh`** — 45 lines · a session, for pull requests meant to be read commit by commit.
> "Gate every commit in a chain, for pull requests whose commit-by-commit story IS the deliverable. Replays the chain in a throwaway detached worktree and compiles after each commit, so an intermediate step that does not build is caught before a human reads it one commit at a time. The branch itself is never moved."

**`tools\wait-for-ci.sh`** — 49 lines · a session, on any pull request a teammate will read.
> "'done' means green on the commit that was actually pushed. Waits for GitHub's checks on the pull request's head commit and prints the verdict per job together with the sha it ran on — so the sentence you write afterwards ('12/12 green') names a commit and can be audited."

## Housekeeping and status

**`tools\sweep.sh`** — 62 lines · Auke runs it at the end of a working day.
> "End-of-day janitor for this repo. […] 1. kills every vite dev server on this machine — wrappers included, they hold folder locks; 2. removes folders under `.claude\worktrees\` that git no longer lists as worktrees; 3. deletes local branches that are fully merged into main (safe delete only); 4. prunes stale remote refs and worktree records. It NEVER force-deletes a branch."

**`tools\gitstate.ps1`** — 144 lines · Auke, whenever he wants.
> "A plain-language snapshot of this repository's git state. […] It asks git and gh directly and prints the answer, then writes the same report to `lux-vault\git-state.md` so you can open it in Obsidian. It is READ-ONLY: it changes nothing, commits nothing, deletes nothing. […] It does not need Claude, and Claude never runs it."

**`tools\git-state.cmd`** — 5 lines · double-click.
> "Double-click me (or run me) to see the plain-language git state. Read-only, no Claude." It only calls `gitstate.ps1` and pauses so the window stays open.

**`tools\push-nudge.ps1`** — 45 lines · fires automatically on every chat prompt (registered in Claude's *user-level* settings, not in this repo's).
> "The push reminder. It looks at how many local commits are NOT yet on GitHub and how old the oldest one is. It prints NOTHING until that oldest unpushed commit is more than 2 hours old; past that, it prints one line reminding the session to run the joint push ritual with Auke. […] SCOPE. Silent in every repo except Zenmo/lux2 (checks the origin URL), so it can live in the global user settings without firing anywhere else."

## The interface word list (`tools\i18n\`)

All five are plain `node` — no TypeScript toolchain, no `npm install` — so each runs in about a tenth of a second and GitHub can afford to run them on every push. Four of them are the `ui-strings` check; the fifth is the shared library the other four import.

**`tools\i18n\labels-lib.mjs`** — 297 lines · library, never run on its own.
> "Shared library for the UI-string loop. One master, two generated mirrors: `frontend\src\lib\i18n\labels.ts` THE MASTER, `…\TRANSLATIONS.md` generated mirror for the team, and `lux-vault\Plans\Worksheet - UI terms NL-EN.md`, Auke's editing surface. The master is parsed line by line on purpose: no TypeScript toolchain, no `npm install`, so the generator and every check run on a bare `node` in CI in well under a second."

**`tools\i18n\generate-i18n-docs.mjs`** — 139 lines · GitHub's checks, and by hand after editing the word list.
> "Regenerate both mirrors of the UI-string table from the master. […] Deterministic: same `labels.ts` in, same bytes out. That is what lets CI regenerate and fail on `git diff --exit-code`." The Obsidian worksheet's prose above the table is copied through byte for byte; the generator never touches it.

**`tools\i18n\import-worksheet.mjs`** — 196 lines · by hand ("ingest the term sheet"); GitHub runs it as a dry run that writes nothing.
> "The validating importer: Obsidian worksheet → `labels.ts`. This is the only sanctioned way an Obsidian edit reaches the running app. It refuses the whole import when any row fails a REFUSAL check — never a half-applied sheet." The refusal list is Weblate's (placeholder parity, edge spaces, line breaks, ellipsis, double spaces) plus one of ours.

**`tools\i18n\freeze-nl.mjs`** — 94 lines · GitHub's checks.
> "The frozen-Dutch guard. […] It stores one sha256 per row plus one digest over the whole column in `tools\i18n\nl-freeze.json`, and CI fails if a single Dutch character moved. The escape hatch is deliberate and loud: a Dutch change needs `--write`, which is a separate, reviewable commit that says in its message which rows were re-frozen and who approved it."

**`tools\i18n\check-key-parity.mjs`** — 132 lines · GitHub's checks.
> "Key parity between the UI-string table and the code that reads it. Two directions, both red: MISSING — a key handed to `t(…)` that `labels.ts` does not have, so the UI would render `undefined`. ORPHAN — a key in `labels.ts` that appears nowhere in the source, a dead row that still costs Auke a line to review." The known orphans are frozen with a reason each in `tools\i18n\known-orphans.json`, so one more turns the check red.

## The interface corner shape

**`tools\corner-audit.mjs`** — 162 lines · run by hand after interface work; deliberately **not** wired into GitHub's checks.
> "Guards the house corner shape. […] WHY A TOOL AND NOT JUST CARE. A 4-value custom property is only legal as the whole value of a `border-radius:` shorthand. Nest it inside another shorthand and it expands to TEN values, so the browser drops the entire declaration and the element goes square on all four corners. That failure is invisible in code review, invisible to svelte-check and invisible to `vite build`; it only shows on screen."

Run it with `node tools/corner-audit.mjs`. Exceptions are marked at each site in the source with a `corner-audit: exempt — <reason>` comment. Background: [[POC - corner shapes]].

## The Java formatter chain

Four scripts, one job: prove that a formatting pass over the ported Java changed **layout only** and never a number. GitHub's checks re-run the whole chain on every change under `backend\` or `tools\` and fail if re-running it produces different bytes, so the formatting cannot silently drift.

**`tools\format_pipeline.py`** — 255 lines · GitHub's checks; by hand when re-formatting.
> "The Track C formatter pipeline — the whole of it, so it reruns mechanically. Two stages: stage 1 google-java-format only — an AST-preserving pretty-printer: it parses with javac's own parser and re-prints, so it cannot move a declaration or alter a token. Stage 2 `reorder_members.py` plus a second pass to renormalise the whitespace the move disturbed. Both stages snapshot the files before touching them and run `order_check.py` afterwards, so the proof travels with the change instead of being re-derived later."

The formatter jar is pinned by sha256 and **not committed** (3,6 MB); it is downloaded into the ignored `tools\.cache\` on first use and verified.

**`tools\reorder_members.py`** — 598 lines · called by the pipeline's stage 2.
> "Template-driven member reordering. Implements EXACTLY section 3 of the readable-Java template and nothing else. Every rule it does not implement, it refuses to guess at." Fields may be partitioned but never sorted, because initializers run in the order they are written and reordering them would change what the program computes.

**`tools\order_check.py`** — 913 lines, the largest script in the repo · called after every formatter stage, and by GitHub's checks.
> "Proves that a formatting pass changed LAYOUT ONLY, and that the frozen physics floor did not move. Why this exists: the anchors compare four totals bit-for-bit and are the merge gate for anything that runs. They are blind to code that the two demo datasets never execute […] so reordering that enum in either direction leaves every anchor green. A static check is the only instrument that sees it."

**`tools\list_targets.py`** — 211 lines · run when the set of files to format changes; it writes the `tools\format-targets*.txt` lists.
> "Derive the Track C formatter target list instead of typing it." In scope: a backend `.java` file that has a twin in the AnyLogic export, i.e. one that was mechanically generated. Out: the agent classes, the frozen option lists, port scaffolding, stubs and tests. Five agent classes get formatting but **no** reordering, because they hand their own declared member order to Java reflection and that order is output, not layout.

## Measuring instruments

These four answered a question with a number that is quoted in a plan or a log note. They are on nobody's path and nothing breaks if they are never run again; they are kept so the number can be **re-derived instead of retyped**. Deleting them would not break a build — it would only make the published numbers unverifiable.

**`tools\comment_verifier.py`** — 429 lines · also imported as the referee by `compiler_census.py`.
> "Proves that an edit changed ONLY comments, and that a file still carries the code of its AnyLogic-era original. Strips comments from both, tokenizes, and requires the token streams to be identical. Total: no whitelist, no declared rules." Its second mode adds two relaxations that are *declared, not silent*, for comparing against the AnyLogic export.

**`tools\comment_census.py`** — 501 lines.
> "Measures how much of the AnyLogic-era commentary survived the port, per file. The comment verifier answers 'did the CODE survive?'. This tool answers the complementary question: 'did the COMMENTS survive, and where did they not?'. It is a measuring instrument only — it never writes a Java file."

**`tools\compiler_census.py`** — 260 lines.
> "Does Erik's `anylogic-compiler` emit the same Java as our port? Erik's tool drives AnyLogic's own code generator; the port took a different route entirely. This script compares the two routes file by file, with `comment_verifier.py` as the referee, so the claim 'different route, same Java' is a measurement instead of an impression."

**`tools\overlong_census.py`** — 488 lines.
> "Classify every line over the 100-column limit in the formatter-treated set. The question it answers is not 'how few over-long lines can we get to' but 'why is each one still there'." It measures the **committed** blob rather than the file on disk on purpose: this machine checks out Windows line endings, which would make every line count one column too long.

## The one leftover

**`tools\deadcode_scan.py`** — 39 lines · nothing runs it, and it is the only script in the repo **without a header comment**.

What it does, read off the code: it walks the backend Java, counts every private member declared, and calls one "possibly unused" when its name appears only once in the file. That heuristic is wrong in a knowable way — a proper census found 4 genuinely unused private members where this script reported 31, an eightfold over-count — and the number it produced has been superseded and corrected in the notes. It is a two-minute throwaway that was committed with the evidence of the day and never removed.

It is the only script here that fails Erik's question in both halves: nothing needs it, and it does not say what it is for. Card **A-43** on [[Auke's board]] asks whether to delete it.

## Not ours

- **`backend\gradlew` and `backend\gradlew.bat`** — Gradle's own wrapper, generated by Gradle and committed with the initial Gradle project on 23 July. Every Gradle project has these two; they are how `./gradlew` works without Gradle being installed.
- **64 `.cmd` files under `backend\build\js\node_modules\.bin\`** — npm's own launcher shims (mocha, webpack, tsc and friends). They sit in a **build output** folder, are covered by `.gitignore`, and are not in the repository. They appear if you look at the folder on disk after a build; deleting `backend\build\` removes them all and the next build recreates them.
- **`frontend\package.json`** holds four npm one-liners rather than script files: `dev`, `build`, `preview`, `check`.

## The one that is on its way out: `tools\board.sh`

A sixth housekeeping script existed: `tools\board.sh`, a timer that committed and pushed to `main` on a clock. Its exact state, checked commit by commit:

- **It is not on `main`, and never has been.** No commit on `origin/main` ever touched it. It was written in this machine's own line of work — the line Erik later pushed to GitHub under the name `ui-remake`.
- **It is not in this working copy.** A local commit deleted it; zero copies on disk, worktrees included.
- **It is still on `origin/ui-remake`, the branch of [pull request #65](https://github.com/Zenmo/lux2/pull/65).** That branch adds the file relative to the point where it split off from `main`, so **merging #65 as it stands would put the timer script onto `main`.** Tracked in [[How to Git]].
- **`.claude\settings.json` still lists a permission for it.** Harmless — a permission for a file that is not there — but Claude cannot remove it: that same file forbids Claude from editing itself, on purpose. A human edit clears it.

A few older vault notes still describe it as running. Those are the notes' bookkeeping, not the repo's state; the four lines above are the state.

## How to keep this note true

Adding a script means adding its header comment and a paragraph here. The list itself is one command:

```bash
git ls-files | grep -Ei '\.(sh|bat|cmd|ps1|py|mjs)$'
```
