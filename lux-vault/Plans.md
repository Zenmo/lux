# Plans

*Every plan for this project as its own note in `Plans\`, indexed here. A plan lives here, not as a loose `*_PROMPT.md` or `*_RESULTS.md` in the repo root — that is exactly what the predecessor repo drowned in and what this vault exists to prevent.*

| Plan | What it covers | Status |
|---|---|---|
| [[POC - corner shapes]] | **Four live corner-style try-outs**: the trademark square-with-bottom-left-corner (port 5197) vs three one-square-corner variants — top-right (5198), top-left (5200), bottom-left (5201) — whole UI incl. choice-list outlines, on four never-merge branches | **delivered 26 Jul — waiting on Auke (card A-35, options A–F)**; nothing merges without the answer |
| [[Plan - UI remainder after the transposition]] | **Everything still open after the AnyLogic-order pass**, in three waves: wave 1 = buildable screens (period splits, CAPEX window, heatmap, dark theme, …) as a ~9-agent Opus swarm with a data-check gate per unit + the A-34 sun demo; wave 2 = the five engine-dependent gaps, written up for Erik on Monday; wave 3 = one translation batch, queued behind PR #42 | **RUNNING — Auke answered "Option A is go !!" 26 Jul late evening**; wave 0b in flight, the overnight swarm launches the moment it lands; morning report in [[Log]] + [[LIVE - marathon progress board]] |
| [[Plan - Svelte UI in the AnyLogic order]] | **The screen-reorder swarm**: 88 reference screenshots → atlas note, measured palette into the tokens, then 5 parallel zone agents put the existing Svelte screens in the original's order and click chains (fonts/colours adopted, web-native niceties kept), closing with a before/after demo note for Monday | **DONE 26 Jul ~19:00** — all 8 agents finished; 6 commits, integration `ca95ef9`, `gate-commit.sh` GREEN in 9 s, 8 screenshots of the running app, 0 console errors. Result: [[Demo - Svelte in the AnyLogic order]]. Left over on purpose: the dark theme did not get the measured palette (light first, plan §4), and 13 gaps are written down rather than built. Awaiting Auke’s taste pass (card A-17). |
| [[Architecture review - LUX v2 forward plan]] | **The full-muster review** (30 agents, 164 findings, 5 judges): stale-record corrections, the architecture layer by layer, seven arcs of concrete advice, the seven-day pick list (= Prompt 4's master list), Auke's two-sitting decision design | **sitting-1 GO 25 Jul 23:50 (A-21 "A")** — doc units delivered, build-touching rest queues behind wave-2; letters sitting open |
| [[Port completeness register]] | **The rebuilt truth of what is and isn't ported** (was a 16-line stub): per-layer verdict lines with file:line evidence, the #14 census as its §7, five record corrections (incl. C1 sliders already done, EnergyCoop finance dead upstream) | **delivered 26 Jul (`71a7f41`), measured on `77510dd`** — re-verify counts before building on them, the repo merges daily |
| [[Phase 2 handoff - Sunday + Monday]] | **The brief for the next thread**: day-1 closing numbers, the phase-2 mission with acceptance, non-negotiables, toolchain | **ACTIVE — open the next thread from this** |
| [[LIVE - marathon progress board]] | **The follow-along screen**: what every session is doing right now in plain language, what landed today with the number that proves it, what is queued, and whether anything is stuck | **LIVE — refreshed as things land** |
| [[Plan - GUI proven complete (dummy data declared)]] | **Prompt 1's plan, EXECUTED 25 Jul** with its own defaults (A1 - B1 - C1 - D1 - E1 - F1). Result and every measured number: [[Proof - GUI tour 25 July]] | **done** |
| [[Proof - GUI tour 25 July]] | **The proof**: what was clicked and what appeared, per screen, cross-checked against the engine; the four honesty-layer faults that were fixed first; what is deliberately NOT proven | **done - for Auke to read** |
| [[Plan - visual redesign of the five screens]] | **A-17's beauty pass, end to end**: measured baseline (104 hex / 49 inline styles / body font never loads), font letter F, reference letter R, units E0–E8 with AT, two-sitting structure for Auke | **GO 26 Jul (F2, R2+R3) — E0 done `6549ba7`, E1 merged `ecef7fa` (PR #56), E2–E5 running in parallel** |
| [[Plan - AnyLogic cleanup wave 2]] | **Prompt 2's plan**: 12 units (agents, carve-outs, over-long tail, javadoc, dead code, fixed-point CI job, provenance mode, Erik's compiler census) with a gate each, on the frozen floor F1–F6. Six lettered choices in its §1 | **RUNNING — GO 25 Jul 22:45** (all six letters take their recommendation; the laptop go `5abc65e` was superseded, not withdrawn) |
| [[Run plan - wave 2 unattended overnight]] | **How the above gets run while Auke sleeps**: 12 measured hiccups with a fix each, 10 standing rules, the value-first unit order, and the live runbook table a resumed session reads | **LIVE — §5 is the run's state; 4 of 10 units merged at 00:05** |
| [[Strategy - LUX v2]] | What v2 is for, where it stands (measured), the iron rules, architecture direction, what carries over from lux-refactor, the team (section in Auke's voice) | signed off; v3 edits in |
| [[Marathon 25-26 July and week plan]] | **v4**: all three rounds folded; anchors measured green; Track K, Track G pipeline, cleanup tracks, 14-issue dispositions | **RUNNING — GO Sat 26 Jul 11:30** |
| [[Proposal - gate the commit, not the desk]] | After the first red PR (#39): will the "checked the desk, shipped the box" mistake recur, and six candidate cures with measured wall-time costs | **done — all six implemented 25 Jul 17:45**, each red/green proved |
| [[Contract inventory - the 9 API endpoints]] | **The descriptive groundwork for Erik's API design (#2)**: every request/response key tree of the 9 `CatalogServer` endpoints — 245 distinct key names / 1 093 key paths, Java-side type, nullability and consuming frontend file per key, plus the error shapes. Neutral markdown, no schema language, no recommendation. Measured on `bc04574` | **delivered — groundwork for issue #2** |
| [[Auke's review checklist]] | Round-1 worksheet — all eleven questions (Q0–Q10) answered 25 Jul, folded into plan v3 | done (record) |
| [[GitHub workflow - for Monday discussion]] | **The push/CI-minutes topic for Monday's team debrief**: the measured 2,071-minute burn (52% was notes-only pushes), the two fixes already in (A-30 budget, A-31 checker), the interim push-nudge, and five open questions (vault placement, squash, cadence, private-vs-public, the standing commit-and-merge rule) — no position taken | **for Monday (A-05)** — discussion note, not an Auke action |

## How a plan works here

1. A plan starts as a **proposal**: a note in `Plans\`, a row in this table with status *waiting on Auke*, and one sentence in the chat. Writing a plan is never permission to execute it (see [[Workflow]]).
2. On Auke's go-ahead the status becomes *running*, and the concrete steps become cards on the [[Task board]].
3. Finished phases get their result written into the plan note itself (what was built, what was measured), plus lines in [[Log]] and rows in [[Delivered]]. Status *done*.
4. A plan that is overtaken keeps its note and gets status *dropped*, with one line on why. Nothing is deleted — the reasoning is the value.

Shape of a plan note: copy `Plans\_Plan template.md`.

## Statuses

**draft** (being written) · **waiting on Auke** (proposal delivered, no go-ahead) · **running** · **done** · **dropped**
