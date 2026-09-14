import type { Component } from 'svelte'
import type { ResultsMode } from './results'

/** Content a project can override on top of the shared LUX layout. */
export interface LuxRenderOptions {
  logos?: Component<{ height: number }>[]
  chartSelection?: Partial<Record<ResultsMode, readonly string[]>>
  /** Keyed by dataset id — slider ids differ per dataset. Only `electricity` is read: v1 proves the
   *  override on that one tab (issue #225), not that any tab id works. */
  inputTabs?: Record<string, { electricity?: InputTab }>
}

/** One custom tab for ControlPanel's Electricity tab, referencing its flat id -> slider map. `icon` is
 *  accepted for forward-compatibility but not wired to any glyph yet — Electricity keeps its current
 *  icon/colour regardless, so there's nothing to set it to yet. */
export interface InputTab {
  readonly label: string
  readonly icon?: string
  /** Not type-checked against the catalog yet — an unknown id is dropped with a console error at
   *  runtime instead. Valid ids are whatever the backend defines per slider (currently each
   *  `new SliderDef(id, ...)` call in backend/UIService's catalog/slider-definition code, e.g.
   *  `SliderCatalog.java`; that's being reorganised into `energy.lux.uiservices.inputs.*`). */
  readonly sliderIds: readonly string[]
}