// Net-load heatmap: 12 months x 24 hours, the colour scale and the chart option. The server sends the cells:
// per month and hour of the day the net quarter hour furthest from zero (>= 0 offtake, < 0 feed-in). This file
// lays them out, picks the colour of each and draws the grid; everything here is pure (no DOM except reading
// CSS tokens for the axis chrome at the bottom).

import { cssVar } from "./format.js"
import { t, tf } from "./i18n/labels.js"
import type { LabelKey } from "./i18n/labels.js"

/** A scale the server offers for the selection, by the name of the shared enum value. */
export type HeatScaleId = "LARGEST_PEAK" | "GRID_CAPACITY" | "HOUSEHOLD"

/** The string-table row that names each scale button. */
export const HEAT_SCALE_LABEL: Readonly<Record<HeatScaleId, LabelKey>> = {
    LARGEST_PEAK: "heat.scale.max",
    GRID_CAPACITY: "heat.scale.netcap",
    HOUSEHOLD: "heat.scale.huis",
}

export const heatMonths = (): string[] =>
    Array.from({ length: 12 }, (_, monthIndex) =>
        t(`common.month.full.${monthIndex + 1}` as LabelKey),
    )

/** Short form for narrow panels. */
export const heatMonthsShort = (): string[] =>
    Array.from({ length: 12 }, (_, monthIndex) =>
        t(`common.month.short.${monthIndex + 1}` as LabelKey).toLowerCase(),
    )

/** One cell as the server sends it. */
export interface HeatCell {
    /** 0 = January … 11 = December */
    readonly month: number
    /** 0 … 23 */
    readonly hour: number
    /** The quarter-hour value with the largest absolute magnitude in this cell, signed. >= 0 offtake, < 0 feed-in. */
    readonly value_kW: number
    /** How many quarter-hours fell into this cell — 0 means no data, no color. */
    readonly samples: number
}

export interface HeatGrid {
    /** 12 rows (month) x 24 columns (hour). */
    readonly cells: readonly (readonly HeatCell[])[]
}

/** The heatmap the server sends. */
export interface ServedHeatmap {
    readonly cells: readonly HeatCell[]
    /** The scales this selection is offered, in the server's order. */
    readonly scales: readonly { readonly name: string }[]
    /** The year's strongest offtake or strongest feed-in, whichever is larger. */
    readonly largestPeak_kW: number
    /** 100 % on the scale of one house: the connection of one house. */
    readonly householdConnection_kW: number
}

/** The heatmap laid out as 12 rows of 24 cells. */
export function heatGridOf(
    heatmap: ServedHeatmap | null | undefined,
): HeatGrid | null {
    if (!heatmap || heatmap.cells.length === 0) {
        return null
    }
    return {
        cells: Array.from({ length: 12 }, (_, month) =>
            heatmap.cells.filter((cell) => cell.month === month),
        ),
    }
}

/** The scales the server offers for this selection. */
export function heatScalesOf(
    heatmap: ServedHeatmap | null | undefined,
): HeatScaleId[] {
    return (heatmap?.scales ?? []).map((scale) => scale.name as HeatScaleId)
}

/** What the chosen scale treats as 100%, plus whether that number is measured or estimated. */
export interface HeatScaleRef {
    readonly id: HeatScaleId
    readonly label: string
    /** The reference value in kW. `null` = this scale can't be filled; a written line shows instead of a grid. */
    readonly ref_kW: number | null
    /** Is this reference a value the engine reports, or an assumption? */
    readonly known: boolean
    /** Set when `ref_kW` is null: why this scale can't show anything. */
    readonly blocked: string | null
}

/** The fields of the results' `netLoad` this chart needs. */
export interface HeatNetLoad {
    contractedDeliveryCapacity_kW?: number | null
    deliveryCapacityKnown?: boolean | null
}

/**
 * The 100% of each scale, as the server sends it: the largest peak and the house's connection on the heatmap,
 * the grid capacity (and whether the engine knows it or estimated it) on the results' net load.
 */
