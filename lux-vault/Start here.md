# Start here

*The cockpit: where do we stand right now? One screen, always current. Details live in the notes below.*

## The project

**LUX Energy Twin v2** (`C:\dev\lux2`, GitHub `Zenmo/lux2`) — the team's shared, AnyLogic-free home for the energy twin: verbatim-ported engine, Gradle backend, JSON API, Svelte frontend. What it's *for*: [[Strategy - LUX v2]]. The code tree: [[Repo map]].

- **Plans**: [[Plans]] · **Decisions**: [[Decision archive]] · **Work**: [[Task board]]
- **Marathon running right now → [[LIVE - marathon progress board]]** (plain-language follow-along screen, refreshed every ~20 min)
- **How to watch it yourself → [[Watching the work - a director's guide]]** (the six windows, what each proves, how progress is measured)

## Where we stand (25 July 2026)

- **Day 1 of the marathon is CLOSED; phase 2 (Sunday + Monday) starts from [[Phase 2 handoff - Sunday + Monday]]** — open the next thread from that brief. Day-1 headline: 122 commits, 24 PRs merged, all five remake screens live, tests 12→24, anchors bit-exact throughout, 0 reverts; PR #39 open for Ate; Track C's formatter full run self-merging in the background.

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
