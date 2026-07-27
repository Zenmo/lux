# REMAKE_SPEC — zero_results_UI: 3-mode header + chart dispatch + heatmap views

> G2 spec extraction, 2026-07-25. Source of truth: remake working tree at
> `scratchpad\ru-remake\_alp` (= `Zenmo/zero_results_UI` branch `main_UI-remake`, HEAD `fa9bf68`),
> cross-checked against the OLD-UI baseline `C:\dev\lux-refactor\zero_results_UI-main\zero_results_UI-main\_alp`
> and the G1 delta map `REMAKE_DELTA - results.md`. Demo mode-lists from `REMAKE_DELTA - demo.md` §1a.
> **ORDER AUTHORITY: this repo has no `f_initialize*Pages`. Mode order = the fixed ADD-ORDER in
> `f_initializeResultsUIHeaderButtons` (Energy → Economic → Sustainability); chart-button order within a
> mode = the ADD-ORDER of the settings-supplied chart-type list (`resultsUISelectedChartTypes_*`),
> post-processed by `f_initializeChartSelection_*`. NEVER XML document order.**
> Status tags: NEW / INHERITED / CHANGED / REMOVED versus old-UI baseline. Dutch labels verbatim.

---

## 1. The 3-mode header system (`UI_Results`)

### 1a. Structure — `gr_resultsUIHeader`

Top-level group `gr_resultsUIHeader` @ design (12, −457), runtime `XCode=0`, `YCode=-170` (sits above the
chart canvas). **NEW** — replaces the old left menu (`rect_resultsMenuLarge` + `gr_mainRadioButtons` +
`checkbox_KPISummary`, all REMOVED). It contains exactly 3 child groups:

