# Start here

*The cockpit: where do we stand right now? One screen, always current. Details live in the notes below.*

## The project

**LUX Energy Twin v2** (`C:\dev\lux2`, GitHub `Zenmo/lux2`) — the team's shared, AnyLogic-free home for the energy twin: verbatim-ported engine, Gradle backend, JSON API, Svelte frontend. What it's *for*: [[Strategy - LUX v2]]. The code tree: [[Repo map]].

- **Plans**: [[Plans]] · **Decisions**: [[Decision archive]] · **Work**: [[Task board]]

## Where we stand (25 July 2026)

- **Round 1 is done — 0 vetoes, all 10 recommendations locked in; round 2 is running.** The strategy + marathon plan ([[Strategy - LUX v2]], [[Marathon 25-26 July and week plan]], built from a coverage-verified 13-agent study of all 56 lux-refactor docs + all 14 issues) passed your veto-style review, with your rewrite of the team section absorbed. Four adversarial auditors are now attacking the plan (critical path, instruments, team trust, issue coverage); Fable folds their findings in, then round 3 (Opus executability) — then **GO**.
- The Track G pipeline handles the new-GUI integration explicitly (remake = 95+34 never-ported commits, interface-layer only, engine claim mechanically verified at G0).
- **The build runs, verified end to end today**: backend 8080 (223 GCs, balance 1.46e-11 MWh, year run 9.6 s), frontend 5175 (KPIs match engine, 0 console errors). Two findings: lux2 silently skips the survey fixture (old-repo path — marathon Phase 0.1), and two KPI discrepancies (checklist Q10).
- **Vault is team-visible and explained**: [[About this vault]] written for them, README pointer added, your personal area demarcated in `Personal (Auke)\`. Telling Erik is on your to-do.
- **Your assigned issues** (#14 remake port, #12 formatter+comments, #8 API skeleton, #2 API design with Erik) are woven into the marathon tracks and carded on your board.

## What's waiting on you

Lives in exactly one place: **[[Auke's board]]** — your kanban cockpit in `Personal (Auke)\`.

## Next

Your checklist answers come in → I run round 2 (Fable adversarial re-pass), then round 3 (fresh Opus session attacks the plan as its executor), fixes fold in → **GO**, and the marathon starts with Phase 0 (the regression net) before any cleanup or porting touches the code.
