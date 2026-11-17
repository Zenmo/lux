import type { LabelKey } from "./i18n/labels"
import {
    activeModes,
    availableCount,
    chartById,
    reachableCharts,
    type ResolvedChartSelection,
    type ResultsMode,
} from "./results"

export type Dim = "mode" | "chart" | "view" | "carrier" | "period"
export type DimState = "free" | "locked" | "off"

export interface Sel {
    mode: ResultsMode
    chart: string
    view: string | null
    carrier: string | null
    period: string | null
    /**
     * WHICH PAGE OF A PAGED VIEW. Only Profielen's Full Simulation has pages today (Consumptie/Productie and
     * Import/Export, the two views it replaced), so everywhere else this is null and nothing reads it.
     *
     * It is part of `Sel` rather than component state because it is part of WHAT YOU ARE LOOKING AT: the
     * sentence names it, the search jumps to it, and preview-then-commit has to be able to put it back. It is
     * not a `Dim`: the page is chosen in the view row of the menu, together with the view.
     */
    page: string | null
}

export interface DimCtx {
    ecCarriers: readonly string[] // active energy-cost carriers off the payload
    co2Carriers: readonly string[] // active CO2 carriers off the payload
    fullYear: boolean // run covers >= 8760 h
    /** Profielen's periods, as the results serve them, in menu ids and in menu order. */
    profilePeriods: readonly string[]
    /** Totalen's periods per carrier, as the results serve them, in menu ids and in menu order. */
    totalsPeriods: Readonly<Record<string, readonly string[]>>
    /** Per chart, the carriers the results have nothing for. They are offered, struck through. */
    deadCarriers: Readonly<Record<string, ReadonlySet<string>>>
    /** Which charts this screen offers. Part of the context because a dataset can carry a selection of
     *  its own, so it changes while the app runs. */
    chartSelection: ResolvedChartSelection
    /**
     * THE SCOPE'S OWN CARRIER, when it meters exactly one — a grid node, which is either an electricity node
     * or a heat node. Null at every scope that spans carriers, which is every other one.
     *
     * Where it is set it is a LOCK and not a default, on every chart: the carrier of a transformer's numbers
     * is a property of the transformer, so a choice about it would be a choice to read them as something they
     * are not. `carrierChoicesFor` applies it ahead of its own per-chart table (issue #149).
     */
    scopeCarrier: string | null
    /** One metering point, so Profielen has one reading and not two. See `netOnlyScope` in resultsUi.ts. */
    netOnly: boolean
    energyHub: boolean
    costRuns: readonly string[]
}

export interface Opt {
    readonly id: string
    readonly labelKey: LabelKey
    readonly icon: string
    readonly rawLabel?: string // for options named by the payload (carrier enums) instead of the table
}

export const DIM_WORD: Readonly<Record<Dim | "search", LabelKey>> = {
    mode: "rc.dim.mode",
    chart: "rc.dim.chart",
    view: "rc.dim.view",
    carrier: "rc.dim.carrier",
    period: "rc.dim.period",
    search: "rc.dim.search",
}

const VIEW_OPTS: Readonly<Record<string, Opt>> = {
    selfcons: {
        id: "selfcons",
        labelKey: "rc.view.selfcons",
        icon: "selfcons",
    },
    apparaten: {
        id: "apparaten",
        labelKey: "rc.view.apparaten",
        icon: "devices",
    },
    duurkromme: {
        id: "duurkromme",
        labelKey: "rc.view.duurkromme",
        icon: "duration",
    },
    heatmap: { id: "heatmap", labelKey: "rc.view.heatmap", icon: "heatmap" },
    maand: { id: "maand", labelKey: "rc.view.perMonth", icon: "cal-month" },
    verdeling: { id: "verdeling", labelKey: "rc.view.pie", icon: "pie" },
    afname: {
        id: "afname",
        labelKey: "ehub.nfato.direction.afname",
        icon: "peak-day-high",
    },
    teruglevering: {
        id: "teruglevering",
        labelKey: "ehub.nfato.direction.teruglevering",
        icon: "peak-day-low",
    },
    costDefault: {
        id: "costDefault",
        labelKey: "rc.view.overview",
        icon: "pie",
    },
    costWaterfall: {
        id: "costWaterfall",
        labelKey: "results.conn.calculation.waterfall",
        icon: "waterfall",
    },
    costPayback: {
        id: "costPayback",
        labelKey: "results.capex.payback",
        icon: "clock",
    },
}

