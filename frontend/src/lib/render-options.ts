import type { Component } from 'svelte'
import type { ResultsMode } from './results'

/** Content a project can override on top of the shared LUX layout. */
export interface LuxRenderOptions {
  logos?: Component<{ height: number }>[]
  chartSelection?: Partial<Record<ResultsMode, readonly string[]>>
}

/** One custom tab for ControlPanel's Electricity tab, referencing its flat id -> slider map. `icon` is
 *  accepted but not wired to any glyph yet — Electricity keeps its current icon/colour regardless. */
export interface InputTab {
  readonly label: string
  readonly icon: string
  readonly sliderIds: readonly string[]
}