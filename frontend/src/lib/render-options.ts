import type { Component } from 'svelte'

/** Content a project can override on top of the shared LUX layout. */
export interface LuxRenderOptions {
  logos?: Component<{ height: number }>[]
}