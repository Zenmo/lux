# Auke's review checklist — marathon round 1 of 3

*Worksheet — tracked on [[Auke's board]]. Your adversarial pass over [[Strategy - LUX v2]] and [[Marathon 25-26 July and week plan]]. These ten are the decisions that are genuinely yours — where your answer changes what gets built. Everything not listed here I treat as mine to decide under the mandate. Type after **Answer:** or say it in chat; I process, then run round 2 (Fable adversarial) and round 3 (Opus executability) before anything executes.*

**Defaults-at-GO (so nothing waits on you)**: every question carries a recommendation, and **any question you leave unanswered at GO resolves to its recommendation**. This review is veto-style — read, strike what's wrong, ignore the rest. Ten answers are welcome; zero answers also work.

**How to attack this plan**: for each item, ask "what breaks, and who is upset, if the recommendation is wrong?" — that's the test I applied to order them.

## The decisions

- [ ] **Q1. "Step 2 to 4" reading.** I read it as the 23-July phase route: 2 = build/CI foundation, 3 = mechanical cleanup under the net, 4 = behavior choices (prepared, never executed this weekend). Alternative: steps 2–4 of the 13-step plan (build system → CI → parity dossiers). Both land on the same weekend work; the difference is whether **parity dossiers** (one page per open deviation, for Erik/Ate to rule on) are a required weekend deliverable. *Recommendation: phase-route reading, and produce the dossiers anyway Sunday — they cost ~1 h AT and unblock the Monday sign-off conversation.*
	- Answer: 
- [ ] **Q2. Cleanup before formal parity sign-off.** The old constitution gates cleanup on the sign-off (L9.2) that the 23-July docs still show open. The team asking for cleanup now effectively reorders that. Comment-reinstatement and bit-proven moves are behavior-preserving *by construction*, so I judge them safe to run this weekend — but it's a governance reordering only you can bless, and Erik/Ate should hear it Monday, not discover it. *Recommendation: proceed this weekend, mechanical-only; Monday's summary names it explicitly; Phase-4 behavior choices stay locked.*
	- Answer: 
- [ ] **Q3. Push model for the weekend.** Erik/Ate's draft process said "small PRs, Ate merges, nobody pushes to main." That was a concept for the old repo, and waiting on Ate kills the weekend. Options: (a) direct pushes to main all weekend; (b) **PR per unit, self-merged immediately** — same speed, but the review trail survives for the team to audit Monday; (c) one long-lived weekend branch, merged Monday (rejected: exactly the traffic jam you banned). *Recommendation: (b).*
	- Answer: 
- [ ] **Q4. Ate's and Erik's items.** #9 (folder naming — Ate assigned it to himself and wants AnyLogic-era wording), #4 (Lombok — Ate answered it himself), #1 (module split — Erik's design question). Doing a colleague's named work uninvited is the exact feather-ruffling of two weeks ago. *Recommendation: hands off all three; at most a proposal note each. Say so if you want them done anyway — with your name on the message to them, not mine.*
	- Answer: 
- [ ] **Q5. Remake-port priority order.** Plan says: main shell (slider menu + pages, chart menu, scenario buttons, big graph area) → clickable map + multi-GC picker → GC filter/groups → CompanyUI → hub configurator last (engine state weakest there). Reorder if you know what the team most wants to *see* Monday. *This is the "what makes them proud" knob — you know the room, I don't.*
	- Answer: 
- [ ] **Q6. Svelte, definitively.** Ate asked in #14 whether Erik had other ideas; Ate's own research says Svelte fits. Everything existing (design system, catalog frontend) is Svelte 5. *Recommendation: proceed in Svelte this weekend; if Erik reopens it Monday, the catalog-driven pattern makes the frontend the cheapest layer to swap anyway.*
	- Answer: 
- [ ] **Q7. UI language (choice C).** The remake is Dutch; #14 says "look alike as much as possible." *Recommendation: port Dutch verbatim + scripted string extraction as we go (every label through one table), so English/i18n later is a lookup swap, not a hunt. The extraction table is the cheap insurance.*
	- Answer: 
- [ ] **Q8. Formatter aggressiveness (issue #12).** Erik wants aggressive formatting *including reordering properties and methods*. Reordering hazards in this codebase are physics: enum literal order feeds `.ordinal()` indexing; field-initializer order can change construction; the plan therefore trials member-reordering OFF for model code, ON at most for provably-safe packages, anchors as the referee. This softens Erik's stated wish — he should hear why. *Recommendation: as stated; the trial package's before/after diff + green anchors is the evidence for Monday.*
	- Answer: 
- [ ] **Q9. Machine 2 + backup account logistics.** Plan assumes: machine 2 gets a clone + prepared session prompts, runs 1–2 Opus executor sessions on its own tracks (disjoint files), coordinates via origin. I can prepare everything; you do the physical login/start. Also: the backup 20x account — use from the start (max parallelism) or hold as overflow when the first account throttles? *Recommendation: hold as overflow; switching is cheap, juggling two identities from the start isn't.*
	- Answer: 
- [ ] **Q10. The two KPI discrepancies.** Zelfvoorziening 0% (engine says 54.94%) and Verbruik 17,087 vs 26,857 MWh. Almost certainly serializer/frontend definition issues, not physics — but they touch numbers the team reads. *Recommendation: fix Zelfvoorziening this weekend (visible bug, frontend-side), dossier the Verbruik definition question for the team instead of silently choosing a definition.*
	- Answer: 

## Also worth your eyes (no decision needed, but you're the one who'd spot an error)

- The **team reading** in [[Strategy - LUX v2]] ("The people, because they are the strategy") — I wrote it from the docs; you know the humans. Correct anything that's off, it steers tone all weekend.
- The **estimates table** — if Saturday's AT budget looks wrong against what you've seen the accounts actually deliver, say so; the descope rule (≥2× → cut, not push) depends on honest baselines.
- The claim **"lux2 runs without the survey fixture"** (Phase 0.1) — one line in today's backend log; if you know Erik dropped surveys deliberately, that changes 0.1 from "fix" to "ask Erik Monday".
- **The new-GUI reading** (plan §"The new GUI — what it actually is"): I understand #14 as *new AnyLogic interface code that was never ported* — 95+34 commits on the remake branches, superseding the old UI the port was built from, delta measured as interface-layer-only, engine claim to be verified mechanically (G0). If any part of that reading is wrong — say the remake also changed loader behavior you know about, or the old UI stays alive alongside — that correction reshapes Track G more than any Q1–Q10 answer.
