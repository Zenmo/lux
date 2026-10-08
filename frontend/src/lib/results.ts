// The results panel's chart registry, driving the menu of the results column:
//   • up to 3 category tabs — Energy (always shown), Financial and Sustainability (only when their chart
//     list is non-empty), in that order.
//   • Energy always puts the profiles chart first.
//
// Everything below is data: screens are registry-driven, never hardcoded markup. A project overrides
// `CHART_SELECTION` through `configureResults({ chartSelection })`. App.svelte calls it with the project's
// selection, and again whenever another dataset opens, since a dataset can have a selection of its own.
//
// `available` marks whether the engine already serializes data for that chart; charts that don't yet render
// an honest "no data yet" state instead. This file is the single source of truth for what the panel shows.

import { ehubState } from "./ehub.svelte"
import type { LabelKey } from "./i18n/labels"

export type ResultsMode = "energy" | "economic" | "sustainability"

export interface ModeDef {
    readonly id: ResultsMode
    readonly labelKey: LabelKey
    readonly icon: "energy" | "euro" | "leaf"
}

/** Add-order: Energy first and mandatory, then Economic, then Sustainability. */
export const MODES: readonly ModeDef[] = [
    { id: "energy", labelKey: "results.mode.energy", icon: "energy" },
    { id: "economic", labelKey: "results.mode.economic", icon: "euro" },
    {
        id: "sustainability",
        labelKey: "results.mode.sustainability",
        icon: "leaf",
    },
] as const

export interface ChartDef {
    /** stable id, also the key the render layer switches on */
    readonly id: string
    /** string-table row naming the panel above the chart itself */
    readonly titleKey: LabelKey
    /** short header-button text */
    readonly labelKey: LabelKey
    /** which header mode this chart belongs to; null = reachable outside the mode header (KPI strip) */
    readonly mode: ResultsMode | null
    /** the chart-type constant the engine payload uses to select this chart, or null if it has none */
    readonly chartType: string | null
    /** short provenance label for this chart's origin */
    readonly source: string
    /** does the engine serialize this chart's data yet? */
    readonly available: boolean
    /** string-table row with one line: what it shows, or what it still needs */
    readonly noteKey: LabelKey
}

export const CHARTS: readonly ChartDef[] = [
    // KPI summary sits outside the mode header, as an always-on tile strip.
    {
        id: "kpiSummary",
        titleKey: "results.chartTitle.kpiSummary",
        labelKey: "results.chart.kpiSummary",
        mode: null,
        chartType: "KPISUMMARY",
        source: "ChartKPISummary",
        available: true,
        noteKey: "results.chartNote.kpiSummary",
    },

    // --- Energy ---
    {
        id: "profielen",
        titleKey: "results.chartTitle.profielen",
        labelKey: "results.chart.profielen",
        mode: "energy",
        chartType: "PROFILES",
        source: "ChartProfielen",
        available: true,
        noteKey: "results.chartNote.profielen",
    },
    {
        id: "aansluitingen",
        titleKey: "results.chartTitle.aansluitingen",
        labelKey: "results.chart.aansluitingen",
        mode: "energy",
        chartType: "BAR_TOTALS",
        source: "ChartBars",
        available: true,
        noteKey: "results.chartNote.aansluitingen",
    },
    {
        id: "netbelasting",
        titleKey: "results.chartTitle.netbelasting",
        labelKey: "results.chart.netbelasting",
        mode: "energy",
        chartType: "LOAD_DURATION_CURVES",
        source: "ChartNetbelasting",
        available: true,
        noteKey: "results.chartNote.netbelasting",
    },
    {
        id: "sankey",
        titleKey: "results.chartTitle.sankey",
        labelKey: "results.chart.sankey",
        mode: "energy",
        chartType: "SANKEY",
        source: "ChartSankey",
        available: true,
        noteKey: "results.chartNote.sankey",
    },
    // Only offered in an energy hub: see ENERGY_HUB_CHARTS.
    {
        id: "gto",
        titleKey: "results.chartTitle.gto",
        labelKey: "results.chart.gto",
        mode: "energy",
        chartType: "GTO",
        source: "ChartGTO",
        available: true,
        noteKey: "results.chartNote.gto",
    },

    // --- Financial ---
    {
        id: "capexOpex",
        titleKey: "results.chartTitle.capexOpex",
        labelKey: "results.chart.capexOpex",
        mode: "economic",
        chartType: "CAPEX_AND_OPEX",
        source: "ChartCAPEXAndOPEX",
        available: true,
        noteKey: "results.chartNote.capexOpex",
    },
    {
        id: "connectionCosts",
        titleKey: "results.chartTitle.connectionCosts",
        labelKey: "results.chart.connectionCosts",
        mode: "economic",
        chartType: "CONNECTION_COSTS",
        source: "ChartConnectionCosts",
        available: true,
        noteKey: "results.chartNote.connectionCosts",
    },
    {
        id: "energyCosts",
        titleKey: "results.chartTitle.energyCosts",
        labelKey: "results.chart.energyCosts",
        mode: "economic",
        chartType: "ENERGY_COSTS",
        source: "ChartEnergyCosts",
        available: true,
        noteKey: "results.chartNote.energyCosts",
    },
    {
        id: "totalCosts",
        titleKey: "results.chartTitle.totalCosts",
        labelKey: "results.chart.totalCosts",
        mode: "economic",
        chartType: "TOTAL_COSTS",
        source: "ChartTotalCosts",
        available: true,
        noteKey: "results.chartNote.totalCosts",
    },

    // --- Sustainability ---
    {
        id: "co2",
        titleKey: "results.chartTitle.co2",
        labelKey: "results.chart.co2",
        mode: "sustainability",
        chartType: "CO2",
        source: "ChartCO2",
        available: true,
        noteKey: "results.chartNote.co2",
    },
] as const