/**
 * The two readings of Profielen: the consumption/production pair, or the net import/export line.
 *
 * They have been a lot of things — two views, then two pages behind a strip inside the picture, and now
 * pages again but named on the Weergave list beside the view they sit in ("Jaarsimulatie - Import/Export").
 * Through all of it they kept their own ids, icons and label rows, and that is why each move was a small
 * one: what changes is WHERE the choice is made, never what the reader is choosing between.
 */
const PAGE_OPTS: Readonly<Record<string, Opt>> = {
    consprod: {
        id: "consprod",
        labelKey: "rc.view.consprod",
        icon: "consprod",
    },
    imexp: { id: "imexp", labelKey: "rc.view.imexp", icon: "imexp" },
    tariffDefault: {
        id: "tariffDefault",
        labelKey: "results.conn.calculation.default",
        icon: "connection",
    },
    tariffGto: {
        id: "tariffGto",
        labelKey: "results.conn.calculation.gto",
        icon: "merge",
    },
}

export const pagesInOwnRow = (chart: string): boolean =>
    chart === "connectionCosts" || chart === "totalCosts"

export const PERIOD_OPTS: Readonly<Record<string, Opt>> = {
    /**
     * LIVE IS A PERIOD, and it always was one: it is the window the picture covers, the same question the
     * year and the four peak weeks answer. It spent its life on the Weergave list instead, where it was the
     * fourth of four rows and had to be paired with a page to make sense of it — and where it made
     * Jaarsimulatie a name for "not Live" rather than for anything of its own.
     *
     * It is offered by Profielen only, first in that chart's list, as one button with the last week and the
     * last day of the live simulation behind it. It is never a fall-back: the chart lands on Live only when
     * the reader picks it, or when the model is first opened.
     */
    liveWeek: { id: "liveWeek", labelKey: "common.week", icon: "cal-week" },
    liveDay: { id: "liveDay", labelKey: "common.day", icon: "cal-day" },
    jaar: { id: "jaar", labelKey: "common.year", icon: "cal-year" },
    week: { id: "week", labelKey: "common.week", icon: "cal-week" },
    oneDay: { id: "oneDay", labelKey: "common.day", icon: "cal-day" },
    pwOfftake: {
        id: "pwOfftake",
        labelKey: "rc.period.peakWeekOfftake",
        icon: "peak-week-high",
    },
    pwFeedin: {
        id: "pwFeedin",
        labelKey: "rc.period.peakWeekFeedin",
        icon: "peak-week-low",
    },
    pdOfftake: {
        id: "pdOfftake",
        labelKey: "rc.period.peakDayOfftake",
        icon: "peak-day-high",
    },
    pdFeedin: {
        id: "pdFeedin",
        labelKey: "rc.period.peakDayFeedin",
        icon: "peak-day-low",
    },
    wZomer: { id: "wZomer", labelKey: "common.summerWeek", icon: "cal-week" },
    wWinter: { id: "wWinter", labelKey: "common.winterWeek", icon: "cal-week" },
    dZomer: { id: "dZomer", labelKey: "rc.period.summerDay", icon: "cal-day" },
    dWinter: {
        id: "dWinter",
        labelKey: "rc.period.winterDay",
        icon: "cal-day",
    },
    dag: { id: "dag", labelKey: "rc.period.daytime", icon: "sun" },
    nacht: { id: "nacht", labelKey: "rc.period.night", icon: "moon" },
    weekdagen: {
        id: "weekdagen",
        labelKey: "common.weekdays",
        icon: "weekdays",
    },
    weekend: { id: "weekend", labelKey: "common.weekend", icon: "weekend" },
    seizoen: {
        id: "seizoen",
        labelKey: "results.net.view.season",
        icon: "sun",
    },
    dagnacht: {
        id: "dagnacht",
        labelKey: "results.net.view.dayNight",
        icon: "daynight",
    },
    weekweekend: {
        id: "weekweekend",
        labelKey: "results.net.view.weekWeekend",
        icon: "weekend",
    },
}

