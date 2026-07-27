# Track A phase 3 — EnergyModel + GridConnection comments

*Session log. Scope per `ORCH-claims.md` 15:0x: the two agents phase 2 deferred because Track G3 owned the
files. Census backlog at launch: **EnergyModel 12, GridConnection 4**. Sources:
`C:\dev\lux-refactor\zero_engine-main\zero_engine-main\_alp\Agents\{EnergyModel,GridConnection}\`
(`Code\Functions.java`, `Code\AdditionalClassCode.java`, `Variables.xml`).*

## Numbers first

| measurement | result |
|---|---|
| authored comment texts restored | **17** (EnergyModel 13, GridConnection 4) |
| census MISS, EnergyModel | 12 → **11** |
| census MISS, GridConnection | 4 → **4** |
| comment lines added, EnergyModel / GridConnection | +40 / +6 |
| `comment_verifier.py gate` before-vs-after, both files | **OK, code identical** (exit 0, twice) |
| `comment_verifier.py --self-test` | 7 cases, **0 failures** |
| `backend\gradlew.bat :merged:test` | **12 tests, 0 failures**, BUILD SUCCESSFUL 2m 49s |
| code tokens changed | **0** |
| `comment_census.py --attribute`, **restorable** total (all 17 agents) | 2 → **1** |
| `--attribute` `onPorted`, EnergyModel / GridConnection | 1 → **0** / 0 → **0** |

The two numbers that do not go to zero are the finding, and the rest of this note is about them.

## Independently confirmed by Track A-2's attribution census

Track A-2 (PR #36, [[track-a2]]) added `--attribute` to the census: it splits MISS into *comments lost
from a ported function* (restorable, Track A work) and *comments belonging to a function with no lux2
twin* (register work). Run against these two agents it reproduces this session's hand-computed finding
exactly, and collapses the whole five-agent backlog from 118 to **2 restorable**:

```
                        MISS  onPorted  onAbsentFn | functions with no lux2 twin
before   EnergyModel      12         1          11 | f_initializeEngineAfterLoad, f_initializeTimeDates
               restorable, in f_performEnergyBalanceCheck: 1
         GridConnection    4         0           4 | f_getFlexAssetForecast, f_getFlexAssetForecast_Electricity
         restorable (comment abridgement in a ported function) : 2

after    EnergyModel      11         0          11 | (same)
         GridConnection    4         0           4 | (same)
         restorable (comment abridgement in a ported function) : 1