export function heatScaleRef(
    id: HeatScaleId,
    heatmap: ServedHeatmap | null | undefined,
    netLoad: HeatNetLoad | null | undefined,
): HeatScaleRef {
    const label = t(HEAT_SCALE_LABEL[id])
    if (id === "HOUSEHOLD") {
        return {
            id,
            label,
            ref_kW: heatmap?.householdConnection_kW ?? null,
            known: true,
            blocked: null,
        }
    }
    if (id === "GRID_CAPACITY") {
        return {
            id,
            label,
            ref_kW: netLoad?.contractedDeliveryCapacity_kW ?? null,
            known: netLoad?.deliveryCapacityKnown === true,
            blocked: null,
        }
    }
    const largestPeak_kW = heatmap?.largestPeak_kW ?? 0
    return largestPeak_kW > 0
        ? { id, label, ref_kW: largestPeak_kW, known: true, blocked: null }
        : {
              id,
              label,
              ref_kW: null,
              known: false,
              blocked: t("heat.blocked.allZero"),
          }
}

// Colours — two soft hues from the chart palette: offtake in the charts' orange, feed-in in their light
// blue. A cell's share of the chosen 100 % decides how full the colour is; near zero it fades into the
// panel, so an empty hour reads as empty instead of as a white block. Orange against light blue is a pair
// from the colour-blind-safe set the other charts use, and the scale bar under the chart names both.

/** How far a cell's colour moves from the panel towards its hue: a trace even near zero, full at 100 %. */
function heatWeight(share: number): number {
    return 0.12 + 0.88 * Math.pow(Math.min(Math.max(share, 0), 1), 0.85)
}

function rgbOf(color: string): [number, number, number] | null {
    const hex = color.trim().replace("#", "")
    if (!/^[0-9a-f]{6}$/i.test(hex)) {
        return null
    }
    return [0, 2, 4].map((i) => parseInt(hex.slice(i, i + 2), 16)) as [
        number,
        number,
        number,
    ]
}

/** [hue] mixed into [base] by [weight] (0 = base, 1 = hue). */
function mixColour(base: string, hue: string, weight: number): string {
    const from = rgbOf(base) ?? [29, 29, 27]
    const to = rgbOf(hue) ?? [238, 119, 51]
    const channel = (i: number) =>
        Math.round(from[i] + (to[i] - from[i]) * weight)
            .toString(16)
            .padStart(2, "0")
    return `#${channel(0)}${channel(1)}${channel(2)}`
}

/** The panel and the two hues, read from the theme so the light theme fades into its own panel. */
function heatPalette() {
    return {
        panel: cssVar("--lux-surface") || "#1d1d1b",
        offtake: cssVar("--dv-cat-4") || "#ee7733",
        feedin: cssVar("--dv-cat-3") || "#33bbee",
        overScale: cssVar("--dv-cap") || "#cc3311",
    }
}

/**
 * The colour of one cell: its hue by sign, as full as its share of [ref_kW]. Anything at or above the
 * reference is the full hue; the chart marks those cells with an edge as well.
 *
 * Returns `null` when there's no reference: no color is the honest answer, not a gray that implies a value.
 */
export function heatmapColor(
    value_kW: number,
    ref_kW: number | null,
): string | null {
    if (ref_kW == null || !(ref_kW > 0) || !Number.isFinite(value_kW)) {
        return null
    }
    const palette = heatPalette()
    return mixColour(
        palette.panel,
        value_kW < 0 ? palette.feedin : palette.offtake,
        heatWeight(Math.abs(value_kW) / ref_kW),
    )
}

/** The steps of the scale bar under the chart, from near zero to 100 %, from the same rule as the cells. */
export function heatScaleSteps(
    sign: "feedin" | "offtake",
    count = 8,
): string[] {
    const palette = heatPalette()
    const hue = sign === "feedin" ? palette.feedin : palette.offtake
    return Array.from({ length: count }, (_, i) =>
        mixColour(palette.panel, hue, heatWeight((i + 1) / count)),
    )
}

