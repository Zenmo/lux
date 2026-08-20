# Bringing variant 22 into the lux2 frontend

Read this whole file before touching anything.

---

## 1. The job

Rebuild the lux2 frontend's **right-hand results column** so it looks and behaves like
**variant 22** (the new design) of the `new-compact` design lab, and move that column's data reads onto the
**new typesafe API skeleton**.

## 2. What is in this zip

```
PROMPT.md      the short text to paste into the fresh session (this file is what it points at)
BRIEF.md       this file
design/        a runnable, self-contained copy of variant 22 — nothing else from the lab
  start.bat        double-click; serves on :5184 and opens ?v=v22&solo=1
  serve.mjs        the same server the lab uses, repointed at the bundled ./lux
  index.html       the lab page, cut down to the single v22 card
  variants/v22.js  THE DESIGN. 3 765 lines. The file header lists all seven changes and
                   `LAB_META['v22']` at the foot is the design record — read both first.
  variants/v22.css the design's stylesheet, 1 165 lines, all scoped to [data-var="v22"]
  variants/chartset.js  the lab's own catalogue of modes/charts/views/periods. READ §6 before
                   you let this anywhere near the app.
  model.js         the shared lab surface: the `.res__*` markup, `paintResult`, `reconcile`,
                   the free-window helpers. v22 builds ON this, so its DOM contract matters.
  lab.css          the shared `.res__*` styles (the surface v22 restyles under its own scope)
  tooltip.js       LAB.tip, the shared tooltip
  data/profile-2025.js  35 040 quarter hours of one real 2025 model run — the lab's stand-in
                   for the engine. See §6.
  lux/             a copy of frontend/src/lib/lux taken from main (tokens + fonts)
  CONTRACT.md      the lab's own rules for a variant
```

## 3. Read the design first, by running it

```
cd design
start.bat
```

Then drive it: the six cells across the top are **Mode / Chart / View / Carrier / Period /
Search**. Four charts are reachable — Profiles (three views), Totals (four carriers, two views
on electricity), Flows, Grid (three periods). Financial and Sustainability are deliberately
visible but out of service.

Then read, in this order:

1. the file header of `design/variants/v22.js` — seven numbered changes, each with its reason
2. `LAB_META['v22']` at the foot of the same file — `drive`, `why[]` (9 entries), `changed[]`
3. `design/CONTRACT.md` — how a variant is scoped

The `why[]` entries are the design arguments. They are the part worth preserving when the
implementation forces a compromise: if you cannot keep the mechanism, keep the reason.

---

## 4. What to read in the repo, on `main`

The results column and everything it touches. Line counts are from 20 August 2026.

