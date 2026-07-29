# Dossier — upstream `getTotalProduction_kWh` guard + the inert asset-flow categories
*One-pager for Auke's pre-select (card **A-04**). Sibling dossiers: [[Dossier — post-load RNG stream sharing]] · [[Dossier — Verbruik KPI scope-mix]] · [[Dossier - setCapacities_kW writes before validate]]. Status: open.*

## In one paragraph

Both findings are **upstream** problems — wrong or unfinished in the AnyLogic original — and both are **inert today, measured**. The guard bug is not in lux2 at all: `getTotalProduction_kWh` has **0 occurrences in `C:\dev\lux2\backend`**, because G3 deliberately did not port it. Upstream it exists once, in `zero_engine@main`, and has **0 callers in the whole Zenmo org**. The two new asset-flow categories *were* ported and sit in lux2 with **2 occurrences total in `backend\merged\src` — both of them the declaration line; 0 writes, 0 reads.** So no shipped number is wrong today under either finding, and no anchor can move under any option that keeps them inert. The decision is therefore almost entirely "what do we tell the team", not "what do we change". One genuinely new observation is in here: the two categories also have **no home in the frontend chart's category sets**, so even if upstream wires them tomorrow they would not render.

## Finding 1 — the production guard

### What is measured

**The method, upstream.** `zero_engine@main` · `_alp/Classes/Class.J_RapidRunData.java` **lines 778–785** (fetched read-only via `gh api`, 2026-07-25; introduced by `0861673`/`597b908`, 2026-07-06, Ate):

```java
public double getTotalProduction_kWh(OL_EnergyCarriers EC){
    if (this.activeConsumptionEnergyCarriers.contains(EC)) {          // <- 779: the wrong set
        return am_dailyAverageProductionAccumulators_kW.get(EC).getIntegral_kWh();
    }
    else { return 0; }
}
```

The guard tests the **consumption** carrier set; the body reads the **production** accumulator map. It should test `activeProductionEnergyCarriers` — which is exactly what the sibling method two lines above (`getTotalConsumption_kWh`, 770–777) does correctly for its own pair, and what `getTotalExport_kWh`/`getTotalImport_kWh` (819–834) do correctly with `activeEnergyCarriers`. So it is a single-word slip, not a design.

**What the wrong guard does, per carrier** — deduced from lux2's own copies of the two data structures, not from a run:

| carrier is… | guard | result |
| --- | --- | --- |
| in both sets | passes | **correct** |
| produced but not consumed | fails | **returns 0** instead of the real integral — silent under-report |
| consumed but not produced | passes | **NullPointerException** |

The third row is the sharp one. `J_RapidRunData.java:169` fills the production map with `am_dailyAverageProductionAccumulators_kW.createEmptyAccumulators(this.activeProductionEnergyCarriers, …)` — production carriers only — and `J_AccumulatorMap.get(key)` is a bare `accumulatorArray[key.ordinal()]` (`J_AccumulatorMap.java:52–54`), which returns **null** for any carrier that was never put in. Calling `.getIntegral_kWh()` on it throws. So for a consumption-only carrier the method does not return a wrong number; it crashes the request.

**Which carriers land where is unverified.** `OL_EnergyCarriers` has 6 literals (`ELECTRICITY, HEAT, METHANE, HYDROGEN, PETROLEUM_FUEL, IRON_POWDER`). From [[Verbruik definition dossier]] we know Bedrijventerrein imports methane (11 257,214 MWh) and petroleum (19 441,585 MWh), which makes those two consumption-side and — absent any methane/petroleum production asset — very likely *not* production carriers, i.e. the NPE row. That inference is **not measured**; the sets are assembled at load by ~40 `activeProductionEnergyCarriers.add(…)` / `activeConsumptionEnergyCarriers.add(…)` sites across the asset classes.

**Whether any shipped figure is wrong today: no — measured, and the reason is that nobody calls it.**

