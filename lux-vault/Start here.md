# Start here

*The cockpit: where do we stand right now? One screen, always current. Details live in the notes below.*

## The project

**LUX Energy Twin v2** (`C:\dev\lux2`, GitHub `Zenmo/lux2`) — the team's shared, AnyLogic-free home for the energy twin: verbatim-ported engine, Gradle backend, JSON API, Svelte frontend. What it's *for*: [[Strategy - LUX v2]]. The code tree: [[Repo map]].

- **Plans**: [[Plans]] · **Decisions**: [[Decision archive]] · **Work**: [[Task board]]

## Where we stand (25 July 2026)

- **Parity of the migration: formally signed off and closed** (25 July — Auke signed, Ate concurred on first look; [[Decision archive]], L9.2 entry). Any future parity topic is a **new issue about the new code** only.
- **Rounds 1 and 2 are done; round 3 (Opus executability) is running — then GO.** Round 1: you answered all eleven checklist questions (including the new Q0 on Erik's Kotlin middleware) and signed off strategy + Workflow. Round 2: four adversarial auditors produced 52 findings; all blockers/majors are folded into **plan v3** — Track K (Kotlin research, Sunday decision, default = with Erik Monday), capacity computed (~80–110 h across 2 machines vs ~47–74 h load), tiered merge gates, the anchor-continuity STOP rule, a 14-issue disposition table (nothing silently missing), and Track C rewritten around your "astound Erik" formatter instruction with a frozen physics floor.
- The Track G pipeline handles the new-GUI integration explicitly (remake = 95+34 never-ported commits, interface-layer only, engine claim mechanically verified at G0).
- **The build runs, verified end to end today**: backend 8080 (223 GCs, balance 1.46e-11 MWh, year run 9.6 s), frontend 5175 (KPIs match engine, 0 console errors). Two findings: lux2 silently skips the survey fixture (old-repo path — marathon Phase 0.1), and two KPI discrepancies (checklist Q10).
- **Vault is team-visible and explained**: [[About this vault]] written for them, README pointer added, your personal area demarcated in `Personal (Auke)\`. Telling Erik is on your to-do.
- **Your assigned issues** (#14 remake port, #12 formatter+comments, #8 API skeleton, #2 API design with Erik) are woven into the marathon tracks and carded on your board.

## What's waiting on you

Lives in exactly one place: **[[Auke's board]]** — your kanban cockpit in `Personal (Auke)\`.

## Next

Your checklist answers come in → I run round 2 (Fable adversarial re-pass), then round 3 (fresh Opus session attacks the plan as its executor), fixes fold in → **GO**, and the marathon starts with Phase 0 (the regression net) before any cleanup or porting touches the code.
