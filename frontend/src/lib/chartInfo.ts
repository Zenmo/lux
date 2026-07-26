// The content register for the ⓘ info system (docs/ui STEP 3). Three levels per chart/card:
//   what   — one sentence: WHAT the chart shows.
//   read   — HOW you read it (axes, signs, definitions).
//   source — ORIGIN + FAITHFULNESS: which AnyLogic Chart* agent, and what is faithful vs reconstructed.
//
// A-16 sweep (27 Jul 2026): the texts themselves moved into the string table (`lib/i18n/labels.ts`,
// keys `info.<chart>.what|read|source`), so they switch with the NL/EN header switch like every other
// label. What is left here is the register: which chart owns which three rows. `InfoPopover.svelte`
// resolves them with `t()`.
//
// The texts are deliberately CONSERVATIVE and verifiable: they describe what the code mechanically does
// and where the data comes from (from spike/PHASE2_RESULTS.md + docs/ui/STAGE1_VERTICAL_SLICE.md), and
// they invent NO physics interpretations.

import type { LabelKey } from './i18n/labels.js'

export interface ChartInfo {
  readonly what: LabelKey
  readonly read: LabelKey
  readonly source: LabelKey
}

export const CHART_INFO: Readonly<Record<string, ChartInfo>> = {
  kpiSummary: { what: 'info.kpiSummary.what', read: 'info.kpiSummary.read', source: 'info.kpiSummary.source' },
  balans: { what: 'info.balans.what', read: 'info.balans.read', source: 'info.balans.source' },
  profielen: { what: 'info.profielen.what', read: 'info.profielen.read', source: 'info.profielen.source' },
  apparaten: { what: 'info.apparaten.what', read: 'info.apparaten.read', source: 'info.apparaten.source' },
  aansluitingen: { what: 'info.aansluitingen.what', read: 'info.aansluitingen.read', source: 'info.aansluitingen.source' },
  netbelasting: { what: 'info.netbelasting.what', read: 'info.netbelasting.read', source: 'info.netbelasting.source' },
  batteries: { what: 'info.batteries.what', read: 'info.batteries.read', source: 'info.batteries.source' },
  co2: { what: 'info.co2.what', read: 'info.co2.read', source: 'info.co2.source' },
  energyCosts: { what: 'info.energyCosts.what', read: 'info.energyCosts.read', source: 'info.energyCosts.source' },
  capexOpex: { what: 'info.capexOpex.what', read: 'info.capexOpex.read', source: 'info.capexOpex.source' },
  connectionCosts: { what: 'info.connectionCosts.what', read: 'info.connectionCosts.read', source: 'info.connectionCosts.source' },
  totalCosts: { what: 'info.totalCosts.what', read: 'info.totalCosts.read', source: 'info.totalCosts.source' },
  gto: { what: 'info.gto.what', read: 'info.gto.read', source: 'info.gto.source' },
  gelijktijdigheid: { what: 'info.gelijktijdigheid.what', read: 'info.gelijktijdigheid.read', source: 'info.gelijktijdigheid.source' },
  sankey: { what: 'info.sankey.what', read: 'info.sankey.read', source: 'info.sankey.source' },
}
