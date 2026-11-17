// The results panel's chart registry, driving the menu of the results column:
//   • up to 3 category tabs — Energy (always shown), Financial and Sustainability (only when their chart
//     list is non-empty), in that order.
//   • Energy always puts the profiles chart first.
//
// Everything below is data: screens are registry-driven, never hardcoded markup. A project's own selection
// is passed in rather than stored here. App.svelte resolves it with `resolveChartSelection` and puts it on
// the `DimCtx` the results menu already carries, so it can change when the open dataset does.
//
// `available` marks whether the engine already serializes data for that chart; charts that don't yet render
// an honest "no data yet" state instead. This file is the single source of truth for what the panel shows.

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
        id: "capexMaintenance",
        titleKey: "results.chartTitle.capexMaintenance",
        labelKey: "results.chart.capexMaintenance",
        mode: "economic",
        chartType: "CAPEX_AND_OPEX",
        source: "ChartCAPEXAndOPEX",
        available: true,
        noteKey: "results.chartNote.capexMaintenance",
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
        id: "prices",
        titleKey: "results.chartTitle.prices",
        labelKey: "results.chart.prices",
        mode: "economic",
        chartType: null,
        source: "PricesChart",
        available: true,
        noteKey: "results.chartNote.prices",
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
export const DEFAULT_CHART_SELECTION: ResolvedChartSelection = {
    energy: ["profielen", "aansluitingen", "netbelasting", "sankey"],
    economic: ["energyCosts", "connectionCosts", "capexMaintenance", "totalCosts"],
    sustainability: ["co2"],
} as const

/**
 * Which charts each category offers, listed in the order the menu shows them. The categories themselves
 * are always in the same order, see [MODES]. A category with an empty list is hidden.
 */
export type ChartSelection = Partial<Record<ResultsMode, readonly string[]>>

/** A selection with every category filled in, which is what the menu reads. */
export type ResolvedChartSelection = Readonly<
    Record<ResultsMode, readonly string[]>
>

/**
 * Merge a project's selection onto the defaults, per category. A category the project names replaces the
 * default; one it leaves out keeps it.
 */
export function resolveChartSelection(
    asked: ChartSelection | undefined,
): ResolvedChartSelection {
    const selection = { ...DEFAULT_CHART_SELECTION, ...asked }
    // A project cannot select the charts of an energy hub.
    return perCategory(selection, (ids) =>
        ids.filter((id) => {
            if (!isEnergyHubChart(id)) {
                return true
            }
            reportBadId(
                id,
                `Selected chart "${id}" is only offered in an energy hub`,
            )
            return false
        }),
    )
}

/**
 * The charts an energy hub adds to the end of a category's list, whatever the project selected. A project
 * cannot select these itself, so they are offered in an energy hub only.
 */
const ENERGY_HUB_CHARTS: ChartSelection = {
    energy: ["gto"],
}
const isEnergyHubChart = (id: string): boolean =>
    Object.values(ENERGY_HUB_CHARTS).some((ids) => ids.includes(id))

/** [selection] as the results of an open energy hub offer it: with the hub's own charts added. */
export function withEnergyHubCharts(
    selection: ResolvedChartSelection,
): ResolvedChartSelection {
    return perCategory(selection, (ids, mode) => [
        ...ids,
        ...(ENERGY_HUB_CHARTS[mode] ?? []),
    ])
}

function perCategory(
    selection: ResolvedChartSelection,
    change: (ids: readonly string[], mode: ResultsMode) => readonly string[],
): ResolvedChartSelection {
    return {
        energy: change(selection.energy, "energy"),
        economic: change(selection.economic, "economic"),
        sustainability: change(selection.sustainability, "sustainability"),
    }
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
    // A transformer meters a net flow through one point, which has no import/self-consumption/export
    // decomposition, so it has neither of these (issue #149).
    sankey: ["sankey"],
    aansluitingen: ["totals"],
    // Only a group of connections has group contract numbers.
    gto: ["groupContract"],
    // Only the area and a group of connections have an aggregator that plans on a price.
    prices: ["prices"],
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
const MODE_TRACE_NAME: Readonly<Record<ResultsMode, string>> = {
    energy: "Energy",
    economic: "Economic",
    sustainability: "Sustainability",
}

/** Report a bad id once instead of on every read. The menu resolves its charts again whenever the
 *  selection or the scope changes, which would otherwise fill the console with the same line. */
const reportBadId = (() => {
    const reported = new Set<string>()
    return (id: string, message: string): void => {
        if (reported.has(id)) {
            return
        }
        reported.add(id)
        console.error(message)
    }
})()

/** Every chart of a mode that the menu offers. */
export function reachableCharts(
    mode: ResultsMode,
    selection: ResolvedChartSelection,
): readonly ChartDef[] {
    const out: ChartDef[] = []
    for (const id of selection[mode] ?? []) {
        const def = byId.get(id)
        if (!def) {
            reportBadId(
                id,
                `Selected chart "${id}" does not exist in the chart registry`,
            )
            continue
        }
        if (def.mode !== mode) {
            reportBadId(
                id,
                `Selected chart for ${MODE_TRACE_NAME[mode]} charts found that is not a ${MODE_TRACE_NAME[mode]} Chart: ${id}`,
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

/**
 * Which category tabs the menu shows, in add-order: Energy always, Economic and Sustainability only
 * when their chart list is non-empty — an unserved mode simply doesn't appear.
 */
export function activeModes(
    selection: ResolvedChartSelection,
): readonly ModeDef[] {
    return MODES.filter(
        (mode) =>
            mode.id === "energy"
            || reachableCharts(mode.id, selection).length > 0,
    )
}

/** How many charts of a mode already have engine data, out of how many the user can reach. */
export function availableCount(
    mode: ResultsMode,
    selection: ResolvedChartSelection,
): {
    available: number
    total: number
} {
    const all = reachableCharts(mode, selection)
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
