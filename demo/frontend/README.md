# Demo frontend

The demo project's frontend: the shared LUX `App` with the demo's own options plugged in. It is also the
example a new project copies, so keep its layout tidy.

## Layout

```
src/
  DemoProject.svelte      wiring only: imports the options and passes them to <App>
  components/             the project's own components (logo, custom controls)
  options/                one file per <App> option
    chartSelection.ts
    inputTabs/            one file per tab, plus index.ts that picks the tabs per dataset
```

An option that would make its file hard to read gets a directory of its own, like `inputTabs/`.

## Naming options

Name an option after the project and the `<App>` prop it feeds, and its file after the prop alone:

| `<App>` prop       | Value                  | File                          |
|--------------------|------------------------|-------------------------------|
| `chartSelection`   | `demoChartSelection`   | `options/chartSelection.ts`   |
| `buildingOverlays` | `demoBuildingOverlays` | `options/buildingOverlays.ts` |
| `inputTabs`        | `demoInputTabs`        | `options/inputTabs/index.ts`  |

Pieces of an option use the same prefix: `demoElectricityTab`, `demoHeatTab`. Another project swaps the
prefix, e.g. `regioChartSelection`.

An option can be a fixed value, or a function that picks a value per dataset (`demoInputTabs` is one). Name
both kinds the same way, without a `For` or `get` in the name. That way, turning a fixed value into a
function later doesn't mean renaming it everywhere.
