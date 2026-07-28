---

kanban-plugin: board

---

## Decide (answer or veto)

- [ ] **A-49 · Erik asks for changes of at most 1000 lines. Ours is 88,522 lines. How do we get back to reviewable?**
	Erik's interface description asks that the work arrive as small pull requests a person can read one by one — no more than about 1000 lines each. Our commits are already that size; our *pull requests* are not. Twelve of the 47 merged so far broke that guideline, and the branch we are working on now is **538 commits and 88,645 changed lines** ahead of the shared branch (437 files outside the vault), so the next pull request off it starts 88 times over the limit. **Since 28 Jul that branch is on GitHub**, so Erik and Ate can see it. Full reading: [[Evaluation - how much of Erik's API design is built]].
	**How do we get back to a base a reviewer can work from?**
	- **A** — one merge that catches up, labelled out loud as "not reviewable, this is the catch-up", after which the 1000-line rule holds for everything new. *(a few hours; honest, and the rule starts working tomorrow)* **← recommended**
	- **B** — replay the branch onto the shared one as themed slices that each can be read. *(days of machine time, and some of it may not split at all after the fact)*
	- **C** — leave it, and tell Erik the guideline does not apply to the rebuild. *(no work; he asked for this in writing, so it needs saying to his face)*
	**Answer nothing and nothing changes** — the branch keeps growing and the next pull request is unreadable.
