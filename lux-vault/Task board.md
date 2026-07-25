# Task board

*What still needs doing, what's in progress, what waits on Auke, what's done. Move a card and I process it at the start of the next turn.*

## To do

- **FOR THE WEEKEND REPORT — tell Ate, in his own issue's words, that we broke and fixed [PR #39](https://github.com/Zenmo/lux2/pull/39).** Auke's instruction, 25 Jul: this must be said out loud, not buried. The sentence to write: *the loader split we made for issue #10 was pushed red — four call sites in `CreateCompanies.java` still pointed at methods that had moved (commit `676cc5c`, split 4/7); CI caught it in 92 seconds, `main` was never touched, and the branch is now green on both jobs (`f6a6f524`: compile 3 m 11 s, anchors 7 m 22 s). The mistake was ours, not his — he has 0 commits in this repo; and it is why the commit gates in [[Proposal - gate the commit, not the desk]] now exist.* Belongs in the Monday debrief (card A-05) and in the weekend report.

- **FOR THE MONDAY BRIEF / HANDOVER — describe the RNG order-dependence: what it was, what we fixed, what is still open.** Auke's instruction, 25 Jul: it must be *described*, not just linked, in the handover document. The three parts to write: **(1) what it was** — the AnyLogic-compat stub held one process-wide `Random(20240101L)` that was never reset, so the numbers a model got depended on what had been built before it in the same JVM; measured spread **0.35 %** on BUSINESSPARK `consumed_MWh` (47786.55129723124 fresh · 47665.876366483215 after an earlier BP build · 47954.4487810076 after an earlier WW build), and WOONWIJK moved 4429 → 4430 energy assets the same way. Harmless for a one-shot run, not harmless for a long-running `CatalogServer`: same customer, same scenario, different answer depending on the server's uptime, with no bug to point at. **(2) what we fixed** — the stream now restarts at its seed at every model load; gate `:merged:test` green, a new test builds three models in ONE JVM (BP, WW, BP) and all three hit their anchors bit-exact; red-proofed by switching it off (build 2 fell back to 16909.606163049913 / 4430 assets) and reverted; rollback is one word, `Agent.RESET_RNG_PER_MODEL_LOAD`. **(3) what is still open** — one static stream shared across threads, so two datasets served at once would interleave draws (read from the code, never measured); and this is reproducibility, not AnyLogic parity, which still needs the pinned-randomness manifest. Options and Auke's pre-select: [[Dossier - post-load RNG stream sharing]]. Already present in [[Monday debrief - input for Fable]] §2 · §5 · §9 — this card exists so the description survives into the written handover, not just the link.

- **Accessibility requirement, standing (Auke, 25 Jul): the interface must be readable without colour vision.** Auke is colourblind and reported that the board's green "running" and red "failed" dots were indistinguishable. Rule for every screen and every note: **colour never carries meaning alone** — pair it with shape, an icon or a label (status shapes: circle / diamond / triangle / **square** = red; selected state = accent **plus** check mark **plus** ring; chart series get markers or direct labels, not colour-only). Add a colour-blind pass to each screen's done-when, next to the i18n-lint.

