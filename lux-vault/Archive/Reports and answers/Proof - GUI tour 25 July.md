# Proof — GUI tour, 25 July

*The deliverable of [[Plan - GUI proven complete (dummy data declared)]], executed with the plan's defaults (A1 · B1 · C1 · D1 · E1 · F1). Everything below was **measured on this machine**, on commits `933ab2d` (backend) and `adac25b` (frontend), with the engine on :8080 and the UI on :5175, on **both** demo datasets. · Index: [[Plans]] · Output register: [[Delivered]]*

---

## 0. The one-paragraph answer

Every visible element of the five screens is now in exactly one of three states, and you can check which from the screen itself:

| State | How many | Where |
|---|---|---|
| **Live on real engine data** | 8 of 8 map layers · 13 of 14 filters · 15 of 17 charts · 40 of 43 company controls | everywhere |
| **Live on declared example data, with a visible text badge** | **1** element in the whole app | the CUSTOM map layer |
| **Visibly blocked, with a reason that is true today** | 3 company controls · 2 charts · 1 filter row's gate | on screen, in words |

Nothing is hidden, nothing is faked, and **no invented number ships**. The one badged element is painted from a real field of the real project data — the badge is there because *choosing* that field was our call, not the project's.

## 1. What the research got wrong, and what that changed

The plan predicted the shape of the gap. Three of its predictions did not survive contact with the code, and all three moved in the honest direction:

1. **The neighbourhood filter was expected to stay blocked** ("the 2 DB rows may lack usable polygons"). They do not lack polygons. What is missing is that `f_createGISRegions` keeps only its energy-total half headless and strips the GIS-object half as client-side — so the model carries **0 region objects** (measured), while the `NEIGHBOURHOODS` table carries a name, a centroid and a WKT polygon per row. The API layer reads those rows read-only, which is where the client-side half belongs, and touches no loader file. The filter is live.
2. **The district-heating pair was expected to need a port from the spike.** It does not. `f_setHeatingSystems` already handles `DISTRICTHEAT`, so the HT row is one ordinary row. **LT_DISTRICTHEAT is a different story**: `f_addHeatAsset` has no case for it *in the original either*, so operating that slider would remove a house's heating installation and build nothing back. It ships **visible and not operable**, with that sentence as its reason. Same for the company e-boiler, whose ActionCode in the source is literally a trace saying the slider does nothing.
3. **The heating radio was expected to go fully live.** Four of its five options did. The fifth, "Custom", has no case in `f_setHeatingType` — picking it would strip the heat installation. It is refused *inside* the live control, with a lock glyph and the reason in text.

**And one thing the plan called correctly and it mattered: the honesty layer itself was broken.** Four faults, each of which made a screen claim more coverage than it had:

- the blocked-chart card was **unreachable code** — no data-less chart was ever in a selection list, so the card that explains a gap could never render;
- a wired chart (`apparaten`) was **silently dropped** by the six-slot rule with only a console message;
- `availableCount()` was exported and **imported nowhere**;
- three map layers **stayed greyed out after their data landed**, because the strip hardcoded `enabled: false` for any layer outside the project's fallback list.

Proving the GUI works had to start there. It did.

## 2. The tour — what was clicked, what appeared

Every row was performed in the browser against the live engine. "Cross-check" = the same quantity read straight off the engine's own API, independently.

### 2a. Kaart — the three layers that could not be built

| Clicked | Appeared | Cross-check |
|---|---|---|
| Layer **Energielabel** | legend A–G, each class with its **rank number** drawn on the building, plus a separate "onbekend" row | engine, woonwijk: **416 A · 12 C · 5 B · 2 G · 2 E · 1 F · 1 D · 272 unknown** — 7 distinct labels, all painted |
| Layer **Parkeertype** | 3 classes: eigen oprit / openbaar parkeren / geen woning | engine, woonwijk: **372 own driveway · 333 public · 14 not a house** |
| Layer **OVERSCHRIJF DIT VELD** | 5 building-year classes **plus the badge `⚠ DEMO DATA`** and, under it, the sentence naming the field it is painted from | the field is `bj` in the project's own building geojson |

Colour never carries the meaning: every class also has a rank number on the building, a growing outline width, and a legend row that spells the class out.

### 2b. Selectiescherm — four blocked filters and a picker

