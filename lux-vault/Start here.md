# Start here

*The cockpit: where do we stand right now? One screen, always current. Details live in the notes below.*

## The project

**LUX Energy Twin v2** (`C:\dev\lux2`, GitHub `Zenmo/lux2`) — the team's shared, AnyLogic-free home for the energy twin: verbatim-ported engine, Gradle backend, JSON API, Svelte frontend. What it's *for*: [[Strategy - LUX v2]]. The code tree: [[Repo map]].

- **Plans**: [[Plans]] · **Decisions**: [[Decision archive]] · **Work**: [[Task board]]
- **Marathon running right now → [[LIVE - marathon progress board]]** (plain-language follow-along screen; the machine heartbeat at its top self-refreshes via `tools\board.sh`, the prose rows land with the work)
- **How to watch it yourself → [[Watching the work - a director's guide]]** (the six windows, what each proves, how progress is measured)

## Where we stand (25 July 2026)

- **Four corner-shape try-outs are live for Auke's eyes** (26 Jul, late evening): the trademark corner (square box, only bottom-left rounded, like the logo) on **`http://localhost:5197`**, and three soft variants rounding all but one corner — top-right square **`5198`**, top-left square **`5200`**, bottom-left square **`5201`** (5199 skipped, port taken). Whole-interface restyles on four never-merge branches, `main` untouched, 0 console errors on all four. Choice: card **A-35** on [[Auke's board]]; numbers: [[POC - corner shapes]].
- **The screens now sit in the AnyLogic order** (26 Jul, evening): the five zones of [[Plan - Svelte UI in the AnyLogic order]] landed on `main` — left column, right column, map + legend, bedrijvenportaal and e-hub were rearranged to the original’s positions and click chains, in its measured colours. 6 commits, integration `ca95ef9`, build green (167 files, 0 errors), commit gate GREEN in 9 s, 8 screenshots of the running app with 0 console errors. Before/after for Monday: [[Demo - Svelte in the AnyLogic order]]; the reference file is [[Reference - AnyLogic screen atlas]]. Next for Auke: the taste pass (card **A-17** on [[Auke’s board]]).
- **The architecture review is in and its safe lanes are GO** (A-21 answered "A — of course", 25 Jul 23:50): [[Architecture review - LUX v2 forward plan]] — 30 agents, 164 judged findings. Headlines: the port is further along than the boards said (week-after backlog re-measured **~18–32 h**, not ~31–61 h — 4 of the "6 blocked modules" already render), the untyped API seam is the real structural debt (+150 % in one weekend, Erik's #2 decides), and the woonwijk dataset holds **address-level personal data**, making auth a compliance gate before any shared URL. Running since that night: the register + #14 census rebuild and the contract inventory (doc-only, beside wave-2); the build-touching rest queues on the [[Task board]]. Still open for Auke: the ~60–90 min letters-sitting (A-19, A-20, A-04) and the goldens backup (new card **A-26**).

- **Phase 2 is RUNNING** (from [[Phase 2 handoff - Sunday + Monday]]). Day-1 headline: 122 commits, 24 PRs merged, all five remake screens live, tests 12→24, anchors bit-exact throughout, 0 reverts.
- **Track C is CLOSED and independently verified** ([PR #41](https://github.com/Zenmo/lux2/pull/41)): 138 files reformatted, `order_check` **210/210 pass** across the whole run, CI green on `main` after the merge (3m16s + 5m40s), and the 15 deliberately held-back files still intact — so **PR #39 stays clean for Ate**. The backend merge hold from the handoff brief is discharged; the only code in flight is Ate's #39.
- **The four deviation dossiers are written and waiting for one letter each** — card **A-04** on [[Auke's board]] links all four with their options. Every one of them concludes that *no engine number moves under any option*.
- **The bilingual UI now has an editing sheet and a plan** (25 Jul): [[Worksheet - UI terms NL-EN]] — all 238 rows of PR #42 in Obsidian, type over a cell and a session ingests it (card A-16); and [[Research - UI text management (NL-EN)]] — measured: **≥ 345 more visible strings still hardcoded outside the table**, plus server-sent Dutch no frontend table can fix. Hardening options wait as card **A-19**.
- **The visual redesign is GO and running** (26 Jul): Auke answered A-20 — **F2, R2+R3, go**. State: **E0 audit done** ([[Audit - visual state of the five screens]], `6549ba7`); **E1 merged** ([PR #56](https://github.com/Zenmo/lux2/pull/56), `ecef7fa`) — the remake's real fonts ship (`HolonBLOCK2CAPS` + `HOLONline2`, Zenmo house-style binaries), Mulish gone, 8 palettes named, faint text passes AA in both themes, the two colours-Auke-can't-tell-apart pairs fixed; **all five build units are MERGED and CI-green** (E1 `ecef7fa` · E2 `2c14a40` · E3 `cb46a78` · E4 `1d6ba65` · E5 `0809ed9` — E2/E4/E5 merged by Auke himself at 14:11 after his payment fix ended the CI outage). Running now: **E3b** (the legend↔map colour catch-up + orphaned `overlays.ts`). Then **E7** walks all five screens and builds the before/after gallery. **E6** (header) stays parked behind his [#42](https://github.com/Zenmo/lux2/pull/42). His remaining touches: screenshots of the original (card **A-27**) and the closing taste pass (~30–45 min).

- **Parity of the migration: formally signed off and closed** (25 July — Auke signed, Ate concurred on first look; [[Decision archive]], L9.2 entry). Any future parity topic is a **new issue about the new code** only.
- **Marathon day 1 status (afternoon)**: the regression net is **live** (PR #15: 11 tests, 4 bit-exact anchors, proven red-proofs; PR #16: fast anchor mode) and the **first remake screen is MERGED** (PR #17: 3-mode header, 6-slot chart pool, browser-verified against the live engine, 39/39 labels through the new i18n table). G0–G2 + K1 all delivered and verified — 4 delta maps, 5 verified specs, the Kotlin research (recommendation on your A-04 card). Now running: G3 backend deltas, G4-② map interactions, Phase-0 remainder → then Tracks A + C. Your open cards: **A-01** (optional accelerator) and **A-04** (Sunday pre-selects + Track K) — see [[Auke's board]].
- **The engine no longer depends on build order** (25 July, your call): the compat stub's shared random stream restarts at every model load, so the same model gives the same numbers however long a server has been up. Gate: 12 tests green in 2m15s, including a new one that builds three models in a single JVM. One-word rollback. Remaining, for Monday: draws made *after* a load (slider effects) and the cross-thread sharing. See [[Log]].
- The Track G pipeline handles the new-GUI integration explicitly (remake = 95+34 never-ported commits, interface-layer only, engine claim mechanically verified at G0).
- **The build runs, verified end to end today**: backend 8080 (223 GCs, balance 1.46e-11 MWh, year run 9.6 s), frontend 5175 (KPIs match engine, 0 console errors). Two findings: lux2 silently skips the survey fixture (old-repo path — marathon Phase 0.1), and two KPI discrepancies (checklist Q10).
- **Vault is team-visible and explained**: [[About this vault]] written for them, README pointer added, your personal area demarcated in `Personal (Auke)\`. Telling Erik is on your to-do.
- **Your assigned issues** (#14 remake port, #12 formatter+comments, #8 API skeleton, #2 API design with Erik) are woven into the marathon tracks and carded on your board.

## What's waiting on you

Lives in exactly one place: **[[Auke's board]]** — your kanban cockpit in `Personal (Auke)\`.

## Next

Round 3 (Opus executability) objections fold into the plan and become the session prompts → **GO**, and the marathon starts with Phase 0 (the regression net) before any cleanup or porting touches the code.
