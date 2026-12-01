// Register for the ⓘ info popovers: which chart (view) owns which string-table rows —
//   what    — one sentence: WHAT the chart shows.
//   terms   — optional: the words the chart is built on that a reader may not know, each with a short definition.
//   purpose — which question to use it for, and which view answers the ones it does not.
//   read    — HOW you read it (axes, signs, controls).
// The actual texts live in `lib/i18n/labels-data.mjs` under `info.<key>.what|purpose|read`, resolved via
// `t()` in InfoPopover.svelte. Where the data comes from and what is reconstructed is documentation, not user text.

import type { LabelKey } from "./i18n/labels.js"

/**
 * What `InfoPopover` accepts: a string-table ROW NAME, or text the caller already resolved.
 *
 * Both really happen and the component says so (`say()`): the chart registry hands it row names, while
 * ControlPanel and the Bedrijfsportaal hand it the engine's own served help text — or a sentence with a
 * name interpolated into it, which no row name can be. Typing the prop as `ChartInfo` said only the first
 * was allowed, which was true of neither the code nor the comment above `say()`.
 */
export interface InfoText {
    readonly what: string
    /** Words the chart is built on, each shown in bold with its definition under it. */
    readonly terms?: readonly InfoTerm[]
    /** Which question this chart answers, and which other view answers the ones it does not. */
    readonly purpose?: string
    readonly read?: string
    readonly steps?: readonly string[]
    readonly note?: string
}

/** A word and its definition, both a row name or text the caller already resolved (see [InfoText]). */
export interface InfoTerm {
    readonly term: string
    readonly text: string
}

/** The registry's own rows: every one of them IS a row name, and that stays checked. */
export interface ChartInfo extends InfoText {
    readonly what: LabelKey
    readonly terms?: readonly { readonly term: LabelKey; readonly text: LabelKey }[]
    readonly purpose?: LabelKey
    readonly read?: LabelKey
}

/**
 * The two sides of the every-carrier Consumptie/Productie stack. The words are the legend's own, so the
 * definition sits under the name the reader sees on the chart. Year and live share them.
 */
const ENERGY_TOTAL_TERMS = [
    { term: "energy.finalConsumption", text: "info.term.finalConsumption" },
    { term: "energy.primaryProduction", text: "info.term.primaryProduction" },
] as const

/**
 * The info for what the card is showing: the most specific entry wins, so a view can have its own text and
 * every other view of the chart falls back to the chart-level entry. Keys are `chart`, `chart.carrier`,
 * `chart.page`, `chart.page.period`, `chart.page.period.carrier` and `chart.carrier.page`; `page` is the view when
 * the chart has no pages (same rule as ChartView's `profPage`). The carrier keys are for charts where the carrier,
 * not a view, changes what is drawn.
 */
export function chartInfoFor(sel: {
    chart: string
    view: string | null
    page: string | null
    period: string | null
    carrier: string | null
}): ChartInfo | undefined {
    const page = sel.page ?? sel.view
    const keys = [
        page && sel.period && sel.carrier
            ? `${sel.chart}.${page}.${sel.period}.${sel.carrier}`
            : null,
        sel.carrier && page ? `${sel.chart}.${sel.carrier}.${page}` : null,
        page && sel.period ? `${sel.chart}.${page}.${sel.period}` : null,
        page ? `${sel.chart}.${page}` : null,
        sel.carrier ? `${sel.chart}.${sel.carrier}` : null,
        sel.chart,
    ]
    for (const key of keys) {
        const info = key ? CHART_INFO[key] : undefined
        if (info) {
            return info
        }
    }
    return undefined
}

// Live has two windows, the last week and the last day, and one text for both.
const LIVE_CONSPROD: ChartInfo = {
    what: "info.profielen.consprod.live.what",
    purpose: "info.profielen.consprod.live.purpose",
    read: "info.profielen.consprod.live.read",
}
const LIVE_CONSPROD_HEAT: ChartInfo = {
    what: "info.profielen.consprod.live.heat.what",
    purpose: "info.profielen.consprod.live.heat.purpose",
    read: "info.profielen.consprod.live.heat.read",
}
const LIVE_CONSPROD_ALL: ChartInfo = {
    what: "info.profielen.consprod.live.all.what",
    terms: ENERGY_TOTAL_TERMS,
    purpose: "info.profielen.consprod.live.all.purpose",
    read: "info.profielen.consprod.live.all.read",
}
const LIVE_IMEXP_ALL: ChartInfo = {
    what: "info.profielen.imexp.live.all.what",
    purpose: "info.profielen.imexp.live.all.purpose",
    read: "info.profielen.imexp.live.all.read",
}
const LIVE_IMEXP: ChartInfo = {
    what: "info.profielen.imexp.live.what",
    purpose: "info.profielen.imexp.live.purpose",
    read: "info.profielen.imexp.live.read",
}

