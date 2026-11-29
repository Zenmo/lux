export { default as App } from "./App.svelte"
export { setBaseUrl, resolveAssetUrl } from "./client.js"
export { readProjectData, runProjectCalculation } from "./projectData"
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
    ResultTab,
    CenterView,
} from "./render-options"
export type { ChartSelection } from "./results"
export type { TypeIconId } from "./components/common/TypeIcon.svelte"
// For a project that writes its own words, in one language or both.
export { labelText } from "./i18n/labels"
export type { LabelKey, Lang, ProjectLabel } from "./i18n/labels"
export { defaultBuildingOverlays } from "./overlays"
export { defaultMapLayers } from "./mapLayers"
export type { MapLayerId } from "./mapLayers"
export type { MapOverlay } from "./overlays"

// For a project's own control: the rail's context is how it reads the value it edits and commits a new one.
export { default as StandardControl } from "./components/input/StandardControl.svelte"
export { getControlContext } from "./controlContext"
export type { ControlContext, LocalizedControl } from "./controlContext"

// What is on screen, for a project's own chart or control to read.
export { getLuxContext, getLuxContextReader, selectCoop } from "./luxContext"
export type { LuxContext, LuxScope } from "./luxContext"
export type { ResultsView, ScopeView } from "./resultsUi"

// The parts the library's own charts are made of, for the charts of a project's own results column
// (`resultTabs`): the chart and its legend, the live stream, and the builders of the pictures they draw.
export { default as ChartPanel } from "./components/output/ChartPanel.svelte"
export { default as ChartLegend } from "./components/output/ChartLegend.svelte"
// The info button with its popover, for a figure or a chart of a project's own that needs a word of
// explanation: the same button the library puts beside its controls and its charts.
export { default as InfoPopover } from "./components/common/InfoPopover.svelte"
export type { InfoText } from "./chartInfo"
// The choice list, for a control of a project's own that offers a few fixed choices: the same box of segments
// the library uses for its scenarios and in its header.
export { default as SegmentedControl } from "./components/common/SegmentedControl.svelte"
export type { SegOption } from "./components/common/SegmentedControl.svelte"
export { LiveStream } from "./liveStream.svelte"
export {
    extentIn,
    liveLegendRows,
    liveRequestOf,
    liveScopeOf,
    liveStackOption,
    steadyRange,
} from "./liveProfiles"
export type { LiveBand, LiveFrame, LivePoints } from "./liveProfiles"
export {
    netLoadOption,
    profileSeriesColorVar,
    profileSeriesLabel,
} from "./charts"
export type { YRange } from "./charts"
// The look of the library's charts, for a chart of a project's own that is not one of the library's
// pictures: the text, the axes, the unit down the side and the tooltip. And the reader of a colour token,
// which a chart needs because it is drawn on a canvas and cannot follow the stylesheet by itself.
export {
    axisBase,
    chartTextStyle,
    tooltipBase,
    withNameRoom,
    yUnit,
} from "./charts"
export { cssVar } from "./format"

// Kotlin/JS exports the `object` as a singleton behind `getInstance()` — flattened here.
import {
    ElectricitySliderIds as _ElectricitySliderIds,
    HeatSliderIds as _HeatSliderIds,
    MobilitySliderIds as _MobilitySliderIds,
} from "lux-shared"
export const ElectricitySliderIds = _ElectricitySliderIds.getInstance()
export const HeatSliderIds = _HeatSliderIds.getInstance()
export const MobilitySliderIds = _MobilitySliderIds.getInstance()
