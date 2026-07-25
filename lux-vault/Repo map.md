# Repo map

*What lives where in `C:\dev\lux2`, and what talks to what. Written 25 July 2026 by reading the tree at commit `8da4a83`; measured counts, not estimates. Update this note when the structure moves.*

## The two halves

```
C:\dev\lux2\
├── backend\          Gradle multi-project (rootProject "lux")
│   ├── shared\       Kotlin Multiplatform — dataclasses shared with the frontend
│   ├── merged\       Java — engine, loader, API server, model data
│   └── anylogicstub\ Cleanroom re-implementation of the AnyLogic bits (holdover from LUX v1)
└── frontend\         Vite + Svelte 5 SPA
```

The root `package.json` is an npm workspace over `frontend` **and** `backend/shared/build/dist/js/developmentLibrary` — that is the bridge over which the Kotlin dataclasses are meant to reach the frontend as a JS package.

## Backend — `backend\` (Gradle, `settings.gradle.kts` includes `:shared`, `:merged`, `:anylogicstub`)

| Package under `merged\src\main\java\energy\lux\` | Files | What it is |
|---|---|---|
| `model` | 210 | the simulation model — the bulk of the ported engine |
| `loader` | 13 | loading data sources into the model |
| `app` | 4 | entry points: `RunCatalogServer`, `RunBusinessparkElectricity`, `RunResidentialElectricity`, `RunWoonwijkScenarios` |
| `catalog` | 4 | `SliderCatalog`, `SliderDef`, `SliderEffects`, `SliderKind` — which sliders exist and what they do |
| `scenario` | 2 | scenario definitions |
| `server` | 1 | `CatalogServer` — the JSON API |
| `results` | 1 | result assembly |
| `parity` | 1 | parity against the golden master |
| `util` | 1 | |
| `zeroPackage` (outside `energy.lux`) | 6 | leftover from the AnyLogic-era package layout |

`anylogicstub`: 12 source files. `shared`: 5 Kotlin files — **still the generated Kotlin-Multiplatform template** (`Greeting.kt`, `GreetingUtil.kt`, `Platform.kt` + JS actual + one test). No domain types in it yet.

Model input data sits in `backend\merged\data\Demo_Bedrijventerrein-main\` and `…\Demo_Woonwijk-main\` (each with its own README).

## The API — `CatalogServer`

Plain `com.sun.net.httpserver.HttpServer`. Seven endpoints:

`/catalog` · `/values` · `/results` · `/scope` · `/coop` · `/geo` · `/datasets`

Started with:

```
cd backend
.\gradlew.bat :merged:runCatalogServer
```

## Frontend — `frontend\`

Svelte 5 + Vite 8 + Tailwind v4 (CSS-first: no `tailwind.config.js`; the LUX token bridge lives in `src\app.css` under `@theme`). Dev server on port **5175**.

- `src\lib\api.js` — the client. Base URL `http://localhost:8080`, overridable with `VITE_ENGINE_API`. Calls `/catalog`, `/results`, `/geo`, `/values`, `/scope`, `/datasets`.
- `src\lib\components\` — 16 Svelte components (`MapView`, `ChartPanel`, `ControlPanel`, `ResultsPanel`, `ScopePanel`, `KpiCard`, `Slider`, `Onboarding`, …).
- `src\lib\map\roofs.js` — the 3D roof layer. `src\lib\charts.ts`, `chartInfo.ts`, `results.ts`, `tablist.ts`, `format.js`, `theme.svelte.js`.
- `src\lux\` — the LUX design system: `lux-tokens.css`, `lux-components.css`, `dataviz-tokens.css`, `lux-dataviz.json`, fonts.
- `public\data\` — static map data per dataset (`businesspark.*`, `woonwijk.*`): buildings, chargers, congestion, feeders, net, outages as GeoJSON, plus `*.roofs.glb` 3D roof meshes.
- Libraries: MapLibre GL 5 (map), ECharts 6 (charts), Three 0.185 (3D roofs).

**Two things worth knowing.** The frontend does **not** import the shared Kotlin library yet — only the workspace entry in the root `package.json` wires it up. And the UI strings and code comments in `App.svelte` are still Dutch, while the project language is English ([[Choices and questions]] question C).

## History and neighbours

- Seven commits, all on **23 July 2026**, all authored by **Erik van Velzen**. Branch `main`.
- Predecessor: **`C:\dev\lux-refactor`** — the headless AnyLogic-free port ("LUX energy twin", formerly Zenmo "Zero"), with its own `CLAUDE.md` constitution, `docs\` tree, golden master and parity harness. Not loaded per session; consult on demand. This vault carries over two of its rules: commit discipline and the AT/HT/lead-time notation (see [[Workflow]]).
- `README.md` in the root is the human entry point: prerequisites, how to start backend and frontend. Its "Run containerized" section says `(todo)`.
