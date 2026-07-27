# What the tooling taught us - lessons from the build

*Things the tools did that cost us hours, or that nearly produced a false result — pulled out of the diary so nobody has to re-learn them by re-reading it. Every number and commit below was measured during the build; the full story of each one sits in the entry it came from, in [[Log]] (27 July onward) or in [[Log 2026-07-25 to 26 - the marathon weekend]].*

## Seeing the running app

**A page the browser treats as not visible never renders at all.**
No rendering step means `ResizeObserver` and `requestAnimationFrame` never fire, so anything that reacts to a size or to a frame looks completely dead — here 334 px of overflow with no logo ever dropping out, while the code was correct. `Page.setWebLifecycleState {state:'active'}` over the debug protocol makes the page visible, and only then do the numbers mean anything. The trap fired in the in-app browser pane *and* in plain headless Edge. Measured on `877aec1` / `11ecda9` — [[Log]].

**A pane that never composites reads colour and opacity back stale.**
An inline `opacity: 0.5` reads back as `1`, and a colour mid-transition reads white-on-dark where a clean load gives `#1d1d1b`. Anything about colour, contrast or fading measured in such a pane is worthless — prove it on a clean load, or on paper from the tokens. Measured on `51c6a50` — [[Log]].

**WebGL screenshots freeze in this harness, so pixels get read, not photographed.**
Two ways round it are proven: read the frame straight out of the WebGL buffer with `readPixels` and write it to disk (`95ecb6d`), or read every number out of the running app rather than looking at it (`bfb6a34`, 384 of 384 roofs matched that way). For a whole-app photo pass the way through was headless Playwright driving the installed Chrome, which removes the "the pane must be visible" dependency for good (`3dc797f`, 35 screenshots). [[Log]] and [[Log 2026-07-25 to 26 - the marathon weekend]].

## Git on a desk that several sessions share

**A bare `git commit` takes the whole index — another session's staged work included.**
A vault-only commit (`85968ea`) swept up a second session's staged deletion of a component and put it on `main`, red, because the committed code still imported that file. Restored byte-identical in `10655d5`, gate green in 7 s. Hence the standing rule in [[Workflow]]: always `git commit --only <paths>`, naming the files you wrote yourself. [[Log 2026-07-25 to 26 - the marathon weekend]].

**Removing a worktree can empty the main checkout, and leaves a folder standing.**
One worktree's symlink removal briefly emptied `frontend\node_modules` on the main checkout — about 3 minutes, restored with `npm ci`, svelte-check 163 files / 0 errors afterwards. Separately, `git worktree remove` left a `node_modules` folder behind in each of four directories, which is exactly the debris the sweep exists for. Measured on `eb19726` and during the cleanup in `bb5ab13` — [[Log 2026-07-25 to 26 - the marathon weekend]] and [[Log]].

## Getting the referee to run, and to mean something

**A skip-ci marker on the head commit skips the whole push, not just that commit.**
It happened twice: a 9-commit push landed entirely unchecked, and later a whole interface push went unrefereed and had to be re-run locally on the exact pushed tree (`b781c37`, entry `bb5ab13`). If the head commit carries the marker, nothing in that push is checked. [[Log 2026-07-25 to 26 - the marathon weekend]] and [[Log]].

**An empty commit is not a nudge — it starts zero jobs.**
A commit with no changed files never passes a `paths-ignore` filter, so the nudge `805ca82` started 0 jobs. Adding `workflow_dispatch` to `ci.yml` (`f8df308`) is what made it possible to run the referee on `main` on demand. [[Log 2026-07-25 to 26 - the marathon weekend]].

**A cancelled run on your own merge sha is normal, not a failure.**
The concurrency group cancels it the moment the next merge supersedes it; the superseding run contains your commit and is the one that counts — seen on `0809ed9`, superseded and green. [[Log 2026-07-25 to 26 - the marathon weekend]].