const CARRIER_ICON: Readonly<Record<string, string>> = {
    ELECTRICITY: "bolt-circle",
    HEAT: "radiator",
    METHANE: "flame",
    PETROLEUM_FUEL: "fuel",
    HYDROGEN: "hydrogen",
    IRON_POWDER: "iron",
    ALL: "merge",
    Totaal: "merge",
}
const CARRIER_KEY: Readonly<Record<string, LabelKey>> = {
    ELECTRICITY: "carrier.electricity",
    HEAT: "carrier.heat",
    METHANE: "carrier.gas",
    PETROLEUM_FUEL: "carrier.fuel",
    HYDROGEN: "carrier.hydrogen",
    IRON_POWDER: "carrier.ironPowder",
    ALL: "common.allCarriers",
    Totaal: "common.total",
}
export function carrierOpt(id: string): Opt {
    const labelKey = CARRIER_KEY[id] ?? "common.total"
    return {
        id,
        labelKey,
        icon: CARRIER_ICON[id] ?? "merge",
        rawLabel: CARRIER_KEY[id] ? undefined : id,
    }
}

export const CHART_ICON: Readonly<Record<string, string>> = {
    profielen: "profiles",
    aansluitingen: "totals",
    netbelasting: "grid",
    sankey: "flows",
    capexMaintenance: "capex",
    connectionCosts: "connection",
    energyCosts: "energycost",
    prices: "energycost",
    totalCosts: "totalcost",
    co2: "co2",
    kpiSummary: "totals",
    gto: "merge",
}
export const MODE_ICON: Readonly<Record<ResultsMode, string>> = {
    energy: "bolt",
    economic: "euro",
    sustainability: "leaf",
}

const optsFromIds = (
    ids: readonly string[],
    table: Readonly<Record<string, Opt>>,
): Opt[] => ids.map((id) => table[id]).filter(Boolean)

export function viewsFor(selection: Sel, context: DimCtx): Opt[] {
    switch (selection.chart) {
        // PROFIELEN HAS NO VIEW. It had two — Jaarsimulatie and Live — and now has neither: Live is a period
        // (above), and with it gone Jaarsimulatie named nothing, since every reading of this chart is one. What
        // is left is the pair of readings that were always the real choice, and those are its PAGES:
        // Consumptie/Productie and Import/Export, which `viewOptionsFor` draws as the whole Weergave list.
        case "aansluitingen":
            return selection.carrier === "ELECTRICITY"
                ? optsFromIds(["selfcons", "apparaten"], VIEW_OPTS)
                : []
        case "netbelasting":
            return optsFromIds(["duurkromme", "heatmap"], VIEW_OPTS)
        // BOTH READINGS, WHATEVER THE DRAGER SAYS -- the Weergave list leads the carrier here rather than
        // hanging off it, so the pie is reachable from wherever the reader is standing and `carrierChoicesFor`
        // answers for Totaal once it is picked. What still empties the list is the DATA, never the selection:
        // a run shorter than a year has no monthly picture, and one carrier has no split to draw, so the pie
        // would be a single full circle (a grid node meters one carrier by definition, a connection can).
        case "co2":
            return context.fullYear
                && !context.scopeCarrier
                && context.co2Carriers.length > 1
                ? optsFromIds(["maand", "verdeling"], VIEW_OPTS)
                : []
        // The two directions of a group contract.
        case "gto":
            return optsFromIds(["afname", "teruglevering"], VIEW_OPTS)
        case "totalCosts":
            return optsFromIds(["costDefault", "costWaterfall", "costPayback"], VIEW_OPTS)
        default:
            return []
    }
}

/**
 * The pages the CURRENT view offers, or none — the one place that knows which views are paged.
 *
 * BOTH of Profielen's views are paged now. Consumptie/Productie and Import/Export are back on the Weergave
 * list as one option per combination, and "Live" without a page would be the odd one out on a list of four:
 * it used to stack all three panels at once, which is a third reading of the same run and not a view the
 * reader asked for. Live now reads like Jaarsimulatie does — the pair, or the net line.
 */
export function pagesFor(selection: Sel, context: DimCtx): Opt[] {
    if (pagesInOwnRow(selection.chart)) {
        return context.energyHub
            ? optsFromIds(["tariffDefault", "tariffGto"], PAGE_OPTS)
            : []
    }
    if (selection.chart !== "profielen") {
        return []
    }
    // ONE METERING POINT, ONE READING (issue #149). A transformer measures the net flow through it, and there
    // is no production or consumption behind that to tell apart — so at a node scope Consumptie/Productie is
    // not offered at all, rather than offered and then drawn empty. The net line is electricity's, so heat and
    // every carrier together have Consumptie/Productie only.
    if (context.netOnly) {
        return optsFromIds(["imexp"], PAGE_OPTS)
    }
    return optsFromIds(
        selection.carrier === "ELECTRICITY" || selection.carrier == null
            ? ["consprod", "imexp"]
            : ["consprod"],
        PAGE_OPTS,
    )
}