/** Does any cell go above the chosen 100 %? Those cells get an edge, and the legend a line for it. */
export function heatHasOverScale(
    grid: HeatGrid | null,
    ref_kW: number | null,
): boolean {
    if (!grid || ref_kW == null || !(ref_kW > 0)) {
        return false
    }
    return grid.cells.some((row) =>
        row.some(
            (cell) => cell.samples > 0 && Math.abs(cell.value_kW) > ref_kW,
        ),
    )
}

// ECharts option — native heatmap series.

// --lux-text-xs is the type scale's floor and the whole scale this canvas gets: ECharts cannot read a
// custom property, so the token is resolved here, and every label in the option below uses it as-is.
function chartFont(): number {
    const parsed = parseFloat(cssVar("--lux-text-xs") || "")
    return Number.isFinite(parsed) && parsed > 0 ? parsed : 12
}

/**
 * A kW number for this chart: one decimal below 10 kW, so the scale of one house does not read as
 * "0 – 1 kW", and whole kW above.
 */
function fmtKwNumber(value_kW: number): string {
    return value_kW.toLocaleString("nl-NL", {
        maximumFractionDigits: Math.abs(value_kW) < 10 ? 1 : 0,
    })
}

/** Compact kW: MW with one decimal once values reach the thousands, otherwise kW as above. */
export function fmtCompact(value: number): string {
    const absolute = Math.abs(value)
    if (absolute >= 1000) {
        return `${(value / 1000).toLocaleString("nl-NL", { maximumFractionDigits: 1 })} MW`
    }
    return `${fmtKwNumber(value)} kW`
}

export interface HeatOptionArgs {
    readonly grid: HeatGrid
    readonly ref: HeatScaleRef
}

/** Room on the left for the short month names. */
const GRID_LEFT = 34

/**
 * A color list along the real ramp, from -reference (left) to +reference (right), for the `visualMap`
 * below. Used only as a fallback path; individual cells get their color from `heatmapColor`.
 */
function rampStops(ref_kW: number, stopCount = 41): string[] {
    const out: string[] = []
    for (let i = 0; i < stopCount; i++) {
        const value = -ref_kW + (2 * ref_kW * i) / (stopCount - 1)
        out.push(heatmapColor(value, ref_kW) ?? "#ffffff")
    }
    return out
}

/**
 * The option for a native ECharts `heatmap` series.
 *
 * Each cell's color comes from `heatmapColor` individually, not from ECharts' own color interpolation, so
 * the cells and the scale bar under the chart come from one rule. Each cell is drawn with an edge in the
 * panel's own colour, which leaves a small gap between cells instead of grid lines; a cell above the chosen
 * 100 % gets an edge in the capacity red instead.
 *
 * A `visualMap` is still required, even though it's invisible (`show: false`) and the legend under the
 * grid does the explaining: ECharts throws in development mode if a heatmap series has no visualMap
 * targeting it — silently working in production but crashing the dev server, which is the wrong place to
 * find that out. Its own color list follows the same ramp, so the required-but-unused fallback path can't
 * produce a different-looking chart than the real one.
 *
 * January is on top (`inverse: true` on the category y-axis).
 */
