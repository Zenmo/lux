# Dossier — Verbruik KPI scope-mix

*One-pager for Auke's pre-select (card **A-04**). Sibling dossiers: [[Dossier — post-load RNG stream sharing]] · [[Dossier - setCapacities_kW writes before validate]] · [[Dossier - getTotalProduction_kWh guard + inert asset-flow categories]]. Supersedes [[Verbruik definition dossier]]. Status: open.*

## In one paragraph

The results screen's **Verbruik** tile shows electricity only; the engine's log line **"Energy consumed"** shows all energy carriers. Both numbers are correct and neither engine value is wrong — **no option below changes a single engine number.** This is a display-scope decision, not a bug fix. The reason it matters is not the tile on its own but the row it sits in: of the seven KPI tiles, two are electricity-scope (Productie, Verbruik), three are all-carrier (Import, Export, Zelfvoorziening), one is an electricity ratio (Zelfconsumptie) and one is an all-carrier check (Balanssluiting). Read left to right the row looks like a balance; it is not — Import 33 259,622 cannot be subtracted from Verbruik 17 087,899. On this business park the hidden part is large: **64 % of final energy is methane and petroleum fuel**, none of it visible in the headline.

## What is measured (the facts)

Measurement of record: **Bedrijventerrein · "Huidige situatie" · with the 13-survey fixture**, `GET /results?dataset=businesspark`, **Saturday 25 July 2026** (marathon day 1, G3 unit U0 — the source note mis-dates it 26 July; the merge that carries it, [PR #30](https://github.com/Zenmo/lux2/pull/30), is stamped 25 July), engine `zero-headless-phase2`, 225 grid connections / 1491 energy assets — the run that reproduces the bit-exact anchors (consumed 47786.55129723124 / produced 37983.879497671085).

| | MWh | JSON key | Engine expression |
|---|---:|---|---|
| UI tile **Verbruik** | **17 087,898575204716** | `kpis.totalElectricityConsumed_MWh` | `am_dailyAverageConsumptionAccumulators_kW.get(ELECTRICITY).getIntegral_MWh()` |
| Engine log **Energy consumed** | **47 786,55129723124** | `kpis.totalEnergyConsumed_MWh` | `acc_dailyAverageFinalEnergyConsumption_kW.getIntegral_MWh()` |
| Gap | 30 698,652722026524 | | |

Reconciled to 1,4e−11 MWh from the same run (methane and petroleum have no local production and no export, so for those carriers consumption = import):

```
17 087,898575204716   electricity consumed   (the UI's Verbruik)
+ 11 257,213972255517   methane   (= import)
+ 19 441,584549770996   petroleum (= import)
= 47 786,69709723123
−      0,14580000000001   Δ stored energy (battery/EV delta over the year)
= 47 786,55129723124    engine "Energy consumed"     matches
```

Carrier shares of final consumption: **electricity 35,76 % · methane 23,56 % · petroleum fuel 40,68 %** (heat/hydrogen ≈ 0; the 0,0003 pp overshoot is the stored-energy term).

**Code, both sides, file:line:**

- UI tile: `C:\dev\lux2\frontend\src\lib\components\ResultsPanel.svelte:343` — `value={fmtMWh(k.totalElectricityConsumed_MWh)}`; label key `results.kpi.consumption` = "Verbruik" (`C:\dev\lux2\frontend\src\lib\i18n\labels.ts:82`). Neighbours: `:344`/`:345` bind `totalEnergyImport_MWh` / `totalEnergyExport_MWh` (**all carriers**), `:342` binds `totalElectricityProduced_MWh` (electricity).
- Engine: `C:\dev\lux2\backend\merged\src\main\java\energy\lux\model\J_RapidRunData.java:782-783` (electricity) and `:791-792` (all carriers); both assigned at `C:\dev\lux2\backend\merged\src\main\java\energy\lux\model\EnergyModel.java:717` and `:720`; the log line is `EnergyModel.java:734` and prints the **all-carrier** one.
- Serializer emits **both**, so the API is already complete: `C:\dev\lux2\backend\merged\src\main\java\energy\lux\results\RapidRunSerializer.java:1255` and `:1260`.
- What the payload does **not** carry: per-carrier consumption in MWh. `sankeyOf` (`RapidRunSerializer.java:467-473`) serves per-carrier *import/export* only. A carrier-split sub-line therefore needs new (appended) serializer keys.

**The day-0 pair in [[Log]] is a different run.** The 25 July entry "Build verified: full stack starts and agrees with itself" records UI 17 087 vs engine 26 857 — that run was **without** the survey fixture (lux2 was then silently looking in an old `spike\fixtures\` path) and its other numbers differ too (production 37 759, import 12 102). The 26 857 figure has **not** been reproduced and is not reconciled here: doing so needs a fixture-less run, and this session did not start a server (another session owns the checkout). *Unverified hypothesis*: the survey fixture adds company gas/fuel demand, which lifts the all-carrier total from 26 857 to 47 787 while leaving electricity near 17 088. Not measured — do not quote it as fact.

**The Zelfvoorziening half of that day-0 entry is already fixed** — by G3 unit U0, not by any G4 screen (`lux2-vault\Log-sessions\g3.md:22-40`). The tile moved from `individualSelfSufficiency_fr` (1,19 %, a per-connection behind-the-meter sum that no AnyLogic card ever showed) to `modelSelfSufficiency_fr` (**30,40 %**, bit-identical to the engine's own "Energy selfsufficiency (via import calc)" line). This dossier is about Verbruik alone.

## Why it is like this (provenance)

The AnyLogic ancestor of this row — `zero_results_UI` · `ChartKPISummary/Code/Functions.java` · `f_setKPIs` — was **all-carrier and internally consistent**: consumption, production, import and export all from the `getTotalEnergy*` getters, self-sufficiency = `getTotalEnergySelfConsumed_MWh() / totalEnergyConsumption_MWh`, **plus an explicit carrier split as four percentages** (`t_elecConsumption_pct`, `t_gasconsumption_pct`, `t_FFconsumption_pct`, `t_h2consumption_pct`). The lux2 frontend inherited the totals but not the split, and swapped Productie and Verbruik to the electricity getters — plausibly because every chart the tiles sit above was electricity. That last assumption is only partly true today: of the six charts in the Energie mode, **Energie stromen (Sankey) is all-carrier**, and the CO₂ chart in Duurzaamheid is all-carrier too.

## What it costs us today

- One row that cannot be read as a balance. Concretely: Import 33 259,622 next to Verbruik 17 087,899, where electricity import is 2 560,824.
- The headline hides 64 % of the park's energy — the fossil part, which is the part a decarbonisation tool exists to show.
- The UI number does not match what any modeller reading the engine log calls verbruik, so every cross-check between screen and log costs a conversation.
- Mitigations already in place (they reduce the harm, they do not resolve it): the Zelfvoorziening tile carries the sub-label "over alle energiedragers" (`labels.ts:89`), and the chart-info text spells the scope mix out in Dutch (`C:\dev\lux2\frontend\src\lib\chartInfo.ts:19`) — that text names the dossier by its old title and needs updating whichever option wins.

## Options

**No engine number moves in any option.** All four are display-layer; the anchors (bit-exact backend tests) are untouched by construction. Where a serializer change is listed it is *append-only* — the G3-U0 precedent appended 3 keys with 13 existing keys unchanged and 0 other diffs.

### A — all-carrier row, faithful to `ChartKPISummary`

Verbruik would mean **final consumption of all energy carriers**: 47 786,551 · Productie 37 983,879 · Import 33 259,622 · Export 23 456,805 · Zelfvoorziening 30,40 %; ideally with the four carrier percentages as a sub-line (35,8 / 23,6 / 40,7 / 0).
**Code**: `ResultsPanel.svelte:342-343` bind `totalEnergy*` instead of `totalElectricity*`; labels unchanged. The carrier sub-line additionally needs ~6 appended keys in `modelKpis()` (per-carrier `getIntegral_MWh()` off `am_dailyAverageConsumptionAccumulators_kW`) plus a small sub-line component.
**Cost**: ~0,5 h AT without the split, ~2 h AT with it. **Risk**: low; two tiles change value on screen (Verbruik ×2,8, Productie ×1,0 — production is already almost all electricity).

### B — all-electricity row

Verbruik stays 17 087,899 and the *rest* moves to electricity: Import **2 560,824** · Export 23 456,805 · Zelfvoorziening **85,01 %** (= 14 527,075 / 17 087,899).
**Code**: `ResultsPanel.svelte:344-345` need electricity import/export, which `modelKpis()` does not serve — either read them from the model-scope `sankey` block (`importElectricity_MWh` / `exportElectricity_MWh`, available today) or append two clean keys; Zelfvoorziening needs an electricity variant (`totalElectricitySelfConsumed_MWh` is already served, so a frontend division suffices).
**Cost**: ~1–2 h AT. **Risk**: medium — Import drops 92 % and Zelfvoorziening moves 30,4 → 85,0 %, so anyone holding a screenshot sees a large unexplained change; it silently drops 64 % of the area's energy; and it still contradicts two of the visible charts (Sankey, CO₂), which stay all-carrier.

### C — two labelled groups: "Energie (alle dragers)" + "Elektriciteit"

Both sets, each under its own heading; every tile's scope is on screen.
**Code**: the A set plus the B set, so both of the above plus a layout decision in the G4-① shell (the KPI strip is one auto-fit grid at `ResultsPanel.svelte:341`); 12–14 tiles instead of 7.
**Cost**: ~3–5 h AT plus an HT layout call. **Risk**: low numerically, real on legibility — the strip already competes with the chart canvas for vertical space.

### D — leave every value, fix only the labels

Verbruik keeps meaning electricity and says so: "Verbruik elektriciteit", "Productie elektriciteit", "Import (alle dragers)", "Export (alle dragers)".
**Code**: four label strings in `labels.ts` (plus the `chartInfo.ts:19` text). Nothing else.
**Cost**: ~0,5 h AT, one commit. **Risk**: none numerically. **Against**: the row still cannot be read as a balance, the fossil 64 % stays invisible, and the decision is only postponed.

## Recommendation

Stated as opinion, not as a finding. **A** — with the carrier sub-line if the shell has room, without it if not. It restores the team-authored `ChartKPISummary` contract, it makes the headline agree with the engine log so screen-versus-log cross-checks stop costing a conversation, and it is the only option in which the headline shows the fossil share this park actually burns. **C** is strictly better on information and strictly worse on screen space; take it only if the G4-① shell wants a bigger strip anyway. **D** is the honest cheap fallback if nobody wants to spend this decision this week — it is not wrong, it just leaves the row unreadable as a balance. **B** is the weakest: it costs more than D, changes the most tile values, and still disagrees with two charts on the same screen.

## Auke's pre-select

**Answer:** _(A / B / C / D — type here)_
