# Verbruik — definition dossier

*Status: measured, decision OPEN. Written by G3 (unit U0), 26 July 2026. Index: [[Plans]] · Plan: [[Marathon 25-26 July and week plan]] · Session log: `Log-sessions/g3.md`*

**This note takes no decision.** It measures why the frontend's headline "Verbruik" is a different number from the engine log's "Energy consumed", lists the options with their consequences, and stops there. Choosing between them is a behaviour choice for the team (Monday), not a weekend merge.

## 1. The two numbers, measured

Everything below is one measurement: **Bedrijventerrein · scenario "Huidige situatie" · with the 13-survey fixture in place**, `GET /results?dataset=businesspark`, 26 July 2026, engine `zero-headless-phase2`. 225 grid connections / 1491 energy assets — the same run that reproduces the bit-exact anchors (consumed 47786.55129723124 / produced 37983.879497671085).

| | Value (MWh) | JSON key | Engine expression |
|---|---:|---|---|
| Frontend KPI card **"Verbruik"** | **17 087,898575204716** | `kpis.totalElectricityConsumed_MWh` | `am_dailyAverageConsumptionAccumulators_kW.get(ELECTRICITY).getIntegral_MWh()` (`J_RapidRunData:792`) |
| Engine log **"Energy consumed"** | **47 786,55129723124** | `kpis.totalEnergyConsumed_MWh` | `acc_dailyAverageFinalEnergyConsumption_kW.getIntegral_MWh()` (`J_RapidRunData:800`) |
| Difference | 30 698,652722026524 | | |

So they are **not the same quantity measured differently — they are two different quantities**, both correct:

- "Verbruik" is **final consumption of the ELECTRICITY carrier only**.
- "Energy consumed" is **final consumption of ALL energy carriers** (electricity + methane + petroleum fuel + heat + hydrogen + iron powder).

Neither is a bug. The problem is that the frontend prints the first one under a label ("Verbruik") that the engine, the AnyLogic UI and every modeller reads as the second one.

## 2. The gap, reconciled to 1e-11 MWh

From the same run's per-carrier lines (engine log) and the `sankey` block:

| Carrier | Import (MWh) | Export (MWh) | Local production |
|---|---:|---:|---|
| ELECTRICITY | 2 560,8237766094453 | 23 456,804699075878 | yes (PV 12 841,577 + wind 25 142,302) |
| METHANE | 11 257,213972255517 | −0,0 | none |
| PETROLEUM_FUEL | 19 441,584549770996 | −0,0 | none |
| HEAT | 6,03e−15 | 7,23e−15 | none |
| HYDROGEN | 0,0 | −0,0 | none |

Methane and petroleum have no local production and no export, so for those two carriers *consumption = import*. That gives the arithmetic:

```
17 087,898575204716   electricity consumed  (the UI's "Verbruik")
+ 11 257,213972255517   methane   (= import)
+ 19 441,584549770996   petroleum (= import)
= 47 786,69709723123
−      0,14580000000001   Δ stored energy (battery/EV delta since start)
= 47 786,55129723124    engine "Energy consumed"   ✔ matches to 1,4e−11 MWh
```

Share of total final consumption: **electricity 35,76 % · methane 23,56 % · petroleum fuel 40,68 %** (the last two derived from import as argued above; they sum to 100,0003 %, the 0,0003 pp being the 0,1458 MWh stored-energy term, not chased further).

That 64 % non-electric share is the whole story: **this business park still burns most of its energy as gas and diesel, and the dashboard's headline "Verbruik" hides all of it.**

## 3. Where each number comes from in the ported code

| Layer | What it emits |
|---|---|
| `EnergyModel.f_calculateKPIs()` (`EnergyModel:672-700`) | sets `v_totalElectricityConsumed_MWh` **and** `v_totalEnergyConsumed_MWh`; the traceln block prints only the **energy** one |
| `RapidRunSerializer.modelKpis()` | emits **both**, as `totalElectricityConsumed_MWh` and `totalEnergyConsumed_MWh` — the API is complete |
| `frontend/src/lib/components/ResultsPanel.svelte` (kpiSummary card) | picks `totalElectricityConsumed_MWh` for "Verbruik" and `totalElectricityProduced_MWh` for "Productie", but `totalEnergyImport_MWh` / `totalEnergyExport_MWh` (**all carriers**) for "Import" / "Export" |

**The mixed row is the real defect, not the choice of carrier.** In one seven-card row the frontend today shows two electricity-scope numbers (Productie, Verbruik), two all-carrier numbers (Import, Export), one electricity-scope ratio (Zelfconsumptie), one all-carrier ratio (Zelfvoorziening, since U0) and one all-carrier check (Balanssluiting). Read left to right it looks like one balance; it is not. Concretely: Import 33 259,622 is *not* comparable with Verbruik 17 087,899 — the electricity import is 2 560,824.

## 4. What the AnyLogic original did

