// ── WHAT THE RESULTS COLUMN READS ────────────────────────────────────────────────────────────────────────
// The payload of `GET /results-data`, whose shape is the Kotlin `ResultsData` in backend/shared/.../dto,
// compiled to JS and typed in lux-shared's .d.mts. App.svelte does the reading (one place, after every
// recompute) and hands the payload down.
//
// These interfaces are deliberately STRUCTURAL rather than `import type { ResultsData }`, and describe only
// the fields the results components touch. Two things have to satisfy them: that Kotlin class, and the plain
// `public/data/<dataset>.json` snapshot the app falls back to when no engine is running — same field names,
// no second shape. A nominal import would reject the snapshot and take offline mode with it.
//
// They live here rather than inside ResultsPanel.svelte because there are two readers now: the results
// column and the Bedrijfsportaal's chart board, which draw the same charts from the same payload through
// the same ChartView.

import { storeTotalAssetFlows } from './charts.js'
import type { WeekSlice, SankeyData, NetLoadData, BatteriesData, Co2Data, CostsData, AssetFlow,
  GtoData, GelijktijdigheidData } from './charts.js'
import type { DimCtx } from './resultsBar'

export interface TimeParams { steps: number; timeStep_h: number; runEndTime_h: number }
export interface GridRow { id?: string; scope?: string; [k: string]: unknown }

/** The four KPI rows the column prints — and, in `baseline`, compares against. */
export interface KpiRows {
  totalElectricityConsumed_MWh?: number | null
  totalElectricityProduced_MWh?: number | null
  collectiveSelfConsumption_fr?: number | null
  modelSelfSufficiency_fr?: number | null
}

/** The payload's self-description: which scope it is, and which of its own fields that scope cannot fill. */
export interface ScopeBlock {
  kind?: string
  id?: string | null
  label?: string
  memberIds?: readonly string[]
  notApplicable?: readonly string[]
}

export interface UiData {
  /** Absent on the static snapshot, which is always the whole area — hence the `?? 'model'` reads. */
  scope?: ScopeBlock
  scenario: string
  kpis: KpiRows
  yearBalance_kW?: number[]
  summerWeek?: WeekSlice
  winterWeek?: WeekSlice
  sankey?: SankeyData
  netLoad?: NetLoadData
  batteries?: BatteriesData
  co2?: Co2Data
  costs?: CostsData
  assetFlows?: AssetFlow[]
  gto?: GtoData
  gelijktijdigheid?: GelijktijdigheidData
  gridConnections: GridRow[]
  /**
   * COOP scope only: each selected connection's own week slices, so the profile charts can be split per
   * connection. Absent at every other scope AND on the static snapshot, which is why the split toggle is
   * gated on the array's length rather than on the scope kind — no members, nothing to split.
   */
  members?: MemberRow[]
  timeParameters: TimeParams
  engineVersion?: string
}

/** One row of `members` — the wire shape of `energy.lux.dto.MemberSlices`. */
export interface MemberRow {
  id: string
  label: string
  summerWeek?: WeekSlice
  winterWeek?: WeekSlice
}

/** The `DimCtx` every selector call needs, read off one payload. One place, so the bar and the picture in
    front of it can never be resolving a selection against different context. */
export function ctxOf(data: UiData): DimCtx {
  return {
    ecCarriers: (data.costs?.energy?.carriers ?? []).map((c) => c.carrier ?? ''),
    co2Carriers: (data.co2?.carriers ?? []).map((c) => c.carrier ?? ''),
    fullYear: (data.timeParameters?.steps ?? 0) * (data.timeParameters?.timeStep_h ?? 0) >= 8760,
    storeTotalAssetFlows: storeTotalAssetFlows(data.assetFlows),
  }
}
