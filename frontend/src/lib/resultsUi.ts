// ── WHAT THE RESULTS COLUMN READS ────────────────────────────────────────────────────────────────────────
// The payload of `GET /results-data` is the Kotlin `ResultsData` in backend/shared/.../dto, compiled to JS
// and typed in lux-shared's .d.mts. App.svelte does the reading (one place, after every recompute) and
// hands the payload down as `ResultsView`.

import { storeTotalAssetFlows } from "./charts.js"
import { servedPeriodIds } from "./resultsData"
import type { ResolvedChartSelection } from "./results"
import type { DimCtx } from "./resultsBar"
import { t, type LabelKey } from "./i18n/labels"
import type { ResultsData } from "lux-shared"

/**
 * `ResultsScope` is a sealed interface whose four subclasses carry the id/member/type/carrier fields the
 * components read; the emitted typings declare only the shared getters, so this view adds them back.
 * `ResultsData` is assignable to [ResultsView] without a cast.
 */
export type ScopeView = ResultsData["scope"] & {
    readonly id?: string | null
    /** CONNECTION scope: what to call the connection — its company name, else its address. */
    readonly name?: string | null
    readonly memberIds?: readonly string[]
    readonly nodeType?: string | null
    readonly carrier?: string | null
}

/** The results payload as the results column reads it. */
export type ResultsView = ResultsData & { readonly scope: ScopeView }

/**
 * A scope that can only be read as a NET flow: one metering point, with no production and no consumption
 * behind it to tell apart. A grid node is the only one today.
 *
 * Read off `notApplicable` rather than off `scope.kind`, because the fields ARE the reason. Both halves of
 * Profielen's Consumptie/Productie reading come from blocks a node has none of — the week pair off
 * `summerWeek`/`winterWeek`, the year pair off `assetFlows` — so the payload saying it cannot produce those
 * is already the statement "this has one reading, not two".
 */
export function netOnlyScope(data: ResultsView): boolean {
    const cannot = new Set(data.scope?.notApplicable ?? [])
    return cannot.has("summerWeek") && cannot.has("assetFlows")
}

/**
 * The grid-node types, named. The payload carries the CODE (see `ResultsScope.NodeScope.nodeType`); these
 * rows are where it becomes a word in the reader's language. An unknown type falls back to the generic one
 * rather than showing a bare code.
 */
const NODE_TYPE_KEY: Readonly<Record<string, LabelKey>> = {
    LVLV: "scope.nodeType.LVLV",
    MVLV: "scope.nodeType.MVLV",
    MVMV: "scope.nodeType.MVMV",
    HVMV: "scope.nodeType.HVMV",
    // No dataset has an HVHV node today; the label exists so a future one doesn't show a bare code.
    HVHV: "scope.nodeType.HVHV",
    HT: "scope.nodeType.HT",
}
export function nodeTypeName(code: string): string {
    return t(NODE_TYPE_KEY[code] ?? "scope.nodeType.fallback")
}

/** The `DimCtx` every selector call needs, from one payload and the project's chart selection. One place,
    so the bar and the chart in front of it always resolve against the same context. */
export function ctxOf(
    data: ResultsView,
    chartSelection: ResolvedChartSelection,
): DimCtx {
    return {
        chartSelection,
        ecCarriers: (data.costs?.energy?.carriers ?? []).map((c) => c.carrier),
        co2Carriers: (data.co2?.carriers ?? []).map((c) => c.carrier),
        fullYear:
            (data.timeParameters?.steps ?? 0)
                * (data.timeParameters?.timeStep_h ?? 0)
            >= 8760,
        storeTotalAssetFlows: storeTotalAssetFlows(data.assetFlows),
        scopeCarrier: data.scope?.carrier ?? null,
        netOnly: netOnlyScope(data),
        heatPeriods: servedPeriodIds(data.heatTotals),
        allCarrierPeriods: servedPeriodIds(data.carrierTotals),
    }
}
