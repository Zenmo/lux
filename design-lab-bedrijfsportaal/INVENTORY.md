# What the old Bedrijfsportaal could do

The issue asks for a design that "must contain at least all functionalities/features that existed in
the old version of the model". This file is that list, and the checklist every variant is measured
against. Nothing in it was written from memory or from a screenshot.

## Where it comes from

| source | what was read |
|---|---|
| `../../zero_Interface-Loader/_alp/Agents/UI_company/Levels/Level.level.xml` | 411 named shapes — every control, every text, every group on the screen |
| `../../zero_Interface-Loader/_alp/Agents/UI_company/Code/Functions.java` | 57 functions: what each control does, the slider preset formulas, the error screen, the paused screen, the NFATO reads |
| `../../zero_Interface-Loader/_alp/Agents/UI_company/Code/Functions.xml` | the function index |
| `backend/UIService/src/main/java/energy/lux/uiservices/catalog/CompanyCatalog.java` | the 43 controls already ported into lux2, with the reasons the three dead ones are dead |
| `frontend/src/lib/results.ts`, `frontend/src/lib/components/output/CompanyPanel.svelte` | what lux2's company screen offers today |
| `../../lux-vault/lux-vault/21-loader-interface/interface-tabs.md`, `22-results-ui/charts-overview.md` | how a slider actually mutates the model, and what each chart agent draws |

The screenshot in the issue was **not** available to the machine that wrote this (the GitHub
attachment URL needs a session), so nothing here rests on it. It rests on the model source, which is
more complete than a screenshot anyway: it also names the things the screenshot cannot show, like
which controls are only reachable in the AnyLogic IDE.

---

## 1. The 43 controls

`UI_company`'s presentation carries 40 `<Control>` elements plus 3 hand-drawn composites with their
own `OnClickCode`. All 43 are in `lab/model.js`, in `CompanyCatalog`'s own eight groups, with the
same ids, ranges and labels. **40 of the 43 work in LUX 2.0**; the three that do not are the AnyLogic
IDE navigation buttons, and they are rendered disabled with that reason rather than hidden.

