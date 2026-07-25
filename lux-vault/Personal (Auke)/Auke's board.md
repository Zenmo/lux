---

kanban-plugin: board

---

## Decide (answer or veto)


## Do

- [ ] **A-17 · As soon as Claude thinks he is done with the screens: start actually redesigning them** (possibly with the help of Claude design) so they do not just have the same functionality but look the same (using the same fonts etc.) — your words, 25 Jul. *Two measured starting points: (1) screen 1 deliberately ships **LUX fonts instead of the remake's embedded fonts** — a rights question, declared as a deviation in [PR #17](https://github.com/Zenmo/lux2/pull/17), so "the same fonts" is a licence decision before it is a design one; (2) there are **no reference screenshots** of the AnyLogic remake yet (A-01's capture step), so "look the same" currently has no picture to be measured against — worth capturing before the redesign starts.*
- [ ] **A-16 · As soon as Claude thinks he is done with the screens: ask Claude to take all the steps needed to make the interface bilingual, including checking the translation myself** (your words, 25 Jul — noted as your call, not a Claude decision). *State of the seam, measured today: screen 1 puts **39 of 39** visible labels through the word list (`frontend\src\lib\i18n\labels.ts`) with the English column deliberately left empty, and every later screen inherits the same rule. So "bilingual" is: fill one column, add a language switch, re-check the screens — not a rebuild. Your translation check is the last step and needs no coding.* **DONE AND WAITING ON YOU, 25 Jul 16:22**: [PR #42](https://github.com/Zenmo/lux2/pull/42) — **238 of 238** rows translated, all **238 Dutch texts byte-identical**, 0 rows lost a placeholder/space/unit, 12 rows English-equals-Dutch on purpose (listed in the PR), NL/EN switch in the header. Your translation check is the last step and needs no coding. *If you did not ask a session for this, say so — the card was yours to trigger.* **The check now has an editing sheet in the vault (25 Jul): [[Worksheet - UI terms NL-EN]]** — all 238 rows side by side, grouped per screen; type over any cell, then tell a session *"ingest the term sheet"*. How an edit becomes production is spelled out at the top of the sheet.
- [ ] **A-03 · Batched taste-checks during the marathon** — post-merge, whenever it suits you; reactions become fix tickets, they block nothing.
- [ ] **A-02 · Tell the team about the vault** — [[About this vault]] is written for them; rides along in Monday's presentation.
- [ ] **A-04 · Dossier pre-selects + Track K decision point** (~1 h) — pre-mark your preferred options on the 4 deviation dossiers (keep-vs-fix on the current code), and take the Kotlin-middleware decision. *(Was "Sunday:" — dropped 25 Jul on your instruction: the Saturday/Sunday split was an artefact of the plan, not a constraint. Everything that can land today, lands today; Sunday is slack.)* **READY 25 Jul 16:30 — all four dossiers are written and waiting for one letter each** (type it after **Answer:** at the bottom of each; every one of them says in its own words that *no engine number moves under any option* — these are governance calls, not physics): [[Dossier - post-load RNG stream sharing]] (6 shared-stream call sites) · [[Dossier - Verbruik KPI scope-mix]] · [[Dossier - setCapacities_kW writes before validate]] · [[Dossier - getTotalProduction_kWh guard + inert asset-flow categories]] (0 hits in lux2, 0 callers anywhere). Each states the choice, the measured effect and a recommendation to tick or overrule.
	1. [[Dossier - post-load RNG stream sharing]] — A keep / B reseed per apply / C thread-local stream. *Recommended: C.* Finding worth knowing: the vault's own claim that slider-added hobs continue the random stream turned out **not to hold** — the only live exposure is two datasets sharing one static stream.
	2. [[Dossier - Verbruik KPI scope-mix]] — A all-carrier row / B all-electricity row / C two labelled groups / D labels only. *Recommended: A.* The tile is not wrong; the **row** is mixed (2 electricity tiles next to 3 all-carrier ones), and 64 % of this park's energy is invisible in the headline.
	3. [[Dossier - setCapacities_kW writes before validate]] — A keep / B extend the validate-first guard to `/values` / C reorder the setter. *Recommended: B.* `POST /company` is already guarded; three slider paths are not.
	4. [[Dossier - getTotalProduction_kWh guard + inert asset-flow categories]] — 1A/1B/1C for the guard, 2A/2B/2C for the categories. *Recommended: 1B + 2B (file two upstream issues).* Both problems sit in **`zero_engine`, a repo we do not own**; the buggy function was never ported to lux2 at all (0 hits), and the two new flow categories have 0 writers here.
	5. **Track K, the second half of this card** (two sessions editing the board at once merged this into the line above — untangled 25 Jul). **The research is in: [[Kotlin middleware - Track K research]]** — recommendation: *split it* — the KMP typed-DTO contract half is sound (Zenmo already runs the pattern in production in lux-data-portal, 302/394 commits by Erik; 8–16 h AT), the state/service half is Erik's #2 design; **do neither this weekend** (default if you skip: the note goes to Erik Monday).
- [ ] **A-05 · Monday: weekend debrief with Erik + Ate** — weekend summary + deviation dossiers with your pre-selects; self-merge presented as your decision for their ratification; Ate starts his review of the weekend's new code (a new iteration, its own issue). **Standing item you asked for (25 Jul): tell Ate explicitly that we broke and fixed his [#39](https://github.com/Zenmo/lux2/pull/39)** — the loader split for his issue #10 was pushed red (4 stale call sites, commit `676cc5c`), CI caught it in 92 s, `main` never touched, branch green on both jobs since (`f6a6f524`). Our mistake, not his (0 of 153 commits here are his); it is the reason the commit gates exist. Full wording ready on the [[Task board]].


## Waiting on others

- [ ] **A-06 · Erik's API implementation description** ([#2](https://github.com/Zenmo/lux2/issues/2)) — he writes it and hands it to you; then we react (#8 follows its shape).
- [ ] **A-07 · Your assigned issues** [#14](https://github.com/Zenmo/lux2/issues/14) · [#12](https://github.com/Zenmo/lux2/issues/12) · [#8](https://github.com/Zenmo/lux2/issues/8) — delegated to the marathon (Tracks G, A/C, and the #2 follow-up); your part is Monday's review of the results.


## Done

- [x] **A-18 · Tighten how a commit is checked before it leaves — you said "implement them all", done 25 Jul 17:45.** All six cures live, each red/green proved: `tools\gate-commit.sh` (**3 s** green on `main`, **6 s** red on the broken commit, same 4 errors CI found), `tools\gate-chain.sh` (**names the breaking commit itself**: 4/7, 9 commits in 10 s; 8/8 green in 19 s on the fixed chain), `tools\wait-for-ci.sh` (PR #39 **green on `f6a6f524`**: compile 3 m 11 s, anchors 7 m 22 s), `.githooks\post-commit` (leftover warning, ~0.1 s, cannot block a commit), plus the "done means green" and "every number names its sha" rules in [[Workflow]]. Running sessions untouched as you asked — compile-only gates, throwaway worktrees, nothing outside `main` written, rules apply only to units started after 17:45. Whose error it was, on the record: a **Claude session's** (0 of 153 commits in this repo are Ate's). Detail: [[Proposal - gate the commit, not the desk]]. **Side finding: PR #39 is now green on both jobs — ready for Ate.**
- [x] **A-08 · UNDERSTOOD — GO. Saturday 25 July, 11:30.** Your words, acknowledged: it is weekend, the team is gone, we are off to the races; **no waiting on anyone until we present the results Monday.** The heads-up is cancelled; the marathon is running: Phase 0 fixes landed, BP anchors re-confirmed exact at GO, first executor sessions launched. Everything lands as reviewable PRs for Monday.
- [x] **A-09 · Parity sign-off closed and buried** (25 Jul) — L9.2 formally signed off by you, Ate concurring on first look; recorded in [[Decision archive]]; his deeper review = new iteration on the weekend's new code, its own issue.
- [x] **A-10 · Two assumed readings confirmed** (25 Jul, ticked by you) — Q3: sessions self-merge, you merge nothing; Q8: formatter targets AnyLogic-derived ported code only. Both stand.
- [x] **A-11 · "Recreating the project file" reading confirmed** (25 Jul, ticked by you) — issues #3 + #7, served by the Monday design note.
- [x] **A-12 · Marathon round 1 done** (25 Jul) — all eleven questions answered; team section of [[Strategy - LUX v2]] rewritten by you and absorbed. Closes archive items B/C/E.
- [x] **A-13 · [[Workflow]] signed off** (25 Jul) — commit-and-merge mandate, questions-are-not-permissions, single-cockpit board.
- [x] **A-14 · Question A answered** (25 Jul) — vault stays in the repo, team gets told, personal area demarcated.
- [x] **A-01 · Optional accelerator block** (~1 h, whenever you surface — nothing gates on it) — **install guide ready: [[Machine 2 setup]]** (click by click; steps 1–9 ≈ 45–60 min, mostly downloads; step 10 is the optional AnyLogic part). Contents: machine-2 login + backup-account login on machine 2 + remake capture session (all three remake clones linked as AnyLogic libraries; screenshot every screen/tab/chart on the G4 list into `lux-vault\assets\remake\`; **abort after 30 min if the model won't open** — G5 falls back to spec honestly).
	Auke: it works like a charm.
- [x] **A-15 · Board set up as the single cockpit** (25 Jul) — everything you have to do lives here and nowhere else.




%% kanban:settings
```
{"kanban-plugin":"board","show-checkboxes":true,"lane-width":400,"full-list-lane-width":true}
```
%%