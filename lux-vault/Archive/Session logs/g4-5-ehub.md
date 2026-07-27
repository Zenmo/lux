# G4-⑤ — energy-hub configurator (EHub mode, capacity sharing)

Session log. Worktree `C:\dev\lux2\.claude\worktrees\agent-a691beaccad27b7df`, branch `g4-5-ehub-configurator`.
Specs: `REMAKE_SPEC - tabMobility + tabEHub.md` §tabEHub (gr_hubSliders, gr_nfatoSettings, the OL_UIMode coupling),
`REMAKE_SPEC - UI_EnergyHub + UI_company + UI_Tabs + tabArea.md` §3 (UI_EnergyHub),
`REMAKE_DELTA - interface.md` §3d/§6.
**Not frontend-only**: this is the first screen session that adds a MUTATION endpoint to the engine, so the gate
is `npm run build` + svelte-check **plus** the full backend gate (anchors).

## Numbers

| | |
|---|---|
| Hub-configurator controls | **13 of the remake's 14 live**, 1 disabled-honest (`gr_scenarioLoadingButton`) |
| UI modes implemented | **5 of 7** (DEFAULT, FILTER + this session's EHUB, EHUBSELECTION, CAPACITY_SHARING_SELECTION) |
| Labels through the table | **78 new** (160 → **238** rows after the rebase on G4-④) — zero hardcoded UI strings added |
| Frontend build | exit 0, **2.69 s** vite + svelte-check **0 errors / 1 warning** (the known `ControlPanel.svelte:21`) |
| Backend gate | **16 tests, 0 failures** after the rebase on G4-④ (12 before + 4 new); anchors bit-identical both projects |
| Capacity actually moved, BP `1133 → 1115` | receiver **800 → 950 kW**, sender **400 → 250 kW** (±150 kW, 24 h window) |
| Collective vs sum for that pair | **900,5 kW** collective vs 954,8 kW (664,8 + 290,0) sum of the two peaks |
| Year totals after the contract | consumed **47786.55129723124** MWh — byte-identical to before (see "what a contract does not do") |
| New engine endpoint | `GET/POST /capacity-sharing` — 8th endpoint, first mutation with lasting state |
| Console errors during the live check | 0 |

## The first correction to the brief: /capacity-sharing did not exist

The session brief said "POST /capacity-sharing exists (GC-addressed, the first mutation endpoint)". Measured on
main before this session: **false.**

| measured | result |
|---|---|
| `createContext` calls in `CatalogServer.java` | 7 endpoints — `/catalog /values /results /scope /coop /geo /datasets`, no capacity-sharing |
| `POST http://localhost:8080/capacity-sharing` against the running engine | **HTTP 404** |
| `git log --all -S "capacity-sharing" -- backend/` | 0 commits |

What G3-U3b (PR #27) did land is the **wizard logic**: `energy.lux.catalog.CapacitySharingEffects`, a verbatim
port of `f_constructCapacitySharingArrays` / `f_checkCapacitySharingContract` / `f_setCapacitySharingContract`
and the remove-contracts ActionCode, with 5 JUnit tests. That code was complete and tested but had **no caller** —
there was no HTTP path to it. This session built the path.

## What was built

1. **`backend/…/catalog/CapacitySharingCatalog.java`** (new) — the 8 live `gr_nfatoSettings` controls AS DATA
   (id, kind, column, source label, min/max/step/default, unit), plus `capacityPicture(gc)`: what one connection's
   capacity looks like before and after sharing. So the modal renders from the engine, not from hardcoded markup
   (issue #5's constraint). Measured against the spec table: all 8 ranges match (`0/24/1/8`, `0/24/1/20`,
   `0/2000/10/100`, radio default 2 = Beide, checkbox init false).
2. **`GET/POST /capacity-sharing`** in `CatalogServer` — thin, additive, one handler. `GET` serves the control
   metadata + the contracts this session created + the engine's own `hasAnyCapacitySharingContract` flag.
   `POST {action:'create'|'clear'}` runs the ported wizard and **one** `f_runRapidSimulation`, and returns the
   fresh `/results` payload alongside the contract and the per-connection capacity picture.
3. **`frontend/src/lib/ehub.svelte.ts`** — the 14-row control registry (the coverage counter reads it), the
   `EHubState` store in the source's own vocabulary (`phase`, `tab`, `v_recievingGC`/`v_sendingGC` typos kept),
   `contractRequest()`, `validateContract()` and `pickCapacitySharingGc()` (= `f_checkGISRegion`).
4. **`EHubPanel.svelte`** (`gr_hubSliders`, state 1) and **`CapacitySharingModal.svelte`** (`gr_nfatoSettings`,
   state 2) — the 2-state configurator the spec describes, switched by `f_setTab(HUB)` / `f_setTab(NFATO)`.
5. **Three OL_UIMode values wired the ③ way**: two `registerMapClickHandler` calls (EHUBSELECTION,
   CAPACITY_SHARING_SELECTION) and three `implemented` flags flipped. EHUB needed no handler at all —
   `handlesMapClick: false` already routed it to `'inert'`, which IS the source's behaviour (EHUB is the one
   OL_UIMode value with no case label in `f_clickOnMap`). No branch anywhere keys on a mode literal.

## The validation minefield, guard by guard

The source's own idiom is mixed and two of its guards fail silently. All four paths are reproduced in OUTCOME;
two are made visible, and that deviation is stated on screen.

| guard | source behaviour | here | measured |
|---|---|---|---|
| null / identical GC | `f_checkCapacitySharingContract` r.76-78 **hard-throws** `IllegalStateException` — clicking Voltooi before picking two buildings crashes the run | blocked before the request; the engine still enforces it and answers **400** with the same sentence | UI: `ehub.error.sameGc`, 0 contracts, no request. API: `400 {"kind":"guard","error":"Invalid Capacity sharing contract settings, Please select two (different) gridconnections."}` |
| sending GC lacks capacity | `f_setErrorScreen(...)` + `return false` | **422** with the engine's verbatim sentence, shown under a Dutch explanation | `422 {"kind":"capacity","error":"Invalid Capacity Sharing settings, Demo bedrijf K does not have a delivery capacity of 2000.0 kW available"}` — including the source's mixed 'Capacity Sharing' / 'Non-Firm ATO' wording, which flips per radio case and is preserved |
| week start == end | silent `traceln`, click does nothing, reason only in a console | same outcome (no contract), reason on screen | UI at 8:00–8:00: `ehub.error.weekWindow`, 0 contracts |
| weekend start == end **while the weekend column is hidden** | same silent guard, and it still reads the hidden sliders — the spec's named deadlock trap | same outcome, and the message names the trap and how to get out of it | reproduced in code (`ehub.error.weekendHidden`); not hit in the live run because the defaults are 8/20 |

**Deliberate deviation, stated:** guards 3 and 4 keep the source's outcome and lose its silence. Same deviation
G4-② made for unloaded map overlays and G4-③ for blocked filter rows — a gap that is visible is auditable.

## What a capacity-sharing contract does — and does not — do

Measured, businesspark, `1133 → 1115`, Afname only, 150 kW over a 24-hour window:

- **Receiving `1115` (Demo bedrijf A)**: own contracted delivery **800 kW** → engine now reports **950 kW**.
- **Sending `1133` (Demo bedrijf K)**: own **400 kW** → engine now reports **250 kW**. `currentShared` = **−150**.
- **Year totals unmoved**: consumed 47786.55129723124 / import 33259.62229863596 MWh, byte-identical before and
  after; both connections' peaks unchanged to the last digit; 225 connections before and after.

That last line is the honest finding, not a bug. Contracted capacity is a **constraint**, and it is read by the
flexible-asset managers (`J_BatteryManagementPeakShaving`, `…LocalBalancing`, `…Price`,
`J_BackupGeneratorManagementContractCapacity`). Neither of these two connections is capacity-bound (1115 peaks at
664,8 kW under an 800 kW contract), so moving the ceiling changes nothing they do. A contract will move the
numbers when it lands on a connection whose battery or backup generator is actually clipping against the ceiling.
The screen therefore reports the capacity that moved — which is measured and real — and does not pretend the
energy balance moved with it.

One engine asymmetry worth recording: the hourly getters (`getSharedDeliveryCapacityAtHourOfWeekDay_kW`) are
contract-level and **unsigned** (both sides read +150), while `getCurrentSharedDeliveryCapacity_kW(requestingGC)`
is requester-relative and signed (+150 / −150). The panel shows the signed column, so the direction is visible.

## Deliberate improvement over the remake, stated

`Verwijder alles` (`gr_removeCapacitySharingContracts`) has `PresentationFlag=false` in the source and is revealed
only by a confirm **in the same session**; after a reload the chip is hidden even when contracts exist, because
its visibility is not derived from engine state and `f_updateSliders_EHub` is still an empty stub (spec
§Behavioral changes 2). Here the chip is derived from `CapacitySharingEffects.hasAnyCapacitySharingContract(em)` —
the engine's own answer. Flip nothing to get the source's behaviour back; it is one boolean.

## Blocked-honest: 1 of 14

`gr_scenarioLoadingButton` ("Scenario laden" / "Laad een opgeslagen scenario in") is rendered **disabled with its
reason on screen**: saving and loading hub scenarios runs through AnyLogic user files (`f_saveScenario`,
`f_initializeUserSavedScenarios`, `f_loadScenario(int)`), and that layer is not ported. The same gap disables the
dashboard's inline save/load panel (UI_EnergyHub §3.2 row 3), which carries its own note. Fitting detail: the
source's own error for zero saves is *"Er zijn nog geen scenario's opgeslagen."* — so the button's disabled reason
opens with the sentence the original would have shown anyway.

## Live verification (dev :5190, own engine on :8090, DOM evidence only)

The shared engine on :8080 predates this branch and would have 404'd, so this session ran **its own** engine on
:8090 (`VITE_ENGINE_API=http://localhost:8090`) rather than restarting the one other sessions are using.
WebGL screenshots freeze — the trap G4-② documented — so everything below was read from the DOM and from
MapLibre with `javascript_tool`.

| check | evidence |
|---|---|
| panel opens | `data-testid="ehub-panel"`, `data-phase="IDLE"`, title `ENERGY HUB`, coverage strip `13 van 14 bedieningen live · 1 uitgeschakeld met reden` |
| verbatim landing labels | `Start een energiehub` / `Groepeer bedrijven, verken GTO's en collectieve assets`; `Scenario laden` / `Laad een opgeslagen scenario in` (`disabled=true` + reason text) |
| enter NFATO | `data-uimode="CAPACITY_SHARING_SELECTION"`, status line `Klik het bedrijf dat capaciteit gaat ontvangen`, confirm `Voltooi capaciteitsdeling contract`, cancel `Annuleer` |
| modal renders from engine data | 3 week sliders with `min/max/step` `0/24/1`, `0/24/1`, `0/2000/10` and values 8 / 20 / 100; radio `Afname Teruglevering Beide` with `data-value="2"`; 226 connections in the dropdown fallback |
| weekend column | ticking `Verschil week & weekend` → `data-weekend="true"`, 3 → **6** sliders, the weekend trio at 8 / 20 / 100 |
| **identical-GC guard fires** | receiving = sending = `1115` → `ehub.error.sameGc`, contracts stay 0, no request leaves the browser |
| empty-window guard fires | end time dragged to 8 (== start) → `ehub.error.weekWindow`, `Van 8:00 tot 8:00 · 100 kW`, contracts stay 0 |
| **select 2 GCs → create contract → flows visible** | `1133 → 1115`, `Richting: Afname`, `Piek gedeeld: 150 kW`; flow table `Ontvangt · 1115 | 800 | 950 | 150` and `Levert · 1133 | 400 | 250 | -150` |
| results follow the contract | right panel switches to `Capaciteitsdeling (twee aansluitingen)` / `1133 → 1115`, `2 aansluitingen samengeteld door de engine`, `Piek afname 900,5 kW collectief` |
| **clear works** | `Verwijder alles` → contracts `0`, `hasContracts=false`, chip gone, header badge gone, `Nog geen capaciteitsdeling.`, scope back to the area |
| EHUBSELECTION | `Start een energiehub` → `data-uimode="EHUBSELECTION"`, title `ENERGIEHUB SAMENSTELLEN`, prompt `Klik de gebouwen aan die in de energiehub komen.`, slider blocker present, finalize disabled at 0 members |
| real map clicks add members | two synthesized canvas clicks on rendered `houses-fill` footprints (`0505100000074512`, `0505100000074511`) → `2 aansluitingen in de hub`, finalize enabled |
| finalize → EHUB | `data-uimode="EHUB"`, phase `ACTIVE`, title `Energy Hub Configurator`, members `addressuid.0505010000101560` / `…561`, right panel `Energiehub (deelnemers)`, `Piek afname 25,2 kW collectief` |
| **EHUB is inert on the map** | a further building click in EHUB leaves the member count at 2 — the source's own "no case label" behaviour, here via `dispatchMapClick` returning `'inert'` |
| reconfigure / exit | `Herconfigureer de energiehub` → `EHUBSELECTION`, members kept (2); `Annuleer configuratie` → `DEFAULT`, phase `IDLE`, members 0, scope cleared |
| both datasets | woonwijk serves 8 controls, 0 contracts, its own session (a businesspark contract is invisible there); unknown id → `400 {"kind":"input",…}` |
| **the contract survives a page reload** | re-run on the rebased build against a FRESH dev server and a fresh page: the panel comes up already showing `1133 → 1115`, `800 | 950 | 150` and the `Verwijder alles` chip. Nothing was in browser state — this is the engine answering, which is exactly why the chip is derived from `hasAnyCapacitySharingContract` and not from a session flag |
| console | **0 errors** (measured on a clean dev server; the HMR errors seen mid-rebase were the half-merged tree and are gone) |

## Rebase on G4-④, and the four tests that came out of it

G4-④ (PR #38) merged while this branch was building, and it touched the same four shared files
(`CatalogServer.java`, `App.svelte`, `api.js`, `labels.ts`). All four conflicts were additive and were resolved by
keeping both sides; two spots needed a real merge rather than a concatenation — the server's start-up banner (one
endpoint list, not two) and `handleCompany`'s tail, which the conflict hunk had cut mid-method. Restored
byte-for-byte from `origin/main` and re-compiled before anything was committed.

The screens do not collide: `companyAvailable` is gated on `scopeSel?.type === 'gc'`, and every hub scope this
session creates is `type: 'coop'`, so the per-company view can never appear over the hub's collective results.

Following ④'s pinned-test discipline, `CapacitySharingCatalogTest` (4 tests) now pins:
- **the source's ranges** — all 8 controls, min/max/step/default/unit field by field, plus the radio's index
  order (0/1/2) and default 2, which the remake's Dutch translation must not have moved;
- **that the capacity really moves** — receiver +150 kW, sender −150 kW, read back from the engine's own
  getters, and both back to their own values after a clear;
- **the guard's verbatim sentence** for identical, null-receiving and null-sending;
- **the refusal's verbatim wording** for an oversized contract, including the DELIVERY branch's
  "Capacity Sharing" spelling (the other two branches say "Non-Firm ATO"; the inconsistency is preserved), and
  that a refused check creates nothing.

Backend test count: **20 → 24** (12 gate + 4 company + 4 capacity-sharing, plus ④'s).

## Notes for whoever picks this up

- The endpoint is **PROVISIONAL** in the same sense `/geo` is: the shape moves under Erik's API design (issue #2)
  and to the middle layer when Track K lands. It is purely additive — no existing endpoint changed.
- A contract is the only server state that **survives** a request (unlike `/coop`, which adds, reads and removes).
  It is dropped in exactly two places, both stated in code: `action:"clear"`, and a businesspark scenario reload
  (which builds a fresh model whose connections never carried the contract).
- Both mutations set the session scenario to `Custom`, the same convention the manual slider path uses
  (`f_setScenarioToCustom` in both ActionCodes).
- Not in this unit: the hub's scenario save/load (needs a persistence layer that is not ported), the dashboard's
  own results-UI instance and member-name slots 8/9, and ADD_/REMOVE_CUSTOMGC (the tabElectricity slice).
