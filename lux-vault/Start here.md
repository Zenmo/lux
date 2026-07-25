# Start here

*The cockpit: where do we stand right now? One screen, always current. Details live in the notes below.*

## The project

**LUX Energy Twin v2** (`C:\dev\lux2`, GitHub `Zenmo/lux2`) — the team's shared, AnyLogic-free home for the energy twin: verbatim-ported engine, Gradle backend, JSON API, Svelte frontend. What it's *for*: [[Strategy - LUX v2]]. The code tree: [[Repo map]].

- **Plans**: [[Plans]] · **Decisions**: [[Decision archive]] · **Work**: [[Task board]]

## Where we stand (25 July 2026)

- **Parity of the migration: formally signed off and closed** (25 July — Auke signed, Ate concurred on first look; [[Decision archive]], L9.2 entry). Any future parity topic is a **new issue about the new code** only.
- **GO — the marathon is RUNNING (since Sat 26 Jul 11:30, on your board note).** All three review rounds complete and folded into **plan v4**. Round 3's headline: the executor *pre-measured* the anchor protocol — **all four anchors reproduce string-exact from lux2's engine**; continuity with the golden lineage is proven, cleanup unblocked in fact as well as in decision. Pre-GO fixes landed (fixture + CSVs, CI referee, gitignore); first wave running: Phase-0 gate tests, K1 Kotlin research, G0 engine check, G1 delta maps. Your only items are the optional accelerator block and Sunday's pre-selects + Track K decision — see [[Auke's board]].
- The Track G pipeline handles the new-GUI integration explicitly (remake = 95+34 never-ported commits, interface-layer only, engine claim mechanically verified at G0).
- **The build runs, verified end to end today**: backend 8080 (223 GCs, balance 1.46e-11 MWh, year run 9.6 s), frontend 5175 (KPIs match engine, 0 console errors). Two findings: lux2 silently skips the survey fixture (old-repo path — marathon Phase 0.1), and two KPI discrepancies (checklist Q10).
- **Vault is team-visible and explained**: [[About this vault]] written for them, README pointer added, your personal area demarcated in `Personal (Auke)\`. Telling Erik is on your to-do.
- **Your assigned issues** (#14 remake port, #12 formatter+comments, #8 API skeleton, #2 API design with Erik) are woven into the marathon tracks and carded on your board.

## What's waiting on you

Lives in exactly one place: **[[Auke's board]]** — your kanban cockpit in `Personal (Auke)\`.

## Next

Round 3 (Opus executability) objections fold into the plan and become the session prompts → **GO**, and the marathon starts with Phase 0 (the regression net) before any cleanup or porting touches the code.
