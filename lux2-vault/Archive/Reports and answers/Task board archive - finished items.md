# Task board archive - finished items

Work the [[Task board]] has finished, kept in the wording it had on the board. The two "done today" headings below belong to the 25-26 July marathon run; the plain "Done" section is older than that.

## Done today (marathon day 2)

- **Corner-shape POC delivered, then doubled on Auke's follow-up (26 Jul late evening)** — four never-merge branches restyle every rounded rectangle in the UI: `poc/corner-bottomleft` (`423ed7a`, trademark: only bottom-left rounded), `poc/corner-topright-square` (`8fda996`), `poc/corner-topleft-square` (`d5438bb`) and `poc/corner-bottomleft-square` (`53b2bfd`), choice-list outlines included. All four svelte-check 0 errors, all live (ports 5197 / 5198 / 5200 / 5201; 5199 skipped, port taken) with 59/58/58/58 elements measuring the exact shape and 0 console errors. Decision = card **A-35** (options A–F); details [[POC - corner shapes]] + [[Log]].

- **Knowledge-base research delivered (26 Jul)** — Auke's chat question on knowledge bases for humans and AI answered as 4 vault notes, entry point [[Research - Knowledge bases for humans and AI]]; 15-agent swarm, every lens adversarially fact-checked, limits named. Details in [[Log]] and [[Delivered]].

## Done today (marathon day 1)

- **The marathon board updates itself (18:20)** — `tools\board.sh` is now the one writer path for [[Marathon progress board - the 25-26 July run]] and [[Marathon 25-26 July and week plan]]: a machine heartbeat from git/GitHub between AUTOBEAT markers (commits by pathspec, so they can only ever contain the two notes; a lock that only board-writers take; a commit only when substance changed, `[skip ci]`), `land` for hand edits, `digest` for prose refreshes, `watch` for the tick. Measured on `52c1c05`: refresh 6.2 s / digest 4.4 s / land 2.6 s; a self-feeding heartbeat-commit bug was found by the tests and fixed. See [[Log]].

- **Commit gates live (A-18, 17:45)** — four instruments so a session proves the *commit* instead of its open files, after PR #39 shipped a commit that was missing a file the working tree had. `tools\gate-commit.sh` (3 s green / 6 s red), `tools\gate-chain.sh` (names the breaking commit: 4/7), `tools\wait-for-ci.sh` (green on the pushed head before a teammate is told), `.githooks\post-commit` (leftover warning, advisory). Rules in [[Workflow]]; reasoning and costs in [[Proposal — gate the commit, not the desk]].

- **Order-dependence fixed at the source (Auke's call, 25 Jul): the engine RNG restarts at every model load.** The compat `Agent`'s one process-wide `Random(20240101L)` is reset in `HeadlessLoader.loadAndBuild()`, so the same model gives the same numbers whatever ran before it — BUSINESSPARK built *after* a WOONWIJK load now returns the anchor 47786.55129723124 instead of 47954.4487810076. One-word rollback (`Agent.RESET_RNG_PER_MODEL_LOAD = false`), proven by a new gate test that builds three models in one JVM, and red-proofed. See [[Log]]. **Still open, for the Monday brief**: one static stream shared across threads (two datasets served at once would interleave draws — read from the code, never measured). The earlier "post-load slider draws" half was measured away in [[Dossier — post-load RNG stream sharing]]; `Agent.java` and [[Log]] corrected accordingly.
- **Regression net live** — PR #15 (11 tests, 4 bit-exact anchors, red-proofs) + PR #16 (`--anchors-only`).
- **G4-① main shell MERGED** — PR #17, CI green; 39/39 labels through the i18n table.
- **G0/G1/G2/K1 all delivered and verified** — 4 delta maps + 5 verified specs + the Kotlin research note. See [[Log]].

## Done

- **Parity sign-off closed and buried** (25 July) — L9.2 formally signed off (Auke; Ate concurring on first look); [[Decision archive]] entry + never-re-raise rule + persistent memory; 7 notes recast; adversarial sweep: 3 re-raise risks found, 3 fixed. See [[Log]].
- **Round 2 folded in — plan v3** (25 July) — 4 auditors, 52 findings, all blockers/majors absorbed: Track K, computed capacity, anchor STOP rule, gate tiering, 14-issue dispositions, Track C per Q8, Track F demotions. See [[Log]].
- **Strategy + marathon plan delivered** (25 July) — 13-agent swarm over all 56 lux-refactor docs (coverage-verified) + 14 issues; synthesis in [[Strategy — LUX v2]] and [[Marathon 25-26 July and week plan]]; remake branches verified reachable (3/3). See [[Log]].

- **Build verified end to end** (25 July) — backend 8080 (10.6 s load, 223 GCs, balance 1.5e-11 MWh), frontend 5175 (KPIs match engine log, zero console errors). See [[Log]].
- **Question A processed** (25 July) — vault stays in repo; [[About this vault]], `Personal (Auke)\`, README pointer, commit-and-merge mandate in [[Workflow]]. See [[Log]].
- **Vault set up** (25 July) — `lux2-vault\` with the fixed places, the `CLAUDE.md` loading hook, the Obsidian config and the `.gitignore` lines. See [[Log]] and [[Delivered]].
- **[[Repo map]] written** — the code tree measured and described: 243 Java files, 7 API endpoints, 16 Svelte components, and the two loose ends (`:shared` still a template, UI strings still Dutch).
