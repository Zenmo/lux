# REMAKE_DELTA — engine

*Status: complete (G0, measured 25 Jul 2026). Index: [[Plans]] · Plan: [[Marathon 25-26 July and week plan]] · Session log: `Log-sessions/g0.md`*

## Verdict

**Ate's "engine unchanged since the port" claim is false as stated, and harmless in practice — with exactly one item that must not be ported carelessly.**

The port snapshot is `zero_engine@0dee66b` (2026-07-02 11:31, Bas, "Added setter of J_ProfilePointer to J_EAProfile"). Its `_alp\` tree is **byte-identical** to that commit after CR normalization — the only difference anywhere in the repo is the `.alpx` `AnyLogicVersion` string (`8.9.6` vs the repo's `8.9.9`), i.e. someone opened and re-saved the model locally. `zero_engine@main` is `2c87d49` (2026-07-10 16:40, Naud Loomans, "HVHV bij OL"). The snapshot is **16 commits behind**.

Those 16 commits touch **7 files** (6 modified, 1 new) plus 2 OptionLists in the `.alpx`. **Zero removals. Zero binary-asset deltas** — `database\`, `zeroPackage\` and `ZeroPackage.jar` are byte-identical (`ZeroPackage.jar` md5 `9c95ee22…` both sides). **Zero of the 16 commits are present in lux2**: all 13 new symbols searched (`f_createGridConnectionDuringRuntime`, `calculateSquareCoordinates`, `calculateCircleCoordinates`, `arePolygonEdgesSelfIntersecting`, `p_maxNominalPowerLVCable_kW`, `p_largestWindTurbine_land_MW`, `getAccumulatedAssetFlow_kWh`, `hydrogenForTransport_kW`, `petroleumFuelForTransport_kW`, `HVHV`, `UIUtil`, …) return **0 hits** in `backend\`.

Of the **38** engine OptionLists, **36 are literal-identical and position-identical** across snapshot, main, and lux2. Two changed:

- `OL_AssetFlowCategories` — **enum-addition (safe)**: 20 → 22, both new literals appended at indices 20–21; ordinals 0–19 verified unmoved.
- `OL_GridNodeType` — **ENUM-HAZARD**: 9 → 10, `HVHV` inserted **mid-list at index 5**, shifting `HT`/`MT`/`LT`/`LT5thgen` from 5/6/7/8 to 6/7/8/9.

**The hazard is currently inert in lux2, measured**: `.ordinal()` is called on `OL_GridNodeType` **0 times** in the whole backend; the DB read is by *name* (`ZeroDatabase.java:170` → `Enum.valueOf`); no ordinal-indexed array is keyed on this enum (the `values().length` arrays in `J_AccumulatorMap`/`J_FlowsMap`/`J_AssetFlowsAccumulatorMap` are keyed on `OL_EnergyCarriers` and `OL_AssetFlowCategories`); and both demo databases contain only `HVMV`/`LVLV`/`MVLV`/`MVMV`/`SUBMV` — **no `HT`/`MT`/`LT`/`LT5thgen` rows at all, and no `HVHV`**. The two symbolic uses (`SliderEffects.java:605`, `CompanyScenario.java:283`, both `OL_GridNodeType.HT`) are by symbol, not position.

**What must be ported before G3 merges touch affected files: nothing is blocking.** All 7 deltas are additive-or-inert with respect to physics. Order of merit for the weekend: (1) `OL_AssetFlowCategories` +2 and the `J_EAFuelVehicle` wiring that populates them — this is the only delta that changes what the **charts** show; (2) `J_AVGC_data` +9 fields if G4's hub configurator wants cable/station capacity or turbine-size defaults; (3) everything else is optional. **`UIUtil` is not needed by G3** — see below, it is AnyLogic-canvas-only.

## Provenance

| | |
|---|---|
| main HEAD | `2c87d4939ab2107a16ef6db42324024039735082` — 2026-07-10 16:40:10 +0200 — Naud Loomans — "HVHV bij OL" |
| snapshot | `C:\dev\lux-refactor\zero_engine-main\zero_engine-main\` = `zero_engine@0dee66b` (2026-07-02 11:31:13 +0200), `_alp\` byte-identical (CR-normalized), `.alpx` differs only in the `AnyLogicVersion` line |
| distance | 16 commits (`git rev-list --count 0dee66b..HEAD`) |
| lux2 twin | `C:\dev\lux2\backend\merged\src\main\java\energy\lux\model\` |
| method | fresh `gh repo clone` (clone is CRLF — **every diff in this note is `--strip-trailing-cr`**; without it 269/270 files falsely "differ"); codemod scripts copied to scratch and parameterised (`G0_SRC`/`G0_OUT`/`G0_PKG` env), OUT pre-populated with lux2's 41 `OL_*.java` so the static-import glob matches, `PKG=energy.lux.model`, output to scratch only — `C:\dev\lux-refactor\spike\` verified untouched |

**Control**: the same codemod run on the *snapshot* reproduces lux2 exactly — residual non-import diff is **0 lines** for `J_EAProfile`, and a single `}` whitespace artifact for `GISUtil` and `J_RapidRunData`. `EnergyModel` carries the port's own documented edits (add-lifecycle, `p_timeStep_h` default, BP-future fields), all commented in place. This is what licenses reading every `main`-vs-lux2 residual below as *pure engine delta*.

## Delta table

| File (`_alp\`) | lux2 twin | Status | Evidence | Consequence for the weekend |
|---|---|---|---|---|
| `Agents\EnergyModel\Code\Functions.java` | `EnergyModel.java` | **not-ported** | +37 / −0. `079bc20` (07-06, Bas) — new `f_createGridConnectionDuringRuntime(gcClassType, id, ownerID, parentNodeElectricID, parentNodeHeatID)`. Twin `Functions.xml` +36/−0 is only the AnyLogic signature metadata for the same function. | Pure addition, no existing call site. Runtime GC creation is the machinery a *hub configurator* would want (G4 ⑤). Not needed for screens ①–④. |
| `Classes\Class.GISUtil.java` | `GISUtil.java` | **not-ported** | +130 / −0 across `53429a5` (07-03, Bas) and `d4d7298` (07-10, Ate). 4 new statics: `calculateSquareCoordinates`, `calculateCircleCoordinates`, `convertCoordinatePointsToLatLonArray`, `arePolygonEdgesSelfIntersecting`. Ate's "rename of a util function" = `calculateCustomPolygonCoordinates` → `convertCoordinatePointsToLatLonArray`. | lux2's `GISUtil` has exactly **1** method (`calculateManhattanDistance_m`, one caller: `GridNode.java:696`). All 4 are additive; the rename hits a method lux2 never had → **no call-site breakage**. Relevant to G3's `/geo` polygon endpoint (screen ②): these generate area-correct square/circle polygons for GCs that have no real geometry. Port if `/geo` needs synthetic polygons; otherwise defer. |
| `Classes\Class.J_AVGC_data.java` | `J_AVGC_data.java` | **not-ported** | +9 / −0 across `5c2f8cf` (07-09, Bas) and `d4d7298` (07-10, Ate). New fields: `p_maxNominalPowerLVCable_kW`, `p_maxNominalPowerMVCable_kW`, `p_minCapacityMVLVStation_kW`, `p_maxCapacityMVLVStation_kW`, `p_maxCapacityMVMVStation_kW`, `p_largestWindTurbine_land_MW`, `p_largestWindTurbine_sea_MW`. | Fields only, no initialisers, no logic — **field-order addition at the end of their blocks, no physics**. Note for Track A: AVGC is the one whitelisted file in the provenance verifier; these 7 arrive with no URL/description yet. Useful to G4 ⑤ (grid/turbine sizing limits). |
| `Classes\Class.J_EAFuelVehicle.java` | `J_EAFuelVehicle.java` | **not-ported** | +16 / −6 across `6b95330` and `af006c2` (both 07-06, Ate). Adds an `OL_AssetFlowCategories assetFlowCategory` constructor arg (2 new overloads, old 7-arg/8-arg forms delegate with `null`), registers `assetFlowsMap.put(assetFlowCategory, energyUse_kW)`, and rewrites `toString()`. | **This is the delta that changes what the charts show.** `J_AssetsMetaData:57` builds `activeAssetFlows` from `ea.assetFlowCategory`; lux2's `J_EAFuelVehicle` has **no** such field, so hydrogen and petrol transport currently contribute **no asset-flow series at all**. Port together with the enum addition below. Backwards compatible by construction (old constructors pass `null`). |
| `Classes\Class.J_EAProfile.java` | `J_EAProfile.java` | **not-ported (deletion)** | +0 / −7. `f6e82c8` (07-06, Bas) removes `setProfilePointer(J_ProfilePointer)` — the very setter `0dee66b` added, i.e. upstream added it and took it back within 4 days. | lux2 carries a 7-line dead setter (no caller in `backend\`). Zero physics. Delete it whenever `J_EAProfile` is touched; not worth its own merge. |
| `Classes\Class.J_RapidRunData.java` | `J_RapidRunData.java` | **not-ported** | +59 / −12 across `0861673` and `597b908` (both 07-06, Ate). Adds `getTotalConsumption_kWh/_MWh(EC)`, `getTotalProduction_kWh/_MWh(EC)`, `getAccumulatedAssetFlow_kWh/_MWh(AFC)`; renames `getTotalExport_MWh`/`getTotalImport_MWh` → `_kWh` with `_MWh` wrappers; replaces `throw new RuntimeException` with `return 0` for inactive carriers. | **The "bugfix kwh to mwh conversion" is numerically a no-op for lux2**: `ZeroAccumulator.getIntegralNeg_MWh()` is *defined* as `getIntegralNeg_kWh()/1000` (`ZeroAccumulator.java:192`), so old and new expressions are the same double. **Do not port `getTotalProduction_kWh` verbatim without reading it** — upstream guards it on `activeConsumptionEnergyCarriers`, not the production set (upstream bug). The throw→0 change is a real behaviour change for inactive carriers: it would move a `/results` KPI from "500" to "0" rather than exploding. `getAccumulatedAssetFlow_MWh(AFC)` is the natural read side for the new categories. |
| `Classes\Class.UIUtil.java` | *(absent)* | **new-class** | 112 lines, new in `53429a5`/`362ad99`/`f0cf28e` (07-03, Bas), PR #308. Confirmed absent from the snapshot **and** from all of `C:\dev\lux2\backend`. | **Correction to the plan's assumption: G3 does not need this.** It operates exclusively on AnyLogic presentation types — `ShapeText`, `ShapeRectangle`, `TextAlignment`, `java.awt.Font`/`FontRenderContext` — and does one thing: scale a font so a text block fits a rectangle minus margins, then centre it. In the Svelte remake that is CSS. Port it **only** if the AnyLogic canvas is still a delivery target; as Java in lux2 it would be dead code depending on `anylogicstub` shape classes. |

## Named sub-step — every `OL_*` enum, literal-by-literal, position-by-position

Three-way comparison (snapshot `.alpx` ↔ main `.alpx` ↔ lux2 `OL_*.java`), parsing option order from the XML and enum-constant order from the Java, comparing by index.

**Counts**: engine `.alpx` has 38 OptionLists on both sides; lux2 has 41 `OL_*.java`. The 3 extras — `OL_ActorType`, `OL_SurveyType`, `OL_UserNBHAccessType` — exist in **neither** engine `.alpx` (they come from the loader model) and are out of scope here. **36 of 38 are identical in literals and positions across all three sources.**

**`OL_AssetFlowCategories` — enum-addition (safe if appended): confirmed appended.**

```
snapshot / lux2 : 20 literals, indices 0..19
main            : 22 literals, indices 0..19 IDENTICAL, then
                  [20] hydrogenForTransport_kW
                  [21] petroleumFuelForTransport_kW