/** Which charts each mode offers, in the order the menu shows them. */
const DEFAULT_CHART_SELECTION: Readonly<
    Record<ResultsMode, readonly string[]>
> = {
    energy: ["profielen", "aansluitingen", "netbelasting", "sankey"],
    economic: ["capexOpex", "connectionCosts", "energyCosts", "totalCosts"],
    sustainability: ["co2"],
} as const

export let CHART_SELECTION: Readonly<Record<ResultsMode, readonly string[]>> =
    DEFAULT_CHART_SELECTION

/**
 * The charts an energy hub adds to the end of a mode's list, whatever the project selected. A project
 * cannot select these itself, so they are offered in an energy hub only.
 */
const ENERGY_HUB_CHARTS: Readonly<
    Partial<Record<ResultsMode, readonly string[]>>
> = {
    energy: ["gto"],
}
const isEnergyHubChart = (id: string): boolean =>
    Object.values(ENERGY_HUB_CHARTS).some((ids) => ids.includes(id))

/** Which charts each category offers, in menu order. A category with an empty list is hidden. */
export type ChartSelection = Partial<Record<ResultsMode, readonly string[]>>

export interface ConfigureResultsOptions {
    chartSelection?: ChartSelection
}

/** Merges a project's chart-selection override onto the defaults (full replacement per mode) and
 *  invalidates the memoised caches. */
export function configureResults(options: ConfigureResultsOptions = {}): void {
    CHART_SELECTION = {
        ...DEFAULT_CHART_SELECTION,
        ...(options.chartSelection || {}),
    }
    chartCache.clear()
    energyHubChartCache.clear()
}

const byId: ReadonlyMap<string, ChartDef> = new Map(
    CHARTS.map((chart) => [chart.id, chart]),
)

export function chartById(id: string): ChartDef | undefined {
    return byId.get(id)
}

/**
 * Which fields of the results payload each chart draws — the join between this registry and the scope block
 * the server sends (`ResultsData.scope.notApplicable`, which names payload FIELDS, not charts).
 *
 * The server describes its own payload; this table turns that into "which charts it cannot draw". Keeping the
 * mapping here rather than server-side is the point: the server has no business knowing the chart registry,
 * and the registry is the one place that decides what a screen offers (issue #5).
 *
 * Only the fields a chart cannot be DRAWN without belong here. Totals also reads `gridConnections`, but only
 * for its CSV export, so that field is deliberately absent: a scope without the connection table keeps the
 * chart and loses the export, which the panel decides next to the export button.
 *
 * Charts absent from this table draw from blocks every scope has, so no scope can switch them off.
 */