```

**The one remaining restorable comment in the whole repo is not in these two files.** It is
`UI_EnergyAsset`, `AdditionalClassCode.java:1` — a commented-out `@Override public String toString()`
block. Named here and left alone, as scoped. (`UI_EnergyAsset` is a 4%-tok% stub, so it is a thin
candidate even where it sits.)

## The premise held for 1 of the 16, and that is the finding

Phase 3 was budgeted to restore 16 comments the port abridged. **One of the 16 was abridged. The other
15 are missing because the functions they sit in were never ported**, so no comment edit can restore them
without inventing commentary for code that is not there.

Mapping every unmatched comment to its enclosing function in the AnyLogic original, and asking whether
lux2 has that function at all (the census does not do this — see *Why the census mis-read these two*):

| agent | comments | enclosing original function | AnyLogic block date | in lux2? |
|---|---|---|---|---|
| EnergyModel | **1** | `f_performEnergyBalanceCheck()` | 2025-07-24 | **yes** → restored |
| EnergyModel | 7 | `f_initializeEngineAfterLoad()` | 2025-09-25 | **no** |
| EnergyModel | 4 | `f_initializeTimeDates()` | 2025-12-31 | **no** |
| GridConnection | 4 | `f_getFlexAssetForecast_Electricity()` | 2026-06-24 | **no** |

`f_initializeEngineAfterLoad`, `f_initializeTimeDates`, `f_getFlexAssetForecast` and
`f_getFlexAssetForecast_Electricity` appear **nowhere in the repo** — not in the agent files, not
elsewhere in `backend\`, not under another name (grep over the whole worktree: 0 hits).

Two different causes, and they want different follow-ups:

- **GridConnection is upstream drift.** Its newest *ported* function block is 2026-06-15; the two absent
  ones are 2026-06-24 — added to the AnyLogic model **nine days after the snapshot the port was taken
  from**. Nothing was dropped; the port is simply older than the code.
  Note also that `f_getFlexAssetForecast_Electricity` **does not compile as exported**: it reads
  `heatProfiles` at two places without declaring it (the declaration lives in its copy-paste parent,
  `f_getFixedAssetForecast_Electricity`). It is unfinished upstream work, not a porting omission.
- **EnergyModel is supersession.** 41 of its 43 functions are ported and the newest ported block is
  2026-06-11 — *later* than both absent functions (2025-09-25, 2025-12-31), so no snapshot-date story
  explains them. The time/date initialisation was reorganised during the port: lux2 carries the
  equivalent, fully commented, in `f_initializeEngine()` and `f_startAfterDeserialisation()`, and the
  after-load path now lives in the loader rather than on the agent.

**Nothing was invented and no code was added.** Adding the 15 comments without their functions would be
fabrication; adding the functions is code work, which the mandated gate
(`comment_verifier.py gate`, token-identical before/after) forbids by construction — and the model-load
path was changed by another session this same afternoon (`7c7ca80`, engine RNG restarts at every model
load). Both reasons point the same way: **register work, not comment work.**

## What was restored

**1 — the genuinely abridged comment** (EnergyModel, `f_performEnergyBalanceCheck`). The port had
appended its own note to the modeller's sentence, which changed the text and so lost it. The original
sentence is now back verbatim, with the port's note kept on its own line above:

```java
// (field, not local — see decl above)
v_totalDeltaStoredEnergy_MWh = ...; // Positive number means more energy stored at the end of the simulation.
```

**16 — the `Variables.xml` field descriptions**, which the census does not measure (it reads only
`Code\*.java`) and which were **100% absent** from lux2: 12 on EnergyModel, 4 on GridConnection. Every
one of the 16 documents a field that **does exist** in lux2, so this is exactly the "narrative asides on
code that is live" the track was set up to recover — the best documentation available for these two
agents, and none of it had survived. Restored verbatim above each declaration, including the Dutch and
the `@since` / `@author` lines.

The pick of the sixteen, on `EnergyModel.c_defaultHeatingStrategies` — a keyed-triple map with a worked
usage example — had no counterpart anywhere in the ported code.

**Four of the sixteen are wrong in the original**, and are marked rather than silently planted. Three
booleans (`b_parallelizeConnectionOwners`, `b_enableDLR`, `b_storePreviousRapidRunData`) all carry the
same copy-pasted *"Schakelaar om optionele visualisatie-agent te creëren"*, and
`pp_ambientTemperature_degC` carries the production profiles' *"Fraction of yearly demand…"*. The
modeller's text is restored verbatim, followed by a `PORT NOTE:` line saying what the field actually is.
Restoring them silently would have been worse than leaving the fields undocumented.

## Why the census mis-read these two

`tools\comment_census.py` disambiguates "comments were stripped" from "the code was never ported" with
**`tok%`, a whole-file token ratio**. That works for a stub (GCIndustry at 1%) and fails here: EnergyModel
reads **138%** and GridConnection **103%**, because both agents *gained* far more code than the two or
three functions they lost. A file can be over 100% and still be missing a function.

**Per-function granularity is what separates the two cases**, and it is what this session had to compute
by hand. Suggested — not done, out of scope — as a `--by-function` column on the census.

## Counts for the Port completeness register to cite

| agent | comments on absent functions | the absent functions |
|---|---|---|
| EnergyModel | **11** | `f_initializeEngineAfterLoad` (7), `f_initializeTimeDates` (4) |
| GridConnection | **4** | `f_getFlexAssetForecast`, `f_getFlexAssetForecast_Electricity` (4) |
| **total, these two agents** | **15** | 4 functions, 0 grep hits anywhere in the repo |

## Status

- Phase 3: **closed.** 17 comments restored, 2 files, 0 code tokens changed, 12 tests green.
- Remaining census MISS on these two agents — EnergyModel 11, GridConnection 4 — is **reclassified as
  port-completeness work** and entered in [[Port completeness register]]. It should not be re-raised as
  comment work. `--attribute` `onPorted` is **0** for both, which is the machine-checkable form of that.
- The last restorable comment repo-wide sits in `UI_EnergyAsset` (`AdditionalClassCode.java:1`) —
  not this session's scope.
- Untouched, as scoped: everything phase 2 owns (EnergyCoop, GCNeighborhood, ConnectionOwner,
  `J_AVGC_data`) — phase 2 had not logged `track-a2.md` when this session ran.