| Clicked | Selection count on screen | Cross-check against the engine |
|---|---|---|
| **Met bekende data** (bedrijventerrein) | **13** | 13 connections whose owner has survey data, of 225 |
| **+ Met voertuigen** (stacked) | **12** | 12 connections own vehicles — and all 12 are inside the 13 |
| **In de aangewezen 'buurt'** → *Dordtse Kil III* | **219** | `/geo` reports `connectionCount: 219` for that polygon |
| **Met EV** (woonwijk) | **32** | 32 connections own an EV |

The presence gates are per dataset and visibly so: **Woonhuizen** is off on the business park and **Met bekende data** is off on the woonwijk, because those datasets have none — the source's own rule, now measured off the data instead of hardcoded to "blocked".

Before picking a neighbourhood the filter does not filter: it shows the forced-click prompt *"Selecteer een buurt"*, which is the original's own behaviour for an interactive filter.

**Stated, not hidden:** AnyLogic decides which connection is in which neighbourhood with its own GIS runtime, which does not exist without AnyLogic. Membership here is a point-in-polygon test on the same boundary, and the panel says so under the picker.

### 2c. Resultaten — the honesty layer and two new charts

| Clicked | Appeared |
|---|---|
| header, Energie | **"9 van 11 met data"** next to the mode button — the honest counter, on screen for the first time |
| the six slot buttons | the original's own six |
| the row underneath | **"Past niet in de zes knoppen van het origineel"** + the five that fall out, so all 11 are reachable |
| **GTO** | GTO afname **3.438,7 kW** · som losse pieken **4.794,2 kW** over 225 aansluitingen · gelijktijdige piek **3.886,8 kW** · **winst door gelijktijdigheid 1.355,5 kW = 28,3 %** |
| **Gelijktijdigheid** | opwek/import/export/klantlevering, with the note that klantlevering is *faithfully* 0 because the engine only fills that counter on the live-step path |
| **Leidraad ○** | the blocked card, for the first time reachable: *"Gespreksleidraad — Deze grafiek heeft nog geen data"* with the true reason |

The six-slot rule itself is unchanged and still faithful — it decides the six header buttons. What changed is that what falls out of it is now on screen instead of in the console.

### 2d. Bedrijfsscherm — 13 of 43 controls → 40 of 43

Connection **1115** of the business park.

| Clicked | Appeared |
|---|---|
| the screen | **"40 van 43 knoppen van dit scherm werken; 3 staan uit met reden."** The 3 are the AnyLogic-IDE navigation buttons, which have no web equivalent and never will. |
| **Warmte** radio | five options; the fifth (**Custom**) disabled *inside* the live control, with a lock glyph and the reason in text |
| **Scenario** radio | three options, live |
| **Aansluiting pauzeren** | live, with the connection's real state next to it |
| **Simuleer jaar voor KPI's** | live — it had been `served: true` on the server with **nothing on screen to press** |

**The strongest single step of the tour.** The nine vehicle sliders shipped rendered-but-disabled with a hardcoded `0..500` range — an invented number, on screen, unbadged. Now:

| Slider | Range on screen | Where the range comes from |
|---|---|---|
| Auto's — Elektrisch | **7 … 40**, at 7 | `f_setCarSliderPresets` over this connection's own fleet |
| Auto's — Fossiele brandstof | **0 … 33**, at 13 | idem |
| Busjes — Fossiele brandstof | **0 … 50**, at 30 | `f_setVanSliderPresets` |
| Trucks — Fossiele brandstof | **0 … 40**, at 20 | `f_setTruckSliderPresets` |

Dragging **Auto's — Elektrisch from 7 to 20**, measured on screen:

| Quantity | Before | After |
|---|---|---|
| Fossiele auto's | 13 | **0** (all thirteen converted) |
| Verbruik | 2.592 MWh | **2.603 MWh** |
| Piek afname | 664,8 kW | **665,1 kW** |
| Zelfverbruik | 38 MWh | **39 MWh** |
| Import (alle dragers) | 7.222 MWh | **7.191 MWh** |

Nothing was refused and the loop guard stayed quiet. **These are the sliders that "could not be built".**

**The trip configurator**, same connection: opened for auto's (13 voertuigen), painted a commute week — 07:00 and 17:00, mirrored to all seven days by the source's own per-day rule — set 350 km/week, confirmed. The screen answered **"13 voertuigen kregen dit weekpatroon"** and the reset affordance appeared. Reset puts every vehicle back on its *original* trip tracker, never on a previous custom one (asserted in the test, not only clicked).

