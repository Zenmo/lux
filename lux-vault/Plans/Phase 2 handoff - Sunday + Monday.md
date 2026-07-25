# Phase 2 handoff — Sunday + Monday (written Sat 25 Jul, end of day 1)

*The fresh-context brief for the thread that runs phase 2. Day 1 (the marathon's build day) is closed by this note; phase 2 = finish-and-verify Sunday + the Monday debrief. Everything here is measured — where a number appears, a merged PR or a session log carries it. Index: [[Plans]] · Cockpit: [[Start here]] · Auke's items: [[Auke's board]]*

## 1. Read this first (do not re-derive)

- [[Marathon 25-26 July and week plan]] — v4, the governing plan; §"The 14 issues", §"Monday and the week" and the merge policy are the parts phase 2 executes.
- [[LIVE - marathon progress board]] — the follow-along screen. **A separate orchestrator session (id b9a26cf7…) owns it** and may still be alive; coordinate through `lux-vault\Log-sessions\ORCH-claims.md` (append-only claim lines, read before launching anything).
- [[Port completeness register]] — stub + 3 measured entries; Sunday's main writing deliverable.
- [[Auke's board]] — the only cockpit for Auke. Open: **A-02..A-05** (tell team / taste-checks / Sunday pre-selects + Track K / Monday debrief), **A-16** (bilingual), **A-17** (visual redesign to match the remake — needs font-rights answer + reference screenshots), **A-18** (the "gate the commit, not the desk" proposal, waiting on Auke).
- `lux-vault\Log-sessions\*.md` — per-session evidence logs (track-a*.md, g3.md, g4-*.md, track-c.md, track-f.md, phase0.md); every number below traces to one of these.
- [[Decision archive]] — parity L9.2 is CLOSED and never re-raised; all round-1 decisions recorded.

## 2. Where it stands (numbers, Sat ~17:00)

- **122 commits on main since GO (Sat 11:30); 24 PRs merged, 0 reverts, 0 red merges.** One PR deliberately open: **#39** (loader split, 7 classes, `HeadlessLoader` 3,721→876 lines, 139/139 members byte-identical) — **it is Ate's to review, rename and merge; nobody else touches that branch.**
- **All five remake screens merged** (issue #14's list): ① shell PR #17 · ② map PR #25 · ③ filter/groups PR #37 · ④ CompanyUI PR #38 (first GC-addressed write, `/company`) · ⑤ hub configurator PR #40 (capacity-sharing exposed as `GET/POST`, validate-first). Coverage honesty per screen in each PR body; labels through the word list: **238 rows, EN column empty by design**.
- **Gate**: `backend\gradlew.bat :merged:test` = **24 tests**, anchors bit-exact (BP consumed `47786.55129723124` / produced `37983.879497671085` · WW `16923.768896245` / `4797.0246915259695`), balance closure ~1.5e-11 vs 1e-9 sentinel. CI on origin = two jobs (compile+fast ~1.5–3 min; full anchors ~4–7 min), both proven able to go red.
- **Engine**: two upstream deltas faithfully ported (asset-flow categories appended; HVHV mid-insert with its 4 inertness measurements); **RNG now resets per model load** (order-dependence gone — 0.35 % spread → 0, red-proof run and reverted, one-word rollback; what remains is one static stream shared across threads, never measured — [[Dossier - post-load RNG stream sharing]]. The description for the handover is [[Monday debrief - input for Fable]] §5b).
- **Comment story CLOSED** (Track A, PRs #26/#32/#35/#36): ported Classes lost **0** comments; AVGC **74/74 URLs + 95/95 descriptions** restored (issue #11 done); 17 agent comments restored (4 upstream-wrong ones carry `PORT NOTE:` corrections); everything else "missing" = **unported functions**, attributed by date/cause (`tools\comment_census.py --attribute`).
- **Issue #6 done**: `start-lux.bat` (9 prereq checks, never runs a stale build, measured cold 42 s). **Track C**: template + provenance + 10-file trial merged (PR #34); the full formatter run — see the next section, it has its own handling instructions.

## 2b. The C agent — explicit handling (Auke's question, answered)

**What C is doing**: reformatting ~125 backend Java files in independent batches; each batch is its own PR, **self-merged on green CI without needing this thread** — merged work lands on `main` no matter what happens to any chat thread. **It does NOT touch anything phase 2 needs**: its target set is AnyLogic-derived backend `model\` code only — no frontend, no `labels.ts` (A-16), no vault notes, no loader (held back for Ate's #39). Phase 2 is docs + frontend labels; there is zero file overlap.

**The arrangement (chosen)**: the **old thread stays open in the background purely as C's host** — background agents live inside their host session and die with it (measured: the day-1 process restart killed six of them). Nobody babysits it: C merges its own batches; the old thread's watchdog verifies the final state when C reports, writes one closing line to [[Log]], stops its heartbeat and goes silent. **The new thread starts NOW from this brief and ignores C entirely**, except for one rule: **merge no backend-code PRs until C's completion line appears in [[Log]]** (C holds the exclusive slot; docs/frontend merges are fine).

**If the old thread's window gets closed anyway** (also fine, nothing is lost): every merged batch stays merged; at most one in-flight batch evaporates in its worktree. Recovery recipe for the new thread, one unit of work: (1) `gh pr list --search "formatter batch" --state merged` + `git log origin/main --oneline | head -20` to see which batches landed; (2) compute the remainder = `tools\format-targets-fullrun.txt` minus files already reformatted (the batch PRs list their files); (3) relaunch one worktree code-agent with: apply `tools\format_pipeline.py` to the remainder, gate each batch with `tools\order_check.py` + `backend\gradlew.bat :merged:test` (24 tests, anchors bit-exact), PR + self-merge on green — the same recipe PR #34 proved. Loader files stay excluded until Ate merges #39, in every scenario.
- **K1 research** in [[Kotlin middleware - Track K research]] — recommendation: split (typed-DTO half sound and Zenmo-production-proven; state half is Erik's #2); default = note to Erik Monday.

## 3. The mission (acceptance first)

**Done-when: Monday morning, Auke walks into the debrief with (a) the app demonstrably running via `start-lux.bat`, (b) a numbers-first summary note, (c) the four deviation dossiers with his pre-selects, (d) the [[Port completeness register]] complete, (e) the #3/#7 design note, (f) PR #39 handed to Ate and the Track K note handed to Erik — and nothing in the vault contradicts a merged PR.**

In order:
1. **Verify the C full run** (above). Then the repo is quiet: phase 2 merges only docs unless Auke asks otherwise.
2. **Deviation dossiers** (~1 h AT): one page each, keep-vs-fix with evidence, for Auke's pre-selects (card A-04): (i) post-load RNG stream sharing (slider-order sensitivity — the un-fixed half of the RNG story, see the Log entry of the RNG fix); (ii) the Verbruik KPI scope-mix ([[Verbruik definition dossier]] exists — finish options A–D); (iii) `J_ConnectionMetaData.setCapacities_kW` writes-before-validate wart (pinned by test in PR #38); (iv) upstream `getTotalProduction_kWh` guard bug + the inert new asset-flow categories (nothing upstream sets them — flag to team). The old parity-era deviations are CLOSED with L9.2 — do not resurrect them.
3. **[[Port completeness register]] synthesis** (~1–2 h): merge the 3 measured entries with the session-log finds (9 unported sliders; 13 unported Class twins; the never-really-ported agents GCIndustry/EnergyDataViewer/GCDistrictHeating/UI_EnergyAsset; EnergyCoop/ConnectionOwner financial subsystems; GridConnection flex-forecast upstream drift; ~37 loader functions in 7 subsystems; 6 blocked engine modules; missing goldens; sessions/auth/Excel/modularity from the strategy gap list). Each line: done / partial / missing + evidence link.
4. **A-16 bilingual** (Auke's Sunday ask): fill the EN column of all 238 `labels.ts` rows, add a language switch, then **Auke checks the translations himself** (his stated last step). i18n-lint says 0 hardcoded strings, so this is a column + a toggle, not a rebuild.
5. **#3/#7 design note** ("recreating the project file"): Excel-to-loader path using Erik's `ExcelProfileReader` example (issue #3) + the project-template shape (#7, depends on #1 which is Erik's) — a Monday conversation piece, NOT code.
6. **Monday package** (plan §"Monday and the week" has the full spec): numbers-first summary; **self-merge deviation presented as Auke's decision for ratification**; #14 coverage X/213 stated; Svelte rationale with Ate's question acknowledged; **the remake credited to Bas & Kofi by name**; the `anylogic-compiler` validation (Erik's own tool converted the alpx; spot-check token-identical to the port) told to Erik; `:shared` honestly described as a 45-line template. Demo tip from ⑤: capacity-sharing only moves totals when a connection is capacity-bound — pick one whose battery clips.
7. **Small queued items** (Task board): svelte-check in CI (~1 h); npm workspace dev→production dist switch; the spawned `GROUP_ORDER` reversal task; A-17 (needs Auke's font-rights answer + reference screenshots from A-01's capture, still not taken); A-18 proposal (Auke's call).

## 4. Non-negotiables & pitfalls (all verified this phase)

- **Iron rules stand**: bug-compatible engine behavior until the team rules otherwise (the kept-bug list is in [[Strategy - LUX v2]]); enum literal order / creation order / serial FP order are physics; reader≠writer for anything physics-adjacent; judgement by instruments only.
- **Hands-off test = author OR assignee OR declared intent.** #39 is Ate's merge. #13 is Ate's diagram. #1/#2 are Erik's designs. #4's Lombok folder must not be pre-shaped.
- **Orchestration rules that were paid for in blood on day 1**: doc agents never run git (orchestrator commits); code agents only in isolated worktrees; never switch the shared checkout's branch; append claims to `ORCH-claims.md` before launching; **resume dead background sessions immediately** (a process restart killed 6 workers on day 1 — Auke's standing order: never let that cost more than one heartbeat interval; keep a ~25-min fallback wakeup while a fleet runs); union-merge claim-file conflicts, and never `git stash drop` in the shared checkout (one co-orchestrator stash was lost that way).
- **Phantom traps (do not "debug" these)**: `runResidentialElectricity` printing `17052.48/2462.59` is *correct* (no scenario arg — anchors come only from `ParityHarness … "Huidige situatie"`); naive diffs vs lux-refactor show 269/270 files changed (CRLF — use `--strip-trailing-cr`); db.script identity counters differ meaninglessly; the `ControlPanel.svelte:21` svelte-check warning is the known baseline; provenance-mode comment diffs are broken *by design* for the ~140 reformatted files (documented, accepted — gate mode still works).
- **Auke's interface rules**: the board is his only cockpit; cards carry IDs (`A-nn ·`) and are referenced by ID + exact title; his machine's clock is the project clock; questions are questions, proposals are not permission; commit-and-merge without asking, silently; the vault is a working document.

## 5. Reproduce / toolchain

- **Run the app**: `start-lux.bat` (root). Manual: `cd backend; .\gradlew.bat :merged:runCatalogServer` (8080) + `npm run dev` in `frontend\` (5175).
- **Gate**: `backend\gradlew.bat :merged:test` — 24 tests, ~2–6 min, needs the committed fixture (`spike\fixtures\`, sha256 c23cfb5c…). Anchors-only harness: `energy.lux.parity.ParityHarness <db> - <project> <out> "Huidige situatie"` (WW fits 2 GB with `--anchors-only`).
- **Instruments**: `tools\comment_census.py --attribute` · `tools\comment_verifier.py` (gate + provenance modes, `--self-test`) · `tools\order_check.py` · `tools\format_pipeline.py` + `tools\format-targets-fullrun.txt` · `python -X utf8` on Windows (cp1252 print traps).
- **gh is authenticated** (AukeHoekstra; repo Zenmo/lux2). Worktrees live under `.claude\worktrees\` (gitignored). The lux-refactor originals: `C:\dev\lux-refactor\zero_engine-main\zero_engine-main\_alp\` (engine) and `…\zero_Interface-Loader-main\…\_alp\` (interface + AVGC).
- **Deliver like day 1 did**: PR per unit, self-merge on green CI (except colleague-owned), numbers-first messages, session log per worker in `Log-sessions\`, LIVE board to the co-orchestrator if alive — else adopt it.

## Lessons loop

If phase 2 has to re-derive anything this brief should have carried, append one line here (`- [date] <category> — <what was re-derived>`), so the next handoff covers it.