export const CHART_INFO: Readonly<Record<string, ChartInfo>> = {
    "profielen.consprod.jaar": {
        what: "info.profielen.consprod.jaar.what",
        purpose: "info.profielen.consprod.jaar.purpose",
        read: "info.profielen.consprod.jaar.read",
    },
    // Heat and every carrier together have one text per page for all their periods.
    "profielen.HEAT.consprod": {
        what: "info.profielen.heat.what",
        purpose: "info.profielen.heat.purpose",
        read: "info.profielen.heat.read",
    },
    "profielen.ALL.consprod": {
        what: "info.profielen.all.consprod.what",
        terms: ENERGY_TOTAL_TERMS,
        purpose: "info.profielen.all.consprod.purpose",
        read: "info.profielen.all.consprod.read",
    },
    "profielen.ALL.imexp": {
        what: "info.profielen.all.what",
        purpose: "info.profielen.all.purpose",
        read: "info.profielen.all.read",
    },
    "profielen.imexp.jaar": {
        what: "info.profielen.imexp.jaar.what",
        purpose: "info.profielen.imexp.jaar.purpose",
        read: "info.profielen.imexp.jaar.read",
    },
    "profielen.imexp.pwOfftake": {
        what: "info.profielen.imexp.pwOfftake.what",
        purpose: "info.profielen.imexp.pwOfftake.purpose",
        read: "info.profielen.imexp.pw.read",
    },
    "profielen.imexp.pwFeedin": {
        what: "info.profielen.imexp.pwFeedin.what",
        purpose: "info.profielen.imexp.pwFeedin.purpose",
        read: "info.profielen.imexp.pw.read",
    },
    "profielen.imexp.pdOfftake": {
        what: "info.profielen.imexp.pdOfftake.what",
        purpose: "info.profielen.imexp.pdOfftake.purpose",
        read: "info.profielen.imexp.pd.read",
    },
    "profielen.imexp.pdFeedin": {
        what: "info.profielen.imexp.pdFeedin.what",
        purpose: "info.profielen.imexp.pdFeedin.purpose",
        read: "info.profielen.imexp.pd.read",
    },
    "profielen.imexp.wZomer": {
        what: "info.profielen.imexp.wZomer.what",
        purpose: "info.profielen.imexp.wZomer.purpose",
        read: "info.profielen.imexp.w.read",
    },
    "profielen.imexp.wWinter": {
        what: "info.profielen.imexp.wWinter.what",
        purpose: "info.profielen.imexp.wWinter.purpose",
        read: "info.profielen.imexp.w.read",
    },
    "profielen.imexp.dZomer": {
        what: "info.profielen.imexp.dZomer.what",
        purpose: "info.profielen.imexp.dZomer.purpose",
        read: "info.profielen.imexp.d.read",
    },
    "profielen.imexp.dWinter": {
        what: "info.profielen.imexp.dWinter.what",
        purpose: "info.profielen.imexp.dWinter.purpose",
        read: "info.profielen.imexp.d.read",
    },
    "profielen.consprod.liveWeek": LIVE_CONSPROD,
    "profielen.consprod.liveDay": LIVE_CONSPROD,
    "profielen.consprod.liveWeek.HEAT": LIVE_CONSPROD_HEAT,
    "profielen.consprod.liveDay.HEAT": LIVE_CONSPROD_HEAT,
    "profielen.consprod.liveWeek.ALL": LIVE_CONSPROD_ALL,
    "profielen.consprod.liveDay.ALL": LIVE_CONSPROD_ALL,
    "profielen.imexp.liveWeek.ALL": LIVE_IMEXP_ALL,
    "profielen.imexp.liveDay.ALL": LIVE_IMEXP_ALL,
    "profielen.imexp.liveWeek": LIVE_IMEXP,
    "profielen.imexp.liveDay": LIVE_IMEXP,
    "profielen.consprod.pwOfftake": {
        what: "info.profielen.consprod.pwOfftake.what",
        purpose: "info.profielen.consprod.pwOfftake.purpose",
        read: "info.profielen.consprod.pw.read",
    },
    "profielen.consprod.pwFeedin": {
        what: "info.profielen.consprod.pwFeedin.what",
        purpose: "info.profielen.consprod.pwFeedin.purpose",
        read: "info.profielen.consprod.pw.read",
    },
    "profielen.consprod.pdOfftake": {
        what: "info.profielen.consprod.pdOfftake.what",
        purpose: "info.profielen.consprod.pdOfftake.purpose",
        read: "info.profielen.consprod.pd.read",
    },
    "profielen.consprod.wZomer": {
        what: "info.profielen.consprod.wZomer.what",
        purpose: "info.profielen.consprod.wZomer.purpose",
        read: "info.profielen.consprod.w.read",
    },
    "profielen.consprod.wWinter": {
        what: "info.profielen.consprod.wWinter.what",
        purpose: "info.profielen.consprod.wWinter.purpose",
        read: "info.profielen.consprod.w.read",
    },
    "profielen.consprod.dZomer": {
        what: "info.profielen.consprod.dZomer.what",
        purpose: "info.profielen.consprod.dZomer.purpose",
        read: "info.profielen.consprod.d.read",
    },
    "profielen.consprod.dWinter": {
        what: "info.profielen.consprod.dWinter.what",
        purpose: "info.profielen.consprod.dWinter.purpose",
        read: "info.profielen.consprod.d.read",
    },
    "profielen.consprod.pdFeedin": {
        what: "info.profielen.consprod.pdFeedin.what",
        purpose: "info.profielen.consprod.pdFeedin.purpose",
        read: "info.profielen.consprod.pd.read",
    },
    aansluitingen: {
        what: "info.aansluitingen.what",
        read: "info.aansluitingen.read",
    },
    "aansluitingen.selfcons": {
        what: "info.aansluitingen.selfcons.jaar.what",
        purpose: "info.aansluitingen.selfcons.jaar.purpose",
        read: "info.aansluitingen.selfcons.jaar.read",
    },
    "aansluitingen.apparaten": {
        what: "info.aansluitingen.apparaten.jaar.what",
        purpose: "info.aansluitingen.apparaten.jaar.purpose",
        read: "info.aansluitingen.apparaten.jaar.read",
    },
    "aansluitingen.HEAT": {
        what: "info.aansluitingen.heat.what",
        purpose: "info.aansluitingen.heat.purpose",
        read: "info.aansluitingen.heat.read",
    },
    "aansluitingen.ALL": {
        what: "info.aansluitingen.all.what",
        purpose: "info.aansluitingen.all.purpose",
        read: "info.aansluitingen.all.read",
    },
    "netbelasting.duurkromme.jaar": {
        what: "info.netbelasting.duurkromme.jaar.what",
        purpose: "info.netbelasting.duurkromme.jaar.purpose",
        read: "info.netbelasting.duurkromme.jaar.read",
    },
    // The week around the highest offtake and the week around the highest feed-in: what the period draws today.
    "netbelasting.duurkromme.seizoen": {
        what: "info.netbelasting.duurkromme.seizoen.what",
        purpose: "info.netbelasting.duurkromme.seizoen.purpose",
        read: "info.netbelasting.duurkromme.seizoen.read",
    },
    // Not a period yet: the fixed summer and winter week variant. Rename the key to the period id it gets.
    "netbelasting.duurkromme.seizoenTypisch": {
        what: "info.netbelasting.duurkromme.seizoenTypisch.what",
        purpose: "info.netbelasting.duurkromme.seizoenTypisch.purpose",
        read: "info.netbelasting.duurkromme.seizoenTypisch.read",
    },
    "netbelasting.duurkromme.dagnacht": {
        what: "info.netbelasting.duurkromme.dagnacht.what",
        purpose: "info.netbelasting.duurkromme.dagnacht.purpose",
        read: "info.netbelasting.duurkromme.dagnacht.read",
    },
    "netbelasting.duurkromme.weekweekend": {
        what: "info.netbelasting.duurkromme.weekweekend.what",
        purpose: "info.netbelasting.duurkromme.weekweekend.purpose",
        read: "info.netbelasting.duurkromme.weekweekend.read",
    },
    "netbelasting.heatmap": {
        what: "info.netbelasting.heatmap.what",
        purpose: "info.netbelasting.heatmap.purpose",
        read: "info.netbelasting.heatmap.read",
    },
    sankey: {
        what: "info.sankey.what",
        purpose: "info.sankey.purpose",
        read: "info.sankey.read",
    },
    gto: {
        what: "info.gto.what",
        read: "info.gto.read",
    },
    energyCosts: {
        what: "info.energyCosts.what",
        purpose: "info.energyCosts.purpose",
        read: "info.energyCosts.read",
    },
    capexMaintenance: {
        what: "info.capexMaintenance.what",
        purpose: "info.capexMaintenance.purpose",
        read: "info.capexMaintenance.read",
    },
    connectionCosts: {
        what: "info.connectionCosts.what",
        purpose: "info.connectionCosts.purpose",
        read: "info.connectionCosts.read",
    },
    totalCosts: {
        what: "info.totalCosts.what",
        purpose: "info.totalCosts.purpose",
        read: "info.totalCosts.read",
    },
    "co2.maand": {
        what: "info.co2.maand.what",
        purpose: "info.co2.maand.purpose",
        read: "info.co2.maand.read",
    },
    "co2.verdeling": {
        what: "info.co2.verdeling.what",
        purpose: "info.co2.verdeling.purpose",
        read: "info.co2.verdeling.read",
    },
    // No entry on purpose: the Key figures chart (kpiSummary) is not in the MVP.
}