```
`6b95330` (07-06) / PR #309. Safe to port: `J_AssetFlowsAccumulatorMap` sizes its backing array as `new ZeroAccumulator[OL_AssetFlowCategories.values().length]` (line 24), so it grows automatically; `activeAssetFlows` is an `EnumSet`, whose iteration order is ordinal order, and appending leaves every existing member's position untouched. **Serializer/chart consequence**: `RapidRunSerializer.assetFlowsOf()` (line 696–700) iterates `activeAssetFlows` and emits one series per active category; per its own comment the NL labels (`lm_assetFlowLabels`) and colours (`cm_assetFlowColors`) are `UI_Results` constants. Adding the 2 categories without adding 2 label+colour entries yields **unlabelled, uncoloured series** in the asset-flow chart. G3 and G4 must land those together.

**`OL_GridNodeType` — ENUM-HAZARD: mid-insertion, not an append.**

```
index :  0     1     2      3     4      5     6    7    8     9
snap  : LVLV  MVLV  SUBMV  MVMV  HVMV   HT    MT   LT   LT5thgen
main  : LVLV  MVLV  SUBMV  MVMV  HVMV  HVHV   HT   MT   LT   LT5thgen
                                        ^^^^ inserted at 5
lux2  : == snapshot (9 literals)
```
`2c87d49` (07-10, Naud Loomans) — main's head commit, PR-less, direct to `main`. Four literals shift ordinal: `HT` 5→6, `MT` 6→7, `LT` 7→8, `LT5thgen` 8→9.

**Measured exposure in lux2 — all four checks negative:**

1. `.ordinal()` on `OL_GridNodeType`: **0 occurrences** in `backend\`. (The 20 `.ordinal()` sites found are all `OL_EnergyCarriers` or `OL_AssetFlowCategories` in `J_AccumulatorMap`, `J_AssetFlowsAccumulatorMap`, `J_DataSetMap`, `J_FlowsMap`.)
2. Persistence is by name: `ZeroDatabase.java:170` reads `enumOf(OL_GridNodeType.class, str(rs,"TYPE"))`, and `enumOf` is `Enum.valueOf` (line 375). Jackson likewise serialises enums by `name()`.
3. Demo data: `Demo_Bedrijventerrein` has `HVMV`×1, `LVLV`×3, `MVLV`×16, `MVMV`×15, `SUBMV`×3; `Demo_Woonwijk` has `HVMV`×1, `MVLV`×6. **Neither contains any of the four shifted literals, nor `HVHV`.** Anchors therefore cannot detect this change in either direction — do not read green anchors as proof.
4. The two code uses are symbolic (`OL_GridNodeType.HT` at `SliderEffects.java:605` and `CompanyScenario.java:283`).

**Recommendation.** Porting `HVHV` verbatim at index 5 is *safe today* on all four measurements, and keeps lux2 diffable against upstream. It is nevertheless a reorder under the frozen-physics floor, so it must not ride along inside an unrelated merge: give it its own commit, state these four measurements in the commit message, and add `OL_GridNodeType` to Track C's static enum-sequence check so any future ordinal use on this enum trips a red. If G3 prefers the conservative route, append `HVHV` at index 9 instead and record the deliberate divergence from upstream declaration order — both are physics-neutral today; only the verbatim option stays diff-clean against `zero_engine`. **Either way, `HVHV` is worthless until a database actually contains an HV-to-HV node — no such row exists in either demo dataset, so this is not weekend work.**

## Reproduce

```
gh repo clone Zenmo/zero_engine <scratch>\zero_engine -- --depth 1
diff -rq --strip-trailing-cr <snapshot>\_alp <scratch>\zero_engine\_alp -x '*.jar' -x '*.png' -x 'database'
diff --strip-trailing-cr <snapshot>\Zero_engine.alpx <scratch>\zero_engine\Zero_engine.alpx
```
The `--strip-trailing-cr` is not cosmetic: a fresh clone on this machine checks out CRLF while the snapshot is LF, so an unnormalised recursive diff reports **269 of 270** `_alp` files as differing and hides the real 7.
