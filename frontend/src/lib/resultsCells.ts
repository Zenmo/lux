// ── HOW ONE DIMENSION OF THE SELECTION IS NAMED ───────────────────────────────────────────────────────────
// The word, the glyph and the spoken name for one cell of the results bar — "Grafiek: Profielen", the mark
// in front of it, "Verander grafiek, nu Profielen".
//
// It lives outside `resultsBar.ts` because that file deliberately never calls `t()`: it decides what the
// options ARE, this one decides what they are CALLED. And it lives outside both components because both
// need it — the bar draws the cells, and the chart's sub-line (ChartView's sentence) names the same
// dimensions in the same words. Two copies would be two chances for the bar and the line under the picture
// to disagree about what the reader is looking at, which is exactly the disagreement issue #154 closed.

import { t, tf } from "./i18n/labels"
import { icon } from "./resultsIcons"
import { chartById } from "./results"
import {
    chartOptions,
    currentOpt,
    modeOptions,
    stateOf,
    DIM_WORD,
    type Dim,
    type DimState,
    type Sel,
    type DimCtx,
    type Opt,
} from "./resultsBar"
import type { ResultsMode } from "./results"

const EMPTY: ReadonlySet<string> = new Set()

/** An option's own word: the string table's, or the payload's when the option is named by the engine. */
export function optLabel(o: Opt): string {
    return o.rawLabel ?? t(o.labelKey)
}

/** Free / locked / off — whether this cell is a choice, an answer, or nothing at all. */
export function cellHow(dim: Dim, sel: Sel, ctx: DimCtx): DimState {
    return stateOf(dim, sel, ctx)
}

/** The chart mark for a chart id — the head of the result card and the search rows both draw it. */
export function chartIconOf(
    chart: string,
    mode: ResultsMode,
    scopeDead: ReadonlySet<string> = EMPTY,
): string {
    return (
        chartOptions(mode, scopeDead).find((c) => c.id === chart)?.icon
        ?? "totals"
    )
}

/** The cell's glyph, as an `<svg>` string, or '' when the dimension has no current option. */
export function cellIcon(
    dim: Dim,
    sel: Sel,
    ctx: DimCtx,
    scopeDead: ReadonlySet<string> = EMPTY,
): string {
    if (dim === "mode") {
        return icon(
            modeOptions().find((m) => m.id === sel.mode)?.icon ?? "bolt",
            20,
        )
    }
    if (dim === "chart") {
        return icon(chartIconOf(sel.chart, sel.mode, scopeDead), 20)
    }
    const o = currentOpt(dim, sel, ctx)
    return o ? icon(o.icon, 20) : ""
}

/** What the cell currently stands on, in words. */
export function cellValue(dim: Dim, sel: Sel, ctx: DimCtx): string {
    if (dim === "mode") {
        return t(
            modeOptions().find((m) => m.id === sel.mode)?.labelKey
                ?? "results.mode.energy",
        )
    }
    if (dim === "chart") {
        const d = chartById(sel.chart)
        return d ? t(d.labelKey) : ""
    }
    const o = currentOpt(dim, sel, ctx)
    return o ? optLabel(o) : ""
}

/** The cell's spoken name — which also says WHY it cannot be pressed, when it cannot. */
export function cellAria(dim: Dim, sel: Sel, ctx: DimCtx): string {
    const how = cellHow(dim, sel, ctx)
    const word = t(DIM_WORD[dim])
    const def = chartById(sel.chart)
    const chartName = def ? t(def.labelKey) : ""
    if (how === "off") {
        return tf("rc.cell.off", { dim: word, chart: chartName })
    }
    if (how === "locked") {
        return tf("rc.cell.locked", {
            dim: word,
            value: cellValue(dim, sel, ctx),
            chart: chartName,
        })
    }
    return tf("rc.cell.change", { dim: word, value: cellValue(dim, sel, ctx) })
}
