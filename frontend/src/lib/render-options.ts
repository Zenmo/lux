import type { Component } from "svelte"
import type { ChartSelection } from "./results"

/** Content a project can override on top of the shared LUX layout. */
export interface LuxRenderOptions {
    logos?: ProjectLogo[]
    chartSelection?: ChartSelection
    /** Keyed by dataset id: the chart selection for that one dataset, on top of `chartSelection`. */
    chartSelectionByDataset?: Record<string, ChartSelection>
    /** Keyed by dataset id — slider ids differ per dataset. Only `electricity` is read: v1 proves the
     *  override on that one tab (issue #225), not that any tab id works. */
    inputTabs?: Record<string, { electricity?: InputTab }>
}

/** One project mark in the header. `href`, when given, makes the logo a link */
export interface ProjectLogo {
    readonly component: Component<{ height: number }>
    readonly href?: string
}

/** One custom tab for ControlPanel's Electricity tab, referencing its flat id -> slider map. `icon` is
 *  accepted for forward-compatibility but not wired to any glyph yet — Electricity keeps its current
 *  icon/colour regardless, so there's nothing to set it to yet. */
export interface InputTab {
    readonly label: string
    readonly icon?: string
    /** Not type-checked against the catalog — an unknown id is dropped with a console warning. Built-in
     *  Electricity ids are exported as `ElectricitySliderIds`; a project's own loader may add more. */
    readonly sliderIds: readonly string[]
}