| group | n | controls |
|---|---|---|
| Geselecteerde Aansluiting | 5 | `cb_selectGC` (the owner's other connections), `button_returnToMainUI`, and `button1`/`button2`/`button3` — **blocked**: they jump to the agent window in the AnyLogic IDE, which a web interface has no equivalent for |
| Scenario | 1 | `rb_scenariosPrivateUI` — Huidige situatie / Toekomstplannen / Custom |
| Aansluiting | 3 | `sl_GCCapacityCompany`, `sl_GCCapacityCompany_Feedin` (0 … physical capacity, step 1 kW), `cb_curtailmentCompany` |
| Elektriciteit | 3 | `sl_rooftopPVCompany` (installed … roof potential), `sl_batteryCompany`, `sl_electricityDemandCompanyReduction` (−50 … +50 %) |
| Warmte | 2 | `rb_heatingTypePrivateUI` (5 options, **"Custom" refused** — `f_setHeatingType` has no case for it and picking it would strip the heating without building anything back), `sl_heatDemandCompanyReduction` |
| Transport | 14 | `sl_mobilityDemandCompanyReduction`, `cb_smartChargingCompany`, nine vehicle sliders (3 fuels × car/van/truck), three "configure driving times" buttons |
| Rijtijden configureren | 12 | per-day distinction, seven day checkboxes, confirm / cancel / reset, the weekly-distance box |
| Doorrekenen | 3 | `gr_simulateYearToCalculateKPIs`, `button_errorOK`, `gr_GCisPausedScreenText` (pause / activate) |

Each row also carries its SOURCE function, so a reader can grep the AnyLogic model from the screen.

## 2. Everything on the screen that is not a control

Read off `Level.level.xml`. These are the parts a control list alone would lose.

| source shape | what it is | where it lands in this study |
|---|---|---|
| `gr_TableConnectionCapacity`, `rect_table_GridconnectionCapacaties`, `txt_table_ConnectionCapacityInfo_known/_nfato/_owned` | the connection-capacity table: type / delivery / feed-in | `widgets.capacityTable()` — in every variant |
| `gr_table_nfato`, `rect_Table_NFATO`, `t_GCCapacityCompany_delivery_nfato`, `..._Feedin_nfato`, `f_getNFATOValues` | the **NFATO row** — capacity this connection borrows or lends under a capacity-sharing contract, coloured green when positive and red when negative | the third row of that table, written **with its sign** (`+150 kW` / `−50 kW`) so it is not colour-only, plus the explanation on the ⓘ |
| `roundRect_companyName`, `t_companyName`, `f_setNameTextSize` | the company name, auto-shrunk to fit its box (`f_setCompanyUI` fills it from `GC.p_ownerID`) | the portal title in every variant; CSS handles the fit instead of a scale factor |
| `t_GCadress` | the connection address | under the name |
| `gr_selectedGC`, `cb_selectGC`, `f_setComboBoxOwnedGC` | the owner's other UTILITY connections, as "Aansluiting *i*: ‹adres›" | the connection picker; variant 2 also puts them in the dock, variant 4 also as compare columns |
| `uI_Results_presentation` + `uI_Results2_presentation` | **two** results panels side by side, both configured by `f_setResultsUIPresets` with the same chart set | variant 4 generalises this to a matrix; the others answer it with a board, a split and a feed |
| `gr_GCisPausedScreen`, `rect_GCisPausedScreen*`, `t_GCisPausedScreen`, `f_enableAllSliders(false)` | the "connection is paused" state: every slider off | `widgets.pausedNotice()` + every control disabled |
| `gr_errorScreen`, `rect_errorMessage`, `t_errorMessage`, `button_errorOK`, `f_setErrorScreen` | the error dialog the engine raises (e.g. contract above physical) | present as a control row; the design keeps the affordance |
| `gr_simulateYearScreen`, `gr_simulateYearToCalculateKPIs`, `f_rapidRunFromCompanyUI` | "simulate the year to get KPIs" — nothing computes by itself | `widgets.runBar()`, which also says when the results are older than the settings |
| `gr_loadIcon`, `image_loadIconSmall`, `t_loadIconSmall` | the busy indicator during that run | the compute bar's busy state |
| `gr_configureVehicleTrips` + 168 `rect_configureVehicleTrips_<day>_<hour>` + `gr_configureVehicleTripsNumbers` | the **7 × 24 driving-times grid**, per vehicle class | `widgets.tripDialog()` — the one control on this screen with no equivalent anywhere else in the app |
| `gr_disableTripConfigurationButtons_<day>`, `rect_disableTripConfigurationButtons_*` | a day switched off greys its whole hour row | the grid's `data-off` state |
| `gr_heatingOptionBlockerCHP`, `rect_heatingOptionClickBlockerCHP` | the heating radio blocked when the connection has a CHP | the radio's `disabledOptions` mechanism carries this shape of rule |
| `gr_electricityButton1` / `gr_heatButton1` / `gr_transportButton1` + their ovals, `image_elecSliders`, `image_heatSliders` | the three carrier stacks the sliders are grouped under | `model.STACKS`, with the app's own `--lux-type-*` colours |
| `gr_dataInfoBox`, `txt_additionalGCCapacityInfo`, `txt_curtailmentDescriptionCompany`, `txt_transportSmartCharging` | explanatory text beside controls | the ⓘ affordance and the tooltips |
| `t_date`, `t_date1` | the simulation clock | **deliberately not rebuilt.** lux2 computes a whole year in one go, so there is no clock to show. Stated here so the omission is a decision, not an oversight |
| `f_selectGCOnMainInterface` | selecting this connection back on the main map | variants 2 and 3 make this continuous — the map never left |

## 3. The results side

`f_setResultsUIPresets` hands **both** result panels the same three lists:

- **Energie** — `PROFILES`, `BAR_TOTALS`, `LOAD_DURATION_CURVES`, `SANKEY`
- **Financieel** — `ENERGY_COSTS`, `CONNECTION_COSTS`, `CAPEX_AND_OPEX`, `TOTAL_COSTS`
- **Duurzaamheid** — `CO2`

That is **nine charts**. This study offers **fourteen**: those nine plus `batteries`, `balans`,
`apparaten`, `gto` and `gelijktijdigheid`, which exist in `frontend/src/lib/results.ts` and which the
lux2 engine already serialises. A design may offer more than the original; it may never offer less.
Charts the original had are marked `inPortal: true` in `lab/model.js`, so the difference stays
visible.

Also carried: the four period windows (year, winter week, summer week, day), the three profile views
(live, import/export, consumption/production), the four carriers on Totals, and the ⓘ text per chart.

## 4. What the study adds

These are not in the original, and each is here because the issue asked for it or because reading the
source showed a hole.

| addition | why |
|---|---|
| **A chart board you compose** — add, remove, reorder, widen | the issue: "I do want to be able to have more Charts/Views visible if I want to… make it dynamic to add or remove results charts" |
| **Per-card period and view** | two charts side by side over different windows is the analysis; forcing one window makes the second card redundant. (Variant 4 is the deliberate exception: there the ROW owns the window, because a comparison across columns needs one axis) |
| **A stale-results line** | the original invalidated its charts on every slider move (`f_resetSettings`) and said nothing. Every variant here says it in words and counts the pending changes |
| **Snapshots** (variant 4) | the original had two result panels but no way to freeze a "before", so they usually showed the same picture twice |
| **English** | the original is Dutch-only; localisation was never expected inside AnyLogic. lux2 ships both |
| **Blocked-with-a-reason** | the original shows every control as if it worked. A gap you can read is a gap someone can close |

## 5. Checklist

Every variant carries all of this. If one does not, that is a bug in the variant, not a design choice.

- [x] all 43 controls, in their groups, with the three dead ones visible and explained
- [x] the capacity table, including the NFATO row with its sign
- [x] the owner's other connections, reachable
- [x] the 7 × 24 driving-times configurator, per vehicle class
- [x] pause / activate, and the paused state disabling every control
- [x] an explicit compute act, and an honest stale state
- [x] all 14 charts, their four periods, their views and their carriers
- [x] Dutch and English
- [x] the ⓘ text per chart
