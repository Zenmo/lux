import type { LabelKey } from "./i18n/labels"
import {
    activeModes,
    availableCount,
    chartById,
    loadedCharts,
    overflowCharts,
    reachableCharts,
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
     * deliberately NOT a `Dim`: `DIM_ORDER` is the bar, and the whole point of the merge is that the bar has
     * one cell for these two and the choice between them lives inside the view.
     */
    page: string | null
}

export interface DimCtx {
    ecCarriers: readonly string[] // active energy-cost carriers off the payload
    co2Carriers: readonly string[] // active CO2 carriers off the payload
    fullYear: boolean // run covers >= 8760 h
    storeTotalAssetFlows: boolean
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
}

export interface Opt {
    readonly id: string
    readonly labelKey: LabelKey
    readonly icon: string
    readonly rawLabel?: string // for options named by the payload (carrier enums) instead of the table
}

/**
 * THE CELLS OF THE BAR — and `view` is no longer one of them (issue #154).
 *
 * Weergave was never a dimension you choose on its own: every list it can offer is a list the CHART decides
 * (`viewsFor`), and half the charts offer none at all, so the cell spent most of its life switched off while
 * still taking a fifth of the bar. It is now a SECOND SECTION INSIDE THE CHART PANEL: pick a chart, and its
 * views appear under the chart row — or, when the chart has no views to offer, the panel closes and the chart
 * is simply shown.
 *
 * `'view'` stays a `Dim` everywhere else: `stateOf`, `optionsOf`, `pick` and `DIM_WORD`/`DIM_PANEL` are what
 * that second section is built from, and the sub-line under the chart title still names the view.
 */
export const DIM_ORDER: readonly Dim[] = ["mode", "chart", "carrier", "period"]

export const DIM_WORD: Readonly<Record<Dim | "search", LabelKey>> = {
    mode: "rc.dim.mode",
    chart: "rc.dim.chart",
    view: "rc.dim.view",
    carrier: "rc.dim.carrier",
    period: "rc.dim.period",
    search: "rc.dim.search",
}
export const DIM_PANEL: Readonly<Record<Dim, LabelKey>> = {
    mode: "rc.panel.mode",
    chart: "rc.panel.chart",
    view: "rc.panel.view",
    carrier: "rc.panel.carrier",
    period: "rc.panel.period",
}

const VIEW_OPTS: Readonly<Record<string, Opt>> = {
    selfcons: {
        id: "selfcons",
        labelKey: "rc.view.selfcons",
        icon: "selfcons",
    },
    apparaten: {
        id: "apparaten",
        labelKey: "results.chart.apparaten",
        icon: "devices",
    },
    duurkromme: {
        id: "duurkromme",
        labelKey: "rc.view.duurkromme",
        icon: "duration",
    },
    heatmap: { id: "heatmap", labelKey: "rc.view.heatmap", icon: "heatmap" },
    jaar: { id: "jaar", labelKey: "rc.view.perQuarter", icon: "cal-year" },
    maand: { id: "maand", labelKey: "rc.view.perMonth", icon: "cal-month" },
    verdeling: { id: "verdeling", labelKey: "rc.view.pie", icon: "pie" },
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
}