- lux2: `grep getTotalProduction_kWh C:\dev\lux2\backend` → **0 hits**. G3 U1 declined the port on purpose and said so in the PR (`C:\dev\lux2\lux2-vault\Log-sessions\g3.md`, lines 20 and 56).
- Upstream: GitHub code search `org:Zenmo` → **1 file for `getTotalProduction_kWh`** (its own definition) and **2 for the `getTotalProduction_MWh` wrapper** (the same definition plus `Holon-nationale-studie/Zero_Nationaal/Zero_Nationaal.alp`, a different model whose hit is a same-named method — **unverified** whether it resolves to this class). So inside the engine and its two UIs the method is dead code shipped ahead of its callers.
- The `/results` import/export KPIs do not go near it: `RapidRunSerializer.java:479` and `:484` call `getTotalImport_MWh`/`getTotalExport_MWh` behind *correct* external guards on the two sets.

**What run would settle the magnitude**, if we ever want the number rather than the reasoning: a test that loads both demo datasets and asserts the contents of `v_liveData.activeConsumptionEnergyCarriers` and `v_liveData.activeProductionEnergyCarriers` at model level. Both are public fields, so this needs **no engine edit** — one test class, one gate run (~1 m 20 s per G3's measurements). Not run here: another session owns the checkout and the exclusive merge slot.

### Why it is like this

Upstream refactor-in-progress. The 07-06 commits introduce a `_kWh`-first family (`getTotalConsumption/Production/Export/Import_kWh` plus `getAccumulatedAssetFlow_kWh`) with `_MWh` wrappers, and mark the old methods with `//Replace with '…'` comments. The intent is to replace `getTotalElectricityProduced_MWh()` and friends everywhere. The replacement never happened, so the new family is unused and the slip in one of its five members was never exercised. The same commits also swap `throw new RuntimeException` for `return 0` on inactive carriers — a real behaviour change, adjacent to this and **not** part of this dossier's option set.

### What it costs us today

- **Zero on every instrument.** Not in lux2, so no anchor, no balance, no KPI, no payload key touches it.
- **A landmine with a date on it.** The moment anyone ports the `_kWh` family — the natural thing to do when the `//Replace with` comments are honoured — the bug arrives with it. G3 recorded it; a note in a session log is a weaker guard than an issue on the code.
- **Nothing for the modelers yet**, but the day upstream starts calling it, a consumption-only carrier turns a results call into a stack trace inside `J_AccumulatorMap`, which points at the map and not at the guard.

## Finding 2 — the inert asset-flow categories

### What is measured

**The literals exist; nothing writes them.** `C:\dev\lux2\backend\merged\src\main\java\energy\lux\model\OL_AssetFlowCategories.java:31–32` — `hydrogenForTransport_kW`, `petroleumFuelForTransport_kW`, appended at ordinals 20 and 21, ordinals 0–19 unmoved. A grep over the whole of `C:\dev\lux2\backend\merged\src` returns **exactly 2 hits: those two declaration lines. Write count: 0. Read count: 0.**

**Why they stay empty, end to end.** The wiring that would fill them is present but never fed:

| step | where | state |
| --- | --- | --- |
| the two 9-arg constructors that take a category | `J_EAFuelVehicle.java:38` and `:41` | present, ported |
| the assignment | `J_EAFuelVehicle.java:57` `this.assetFlowCategory = assetFlowCategory` | present |
| the guarded emit | `J_EAFuelVehicle.java:66–67` `if (this.assetFlowCategory != null) assetFlowsMap.put(…)` | present |
| **the callers** | `HeadlessLoader.java:3287` (7-arg), `SliderEffects.java:827` (8-arg + boolean), `VehicleScenario.java:849` (8-arg + boolean) | **3 of 3 pass no category** → field stays null |
| activation | `J_AssetsMetaData.java:56–57` adds to `activeAssetFlows` only when the field is non-null | never fires |

`J_EAPetroleumFuelTractor.java:60–61` carries the same null-guarded emit and likewise never gets a category — a second inert consumer of the same wiring.

This is upstream's own state, faithfully reproduced: G3 U1 measured **0 of 11 upstream call sites** passing a category, and the port's `/results?dataset=businesspark` payload came out **byte-identical before and after** (`C:\dev\lux2\lux2-vault\Log-sessions\g3.md`, lines 52 and 62). Org-wide code search today still finds each literal in exactly **1 file** — `zero_engine/Zero_engine.alpx`, the OptionList itself.

**New here, and not previously recorded: the frontend would not render them either.** `C:\dev\lux2\frontend\src\lib\charts.ts:934–935` carries reconstructed NL labels ("Waterstof voor transport" / "Brandstof voor transport"), correctly marked as reconstructed. But the asset-flow chart draws from `ASSET_FLOW_ELECTRIC` (line 940) and splits consumption vs supply by `ASSET_FLOW_CONSUMPTION` (line 950), and **neither set contains either literal**. That is arguably right — fuel is not an electric flow — but it means the label is a dead end: if upstream wires the sender tomorrow, the two series still appear nowhere. Whichever chart they belong in is an open question, not a bug.

### Why it is like this

Upstream shipped the receiving half of a feature. `6b95330` (2026-07-06, Ate, PR #309) added the enum options and the `J_EAFuelVehicle` plumbing; `af006c2` fixed a parameter-name typo in it (`assetFlowCatagory`, a self-assignment that always left the field null — lux2 carries only the fixed final state). No commit followed that passes a category at a construction site. [[Strategy — LUX v2]] iron rule 1 says bug-compatible is correct until the team rules otherwise, and iron rule 2 says enum literal order is physics — which is why "just tidy the enum" is not free, and why the port appended rather than reordered.

*Context, not a decision:* the sibling enum change in the same batch, `OL_GridNodeType`'s `HVHV` **mid-inserted at index 5**, is the real ordinal hazard. It was ported verbatim and measured inert on four independent checks — see [[REMAKE_DELTA — engine]] and G3 U2. Nothing is open on it.

### What it costs us today

- **Zero on every instrument** — payload byte-identical, anchors bit-exact, 0 KPI diffs.
- **Two enum slots that look implemented and are not.** Anyone reading `OL_AssetFlowCategories` or the chart label map will reasonably assume hydrogen and petrol transport are covered. They are not — fuel vehicles contribute no asset-flow series at all, in lux2 *and* upstream.
- **A dead label pair** in `charts.ts`, per the chart-set finding above.

## Options (they can be answered separately)

### 1A — leave unported, record it and stop

*What changes:* nothing in code. One row in [[Port completeness register]] naming the file, the line and the reason, so it is greppable outside a session log.
*Owner:* us (documentation only). *AT:* ~15 min. *Risk:* the note is the only guard; a future `_kWh`-family port can still walk into it. *Anchor could move:* no.

### 1B — leave unported **and** flag it upstream

*What changes:* 1A plus an issue on **`Zenmo/zero_engine`** (the repo the file lives in; if issues are disabled there — unverified — then `Zenmo/lux2` labelled `upstream`). Title: *"`J_RapidRunData.getTotalProduction_kWh` guards on the consumption carrier set"*. Body, concretely: the file and lines (`_alp/Classes/Class.J_RapidRunData.java:778–785`); the one-word diff (`activeConsumptionEnergyCarriers` → `activeProductionEnergyCarriers`); the two failure modes with the reason for each (`createEmptyAccumulators` is fed the production set at line ~169, and `J_AccumulatorMap.get` is a bare ordinal lookup returning null, so a consumption-only carrier NPEs rather than returning a wrong number); the statement that it has **0 callers org-wide today**, so this is pre-emptive, not an incident; and the note that `getTotalConsumption_kWh` directly above it is correct, so only this one line needs touching.
*Owner:* upstream fixes; we write. *AT:* ~30 min. *Risk:* costs a little of the team's attention on something that is not hurting them. *Anchor could move:* no.

### 1C — port it now, with the guard corrected

*What changes:* the `_kWh` family lands in `J_RapidRunData.java` with `activeProductionEnergyCarriers` in the guard, a code comment stating the deliberate divergence from `zero_engine`, and a test asserting the carrier sets of both demo datasets (which also delivers the measurement Finding 1 currently lacks).
*Owner:* us — and that is the problem. *AT:* ~1 h plus a gate run. *Risk:* **not bug-compatible**. It is engine code under two-speed governance, it makes lux2 no longer diffable against upstream on this file, and it fixes something with no caller. Iron rule 1 puts this squarely with Erik/Ate. *Anchor could move:* no (dead code either way), and that is testable.

### 2A — leave the categories inert, record it and stop

*What changes:* nothing in code; one register row saying the two literals are declaration-only and why.
*Owner:* us (documentation). *AT:* ~15 min. *Risk:* the misleading-completeness cost stays. *Anchor could move:* no.

### 2B — leave inert, flag upstream, and close the frontend gap

*What changes:* 2A, plus an issue on **`Zenmo/zero_engine`**. Title: *"`hydrogenForTransport_kW` / `petroleumFuelForTransport_kW` have no sender — 0 call sites pass an `assetFlowCategory`"*. Body: the two literals at OptionList indices 20–21 (PR #309, `6b95330`); the receiving chain that is complete (`J_EAFuelVehicle` 9-arg constructors → field → null-guarded `assetFlowsMap.put`); the measurement that **0 of 11 upstream call sites and 3 of 3 lux2 call sites** use a category-bearing constructor, so `activeAssetFlows` can never contain either literal; the same for `J_EAPetroleumFuelTractor`; and one question — was the sender forgotten, or is it waiting on something? Plus, on our side, a decision (not a guess) about which chart the two belong in, and either adding them to the right set in `charts.ts` or removing the two dead labels.
*Owner:* upstream for the sender, us for the chart question. *AT:* ~1 h. *Risk:* the chart-set choice is a UI decision we should not make unilaterally either — it is a question for Ate as much as the sender is. *Anchor could move:* no (no engine file touched).

### 2C — wire the sender ourselves

*What changes:* the 3 `new J_EAFuelVehicle` sites (and the tractor) pass a category, activating 2 new asset-flow series; the chart sets and labels follow.
*Owner:* us. *AT:* ~1–2 h plus a gate run. *Risk:* **not bug-compatible** — it makes lux2 show chart series that upstream does not, and if upstream later wires it differently we diverge invisibly. *Anchor could move:* `assetFlowsMap` is a reporting channel, not a balance term, so no anchor move is expected — but the `/results` payload definitely changes (new `assetFlows` entries), and **the "no anchor move" expectation is unverified** without a gate run.

## Recommendation

**1B and 2B** — stated as opinion, with the counter-arguments kept in.

The facts push the same way in both cases: nothing measurable is wrong today, nobody is being hurt, and in both cases the missing half of the work sits in a repo we do not own. Writing it down where the owners will see it is the whole available action; doing it *for* them is the option that costs governance capital for zero instrument gain. 1B is also cheap insurance with a real trigger date — the `//Replace with` comments upstream are an active invitation to port that family, and the day someone accepts it, the guard comes along.

Counter-argument for 1C, so it is not left out: it is a one-word change, we would carry a test that measures something we currently only reason about, and "we knew and left it" reads badly if it ever bites. Counter-argument for 2C: a modeler looking at `OL_AssetFlowCategories` today sees two categories that imply hydrogen and petrol transport are reported, and they are not — leaving that gap open is a small, permanent trap for readers.

Counter-argument against *both* B options: they spend the team's attention on two non-incidents during a week when the team's attention is the scarce resource. If that is the binding constraint, 1A + 2A is defensible — provided the register rows actually get written, because a session log is not a place anyone greps.

The two answers are independent: 1B + 2A, or 1A + 2B, are both coherent.

## Auke's pre-select

**Answer (guard):** _(1A / 1B / 1C — type here)_

**Answer (categories):** _(2A / 2B / 2C — type here)_
