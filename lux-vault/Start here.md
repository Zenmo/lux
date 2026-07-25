# Start here

*The cockpit: where do we stand right now? One screen, always current. Details live in the notes below.*

## The project

**LUX Energy Twin v2** (`C:\dev\lux2`, GitHub `Zenmo/lux2`) — the team's shared, AnyLogic-free home for the energy twin: verbatim-ported engine, Gradle backend, JSON API, Svelte frontend. What it's *for*: [[Strategy - LUX v2]]. The code tree: [[Repo map]].

- **Plans**: [[Plans]] · **Decisions**: [[Choices and questions]] · **Work**: [[Task board]]

## Where we stand (25 July 2026, end of day)

- **Strategy + marathon plan delivered (v2), waiting on your round-1 review.** A 13-agent swarm read all 56 lux-refactor documentation files (coverage-verified complete) plus all 14 GitHub issues; the synthesis is [[Strategy - LUX v2]] (durable) and [[Marathon 25-26 July and week plan]]. **v2 makes the new-GUI integration explicit**: the UI-remake is new AnyLogic code never ported (measured: 95+34 commits, interface-layer only, engine claim verified mechanically in stage G0), handled as a 6-stage pipeline parallel to everything else. Rounds 2–3 now also audit that parallelisation is maxed and you stay off the critical path; **defaults-at-GO** means unanswered checklist questions resolve to their recommendations — your review is veto-style. Execution still waits on the three rounds: you → Fable → Opus.
- **Your worksheet is [[Auke's review checklist]]** — the 10 decisions that are genuinely yours, each with a recommendation.
- **The build runs, verified end to end today**: backend 8080 (223 GCs, balance 1.46e-11 MWh, year run 9.6 s), frontend 5175 (KPIs match engine, 0 console errors). Two findings: lux2 silently skips the survey fixture (old-repo path — marathon Phase 0.1), and two KPI discrepancies (checklist Q10).
- **Vault is team-visible and explained**: [[About this vault]] written for them, README pointer added, your personal area demarcated in `Personal (Auke)\`. Telling Erik is on your to-do.
- **Your assigned issues** (#14 remake port, #12 formatter+comments, #8 API skeleton, #2 API design with Erik) are summarized on **Auke's to-do** and woven into the marathon tracks.

## What's waiting on you

1. **[[Auke's review checklist]]** — the round-1 adversarial pass. This is the marathon's gate; nothing executes until the three rounds clear.
2. **Sign off on [[Workflow]]** (includes the commit-and-merge mandate added today).

## Next

Your checklist answers come in → I run round 2 (Fable adversarial re-pass), then round 3 (fresh Opus session attacks the plan as its executor), fixes fold in → **GO**, and the marathon starts with Phase 0 (the regression net) before any cleanup or porting touches the code.
