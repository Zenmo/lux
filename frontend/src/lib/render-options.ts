import type { Component } from 'svelte'
import type { ResultsMode } from './results'

/** Content a project can override on top of the shared LUX layout. */
export interface LuxRenderOptions {
  logos?: Component<{ height: number }>[]
  chartSelection?: Partial<Record<ResultsMode, readonly string[]>>
}
