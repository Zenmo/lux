# State of play — everything open on LUX2

*Measured 2 August 2026 against `origin/main` = `797ca05` and `origin/ui-remake-part2` = `c795626`. Every number below was taken from git or the GitHub API on that date; anything not measured says so.*

The ordered answer to "what still has to happen". The detail behind the git half is [[The branch and main — why the 208 conflicts are false]]; the team's written rules are [[Zenmo development conventions]]; the naming question is [[A separate name for the agent — the options measured]].

---

## 1 · The seven GitHub issues assigned to Auke

`gh issue list --assignee AukeHoekstra --state open` returns exactly seven.

| # | Title | Who waits | Size |
|---|---|---|---|
| [#70](https://github.com/Zenmo/lux2/issues/70) | Process pull request feedback | Erik | 12 review threads on closed PR #65, all still unresolved |
| [#67](https://github.com/Zenmo/lux2/issues/67) | Development conventions for agent | Erik | text now in hand — see [[Zenmo development conventions]] |
| [#66](https://github.com/Zenmo/lux2/issues/66) | Explain what the scripts are used for | Erik | small |
| [#14](https://github.com/Zenmo/lux2/issues/14) | Creation of current new (anylogic) UI in java script | Naud, Bas, Peter | 51 feedback points, 24 triaged, **27 not** |
| [#5](https://github.com/Zenmo/lux2/issues/5) | Pluggable frontend | Erik | large, and it belongs last |
| [#2](https://github.com/Zenmo/lux2/issues/2) | Design API | Erik | large; Erik has written both the design and the way forward |
| [#1](https://github.com/Zenmo/lux2/issues/1) | Split backend code | Erik | medium, blocked behind Ate's PR #74 |

Issues #8 and #12 were also assigned to Auke; Erik closed both on 29 July ("Continue in #2").

## 2 · The three open pull requests

A **pull request** is a request to fold one line of work into another, with a place for others to comment first.

- **[lux2 #39](https://github.com/Zenmo/lux2/pull/39)** — Auke's own, "Loader split into thematic classes". Erik requested changes on 28 July (the split gives every sub-loader a reference back to the main loader). Auke wrote on 31 July that it will not be honoured for now. **The review request has stood on Ate for 13 days and the PR is still open.** 64 files clash with today's `main`; a rebase would be a rewrite. Recommended: close it with a comment, and let that comment carry the sentence Auke asked to be said out loud — that we broke and then fixed his PR.
- **[lux2 #74](https://github.com/Zenmo/lux2/pull/74)** — Ate's, draft, "Restructuring_lux_folders-+-cleanup". 284 files: 202 renamed, 19 added, 10 removed, 53 modified. Ate says it goes to `main` on Monday. Erik is the requested reviewer and has not looked. Auke is tagged, not requested.
  - **One blocking find.** Its tree holds both `energy/lux/Loader/` (23 files, capital L) and `energy/lux/loader/` (12 files, lowercase l). `git config core.ignorecase` on Auke's machine returns `true`, so on Windows those two fold into one directory: phantom modifications, files deleted on pull, and two Java packages that no longer resolve. The checks are green only because GitHub's machines run Linux, which is case-sensitive. It costs Ate one `git mv` before Monday.
  - **It does not need to wait for us.** Overlap with our branch is exactly two paths: `.gitignore` and `tools/list_targets.py`. Zero overlap with its 202 renames and zero with its 10 deletions, because our branch has changed no file under `backend/merged` since the squash point.
- **[flex-lab #2](https://github.com/Zenmo/flex-lab/pull/2)** — Erik's, "Build and deploy". **Auke is the requested reviewer and has been for 12 days.** He gave conditional approval in a comment on 23 July, which GitHub does not count as a review, so the request is still open. The two code blocks he asked for are still not applied, and two questions of his (disk space for a ~15 GB data volume; test-server specifications and an SSH key) were never answered.

## 3 · People who are owed an answer and have not had one

- **Peter Hogeveen** — 26 feedback points posted 29 July, edited 30 July. **Triaged nowhere, no reply.** The largest single gap. Three of them collide with decisions already taken: his request to move the clock to the top bar contradicts card A-46, closed on Auke's "it's perfect right now"; his request to drop striped building fills contradicts the standing rule [[Colour never carries meaning alone]]; his request for smaller ⓘ buttons contradicts a recorded accessibility defect that says they must get bigger.
- **Naud Loomans** — 5 points on 28 July, 2 built, 3 parked as disputed, no reply on the issue. Nobody has been appointed as the "colour volunteer" he was promised.
- **Bas Dekker** — 4 points, 3 built, never told. His first (scenario names not translated) is blocked on a decision from Auke with no card.
- **Ate** — the #39 apology, and a review request that has stood 13 days on a PR Auke has already withdrawn verbally.
- **Erik** — the answer to his inline question "Why is CI not running for this PR?", a per-thread disposition on the 12 unresolved review threads, and a start date or a hand-back on #1, #2 and #5.
- **The team** — card A-02, that the Obsidian notes exist.

**Two answers Auke has already typed and no session has acted on**: card **A-42** ends with *"Auke: we drop the limit and forget it ever existed"* (option A), and card **A-41** carries a bare *"Delete it!"* between options A and B, which is ambiguous and should be re-asked rather than guessed at.

## 4 · The order

### Before Monday

1. **Bring the branch up to date with `main`** — two commands, detail in [[The branch and main — why the 208 conflicts are false]]. Cheaper today than after PR #74 lands.
2. **Comment on PR #74** — the case collision, and that Ate need not wait for us.
3. **Close PR #39** — one comment, and it clears Ate's queue.
4. **Reply on issue #14** — seven points are built (`7927219`) and the people waiting have never been told.
5. **Settle the agent's name** — see [[A separate name for the agent — the options measured]]. It must be decided before the branch is folded into `main`, or the squash erases it a second time, and before the issue answers above are written.

### Monday

6. The five git questions in [[GitHub workflow - for Monday discussion]]. Erik has since answered one of them by acting: he squash-merged.
7. Hand Erik [[Engine requests — what the screens still need from the API]] and propose fixed server-side codes (`CURRENT_SITUATION`, not `"Huidige situatie"`).
8. Card A-02: tell the team the vault exists.
9. Say out loud that issues #73 (Util folder) and #7 (project template) have had no answer since 31 July, and that PR #74 lands on top of both.

### The week — three lanes that share no files

- **Lane A — issue #2, step one only.** Erik's own way forward: a `:dto` module (Kotlin, both browser and JVM) and an `:api` module, kotlinx-serialization added to the version catalog, and **one** endpoint ported end to end with the old server catching anything the new one does not recognise. Take `GET /datasets`: six lines of handler, no domain logic. Do not put `/results` or `/catalog` in the same pull request — `RapidRunSerializer.java` is 1,467 lines of hand-built maps and would blow the 1000-line guideline roughly tenfold.
- **Lane B — issue #66 and the small half of #70.** Category folders under `tools/`, rename the body of `.githooks/post-commit` to `leftover-source-warning.sh`, untrack `frontend/src/lib/i18n/TRANSLATIONS.md` (1,155 generated lines), delete the committed snapshot `tools/i18n/backup-2026-07-27-stap1/`. Erik's formatter ask is already done, by Erik, on `main`. Nine of his twelve inline comments are fifteen minutes or less; only `start-lux.ps1` → docker compose is large, and that is really issue #6.
- **Lane C — the frontend half of #70. Comments before components.** At today's line counts the 200-line cap needs at least **27** new components; after a 60% cut in comment lines it needs **18**, and one file drops under the cap on its own. So: 620 Dutch comment lines in 29 frontend files first (486 of them in eight files), then the folder tree, then carve the four giants — `ResultsPanel.svelte` 1798, `App.svelte` 1689, `CompanyPanel.svelte` 1578, `MapView.svelte` 1574, together 6,639 lines and 31% of the whole frontend.

### After that

10. **#1 Split backend code** — after PR #74 lands, adopting Ate's `Engine/` and `Loader/` names, and after #2 has decided where `energy.lux.catalog` belongs. That package is 4,158 lines and is at once Erik's service layer (`SliderEffects.java`, 1,063 lines of real physics) and the UI-configuration layer he wants removed. Split the modules first and it lands in the wrong one, then has to move again.
11. **#2 steps two and three** — the remaining eight endpoints, cheapest payload first: `/geo`, `/scope`, `/coop`, `/capacity-sharing`, `/company`, `/values`, `/results`, and **`/catalog` last on purpose**, because porting it *is* the "the backend must not decide what the screen shows" decision, and that needs the frontend to own its own tabs and labels first.
12. **#5 Pluggable frontend last.** Its four stated plug-in points — add or remove logo, sliders, tabs, charts — are all decided by the backend today. `GET /catalog` returns the tabs, the groups, every label, the chart-type lists and 19,134 bytes of Dutch help text. Splitting the package before that is inverted would publish the wrong seam.

## 5 · Two decisions, not work

- **Card A-49** asks how to get back to reviewable pull requests and quotes 88,522 lines. No command reproduces that figure. The measured one, comparing the two lines of work directly: **458 files, +41,602 / −26,541, of which 330 are outside the vault**. After the sync in §4.1 it drops to **220 files, +16,522 / −3,096, with no difference at all under `backend/merged`**.
- **Does this branch reach `main` before or after Monday?** A-49, the `ci.yml` clash, whether the agent's name survives, whether the 17 throwaway files in `design-lab/` travel with it, and whether Ate re-runs his rename all hang off that one answer.

## 6 · Measured gaps — things that would change the plan and nobody has checked

1. **Nothing has been compiled or run since the sync was worked out.** The zero-conflict result is a text merge, not a green build. The heaviest check we have — `anchors`, which demands the model produce bit-for-bit identical numbers — has **never run on `origin/ui-remake-part2`**, because no pull request exists for it.
2. **Four of Peter's points cannot be answered from the source alone** (two dots per transformer station, map rotation, and what clicking a building does in the results screen). They need the app running.
3. **Whether `tools/list_targets.py`, `order_check.py` and `overlong_census.py` still run on `main`** after `format_pipeline.py` was deleted under them. One command each.

---

*Related: [[Task board]] · [[Auke's board]] · [[Plans]] · [[Feedback on the new interface - sorted into three piles]] · [[Index - working now]]*
