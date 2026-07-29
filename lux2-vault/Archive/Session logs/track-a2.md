# Track A phase 2 — the AVGC sources, and what the agent backlog really was

*Session log. Scope per `ORCH-claims.md` 13:4x: EnergyCoop (54) + GCNeighborhood (26) +
ConnectionOwner (22) + the AVGC unit (74 URLs + 95 descriptions, issue #11). EnergyModel and
GridConnection are phase 3's, in a separate session — this one did not touch them.*

## Numbers first

| unit | claimed | delivered | gate |
|---|---|---|---|
| **AVGC descriptions** (issue #11) | 95 | **95** (178 non-blank lines, 0 missing) | verifier gate OK ×3 files |
| **AVGC URLs** | 74 | **74** (63 distinct, 0 missing) | idem |
| EnergyCoop comments | 54 | **0 restorable** — measured, see below | — |
| GCNeighborhood comments | 26 | **0 restorable** | — |
| ConnectionOwner comments | 22 | **0 restorable** | — |

`backend\gradlew.bat :merged:test` on the AVGC branch: **12 tests, 0 failures**. Anchors bit-exact —
BUSINESSPARK 47786.55129723124 / 37983.879497671085, WOONWIJK 16923.768896245 / 4797.0246915259695,
balance closure 1.4552e-11 MWh against a 1e-9 tolerance. Merged as PR #32.

## Unit 1 — AVGC sources restored (PR #32, merged)

Where the average numbers come from was never in the Java. AnyLogic keeps a `<Description>` per agent
variable in `Variables.xml`, so the port carried the *values* across and left the *sourcing* behind.
All 95 are now field-level comments, next to the field they describe:

| file | comment lines before → after | descriptions |
|---|---|---|
| `J_AVGC_data.java` | 16 → **293** | 79 |
| `J_AVGC_Economic_data.java` | 22 → **40** | 10 |
| `HeadlessLoader.java` | 1016 → **1034** | 6 |

Verbatim, including the parts that are not flattering — `Bron???`, `FIND SOURCE!!! ????????`,
`SOURCE!?!?!?!`, `FIND SOURCE AND CORRECT THE NUMBERS BEFORE USE!` are kept exactly as the modellers
wrote them. A number that admits it is unsourced is worth more than a silent one. Dutch stays Dutch.
Only trailing whitespace and leading/trailing blank lines were dropped per description.

Two descriptions have **no lux2 field at all**: `map_yearlySummerWinterTimeStartHour` (it fed the
daylight-saving correction at `Zero_Loader/Code/Functions.java:4552`, which the headless run does not
port) and `p_buildingDefaultCooldownTimescale_hr` (an agent parameter no AnyLogic code reads either).
Both sit at the nearest live code with a one-line note saying so, rather than disappearing a second
time. Where a port-era annotation already sat on a field, the original text goes first and the
annotation after.

## Unit 2 — the three agents: 102 comments, 0 of them restorable

**Phase 1's retarget map was wrong, and the correction is the deliverable.** Phase 1 used the `tok%`
column to separate comment work from port-completeness work, and read EnergyCoop @ 83%,
GCNeighborhood @ 85% and ConnectionOwner @ 73% as "the code is there, so the comments can go back".
Measured per function, they cannot: **every one of the 102 comments sits inside a function that is not
in lux2 at all.**

| agent | MISS | restorable (comment lost from a *ported* function) | on a function with no lux2 twin |
|---|---|---|---|
| EnergyCoop | 54 | **0** | 54 |
| GCNeighborhood | 26 | **0** | 26 |
| ConnectionOwner | 22 | **0** | 22 |

What is actually absent:

- **EnergyCoop — 11 members.** The whole financial subsystem (`f_updateFinances`,
  `f_doEnergyTransaction`, `f_totalFinances`, `f_totalAssetDepreciation`, `f_totalMembersBalance`,
  `f_setInitPriceBands`, `f_setElectricityPriceBands`), the KPI/annual-dataset pair (`f_returnKPIData`,
  `f_fillAnnualDatasetsOLD` — 28 comments on that one alone), and both nfATO events.
- **ConnectionOwner — 4.** The same financial four (`f_updateFinances`, `f_gatherEnergyFlows`,
  `f_setInitPriceBands`, `f_setElectricityPriceBands`). `EnergyModel` still calls
  `co.f_updateFinances()` — inside a `/* */` block, declaredly disabled.
- **GCNeighborhood — 1.** `f_batteryManagementBalanceNoGCCapacity_NBH`, all 26 comments. Nothing in
  the whole AnyLogic `_alp` tree calls it either; it is dead in the original.

This is not a comment gap, it is the **6 blocked engine modules** (tariffs, taxes, CAPEX/OPEX, CO2
factors, EnergyCoop) showing up in a different instrument. It belongs in [[Port completeness register]],
not in Track A. Restoring the text would mean restoring the functions, which is a code change and
outside every rule this track works under.

**52 ported functions across the three agents were checked comment-by-comment: 0 comments lost inside
any of them.** The port abridged nothing it carried over — the same result phase 1 measured for the
135 Classes.

### The instrument, so nobody has to take this on trust

`tools\comment_census.py` gained `--attribute` (agents only). It splits MISS per function and asks
whether that function exists in the lux2 twin:

```
python tools\comment_census.py agents --attribute ^
    C:\dev\lux-refactor\zero_engine-main\zero_engine-main\_alp\Agents ^
    backend\merged\src\main\java\energy\lux\model
```

Across all 17 agents: **restorable 2, on a function the port never carried over 324, sum 326 = MISS**.
The two columns are consumed from the same multiset, so they reconcile exactly and nothing is counted
twice. `python tools\comment_census.py --self-test` — 6 cases, 0 failures — red-checks the brace
matcher the ported/absent verdict rests on (a `}` inside a string literal, a line comment and a block
comment each break a naive one).

Why `tok%` could not see this: the port **added** functions of its own, which keeps the token count
high while original functions are absent. EnergyCoop scores 83% with 11 members missing.

## For phase 3 (EnergyModel + GridConnection) — read this before starting

The same correction applies to phase 3's two files, and it shrinks the job from 16 to 1:

| agent | MISS | restorable | on an absent function |
|---|---|---|---|
| EnergyModel | 12 | **1** (`f_performEnergyBalanceCheck`) | 11 (`f_initializeEngineAfterLoad`, `f_initializeTimeDates`) |
| GridConnection | 4 | **0** | 4 (`f_getFlexAssetForecast`, `f_getFlexAssetForecast_Electricity`) |

## Status

- AVGC unit (issue #11): **closed and merged** — PR #32, 95/95 descriptions, 74/74 URLs, 12 tests green.
- EnergyCoop / GCNeighborhood / ConnectionOwner: **closed, 0 files edited**, because 102/102 of their
  missing comments belong to unported functions. Retargeted to [[Port completeness register]].
- Census `--attribute` mode + self-test: committed, so the finding is re-runnable rather than asserted.