export function netloadHeatmapOption(args: HeatOptionArgs) {
    const { grid, ref } = args
    const fontSize = chartFont()
    const text = cssVar("--lux-text") || "#1d1d1b"
    const faint = cssVar("--lux-text-faint") || "#6a6862"
    const palette = heatPalette()

    const data = [] as Array<Record<string, unknown>>
    for (const row of grid.cells) {
        for (const cell of row) {
            if (cell.samples === 0) {
                continue
            } // no data = no cell, no color
            const overScale =
                ref.ref_kW != null && Math.abs(cell.value_kW) > ref.ref_kW
            data.push({
                value: [cell.hour, cell.month, cell.value_kW],
                itemStyle: {
                    color:
                        heatmapColor(cell.value_kW, ref.ref_kW)
                        ?? "transparent",
                    borderColor: overScale ? palette.overScale : palette.panel,
                    borderWidth: overScale ? 1.5 : 1,
                    borderRadius: 2,
                },
            })
        }
    }

    return {
        animation: false,
        textStyle: { fontFamily: "inherit", color: text, fontSize },
        grid: { left: GRID_LEFT, right: 4, top: 4, bottom: 36 },
        tooltip: {
            trigger: "item",
            backgroundColor: cssVar("--lux-overlay") || "#ffffff",
            borderColor: cssVar("--lux-border-strong") || "#55554f",
            textStyle: { color: text, fontSize },
            formatter: (params: { value: [number, number, number] }) => {
                const [hour, month, value] = params.value
                const percent = ref.ref_kW
                    ? (Math.abs(value) / ref.ref_kW) * 100
                    : null
                const word = t(value < 0 ? "common.feedin" : "common.offtake")
                const hourRange = `${String(hour).padStart(2, "0")}:00 – ${String((hour + 1) % 24).padStart(2, "0")}:00`
                const lines = [
                    `<b>${heatMonths()[month]}</b>, ${hourRange}`,
                    tf("heat.tooltipValue", {
                        word,
                        kW: fmtKwNumber(Math.abs(value)),
                    }),
                ]
                if (percent != null) {
                    // Against a small scale such as one house's connection a percentage can run high and stop
                    // being readable; past 1000% a multiple ("40x") reads better for the same number.
                    const estimatedSuffix = ref.known
                        ? ""
                        : t("heat.estimatedSuffix")
                    lines.push(
                        percent >= 1000
                            ? tf("heat.tooltipMultiple", {
                                  x: (percent / 100).toLocaleString("nl-NL", {
                                      maximumFractionDigits: 0,
                                  }),
                                  label: ref.label,
                                  est: estimatedSuffix,
                              })
                            : tf("heat.tooltipPercent", {
                                  pct: percent.toLocaleString("nl-NL", {
                                      maximumFractionDigits:
                                          percent >= 100 ? 0 : 1,
                                  }),
                                  label: ref.label,
                                  est: estimatedSuffix,
                              }),
                    )
                }
                lines.push(
                    `<span style="opacity:.7">${t("heat.strongestInCell")}</span>`,
                )
                return lines.join("<br>")
            },
        },
        xAxis: {
            type: "category",
            data: Array.from({ length: 24 }, (_, hour) => String(hour)),
            name: t("heat.axisHourOfDay"),
            nameLocation: "middle",
            nameGap: 22,
            nameTextStyle: { color: faint, fontSize },
            axisLine: { show: false },
            axisTick: { show: false },
            // Every third hour: 0, 3, 6 … 21.
            axisLabel: { color: faint, fontSize, interval: 2 },
            splitArea: { show: false },
        },
        yAxis: {
            type: "category",
            // January on top, December on the bottom.
            data: heatMonthsShort(),
            inverse: true,
            axisLine: { show: false },
            axisTick: { show: false },
            axisLabel: { color: faint, fontSize },
            splitArea: { show: false },
        },
        // Required for a heatmap series (see the function doc above); invisible, colors follow the same ramp.
        visualMap: {
            show: false,
            type: "continuous",
            seriesIndex: 0,
            dimension: 2,
            min: -(ref.ref_kW ?? 1),
            max: ref.ref_kW ?? 1,
            inRange: { color: rampStops(ref.ref_kW ?? 1) },
        },
        series: [
            {
                type: "heatmap",
                data,
                progressive: 0,
                emphasis: {
                    itemStyle: {
                        borderColor: text,
                        borderWidth: 1.5,
                    },
                },
            },
        ],
    }
}