- **K1 no-regret items** (from [[Kotlin middleware - Track K research]], independent of the Track K decision): (1) `svelte-check` in CI (~1 h — without it no typed contract is enforced; today `api.js` returns `Promise<any>` and ~193 hand-copied string literals are verified by nothing) — **in progress, [PR #43](https://github.com/Zenmo/lux2/pull/43)**; (2) switch the root npm workspace from `:shared`'s development dist (1.45 MB) to production (54 KB) — **DONE, [PR #44](https://github.com/Zenmo/lux2/pull/44) merged**; (3) Monday summary states `:shared` is a 45-line template, honestly — **carried in [[Monday debrief - input for Fable]] §8**, with the 45 lines re-counted file by file.

- **`npm run build` at the REPO ROOT is broken on Windows — pre-existing, not caused by any weekend change.** Found while delivering PR #44 and deliberately left alone (out of that unit's scope), then confirmed by re-running it on plain `main`: the root `build` / `build:shared` scripts call `./gradlew`, which `cmd.exe` cannot resolve — `'.' is not recognized…`. **The gate is unaffected**: `npm run build` *inside* `frontend\` is green, and that is what CI runs. Fix is one line (`gradlew`, or a `.bat` shim). Worth doing because the broken root script is exactly the kind of thing a new team member hits on day one.

- **The −96 % shared-bundle saving does not reach the browser yet, and the vault must not imply it does.** Measured in PR #44: the `:shared` JS artifact drops **1,450,551 → 53,727 bytes (−96.3 %)**, but `frontend\dist` is **byte-identical** before and after (10,230,546 B, same md5 on the main chunk) because **nothing under `frontend\src` imports `sharedLogic` — 0 references**. The saving lands in what `npm install` materialises, not in page weight; it becomes a download win only once the frontend actually imports the module.

- **`:shared` question** — now part of Track K in the plan: the Kotlin-Multiplatform module is likely Erik's intended middleware skeleton; the K1 research note settles fill-vs-drop.
- **Issue #6 (easy run)** — in marathon scope as the Monday demo vehicle (run script, verified on machine 2).
- **Two UI/engine discrepancies** — folded into Track G: Zelfvoorziening fix = G3's warm-up unit; Verbruik gets a definition dossier, not a silent choice.

## In progress

- **G3 backend delta port** (worktree) — U0 Zelfvoorziening → U1/U2 upstream engine ports → U3 tab effects → U4 InfoText/Settings → U5 /geo v2 → U6 GC-type. Gates on the 11-test net.
- **G4-② map interactions** (worktree) — remake click flows, multi-GC picker, overlays (blocked-honest where data absent).
- **Phase-0 remainder** — comment verifier (0.6) + anchor CI job (0.3b); its landing unlocks Tracks A and C.

## Done today (marathon day 1)

- **The marathon board updates itself (18:20)** — `tools\board.sh` is now the one writer path for [[LIVE - marathon progress board]] and [[Marathon 25-26 July and week plan]]: a machine heartbeat from git/GitHub between AUTOBEAT markers (commits by pathspec, so they can only ever contain the two notes; a lock that only board-writers take; a commit only when substance changed, `[skip ci]`), `land` for hand edits, `digest` for prose refreshes, `watch` for the tick. Measured on `52c1c05`: refresh 6.2 s / digest 4.4 s / land 2.6 s; a self-feeding heartbeat-commit bug was found by the tests and fixed. See [[Log]].

- **Commit gates live (A-18, 17:45)** — four instruments so a session proves the *commit* instead of its open files, after PR #39 shipped a commit that was missing a file the working tree had. `tools\gate-commit.sh` (3 s green / 6 s red), `tools\gate-chain.sh` (names the breaking commit: 4/7), `tools\wait-for-ci.sh` (green on the pushed head before a teammate is told), `.githooks\post-commit` (leftover warning, advisory). Rules in [[Workflow]]; reasoning and costs in [[Proposal - gate the commit, not the desk]].

- **Order-dependence fixed at the source (Auke's call, 25 Jul): the engine RNG restarts at every model load.** The compat `Agent`'s one process-wide `Random(20240101L)` is reset in `HeadlessLoader.loadAndBuild()`, so the same model gives the same numbers whatever ran before it — BUSINESSPARK built *after* a WOONWIJK load now returns the anchor 47786.55129723124 instead of 47954.4487810076. One-word rollback (`Agent.RESET_RNG_PER_MODEL_LOAD = false`), proven by a new gate test that builds three models in one JVM, and red-proofed. See [[Log]]. **Still open, for the Monday brief**: one static stream shared across threads (two datasets served at once would interleave draws — read from the code, never measured). The earlier "post-load slider draws" half was measured away in [[Dossier - post-load RNG stream sharing]]; `Agent.java` and [[Log]] corrected accordingly.
- **Regression net live** — PR #15 (11 tests, 4 bit-exact anchors, red-proofs) + PR #16 (`--anchors-only`).
- **G4-① main shell MERGED** — PR #17, CI green; 39/39 labels through the i18n table.
- **G0/G1/G2/K1 all delivered and verified** — 4 delta maps + 5 verified specs + the Kotlin research note. See [[Log]].

## Waiting on Auke

- All Auke-items live on **[[Auke's board]]** (his kanban cockpit).

## Done

- **Parity sign-off closed and buried** (25 July) — L9.2 formally signed off (Auke; Ate concurring on first look); [[Decision archive]] entry + never-re-raise rule + persistent memory; 7 notes recast; adversarial sweep: 3 re-raise risks found, 3 fixed. See [[Log]].
- **Round 2 folded in — plan v3** (25 July) — 4 auditors, 52 findings, all blockers/majors absorbed: Track K, computed capacity, anchor STOP rule, gate tiering, 14-issue dispositions, Track C per Q8, Track F demotions. See [[Log]].
- **Strategy + marathon plan delivered** (25 July) — 13-agent swarm over all 56 lux-refactor docs (coverage-verified) + 14 issues; synthesis in [[Strategy - LUX v2]] and [[Marathon 25-26 July and week plan]]; remake branches verified reachable (3/3). See [[Log]].

- **Build verified end to end** (25 July) — backend 8080 (10.6 s load, 223 GCs, balance 1.5e-11 MWh), frontend 5175 (KPIs match engine log, zero console errors). See [[Log]].
- **Question A processed** (25 July) — vault stays in repo; [[About this vault]], `Personal (Auke)\`, README pointer, commit-and-merge mandate in [[Workflow]]. See [[Log]].
- **Vault set up** (25 July) — `lux-vault\` with the fixed places, the `CLAUDE.md` loading hook, the Obsidian config and the `.gitignore` lines. See [[Log]] and [[Delivered]].
- **[[Repo map]] written** — the code tree measured and described: 243 Java files, 7 API endpoints, 16 Svelte components, and the two loose ends (`:shared` still a template, UI strings still Dutch).
