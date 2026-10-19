export { default as App } from "./App.svelte"
export { control, standardControl } from "./render-options"
export type {
    LuxRenderOptions,
    InputTab,
    ControlEntry,
    ControlEntryExtras,
    ProjectLogo,
    ProjectColor,
    Provider,
    OptionContext,
} from "./render-options"
export type { ChartSelection } from "./results"
/** The library's own tab looks, for an `InputTab` that wants one instead of its own glyph. */
export type { TypeIconId } from "./components/common/TypeIcon.svelte"
// For a project that writes its own words, in one language or both.
export { labelText } from "./i18n/labels"
export type { ProjectLabel } from "./i18n/labels"
export { defaultBuildingOverlays } from "./overlays"
export { defaultMapLayers } from "./mapLayers"
export type { MapLayerId } from "./mapLayers"
export type { MapOverlay } from "./overlays"

// For a project's own control: the rail's context is how it reads the value it edits and commits a new one.
export { default as StandardControl } from "./components/input/StandardControl.svelte"
export { getControlContext } from "./controlContext"
export type { ControlContext, LocalizedControl } from "./controlContext"

// What is on screen, for a project's own chart or control to read.
export { getLuxContext } from "./luxContext"
export type { LuxContext, LuxScope } from "./luxContext"
export type { ResultsView, ScopeView } from "./resultsUi"

// Kotlin/JS exports the `object` as a singleton behind `getInstance()` — flattened here.
import { ElectricitySliderIds as _ElectricitySliderIds } from "lux-shared"
export const ElectricitySliderIds = _ElectricitySliderIds.getInstance()