/** One row of the Weergave list: a view, and the page inside it when that view has pages. */
export interface ViewOpt {
    /** `view`, `view|page`, or the page's own id when the chart has pages and no view. */
    readonly id: string
    /** null when the chart has no view at all and this row IS a page (Profielen). */
    readonly view: string | null
    readonly page: string | null
    /** The halves of the row's name, in order, joined with " - " by the caller. One or two. */
    readonly labelKeys: readonly LabelKey[]
    readonly icon: string
    readonly dead: boolean
}

/**
 * THE WEERGAVE LIST, FLATTENED — one button per thing you can actually be looking at.
 *
 * Profielen has two views and two pages inside each, and offering them as two lists one above the other
 * asks the reader to hold a product in their head. So the product is drawn: four buttons, each naming both
 * halves ("Jaarsimulatie - Consumptie/Productie"). Every other chart has no pages, so its list is exactly
 * its views and this function is the identity on them.
 *
 * The label is composed by the CALLER out of `viewKey` and `pageKey` — this file never calls `t()`, and the
 * two halves are separate rows of the string table on purpose: the view names appear on their own in the
 * chart's sub-line.
 *
 * A CHART WITH PAGES AND NO VIEW is named by its pages alone, and Profielen is now the only one: two rows,
 * "Consumptie/Productie" and "Import/Export", with nothing in front of them. That is the whole reason the
 * label is composed from `labelKeys` rather than from a view plus an optional page — the list says what you
 * are choosing between, and a name repeated on every row is not part of that.
 */
export function viewOptionsFor(selection: Sel, context: DimCtx): ViewOpt[] {
    const out: ViewOpt[] = []
    const views = viewsFor(selection, context)
    if (pagesInOwnRow(selection.chart)) {
        return views.map((view) => ({
            id: view.id,
            view: view.id,
            page: null,
            labelKeys: [view.labelKey],
            icon: view.icon,
            dead: optDead("view", view.id, selection, context),
        }))
    }
    if (views.length === 0) {
        for (const page of pagesFor(selection, context)) {
            out.push({
                id: page.id,
                view: null,
                page: page.id,
                labelKeys: [page.labelKey],
                icon: page.icon,
                dead: false,
            })
        }
        return out
    }
    for (const view of views) {
        const dead = optDead("view", view.id, selection, context)
        const pages = pagesFor({ ...selection, view: view.id }, context)
        if (pages.length === 0) {
            out.push({
                id: view.id,
                view: view.id,
                page: null,
                labelKeys: [view.labelKey],
                icon: view.icon,
                dead,
            })
            continue
        }
        // The PAGE's icon, not the view's: the page is what changes the picture (the consumption/production pair
        // against the net line), and these two icons were drawn for exactly that distinction.
        for (const page of pages) {
            out.push({
                id: `${view.id}|${page.id}`,
                view: view.id,
                page: page.id,
                labelKeys: [view.labelKey, page.labelKey],
                icon: page.icon,
                dead,
            })
        }
    }
    return out
}

/** The id `viewOptionsFor` gives to whatever the selection is standing on right now. */
export function viewOptId(selection: Sel): string | null {
    if (pagesInOwnRow(selection.chart)) {
        return selection.view
    }
    if (selection.view == null) {
        return selection.page
    } // a pages-only chart: the page IS the row
    return selection.page == null
        ? selection.view
        : `${selection.view}|${selection.page}`
}

export function pageOpt(id: string): Opt | null {
    return PAGE_OPTS[id] ?? null
}

