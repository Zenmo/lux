# Plans

*Every plan for this project as its own note in `Working now\Plans\`, indexed here. A plan lives here, not as a loose `*_PROMPT.md` or `*_RESULTS.md` in the repo root — that is exactly what the predecessor repo drowned in and what this vault exists to prevent.*

## Live — draft, waiting on Auke, or running

| Plan | What it covers | Status |
|---|---|---|
| [[nog-niet-gebouwd-oplossen-plan]] | **Three asks from the team, 28 Jul evening**: the graph that runs along while the year plays (the AnyLogic one), the eleven remaining "nog niet gebouwd" surfaces, and every box back to a round top-right corner with the audit script deleted. Carries the measurement that decides each surface: which of them the payload can actually fill, and which two are removed because no engine field can ever fill them | **DONE — night of 28→29 Jul, corrected the same morning**, 13 commits `bd518a7`…`f66a00a`, all pushed. Auke's answer on A-50 reversed §4 of the plan: the label goes only where the original's FUNCTION was built, which is exactly one of the eleven. The other ten carry it again, above the real numbers rather than instead of them |
| [[Plan - the simulation clock and the run button]] | **Three asks from one message, 27 Jul**: the whole-screen flicker (cause found and fixed — the background map was rebuilt 11×/s), the AnyLogic-style running clock with a start day and a speed under SCENARIO, and stopping the automatic year recalculation in favour of a play button. Includes what the engine can and cannot feed a moving cursor, measured | **§2 done (`bebfc2f`) · §3 and §4 waiting on Auke** — cards A-45, A-46, A-47 |
| [[Plan - UI remainder after the transposition]] | **Everything still open after the AnyLogic-order pass**, in three waves: wave 1 = buildable screens (period splits, CAPEX window, heatmap, dark theme, …) as a ~9-agent Opus swarm with a data-check gate per unit + the A-34 sun demo; wave 2 = the five engine-dependent gaps, written up for Erik on Monday; wave 3 = one translation batch, queued behind PR #42 | **PARTIALLY DONE — executed overnight 26→27 Jul.** Wave 0b + 8 of the 8 wave-1 units landed (10 commits, `3019508`…`a2ab144`, 44 files, +8.304/−2.295, referee 30224646160 on `99f248b`); wave 3 ran early because PR #42 merged the same night. **Two honest holes: wave 2 (the engine-request note for Erik) was never written**, and R3/R4 are partly written reasons because the engine serves no data there. A-34 C (cast shadows) not started. RESULT table at the top of the plan; morning report in [[Log]] + [[Marathon progress board - the 25-26 July run]] |
| [[Architecture review — LUX v2 forward plan]] | **The full-muster review** (30 agents, 164 findings, 5 judges): stale-record corrections, the architecture layer by layer, seven arcs of concrete advice, the seven-day pick list (= Prompt 4's master list), Auke's two-sitting decision design | **sitting-1 GO 25 Jul 23:50 (A-21 "A")** — doc units delivered, build-touching rest queues behind wave-2; letters sitting open |
| [[Plan — visual redesign of the five screens]] | **A-17's beauty pass, end to end**: measured baseline (104 hex / 49 inline styles / body font never loads), font letter F, reference letter R, units E0–E8 with AT, two-sitting structure for Auke | **GO 26 Jul (F2, R2+R3) — E0 done `6549ba7`, E1 merged `ecef7fa` (PR #56), E2–E5 running in parallel** |
| [[Plan — AnyLogic cleanup wave 2]] | **Prompt 2's plan**: 12 units (agents, carve-outs, over-long tail, javadoc, dead code, fixed-point CI job, provenance mode, Erik's compiler census) with a gate each, on the frozen floor F1–F6. Six lettered choices in its §1 | **RUNNING — GO 25 Jul 22:45** (all six letters take their recommendation; the laptop go `5abc65e` was superseded, not withdrawn) |
| [[Strategy — LUX v2]] | What v2 is for, where it stands (measured), the iron rules, architecture direction, what carries over from lux-refactor, the team (section in Auke's voice) | signed off; v3 edits in |

## Closed

*Done, or overtaken by events. Nothing is deleted — the reasoning is the value.*

| Plan | What it covered | Result |
|---|---|---|
| [[Plan - Svelte UI in the AnyLogic order]] | **The screen-reorder swarm**: 88 reference screenshots → atlas note, measured palette into the tokens, then 5 parallel zone agents put the existing Svelte screens in the original's order and click chains (fonts/colours adopted, web-native niceties kept), closing with a before/after demo note for Monday | **DONE 26 Jul ~19:00** — all 8 agents finished; 6 commits, integration `ca95ef9`, `gate-commit.sh` GREEN in 9 s, 8 screenshots of the running app, 0 console errors. Result: [[Demo - Svelte in the AnyLogic order]]. Left over on purpose: the dark theme did not get the measured palette (light first, plan §4), and 13 gaps are written down rather than built. Awaiting Auke’s taste pass (card A-17). |
| [[Plan — GUI proven complete (dummy data declared)]] | **Prompt 1's plan, EXECUTED 25 Jul** with its own defaults (A1 - B1 - C1 - D1 - E1 - F1). Result and every measured number: [[Proof — GUI tour, 25 July]] | **done** |
| [[Proposal — gate the commit, not the desk]] | After the first red PR (#39): will the "checked the desk, shipped the box" mistake recur, and six candidate cures with measured wall-time costs | **done — all six implemented 25 Jul 17:45**, each red/green proved |
| [[Run plan — wave 2, unattended overnight]] | **How [[Plan — AnyLogic cleanup wave 2]] gets run while Auke sleeps**: 12 measured hiccups with a fix each, 10 standing rules, the value-first unit order, and the live runbook table a resumed session reads | **closed — the unattended night it was written for is past.** §5 of the note is the run's own state, unit by unit. |
| [[Marathon 25-26 July and week plan]] | **v4**: all three rounds folded; anchors measured green; Track K, Track G pipeline, cleanup tracks, 14-issue dispositions | **closed — the 25–26 July marathon it governs has run.** Its own machine heartbeat reads 47 pull requests merged since GO (Mon 27 Jul 15:03). |
| [[Phase 2 handoff - Sunday + Monday]] | **The brief for the next thread**: day-1 closing numbers, the phase-2 mission with acceptance, non-negotiables, toolchain | **closed — the thread it briefed has run.** Day-1's closing numbers and the phase-2 acceptance list stay readable in the note. |
| [[Marathon progress board - the 25-26 July run]] | **The follow-along screen**: what every session is doing right now in plain language, what landed today with the number that proves it, what is queued, and whether anything is stuck | **closed — the run it followed is over.** Its overnight landing table is the record of what became real that night. |

**Not plans, and no longer indexed here.** The corner-shape try-out [[POC - corner shapes]], [[Proof — GUI tour, 25 July]] and [[Auke's review checklist]] now sit in `Archive\Reports and answers\`; [[Port completeness register]] and [[Contract inventory — the 9 API endpoints]] in `About the code\`; [[GitHub workflow - for Monday discussion]] in `Working now\`.

## How a plan works here

1. A plan starts as a **proposal**: a note in `Working now\Plans\`, a row in the live table with status *waiting on Auke*, and one sentence in the chat. Writing a plan is never permission to execute it (see [[Workflow]]).
2. On Auke's go-ahead the status becomes *running*, and the concrete steps become cards on the [[Task board]].
3. Finished phases get their result written into the plan note itself (what was built, what was measured), plus lines in [[Log]] and rows in [[Delivered]]. Status *done*, and the note moves to `Archive\Closed plans\`.
4. A plan that is overtaken keeps its note and gets status *dropped*, with one line on why. Nothing is deleted — the reasoning is the value.

Shape of a plan note: copy [[_Plan template]] (`Working now\Plans\_Plan template.md`).

## Statuses

**draft** (being written) · **waiting on Auke** (proposal delivered, no go-ahead) · **running** · **done** · **dropped**

The first three sit in the live table, **done** and **dropped** in the closed one.