### 2e. Sliders (gebied) — seven catalog rows that were missing

Read off the running catalog, business park: `company_gas_burner_pct` **99,09 %** · `company_hybrid_heatpump_pct` **0,91 %** · `company_heat_pump_pct` 0 · `company_district_heating_pct` 0 · `company_spread_charging` 0 · plus the two read-only rows (`company_eboiler_pct`, `company_custom_heating_pct`) and the household HT/LT pair. Real readings, not placeholders.

## 3. The one badged element, and why the dummy cannot survive by accident

The register is `frontend/src/lib/demoData.ts` and it holds **exactly one row**: the CUSTOM map layer's example fill, with the field it reads, why it is not real engine output, and what has to happen for the row and its badge to be deleted.

The row count is asserted **at type level**, so adding a badged element without declaring it — or wiring one to real data and forgetting to delete its row — fails `npm run build`. Not a memo: a build error naming the file. No test runner was added to do it.

The badge is **text plus a warning glyph**. Strip every colour from the page and it still reads.

## 4. Gates — what was actually run

| Gate | Result |
|---|---|
| `gradlew :merged:test` (full suite) | **26 tests, 0 failures**, on `933ab2d` |
| the loop guard, **red-proofed** | drives a loop that never satisfies its own exit test; stops at exactly **36** iterations, the source's own worst case + 8, and reports it |
| the loop guard, green | a lawful run finishes with the guard untouched — it *cannot* fire on a correct call |
| the trip generator | 2 contiguous hours become **one** trip of 200 km, a single hour a second of 100 km, sum exactly the 300 km asked for; a trip running to the end of the week is closed |
| `svelte-check` | **163 files, 0 errors** |
| `vite build` | clean |
| console during the whole tour, both datasets | **0 errors** |

## 5. What is NOT proven here — read this part

- **No screenshots.** The plan asked for one per step. The browser pane is not displayed in this session, so the screenshot tool cannot composite a frame; it fails, it does not silently produce a blank. What stands in for them is the measured readout of every step above, each cross-checked against the engine's own API — and every step is re-clickable in a minute with `start-lux.bat`. This is the plan's §6.2 undelivered; say so out loud rather than let a missing folder pass as an oversight.
- **`wait-for-ci` was not run**, because nothing here is a PR for a teammate — both commits are on `main`. CI on `main` is the referee, as the working agreement says for self-merged work.
- **Two charts stay blocked** (`gespreksleidraad` and its bedrijven twin). Their source is not ported and is not in this repo, so what they show is not established. Decision F's automatic fallback applied: blocked with a visible card, nothing invented.
- **Three company controls stay blocked** — the AnyLogic-IDE navigation buttons. Permanent, not pending.
- **This proves *works*, not *pretty*.** "Looks awful" is [[Plan - visual redesign of the five screens]]'s ground (card A-20/A-17), untouched here.
- **Hands-off list respected**: [PR #42](https://github.com/Zenmo/lux2/pull/42) is Auke's — no existing `labels.ts` row was edited; every new string is an additive tail block, so a merge either way is a pure append. [PR #39](https://github.com/Zenmo/lux2/pull/39) is Ate's — no loader file it owns was touched, which is exactly why the neighbourhood polygons are read in the API layer instead of in `f_createGISRegions` where they would otherwise belong.

## 6. One deviation that changes engine behaviour, declared

**The vehicle-slider loop guard.** The nine sliders were blocked for a real reason: the eighteen replacement `while` loops of `f_set*VehicleSliders` read a local counter while looking their vehicle up in a collection — two sources of truth. When they disagree the loop either throws halfway through a conversion or never satisfies its exit test.

One guard per setter call now bounds all six of that call's loops, with a budget of `|target| + fleet + p_maxAddedVehicles + 8`. Every lawful iteration moves its counter one step toward the target, so a lawful call cannot exceed `max(target, fleet)` — strictly under the budget. **The guard cannot fire on a correct call; it fires only where the old code would have hung.** Twelve unchecked lookups break with a trace instead of throwing. Both are one-word revertible: make `tick()` return `true` and the original behaviour is back.

It is the only behaviour-touching change in this work, it lands only under decision **B1**, and it is red/green proved in `VehicleSlidersAndTripConfigTest`.