export function carrierChoicesFor(
    selection: Sel,
    context: DimCtx,
): { opts: Opt[]; lock: string | null } {
    // THE SCOPE OUTRANKS THE CHART (issue #149). A grid node meters one carrier and every number below is in
    // it, so the cell names that carrier on every chart — not only on the ones whose own table happens to lock
    // one. It stands in front of the switch rather than inside each arm so an arm added later cannot forget it.
    //
    // A lock, not a list of one: `resolveCarrier` takes a lock before it consults `DEAD_OPTS`, which is what
    // lets a heat node land on HEAT — struck through wherever it is a CHOICE, since no scope that spans
    // carriers has a heat series to draw.
    if (context.scopeCarrier) {
        return {
            opts: [carrierOpt(context.scopeCarrier)],
            lock: context.scopeCarrier,
        }
    }
    switch (selection.chart) {
        case "aansluitingen":
            return {
                opts: ["ELECTRICITY", "HEAT", "ALL"].map(carrierOpt),
                lock: null,
            }
        case "energyCosts":
            return {
                opts: [...context.ecCarriers, "Totaal"].map(carrierOpt),
                lock: null,
            }
        // VERDELING IS THE SPLIT ACROSS CARRIERS, so it answers for Totaal and the cell locks: one carrier
        // would leave a pie of a single full circle. Maandtotalen is where the carrier is a choice again.
        case "co2":
            return selection.view === "verdeling"
                ? { opts: [carrierOpt("Totaal")], lock: "Totaal" }
                : {
                      opts: [...context.co2Carriers, "Totaal"].map(carrierOpt),
                      lock: null,
                  }
        case "sankey":
            return { opts: [carrierOpt("ALL")], lock: "ALL" }
        // Feedback batch 1: Profielen offers all three carriers on every view. Only electricity has a time
        // series in the payload; the other two are honest empty states rather than an invented curve.
        case "profielen":
            return {
                opts: ["ELECTRICITY", "HEAT", "ALL"].map(carrierOpt),
                lock: null,
            }
        case "netbelasting":
        case "gto":
            return { opts: [carrierOpt("ELECTRICITY")], lock: "ELECTRICITY" }
        default:
            return { opts: [], lock: null } // capexMaintenance, connectionCosts, totalCosts: no carrier at all
    }
}

export function periodChoicesFor(
    selection: Sel,
    context: DimCtx,
): { opts: Opt[]; lock: string | null } {
    switch (selection.chart) {
        case "profielen": {
            // The periods the results serve — the year and the four peak windows, or the fixed weeks and days
            // of a run without a full year per time step — and LIVE at the head of the list. The period belongs
            // to the chart and not to the page, so turning from Consumptie/Productie to Import/Export keeps the
            // window you are standing in.
            const windows = context.profilePeriods.length
                ? context.profilePeriods
                : ["jaar"]
            return {
                opts: optsFromIds([...LIVE_PERIODS, ...windows], PERIOD_OPTS),
                lock: null,
            }
        }
        // The same periods as Profielen, so a price reads next to the load it came with; there is no live price.
        case "prices":
            return {
                opts: optsFromIds(
                    context.profilePeriods.length
                        ? context.profilePeriods
                        : ["jaar"],
                    PERIOD_OPTS,
                ),
                lock: null,
            }
        case "aansluitingen": {
            const periods = context.totalsPeriods[selection.carrier ?? ""]
            return {
                opts: optsFromIds(
                    periods?.length ? periods : ["jaar"],
                    PERIOD_OPTS,
                ),
                lock: null,
            }
        }
        case "netbelasting":
            if (selection.view === "heatmap") {
                return { opts: [], lock: null }
            }
            return {
                opts: optsFromIds(
                    ["jaar", "seizoen", "dagnacht", "weekweekend"],
                    PERIOD_OPTS,
                ),
                lock: null,
            }
        default:
            return { opts: [], lock: null }
    }
}

/**
 * Periods that share one button in the period row. Choosing that button shows the first of its periods and
 * opens a row with all of them.
 */
interface PeriodGroup extends Opt {
    readonly members: readonly string[]
}
const PERIOD_GROUPS: readonly PeriodGroup[] = [
    {
        id: "live",
        labelKey: "rc.view.live",
        icon: "play",
        members: ["liveWeek", "liveDay"],
    },
    {
        id: "peaks",
        labelKey: "rc.period.peaks",
        icon: "peak-week-high",
        members: ["pwOfftake", "pwFeedin", "pdOfftake", "pdFeedin"],
    },
    {
        id: "seasons",
        labelKey: "rc.period.seasons",
        icon: "sun",
        members: [
            "wZomer",
            "wWinter",
            "dZomer",
            "dWinter",
            "dag",
            "nacht",
            "weekdagen",
            "weekend",
        ],
    },
]

/** One button of the period row: a period of its own, or a group with the periods behind it. */
export interface PeriodButton {
    readonly opt: Opt
    /** The periods a group button stands for, in menu order. Empty for a period of its own. */
    readonly members: readonly Opt[]
}

/**
 * The buttons of a chart's period row. The periods of one group fold into one button, at the place of the
 * first of them. A group needs two periods or more: a single one keeps its own button.
 */