`zero_results_UI` · `ChartKPISummary/Code/Functions.java` · `f_setKPIs(I_EnergyData data)` — team-authored, the direct ancestor of this card row:

- `totalEnergyConsumption_MWh = data.getRapidRunData().getTotalEnergyConsumed_MWh()` — **all carriers**
- `totalImport_MWh` / `totalExport_MWh` — **all carriers**
- `production_MWh = getTotalEnergyProduced_MWh()` — **all carriers**
- and then an explicit **carrier split as four percentages**: `t_elecConsumption_pct`, `t_gasconsumption_pct`, `t_FFconsumption_pct`, `t_h2consumption_pct` — each carrier's `am_dailyAverageConsumptionAccumulators_kW` integral over the all-carrier total
- `KPIselfsufficiency_pct = getTotalEnergySelfConsumed_MWh() / totalEnergyConsumption_MWh * 100` — **all carriers**
- plus `t_totals` flipping the unit label between "Jaar totalen energie (MWh)" and "(GWh)" above 1000

So the original row is **internally consistent and all-carrier**, and it solved exactly this problem by printing the carrier split next to the total. The lux2 frontend inherited the totals but not the split, and swapped two of them to electricity.

*(The KPI-summary chart itself is deleted in the UI-remake — `showKPISummary` removed end-to-end, [[REMAKE_DELTA - interface]] §8/§11.6. Its *definitions* are still the contract for whatever the new shell shows; the remake removed a screen, not a meaning.)*

## 5. Options

No option is applied by this note.

**A — all-carrier row, faithful to `ChartKPISummary`.** Verbruik 47 786,551 · Productie 37 983,879 · Import 33 259,622 · Export 23 456,805 · Zelfvoorziening 30,40 %, plus the four carrier percentages as a sub-line (35,8 % / 23,6 % / 40,7 % / 0 %).
*For*: matches the AnyLogic card 1:1, matches the engine log 1:1, internally consistent, and it is the number that tells the honest story of a park that is 64 % fossil. *Against*: the current screens are an electricity dashboard (balance chart, load-duration curves, netbelasting are all electricity); the electricity headline disappears from the row.

**B — all-electricity row.** Verbruik 17 087,899 · Productie 37 983,879 · Import **2 560,824** · Export 23 456,805 · Zelfvoorziening **85,01 %** (= 14 527,075 / 17 087,899).
*For*: internally consistent, and it matches the charts underneath it. *Against*: three of the seven cards change value (Import −92 %, Zelfvoorziening 30,4 → 85,0 %); it silently drops 64 % of the area's energy; it no longer matches either the engine log or the AnyLogic card.

**C — two labelled groups: "Energie (alle dragers)" + "Elektriciteit".** The A set and the B set, each under its own heading.
*For*: nothing is lost, every number keeps its scope on screen, and it is the only option where the balance check and the charts each sit next to numbers they actually close against. *Against*: 12–14 cards instead of 7; needs a layout decision from the G4-① shell work.

**D — leave the values, fix only the labels.** Rename to "Verbruik elektriciteit" / "Productie elektriciteit" / "Import (alle dragers)" etc.
*For*: zero numeric change, zero risk, one commit. *Against*: keeps a row that cannot be read as a balance; postpones the real choice.

**What U0 already did (not a choice between A–D):** the "Zelfvoorziening" card was showing `individualSelfSufficiency_fr` = **1,19 %** (the sum of the *per-connection* behind-the-meter self-consumption over total electricity consumption) — a genuinely different metric that no AnyLogic card ever displayed. It now shows `modelSelfSufficiency_fr` = **30,40 %**, which is bit-identical to the engine log's "Energy selfsufficiency (via import calc): 30.3996178929886 %" and to `ChartKPISummary`'s `KPIselfsufficiency_pct`. That card carries the sub-label "over alle energiedragers" so its scope is visible while A–D is open.

## 6. Open item

The A/B/C/D choice is a behaviour choice on the current code and belongs on the Monday table with the four deviation dossiers, not in a weekend merge. This session deliberately does **not** put a card on [[Auke's board]] — the orchestrator session owns shared vault notes (plan §"Vault collision rule").

**Recommendation, stated as opinion:** **C** if the G4-① shell has room, **A** if the row must stay single — because `ChartKPISummary` is the team-authored contract and "Energy consumed" is what every modeller means by verbruik. **D** is the correct fallback if no one wants to spend the decision this week.

## 7. Provenance note on the numbers quoted in the marathon plan

The G3 prompt quotes the pair "UI Verbruik 17 087 (fixture-less) vs engine Energy consumed 26 857". Measured today **with** the fixture, UI Verbruik is 17 087,899 — i.e. the 17 087 figure reproduces exactly *with* the fixture, so the "fixture-less" label on it is doubtful. The 26 857 figure was not reproduced in this session (the fixture-less configuration was not run; the fixture is a shared file and other sessions' anchor runs depend on it). **Every number in this dossier is with-fixture and measured 26 July 2026.**
