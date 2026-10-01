// ── HOW ONE DIMENSION OF THE SELECTION IS NAMED ───────────────────────────────────────────────────────────
// The word and the glyph for one choice of the results menu — "Profielen", and the mark in front of it.
//
// It lives outside `resultsBar.ts` because that file deliberately never calls `t()`: it decides what the
// options ARE, this one decides what they are CALLED. And it lives outside both components because both
// need it — the menu draws the options, and the chart's sub-line (ChartView's sentence) names the same
// dimensions in the same words.

import { t } from "./i18n/labels"
import { chartById } from "./results"
import {
    chartOptions,
    currentOpt,
    modeOptions,
    stateOf,
    type Dim,
    type DimState,
    type Sel,
    type DimCtx,
    type Opt,
} from "./resultsBar"
import type { ResultsMode } from "./results"

/** An option's own word: the string table's, or the payload's when the option is named by the engine. */
export function optLabel(o: Opt): string {
    return o.rawLabel ?? t(o.labelKey)
}

/** Free / locked / off — whether this dimension is a choice, an answer, or nothing at all. */
export function cellHow(dim: Dim, sel: Sel, ctx: DimCtx): DimState {
    return stateOf(dim, sel, ctx)
}

/** The chart mark for a chart id — the head of the result card and the search rows both draw it. */
export function chartIconOf(chart: string, mode: ResultsMode): string {
    return chartOptions(mode).find((c) => c.id === chart)?.icon ?? "totals"
}

/** What the dimension currently stands on, in words. */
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