export function periodButtonsFor(
    selection: Sel,
    context: DimCtx,
): PeriodButton[] {
    const periods = periodChoicesFor(selection, context).opts
    const buttons: PeriodButton[] = []
    for (const period of periods) {
        const group = PERIOD_GROUPS.find((one) =>
            one.members.includes(period.id),
        )
        const members = group
            ? periods.filter((other) => group.members.includes(other.id))
            : []
        if (!group || members.length < 2) {
            buttons.push({ opt: period, members: [] })
        } else if (members[0].id === period.id) {
            buttons.push({
                opt: {
                    id: group.id,
                    labelKey: group.labelKey,
                    icon: group.icon,
                },
                members,
            })
        }
    }
    return buttons
}

/** The two windows of the live simulation, in the order Live offers them. */
export const LIVE_PERIODS: readonly string[] = ["liveWeek", "liveDay"]
export const isLivePeriod = (period: string | null | undefined): boolean =>
    period != null && LIVE_PERIODS.includes(period)
const streamsEveryCarrier = (selection: Sel): boolean =>
    selection.chart === "profielen"
    && isLivePeriod(selection.period)
    && selection.page !== "imexp"
// A carrier the results have nothing for in this chart — heat in a selection without heat — is drawn, struck
// through and inert. It keeps its place — a choice that vanishes is one the reader stops looking for — but
// nothing can land on it: not a click, not a hover preview, and not a fall-back when some other dimension moves.
export function optDead(
    dimension: Dim,
    id: string,
    selection: Sel,
    context: DimCtx,
): boolean {
    if (dimension === "carrier" && streamsEveryCarrier(selection)) {
        return false
    }
    if (dimension === "view" && id === "costPayback") {
        const simulation = selection.page === "tariffGto" ? "CURRENT_WITH_GTO" : "CURRENT"
        return !(context.costRuns.includes(simulation) && context.costRuns.includes("ORIGINAL"))
    }
    return (
        dimension === "carrier"
        && (context.deadCarriers[selection.chart]?.has(id) ?? false)
    )
}
const firstAlive = (
    opts: Opt[],
    dimension: Dim,
    selection: Sel,
    context: DimCtx,
): Opt | undefined =>
    opts.find((option) => !optDead(dimension, option.id, selection, context))
    ?? undefined

export function stateOf(
    dimension: Dim,
    selection: Sel,
    context: DimCtx,
): DimState {
    if (dimension === "mode" || dimension === "chart") {
        return "free"
    }
    if (dimension === "view") {
        return viewsFor(selection, context).length > 0 ? "free" : "off"
    }
    if (dimension === "carrier") {
        const carrierChoices = carrierChoicesFor(selection, context)
        if (carrierChoices.opts.length === 0) {
            return "off"
        }
        return carrierChoices.lock || carrierChoices.opts.length === 1
            ? "locked"
            : "free" // one option is not a choice
    }
    const periodChoices = periodChoicesFor(selection, context)
    if (periodChoices.opts.length === 0) {
        return "off"
    }
    return periodChoices.lock || periodChoices.opts.length === 1
        ? "locked"
        : "free"
}

export function optionsOf(
    dimension: Dim,
    selection: Sel,
    context: DimCtx,
): Opt[] {
    if (dimension === "view") {
        return viewsFor(selection, context)
    }
    if (dimension === "carrier") {
        return carrierChoicesFor(selection, context).opts
    }
    if (dimension === "period") {
        return periodChoicesFor(selection, context).opts
    }
    return []
}

export function currentOpt(
    dimension: Dim,
    selection: Sel,
    context: DimCtx,
): Opt | null {
    const id =
        dimension === "view"
            ? selection.view
            : dimension === "carrier"
              ? selection.carrier
              : dimension === "period"
                ? selection.period
                : null
    if (id == null) {
        return null
    }
    if (dimension === "carrier") {
        return carrierOpt(id)
    }
    if (dimension === "period") {
        return PERIOD_OPTS[id] ?? null
    }
    return (
        optionsOf(dimension, selection, context).find(
            (option) => option.id === id,
        ) ?? null
    )
}

