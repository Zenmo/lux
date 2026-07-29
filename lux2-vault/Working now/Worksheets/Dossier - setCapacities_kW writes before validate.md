# Dossier — setCapacities_kW writes before it validates
*One-pager for Auke's pre-select (card **A-04**). Sibling dossiers: [[Dossier — post-load RNG stream sharing]] · [[Dossier — Verbruik KPI scope-mix]] · [[Dossier - getTotalProduction_kWh guard + inert asset-flow categories]]. Status: open.*

## In one paragraph

`J_ConnectionMetaData.setCapacities_kW` writes its three capacity fields first and throws its "contract can never be higher than physical" check afterwards. So a refused call has already mutated the connection: the impossible capacity is left sitting on it, and the parent-coop propagation that should follow is skipped — the coop totals no longer add up to their members. This is AnyLogic behaviour the port reproduces verbatim; it was found while building screen ④ (CompanyUI, PR #38) and screen ⑤ (hub configurator, PR #40) and is pinned by a test, so it cannot change silently. The `/company` endpoint already validates the whole batch before touching the model, so that route never reaches the wart. `POST /values` does **not** have that guard on its three capacity-writing sliders — that is the residual exposure. No anchor number depends on the current order.

## What is measured (the facts)

**The method.** `C:\dev\lux2\backend\merged\src\main\java\energy\lux\model\J_ConnectionMetaData.java`

| what | line(s) |
| --- | --- |
| delta for the coop adjustment computed from the old values | 47–48 |
| **the three fields are written** | **51–53** |
| `connectionSizeType` derived and written | 56–61 |
| **the validity check throws** — `"Contract capacities can never be higher than physical."` | **64–67** |
| parent-coop propagation (recursive, skipped when the throw fires) | 70–77 |

Read at commit `ed7021e` (2026-07-23, "Initial gradle project"): the file has **not been touched since the import**, so this is the ported original and not a mid-reformat state.

Two consequences of the order, both real: (1) after a refusal the getter returns the rejected value — the connection is left invalid; (2) the coop's cumulative contracted capacity is not updated, so parent and children disagree. The recursive coop call at line 75 passes `physical = max(delivery, feedin)`, so the coop-level call can never throw on its own — only the originating leaf call can.

**The pinning test.** `C:\dev\lux2\backend\merged\src\test\java\energy\lux\catalog\CompanyCatalogTest.java`

- `theEngineItselfCapsAContractAtThePhysicalCapacity` (lines 140–167) asserts the throw, asserts its message contains "never be higher than physical", and then — lines 155–156 — asserts that the connection **still carries `physical + 1`**, with the message "documents the write-then-check order of J_ConnectionMetaData.setCapacities_kW". It restores the old value afterwards, and checks that the two capacity sliders' `max` is the physical capacity.
- `anImpossibleCapacityIsRefusedBeforeTheModelIsTouchedAtAll` (lines 169–184) pins the guard: a batch containing one impossible capacity and one valid PV value throws `IllegalArgumentException` and **neither** value is applied.

So both the wart and the guard against it are instrumented. Backend gate at PR #40: **24 tests, 0 failures, 0 errors**.

**Who calls the setter.** 21 call sites in `backend\merged\src\main\java`:

| caller | sites | reachable from HTTP? | guarded? |
| --- | --- | --- | --- |
| `loader\HeadlessLoader.java` | 8 | no (load time only) | n/a — never refused today, or the anchors would not be green |
| `scenario\CompanyScenario.java` | 3 | no (applied at load) | n/a, same |
| `model\EnergyCoop.java` (595, 620), `model\GridConnection.java` (557, 609), `model\EnergyModel.java` (820) | 5 | indirectly, engine-internal | `physical = max(delivery, feedin)` by construction — cannot be refused |
| `model\J_ConnectionMetaData.java:75` | 1 | recursive coop propagation | same |
| `catalog\CompanyEffects.java:85` (`setGCCapacity`, line 66) | 1 | **yes — `POST /company`** | **yes** |
| `catalog\SliderEffects.java` 55, 81, 114 (`setPVOnLand`, `setWindTurbines`, `setGridBatteries`) | 3 | **yes — `POST /values`** | **no** |

**Does the API already protect callers?** Partly, and precisely this much:

- **`POST /company` — yes.** `CompanyCatalog.rejectImpossibleCapacities` (defined at lines 381–391, called at line 341, before any mutation) refuses anything outside `[0, physical]` for `sl_GCCapacityCompany` and `sl_GCCapacityCompany_Feedin`, all-or-nothing for the whole batch. `CatalogServer.handleCompany` maps that `IllegalArgumentException` to **400** (lines 302–303). Measured in PR #38: `POST {sl_GCCapacityCompany: 99999}` → 400, model untouched.
- **`POST /capacity-sharing` — not applicable.** The capacity-sharing path never calls this setter; shared capacity is added inside the getters (`getCurrentSharedDeliveryCapacity_kW`, lines 91–92). PR #40's validate-first wrapper (`IllegalStateException` → 400 `kind:"guard"`, capacity refusal → 422 `kind:"capacity"`, `CatalogServer` lines 396 and 420–424) guards a *different* engine refusal, `f_checkCapacitySharingContract`.
- **`POST /values` — no.** The three `SliderEffects` sites pass `(existing contracted delivery, newPower, newPower)`. If a slider-GC's contracted delivery is above the new power — e.g. a solar or wind slider driven down toward 0 on a connection whose delivery capacity is non-zero — the setter writes and then throws, leaving the connection with `feedin = physical = newPower` and the old delivery. The loader does allow such rows: `HeadlessLoader.setProductionCapacities` (lines 431–438) sets `delivery = contracted_delivery_capacity_kw` when the data has one, `0` when null. **Whether the shipped datasets actually contain such a row is unverified** — no test covers it and no session has measured it.

## Why it is like this (provenance)

Upstream AnyLogic code, ported character-for-character. [[Strategy — LUX v2]] iron rule 1: *"Bug-compatible is correct behavior until the team decides otherwise… Fixing any of these is a Phase 4 behavior choice, decided by Erik/Ate per case — never by an AI during cleanup."* The two sessions that met it therefore pinned it rather than fixed it, and pushed the validation up into the catalogue layer — the same bound the source's own slider enforces (`f_setGCCapacitySliderPresets`: max = the physical capacity). Session evidence: `C:\dev\lux2\lux2-vault\Log-sessions\g4-4-company.md` (line 66 and the 400 measurement) and `C:\dev\lux2\lux2-vault\Log-sessions\g4-5-ehub.md`.

## What it costs us today

- **Nothing on the anchors.** No load-path or run-path call is ever refused today — if one were, the run would abort and `BusinessparkAnchorTest` / `WoonwijkAnchorTest` would not be green. The order is unobservable except on a refused call.
- **One guard we must keep writing.** Every new endpoint that reaches the setter needs its own validate-first wrapper, and remembering that is a standing cost. `/company` has one; `/values` does not.
- **One live hole, size unverified.** The `/values` sliders described above. It is a wrong-state hole, not a crash: the request 500s (`sendError`), and the connection is left invalid for every later request in that session, because the server keeps one long-lived model.
- **Debuggability.** A stack trace here points at the setter, not at the caller that supplied the impossible triple.

## Options

### A — keep (bug-compatible), API keeps guarding

*What changes:* nothing. The wart stays, the pin stays, `/company` stays guarded, `/values` stays unguarded.
*AT:* 0. *Risk:* the `/values` hole stays open, unmeasured. *Anchor numbers:* unchanged. *Bug-compatible:* yes.

### B — keep the engine verbatim, close the hole at the API layer

*What changes:* the `rejectImpossibleCapacities` pattern is extended to the `/values` capacity sliders (or hoisted into one shared pre-check both catalogues call), plus a test that measures whether the hole is reachable in the shipped datasets at all. `J_ConnectionMetaData` is not touched; the pin at `CompanyCatalogTest:155` stays as it is.
*AT:* ~1–2 h including the measurement. *Risk:* low; the guard can only refuse requests the engine would refuse anyway. Guarding a *third* place is another thing to keep in sync. *Anchor numbers:* unchanged — no engine file is edited. *Bug-compatible:* yes.

### C — fix the setter: validate first, then write

*What changes:* the check at lines 64–67 moves above the writes at 51–53 in `J_ConnectionMetaData.java` (a ~5-line reorder). The pinned assertion at `CompanyCatalogTest:155–156` inverts — it would then assert the value did **not** move — and the two API guards become belt-and-braces rather than load-bearing.
*AT:* ~1 h including the test rewrite and a full gate run. *Risk:* this is engine code under two-speed governance; it is Erik's and Ate's call, not ours. The behaviour change is invisible except on a refused call — but "invisible in our datasets" is not "invisible in theirs", and the golden-master comparison cannot see it either, because a refusal aborts the run in both worlds. *Anchor numbers:* no move expected, and that expectation is testable by running the gate. *Bug-compatible:* **no** — this is a deliberate deviation from the AnyLogic source, and needs the team's decision under iron rule 1.

## Recommendation

**B**, with C proposed to Erik and Ate as a separate, tiny, clearly-labelled engine change rather than folded into any screen's work.

Reasoning, stated as opinion: the decision is cheap because nothing measurable moves under any option — no anchor, no balance, no KPI. What separates them is governance, not physics. B buys the actual safety (the `/values` hole) without spending the engine-change budget or the team's review time, and it is the option that keeps the port's promise intact. C is the better end state and the change is genuinely five lines, but it is exactly the kind of "obviously harmless" engine edit that iron rule 1 exists to keep out of AI hands; it should arrive as a one-paragraph proposal with the gate already run, not as a side effect. A is defensible only if we are willing to write down that the `/values` hole is accepted.

Counter-argument for C, so it is not left out: as long as the setter is wrong, every future endpoint author has to know about it. That is a real, compounding cost, and it is the argument the modelers will find persuasive if they ever hit the trace themselves.

## Auke's pre-select

**Answer:** _(A / B / C — type here)_