**A gate run against your open files proves nothing about what you pushed.**
`tools/gate-commit.sh` compiles the *committed* tree in a throwaway worktree: 3 s green on `1f8ca9e`, 6 s red on `e1cd085` with the same four errors the referee found. For a chain of commits, `gate-chain.sh` stopped exactly at commit 4 of 7 (`676cc5c`) in 10 s over 9 commits. Reasoning and costs: [[Proposal - gate the commit, not the desk]].

## Checkers that pass things that are broken

**`svelte-check` exits 0 on warnings, even with `--threshold warning`.**
So the CI job parses the machine-output `COMPLETED … N ERRORS … M WARNINGS` line and compares the counts itself, and treats a *missing* `COMPLETED` line as red too — a broken tool must not pass as green. Proved able to fail before it was trusted: a planted type error went red in 28 s (`56586a2`, run 30162168778), reverted in `c58356c`. [[Log 2026-07-25 to 26 - the marathon weekend]].

**Eleven screen files are still plain JavaScript, and the checker does not look inside them.**
A word-list lookup that was never connected broke a whole screen there, and svelte-check, the build and the review all read straight past it. The other ten were scanned for the same mistake: none. Measured on `93fcfe8` — [[Log]].

**A four-value radius token inside a shorthand expands to ten values, and the browser drops the declaration.**
`svelte-check` passes it, `vite build` passes it, review reads past it — it shows up only on screen, as a box with the wrong corners. `tools/corner-audit.mjs` resolves every `border-radius` through the tokens and catches it: 113 declarations / 0 findings when green, and 4 findings with exit 1 on a throwaway file carrying all four fault kinds. Measured on `bb5ab13` — [[Log]].

## The machine, and the instruments

**An anchor run's RAM is the mutex, not its clock.**
An anchor run takes 61 s but is budgeted at 6 GB of heap, and that budget — not the minute — is why at most 2 may run at once (4 with the `--anchors-only` flag). Two later measurements sharpen it: 0.47–2.34 GB peak per model build with three builds in one process, and 0.46/1.89 GB in use — the 6 GB belongs to the parity command-line tool, not to the model. Compile-only gates sidestep the question entirely (`1f8ca9e`). [[Log 2026-07-25 to 26 - the marathon weekend]].

**`npm ci` inside `frontend\` needs `--no-workspaces`.**
The repo-root `package.json` declares an npm workspace pointing at a Gradle build output that is absent from a fresh clone, so a plain `npm ci` dies with `EUSAGE`. With the flag, against the committed `frontend\package-lock.json`, 88 packages install in 5 s. [[Log 2026-07-25 to 26 - the marathon weekend]].

**The shell can change the bytes while it copies a file.**
PowerShell's `>` re-encoded the survey fixture — 3,318,944 bytes with a byte-order mark, against 3,318,939 correct — while the same redirect through Git Bash came out byte-identical (sha256 `c23cfb5c…14165e`). Check a hash, never a file size. Steps: [[Machine 2 setup]]; story: [[Log 2026-07-25 to 26 - the marathon weekend]].

**`winget install` on an already-installed package quietly turns into an upgrade.**
Which is not what anyone wants in the middle of a run. The setup note therefore inventories first — 13 rows covering tools, versions, login, clone and the fixture hash — and installs only the rows that report missing. [[Machine 2 setup]] and [[Log 2026-07-25 to 26 - the marathon weekend]].

**Line endings make a diff lie.**
CRLF against LF made a naive comparison report 269 of 270 files as changed, where the real number was 7. Normalise before counting, or the first number published is noise. [[REMAKE_DELTA - engine]] and [[Log 2026-07-25 to 26 - the marathon weekend]].

**An instrument that has not been normalised is not a measurement.**
`tools\comment_census.py` compares comment texts *including* their markers, so the formatter's space after `//` and its re-wraps register as losses: it prints 575 where the truth is 392 missing and 306 genuinely absent. Measured on `77510dd` — never quote an instrument's number before it has been shown to call a clean case clean. [[Log 2026-07-25 to 26 - the marathon weekend]].