- [ ] **A-48 · Two copies of the same Dutch-English word list sit in the vault — which one is the real one?**
	Two notes carry the same list of interface words with their translations: [[Worksheet - UI terms NL-EN]] (1087 rows) and [[Translations - all NL-EN pairs (best guess)]] (1079 rows). Type a better English into the wrong one and nothing warns you — the edit is simply never picked up.
	**Which sheet survives as the one you type into?**
	- **A** — keep [[Worksheet - UI terms NL-EN]] and retire the other. *(~15 min; right if that is the sheet the importer reads — [[How to change a word in the interface]] names it)* **← recommended**
	- **B** — keep [[Translations - all NL-EN pairs (best guess)]] and retire the other. *(~15 min; the sheet card A-16 handed you, 8 rows shorter than A's)*
	- **C** — keep both, knowingly, and accept that some edits land in the sheet nobody reads. *(no work)*
	**Answer nothing and nothing changes** — both sheets stay, and an edit typed into the wrong one keeps disappearing without a word.
- [ ] **A-45 · The flickering is fixed. Do you also want the ground to go dark at night, or not?**
	The flicker is gone: the map's background was being deleted and rebuilt eleven times a second, and it is now zero times. Measured, with what caused it: [[Plan - the simulation clock and the run button]] §2. One small thing is left over — while the sun rises or sets, the app re-tints the background map about nine times a second, which keeps the map redrawing ~55 times a second. That costs battery and can give a faint shimmer under the see-through panels.
	**How should the ground get dark at night?**
	- **A** — lay a dark pane over the map instead of re-tinting the map. *(1–2 h machine time; the map does no extra work at all, and the flat 3D blocks can finally go dark too)* **← recommended**
	- **B** — leave the ground bright around the clock; night shows only on the 3D+ roofs and in the sky. *(30 min; nothing can shimmer, but midnight looks like noon on the ground)*
	- **C** — leave it exactly as it is. *(no work; ~55 redraws a second through dawn and dusk)*
	**Answer nothing and nothing changes** — option C by default; the big flicker stays fixed either way.
- [ ] **A-46 · Do you want the running clock you had in AnyLogic, and how far should it reach?**
	You asked for it back: start on a chosen day, set a speed, and watch things move. The clock itself already exists and already drives the sun and the shadows; what is missing is a start moment, a speed, a home under **SCENARIO**, and a marker walking across the charts. One thing measured that decides the ceiling: the engine sends **totals only** for the 38 grid nodes and 227 connections — no time series — so cables lighting up as they overload cannot be built until the engine sends more. Detail: [[Plan - the simulation clock and the run button]] §3.
	**How far do you want it built?**
	- **A** — the map only: start day, speed, and the control moved under SCENARIO. *(4–6 h; sun, sky, ground and shadows walk through the day, charts stay still)*
	- **B** — the map **and** the charts: a marker that walks the net-balance chart across the year and the two week charts inside their week. *(8–13 h; the moment on the map is the moment in the graph — this is the version that gives the feel you described)* **← recommended**
	- **C** — not now. *(no work; the clock stays a play button in the top bar)*
	- **D** — B, plus ask Erik for a load profile per cable so the overloading can join later. *(same 8–13 h now; the cable part cannot start until he answers)*
	**Answer nothing and nothing changes** — the clock stays as it is today and this card waits.
- [ ] **A-47 · Shall the year stop recalculating by itself on the MAIN screen too, so you press play when you are ready?**
	**The bedrijfsscherm is already done** (27 Jul): you said it there, so it was built there. Changing a setting on that screen now only *queues* it — a band says how many settings are waiting and that the numbers below are out of date, and *Simuleer jaar voor KPI's* computes the whole lot in one run. This card is now only about the **main screen**, whose sliders still each start their own recalculation. **Measured: 11 to 16 seconds each.** Set three sliders one after another and that is three runs, two of them wasted. You asked for the grey banner **"Click here to compute a year"** with a play symbol to appear instead, and for the computing to start when you click it. The banner already exists with those exact words; it just has to become a button. Detail: [[Plan - the simulation clock and the run button]] §4.
	**Do we switch to computing only on your click?**
	- **A** — yes, and the scenario buttons (Toekomstplannen, Buurtbatterij, …) keep computing straight away, because that is one deliberate click and not a drag. *(3–5 h; the sliders you moved are marked so you can see which numbers are out of date)* **← recommended**
	- **B** — yes, for everything including the scenario buttons. *(same work; more consistent, but picking a scenario then needs two clicks)*
	- **C** — leave it as it is: every slider starts a recalculation on its own. *(no work)*
	**Answer nothing and nothing changes** — every slider keeps starting its own 11–16 second run.
- [ ] **A-41 · The Energie menu has 9 buttons where the original has 4 — do we keep them?**
	Under *Energie* the AnyLogic app shows four buttons; ours shows nine. Two of the extra five are charts AnyLogic knows and its demo project simply had switched off; three are ones we gave a button they never had. Full account, with what each one costs to undo: [[Analysis - where the results menu deviates from AnyLogic]].
	**Which menu do you want?**
	- **A** — leave it as it is: nine buttons, everything the engine can draw is reachable. *(no work; the menu stops matching the original)*
	Delete it!
	- **B** — keep the two AnyLogic already knows (Opslag, GTO), drop the three we invented (Balans, Apparaten, Gelijktijdigheid). *(~15 min; loses the per-device breakdown and the year balance chart — nothing else shows them)* **← recommended**
	- **C** — back to exactly the original four. *(~15 min; five working charts become unreachable)*
	**Answer nothing and nothing changes** — the menu stays as it is today, and this card waits.
- [ ] **A-42 · The chart menu is split over two rows because AnyLogic could only draw six buttons — do we drop that limit?**
	AnyLogic's menu had exactly six buttons because they were six shapes drawn on its canvas; it could not make a seventh while running. We copied that limit, and then built a second row underneath to reach the buttons the limit pushed out. In our app nothing stops a seventh button. Why it is written down: [[Analysis - where the results menu deviates from AnyLogic]] §2a.
	**Do you want one menu instead of two rows?**
	- **A** — drop the limit: one menu, every button equal, wrapping to a second line when it needs to. *(~15 min; no chart or number changes)* **← recommended**
	- **B** — leave it: six buttons plus an indented second row, as today. *(no work; the split stays, and it only makes sense if you know the AnyLogic story)*
	- **C** — keep six and hide the rest again, like the original. *(~5 min; three working charts become unreachable — only sensible together with option C on A-41)*
	**Answer nothing and nothing changes** — the two rows stay.
- [ ] **A-43 · One helper script does nothing and explains nothing — throw it away?**
	The question "are all those little helper scripts needed, and is it written down what they do?" now has an answer on paper: [[Reference - the scripts in this repo]]. Of the 25 scripts we wrote, 24 are used by something and each opens with a comment saying why it exists; **one** does neither — a 39-line rough scan that nothing runs, has no explanation at the top, and whose one published number turned out eight times too high and was corrected long ago.
	**Do you want that one deleted?**
	- **A** — delete it. *(2 min; nothing runs it, so nothing can break, and the answer to Erik becomes "25 out of 25")* **← recommended**
	Delete it!
	- **B** — keep it, and write a header on it saying it is a superseded rough estimate. *(10 min; the toolbox keeps a file nobody will run)*
	**Answer nothing and nothing changes** — the file stays where it is and this card waits.

## Do

- [ ] **A-50 · Tomorrow's demo runs on this laptop — three things to do before the audience is looking (~3 min)**
	Checked on the laptop the night of 28 July, on branch `ui-remake-part2` (`8ce2b90`), with the app actually running: engine and interface both start, all nine result tabs open, both areas load, a slider really recomputes against the engine, and the browser console stayed at **0 errors** throughout. Full runbook, with every measured number: [[Demo runbook - tomorrow morning on the laptop]]. Start it with `C:\dev\lux2\start-lux.bat` — under a minute from double-click to a working screen, even from cold.
	**Rehearsed from cold** (both servers killed, Gradle daemon killed, then one double-click): **ready in 25.4 seconds**. Budget half a minute, not five.
	**Three things to do before you present:**
	1. **Open it tonight in the browser you will present from, and pre-warm both areas there.** Click Woonwijk once, then back to Bedrijventerrein, and leave it on Bedrijventerrein. The first Woonwijk click costs **6.8 seconds**; after that it is **8 milliseconds**. The app remembers your last area, theme and language **per browser**, so warming up in one browser does nothing for another — and whatever you leave it on tonight is what it opens with tomorrow.
	2. **Drive it with the scenario buttons, not the sliders.** One slider is a **13 to 17 second** recompute (measured three times: 17.0 / 13.6 / 13.3 s — the same thing card **A-47** records as 11–16 s). The screen shows a 2-pixel progress bar at the very top, which nobody sees from a metre away. If you do move a slider, say out loud what the engine is doing while it runs, and never move three in a row.
	3. **Open the map on the venue wifi and pan over the area once.** The basemap tiles are the only thing in the whole demo that comes off the internet (CARTO and PDOK). Everything else — engine, interface, all overlays, all fonts — is local. Without network the map does not hang; you get the buildings, cables and congestion drawn on a flat colour instead of on a street map or aerial photo.
	**Two buttons say "nog niet gebouwd" and will show a not-built panel: *Live simulatie* and *Alle energiedragers*.** Don't click them in front of the room.
	**Nothing here is waiting on an answer from you** — this card is a checklist, tick it off after the demo.
- [ ] **A-17 · The taste pass — open the screens and say what you don't like (~30–45 min). That is the only part of this card still waiting on you.**
	**Achieved, written down instead of retold here**: the whole weekend with its numbers is [[Monday update - the weekend in numbers]]; the before/after with pictures is [[Demo - Svelte in the AnyLogic order]]. One line of it: the five screens now sit where the original puts them, behind the same clicks, in its measured colours and its own two fonts — and your first round of seven corrections has already landed.
	**Waiting on you**: look, and say what you don't like. Every remark becomes a to-do item a session picks up; nothing is blocked while you don't.
- [ ] **A-03 · Look at the finished screens whenever you feel like it, and say what you don't like** — anything you dislike gets written down as a to-do item on GitHub and picked up later by a session. Nothing waits for your reaction; it never blocks anyone.
- [ ] **A-02 · Tell the team the Obsidian notes exist** — [[About this vault]] is written for them; it can ride along in Monday's presentation.
- [ ] **A-04 · Four small "leave it or fix it" choices, plus the Kotlin middle-layer decision** (~1 h) — each of the four is a one-page write-up ending in a question; you type one letter under **Answer:** at the bottom. **Important: not one of the four changes a single calculated number.** They are choices about behaviour and presentation, not repairs of a wrong sum.
	1. [[Dossier - post-load RNG stream sharing]] — **two people using the app at once share one pool of random numbers.** The model uses randomness in a few places, and today there is one pool for the whole program, so two datasets being calculated at the same time draw from it together and can nudge each other's results. → **A** leave it / **B** reset the pool on every change / **C** give each calculation its own pool. *Recommended: C.* Worth knowing: our own notes claimed sliders kept drawing from a running pool — that turned out to be wrong; the only real exposure is two datasets running side by side.
	2. [[Dossier - Verbruik KPI scope-mix]] — **one number on the results screen counts something different from its neighbours.** The *Verbruik* tile counts electricity only; Import, Export and Zelfvoorziening beside it count all energy, gas and fuel included. Read left to right the row looks like a sum, and it isn't. On this business park, 64% of the energy used is gas and fuel and never appears in the headline. → **A** make the whole row all-energy / **B** make the whole row electricity-only / **C** split into two labelled groups / **D** only change the labels. *Recommended: A.*
	3. [[Dossier - setCapacities_kW writes before validate]] — **a safety check that fires too late.** When something sets a grid connection to an impossible capacity, the code writes the bad number first and objects afterwards — so the objection stops the process but leaves the bad number sitting there. The route used by the company screen already checks before writing; three slider routes do not. → **A** leave it / **B** add the same check to the sliders / **C** rewrite the order inside the model. *Recommended: B.*
	4. [[Dossier - getTotalProduction_kWh guard + inert asset-flow categories]] — **two bugs in a shared library another team owns, neither of which we actually use.** One of the two functions was never even copied into our app; the other has nothing writing to it here. → report both to that team and move on. *Recommended: report them (option 1B + 2B).*
	5. **The Kotlin middle layer between the Java engine and the Svelte interface** — the research is done: [[Kotlin middleware - Track K research]]. It splits in two. The half that **agrees the names and shapes of the data on both sides** is sound and worth doing — Zenmo already runs exactly this pattern in production in lux-data-portal, most of it written by Erik; roughly 8–16 hours of AI build time. The half that **moves the app's logic into that layer** is really the design argument between Erik and Ate, not a weekend job. **Recommendation: do neither this weekend.** *If you say nothing: the research note simply goes to Erik on Monday.*
- [ ] **A-05 · Monday: debrief with Erik and Ate** — the weekend summary, plus the four choices above with your answers already marked. The fact that Claude sessions merged their own work all weekend is presented as **your** decision, for their agreement. Ate then starts reviewing the new code, as a fresh round with its own issue. **Something you asked to be said out loud (25 Jul): tell Ate plainly that we broke and then fixed his [PR #39](https://github.com/Zenmo/lux2/pull/39)** — a session split up one of the file-loading classes for his issue #10 and pushed a version that didn't compile, because four places still called the old name. GitHub's automatic checks caught it in 92 seconds, the shared main branch was never affected, and the branch has passed both checks ever since. Our mistake, not his — none of the 153 commits in this repository are his — and it is exactly why the extra pre-push checks now exist. Wording ready on the [[Task board]]. **Also from your "BCDE" answer (25 Jul): propose to Erik that the server sends fixed internal names instead of Dutch display text** — e.g. `CURRENT_SITUATION` rather than `"Huidige situatie"`. That makes server-supplied words translatable and removes code that silently breaks the day someone rewords the Dutch. His territory: issue [#2](https://github.com/Zenmo/lux2/issues/2). **Written out for him, 27 Jul: [[Engine requests - what the screens still need from the API]]** — the six things the screens still need from the server, each with the measurement, plus this proposal with its five exhibits and the measured proof that a reworded Dutch word silently breaks the Woonwijk scenarios. Hand him that note.
- [ ] **A-22 · Two laptop leftovers only you can do (~5 min, nothing is blocked by them)** — the laptop now builds and runs everything (the model loaded its 225 grid connections, the interface came up, no browser errors — see [[Log]]); **nothing needed installing**, Java and the GitHub command-line tool were already there. Two things need your hands: **(1)** run `gh auth login` in a normal PowerShell window — it opens a browser and gives you a one-time code. Without it, our helper scripts and anything touching GitHub issues or pull requests fail on the laptop (plain `git push` already works). **(2)** in an **administrator** PowerShell window run `Set-ExecutionPolicy -ExecutionPolicy RemoteSigned -Scope LocalMachine` — Windows currently blocks scripts, which means npm refuses to start in your own terminal windows. Claude sessions are unaffected; they run under their own setting. What to expect, click by click: [[Machine 2 setup]] steps 2 and 3.


## Waiting on others

- [ ] **A-06 · Erik's description of how the interface talks to the server** ([#2](https://github.com/Zenmo/lux2/issues/2)) — he writes it and hands it to you; we react afterwards. Issue #8 cannot be written until then, because what it asks for depends on what he specifies.
- [ ] **A-07 · The three issues assigned to you** [#14](https://github.com/Zenmo/lux2/issues/14) · [#12](https://github.com/Zenmo/lux2/issues/12) · [#8](https://github.com/Zenmo/lux2/issues/8) — all three handed to the weekend run; #8 waits on Erik (see above). Your part is reviewing the results on Monday.


## Done

- [x] **A-44 · CLOSED 27 Jul — you said "the discarding of the ID is the step that is wrong and should just be removed", and that is exactly what was done: the buildings colour in 3D+.** Switch on a data layer and every roof takes its own building's colour, the same colour the flat map gives that same building. **Measured in the running app, both areas, no errors in the browser: Woonwijk 384 of 384 roofs exactly right, Bedrijventerrein 141 of 141, none wrong.**
	**Your fallback is in too**, and it turned out to be needed in a different form than expected: the buildings the national service has no 3D shape for are **exactly** the ones it has no height for either (4 of 658 in the Woonwijk, 12 of 162 on the Bedrijventerrein — all new-build, permit granted or construction started, because the service reconstructs from a laser scan that does not exist yet). So a "block at its own height" can never apply to them; they now show as their flat outline instead of disappearing, and nothing is given an invented height.
	**Nothing was thrown away to get this**: the 3D model files are the same size with the same triangles; only the list of which building owns which stretch was added back. Drawing costs the same as before — the whole neighbourhood is still one pass.
	**One honest limit**: no human has looked at it. Screenshots of this map freeze in the machine's browser, so every number above is read out of the running app rather than seen. Worth a glance in the app on **`http://localhost:5175`** — switch to 3D+ and turn on a layer. The full account: [[Proposal - colouring the buildings in 3D+]].
- [x] **A-16 · CLOSED 27 Jul — your waiver is executed: the interface is English end to end.** You said *"fill in english for anything Dutch, even if you are unsure"*, and that is done: 818 more texts moved into the word list (261 → 1079 rows), best-guess English on every one. Walking the running app with the switch on **EN**, exactly **one** Dutch frontend text is left — the language switch's own tooltip, which is bilingual on purpose — plus **five** names the *engine* sends (Buurtbatterij, Bedrijven, Bedrijven met PV op dak, Besparing elektriciteitsverbruik, Curtailment opwek), which need a backend change, not a frontend one.
	The file you asked for: [[Translations - all NL-EN pairs (best guess)]] — all 1079 rows with key, Dutch, English and the screen each belongs to. **To fix a word: type a better English in that note and tell any session "ingest the term sheet".** Nothing else waits on you.
- [x] **A-35 · CLOSED 27 Jul — your corner is now the house shape: every box has round corners except the top-right one, which is truly square.** You picked **B** in chat: *"make all rectangles have round corners except of the top right corner that would be truly rectangular."* It is on `main` and you can see it on **`http://localhost:5175`** — no separate try-out port any more, this is simply how the app looks now.
	**What it covers**: panels, cards, buttons, the outlines of the choice lists you asked for by name, inputs, pop-ups, the map legend, the results screen and the company screen. Counted on the running app: **68 boxes** carry the new corner, **0** are left with a round top-right, in both the light and the dark theme, with no errors in the browser.
	**Two things deliberately keep their old shape** — say the word if you want either changed: **round things stay round** (the radio dots, the zoom button on the map, the round icon buttons — a square corner on a circle just looks broken), and **the tiny colour blocks in the legends stay as they are** (they are 9–16 pixels wide; a notch that small reads as a printing fault, and their shape is what tells the rows apart, which matters more than style).
	**One thing worth knowing**: boxes that are glued to the box above them — the tab strips and the panel hanging under them — have no free top-right corner to square, so they look the same as before. That is the shape working, not a miss.
	The four try-out branches and their ports are gone; the write-up stays in [[POC - corner shapes]]. Nothing waits on you.
- Older closed cards live in [[Board archive - cards Auke has closed]].




%% kanban:settings
```
{"kanban-plugin":"board","show-checkboxes":false,"lane-width":400,"full-list-lane-width":true}
```
%%