const CHART_NEEDS: Readonly<Record<string, readonly string[]>> = {
    connectionCosts: ["connectionCosts"],
    totalCosts: ["totalCosts"],
    // Both of these are the `sankey` block: Flows IS it, and Totals draws its carrier bars from it. The
    // grid-node scope is the first that cannot produce one — a transformer meters a net flow through one
    // point, which has no import/self-consumption/export decomposition (issue #149).
    sankey: ["sankey"],
    aansluitingen: ["sankey"],
    // Only a group of connections has group contract numbers.
    gto: ["groupContract"],
}

/** The charts a scope cannot answer, given the payload fields it says it cannot produce. */
export function chartsNotApplicable(
    notApplicableFields: readonly string[],
): ReadonlySet<string> {
    const fields = new Set(notApplicableFields)
    const out = new Set<string>()
    for (const [chartId, needs] of Object.entries(CHART_NEEDS)) {
        if (needs.some((field) => fields.has(field))) {
            out.add(chartId)
        }
    }
    return out
}

/**
 * The charts of one mode, in menu order:
 *  1. unknown ids and charts belonging to another mode are dropped with a console error rather than
 *     thrown, so a bad id can't blank the screen;
 *  2. Energy puts 'profielen' first.
 */
const chartCache = new Map<ResultsMode, readonly ChartDef[]>()
const energyHubChartCache = new Map<ResultsMode, readonly ChartDef[]>()
const MODE_TRACE_NAME: Readonly<Record<ResultsMode, string>> = {
    energy: "Energy",
    economic: "Economic",
    sustainability: "Sustainability",
}

function build(mode: ResultsMode): readonly ChartDef[] {
    const out: ChartDef[] = []
    for (const id of CHART_SELECTION[mode] ?? []) {
        const def = byId.get(id)
        if (!def) {
            console.error(
                `Selected chart "${id}" does not exist in the chart registry`,
            )
            continue
        }
        if (def.mode !== mode) {
            console.error(
                `Selected chart for ${MODE_TRACE_NAME[mode]} charts found that is not a ${MODE_TRACE_NAME[mode]} Chart: ${id}`,
            )
            continue
        }
        if (isEnergyHubChart(id)) {
            console.error(
                `Selected chart "${id}" is only offered in an energy hub`,
            )
            continue
        }
        out.push(def)
    }
    // Profiles is always present and always first in Energy mode.
    if (mode === "energy") {
        const profileIndex = out.findIndex((chart) => chart.id === "profielen")
        if (profileIndex > 0) {
            out.unshift(out.splice(profileIndex, 1)[0])
        } else if (profileIndex < 0) {
            const profile = byId.get("profielen")
            if (profile) {
                out.unshift(profile)
            }
        }
    }
    return out
}

/** Every chart of a mode that the menu offers. */
export function reachableCharts(mode: ResultsMode): readonly ChartDef[] {
    // Memoised: the selection is static and only needs computing once.
    let charts = chartCache.get(mode)
    if (!charts) {
        charts = build(mode)
        chartCache.set(mode, charts)
    }
    // Asked on every call, so the menu follows an energy hub being opened and closed.
    if (ehubState.phase !== "ACTIVE") {
        return charts
    }
    let inEnergyHub = energyHubChartCache.get(mode)
    if (!inEnergyHub) {
        const added = (ENERGY_HUB_CHARTS[mode] ?? [])
            .map((id) => byId.get(id))
            .filter((def) => def !== undefined)
        inEnergyHub = [...charts, ...added]
        energyHubChartCache.set(mode, inEnergyHub)
    }
    return inEnergyHub
}

/**
 * Which category tabs the menu shows, in add-order: Energy always, Economic and Sustainability only
 * when their chart list is non-empty — an unserved mode simply doesn't appear.
 */
export function activeModes(): readonly ModeDef[] {
    return MODES.filter(
        (mode) => mode.id === "energy" || reachableCharts(mode.id).length > 0,
    )
}

/** How many charts of a mode already have engine data, out of how many the user can reach. */
export function availableCount(mode: ResultsMode): {
    available: number
    total: number
} {
    const all = reachableCharts(mode)
    return {
        available: all.filter((chart) => chart.available).length,
        total: all.length,
    }
}

/** The whole registry's honesty line, for the proof note: how many chart rows carry engine data. */
export function chartCoverage(): {
    total: number
    available: number
    blocked: readonly string[]
} {
    return {
        total: CHARTS.length,
        available: CHARTS.filter((chart) => chart.available).length,
        blocked: CHARTS.filter((chart) => !chart.available).map(
            (chart) => chart.id,
        ),
    }
}
