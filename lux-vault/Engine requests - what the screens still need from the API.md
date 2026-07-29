# Engine requests — what the screens still need from the API

*For Erik. Written 27 July 2026, riding along with his issue [#2](https://github.com/Zenmo/lux2/issues/2) (how the interface talks to the server). Every claim below names the commit or the source file it comes from — nothing here is an impression.*

## What this is

The overnight run of 26→27 July rebuilt the five screens in the AnyLogic original's own order. Where the original shows something and our engine serves the data, we built it. Where it does not, the house rule was: **an empty panel with the measured reason on it, never an invented number.** So the app now carries a handful of panels that say, in words, what the API would have to send for them to become real.

This note is that list, gathered in one place. Six asks, each one measured. Two items that were on the older gap list came **off** it while writing this — the data turned out to be served already; they are frontend work now, and they are named at the bottom so nobody re-raises them.

Sizes are marked **our estimate** throughout. They are a read of the code, not a commitment on Erik's behalf.

Where the panels sit and what they say: [[Demo - Svelte in the AnyLogic order]]. The run that produced them: [[Plan - UI remainder after the transposition]].

---

## 1 · Transport page 2 — the five vehicle-mix sliders

**What the user would see** — the left column's *Transport 2/2* page, with the original's "verhouding vrachtwagens / busjes" controls. Today it is an empty page with a sentence.

**What the API serves today** — measured against `GET /catalog` on the live engine (HTTP 200, 24.642 bytes), commit `334e228`: mobility serves **one** group, `mob_companies1`, with 2 controls. The second group is not missing from the contract — `mob_companies2` is already declared in `SliderCatalog.GROUP_ORDER` (`C:\dev\lux2\backend\merged\src\main\java\energy\lux\catalog\SliderCatalog.java` line 101, label *"Bedrijven — voertuigmix"*) and is empty only because the five vehicle sliders behind it are deliberately not exposed: the source's fleet-replacement while-loops can loop forever.

**What it would need to serve** — bound those loops, expose the five sliders in that group. Nothing else.

**How big the ask seems (our estimate)** — small, and it is the cheapest item on this list. The frontend needs **no change at all**: we verified the auto-replace wiring both ways by running the panel's own `pages` expression over the live payload — as served, mobility renders 2 pages with page 2 a placeholder; with `mob_companies2` spliced into the same payload, page 2 renders 5 live controls and the placeholder disappears by itself. The page fills itself the day the group lands. The risk is entirely in the unbounded loops, which is Erik's and Ate's call, not ours.

---

## 2 · The full-year series per connection, in time order

**What the user would see** — three things at once: the 12 months × 24 hours heatmap for **one** connection (the portal's "Bekijk heatmap" button), and the day/night and week/weekend splits for one connection, the same way the area screen now has them.

**What the API serves today** — measured on `GET /scope?type=gc&id=1133`, commits `c0d0f3c` + `008d9ca`: `netLoad.*.kW` comes as **2.000 points proved monotonically descending** — a sorted load-duration curve, so the time order is destroyed and month and hour cannot be recovered. That is deliberate, not a bug: `CURVE_MAX_POINTS = 2000` in `C:\dev\lux2\backend\merged\src\main\java\energy\lux\results\RapidRunSerializer.java` line 1329, and every one of the seven `netLoad` keys goes through the same downsampler. Alongside it, `/scope` serves `summerWeek` and `winterWeek` of 672 quarter-hours each — **2 of 52 weeks**. And `/results.gridConnections` is 226 rows of six yearly scalars, no series at all.

For the **area** the same quantity does arrive in time order — `yearBalance_kW`, 35.040 quarters at `timeStep_h` 0,25 — which is exactly why the area heatmap could be built and the per-connection one could not.

**What it would need to serve** — one extra key on `gcDetailMap`: the connection's own `am_totalBalanceAccumulators_kW.get(ELECTRICITY)` series, unsorted, same shape as the model's `yearBalance_kW`.

**How big the ask seems (our estimate)** — small on `/scope`, impossible on `/results`. The series already exists per connection in memory (every `J_RapidRunData` builds an electricity accumulator at `timeStep_h` resolution, `J_RapidRunData.java` lines 189-192). Serving it for **one** connection on demand costs roughly what the area's own year series costs — `/scope` is already a ~0.25 MB call. Serving it for **all** of them in the bulk payload is what the current design correctly refuses: 226 connections × 35.040 doubles. So: an on-demand key, not a payload change.

---

## 3 · CO2 per connection

**What the user would see** — the portal's whole *Duurzaamheid* tab. Today it is an empty panel saying the engine serves CO2 for the area only.

**What the API serves today** — `co2` is a model-scope root key on `/results` (`RapidRunSerializer.java` line 113): per active consumption carrier, 12 monthly kg values plus a year total. `gcDetailMap` has no `co2` key (`RapidRunSerializer.java` lines 186-209 — kpis, sankey, summerWeek, winterWeek, netLoad, costs, assetFlows).

**What it would need to serve** — the same block, per connection.

**How big the ask seems (our estimate)** — **the smallest on this list, and worth saying plainly: it looks like one line.** The private method that builds it, `co2Of(EnergyModel em, J_RapidRunData r)`, already takes a rapid-run data object as its argument and reads only `r.am_totalBalanceAccumulators_kW` and `r.assetsMetaData` — both of which `gcDetailMap` already has in hand as the per-connection `r`. So `m.put("co2", co2Of(em, r))` inside `gcDetailMap` appears to be the whole change. **Flagged as an estimate, not a claim**: we did not run it, and whether the per-carrier accumulators are populated the same way at connection scope as at model scope is Erik's to confirm. If they are, this panel goes live with a small frontend change and nothing else.

---

## 4 · The other carriers' profiles, and import/export per carrier per period

**What the user would see** — *Profielen → Alle energiedragers* (the stacked all-carriers profile the original draws), and the carrier split under *Totalen* for anything other than electricity.

**What the API serves today** — measured for commit `73ab233`: gas, diesel & petrol, heat and hydrogen arrive as **year totals only** (`sankey.import*_MWh`), plus monthly euro (12) and monthly kg CO2 (12). Only electricity carries a time series. Nothing sub-monthly to slice, so those panels print the reason instead of a chart.

**Worth knowing, and it changes the shape of the ask** — the engine does hold a series for every active carrier; the API simply never serves it. `J_RapidRunData` line 189 creates an accumulator for **every** active carrier with `hasTimeSeries = true` at a **24-hour** signal resolution, then overwrites electricity's with a `timeStep_h` one (line 191). With `arraySize = round(duration_h / signalResolution_h)` (`ZeroAccumulator.java` line 57), that is **365 daily points per carrier** against electricity's 35.040 quarters. The CO2 block already reads exactly those arrays.

**What it would need to serve** — those per-carrier daily arrays, at model scope and ideally per connection.

**How big the ask seems (our estimate)** — small to serve, and **the honest limit is in the resolution, not the plumbing**. At 365 daily points you can build: the all-carriers profile at day resolution, the summer/winter week split, week/weekend, and per month. You **cannot** build day/night — the sample *is* a day. So this one is worth a short conversation about which of those views is actually wanted before anyone writes code, rather than a straight yes.

---

## 5 · Two scenarios side by side

**What the user would see** — the portal's second result panel: the same tab set again, showing a second scenario next to the first. Today the tab set stands there, greyed out, with the sentence in it.

**What the API serves today** — one computed state per dataset. `CatalogServer.ModelSession` holds *"one loaded project: model + catalog + current scenario/applied-values, guarded by a per-session lock"* (`C:\dev\lux2\backend\merged\src\main\java\energy\lux\server\CatalogServer.java` line 81). Choosing a scenario **replaces** it: on the businesspark path `POST /values {scenario}` does a `freshLoad`, applies the scenario, swaps `s.em` and clears the applied values, the company baselines and the capacity-sharing contracts (lines 731-742). The one thing that survives, `companyBaselines`, is a snapshot of slider *ranges*, not of results (line 91).

**What it would need to serve** — a second computed state that can be read at the same time as the first: either a second loaded model, or a stored results snapshot per scenario that `/results` and `/scope` can be asked for by name.

**How big the ask seems (our estimate)** — **the largest item here, and the only one that is a lifecycle change rather than a serialization change.** A fresh load is measured at ~7–16 s in the server's own comment (`CatalogServer.java` line 810) plus the memory of a second full model. A snapshot route is likely cheaper but needs a decision about what a snapshot contains and how long it lives. Our read: this is a design question for issue #2, not a task — and it is the one item we would happily see answered "not now".

---

## 6 · The live simulation clock

**What the user would see** — *Profielen → Live simulatie*: the original's running clock, with the model advancing in front of you.

**What the API serves today** — nothing stepped. Every mutating request ends in exactly one `em.f_runRapidSimulation()` — a whole batched year (`CatalogServer.java` lines 314, 436, 481, 762, 816; the server's own package note says the same). There is no step, no tick, no partial-year read anywhere in the server or the app entry points.

**What it would need to serve** — a stepped or streamed run: some way to ask for the model's state at time *t*, or to be pushed states as it advances.

**How big the ask seems (our estimate)** — large, and possibly not worth it. This is the one panel where the honest answer may simply be "our app computes a year in one go, and that is a better product" — which is what the panel says today, in words. We are not asking for this one; it is listed so the list is complete and so nobody assumes it was forgotten.

---

## Two things that came OFF this list

Both were on the older gap list in [[Demo - Svelte in the AnyLogic order]]. Re-checking them against the code for this note showed the data is already served. They are frontend work now, and no ask goes to Erik.

- **Map building classes, "gedetailleerd bedrijf" vs "standaard".** The gap said our map data has no such class. It does: `detailed` is served per connection in both `/results.gridConnections[]` and `/scope` (`RapidRunSerializer.java` line 409, `gc.p_owner.p_detailedCompany`), the frontend filter already reads it live (`C:\dev\lux2\frontend\src\lib\filters.ts` lines 96-99), and the building polygons carry `conn_ids` to join on. The map simply paints every building in one fill. That is a painting decision on our side. *(One stale line to clean up while we are at it: the word-list row `filter.option.detailed.note` still says "/results serves no owner. Disabled until the backend sends it along" — superseded by `note2`.)*
- **The portal's period radio rows, "Hoogste afname" / "Laagste afname".** `/scope` already serves `summerWeek` and `winterWeek`, 672 quarter-hours each, and the area screen already maps exactly those two to those two words (`C:\dev\lux2\frontend\src\lib\components\ResultsPanel.svelte` line 131). The portal shows both weeks side by side instead of behind a radio — a layout choice, not a data gap. What genuinely is missing per connection is the *carrier* split (request 4) and the day/night and week/weekend splits (request 2).

---

## And one thing that is not a screen: send names, not Dutch

Auke's answer "BCDE" of 25 July included a proposal for Monday's debrief, and it belongs to issue #2 as much as anything above: **let the server send fixed internal names instead of Dutch display text** — `CURRENT_SITUATION` rather than `"Huidige situatie"`. Card **A-05** on his board carries it.

The overnight translation sweep produced five concrete exhibits for it. After 818 strings moved into the word list and the app was walked in English on nine screens, exactly **five** Dutch words were left visible — and all five come from the engine, so the frontend cannot fix them (commit `a2ab144`):

| Dutch the API sends | where it is written |
|---|---|
| **Buurtbatterij** | `SliderCatalog.java` line 560 — a scenario name in the businesspark list; also line 175, the slider label *"Buurtbatterij capaciteit"* |
| **Bedrijven** | `SliderCatalog.java` lines 82 and 86 — a slider-group label under Elektriciteit and under Warmte |
| **Bedrijven met PV op dak** | `SliderCatalog.java` line 354 — slider label |
| **Besparing elektriciteitsverbruik** | `SliderCatalog.java` line 362 — slider label |
| **Curtailment opwek** | `SliderCatalog.java` lines 330, 370, 457 — slider labels; also `CompanyCatalog.java` line 238, a checkbox |

Five is what is *visible*. The volume behind it is larger and worth knowing before deciding: `/catalog` carries **88** Dutch help texts (`InfoTexts.java`, one per info icon, verbatim from the UI remake including its typos), **32** slider definitions with Dutch labels and **9** tab/group label pairs (`SliderCatalog.java`), two scenario lists of 5 and 4 Dutch names, and **28** company controls with their own Dutch labels and sentences (`CompanyCatalog.java`). `InfoTexts.java` already carries the note *"Moves to the middle layer when Erik's design lands"* — so the file itself expects this conversation.

**The part that is not about translation.** The Dutch is not only displayed, it is the **protocol value**. The frontend sends the scenario name straight back: `POST /values {"scenario": "Buurtbatterij"}` → `BusinessparkScenario.applyScenario` switches on that literal string (`C:\dev\lux2\backend\merged\src\main\java\energy\lux\loader\BusinessparkScenario.java` lines 44-67). Reword the Dutch and the two datasets fail differently:

- **Businesspark: loud.** The switch's default branch throws (`BusinessparkScenario.java` line 66), so the request 500s. Recoverable — the throw happens before `s.em = fresh`, so the session keeps its old model.
- **Woonwijk: silent.** `SliderCatalog.applyScenario` looks the name up in a presets map (line 635); an unknown key returns null and nothing applies. `applyScenarioAssetActivation` then returns on its default branch (line 663). The user picks a scenario, gets no error, and the model does not move.

That silent path is the argument in one sentence: today, a Dutch wording change is a functional change to one of the two datasets, and nothing tells anyone.

*Auke's decision-note style applies to the ask itself: this is a proposal for Erik to accept, amend or refuse — not a change anyone is making. Nothing in this note has been built.*
