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
import { t, type LabelKey } from './i18n/labels'
import type { DimCtx } from './resultsBar'

export interface TimeParams {
  steps: number
  timeStep_h: number
  runEndTime_h: number
  /** The calendar year the run starts in. Absent on a payload predating it; only the Excel export reads it. */
  startYear?: number | null
}
export interface GridRow { id?: string; scope?: string; [k: string]: unknown }

/**
 * One carrier's total balance over the run, as a year series — the wire shape of `energy.lux.dto.CarrierBalance`.
 *
 * Lives here rather than in `charts.ts` because no chart draws it: it exists for the Excel export, which
 * offers a column per carrier the way the AnyLogic export did.
 */
export interface CarrierBalance {
  carrier?: string
  series_kW?: number[] | null
  /** Hours per sample. The engine keeps electricity at the run's time step and the rest as daily averages. */
  resolution_h?: number | null
}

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
  memberIds?: readonly string[]
  notApplicable?: readonly string[]
  /** NODE scope: the grid-node type CODE. `nodeTypeName` below turns it into a word — the server sends none. */
  nodeType?: string | null
  /** NODE scope: the one carrier this scope meters. Null wherever the scope spans carriers. */
  carrier?: string | null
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
  /**
   * Each active carrier's own year balance. Only the Excel export reads it: the charts draw electricity,
   * which is also carried on its own as `yearBalance_kW`. Absent at NODE scope and on the static snapshot.
   */
  carrierBalances?: CarrierBalance[]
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

/**
 * A scope that can only be read as a NET flow: one metering point, with no production and no consumption
 * behind it to tell apart. A grid node is the only one today.
 *
 * Read off `notApplicable` rather than off `scope.kind`, because the fields ARE the reason. Both halves of
 * Profielen's Consumptie/Productie reading come from blocks a node has none of — the week pair off
 * `summerWeek`/`winterWeek`, the year pair off `assetFlows` — so the payload saying it cannot produce those
 * is already the statement "this has one reading, not two".
 */
export function netOnlyScope(data: UiData): boolean {
  const cannot = new Set(data.scope?.notApplicable ?? [])
  return cannot.has('summerWeek') && cannot.has('assetFlows')
}

/**
 * The grid-node types, named. The payload carries the CODE (see `ScopeBlock.nodeType`); these rows are where
 * it becomes a word in the reader's language. An unknown type falls back to the generic one rather than
 * showing a bare code.
 */
const NODE_TYPE_KEY: Readonly<Record<string, LabelKey>> = {
  LVLV: 'scope.nodeType.LVLV',
  MVLV: 'scope.nodeType.MVLV',
  MVMV: 'scope.nodeType.MVMV',
  HVMV: 'scope.nodeType.HVMV',
  // No dataset has an HVHV node today; the label exists so a future one doesn't show a bare code.
  HVHV: 'scope.nodeType.HVHV',
  HT: 'scope.nodeType.HT',
}
export function nodeTypeName(code: string): string {
  return t(NODE_TYPE_KEY[code] ?? 'scope.nodeType.fallback')
}

/** The `DimCtx` every selector call needs, read off one payload. One place, so the bar and the picture in
    front of it can never be resolving a selection against different context. */
export function ctxOf(data: UiData): DimCtx {
  return {
    ecCarriers: (data.costs?.energy?.carriers ?? []).map((c) => c.carrier ?? ''),
    co2Carriers: (data.co2?.carriers ?? []).map((c) => c.carrier ?? ''),
    fullYear: (data.timeParameters?.steps ?? 0) * (data.timeParameters?.timeStep_h ?? 0) >= 8760,
    storeTotalAssetFlows: storeTotalAssetFlows(data.assetFlows),
    scopeCarrier: data.scope?.carrier ?? null,
    netOnly: netOnlyScope(data),
  }
}