function resolveCarrier(selection: Sel, context: DimCtx): string | null {
    const carrierChoices = carrierChoicesFor(selection, context)
    if (carrierChoices.opts.length === 0) {
        return selection.carrier
    } // dimension is off: the held value stays, out of sight
    if (carrierChoices.lock) {
        return carrierChoices.lock
    } // a lock is the chart's own answer, not one of the offered options
    const held =
        selection.carrier != null
        && carrierChoices.opts.some((option) => option.id === selection.carrier)
        && !optDead("carrier", selection.carrier, selection, context)
    return held
        ? selection.carrier
        : (
              firstAlive(carrierChoices.opts, "carrier", selection, context)
              ?? carrierChoices.opts[0]
          ).id
}
function resolveView(selection: Sel, context: DimCtx): string | null {
    const views = viewsFor(selection, context)
    if (views.length === 0) {
        return null
    }
    const held =
        selection.view != null
        && views.some((option) => option.id === selection.view)
        && !optDead("view", selection.view, selection, context)
    return held
        ? selection.view
        : (firstAlive(views, "view", selection, context) ?? views[0]).id
}
function resolvePage(selection: Sel, context: DimCtx): string | null {
    const pages = pagesFor(selection, context)
    if (pages.length === 0) {
        return null
    }
    return selection.page != null
        && pages.some((option) => option.id === selection.page)
        ? selection.page
        : pages[0].id
}
function resolvePeriod(selection: Sel, context: DimCtx): string | null {
    const periodChoices = periodChoicesFor(selection, context)
    if (periodChoices.opts.length === 0) {
        return selection.period
    }
    if (periodChoices.lock) {
        return periodChoices.lock
    }
    const held =
        selection.period != null
        && periodChoices.opts.some((option) => option.id === selection.period)
        && !optDead("period", selection.period, selection, context)
    // Live is never the fall-back, so Profielen opens on the year.
    const fallback = periodChoices.opts.filter(
        (option) => !isLivePeriod(option.id),
    )
    return held
        ? selection.period
        : (
              firstAlive(fallback, "period", selection, context)
              ?? periodChoices.opts[0]
          ).id
}

export function ensure(raw: Sel, context: DimCtx): Sel {
    const selection: Sel = { ...raw }
    const def = chartById(selection.chart)
    if (
        !def
        || !reachableCharts(selection.mode, context.chartSelection).some(
            (chart) => chart.id === selection.chart,
        )
    ) {
        selection.chart =
            reachableCharts(selection.mode, context.chartSelection)[0]?.id
            ?? "profielen"
    }
    selection.carrier = resolveCarrier(selection, context)
    selection.view = resolveView(selection, context)
    selection.period = resolvePeriod(selection, context)
    selection.view = resolveView(selection, context) // totals: views exist on electricity only, so the view follows the carrier
    selection.page = resolvePage(selection, context) // after the view: a page only exists inside the view that offers it
    return selection
}

export function pick(
    dimension: Dim,
    id: string,
    selection: Sel,
    context: DimCtx,
): Sel {
    const next: Sel = { ...selection }
    if (dimension === "mode") {
        if (!modeAvailable(id as ResultsMode, context)) {
            return selection
        }
        next.mode = id as ResultsMode
        if (
            !reachableCharts(next.mode, context.chartSelection).some(
                (chart) => chart.id === next.chart && chart.available,
            )
        ) {
            next.chart = firstAvailableChart(next.mode, context)
            next.period = null
        }
    } else if (dimension === "chart") {
        const def = chartById(id)
        if (!def || !def.available) {
            return selection
        }
        // A LOCKED value is not a choice, so it does not follow the reader to the next chart. Leaving Flows —
        // which is always all carriers — used to hand "all carriers" to Profiles, which then opened on an empty
        // panel for a carrier nobody picked. The freely-choosable dimension starts from its own first option.
        const wasLocked = carrierChoicesFor(selection, context).lock
        next.chart = id
        if (def.mode && def.mode !== next.mode) {
            next.mode = def.mode
        }
        if (wasLocked && !carrierChoicesFor(next, context).lock) {
            next.carrier = null
        }
        // A NEW CHART OPENS ON ITS OWN FIRST PERIOD. Carrying the held one across looks thrifty and reads as a
        // fault: arriving on Totalen with "piekweek afname" still set drew the window's import/export bars and
        // took the Weergave cell away with it, because Totalen's two views are year totals. The period is the
        // one dimension whose meaning changes completely from chart to chart, so it starts fresh. (Batch 2.)
        if (next.chart !== selection.chart) {
            next.period = null
        }
    } else if (dimension === "view") {
        if (optDead("view", id, selection, context)) {
            return selection
        }
        next.view = id
        // PROFIELEN OPENS ON THE YEAR — asked for directly. Live is never a fall-back, so `resolvePeriod`
        // lands on the year on its own. The four peak windows are the zoom you go to next.
    } else if (dimension === "carrier") {
        if (optDead("carrier", id, selection, context)) {
            return selection
        }
        next.carrier = id
    } else {
        if (optDead("period", id, selection, context)) {
            return selection
        }
        next.period = id
    }
    // THE CO2 CHART STANDS ON TOTAAL, arriving and on every step back to Maandtotalen. Coming off Verdeling
    // the carrier is a choice again, and leaving it on whatever the lock held reads as the pie's carrier
    // having been picked -- so the free cell opens on the same value the locked one showed, and stepping to
    // one carrier's bars is the reader's next move rather than an undo. Arriving from Energie is the same
    // story a chart earlier: Elektriciteit is a CO2 carrier too, so it would otherwise follow the reader in.
    // A carrier chosen ON Maandtotalen stands: neither rule fires on a carrier pick.
    const enteringCo2 = next.chart === "co2" && selection.chart !== "co2"
    if (
        enteringCo2
        || (next.chart === "co2" && dimension === "view" && id === "maand")
    ) {
        next.carrier = "Totaal"
    }
    return ensure(next, context)
}

