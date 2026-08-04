# Plan — GUI proven complete (dummy data declared)

*Status: **awaiting Auke's go** — nothing in this plan is carried out until he says go (see [[Prompt 1 — plan the GUI proven complete (dummy data declared)]]). · Written 25 Jul evening by Fable; all measurements are static reads of commit `317c645` by four read-only research agents (charts · map+filters · company screen · sliders+modules). Nothing was executed; runtime claims are marked as such. · Index: [[Plans]]*

---

## 1. What this is for

Auke's priority 1, his words: convince him the GUI works, **"including the stuff that you say cannot be built because some backend info is missing but that is apparently working in AnyLogic and should be working for us, taking well defined dummy data if need be."**

**Success =** after execution, every visible element of the five screens is in exactly one of three states — (i) **live on real engine data**, (ii) **live on declared demo data** (visible text badge, never colour-only), or (iii) **visibly blocked with a reason that is true today** — and a **proof note with a scripted, screenshotted browser tour per screen** shows it, numbers cross-checked against the engine, console clean. Auke's total involvement: **two sittings** (§9): one to read this plan and type six letters, one to read the proof note.

## 2. The headline the research forces

The prompt (and the LIVE board) describe ~50 blocked items waiting on missing backend data. The four research agents measured every one of them against `317c645`. The gap map changes shape:

