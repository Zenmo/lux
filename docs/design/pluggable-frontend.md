# Pluggable frontend — design

Status: draft for review
Issues: [#5](https://github.com/Zenmo/lux2/issues/5) (parent), [#303](https://github.com/Zenmo/lux2/issues/303) (what modellers want pluggable), [#225](https://github.com/Zenmo/lux2/issues/225) (v1, partly landed), [#7](https://github.com/Zenmo/lux2/issues/7) (project template), [#276](https://github.com/Zenmo/lux2/issues/276) (logo links)

---

## 1. Purpose

`frontend/` is a Svelte library. A project — a business park, a neighbourhood, a region, later a
festival — consumes it from its own NPM package and must be able to decide what its screens show
without forking the library. [`LUX_ProjectTemplate`](https://github.com/Zenmo/LUX_ProjectTemplate) is
the consumer this has to serve.

This is **constrained customization**, not a plugin system (#5). The flexibility only needs to cover
what the cookie-cutter projects actually vary, not an open-ended surface.

Non-goal: a project rebuilding the app out of parts. The layout, the interaction model and the
component vocabulary stay the library's.

## 2. The actual problem

There are **three competing sources of truth** for "what does this screen show", and they disagree.
Collapsing them to one is the design work; adding options is the easy part.

| Source | What it currently decides | Verdict |
| --- | --- | --- |
| **Frontend props** (`LuxRenderOptions`) | `logos`, `chartSelection`, `inputTabs.electricity` | Keep — this is the target |
| **Backend** `ProjectSettings` → `GET /catalog` | `activeMapOverlayTypes` (live), `resultsUISelectedChartTypes_*` (**dead — never read**), `tabs → groups → sliders` (the entire input structure), `projectScenarios` | Retire the presentation parts |
| **Hardcoded frontend tables** keyed to literal ids | tab icon/colour/label, dataset icons, chart dispatch, map layers, the label table | Turn into registries |

Concretely today:

- `frontend/src/lib/components/map/MapLayersControl.svelte` reads
  `catalog.settings.activeMapOverlayTypes` — the backend decides which *building* colourings the map
  offers.
- `backend/UIService/.../ProjectSettings.java` also serves
  `results_ui_selected_chart_types_energy/economic/sustainability`. Nothing in `frontend/src` reads
  them. Two mechanisms for chart selection, one of them dead since [#230](https://github.com/Zenmo/lux2/pull/230).
- `ControlPanel.svelte` builds its tab row from `catalog.tabs`, then overrides the labels of exactly
  three ids (`electricity`, `warmte`, `mobility`) from the frontend's own table, and `TypeIcon`
  /`TypeTabs` CSS key icon and colour to those three plus `ehub`.

So: the backend configures presentation, the frontend overrides some of it, and a project can reach
neither cleanly. #5 already settled the direction out of this — stop letting the backend configure
the frontend, not lean on it further.

## 3. What landed already (v1, issue #225)

`frontend/src/lib/render-options.ts`:

```ts
export interface LuxRenderOptions {
    logos?: Component<{ height: number }>[]
    chartSelection?: Partial<Record<ResultsMode, readonly string[]>>
    inputTabs?: Record<string, { electricity?: InputTab }>   // keyed by dataset id
}
```

Consumed by `demo/frontend/src/DemoProject.svelte`. Three things work: project logos replace the
default with the Zenmo mark kept as fixed attribution; `chartSelection` narrows the chart registry per
mode (and `activeModes()` drops a mode that ends up empty); `inputTabs` replaces the Electricity tab's
sliders, scoped to one dataset.

Three things about v1 do not generalise, and this design has to fix them rather than extend them:

1. **`configureResults()` is still a module-level global.** `results.ts` exports a mutable
   `CHART_SELECTION` plus two memoisation `Map`s. #332 (merged) made the call reactive and added
   `chartSelectionByDataset`, so per-dataset variance now works — but selection still isn't a derived
   value in a shared context, and nothing below dataset (coop, grid node) can vary it yet.
2. **`inputTabs` is hardcoded to one tab id.** `ControlPanel`'s `overridePages` reads
   `inputTabs?.["electricity"]` literally. That was deliberate (prove one tab), but it is not a
   mechanism yet.
3. **Options are threaded as props through `App.svelte`**, which is 3233 lines and already the only
   place every piece of app state lives. Every new option makes that worse.

`logos` also needs an optional link per mark, requested in #276. §6.3 adds this as `ProjectLogo`.

## 4. Requirements, from #303

Tiering reflects the modeller discussion on #303 — Ate scoped several items down, Bas confirmed the
list is the eventual full set rather than the MVP.

### MVP

| # | Requirement | Status |
| --- | --- | --- |
| R1 | Add/remove project-specific logos | done (v1) |
| R2 | Add/remove project-specific scenarios | done (backend `projectScenarios`) |
| R3 | Add project-specific pages in tab categories | partly (v1, Electricity only) |
| R4 | Select from existing **building** overlays (Gebouwlagen) + legend follows | not started |
| R5 | Select from existing **map** overlays (Kaartlagen) + legend follows | not started |
| R6 | Select from existing results charts/views + legend follows | partly (v1, not per-context) |

### After MVP

| # | Requirement | Note |
| --- | --- | --- |
| R7 | Custom project-specific building overlays | needs a value-provider hook |
| R8 | Custom project-specific map overlays | needs a layer registry (R5 builds it) |
| R9 | Add/remove custom slider tab categories | Bas: AnyLogic allowed this (Dirk's festival model, to be ported before year end) — keep as a target |
| R10 | Custom charts/views + per-chart carrier & period settings | Ate: chart *selection* is enough for MVP |

### Explicitly deferred

R11 custom buttons/windows over the map; R12 arbitrary custom modules. Ate asked what "custom
modules" even means; nobody needs it yet. Deferred, but section 9 keeps the door open.

## 5. Design principles

1. **One source of truth per decision.** If the frontend owns a presentation choice, the backend stops
   serving it. No dual paths, no precedence rules.
2. **The backend describes capability; the frontend decides presentation.** `ResultsScope.notApplicable`
   ("this scope cannot produce `connectionCosts`") is a capability statement and stays server-side.
   `chartSelection` ("this project does not want Financial") is a presentation choice and stays
   client-side. Two independent reasons a chart is hidden, never merged. This was already settled on
   #225 with Bas re: `ResultsData.kt`'s `notApplicable`.
3. **Defaults are exported and composable.** A project starts from `defaultInputTabs` and edits it,
   never retypes it. The `renderApp(LuxRenderOptions())` shape from #5 — pass nothing, get the
   default app.
4. **Registry-driven, never hardcoded against a literal.** The existing precedents are good:
   `uimode.svelte.ts` routes map clicks through a handler registry specifically so nothing branches on
   a mode literal; `overlays.ts` is a registry the strip renders. Extend that, do not add if-chains.
5. **Unknown input degrades, never blanks the screen.** `results.ts` already `console.error`s an
   unknown chart id and drops it; `ControlPanel` does the same for an unknown slider id and falls back
   to the catalog's own pages. Keep that.
6. **Configuration is data; content is components.** TypeScript types describe the option shape;
   Svelte components are what gets plugged in. (The E-hub card, handed to `ControlPanel` as a snippet
   from `App.svelte`, already proves the component-slot half works.)

## 6. Architecture

### 6.1 One resolved configuration, not props

Replace prop threading with a config object created once at the root and read via Svelte context by
whichever component needs it.

```
DemoProject.svelte
   │  <App {...luxRenderOptions} />
   ▼
App.svelte ── createLuxConfig(options)  ──► setContext("lux-config")
   │                                            │
   │                                            ├─► ControlPanel      (inputTabs)
   │                                            ├─► MapLayersControl  (buildingOverlays, mapLayers)
   │                                            ├─► ResultsPanel      (chartSelection)
   │                                            └─► AppHeader         (logos)
```

`createLuxConfig` merges the project's options onto the defaults and exposes **reactive derived
values**, not a frozen snapshot. That is what kills the `configureResults` global: selection becomes
`$derived` state, so it can change when the dataset or the selection changes.

### 6.2 Context-dependent options

Per the #225 discussion, some options must vary with what the user is looking at, not just with the
dataset — a top-level model (say the Netherlands) needs different output and input options than an
individual neighbourhood underneath it, and within one dataset, a grid node already shows a different
set of outputs than the model as a whole does today.

So every option is either a value or a function of context:

```ts
/** A project supplies a plain value, or a function of what the user is looking at. */
export type Resolved<T> = T | ((context: LuxContext) => T)
```

`LuxContext` should **reuse the scope model the backend already serialises**
(`ResultsScope` in `backend/shared/.../ResultsData.kt`: `ModelScope | ConnectionScope | CoopScope |
NodeScope`) rather than invent a parallel vocabulary. Erikvv's sketch used
`"ALL" | "GRID_CONNECTION" | "COOP" | "GRID_NODE"`, which is the same four under different names;
aligning them means one concept, already typed, already crossing the wire.

```ts
export interface LuxContext {
    readonly dataset: string
    /** Null before the first scope resolves. Mirrors ResultsData.scope. */
    readonly scope:
        | { kind: "model" }
        | { kind: "gc"; id: string; type: GridConnectionType | null }
        | { kind: "coop"; ids: readonly string[] }
        | { kind: "node"; id: string; carrier: "ELECTRICITY" | "HEAT" }
        | null
    /** This scope's current slider values, by id — what a control renders and writes back. */
    readonly values: Readonly<Record<string, number>>
    /** This scope's results, null until the first run answers. The same `ResultsData` the charts draw. */
    readonly results: ResultsData | null
}
```

`values` and `results` are not decoration on the scope: they are what makes a project's own control or
chart *work at all*. A custom control has to read the value it is editing and commit a new one, and
both of those are keyed to the scope that is open — which is the same reason the rail re-reads its
catalog when a hub is configured. A custom chart needs the payload, and some input controls want it too
(a control that proposes a battery size from last run's peak).

So this is one context object, published once and read by the library's own components and a project's
alike. That is also what answers "can a page hold a project's component next to a built-in slider"
(§6.3): a built-in control is only a component that reads this context, so there is nothing special
about it to mix with.

Resolution is uniform — anything *may* be context-dependent — but each option group has a documented
re-resolution point, so a project can reason about when its function runs:

| Option group | Re-resolves on |
| --- | --- |
| `logos`, `theme` | never (once at mount) |
| `inputTabs`, `buildingOverlays`, `mapLayers` | dataset switch, scope change |
| `chartSelection` | dataset switch, scope change |

Note what this replaces: `inputTabs?: Record<datasetId, …>` and the per-dataset `chartSelection`
shape discussed on #225 both become `(context) => …`, and the dataset-keyed record is just the
idiomatic one-liner inside it. One mechanism instead of a dataset-keyed map per option.

### 6.3 The proposed surface

```ts
export interface LuxRenderOptions {
    // — Branding ————————————————————————————————————————————————
    /** Project mark(s). Zenmo's mark is fixed attribution and not part of this list. */
    logos?: ProjectLogo[]

    // — Inputs (left rail) ———————————————————————————————————————
    /** Ordered. Replaces the tab row; start from `defaultInputTabs`. */
    inputTabs?: Resolved<readonly InputTab[]>

    // — Map ————————————————————————————————————————————————————
    /** Which building colourings the Gebouwlagen strip offers, in order. */
    buildingOverlays?: Resolved<readonly BuildingOverlayId[]>
    /** Which overlay layers the Kaartlagen strip offers, in order. */
    mapLayers?: Resolved<readonly MapLayerId[]>

    // — Results ————————————————————————————————————————————————
    /** Per mode, which charts and in what order. A mode resolving to [] loses its button. */
    chartSelection?: Resolved<Partial<Record<ResultsMode, readonly ChartId[]>>>
}

/** One project mark in the header. `href`, when given, makes the logo a link (#276). */
export interface ProjectLogo {
    readonly component: Component<{ height: number }>
    readonly href?: string
}

export interface InputTab {
    readonly id: string
    /** Plain string, or a key into the library's label table. See §7 B1. */
    readonly label: LabelKey | string
    /** Registry key, or a component for a project's own glyph. */
    readonly icon: TypeIconId | Component<{ size: number }>
    /** Accent colour as a CSS custom property name, never a hex. */
    readonly accentToken?: LuxToken
    readonly pages: readonly InputPage[]
}

/** One pager page inside a tab. `content` is an ordered list of controls, built-in and project-own mixed. */
export interface InputPage {
    readonly id: string
    readonly label: LabelKey | string
    readonly content: readonly ControlEntry[]
}

/** A component plus the props it is rendered with. `StandardControl` is the library's catalog-driven
 *  control; a project's own component sits in the same list on the same terms. */
export interface ControlEntry {
    readonly component: Component<any>
    readonly props?: Record<string, unknown>
}
```

A page is therefore **one kind of thing, a list of components** — no union, no slider ids standing beside
components as a second species. A slider id is a prop to the library's own control:

```ts
pages: [
    {
        id: "households",
        label: "Huishoudens",
        content: [
            { component: StandardControl, props: { sliderId: ElectricitySliderIds.HOUSEHOLD_ROOFTOP_PV_PCT } },
            { component: StandardControl, props: { sliderId: ElectricitySliderIds.HOUSEHOLD_BATTERIES_PCT } },
            { component: MyCustomControl },
        ],
    },
]
```

**This is achievable today, and the app already does it.** Svelte 5 renders a component held in a
variable directly — `AppHeader.svelte` has `<logo.component height={logoHeight} />` since #342 — so the
page renderer is `{#each page.content as entry}<entry.component {...entry.props} />{/each}`.

What makes `StandardControl` work as a standalone component is §6.2's context. Today the catalog
definition, the current value and the commit handlers all live in `ControlPanel`'s own scope, which is
why a slider can only be named by id from outside it. Published as context instead, `StandardControl`
takes `sliderId` and reads the rest itself — and then a project's control, reading the same context, is
not a different kind of citizen.

Two things fall out of that which the earlier union could not express: a page can mix built-in and
custom controls freely, and a project can reorder or repeat them, because order is just list order.

Exported defaults, so a project edits rather than retypes:

```ts
export const defaultInputTabs: readonly InputTab[]
export const defaultBuildingOverlays: readonly BuildingOverlayId[]
export const defaultMapLayers: readonly MapLayerId[]
export const defaultChartSelection: Record<ResultsMode, readonly ChartId[]>
```

Usage, the two shapes side by side:

```svelte
<!-- Nothing customised: the default app. -->
<App />
```

```svelte
<script lang="ts">
    import { App, defaultInputTabs, defaultChartSelection } from "lux-frontend"
    import FestivalLogo from "./FestivalLogo.svelte"
    import StageIcon from "./StageIcon.svelte"

    const inputTabs = [
        ...defaultInputTabs.filter((tab) => tab.id !== "mobility"),
        { id: "stages", label: "Podia", icon: StageIcon, pages: [
            { id: "stages_power", label: "Aansluitingen", content: [
                { component: StandardControl, props: { sliderId: "stage_generator_kva" } },
                { component: StageScheduleControl },
            ] },
        ] },
    ]

    // Financial is hidden everywhere; a grid node only offers the two charts it can answer.
    const chartSelection = (context) =>
        context.scope?.kind === "node"
            ? { energy: ["profielen", "netbelasting"], economic: [] }
            : { ...defaultChartSelection, economic: [] }
</script>

<App logos={[{ component: FestivalLogo }]} {inputTabs} {chartSelection} />
```

### 6.3.1 Input and output should end up symmetric

The two halves above are deliberately *not* the same shape yet, and it is worth being explicit about why,
because the asymmetry is sequencing and not principle.

| | Categories | Contents |
| --- | --- | --- |
| Input (`inputTabs`) | project's own, open | components, built-in and custom mixed |
| Output (`chartSelection`) | fixed three, closed | ids from a fixed registry |

The end state is the same structure on both sides: a project names its own result categories, and fills
them with charts that may be the library's or its own — `chartTabs` to `inputTabs`, `ChartEntry` to
`ControlEntry`, both reading §6.2's context for the payload they draw.

It is not in the MVP, and the modellers agree it needn't be (#303: *"just chart selection is more than
enough for me for the mvp, pluggin a completely new chart is not required"*). What matters now is that
`chartSelection` is understood as the **narrow case of one mechanism** rather than a second mechanism —
a list of ids is what a `content` list collapses to when every entry is a built-in with no props. That
keeps the cheap version from becoming the thing that blocks the general one.

What it does cost, concretely, is B5: `ChartView.svelte` is one long branch on chart id, so output has no
registry to plug into the way `overlays.ts` is one for the map. That is the work the symmetry implies, and
the reason it stays out of the MVP.

### 6.4 Where presentation state moves to

`App.svelte` currently holds all of it. The registries each option group needs:

| Option | Registry | Exists? |
| --- | --- | --- |
| `buildingOverlays` | `overlays.ts` → `OVERLAY_REGISTRY` + `loadedOverlays()` | yes — only the input source changes |
| `chartSelection` | `results.ts` → `CHARTS` + `loadedCharts()` | yes — only the global goes |
| `inputTabs` | — | no: tabs come from `catalog.tabs`, identity is hardcoded |
| `mapLayers` | — | **no: five ad-hoc boolean props** |

`mapLayers` is the one with nothing behind it. `App.svelte` holds `showNet`, `showChargers`,
`showCongestie`, `showStoringen`, `showFeeders` (+ `congMode`, `feederLevel`) as independent
`$state` booleans, passes all of them to `MapView`, and `MapLayersControl` renders buttons for
**two of the five**. `chargers`, `storingen` and `feeders` are fully implemented layers with no UI.
So R5 is not "expose a setting": it is "build the registry these layers never got", and doing that
also hands us the three missing buttons for free.

### 6.5 Legend

#303 asks for "+ section in legend" on R4/R5/R6. **The legend should not be configurable.** It is
already derived: `MapView` computes `legendGroups` from what it actually painted and publishes it via
`mapChrome.svelte.js`; `MapLegendWindow` renders whatever is published. `LegendBody`'s own comment
states the invariant — *"so a legend swatch cannot promise a colour the map does not draw."*

A configuration hook here would let a legend describe a layer that is switched off. So R4/R5/R6's
legend halves are satisfied by keeping the derivation and checking it holds when the layer list
becomes project-supplied. The one real task is that per-layer legend contribution must move into the
layer registry entry (§6.4) instead of living in `MapView`'s `$derived.by`, so a project-added layer
can contribute rows. Same for chart legends in `ChartView`.

## 7. Blockers

These are prerequisites, not nice-to-haves. Several MVP items are impossible without them.

**B1 — `LabelKey` is a closed union.** `labels.ts` does `export type LabelKey = keyof typeof LABELS`
over a 4911-line table in the library. A project cannot name its own tab, page or layer without
editing the library. Blocks R3, R9, R7, R8.
*Fix:* accept `LabelKey | string` on every project-supplied label, and add
`labels?: Record<Lang, Record<string, string>>` to `LuxRenderOptions` merged over the table at init,
so a project can be bilingual for its own strings. Library strings stay closed and type-checked.

**B2 — `configureResults()` is a module global.** Mutable `CHART_SELECTION` + two memo `Map`s. #332
(merged) closed the dataset-level gap with `chartSelectionByDataset`, re-applied reactively — good
enough to unblock R6 at the dataset grain. Still blocks R6's finer grain (coop, grid node), and leaves
the underlying state a mutable global rather than `$derived`.
*Fix:* move selection into the config context as `$derived`, generalised to `LuxContext` (§6.2) rather
than a dataset-keyed record; drop the memo caches (the computation is a filter over ~15 rows) or key
them by `(mode, selection)` rather than `mode`.

**B3 — Tab identity is closed to four literals.** `ControlPanel.TYPE_LABEL_KEY` covers
`electricity | warmte | mobility`; `TypeIcon.svelte` is an if-chain over `warmte | mobility | ehub`
with a fallback; `TypeTabs.svelte`'s CSS keys colour to `[data-type="electricity"]` and three
siblings. A fifth category renders with no icon and no colour. Blocks R9 (festival model).
*Fix:* icon and accent colour come off the `InputTab` entry — a registry key or a component, and a
`--lux-*` token — set as an inline custom property instead of a CSS attribute selector.

**B4 — No map-layer registry.** Five booleans, three with no UI (§6.4). Blocks R5, R8.
*Fix:* `mapLayers.ts` mirroring `overlays.ts`: id, label key, icon, `served`, `requiresResults`,
sub-choice (congestion direction, feeder level), legend contribution.

**B5 — `ChartView.svelte` is one long `{:else if sel.chart === "…"}` chain.** Not a blocker for the MVP
(Ate: selection is enough, plugging a new chart is not required), but it is the whole cost of §6.3.1's
symmetry: the results column has no registry to plug a chart into the way `overlays.ts` is one for the
map, so output stays ids-from-a-fixed-list until this is one. It is also the place where adding another
if-branch makes that fix dearer. Note it, do not start it.

**B6 — `App.svelte` is 3233 lines and owns every piece of state.** Threading more options through it
is the wrong direction; §6.1's context is the mitigation. Related to the unfinished
[#70](https://github.com/Zenmo/lux2/issues/70).

**B7 — Demo leaks into the library.** `App.svelte`'s `DATASET_ICONS` is keyed to
`Demo_Bedrijventerrein | Demo_Woonwijk | Demo_Regio`. A project's datasets get no icon.
*Fix:* `datasets?: Record<string, { icon }>` in the options, or serve the icon key from `GET /datasets`.

## 8. Retiring backend-configured presentation

Three things the backend currently decides, three different endings.

| Backend field | Ending |
| --- | --- |
| `results_ui_selected_chart_types_*` | **Delete.** Nothing reads it. No migration, no compatibility window. |
| `active_map_overlay_types` | **Move to the frontend.** Live today; needs the window below. |
| `tabs → groups → sliders` in `GET /catalog` | **Keep the endpoint, demote its structure.** |

On the third: `/catalog` must keep serving the slider *definitions* — id, min, max, step, unit, kind,
options, current value, `disabled`, `infoKey`. Those are engine facts and only the engine has them.
What it stops being is the source of the *tab and page layout*. `ControlPanel` already builds a flat
`id → slider` map from the catalog for other reasons, which is exactly the shape a project-supplied
structure needs; v1's `overridePages` proves the join works. So `CatalogTab`/`CatalogGroup` collapse
to a flat slider list once no project relies on the served layout — last step, not first.

Migration for `activeMapOverlayTypes`:

1. Add `buildingOverlays` to `LuxRenderOptions`. When supplied, it wins; when absent, fall back to
   `catalog.settings.activeMapOverlayTypes` with a deprecation `console.warn`.
2. Move the demo's three `ProjectSettingsBuilder`s to the frontend option. Woonwijk lists
   `PARKING_TYPE` on top of the default five; businesspark and region do not. That single difference is
   why `buildingOverlays` needs §6.2's resolution from day one — the demo already varies it per
   dataset, so a flat list would regress behaviour.
3. Drop the field from `ProjectSettings`, `CatalogSettings` and `CatalogMapper`, and the fallback with
   it.

Step 1 is the only one that ships a dual path, and it ships with a warning and a removal step
attached.

## 9. Deferred, and why the door stays open

R11/R12 (custom buttons over the map, arbitrary modules) need no design now. They need one thing kept
true: a surface's contents are an ordered list of `ControlEntry`-shaped components reading §6.2's
context, which is what §6.3 settles for the input rail and §6.3.1 commits to for the results column. The
same shape extends to a map-chrome slot or a results card when something actually needs it. The E-hub
card — `App.svelte` handing `ControlPanel` a snippet — is the working precedent.

Not designed, deliberately: theming beyond `--lux-*` token overrides; swapping the API `client`
(blocked on the typed-API migration, per #225); anything letting a project replace the layout.

## 10. Phasing

Each phase is independently mergeable and independently useful. Sizes are relative.

**Phase 0 — unblock (small, do first)**
- B1: `LabelKey | string` + optional project label table
- B2: `configureResults` global → reactive config context (§6.1), `chartSelection` unchanged in shape
- Delete `results_ui_selected_chart_types_*` from the backend

**Phase 1 — the two map selections (medium) → R4, R5**
- B4: `mapLayers.ts` registry; the three unexposed layers get buttons
- `buildingOverlays` + `mapLayers` options; §8 migration steps 1–3
- Legend contribution moves into the registry entries (§6.5)

**Phase 2 — context resolution (medium) → R6**
- `LuxContext` + `Resolved<T>`, aligned to `ResultsScope` (§6.2)
- Publish the scope's `values` and `results` on it, since a project's own control cannot work without them
- `chartSelection` becomes `Resolved<…>`; verify independence from `notApplicable`

**Phase 3 — input tabs for real (large) → R3, R9**
- B3: tab identity off the registry entry
- Extract `StandardControl` — `ControlPanel`'s catalog-driven control as a component reading §6.2's
  context, which is what lets a page hold built-in and project controls in one list
- `inputTabs` as an ordered list of tabs whose pages are `ControlEntry[]`, replacing v1's single-tab
  special case
- Keep `overridePages`' guarantees: unknown id warns and is dropped, all-unknown falls back, the
  custom-GC settings page stays reachable (cf. [#327](https://github.com/Zenmo/lux2/pull/327))
- B7: dataset icons out of the library

**Phase 4 — flatten the catalog (small, last)**
- `CatalogTab`/`CatalogGroup` → flat slider list, once nothing reads the served layout

**Not scheduled:** R7/R8 (custom overlay value providers), R11/R12. Also B5 / R10 — the output half of
§6.3.1's symmetry — which stays out until something needs a chart the registry hasn't got.

## 11. Settled

Answered in review of this doc (#335):

- **Several datasets per deployment stay supported.** So per-dataset resolution is a requirement, not
  speculation, and the template's own example should show it rather than assume a single dataset.
- **The frontend stays one package, and breakage is accepted.** No separate version for
  `LuxRenderOptions`, no compatibility shims. What that does buy is a reason to keep
  `LUX_ProjectTemplate` building in CI, since "accept breakage" only works if breakage is visible —
  the template silently lost its logo for days when `logos` changed shape under it (#342).

## 12. Open questions

1. **Where do project scenario *descriptions* live?** R2 is done backend-side, but scenario labels and
   info text are user-visible strings a project supplies through the backend, while every other
   project string will come through B1's frontend table. Two paths for one kind of content.
2. **Should `inputTabs` be able to drop the E-hub tab?** It is not a catalog tab and is currently
   appended unconditionally by `ControlPanel`. #5 lists `enableEnergyHubScreen: Boolean` as an option;
   a project without hubs presumably wants it gone.
3. **Presets.** #5 raises a generic business-park and neighbourhood preset. Worth having, but are they
   library exports (`businessParkPreset`) or `LUX_ProjectTemplate` starter files? Library exports mean
   the library ships opinions about project types, which #300 just removed from the backend.