| # | group | contents | shapes |
|---|---|---|---|
| 1 | `gr_resultsUIHeader_background` | `rect_header_background1` (580×170 rounded, r=10, white fill, teal line via `v_UIModeButtonDefaultStyling.lineColor()`), `rect_header_background2` (578×40, fill #F0F0F0), `rect_header_background3` (580×30, white, teal line) | 3 |
| 2 | `gr_resultsUIModeSelectionButtons` | 3 mode-button composites (see 1b) | 9 |
| 3 | `gr_chartSelectionButtons` | 6 chart-button slots (see 1c) | 12 |

COUNT RECONCILES: 24 shapes inside `gr_resultsUIHeader` (3 + 9 + 12), of which 9 are clickable
(3 mode rects + 6 chart rounded-rects). Top level of the `UI_Results` Level holds exactly 5 groups:
`gr_resultsUIHeader`, `gr_charts` (**16** chart-agent presentation groups — the 15 hidden/shown by the
dispatch **plus `gr_chartGelijktijdigheid_presentation`**, which `f_resetChartVisibility` does NOT touch;
all shifted −20x/+20y — cosmetic), `gr_selectedObjectDisplay`, `gr_chartBlocker`, `gr_canvasManagement`
(editor-only organizers, incl. `rect_headerFunctions`).

### 1b. Mode buttons — CustomButton composites, 3 fixed slots

Each mode button is a **CustomButton composite** (shared class `Class.CustomButton.java`, NEW, registered
in `results_UI.alpx` JavaClasses): 1 `Rectangle` + 1 `Text` + 1 `Image`, wired in the collection
initializer of `c_resultsUIModeButtons` (ArrayList\<CustomButton\>, size 3, `Variables.xml`).

| slot | id (rect / text / image) | geometry | OnClick (rect) | design-time text (placeholder) | status |
|---|---|---|---|---|---|
| 0 | `button_resultsUIMode0` / `txt_resultsUIMode0` / `image_button_resultsUIMode0` | 193.33×30 @ x −279 | `f_selectResultsUIMode(c_resultsUIModeButtons.get(0));` | `Energie` | NEW |
| 1 | `button_resultsUIMode1` / `txt_resultsUIMode1` / `image_button_resultsUIMode1` | 193.33×30 @ x −85.67 | `f_selectResultsUIMode(c_resultsUIModeButtons.get(1));` | `Financieel` | NEW |
| 2 | `button_resultsUIMode2` / `txt_resultsUIMode2` / `image_button_resultsUIMode2` | 193.33×30 @ x 107.66 | `f_selectResultsUIMode(c_resultsUIModeButtons.get(2));` | `Duurzaamheid` | NEW |

- Font: `HOLONline2` 18 (the restyle signature font; embedded across all 18 agents together with `HolonBLOCK2`).
- Each image shape carries the **same 6-image index list** (package `digital_twin_results`):
  0 `electricity-icon_white.png`, 1 `electricity-icon_black.png`, 2 `euro_coin-icon_white.png`,
  3 `euro_coin-icon_black.png`, 4 `sustainability-icon_white.png`, 5 `sustainability-icon_black.png`.
  Runtime image choice = `map_ResultsUIModeToDefaultImageIndex`:
  ENERGY `CustomButtonImageSelection(0,1,0,0)`, ECONOMIC `(2,3,2,2)`, SUSTAINABILITY `(4,5,4,4)`
  (record fields: default, selected, disabled, disabledAndSelected → selected state flips white→black icon).
- Runtime label = `map_resultsUIModeToName`: ENERGY→`Energie`, ECONOMIC→`Financieel`, SUSTAINABILITY→`Duurzaamheid`.
- Styling params (all `CustomButton.CustomButtonStateStyle(fill, text, line, LINE_STYLE_SOLID, 0.5)`):
  `v_UIModeButtonDefaultStyling` (teal, white, teal), `v_UIModeButtonSelectedStyling` (white, black, teal),
  `v_UIModeButtonDisabledStyling` (silver, white, silver). Disabled == disabledAndSelected.

**Mode ADD-ORDER rule** (`f_initializeResultsUIHeaderButtons(energy, economic, sustainability)`):
1. All 3 mode buttons start `setVisible(false)`; `map_ResultsUIModeToLoadedChartTypes` and
   `map_resultsUIModeButtonToResultsUIMode` are re-created empty.
2. **ENERGY is mandatory** and always claims button index 0 (calls `f_initializeChartSelection_Energy` even
   when the list is null/empty — fallback = `{PROFILES}`).
3. **ECONOMIC** claims the next free button **only if** its list is non-null and non-empty.
4. **SUSTAINABILITY** claims the next free button **only if** its list is non-null and non-empty.
5. Each claimed button gets: map entry, `setText(map_resultsUIModeToName…)`,
   `reConfigureImageIndexes(map_ResultsUIModeToDefaultImageIndex…)`, `setVisible(true)`.
6. Ends with `f_selectResultsUIMode(c_resultsUIModeButtons.get(0))` → Energy mode + chart 0 (= Profielen)
   auto-selected at init.

So: 1–3 mode buttons visible; an empty Economic/Sustainability list makes that mode button simply not
appear (graceful degradation — this is the blocked-modules escape hatch for G3).

### 1c. Chart buttons — 6 fixed re-labelled slots

`c_chartButtons` (ArrayList\<CustomButton\>, size 6): each slot = `RoundedRectangle` 90×20 (r=10) +
`Text` (`HOLONline2` 12), **no image**. Design-time texts are dead placeholders (the Energy set);
runtime text is written per mode switch.

| slot | id (rect / text) | OnClick | design-time placeholder text | status |
|---|---|---|---|---|
| 0 | `button_chart1` / `txt_header_chartbutton1` | `f_selectChart(0);` | `Profielen` | NEW |
| 1 | `button_chart2` / `txt_header_chartbutton2` | `f_selectChart(1);` | `Totalen` | NEW |
| 2 | `button_chart3` / `txt_header_chartbutton3` | `f_selectChart(2);` | `Netbelasting` | NEW |
| 3 | `button_chart4` / `txt_header_chartbutton4` | `f_selectChart(3);` | `Energiestromen` | NEW |
| 4 | `button_chart5` / `txt_header_chartbutton5` | `f_selectChart(4);` | `Leidraad` | NEW |
| 5 | `button_chart6` / `txt_header_chartbutton6` | `f_selectChart(5);` | `Opslag` | NEW |

Styling params: `v_chartButtonDefaultStyling` (teal, white, **null** line), `v_chartButtonSelectedStyling`
(white, black, null), `v_chartButtonDisabledStyling` (silver, white, null).

**HARD MAX-6-PER-MODE RULE.** There are only 6 physical slots. Every `f_initializeChartSelection_*`
trims its list: `while(list.size()>6){ traceln("More than 6 … has been removed."); list.remove(list.get(6)); }`
— silent-ish truncation of entries 7+, with a trace line naming the removed type.

**Runtime chart labels** = `map_chartTypeToName` (verbatim, incl. the in-source truncation comments):

| OL_ChartTypes | Dutch label |
|---|---|
| PROFILES | `Profielen` |
| BAR_TOTALS | `Totalen` |
| LOAD_DURATION_CURVES | `Netbelasting` |
| SANKEY | `Energie stromen` |
| GESPREKSLEIDRAAD_BEDRIJVEN | `Leidraad bedrijven` |
| GESPREKSLEIDRAAD | `Leidraad` |
| BATTERY | `Opslag` |
| GTO | `GTO` |
| ENERGY_COSTS | `Energie kosten` |
| CONNECTION_COSTS | `Aansluiting` (comment remnant: `//s kosten"`) |
| CAPEX_AND_OPEX | `CAPEX` (comment remnant: `// & Onderhoud"`) |
| TOTAL_COSTS | `Totaal` |
| CO2 | `CO2 Uitstoot` |

**KPISUMMARY has NO entry** in this map, is in NO mode-membership list, and its `f_showCorrectChart` case
has a missing `break` — see defect ledger #1/#2.

COUNT RECONCILES: the alpx `OL_ChartTypes` OptionList has **14 members** (PROFILES, BAR_TOTALS,
LOAD_DURATION_CURVES, SANKEY, GESPREKSLEIDRAAD_BEDRIJVEN, KPISUMMARY, GESPREKSLEIDRAAD, BATTERY, GTO,
CO2, ENERGY_COSTS, CONNECTION_COSTS, CAPEX_AND_OPEX, TOTAL_COSTS) = 13 labelled + KPISUMMARY (unlabelled).

### 1d. Legal mode membership (static) — `map_ResultsUIModeToChartTypes`

```
ENERGY         = [PROFILES, BAR_TOTALS, LOAD_DURATION_CURVES, SANKEY,
                  GESPREKSLEIDRAAD_BEDRIJVEN, GESPREKSLEIDRAAD, BATTERY, GTO]   (8)
ECONOMIC       = [ENERGY_COSTS, CONNECTION_COSTS, CAPEX_AND_OPEX, TOTAL_COSTS] (4)
SUSTAINABILITY = [CO2]                                                          (1)
```
COUNT RECONCILES: 8+4+1 = 13 = all chart types except KPISUMMARY. A settings list containing a
wrong-mode chart **throws RuntimeException** at init ("Selected chart for … found that is not a … Chart").

### 1e. Header sentence mechanism

- Group `gr_selectedObjectDisplay` (top-level, `XCode=0/YCode=0`): `rect_selectedObjectDisplayBar`
  (560×50, fill #D0D0F5-ish 13684981, line 10395331) + text `t_selectedObjectDisplayText` with **TextCode**
  `"Je bekijkt nu naar resultaten van: " + v_selectedObjectText` (`HOLONline2` 20, CENTER). CHANGED:
  the old mechanism was `f_setSelectedObjectText` calling `setText("Data van: …")`; now the function only
  writes the **variable** `v_selectedObjectText` (String, init `"het hele model"`) and the shape re-evaluates
  its TextCode. A commented-out setText line remains in `f_setSelectedObjectText` — NB it reads the
  intermediate copy `"Je bekijkt nu gegevens van: "`, not the old baseline's `"Data van: "`.
- `f_setSelectedObjectText(String custom)` (CHANGED): scope-dependent NL copy, verbatim values:
  GRIDCONNECTION → display name, or `"een generieke aansluiting"` for generic verblijfsobject/pand ids;
  GRIDNODE → `"transformatorstation : " + p_gridNodeID`; ENERGYCOOP → `"<n> aansluitingen in één pand"` /
  `"een selectie van aansluitingen"` / `"klanten van energiecoöperatie"`; ENERGYMODEL → `"het hele model"`
  or `p_regionName`. Truncated to 40 chars.
- Chart-agent placement calls changed accordingly: 8 agents now call
  `uI_Results.f_setSelectedObjectDisplay(null, y, true)` (keep x, header positions itself):
  Balans (null,90), Bars (null,90), Batteries/CAPEXAndOPEX/CO2/ConnectionCosts/EnergyCosts (null,60),
  Profielen (null,115). Still x-explicit: Netbelasting (230,50), GTO (230,60), KPISummary (230,60),
  GespreksleidraadBedrijven (230,85), TotalCosts (230,60 — see Onzekerheden), Sankey (240,10),
  GespreksLeidraad (null,null,false), Gelijktijdigheid (0,0,false).
- `v_selectedChartText` (String, init `"elektriciteitsprofielen"`) — **written by 7+ call sites**
  (Netbelasting radio & toggle, Profielen toggle & period cases) **but has zero TextCode/setText
  consumers**. Dangling: evidently a planned second header sentence ("Je bekijkt nu … <chart>"). Spec
  intent for the port: EITHER wire it into the header sentence OR drop the writes; do not port a dead write
  chain silently (defect ledger #6).

### 1f. `f_setResultsUIHeader(Integer x, Integer y, boolean visible)` (INHERITED, renamed context)

Positions/hides the whole header. **Pre-existing copy-paste bug retained**: the y-branch tests
`if(location_x != null)` before `setY(location_y)` — present in old baseline too. Port the intent
(null-means-keep per axis), not the literal bug.

---

## 2. Behavior contract — function-by-function

| Function | Signature | Status | Spec (intent) |
|---|---|---|---|
| `f_initializeResultsUI` | `(List<OL_ChartTypes> Energy, List<OL_ChartTypes> Economic, List<OL_ChartTypes> Sustainability, boolean enablePublicVersion)` | **CHANGED (was 2-arg)** | `f_updateResultsUI(energyModel)` (sets selected object = whole model, refreshes sentence + chart) → `f_initializeResultsUIHeaderButtons(E,Ec,S)` → if flag: `f_enablePublicVersion(true)`. **No longer draws Profielen directly at init** (chart 0 gets drawn via the select-chain). |
| `f_initializeResultsUIHeaderButtons` | `(List,List,List)` | **NEW** (replaces `f_initializeResultsUIMainRB`) | Mode ADD-ORDER machine, §1b. |
| `f_initializeChartSelection_Energy` | `(List)` | **CHANGED** (was `…SelectionRB_Energy`) | Copy list; **force PROFILES present and first** (remove if elsewhere, `add(0, PROFILES)`) — comment: needed to not break 'enable live plots only'; trim to 6 with traceln; validate membership (throw); null/empty ⇒ `{PROFILES}`. Store in `map_ResultsUIModeToLoadedChartTypes[ENERGY]`. No ShapeRadioButtonGroup anymore. |
| `f_initializeChartSelection_Economic` | `(List)` | **CHANGED** | Same pattern, no forced first chart, no fallback (only stores when non-empty). NOTE order inversion vs Energy: validates **before** trimming (Energy trims before validating) — behaviourally identical outcome except a wrong-mode chart at position ≥7 throws in Economic but is silently trimmed in Energy. Port one consistent rule; flag deviation. |
| `f_initializeChartSelection_Sustainability` | `(List)` | **NEW** | Same as Economic. |
| `f_selectResultsUIMode` | `(CustomButton)` | **NEW** | If enabled: resolve mode via `map_resultsUIModeButtonToResultsUIMode`; select clicked (`setSelected(true,false)`), deselect other **visible** mode buttons; hide all 6 chart buttons; rebuild `map_chartButtonToCurrentChartType` from `map_ResultsUIModeToLoadedChartTypes[mode]` **in list ADD-ORDER** (slot i ← list[i]), `setVisible(true)` + `setText(map_chartTypeToName…)` per loaded type; finish with `f_selectChart(0)`. |
| `f_selectChart` | `(int slotIndex)` | **NEW** | Resolve `c_chartButtons.get(i)`; if enabled: `v_selectedChartType = map_chartButtonToCurrentChartType.get(button)`; select it, deselect the other 5; `f_showCorrectChart()`. |
| `f_showCorrectChart` | `()` | CHANGED | `f_resetChartVisibility()` then 14-case switch on `v_selectedChartType`: show the agent presentation group + call its set-function (`chartProfielen.f_setCharts()`, `chartBars.f_setCharts()`, `chartNetbelasting.f_setCharts()`, `chartSankey.f_setSankey()`, `chartGespreksleidraadBedrijven.f_setGespreksleidraadBedrijvenCharts()`, `chartGespreksLeidraad.f_selectGespreksleidraadCharts()`, `chartBatteries.f_setChartsBatteries()`, `chartGTO.f_setChartGTO()`, `chartKPISummary.f_setKPISummaryChart()`, `chartCO2.f_setChartCO2()`, `chartEnergyCosts.f_setChartEnergyCosts()`, `chartConnectionCosts.f_setChartConnectionCosts()`, `chartCAPEXAndOPEX.f_setChartCAPEXAndOPEX()`, `chartTotalCosts.f_setChartTotalCosts()`). `b_showKPISummary` overlay block REMOVED. **BUG: `case KPISUMMARY:` missing `break` → falls through into `case CO2`** (ledger #1 — spec intent: independent cases). BAR_TOTALS shows `gr_chartBars_presentation` (old Balans line commented out). |
| `f_resetChartVisibility` | `()` | **NEW** (extracted) | Hides 15 of the 16 chart presentation groups (all except `gr_chartGelijktijdigheid_presentation`) + `gr_chartBlocker`. |
| `f_enablePublicVersion` | `(boolean)` | **NEW** | Only effect today: `chartProfielen.f_enableExportFunctionality(!enable)` — public version = Excel export hidden. |
| `f_enableLivePlotsOnly` | `()` | **NEW** (moved from loader) | If data present: if header visible, click the ENERGY mode button via `f_selectResultsUIMode` (auto-selects Profielen); set Profielen period radio to 0 (live, with action); `f_enableNonLivePlotRadioButtons(false)`. Also unconditionally zeroes all 4 Profielen period radios (no action) and repeats value-0 + disable. (The duplicated tail is sloppy but harmless — port once.) |
| `f_enableNonLivePlotRadioButtons` | `(boolean)` | CHANGED | Iterates `c_resultsUIModeButtons` + `c_chartButtons` (`CustomButton.setEnabled`) instead of 3 old radio groups; also enables/disables Profielen's 4 period radios, Profielen export button, `chartNetbelasting.radio`, `chartBalans.radio_period`. |
| `f_styleAllCharts` | `(Color,Color,Double,LineStyle)` | CHANGED | Now styles 15 agents (+ConnectionCosts, CAPEXAndOPEX, TotalCosts, Bars, CO2). |
| `f_setAllCharts` | `()` | CHANGED | Drops the `b_showKPISummary` block; sets Profielen, Balans, Netbelasting, Sankey, GespreksleidraadBedrijven. |
| `f_activateChartBlocker` | `(List<OL_ResultScope>)` | INHERITED | Warning overlay `gr_chartBlocker` + `t_chartBlockerMessage`, NL lines verbatim: `- één aansluiting` / `- het hele gebied` / `- een groep van aansluitingen` / `- één trafo`. |
| `f_setChart*_Presentation` (15×) | `(Integer,Integer,boolean)` | INHERITED | Null-safe x/y + visibility per agent group; `f_setAllChart_Presentations` fans out to 14. |
| REMOVED | | **REMOVED** | `f_setChart_Energy`, `f_setChart_Economic` (→ `f_selectChart`), `f_styleResultsUIHeader`, `f_setCB_KPISummary_Presentation`, `f_initializeResultsUIMainRB`, `f_initializeChartSelectionRB_*`. |
| `AdditionalClassCode` | | CHANGED | Now only `public ShapeGroup getGr_resultsUIHeader()`. **REMOVED public getters** `getCheckbox_KPISummary`, `getResultsUIModeRadioButtons`, `getEnergyRadioButtons`, `getEconomicRadioButtons` — library API break; loader must use `f_selectResultsUIMode` / `f_selectChart` / `f_enableLivePlotsOnly` / `f_enableNonLivePlotRadioButtons`. |

COUNT RECONCILES vs G1: 5 added (`f_initializeChartSelection_Sustainability`, `f_selectResultsUIMode`,
`f_selectChart`, `f_resetChartVisibility`, `f_enablePublicVersion`; `f_enableLivePlotsOnly` is the 6th but
counts as moved-in from the loader), 3 renamed, 4 removed (2 functions + 2 chart-set dispatchers) — matches
G1 §1b within its rename/move bookkeeping.

### State (Variables.xml) — the new header state, complete

| id | type | init | status |
|---|---|---|---|
| `c_resultsUIModeButtons` | ArrayList\<CustomButton\> | 3 composites (rect+text+image+styling) | NEW |
| `c_chartButtons` | ArrayList\<CustomButton\> | 6 composites (rect+text+styling, no image) | NEW |
| `map_ResultsUIModeToChartTypes` | Map\<OL_ResultsUIMode, List\<OL_ChartTypes\>\> (static param) | §1d literal | NEW |
| `map_ResultsUIModeToLoadedChartTypes` | Map\<…\> | built at init | NEW |
| `map_resultsUIModeButtonToResultsUIMode` | Map\<CustomButton, OL_ResultsUIMode\> | built at init | NEW |
| `map_chartButtonToCurrentChartType` | Map\<CustomButton, OL_ChartTypes\> | rebuilt per mode switch | NEW |
| `map_chartTypeToName` | Map\<OL_ChartTypes, String\> | §1c table | NEW |
| `map_resultsUIModeToName` | Map\<OL_ResultsUIMode, String\> | Energie/Financieel/Duurzaamheid | NEW |
| `map_ResultsUIModeToDefaultImageIndex` | Map\<OL_ResultsUIMode, CustomButtonImageSelection\> | (0,1,0,0)/(2,3,2,2)/(4,5,4,4) | NEW |
| `v_UIModeButtonDefaultStyling` / `Selected` / `Disabled` | CustomButtonStateStyle | teal-white-teal / white-black-teal / silver-white-silver | NEW |
| `v_chartButtonDefaultStyling` / `Selected` / `Disabled` | CustomButtonStateStyle | teal-white-null / white-black-null / silver-white-null | NEW |
| `v_selectedObjectText` | String | `"het hele model"` | NEW |
| `v_selectedChartText` | String | `"elektriciteitsprofielen"` | NEW (dangling — ledger #6) |
| `v_shadowColor` | Color | `new Color(239,239,239)` | NEW |
| `v_selectedChartType` | OL_ChartTypes | `PROFILES` | INHERITED |
| REMOVED | | | `b_showKPISummary`, `rb_chartType_Energy`, `rb_chartType_Economic`, `rb_resultsUIMode`, `c_loadedChartTypes_Energy`, `c_loadedChartTypes_Economic` |

New OptionLists in `results_UI.alpx`: `OL_ResultsUIMode` {ENERGY, ECONOMIC, SUSTAINABILITY},
`OL_heatmapColorSetting` {MAX, TRAFO, FIVEKW}. `OL_ChartTypes` unchanged (14 members, KPISUMMARY already
existed). `OL_RadioButtonSetup` still declared in the alpx but no longer consumed (dead enum — do not port).

### CustomButton class contract (Class.CustomButton.java, 195 lines, NEW)

- Fields: `ShapeRectangle button` (required), optional `ShapeText text`, optional `ShapeImage image`;
  `enabled` (default true), `selected` (default false); `CustomButtonStyling` (record of 4
  `CustomButtonStateStyle`: default / selected / disabled / disabledAndSelected);
  `CustomButtonImageSelection` (record of 4 image indices, same state order).
- API: `setText(String)` (throws if no text shape), `reStyle(styling)`, `reConfigureImageIndexes(sel)`,
  `clickButton()` (fires `button.onClick(0,0)`), `setEnabled(boolean)`,
  `setSelected(boolean select, boolean executeOnClick)`, `setVisible(boolean)` (rect+text+image),
  `isEnabled/isSelected/isVisible`, static `createCustomButtonImageSelection(int)` (all-4-same),
  default styling helper (disabled = silver).
- State machine: enabled×selected → one of the 4 styles; style = fill + text color + line color/style/width;
  image index switched in lock-step. Constructor throws if rect or styling null.

---

## 3. ChartNetbelasting — congestion heatmap view (NEW view inside existing agent)

### 3a. View selection

`radio` (native Control RadioButtons, CHANGED 2-way→**3-way**, HORIZONTAL, default 0, font Dialog 10):

| value | button label (verbatim) | shows | also writes |
|---|---|---|---|
| 0 | `Jaar overzicht` | `gr_year` | `uI_Results.v_selectedChartText = "de belastingduurkromme"` |
| 1 | `Per seizoen` | `gr_details` | `… = "de belastingduurkrommes"` |
| 2 | `Heatmap` | calls `f_makeHeatmapTrafo()` then shows `gr_heatmap` | `… = "de heatmaps"` |

**The separate toggle `rect_heatmapbutton` + `text_heatmapbutton` (TextCode
`gr_heatmap.isVisible() ? "Bekijk belastingduurkromme":"Bekijk heatmap"`, OnClick toggles gr_heatmap↔gr_year,
writes `"de congestie heatmap"`) carries `ExcludeFromBuild=true` on BOTH shapes** — it does not exist at
runtime. The radio option 2 is the only live entry to the heatmap. (G1 described the toggle as live —
correction; spec status: REMOVED-at-build, keep out of the port.)

### 3b. `gr_heatmap` contents

- **288 tile `Rectangle`s** named `jan0..jan23, feb0..feb23, … dec0..dec23` (MIXED English/Dutch month
  abbrevs: `mar` and `may` are English, `okt` is Dutch — full set jan, feb, mar, apr, may, jun, jul, aug,
  sep, okt, nov, dec), each ≈16.24×27.44 px, grid = 12 month-rows × 24 hour-columns. Tiles are **display-only: zero
  OnClickCode on any tile** (no per-tile interaction — colors are the whole UI).
- **36 axis label `Text`s**: 24 hour labels `0`..`23` (columns) + 12 month labels `Januari, Februari, Maart,
  April, Mei, Juni, Juli, Augustus, September, Oktober, November, December` (rows). SansSerif.
- **3 scaling buttons** (inside `gr_heatmap`, so only visible in heatmap view), RoundedRectangle 85×20 +
  Text `HOLONline2` 12:

| id (rect/text) | label (verbatim) | OnClick |
|---|---|---|
| `button_1` / `text_button1` | `Max waarde` | `v_heatmapColorSetting = OL_heatmapColorSetting.MAX; f_makeHeatmapTrafo(); f_resetButtonColors(); text_button1.setColor(darkGray); button_1.setFillColor(v_chartButtonSelectedColor);` |
| `button_2` / `text_button2` | `Netcapaciteit` | same with `TRAFO` |
| `button_3` / `text_button3` | `5 kW huis` | same with `FIVEKW` |

(NB: the G1 note's shorthand "trafo / 5 kW" — verbatim labels are `Netcapaciteit` and `5 kW huis`.)
`f_resetButtonColors()` restores all 3 to `v_chartButtonBaseColor` (teal) + white text; commented-out
button_4 lines exist (no 4th button — dead comment).

COUNT RECONCILES: gr_heatmap = 288 tiles + 36 axis texts + 3 button rects + 3 button texts = 330 shapes;
288 verified by direct `<Rectangle>` count, 39 `<Text>` elements in the group region (36 axis + 3 button).

New agent Variables.xml (file itself is NEW — agent had none): `v_heatmapTiles` (`ShapeRectangle[][]`),
`v_chartButtonBaseColor` (teal), `v_chartButtonSelectedColor` (white), `v_heatmapColorSetting`
(`OL_heatmapColorSetting`, init `MAX`).

### 3c. Data + algorithm — `f_makeHeatmapTrafo()` (no-arg, NEW)

1. Data: `I_EnergyData data = uI_Results.f_getSelectedObjectData()`;
   `J_AccumulatorMap<OL_AssetFlowCategories> dataset = data.getRapidRunData().am_assetFlowsAccumulators_kW`.
2. Scaling limit from `v_heatmapColorSetting`:
   - `FIVEKW` → 5 (kW);
   - `MAX` → year peak = `max(|ds_loadDurationCurveTotal_kW.getYMax()|, |getYMin()|)` from
     `getRapidRunData().getLoadDurationCurves()`;
   - `TRAFO` → `getRapidRunData().connectionMetaData.getContractedDeliveryCapacity_kW()`;
   - default → MAX behaviour.
3. Per category in `dataset.keySet()`: skip unless in `uI_Results.v_electricAssetFlows`
   (15-member EnumSet, filled in UI_Results AOC StartupCode); sign = +1 if in
   `uI_Results.v_consumptionAssetFlows` (8-member EnumSet) else −1 (production negative).
   Walk the raw year series `acc.getTimeSeries_kW()` at `acc.getSignalResolution_h()`;
   month lengths `{31,28,31,30,31,30,31,31,30,31,30,31}` (non-leap, 8760 h);
   `hour = (s * res_h) % 24`; keep the **absolute-max signed value** per (month, hour) cell →
   `peakMap[12][24]`.
4. Color every tile: `f_heatmapColorTrafo(peakMap[m][h], limit)`.
5. Refresh path: `f_setCharts()` (non-GRIDNODE branch) ends with `f_initHeatmap()` (rebuilds the 12×24
   tile array from the named shapes — the **correct** array, incl. may19/20/21); scaling-button clicks and
   radio value 2 call `f_makeHeatmapTrafo()`. GRIDNODE scope returns early — no heatmap init for trafos
   (radio option 2 on a GridNode recolors with whatever data f_getSelectedObjectData returns — see
   Onzekerheden).

### 3d. Color scale — `f_heatmapColorTrafo(double value_kW, double limit)`

`t = min(|value|/limit, 1.2)`; delivery (value ≥ 0): wit→geel (t<0.5, B: 255→0) → geel→oranje (t<0.9,
G: 255→128) → oranje→rood (t<1.0, G: 128→0) → rood→donkerrood (t≥1.0, R: 255→128 over t 1.0–1.2).
Feed-in (value < 0): wit→groen (t<0.5) → groen→blauw (t<0.9) → blauw (t<1.0) → donkerblauw (t≥1.0,
B: 255→128). **BUG (ledger #5): traceln on every tile → 288 debug lines per render** — strip in port.

### 3e. Local defect (ledger #3)

The **fallback** tile-array literal inside `f_makeHeatmapTrafo` has the May row typo:
`…may18, may22, may22, may22, may22, may23` — cells (Mei, 19/20/21) share tile may22 and tiles
may19/20/21 are never colored **when the fallback path runs** (v_heatmapTiles null). `f_initHeatmap` has
the correct row, and f_setCharts calls it first, so the bug is normally masked — but radio option 2 /
scaling buttons before any f_setCharts would hit it. Port intent: one correct 12×24 mapping, single source.

Restyle-only extras in this agent: `plot_jaar.setColor(0, teal)`, KPI-group repositioning removed, new
`gr_KPIs` regroup, title `txt_netbelasting` = `NETBELASTING` (`HolonBLOCK2` 20 bold) + divider `line_batteries`.

---

## 4. ChartProfielen — consumption heatmap view (NEW view inside existing agent)

### 4a. View toggle

Group `button_seeHeatmap` (`XCode=380/YCode=560`) = `roundRectangle2` (140×30, teal, r=7, OnClick) +
`text_heatmapbutton` (TextCode `gr_heatmap.isVisible() ? "Bekijk jaarprofiel":"Bekijk heatmap"`,
`HOLONline2` 12, white). OnClick toggles:
- heatmap visible → hide `gr_heatmap`, show `gr_chartsYear`, `uI_Results.v_selectedChartText = "de jaarprofielen"`;
- else → show `gr_heatmap`, hide `gr_chartsYear`, `… = "de consumptie heatmap"`.

This toggle IS live (unlike Netbelasting's). It only makes sense on the Jaar Overzicht period (the button
and gr_heatmap live in the year view cluster; `gr_chartsYear` is the NEW regroup of the year charts).

### 4b. `gr_heatmap` contents

Same anatomy as Netbelasting minus buttons: **288 `Rectangle` tiles** `jan0..dec23` (≈16.24×27.44) +
**36 axis `Text`s** (hours `0`..`23`, months `Januari`..`December`); zero OnClickCode on tiles.
`XCode=290/YCode=290`. COUNT RECONCILES: 288 + 36 = 324 shapes.

Variables delta: + `v_heatmapTiles` (`ShapeRectangle[][]`); − `v_weekLabel` (ShapeText variable —
replaced by static Levels text `v_weeklabel`, see 4d). `v_periodRadioButton` (ShapeRadioButtonGroup
pointer) unchanged.

### 4c. Data + algorithm — `f_makeHeatmapConsumption(J_AccumulatorMap<OL_AssetFlowCategories> dataset)`

Called from `f_addElectricityFlows_Year` (i.e. the Jaar branch of `f_setCharts`, non-coop-subdivision
path only) as: `f_initHeatmap(); f_makeHeatmapConsumption(dataObject.getRapidRunData().am_assetFlowsAccumulators_kW);`

1. **ALL categories** in the map (no electric filter, no sign flip — consumption AND production energy sum
   together): `heatmap[m][hour] += ts[sampleIndex] * res_h` → **kWh energy totals** per (month, hour)
   accumulated over the whole year (same month-walk as 3c).
2. Normalize min–max over all 288 cells: `norm = (v-min)/(max-min)` (0 if flat).
3. Color: `f_heatmapColorConsumption(norm)`: wit→geel (t<0.5, B: 255→0) → geel→rood (0.5≤t<0.75,
   G: 255→0) → rood→donkerrood (t≥0.75, R: 255→128). No traceln here.

### 4d. Period radios + peak-moment info (context the heatmap sits in)

Four alternative period radio groups (one visible at a time, chosen in `f_setCharts` by
`getStoreTotalAssetFlows()` × scope==GRIDNODE; all `ActionCode: f_setCharts();`, default 0, HORIZONTAL):

| id | buttons (verbatim) | used when |
|---|---|---|
| `rb_periodIncludingYear` | `Live Simulatie` / `Winter Week` / `Zomer Week` / `Jaar Overzicht` | no rapid-run peaks, non-GridNode |
| `rb_periodPeaksIncludingYear` | `Live Simulatie` / `Hoogste afname` / `Laagste afname` / `Jaar Overzicht` | rapid-run peaks, non-GridNode |
| `rb_periodExcludingYear` | `Live Simulatie` / `Winter Week` / `Zomer Week` | no peaks, GridNode |
| `rb_periodPeaksExcludingYear` | `Live Simulatie` / `Hoogste afname` / `Laagste afname` | peaks, GridNode |

Plus `radio_energyType` (`Alleen elektriciteit` / `Alle energiedragers` / `Netto Balans`,
VisibleCode hides it on GRIDNODE scope) and `radio_periodLive` (`Week` / `Dag`).
Period case labels write `v_selectedChartText`: case 0 `"de live profielen"`, case 1 (winter/hoogste)
`"de hoogste afname"`, case 2 (zomer/laagste) `"de laagste afname"`, case 3 `"de jaarprofielen"`;
cases 1 & 2 also `gr_hoogsteMomentInfo.setVisible(true)` — NEW info box (teal rounded 320×35) whose text
`v_weeklabel` (now a **static Levels Text**, `HOLONline2` 14; the old AOC-built dynamic ShapeText +
StartupCode is deleted) is written by the week plotters:
`"Hoogste invoeding op: " / "Laagste afname op: " / "Hoogste afname op: " / "Laagste invoeding op: " + dd-MM-yyyy HH:00`
(from `f_getDateTimeFromHour(peakTime_h)` with `getRapidRunData().getPeakWeekStart_h(peakTime_h)`);
cleared to `""` in `f_resetCharts`. Net-balance Year case **throws** ("The Net Balance Year Graph does not
exist."), GridNode Year throws too — INHERITED behaviour.

Export: restyle to `gr_exportMenuButton` / `gr_exportMenuButtonDisabled` (+`txt_buttonExport(Disabled)`,
`line_exportMenu`); `f_enableExportFunctionality(boolean)` (NEW, called by `f_enablePublicVersion`) gates
`b_exportFunctionalityEnabled`, and `f_enableExportButton` respects it. 6 numbered `rect_radioButtons1..6`
backgrounds replace the single old one.

AdditionalClassCode (public surface consumed by UI_Results/loader): `getPeriodRadioButton()`,
`getAllPeriodRadioButtons()` (list of the 4), `getEnergyTypeRadioButton()`, `getChartGroupWeek()`,
`getChartGroupYear()`.

### 4e. Dead code — DO NOT PORT (ledger #4)

Profielen also contains a copied pair `f_makeHeatmapTrafo(J_AccumulatorMap, double trafoCapacity_kW)` +
`f_heatmapColorTrafo(double t, double trafoCapacity_kW)` that is **never called**; the color function
references undefined `value_kW` and re-declares `t` inside both branches → **does not compile if reached**,
and the tile-array literal repeats the May-row typo. Live path is exclusively the Consumption pair + shared
`f_initHeatmap` (correct array).

---

## 5. Per-chart deltas — every other Chart* agent

**Code delta for the seven 2-file agents is exactly the 1-line `f_setSelectedObjectDisplay` x→null change**
(verified per agent, §1e). GTO, Gelijktijdigheid, GespreksLeidraad, KPISummary, TotalCosts,
GespreksleidraadBedrijven: **zero code change** — restyle only. J_RapidRunData accessor usage of ALL agents
except Netbelasting/Profielen is **unchanged vs baseline** (restyle-only from the engine's perspective).

| Agent | Status | LEVELS delta (source-verified names from G1, carried) |
|---|---|---|
| ChartArea | restyle-only | +`line_centerX`, `line_centerY` (editor guides) |
| ChartBalans | restyle-only + 1-line code | buttons rebuilt as rect+text (`rect_monthlyDetails`+`text_monthlyDetails`, `rect_electricityChart1`+`text_electricityChart1`) |
| ChartBars | restyle + **API change** | `getButton_monthlyDetails()` now returns **`ShapeGroup`** (was ShapeButton); `getRadio_period()` unchanged; monthly-details/electricity buttons rebuilt as rect+text; +`txt_barsTitle` |
| ChartBatteries | restyle-only + 1-line code | +`txt_batteries` title; −`rect_radiobuttons` |
| ChartCAPEXAndOPEX | restyle-only + 1-line code | +`line_capexOpex`, `line_total`, `rect_close`; −`rect_headerKPI` |
| ChartCO2 | restyle-only + 1-line code | +`rect_selectedSupportChart`+`txt_selectedSupportChart`, `line_CO2EmissionChart`; −`rect_headerKPI` |
| ChartConnectionCosts | restyle-only + 1-line code | +`gr_individualConnectionCostsComponents` (regroup), `line_connectionCosts`; −`rect_headerKPI` |
| ChartEnergyCosts | restyle-only + 1-line code | +`line_energyCosts`; −`rect_headerKPI` |
| ChartGTO | restyle-only | GTO graph + warning repositioning (HEAD commit); −`rect_header` |
| ChartGelijktijdigheid | restyle-only | font swap only |
| ChartGespreksLeidraad | restyle-only | 1259-line restyle: −`rect_rb`, `rect_rbGSLD`; +`line_GSLD` |
| ChartGespreksleidraadBedrijven | restyle-only | −`rect_GSLDSummary2/3`, `rect_resultsSmall3`; +`rect_gesprekleidraadBedrijven` |
| ChartKPISummary | **biggest pure restyle** (3046 lines, code untouched) | oval KPIs → tile dashboard: +`gr_overloadKPI(Circle)`, `gr_selfSufficientKPI(Circle)`, `gr_totalConsumption/Import/Export` tiles, `rect_background*` per energy carrier, `im_electricity/im_gas*` icons; −`gr_exitSummaryKPI`/`rect_exitKPI` (exit button gone — it is now a (currently unreachable) full chart, not an overlay) |
| ChartSankey | cosmetic | SVG canvas 400×600→**500×560** (both `svg2d` init and draw rect in `f_setSankey`); `f_setSelectedObjectDisplay(230,10)`→(240,10) |
| ChartTotalCosts | restyle-only + 1-line? | −`rect_headerKPI`; fonts. NOTE: HEAD source still reads `f_setSelectedObjectDisplay(230, 60, true)` — x NOT nulled here (see Onzekerheden) |

Cross-agent restyle signature: fonts SansSerif/Yu Gothic UI → `HOLONline2` / `HolonBLOCK2` in all 18
agents; each chart gets a `HolonBLOCK2` all-caps title (`NETBELASTING`, `PROFIELEN`, …) + divider line.

---

## 6. Mode lists per the demo settings (Demo_Bedrijventerrein `UI_remake`)

`f_setSettings` supplies (ADD-ORDER = on-screen chart-button order):

| Mode | list (ADD-ORDER) | resulting buttons |
|---|---|---|
| Energie | `PROFILES, BAR_TOTALS, LOAD_DURATION_CURVES, SANKEY` | Profielen · Totalen · Netbelasting · Energie stromen (4 of 6 slots; PROFILES already first so force-first is a no-op) |
| Financieel | `CAPEX_AND_OPEX, CONNECTION_COSTS, ENERGY_COSTS, TOTAL_COSTS` | CAPEX · Aansluiting · Energie kosten · Totaal |
| Duurzaamheid | `CO2` | CO2 Uitstoot |

Commented-out available in the demo Energy list: `BATTERY, CO2, GESPREKSLEIDRAAD,
GESPREKSLEIDRAAD_BEDRIJVEN, GTO, KPISUMMARY` — of which **CO2 and KPISUMMARY would THROW** if uncommented
into the Energy list (wrong-mode / no-mode). All 3 mode buttons appear with the demo settings; Economic and
Sustainability render against tariffs/taxes/CAPEX-OPEX/CO2-factor data the lux2 port does not serve yet —
G3 either serves those modules or ships the demo with those two lists empty (mode buttons then vanish,
by design). The heatmaps themselves need no blocked module — only full asset-flow time series.

## 7. Engine data needs (J_RapidRunData — the port's serving contract)

New/heavier (the two heatmaps):
- `getRapidRunData().am_assetFlowsAccumulators_kW` → `J_AccumulatorMap<OL_AssetFlowCategories>`; per
  category `ZeroAccumulator.getSignalResolution_h()` **and `getTimeSeries_kW()` (full-year raw array)** —
  must be served at GC, GridNode(trafo) and EnergyCoop scope, not just aggregates. (Netbelasting filters
  client-side via `uI_Results.v_electricAssetFlows` / signs via `v_consumptionAssetFlows`; Profielen uses all.)
- `getRapidRunData().connectionMetaData.getContractedDeliveryCapacity_kW()` (+`getContractedFeedinCapacity_kW`,
  `…Known()` flags — pre-existing) — TRAFO scaling + duurkromme limits.
- `getRapidRunData().getLoadDurationCurves().ds_loadDurationCurveTotal_kW` `getYMax/getYMin` — MAX scaling
  (pre-existing accessor, new use) + the 7 other duurkromme datasets (unchanged).
- `getRapidRunData().getFlexPotential()` (Pair) — growth KPIs (unchanged).
- `getRapidRunData().getPeakWeekStart_h(h)`, `assetsMetaData.activeAssetFlows`,
  `am_dailyAverageConsumption/ProductionAccumulators_kW`, live-data maps — unchanged contract.

## 8. Cross-repo contract (for the loader/demo ports)

1. `f_initializeResultsUI(List, List)` → `(List, List, List, boolean)`; loader's `f_connectResultsUI`
   already passes the Sustainability list + public-version boolean (interface delta §30/§50);
   `Class.Settings.java`: −`showKPISummary`, +`resultsUISelectedChartTypes_Sustainability`.
2. Removed public API (§2 last rows). Replacements: `f_selectResultsUIMode(CustomButton)`,
   `f_selectChart(int)`, `f_enableLivePlotsOnly()`, `f_enableNonLivePlotRadioButtons(boolean)`,
   `getGr_resultsUIHeader()`.
3. `ChartBars.getButton_monthlyDetails()` returns `ShapeGroup`.
4. New enums the settings/loader layer must know: `OL_ResultsUIMode`, `OL_heatmapColorSetting`.
5. Every embedded `UI_Results` instance in the loader carries the 7 map parameters (they are UI_Results
   parameters, hence embed-visible); the loader only supplies chart-type lists.
6. UI_company's chart presets are marked TEMPORARY hardcode — spec targets
   `settings.resultsUISelectedChartTypes_*`, not that hardcode.

## 9. Defect ledger (carried from G1 + G2 findings) — spec the INTENT, not these literals

| # | Where | Defect | Verdict / port guidance |
|---|---|---|---|
| 1 | `f_showCorrectChart` | `case KPISUMMARY:` missing `break` → falls through into CO2 (draws both) | confirmed in HEAD; port as independent cases |
| 2 | mode maps | KPISUMMARY in no mode list and has no `map_chartTypeToName` entry → unreachable; selecting it in settings throws at init | confirmed; decide a mode home or delete the chart type |
| 3 | Netbelasting `f_makeHeatmapTrafo` fallback array | May row `may22`×4 replaces may19–21 (masked because `f_initHeatmap` runs first via f_setCharts, unmasked on direct radio/button entry) | confirmed; single correct array in port |
| 4 | Profielen dead `f_makeHeatmapTrafo`/`f_heatmapColorTrafo` pair | never called; undefined `value_kW`, shadowed `t`, May typo — non-compiling if reached | confirmed; do not port |
| 5 | Netbelasting `f_heatmapColorTrafo` | `traceln` per tile → 288 log lines per render | confirmed; strip |
| 6 | `v_selectedChartText` | 7+ writers (Netbelasting radio, Profielen toggle + 4 period cases, dead Netbelasting toggle), zero display consumers | confirmed; wire into header sentence or drop |
| 7 (G2) | Netbelasting `rect_heatmapbutton`/`text_heatmapbutton` | `ExcludeFromBuild=true` on both — the duurkromme↔heatmap toggle described in G1 does not exist at runtime; radio option `Heatmap` is the only entry | G2 source finding; do not port the toggle |
| 8 (G2) | `f_setResultsUIHeader` | y-branch guards on `location_x != null` (copy-paste), so `(null, y, …)` never moves y | INHERITED (present in old baseline); port intent |
| 9 (G2) | `f_initializeChartSelection_Energy` vs `_Economic/_Sustainability` | trim-before-validate vs validate-before-trim — a wrong-mode chart at index ≥6 is silently dropped in Energy but throws in the other two | G2 source finding; pick one rule, flag to owner |
| 10 (G2) | `f_createNewDataSetDividedByValue` | `new RuntimeException("Can't divide…")` constructed but never thrown (divide-by-zero guard is a no-op) | INHERITED-style no-op guard; port as real guard or drop |
| 11 (G2) | Energy trim order | force-PROFILES runs **before** the max-6 trim, so a 6-chart list without PROFILES becomes 7 and silently loses its last configured chart | behaviour to reproduce or flag — document in settings guidance |

## 10. Acceptance criteria (condensed)

1. Header shows 1–3 mode buttons in fixed order Energie → Financieel → Duurzaamheid; a mode button exists
   iff its settings list is non-empty (Energy always).
2. ≤6 chart buttons per mode, labelled per `map_chartTypeToName`, in settings-list ADD-ORDER; Profielen
   forced present-and-first in Energie; wrong-mode chart in settings ⇒ init error.
3. At init: Energie mode + Profielen selected and drawn; selected mode/chart button = white fill + black
   text (+black icon for mode), others teal/white; disabled = silver.
4. Header sentence = `Je bekijkt nu naar resultaten van: ` + scope-dependent object text (≤40 chars).
5. Netbelasting: 3-way radio `Jaar overzicht`/`Per seizoen`/`Heatmap`; heatmap = 12×24 congestion peak-kW
   tiles (delivery wit→geel→oranje→rood→donkerrood, feed-in wit→groen→blauw→donkerblauw, cap 1.2×limit)
   with scaling buttons `Max waarde`/`Netcapaciteit`/`5 kW huis`; no tile interaction.
6. Profielen: on `Jaar Overzicht`, `Bekijk heatmap`↔`Bekijk jaarprofiel` toggle to the 12×24 min-max
   normalized kWh consumption heatmap (wit→geel→rood→donkerrood); winter/zomer (or hoogste/laagste) views
   show the peak-moment info box (`gr_hoogsteMomentInfo`/`v_weeklabel`).
7. `enablePublicVersion=true` hides the Profielen Excel export; live-plots-only mode forces Energie +
   Profielen + Live and disables all mode/chart buttons and non-live radios.
8. KPI summary remains a redesigned tile dashboard pending a mode home (currently unreachable — owner call).

## Onzekerheden

1. **ChartTotalCosts `f_setSelectedObjectDisplay(230, 60, true)`** — G1 lists the "seven 2-file agents"
   x→null change, but TotalCosts HEAD still passes 230. Either G1's seven excluded TotalCosts (its table
   row says only "−rect_headerKPI; fonts") or the change was reverted; source wins: **x stays 230 here**.
2. **GridNode scope + Netbelasting heatmap**: `f_setCharts` returns before `f_initHeatmap()` on GRIDNODE,
   yet the `Heatmap` radio option remains clickable and `f_makeHeatmapTrafo` then reads
   `uI_Results.f_getSelectedObjectData()` (the last non-GridNode object, not the GridNode). Whether the
   radio is meant to be hidden for trafo scope is not expressed in source. Flag to owner.
3. **`v_selectedChartText` destination** — presumed second header sentence; no consumer exists in any
   Levels TextCode (grep across the agent). Intent unconfirmed.
4. **Exact header pixel layout** (background rect offsets vs. runtime XCode/YCode of `gr_resultsUIHeader`,
   `-170` y-shift) reproduced from design values; the Svelte port should re-derive layout from the visual,
   not these AnyLogic canvas numbers.
5. **`Energiestromen` vs `Energie stromen`**: the design-time placeholder text of `txt_header_chartbutton4`
   is `Energiestromen` (one word) but the runtime map writes `Energie stromen` (two words). Runtime wins;
   noted because screenshots of the AnyLogic editor may show the one-word variant.
6. **`OL_ChartPeriod`** {LIVE, ZOMER, WINTER, JAAR} exists in the alpx; no delta observed — assumed
   INHERITED and out of this slice's scope.

## Verification

> G2 independent verify pass (reader≠writer), 2026-07-25. All counts re-derived from
> `scratchpad\ru-remake\_alp` + `scratchpad\il-remake\_alp` + old baseline
> `C:\dev\lux-refactor\zero_results_UI-main\zero_results_UI-main\_alp`; no reliance on G1/writer notes.

**Counts reconciled (17/17):**
1. Header shapes 24/24 (3 bg + 9 mode + 12 chart), 9/9 clickable — recounted from `Level.level.xml`.
2. Top-level `UI_Results` groups 5/5.
3. `gr_charts` presentation groups: spec said 15, source has **16** (incl. Gelijktijdigheid) — FIXED.
4. `f_resetChartVisibility` hides 15 groups + blocker 16/16 setVisible(false) calls — confirmed (Gelijktijdigheid excluded).
5. Mode buttons 3/3 (ids, x −279/−85.67/107.66, OnClick `f_selectResultsUIMode(c_resultsUIModeButtons.get(i))`, placeholders Energie/Financieel/Duurzaamheid) — verbatim.
6. Chart buttons 6/6 (ids, 90×20, OnClick `f_selectChart(0..5)`, placeholders incl. one-word `Energiestromen`) — verbatim.
7. `OL_ChartTypes` 14/14 members in alpx, in the exact order listed; 13/13 `map_chartTypeToName` entries (incl. `//s kosten"` and `// & Onderhoud"` remnants verbatim); KPISUMMARY absent from map — confirmed.
8. Mode membership 8+4+1=13 — literal `Map.of` in Variables.xml matches §1d exactly.
9. UI_Results functions: 44 in Functions.xml; all §2 rows spot-checked against source bodies; removed functions all present in old baseline and absent in remake.
10. Netbelasting `gr_heatmap`: 288/288 tile Rectangles, 39/39 Texts (36 axis + 3 button), 3/3 RoundedRectangle scaling buttons (`Max waarde`/`Netcapaciteit`/`5 kW huis`, OnClick MAX/TRAFO/FIVEKW) = 330 shapes.
11. Profielen `gr_heatmap`: 288/288 tiles + 36/36 texts = 324 shapes, 0 rounded rects.
12. EnumSets: `v_electricAssetFlows` 15/15 adds, `v_consumptionAssetFlows` 8/8 adds in AOC StartupCode.
13. `Class.CustomButton.java` 195 lines (194 newlines, no trailing newline) — matches.
14. `f_setSelectedObjectDisplay` call sites 16/16 match §1e values exactly, incl. TotalCosts `(230, 60, true)` (Onzekerheid 1 confirmed: x NOT nulled) and Netbelasting `(230, 50, true)`; but the `(null, y, true)` caller count was **8, not 9** — FIXED.
15. Mode/page ORDER: `f_initializeResultsUIHeaderButtons` add-order Energy→Economic→Sustainability re-read from source, ends `f_selectResultsUIMode(c_resultsUIModeButtons.get(0))`; chart-slot fill in list add-order in `f_selectResultsUIMode` — confirmed.
16. `f_styleAllCharts` 15/15 agents; `f_setAllCharts` 5/5; `f_setAllChart_Presentations` fans out 14/14.
17. Cross-repo: loader calls 4-arg `f_initializeResultsUI` at 4 sites (UI_company ×2 with hardcoded lists + `false`, UI_EnergyHub, Zero_Interface); `Class.Settings.java` has all 3 `resultsUISelectedChartTypes_*` fields, no `showKPISummary`; Bars/Profielen/UI_Results AdditionalClassCode surfaces verbatim.

**Slice-specific hazards re-verified:**
- **Max-6 rule**: `while(list.size()>6){traceln…; remove(get(6));}` present in all three `f_initializeChartSelection_*`; Energy order = force-PROFILES → trim → validate; Economic/Sustainability = validate → trim (ledger #9 and #11 both confirmed in source).
- **4-arg signature**: `f_initializeResultsUI(List<OL_ChartTypes> selectedChartTypes_Energy, List<OL_ChartTypes> selectedChartTypes_Economic, List<OL_ChartTypes> selectedCharts_Sustainability, boolean enablePublicVersion)` — verbatim (old baseline confirmed 2-arg).
- **Heatmap accessors**: `am_assetFlowsAccumulators_kW` → `getSignalResolution_h()` + `getTimeSeries_kW()`, `connectionMetaData.getContractedDeliveryCapacity_kW()`, `getLoadDurationCurves().ds_loadDurationCurveTotal_kW.getYMax()/getYMin()` (MAX = `max(max(0,YMax), |min(0,YMin)|)`), `getPeakWeekStart_h(h)` — all present at the stated call sites.
- Defect ledger #1 (KPISUMMARY missing `break`), #3 (fallback May row `may18, may22, may22, may22, may22, may23` — masked by correct `f_initHeatmap`), #4 (Profielen dead trafo pair: undefined `value_kW`, shadowed `t`, same May typo), #5 (traceln in BOTH color branches → 288 lines/render), #7 (`ExcludeFromBuild=true` on both toggle shapes), #8 (y-branch guards `location_x != null`, identical in old baseline), #10 (RuntimeException constructed, never thrown) — every one re-confirmed against HEAD source.
- Color thresholds (0.5/0.9/1.0/1.2 congestion; 0.5/0.75 consumption min-max) and consumption algorithm (ALL categories, `+= ts[i] * res_h` kWh, no sign flip) — line-verified.

**Errors found + fixed (4 + 1 wording):**
1. §1a: `gr_charts` holds **16** presentation groups, not 15 (Gelijktijdigheid was uncounted).
2. §1e: **8** agents (not 9) call `f_setSelectedObjectDisplay(null, y, true)`.
3. §3b: tile month prefixes are MIXED English/Dutch (`mar`, `may` English; `okt` Dutch), not "Dutch abbrevs".
4. §1e: the commented-out setText reads `"Je bekijkt nu gegevens van: "` (an intermediate copy), not the old baseline's `"Data van: "`.
5. §2 `f_resetChartVisibility` row reworded to "15 of the 16" for consistency with fix 1.

**Residual uncertainties:** (a) §6 demo mode-lists could not be independently re-derived — the
Demo_Bedrijventerrein repo is not among the provided sources (spec cites `REMAKE_DELTA - demo.md` §1a;
carried as-is). (b) §5 per-agent LEVELS deltas are G1-carried; spot-checked only Bars
(`getButton_monthlyDetails()` → ShapeGroup ✓) and Sankey (SVG 500×560 ✓), not exhaustively re-diffed.
(c) Existing Onzekerheden 1–6 all remain valid; Onzekerheid 1 (TotalCosts x=230) is now source-confirmed
fact, not uncertainty.