/**
 * Back to a category. It opens on the last choice the reader made in it: the chart, the view, the carrier and
 * the period. Without such a choice, or when its chart is gone, it opens the way `pick` opens a category.
 */
export function returnToMode(
    mode: ResultsMode,
    last: Sel | undefined,
    selection: Sel,
    context: DimCtx,
): Sel {
    const lastChartThere =
        last != null
        && last.mode === mode
        && modeAvailable(mode, context)
        && reachableCharts(mode, context.chartSelection).some(
            (chart) => chart.id === last.chart && chart.available,
        )
    return lastChartThere
        ? ensure(last, context)
        : pick("mode", mode, selection, context)
}

/**
 * Turn to another page of the current view. Its own entry point rather than a sixth `Dim`, because a page has
 * no menu row of its own: nothing about the view, the carrier or the period moves when you turn the page.
 */
export function pickPage(id: string, selection: Sel, context: DimCtx): Sel {
    if (!pagesFor(selection, context).some((option) => option.id === id)) {
        return selection
    }
    return ensure({ ...selection, page: id }, context)
}

/**
 * Land on one row of the Weergave list — both halves in one move.
 *
 * The two halves are still set through `pick` and `pickPage`, so everything they carry comes along: the
 * reading view opening on the year, the period falling back to what the new view offers, `ensure` closing
 * over the rest. Passing `null` for the page is what every unpaged view does.
 */
export function pickViewPage(
    viewId: string | null,
    pageId: string | null,
    selection: Sel,
    context: DimCtx,
): Sel {
    if (viewId != null && optDead("view", viewId, selection, context)) {
        return selection
    }
    const next =
        viewId == null ? selection : pick("view", viewId, selection, context)
    return pageId == null ? next : pickPage(pageId, next, context)
}

export function modeAvailable(mode: ResultsMode, context: DimCtx): boolean {
    return availableCount(mode, context.chartSelection).available > 0
}
export function firstAvailableChart(
    mode: ResultsMode,
    context: DimCtx,
): string {
    const list = reachableCharts(mode, context.chartSelection)
    return (list.find((chart) => chart.available) ?? list[0])?.id ?? "profielen"
}
export function modeOptions(context: DimCtx): Array<{
    id: ResultsMode
    labelKey: LabelKey
    icon: string
    dead: boolean
}> {
    return activeModes(context.chartSelection).map((mode) => ({
        id: mode.id,
        labelKey: mode.labelKey,
        icon: MODE_ICON[mode.id],
        dead: !modeAvailable(mode.id, context),
    }))
}
// A chart the current scope cannot answer stays clickable. The chart area then says what to select.
export function chartOptions(
    mode: ResultsMode,
    context: DimCtx,
): Array<{
    id: string
    labelKey: LabelKey
    icon: string
    dead: boolean
}> {
    return reachableCharts(mode, context.chartSelection).map((chart) => ({
        id: chart.id,
        labelKey: chart.labelKey,
        icon: CHART_ICON[chart.id] ?? "totals",
        dead: !chart.available,
    }))
}

export function sameSel(selA: Sel, selB: Sel): boolean {
    return (
        selA.mode === selB.mode
        && selA.chart === selB.chart
        && selA.view === selB.view
        && selA.carrier === selB.carrier
        && selA.period === selB.period
        && selA.page === selB.page
    )
}

export const DEFAULT_SEL: Sel = {
    mode: "energy",
    chart: "profielen",
    view: null,
    carrier: "ELECTRICITY",
    period: "jaar",
    page: "consprod",
}