| path | lines | what it is |
|---|---|---|
| `frontend/src/lib/components/ResultsPanel.svelte` | 1 683 | **the thing being redesigned.** The right-hand column: mode buttons, six chart-slot buttons, the KPI strip behind a toggle, the chart canvas |
| `frontend/src/lib/results.ts` | 247 | the chart/mode **registry** — modes, `MAX_CHART_SLOTS = 6`, `CHARTS[]` each with `available: boolean`. Registry-driven by rule (issue #5): screens are never hardcoded markup |
| `frontend/src/lib/charts.ts` | 1 702 | every ECharts option builder (`sankeyOption`, `netLoadOption`, `carrierTotalsOption`, `periodSplitOption`, …) plus the data types |
| `frontend/src/lib/components/ChartPanel.svelte` | ~120 | the ECharts wrapper. Takes `build()` and a **`height` prop (default 260)** — this is where variant 22's aspect cap lands |
| `frontend/src/lib/components/KpiCard.svelte` | ~60 | one key figure. The v22 key-figure rules change *which* cards are rendered, not this component |
| `frontend/src/lib/components/Panel.svelte` | small | the card shell around the column |
| `frontend/src/lib/components/SegmentedControl.svelte` | 301 | the pill rows the column already uses for views/periods |
| `frontend/src/lib/components/InfoPopover.svelte` | 139 | the ⓘ popup — v22 has the same affordance |
| `frontend/src/lib/App.svelte` | 1 705 | mounts `<ResultsPanel>` at **line 1579**, in the right rail (Z2) of a three-zone grid. Rail widths come from `--lux-rail-*` |
| `frontend/src/lib/lux/*` | — | the design tokens and fonts. **See §5 — this is the good news.** |
| `frontend/src/lib/i18n/labels.ts` | large | the string table. Every user-visible string goes through `t()`. The Dutch column is **frozen** for rows marked "remake" |
| `frontend/src/lib/chartInfo.ts` | 77 | the ⓘ text per chart |
| `frontend/src/lib/format.js` | 22 | `fmtMWh`, `fmt1`, `fmtPct`, `cssVar` … |
| `frontend/src/lib/api.js` | 140 | the data layer. §7 |
| `frontend/package.json` | — | Svelte 5, ECharts 6, `lux-shared` as a `file:` dependency |

Running it: `npm run dev` from the repo root starts `demo/frontend` (the runnable app that
consumes `frontend/` as a library). `start-lux.bat` starts the engine *and* the UI and waits
until both answer.

**I have not audited `charts.ts` or the full body of `ResultsPanel.svelte`.** I read their
headers, imports and structure to write this map. Read them properly before you plan.

---

## 5. What transfers literally — verified

**The whole token surface.** I compared the tokens the design uses against `main`:

- all **14** `--dv-*` tokens variant 22 draws with (`--dv-base --dv-hp --dv-ev --dv-pv
  --dv-batt --dv-net --dv-cap --dv-cat-1 … --dv-cat-7`) exist on `main` with **identical hex
  values**
- all **50** `--lux-*` tokens used across `v22.css` and `lab.css` exist on `main`

So every colour decision in variant 22 can be lifted across unchanged. The token *files* were
rewritten on main (`lux-tokens.css` went 248 → 612 lines) but the values the design depends on
did not move.

**The colour work itself.** Variant 22 fixed a real palette fault that is still live on `main`:
the palette has fewer colours than names — `--dv-hp` and `--dv-cat-2` are both `#0077bb`, and
`--dv-ev` and `--dv-cat-3` are both `#33bbee`. Six rows on the heat carrier drawn from those
names came out as four colours. Three token swaps fix it:

| what | was | now | why |
|---|---|---|---|
| Hot water | `--dv-cat-2` | `--dv-cat-1` | was the same hex as Space heating |
| Gas | `--dv-cat-3` | `--dv-cat-4` | was the same hex as the heat pump's electricity; orange is a flame |
| Fuel | `--dv-cat-7` | `--dv-cat-2` | `#bbbbbb` is all but the dark theme's own `--lux-text-muted` (`#b9b7b0`) |

Plus one rename: the net panel's two **translucent** legend marks were called
`--import`/`--export`, the same names the **solid** Totals segments and Sankey nodes use, and
being later in the stylesheet they repainted those too — a pale pink swatch beside a deep red
bar. They are now `--netimport`/`--netexport`. If the app's legend has the same shape, it
probably has the same bug.

Measured after the fix, in **both** themes: no two swatches inside one chart are closer than
**ΔE 24**. The only identical pair left is deliberate (Locally generated / Locally used on
Totals — the same quantity in two bars).

**The rules.** These are design decisions, not code, and they carry over as-is:

- **A graph is at most 0.75 as tall as it is wide.** The Sankey is the one exception, at 1:1.
- **A key figure must say something the picture cannot**, or it is not shown:
  - Profiles/Live → none (three panels and two legends already)
  - Profiles/Import-Export → Imported, Exported, Peak import, Peak export
  - Profiles/Consumption-Production → Consumption, Production, Self-consumption, Self-sufficiency
  - Totals → none (every bar carries its total, every part its value and share)
  - Flows → none (same, on the ribbons)
  - Grid → the peaks and the six limit rows
- **Time over a limit is counted in hours, not per cent** — a share needs a denominator and
  under a split the denominator moves.
- **A column that cannot use the window does not claim it** — when no graph can grow, the
  column ends at its content instead of stretching.
- **Search may only offer what the column can reach**, and every row must land on the picture
  that prints it. See §6.

---

## 6. What does NOT transfer — the traps

**① The lab's catalogue is not the app's registry.** `design/variants/chartset.js` invents 15
charts, 3 modes, 11 periods and a set of views, for a design study. The app's truth is
`frontend/src/lib/results.ts`, whose shape came from the AnyLogic remake and whose hard rule is
**max 6 charts per mode**, with Dutch labels frozen against the source. *Never overwrite
`results.ts` with the lab's catalogue.* Take the design's **shape** — a mode row, a chart row,
a view row, a period row, one chart at a time in a large canvas — and drive it from the
registry that is already there.

**② `DROPPED` and `MODE_OFF` are lab-local.** Variant 22 hard-codes six dropped charts and two
dead modes because the lab has no data for them. The app already has the honest equivalent:
`ChartDef.available: boolean`, and the "nog geen data" state. Drive the out-of-service
treatment from `available`, not from a copied constant.

**③ The SVG arithmetic does not port.** The lab draws every graph by hand into a 400-wide
viewBox and grows it with a three-pass fit loop. The app uses ECharts, and `ChartPanel` takes a
`height` prop. Express the cap as a ratio against the measured container width and set that
prop; do not port the viewBox mathematics.

**④ English labels.** The lab is English-only. Every user-visible string in the app goes
through `labels.ts` and the Dutch column is frozen for rows marked "remake". Any new wording
needs a row, not an inline string.

**⑤ The lab's data is a stand-in.** `data/profile-2025.js` is one real model run, hard-wired,
so the design could be judged against real shapes. The app gets its data from the engine. Use
the lab's numbers only to check that a picture *looks* right, never as a fixture.

**⑥ The 440 px column is the lab's, not the app's.** The lab draws a 440 px card; the app's
right rail is sized by `--lux-rail-*`. The design's proportions are ratios — treat them that
way. Variant 22 also deliberately breaks the lab's own 720 px column-height floor, because its
premise is a column as tall as the window; that premise has to be re-decided against the app's
three-zone grid, where the rail already has its own height behaviour.

**⑦ The search rule needs the app's own reachability test.** In the lab, "reachable" means
"not `DROPPED`, and its mode is not `MODE_OFF`". In the app it means `available === true` and
the chart is within its mode's six slots — note `results.ts` already has an `overflowCharts`
concept for charts pushed out of the six. Whatever the test is, apply it **where the search row
is built**, once, so no path can bypass it. That is the whole lesson of change 7: variant 21's
search was a hole straight through variant 21's own guard.

---

## 7. The API skeleton

The current model is mid-migration from a hand-rolled JSON server to a typesafe Kotlin Multiplatform API.
Both are live at once and the new one deliberately falls through to the old.

```
backend/shared/src/commonMain/kotlin/energy/lux/
  client/LuxClient.kt          abstract, @JsExport — fetchSimulationResult(), fetchDatasets()
  client/DefaultLuxClient.kt
  client/createHttpClient.kt   + .js.kt / .jvm.kt actuals
  dto/Dataset.kt               Dataset, DatasetList
  dto/RapidRunResult.kt        + DefaultRapidRunResult.kt
backend/UIService/src/main/kotlin/energy/lux/
  server/ApiServer.kt          http4k; falls through to the legacy CatalogServer
  endpoints/DatasetsEndpoint.kt
  endpoints/RapidRunResultEndpoint.kt
  endpoints/SessionSpecificEndpoint.kt
  service/SessionRegistry.kt
  service/SimulationSession.kt
```

The Kotlin/JS build output is consumed by the frontend as a `file:` dependency:
`"lux-shared": "file:../backend/shared/build/dist/js/productionLibrary"` — so **the shared
module must be built with gradle before `npm install` can resolve it.**

**What the frontend does today** — `frontend/src/lib/api.js`:

- `import { DefaultLuxClient } from 'lux-shared'` → `export const client`
- `client.fetchDatasets()` is used by **`isLive()`** and nothing else
- every real data read (`getCatalog`, `getResults`, `getGeo`, `postValues`, `getScope`,
  `getCoop`, `getCompany`, `postCompany`, `getCapacitySharing`) is still a raw `fetch` against
  the legacy `CatalogServer`

**So "integrate with the new API skeleton" means**, concretely:

1. work out which reads the redesigned results column actually needs (the v22 charts want:
   per-carrier totals, a net-load series, a sankey, a load-duration curve, and the key figures)
2. for each, either use a `LuxClient` method that exists, or **add** the DTO + endpoint +
   client method in `backend/shared` and `backend/UIService` — following the pattern
   `RapidRunResultsEndpoint.kt` sets, since that is the migration the last commit demonstrates
3. leave the legacy path working. `ApiServer` falls through on purpose; do not remove
   `CatalogServer` routes that other screens still use
4. run the backend tests: `./gradlew :shared:allTests :UIService:test`

**Confirm the scope of this with Bas before building endpoints.** Migrating the whole data
layer is a much larger job than restyling the column, and the two can be done in either order.
It is entirely reasonable to land the redesign against the existing `api.js` reads first and
migrate the endpoints second — say which you are doing.

---

## 8. Acceptance criteria

The design bundle is the reference. Measured at a 1280 px-wide viewport, 1000 px tall, light
theme, with the lab's own numbers:

| chart / view | graph aspect (h/w) | key figures |
|---|---|---|
| Profiles / Live | 0.560, 0.398, 0.460 | none |
| Profiles / Import-Export | 0.750 *(at the cap)* | 4 |
| Profiles / Consumption-Production | 0.695, 0.542 | 4 |
| Totals | — (bars) | none |
| Flows | 1.000 *(at the cap)* | none |
| Grid | 0.750 *(at the cap)* | 8 |

At a 1600 px-tall window every graph sits at exactly its cap (0.750, Sankey 1.000) and the
column then ends at its content rather than stretching.

The port is right when, in the app:

1. no graph is taller than 0.75 × its own width (Sankey: 1.0), at any window size
2. the key figures under each chart are exactly the sets in §5, and no others
3. Grid's over-limit figures read in hours
4. no chart's column stretches past its content when its graphs cannot grow
5. no two legend swatches inside one chart are closer than ΔE 20 in **either** theme, and every
   swatch is the colour of the thing it names
6. nothing the app cannot reach is offered by any selector or search, and every search row
   lands on the picture that prints it
7. every string comes from `labels.ts`
8. `npm run check` and `./gradlew :shared:allTests :UIService:test` pass

---

## 9. How to verify (this environment)

The preview browser here often does not composite frames, so:

- **screenshots fail.** Say so rather than pretending you looked. Measure instead.
- `requestAnimationFrame` and `ResizeObserver` do not fire. Note that `ChartPanel.svelte`
  already knows this and polls with `setTimeout` for its initial size — follow that precedent.
- `resize_window` does not deliver a `resize` event to the page; dispatch
  `window.dispatchEvent(new Event('resize'))` yourself, and report the hardware path as
  unverified.
- drive with real `PointerEvent`s through `javascript_tool`, read the DOM back, and count
  `window.addEventListener('error')`.
- to measure colour honestly: paint the computed colour onto a 1×1 canvas over the panel
  background, read the pixel back, convert to Lab. `getComputedStyle` returns
  `color(srgb …)` for `color-mix()` values and a naive number-scrape misreads it by 255×.

---

## 10. Decisions to put to Me before you build

2. **The column-fills-the-window premise.** It is variant 22's, and it breaks the lab's own
   720 px floor on purpose. The app's right rail sits in a three-zone grid with its own height
   rules. Does the premise survive the move, or does the column keep a fixed height? Answer: The new design is leading. If you need to break a rule used for the current UI design to make the new design. Its fine.
3. **The catalogue.** Variant 22 shows 4 charts, 3 views on Profiles, 7 periods on Totals, 3 on
   Grid. `results.ts` has a different set under a 6-slot rule. Which wins where they disagree? Answer: The new design is leading.
4. **The two dead modes.** In the lab they are hard-coded. In the app, Financial and
   Sustainability have charts with `available: false`. Should the mode go dark, or only its
   unavailable charts? Answer: The new design is leading.
5. **Dutch.** The lab is English. The app ships Dutch with an EN column. Every label in the
   redesign needs its Dutch, and for "remake" rows that Dutch is frozen. Answer: The UI should always be available in dutch And English. So also the new design should be made that way.

