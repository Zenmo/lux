// ── WHAT THE RESULTS COLUMN READS ────────────────────────────────────────────────────────────────────────
// The payload of `GET /results-data` is the Kotlin `ResultsData` in backend/shared/.../dto, compiled to JS
// and typed in lux-shared's .d.mts. App.svelte does the reading (one place, after every recompute) and
// hands the payload down as `ResultsView`.

import type { ResolvedChartSelection } from "./results"
import {
    PROFILES_PERIOD_ID,
    TOTALS_PERIOD_ID,
    TOTALS_SPLIT_CARRIER,
} from "./resultsData"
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
    readonly largeConnection?: boolean | null
    readonly memberIds?: readonly string[]
    readonly nodeType?: string | null
    readonly carrier?: string | null
    readonly energyHub?: boolean
    /**
     * COOP scope: the group stands in the model under its id (an energy hub, a map filter, a selected building), with
     * its own live data.
     */
    readonly held?: boolean
    /** NODE scope: the stations at every level under it, and the switched-on connections they feed. */
    readonly downstreamGridNodeIds?: readonly string[]
    readonly downstreamGridConnectionIds?: readonly string[]
}

/** The results payload as the results column reads it. */
export type ResultsView = ResultsData & { readonly scope: ScopeView }

/**
 * A scope that can only be read as a NET flow: one metering point, with no production and no consumption
 * behind it to tell apart. A grid node is the only one, and the server names it so in the scope.
 *
 * Not read off empty profiles: a connection without devices has no stacks either, and it still has the two
 * readings, only empty.
 */
export function netOnlyScope(data: ResultsView): boolean {
    return data.scope?.kind === "node"
}

const CARRIERS = ["ELECTRICITY", "HEAT", "ALL"] as const

/** The carriers of a chart the results have nothing for. */
function deadOf(served: ReadonlySet<string>): ReadonlySet<string> {
    return new Set(CARRIERS.filter((carrier) => !served.has(carrier)))
}

/** Totalen's periods per carrier, in the order the results serve them. */
function totalsPeriodsOf(
    data: ResultsView,
): Readonly<Record<string, readonly string[]>> {
    const out: Record<string, string[]> = {}
    for (const total of data.totals?.periodTotals ?? []) {
        const carrier = TOTALS_SPLIT_CARRIER[total.split.name]
        const period = TOTALS_PERIOD_ID[total.period.name]
        const list = (out[carrier] ??= [])
        if (!list.includes(period)) {
            list.push(period)
        }
    }
    return out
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
    DISTRIBUTION: "scope.nodeType.DISTRIBUTION",
    TRANSPORT: "scope.nodeType.TRANSPORT",
    STATION: "scope.nodeType.STATION",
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
        profilePeriods: (data.profiles?.windows ?? []).map(
            (window) => PROFILES_PERIOD_ID[window.period.name],
        ),
        totalsPeriods: totalsPeriodsOf(data),
        deadCarriers: {
            profielen: deadOf(
                new Set(
                    (data.profiles?.windows ?? []).flatMap((window) =>
                        window.stacks.map((stack) => stack.carrier.name),
                    ),
                ),
            ),
            aansluitingen: deadOf(new Set(Object.keys(totalsPeriodsOf(data)))),
        },
        scopeCarrier: data.scope?.carrier ?? null,
        netOnly: netOnlyScope(data),
        energyHub: data.scope?.energyHub === true,
        costRuns: (data.costs?.totalOverTime ?? []).map((run) => run.run.name),
    }
}
