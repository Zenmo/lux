export { default as App } from "./App.svelte"
export { setBaseUrl, resolveAssetUrl } from "./client.js"
export { createUiRoot, removeUiRoot } from "./uiRoot"
export { setFavicon } from "./favicon"
export { presetTab, control, standardControl } from "./render-options"
export type {
    LuxRenderOptions,
    InputTab,
    InputPage,
    ControlEntry,
    ControlEntryExtras,
    ProjectLogo,
    ThemedColor,
    DatasetIcon,
    Provider,
    OptionContext,
} from "./render-options"
export type { ChartSelection } from "./results"
export type { TypeIconId } from "./components/common/TypeIcon.svelte"
// For a project that writes its own words, in one language or both.
export { labelText } from "./i18n/labels"
export type { ProjectLabel } from "./i18n/labels"
export { defaultBuildingOverlays } from "./overlays"
export { defaultMapLayers } from "./mapLayers"
export type {
    MapLayer,
    MapLayerContext,
    MapLayerEntry,
    MapLayerId,
    MapLayerLegendRow,
} from "./mapLayers"
export type {
    BuildingOverlayEntry,
    MapOverlay,
    OverlayBuilding,
} from "./overlays"
export type {
    BuildingLayer,
    BuildingVisualization,
    LegendItem,
} from "./buildingLayers"

// For a project's own control: the rail's context is how it reads the value it edits and commits a new one.
export { default as StandardControl } from "./components/input/StandardControl.svelte"
export { getControlContext } from "./controlContext"
export type { ControlContext, LocalizedControl } from "./controlContext"

// What is on screen, for a project's own chart or control to read.
export { getLuxContext, selectCoop } from "./luxContext"
export type { LuxContext, LuxScope } from "./luxContext"
export type { ResultsView, ScopeView } from "./resultsUi"

// Kotlin/JS exports the `object` as a singleton behind `getInstance()` — flattened here.
import {
    ElectricitySliderIds as _ElectricitySliderIds,
    HeatSliderIds as _HeatSliderIds,
    MobilitySliderIds as _MobilitySliderIds,
} from "lux-shared"
export const ElectricitySliderIds = _ElectricitySliderIds.getInstance()
export const HeatSliderIds = _HeatSliderIds.getInstance()
export const MobilitySliderIds = _MobilitySliderIds.getInstance()