export const PERIOD_OPTS: Readonly<Record<string, Opt>> = {
    /**
     * LIVE IS A PERIOD, and it always was one: it is the window the picture covers, the same question the
     * year and the four peak weeks answer. It spent its life on the Weergave list instead, where it was the
     * fourth of four rows and had to be paired with a page to make sense of it — and where it made
     * Jaarsimulatie a name for "not Live" rather than for anything of its own.
     *
     * It is offered by Profielen only, first in that chart's list, and it is DEAD (see `DEAD_OPTS`): drawn,
     * struck through, inert. So the list opens on the year, which is the first option that can be landed on.
     */
    live: { id: "live", labelKey: "rc.view.live", icon: "play" },
    jaar: { id: "jaar", labelKey: "common.year", icon: "cal-year" },
    week: { id: "week", labelKey: "common.week", icon: "cal-week" },
    oneDay: { id: "oneDay", labelKey: "common.day", icon: "cal-day" },
    pwWinter: {
        id: "pwWinter",
        labelKey: "rc.period.peakWeekOfftake",
        icon: "peak-week-high",
    },
    pwZomer: {
        id: "pwZomer",
        labelKey: "rc.period.peakWeekFeedin",
        icon: "peak-week-low",
    },
    pdWinter: {
        id: "pdWinter",
        labelKey: "rc.period.peakDayOfftake",
        icon: "peak-day-high",
    },
    pdZomer: {
        id: "pdZomer",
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
    batteries: "storage",
    balans: "balance",
    apparaten: "devices",
    gto: "gta",
    gelijktijdigheid: "simultaneity",
    capexOpex: "capex",
    connectionCosts: "connection",
    energyCosts: "energycost",
    totalCosts: "totalcost",
    co2: "co2",
    kpiSummary: "totals",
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
                && selection.period === "jaar"
                ? optsFromIds(["selfcons", "apparaten"], VIEW_OPTS)
                : []
        case "netbelasting":
            return optsFromIds(["duurkromme", "heatmap"], VIEW_OPTS)
        case "balans":
            return context.fullYear
                ? optsFromIds(["jaar", "maand"], VIEW_OPTS)
                : []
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
    if (selection.chart !== "profielen") {
        return []
    }
    // ONE METERING POINT, ONE READING (issue #149). A transformer measures the net flow through it, and there
    // is no production or consumption behind that to tell apart — so at a node scope Consumptie/Productie is
    // not offered at all, rather than offered and then drawn empty.
    return optsFromIds(
        context.netOnly ? ["imexp"] : ["consprod", "imexp"],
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
        const dead = optDead("view", view.id)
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
        case "batteries":
        case "balans":
        case "apparaten":
        case "gto":
        case "gelijktijdigheid":
            return { opts: [carrierOpt("ELECTRICITY")], lock: "ELECTRICITY" }
        default:
            return { opts: [], lock: null } // capexOpex, connectionCosts, totalCosts: no carrier at all
    }
}

export function periodChoicesFor(
    selection: Sel,
    context: DimCtx,
): { opts: Opt[]; lock: string | null } {
    switch (selection.chart) {
        case "profielen": {
            // The year and the four peak windows — and LIVE at the head of the list, struck through. The period
            // belongs to the chart and not to the page, so turning from Consumptie/Productie to Import/Export
            // keeps the window you are standing in.
            const windows = context.storeTotalAssetFlows
                ? ["jaar", "pwWinter", "pwZomer", "pdWinter", "pdZomer"]
                : ["jaar", "wZomer", "wWinter", "dZomer", "dWinter"]
            return {
                opts: optsFromIds(["live", ...windows], PERIOD_OPTS),
                lock: null,
            }
        }
        case "aansluitingen":
            if (selection.carrier !== "ELECTRICITY") {
                return {
                    opts: optsFromIds(["jaar"], PERIOD_OPTS),
                    lock: "jaar",
                }
            }
            return {
                opts: optsFromIds(
                    [
                        "jaar",
                        "pwWinter",
                        "pwZomer",
                        "dag",
                        "nacht",
                        "weekdagen",
                        "weekend",
                    ],
                    PERIOD_OPTS,
                ),
                lock: null,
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
        case "batteries":
            return {
                opts: optsFromIds(
                    context.storeTotalAssetFlows
                        ? ["jaar", "pwWinter", "pwZomer"]
                        : ["jaar", "wZomer", "wWinter"],
                    PERIOD_OPTS,
                ),
                lock: null,
            }
        default:
            return { opts: [], lock: null }
    }
}

// Feedback batch 2: two carriers and one view are drawn, struck through and inert wherever they are offered.
// They keep their place — a choice that vanishes is one the reader stops looking for — but nothing can land
// on them: not a click, not a hover preview, and not a fall-back when some other dimension moves.
const DEAD_OPTS: Readonly<Record<string, ReadonlySet<string>>> = {
    carrier: new Set(["HEAT", "ALL"]),
    view: new Set(["heatmap"]),
    // Live is drawn at the head of Profielen's period list and cannot be landed on — not by a click, not by
    // a hover preview, and not as the fall-back when another dimension moves (`resolvePeriod` picks the first
    // ALIVE option, which is why the chart still opens on the year).
    period: new Set(["live"]),
}
export function optDead(dimension: Dim, id: string): boolean {
    return DEAD_OPTS[dimension]?.has(id) ?? false
}
const firstAlive = (opts: Opt[], dimension: Dim): Opt | undefined =>
    opts.find((option) => !optDead(dimension, option.id)) ?? undefined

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
        && !optDead("carrier", selection.carrier)
    return held
        ? selection.carrier
        : (firstAlive(carrierChoices.opts, "carrier") ?? carrierChoices.opts[0])
              .id
}
function resolveView(selection: Sel, context: DimCtx): string | null {
    const views = viewsFor(selection, context)
    if (views.length === 0) {
        return null
    }
    const held =
        selection.view != null
        && views.some((option) => option.id === selection.view)
        && !optDead("view", selection.view)
    return held ? selection.view : (firstAlive(views, "view") ?? views[0]).id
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
        && !optDead("period", selection.period)
    return held
        ? selection.period
        : (firstAlive(periodChoices.opts, "period") ?? periodChoices.opts[0]).id
}

export function ensure(raw: Sel, context: DimCtx): Sel {
    const selection: Sel = { ...raw }
    const def = chartById(selection.chart)
    if (
        !def
        || !reachableCharts(selection.mode).some(
            (chart) => chart.id === selection.chart,
        )
    ) {
        selection.chart = loadedCharts(selection.mode)[0]?.id ?? "profielen"
    }
    selection.carrier = resolveCarrier(selection, context)
    selection.view = resolveView(selection, context)
    selection.period = resolvePeriod(selection, context)
    selection.view = resolveView(selection, context) // totals: view exists only on electricity + year, so it follows the period
    selection.page = resolvePage(selection, context) // after the view: a page only exists inside the view that offers it
    return selection
}

export function pick(
    dimension: Dim,
    id: string,
    selection: Sel,
    context: DimCtx,
    modesOff: ReadonlySet<ResultsMode> = MODE_OFF,
): Sel {
    const next: Sel = { ...selection }
    if (dimension === "mode") {
        if (!modeAvailable(id as ResultsMode, modesOff)) {
            return selection
        }
        next.mode = id as ResultsMode
        if (
            !reachableCharts(next.mode).some(
                (chart) => chart.id === next.chart && chart.available,
            )
        ) {
            next.chart = firstAvailableChart(next.mode)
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
        if (optDead("view", id)) {
            return selection
        }
        next.view = id
        // PROFIELEN OPENS ON THE YEAR — asked for directly, and it still holds without a rule of its own: the
        // year is the first option of that chart's period list that can be landed on, since Live above it is
        // dead, so `resolvePeriod` lands there on its own. The four peak windows are the zoom you go to next.
    } else if (dimension === "carrier") {
        if (optDead("carrier", id)) {
            return selection
        }
        next.carrier = id
    } else {
        if (optDead("period", id)) {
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
 * Turn to another page of the current view. Its own entry point rather than a sixth `Dim`, because a page is
 * not a cell on the bar: nothing about the view, the carrier or the period moves when you turn the page.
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
    if (viewId != null && optDead("view", viewId)) {
        return selection
    }
    const next =
        viewId == null ? selection : pick("view", viewId, selection, context)
    return pageId == null ? next : pickPage(pageId, next, context)
}

/**
 * Feedback batch 1: Financieel is out of service whatever the registry says — drawn, struck through and
 * inert, so the reader can see it is coming rather than that it vanished.
 *
 * Every reader of it takes an override, so a screen can still decide otherwise; today both the results
 * column and the Bedrijfsportaal's board pass this set itself.
 */
export const MODE_OFF: ReadonlySet<ResultsMode> = new Set<ResultsMode>([
    "economic",
])

export function modeAvailable(
    mode: ResultsMode,
    modesOff: ReadonlySet<ResultsMode> = MODE_OFF,
): boolean {
    return !modesOff.has(mode) && availableCount(mode).available > 0
}
export function firstAvailableChart(mode: ResultsMode): string {
    const list = reachableCharts(mode)
    return (list.find((chart) => chart.available) ?? list[0])?.id ?? "profielen"
}
export function modeOptions(
    modesOff: ReadonlySet<ResultsMode> = MODE_OFF,
): Array<{ id: ResultsMode; labelKey: LabelKey; icon: string; dead: boolean }> {
    return activeModes().map((mode) => ({
        id: mode.id,
        labelKey: mode.labelKey,
        icon: MODE_ICON[mode.id],
        dead: !modeAvailable(mode.id, modesOff),
    }))
}
/**
 * The chart row for a mode, at a scope.
 *
 * `dead` now has two causes and the panel renders both the same way — dimmed and struck through:
 *  1. the engine does not serialize that chart yet (`available: false`), and
 *  2. THIS SCOPE cannot answer it (`notApplicable`) — GTO over a single connection, connection costs over
 *     the whole area. Same treatment on purpose: the row keeps its shape as you click around the map, so
 *     you can see what a scope cannot say instead of watching buttons appear and disappear.
 */
export function chartOptions(
    mode: ResultsMode,
    notApplicable: ReadonlySet<string> = EMPTY,
): Array<{
    id: string
    labelKey: LabelKey
    icon: string
    dead: boolean
    overflow: boolean
}> {
    const overflowIds = new Set(overflowCharts(mode).map((chart) => chart.id))
    return reachableCharts(mode).map((chart) => ({
        id: chart.id,
        labelKey: chart.labelKey,
        icon: CHART_ICON[chart.id] ?? "totals",
        dead: !chart.available || notApplicable.has(chart.id),
        overflow: overflowIds.has(chart.id),
    }))
}

const EMPTY: ReadonlySet<string> = new Set()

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