1. **The money charts are not blocked.** 5 of the "6 unported engine modules" (tariffs-Enexis, taxes, CAPEX, OPEX, CO₂ factors) are **ported and serving today**: all four cost charts + CO₂ are `available: true` ([results.ts:104-120](../../frontend/src/lib/results.ts)) and render from live engine data (`RapidRunSerializer.java:736-1050`). The only genuinely unported module is the **EnergyCoop financial subsystem** (call sites commented out verbatim: `EnergyModel.java:415-430`, `EnergyCoop.java:639-647`) — and **no frontend chart references it**, so it blocks nothing visible. The board row "6 engine modules block financial charts" ([[Marathon progress board - the 25-26 July run]] §week-after) is **stale**.
2. **Most blocked items are one small real wire away, not a module away.** The engine already *knows* the energy label (`GridConnection.java:90`), own-driveway (`GCHouse.java:17`), owner-detail, and per-connection vehicle/EV lists; the company screen's "not ported" reasons for the scenario radio, heating radio and activate button are **stale — the functions are ported** (`CompanyScenario.java:153-315, :327, :388`; `SliderCatalog.java:591`). Real data beats dummy data on both cost and honesty for these.
3. **Dummy data is genuinely needed almost nowhere.** Under the recommended options below, the only *invented* values left on screen are the ones **already shipping today unbadged** (the vehicle sliders' made-up `0..500` range, hardcoded day-checkboxes — `CompanyCatalog.java:252,266,278`), and they get **replaced by real values or badged**.
4. **The GUI currently cannot even show what doesn't work.** The blocked-chart card is dead code (`ResultsPanel.svelte:733-743` unreachable), a wired chart (`apparaten`) is silently dropped by a 6-slot trim with only a console message (`results.ts:185-192`), two of the three "unwired" charts are in no selection list at all, and the honest counter `availableCount()` is imported nowhere (`results.ts:207`). **Proving the GUI works starts with repairing its honesty layer.**

So this plan delivers Auke's goal *more* literally than the prompt assumed: nearly everything he was told "cannot be built" gets built **real**, the few true gaps get declared demo data or a true blocked notice, and the proof tour shows the difference.

## 3. What we know (measured) — the true gap map

All file:line references measured on `317c645`, static read. AnyLogic-side content from the REMAKE_SPEC notes; where a spec carries no content it says **unverified** here.

### 3a. Charts (16 registry rows, `results.ts:64-121`)

| Item | AnyLogic shows | Engine state today | True gap | Treatment |
|---|---|---|---|---|
| `gto` (available:false) | bar chart: GTO afname/teruglevering, sum of individual peaks, collective peak, contracted GTV, kW (`RapidRunSerializer.java:218-222` Javadoc) | **already serialized** — 9 fields, coop-scope only, on `POST /coop` (`RapidRunSerializer.java:278-289`); model-scope emission missing | frontend type+builder+branch; model-scope key | **REAL** (unit B1+F1) |
| `gelijktijdigheid` (available:false) | electricity-balance-year: production, import, export, customerDelivery (faithfully 0), MWh (`:224-227`) | **already serialized** — 5 fields, coop-scope (`:291-299`) | same as gto | **REAL** (B1+F1) |
| `gespreksleidraad` (available:false) | content **unverified** — spec says only "1259-line restyle"; original source on disk: `C:\dev\lux-refactor\zero_results_UI-main\zero_results_UI-main\_alp\Agents\ChartGespreksLeidraad\Code\Functions.java` | zero engine hits repo-wide | unknown until the original is read | **READ-FIRST** → decision **F** (§8) |
| `apparaten` (available:true) | asset flows | serving | **unreachable**: silently trimmed at slot 7 (`results.ts:185-192`) | **REAL** — honest selection (F1) |
| 17th upstream type `GESPREKSLEIDRAAD_BEDRIJVEN` ("Leidraad bedrijven", REMAKE_SPEC UI_Results :105) | ENERGY member of the remake's chart menu | absent from lux2 registry entirely (0 hits) | registry row + same read-first as gespreksleidraad | with **F** |
| Money charts (capexOpex, connectionCosts, energyCosts, totalCosts, co2) | id. | **all live** (§2.1) | none for bedrijventerrein; woonwijk has no tariff sheet **faithfully** — the original supports only ENEXIS (`ResultsPanel.svelte:675-684`, `RapidRunSerializer.java:757-771`) | keep faithful → decision **D** |
| Blocked-state card + counter | remake shows a chart-blocker with reason (`f_activateChartBlocker`) | card exists but **dead code**; counter exported, unused | render them | **REAL** (F1) |

### 3b. Map overlays (8 rows, `overlays.ts:81-99` — 5 served, 3 blocked; counts confirmed)

| Item | AnyLogic shows | Engine state | True gap | Treatment |
|---|---|---|---|---|
| `ENERGY_LABEL` | worst label A–G per building (spec Zero_Interface shell :147) | **engine knows it**: `p_energyLabel` on every GC (`GridConnection.java:90`, loader fills it) | one `/results` key (`RapidRunSerializer.java:129-130` + `/scope` twin `:172-173`), ordinal bucket branch (`overlays.ts:212-236`), paint branch (`App.svelte:279-360`) | **REAL** (B1+F2) |
| `PARKING_TYPE` (eigen oprit) | private/public/unknown, houses only (spec :148) | **engine knows it**: `GCHouse.p_eigenOprit` (`GCHouse.java:17`), already load-bearing in `SliderCatalog.java:731-767` | same three sites | **REAL** (B1+F2) |
| `CUSTOM` | empty override hook **by design** ("OVERSCHRIJF DIT VELD", spec :149) | no data, by design | a project-supplied example fill | **EXAMPLE FILL with real data**: building year `bj` already sits in the static geojson feature props (`MapView.svelte:7`) → categorical buckets, labeled as example fill (F2) |

Implementation trap, stated so no unit trips over it: overlay ranks key on **static-geojson `pandid`**, not engine ids (`App.svelte:227-235`, `MapView.svelte:560`) — new overlays key the same way; migrating the map to engine polygons is **out of scope** (provisional endpoint, Erik's #2 ground).

### 3c. Selection filters (14 registry rows — 10 remake of which 5 blocked, 4 lux2-own; counts confirmed, `filters.ts:91-126`)

| Item | Needs | Engine state | Treatment |
|---|---|---|---|
| `DETAILED` / `NONDETAILED` | owner has survey data, boolean | engine knows `p_owner.p_detailedCompany`; `/results` doesn't serve it (`labels.ts:234`) | **REAL**: one key + facts/predicate (`filters.ts:96,108,145-168,335-350`) (B1+F3) |
| `HAS_TRANSPORT` | per-GC vehicle count | engine knows `c_vehicleAssets`; bulk key missing (`labels.ts:243`) | **REAL**: bulk count key (B1+F3) |
| `HAS_EV` | per-GC EV count | engine knows `c_electricVehicles` (upstream itself misses ghost-EVs — declared, stays declared) | **REAL** (B1+F3) |
| `SELECTED_NEIGHBORHOOD` | REGION GIS objects in `/geo` + per-GC region id + picker | loader parses GIS tokens (`HeadlessLoader.f_createGISObjectTokens`); woonwijk DB carries **2 neighbourhood rows** ([[Design note — recreating the project file (issues 3 + 7)]] :42); status labels already exist unused (`labels.ts:220-222`) | **REAL, the one medium filter** (B2+F3); falls back to stays-blocked if the DB rows lack polygons — declared in the unit's done-when |

### 3d. Company screen (43 controls confirmed: 13 wired, 30 disabled — `CompanyCatalog.java`, `TOTAL_CONTROLS=43:46`)

The 30 disabled, regrouped by what is *actually* missing (agent-verified, cross-checked against `CompanyCatalogTest.java:46-121`):

| Group | n | Truth today | Treatment |
|---|---|---|---|
| AnyLogic-IDE navigation (`button1/2/3`) | 3 | no web equivalent **exists** — permanent | **stays**, reason reworded from "blocked" to "permanent n.v.t." (F4) |
| Scenario radio `rb_scenariosPrivateUI` | 1 | reason **stale** — per-company scenario data + drivers ported (`J_scenario_Current.java:15`, `EnergyModel.java:252-253`, `CompanyScenario.java:327,:388`) | **REAL**: flip served + apply case (`CompanyCatalog.java:180-183, :345-361`) (B3) |
| Heating radio `rb_heatingTypePrivateUI` | 1 | reason **stale** — `f_setHeatingType` is a verbatim port building the five heat assets (`CompanyScenario.java:153-315`); option 5 "Custom" has **no enum member** — genuinely undefined | **REAL** for options 1–4; Custom stays disabled with true reason (B3) |
| Activate/pause `gr_GCisPausedScreenText` | 1 | reason **arguably stale** — `f_setActive` exists (`SliderCatalog.java:591`), `POST /company` *is* the per-GC write endpoint | **REAL**: apply case; `doc.active` already served (`CompanyCatalog.java:100`) (B3) |
| 9 vehicle sliders | 9 | setters **are ported** (`VehicleScenario.java:229,:407,:584`); blocked by a **standing policy**: 18 unbounded `while` loops, measured line-by-line (`:264…:718`); catalog lacks per-GC counts+bounds (preset fn exists, package-private: `f_setVehicleSliderPresets:185`); shipped range `0..500` is **invented, unbadged today** (`CompanyCatalog.java:252`) | decision **B** (§8): bounded-loop fix (recommended) or badge-and-keep-blocked (B4/E1) |
| Trip configurator (3 open-buttons + 8 checkboxes + 3 buttons + 1 editbox = 15) | 15 | writer **genuinely unported**: `f_confirmVehicleTripsConfiguration` / 7×24 pattern store, 0 hits; `POST /company` body is Number-only (`CatalogServer.java:291`); day-checkbox states hardcoded today (`:266-278`) | decision **C** (§8): verbatim port (recommended) / chrome-only / stays (E2) |

Plus two **false-wired** findings that the proof tour would have caught, fixed as real work (B3): `gr_simulateYearToCalculateKPIs` and `button_errorOK` are served:true but have **no on-screen affordance** — no simulate button (its label `labels.ts:294` is dead code) and no OK button on the refusal banner (`CompanyPanel.svelte:212-216`; `rejected` only clears on the next write).

### 3e. Slider catalog (29 of 38 rows confirmed; the 9 missing measured one by one)

| Missing slider | Truth today | Treatment |
|---|---|---|
| `company_gas_burner_pct`, `company_hybrid_heatpump_pct`, `company_heat_pump_pct`, `company_district_heating_pct` | setters **ported** (`SliderEffects.setHeatingSystems:460` + cases) | **REAL**: 4 catalog rows (E3) |
| `company_spread_charging` | setter ported **per-GC** (`SliderEffects.setChargingAttitude:930`); collection-wide row absent | **REAL**: 1 row over `allUtilityGCs` (E3) |
| `company_eboiler_pct` | **inert in the AnyLogic source itself** — ActionCode is `traceln("Slider doet nog niets!!")` (spike :372-379) | **faithful-disabled row**: visible, disabled, reason = the source's own truth. Needs `disabled` field on `SliderDef` (spike has it, lux2's doesn't — `SliderDef.java:17-33`) (E3) |
| `company_custom_heating_pct` | display-only in source; reader helper (`companyHeatingTypePct`) unported | **faithful-disabled row** + reader if cheap (E3) |
| `household_ht_district_heating`, `household_lt_district_heating` | setters exist **only in the spike** (`spike\…\SliderEffects.java:621,:631` + helpers `:645,:665`); LT checkbox has **no caption in the remake XML** (spec tabElectricity+tabHeating :156) | **small verbatim port** from spike + 2 checkbox rows; LT caption chosen via `labels.ts` and declared as a deviation (E4) |

### 3f. What is genuinely absent (no UI surface loses anything today)

- **EnergyCoop financial subsystem** (1 736-line `Functions.java` + ConnectionOwner's financial four): unported, call sites commented out verbatim; **no frontend element references it**. Goes to the master list (Prompt 4), stated in §10.
- **Liander/Stedin tariff sheets**: absent **upstream too** (shells don't implement the interface, `HeadlessLoader.java:604-625`). The woonwijk money-chart block is faithful; decision D offers a badged demo alternative.
- **GRIDNODE-scope connection/total costs**: blocked in the original itself (`RapidRunSerializer.java:758-763`).

## 4. Design rules that hold for every unit

1. **Real over dummy, always.** A gap is fed with dummy data only when the engine genuinely lacks the module *and* Auke picked it in §8. Everything else is wired real or stays visibly blocked with a **true** reason.
2. **Demo-data honesty, designed in**: every dummy-fed or example-filled element carries a visible **text badge** (wording = decision A) rendered by one shared `DemoBadge` component — **shape/label, never colour-only (Auke is colourblind)**. One frontend registry file lists every dummy-fed element: id, dataset file, per-value provenance comment, the swap path, and the tracking line. **The dummy must die by design**: a unit that wires the real feed must delete the registry row in the same commit; the registry file's row count is asserted in a test so a leftover dummy fails the build, not memory.
3. **Blocked-state honesty**: every remaining blocked element renders its reason **on screen** (no dead code paths, no console-only messages, no silent trims), and every reason string is re-verified against the code at execution time — three were measured stale this evening; stale reasons are bugs.
4. **i18n / PR #42 seam**: [PR #42](https://github.com/Zenmo/lux2/pull/42) is **Auke's own — hands off**. Execution starts after his go, which is also the natural moment #42 merges. Rule: **if #42 is merged**, new labels are ordinary new rows; **if #42 is still open**, all new rows go in one clearly-marked additive tail block at the end of `labels.ts` (zero edits to existing rows — nil conflict surface). Zero new hardcoded UI strings: each unit's done-when re-runs the [[Research - UI text management (NL-EN)]] grep and the count outside the table may not rise (baseline ≥345; chart bodies ~271–288 of it).
5. **Engine discipline**: serializer keys are **additive only**; no engine number moves; the frozen physics floor F1–F6 never moves. Every backend-touching unit gates on the full anchor net + a `/results` KPI snapshot diff (anchors are blind to serializer errors — the Zelfvoorziening bug is living proof). One unit (B4, if chosen) changes engine *behaviour* (loop bounds) — it is the only one, it is a declared deviation with its own red-proofed test, and it is one-word revertible.
6. **One owner per hot file**: all `RapidRunSerializer.java` keys land as **one unit (B1)** so parallel sessions never contend on the serializer; frontend units consume afterwards.
7. Screens stay registry/catalog-driven; builders work in isolated worktrees; nothing merges red; commit gates per [[Proposal — gate the commit, not the desk]] (`gate-commit` before PR, `wait-for-ci` before "done").

## 5. Units of execution

Order = demo-value-first within dependency order. **BE** = backend-touching (gate: build + full anchor net + `/results` snapshot diff + CI green on pushed head). **FE** = frontend-only (gate: `npm run build` 0 errors + `svelte-check` + live browser check). Every unit: commit+merge promptly, labels per rule 4, numbers in the PR body with sha.

| # | Unit | Contents | Kind | AT (est.) |
|---|---|---|---|---|
| **B1** | **All additive serializer keys** | `/results` + `/scope`: `energyLabel`, `eigenOprit`, `detailed`, `vehicleCount`, `evCount`; model-scope `gto` + `gelijktijdigheid` blocks; `/geo`: `regions[]` + per-GC `regionId` (falls back to omitting regions if the 2 DB rows lack polygons — declared) | BE | 45–75 min |
| **F1** | **Chart honesty + the two ready charts** | un-dead the blocked card, render `availableCount()`, honest >6-slot message (no silent drops), add `gto`+`gelijktijdigheid` types/builders/branches/ⓘ-entries, make `apparaten` reachable, add the `GESPREKSLEIDRAAD_BEDRIJVEN` registry row (blocked-honest until F-decision lands) | FE | 60–90 min |
| **F2** | **Overlays** | ENERGY_LABEL (9-class ordinal branch) + PARKING_TYPE (3-class) + CUSTOM example fill on real `bj` data, badge per decision A | FE | 45–75 min |
| **F3** | **Filters** | DETAILED / NONDETAILED / HAS_TRANSPORT / HAS_EV live; neighbourhood picker (map-click + `regions`) | FE | 60–90 min |
| **B3** | **Company screen real wiring** | scenario radio, heating radio (options 1–4; Custom declared), activate/pause apply cases; OK-button on refusal banner; simulate-year affordance; 3 stale reason strings die with their blocks | BE | 60–90 min |
| **B4** | **Vehicle sliders** *(decision B)* | bound the 18 replacement loops (iteration cap = fleet size + guard, declared deviation, red-proofed test), expose `f_setVehicleSliderPresets` bounds + per-GC counts in the catalog, enable the 9 sliders, delete the invented `0..500` | BE | 60–120 min |
| **B5** | **Trip configurator** *(decision C)* | verbatim port of `f_confirmVehicleTripsConfiguration` + pattern store, additive `POST /company` body key (provisional-marked, like `/geo`, pending Erik's #2), wire the 15 controls, day-checkbox state becomes real | BE | 60–120 min |
| **E3** | **Slider catalog rows** | `disabled` field on `SliderDef`; +4 company-heating rows, +`company_spread_charging`, +e-boiler & custom-heating faithful-disabled rows; `SliderCatalogTest` counts updated | BE | 45–75 min |
| **E4** | **District heating pair** | verbatim port of the 2 spike setters + helpers; 2 checkbox rows; LT caption declared | BE | 45–75 min |
| **F5** | **Demo-badge infrastructure** | `DemoBadge` component + dummy-registry file + row-count test + badge on anything decision A/B/C/D leaves dummy (under all-recommended: only the CUSTOM example fill label) | FE | 30–45 min |
| **P1** | **Proof tour** (§6) | scripted tour of all five screens against the live engine, screenshot per step, one proof note | tour | 60–90 min |

Dependency spine: B1 → {F1, F2, F3} (pure FE after keys); F5 early (F2 needs the badge); B3/B4/B5/E3/E4 independent of B1 but **anchor-gated → max 2 concurrently** (4 with `--anchors-only`); P1 strictly last, after all merges, on `main`.

**Descope rule** (standing): any unit ≥2× its estimate → cut, mark its items blocked-honest with a true reason, log it. The plan still succeeds: success (§1) requires every element *accounted for*, not every element live.

## 6. The proof protocol — how "the GUI works" gets proven

One Opus session, after all units are merged, on `main`, engine + frontend via the one-command start (PR #33):

1. **Scripted tour, per screen** — a fixed table of steps: *what is clicked → which number/state must appear*. The numbers are pre-registered (from merged PR evidence, re-measured live during the tour): Saffier 302 = **1 073 MWh / 278,9 kW**; Heliotroopring 880 = **410 MWh / 106,5 kW**; rooftop PV 0→139 kWp ⇒ production 0→**149 MWh** and back-to-zero restores **exactly**; group-of-3 peak **1 164,9 kW** vs **1 233,6 kW** summed; self-sufficiency **30,40 %**; plus one registered number per newly-wired item (e.g. label-A count on the energy-label overlay vs a direct DB query).
2. **Screenshot per step**, saved to `lux2-vault\assets\proof-tour\<screen>\NN-<slug>.png` — following the A-01 precedent (`assets\remake\` un-gitignored so machine 2 syncs), declared in the note.
3. **Console-clean criterion**: 0 errors on load and 0 across the whole tour (warnings listed verbatim if any).
4. **Blocked-and-badged audit**: one tour step per remaining blocked element (its on-screen reason photographed), one per badged element (badge visible in the screenshot).
5. **i18n audit**: the rule-4 grep re-run; count may not exceed baseline; labels through the table = 238 + exactly the new rows, listed.
6. **Deliverable**: one note `Proof - GUI tour <date>.md` — per screen: steps, expected vs measured, screenshot links, the sha it ran on. Auke reads it (sitting 2) and can optionally re-click any step himself via the run script; nothing gates on him doing so.

## 7. Per-item dummy datasets — only where a decision selects them

Under recommended options (B1/C1/D1/F1) the app ends with **zero invented numbers** on screen; the only badge is the CUSTOM overlay's "example fill" label on real building-year data. The prompt's dummy-dataset column therefore materializes only under the non-recommended options, pre-defined so a later switch needs no new design:

| If chosen | Dataset (deterministic, committed as data, per-value provenance) |
|---|---|
| D2 (woonwijk demo tariffs) | copy of the committed Enexis-2025 constants (`J_GridOperatorTariffsEnexis_2025.java`), file `dummy/tariffs-woonwijk.ts`, every value commented `= Enexis 2025 <field>`; badge on both money charts; swap path: delete file + registry row when a real Liander sheet ever exists upstream |
| B (keep-blocked variant) | no dataset — the existing invented `0..500` range gets the badge + provenance comment instead of silently shipping |
| C2 (chrome-only) | day-pattern defaults as data with provenance `= remake XML defaults`; confirm stays blocked-with-reason |
| F2-dummy (gespreksleidraad) | only if the read-first step (decision F) finds the original needs unported data: a fixed narrative dataset quoting the original's own texts, badged; swap path registered |

## 8. Decisions for Auke — six letters, one sitting

*Type after **Answer:** below (any subset — every letter has a default that applies on a bare "go"). This note is the worksheet; per Prompt 1's single-file rule no board card or archive row exists yet — the conducting session files the card when this plan lands on [[Auke's board]].*

- **A — badge wording** for demo/example-filled elements. **A1 "DEMO DATA"** (recommended) · A2 "VOORBEELD" · A3 your own wording. *Default A1.*
- **B — the 9 vehicle sliders.** **B1 fix for real** (recommended): bound the 18 replacement loops (declared deviation, red-proofed test, anchors green, one-word revert), expose real counts+bounds, enable the sliders · B2 keep blocked, badge the invented range. *Default B1.*
- **C — the trip configurator (15 controls).** **C1 verbatim port** of the writer + real wiring (recommended) · C2 dialog chrome only, confirm blocked-with-reason · C3 keep all 15 blocked. *Default C1.*
- **D — woonwijk money charts.** **D1 keep the faithful block** (the original has no Liander/Stedin sheet either) (recommended) · D2 badged demo tariffs (§7). *Default D1.*
- **E — may demo-badged data appear in the Monday demo?** **E1 yes, badge visible** (recommended — under B1/C1/D1 almost nothing is badged anyway) · E2 no, blocked elements shown blocked instead. *Default E1.*
- **F — gespreksleidraad (+ its bedrijven twin).** **F1 read the original first; port it real if it derives from already-served data** (recommended) · F2 badged dummy narrative · F3 stays blocked with the visible card. *Default F1, automatic fallback F3 if the source needs unported data (declared in the unit log).*

**Answer:**

## 9. Estimates — AT, wall-clock, HT, lead time

Calibration: today's measured throughput ran **~5–8× faster** than plan estimates ([[Marathon progress board - the 25-26 July run]] §how-to-read-estimates); the unit numbers in §5 are already the calibrated ones, with the two least-precedented units (B4, B5) given the widest ranges. Plan-writing itself (this note): **~1,5 h AT** measured this evening, research agents included.

| Quantity | Estimate | Basis |
|---|---|---|
| **AT, total execution** | **≈ 8–13,5 h** (sum of §5; midpoint ≈ 10,5 h) | unit table §5 |
| **Wall-clock, 3 parallel Opus sessions** | **≈ 3,5–5 h** + P1 serial ≈ 1–1,5 h → **one long evening (~5–6,5 h)** | anchor mutex ≤2 BE units concurrently (4 with `--anchors-only`); FE units unconstrained |
| **Wall-clock, 1 session sequential** | ≈ 9–15 h → two days | fallback if no parallel capacity |
| **HT (Auke), total** | **≈ 50–85 min in exactly 2 sittings**: ① read this plan + type letters, 30–45 min · ② read the proof note (+ optional self-click), 20–40 min | §1, §6 |
| **Lead time** | dominated by Auke's two sittings, not by build time: **go tonight → proof note tomorrow**; each day of decision latency adds a day | property of the rhythm, not the work |

Honesty caveats: the ÷5 calibration extrapolates from ~6 h of measured marathon data, not a law; B4 and B5 have no measured precedent and are the least trustworthy numbers here; P1's screenshot tooling is unproven on this machine (browser screenshots exist from PR #17's session, so risk is low, not zero).

## 10. What this plan does NOT cover (stated per Prompt 1)

- **Real ports of the genuinely-missing engine subsystems** — EnergyCoop financials (no UI surface today), Liander/Stedin tariff sheets (absent upstream), GRIDNODE-scope costs (blocked in the original) → master-list ground ([[Prompt 4 — plan the seven-day master list]]).
- **The visual redesign** — "looks awful" is real and is **Prompt 3's ground** ([[Prompt 3 — plan the visual redesign]], card A-17); this plan proves *works*, not *pretty*. Confirmed by Auke in chat, 25 Jul evening.
- **The ≥345 hardcoded UI strings + server-side Dutch** — card **A-19**'s ground ([[Research - UI text management (NL-EN)]]); rule 4 only stops the count growing.
- **The 162-of-213 unported controls backlog** — the five screens' declared coverage stands; this plan completes the five screens' *surfaces*, not the old model's full control set.
- **Migrating the map to engine polygons** — provisional endpoint, reshaped under Erik's #2.

## 11. Hands-off list (identical across Prompts 1–4; this plan respects it)

- **[PR #42](https://github.com/Zenmo/lux2/pull/42) is Auke's own — hands off entirely.** `labels.ts` is its ground: rule 4 makes every label change additive-only, preferably after #42 merges; no unit rebases, merges or "fixes" it.
- **[PR #39](https://github.com/Zenmo/lux2/pull/39) and its loader files are Ate's to merge** — no unit above touches the loader split's files; B1's `/geo` additions live in `CatalogServer.java`, not in Ate's loader files (verified: the loader-split PR owns `HeadlessLoader` refactor files; if at execution time any B-unit's diff intersects #39's file list, that unit waits or excludes the file — checked in each BE unit's done-when).
- Issues #4, #9, #10, #13 (Ate) and #1, #2, #3, #5, #7 (Erik) stay theirs — the trip-config body key and `/geo` regions are marked provisional pending Erik's #2, as `/geo` already is.
- **No engine number moves** except via a lettered A-04 dossier answer; the frozen physics floor F1–F6 never moves. B4 is the single behaviour-touching unit and only lands under Auke's explicit letter B1.

## 12. Risks

| Risk | Likely? | What we do |
|---|---|---|
| A stale claim recurs — a "blocked" reason is again wrong at execution time | medium (3 found tonight) | every unit re-verifies its item's reason against code before building; reasons die with their blocks; P1 audits the rest |
| B4 loop-bounding changes behaviour beyond the pathological case | low | verbatim port + cap only; red-proofed test; anchors + snapshot; one-word revert; lands only under letter B1 |
| Serializer contention between parallel sessions | designed out | B1 is the single owner of `RapidRunSerializer.java`; FE units are read-only consumers |
| `/geo` regions: the 2 DB rows lack usable polygons | medium | B1's declared fallback: omit `regions[]`, F3 keeps the neighbourhood filter blocked-honest — plan still succeeds per §1 |
| #42 merges mid-execution and collides on `labels.ts` | low | additive-tail rule (rule 4): nil conflict surface either way |
| P1 finds a regression the unit gates missed | possible — that is its job | fix-forward as its own small unit, tour re-runs the failed steps; P1 is not on anyone's merge path |
| Proof screenshots bloat the vault | low | bounded set (~40–60 PNGs), one folder, listed in the note |

## 13. Decision

**Waiting on Auke's go.** Until then nothing in this plan is carried out. A bare "go" executes every default in §8 (A1 · B1 · C1 · D1 · E1 · F1). Any letters typed under **Answer:** in §8 override the defaults; everything else runs unattended, and the next thing Auke sees is the proof note.
