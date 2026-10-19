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

/**
 * Two branches on the sign of the value:
 *   value >= 0 (offtake)   white -> yellow -> orange -> red -> dark red
 *   value <  0 (feed-in)   white -> green -> blue -> dark blue
 * In both, ratio = |value| / reference, capped at 1.2 — anything above the reference lands on the saturated
 * end color. Uses `Math.trunc` (not `Math.round`) to match the integer truncation the ramp is defined by.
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
    let r: number, g: number, b: number
    if (value_kW >= 0) {
        const ratio = Math.min(value_kW / ref_kW, 1.2)
        if (ratio < 0.5) {
            // white -> yellow
            r = 255
            g = 255
            b = Math.trunc(255 * (1 - ratio / 0.5))
        } else if (ratio < 0.9) {
            // yellow -> orange
            r = 255
            g = Math.trunc(255 * (1 - ((ratio - 0.5) / 0.4) * 0.5))
            b = 0
        } else if (ratio < 1.0) {
            // orange -> red
            r = 255
            g = Math.trunc(128 * (1 - (ratio - 0.9) / 0.1))
            b = 0
        } else {
            // red -> dark red
            r = Math.trunc(255 * (1 - Math.min((ratio - 1.0) / 0.2, 1.0) * 0.5))
            g = 0
            b = 0
        }
    } else {
        const ratio = Math.min(Math.abs(value_kW) / ref_kW, 1.2)
        if (ratio < 0.5) {
            // white -> green
            r = Math.trunc(255 * (1 - ratio / 0.5))
            g = 255
            b = Math.trunc(255 * (1 - ratio / 0.5))
        } else if (ratio < 0.9) {
            // green -> blue
            r = 0
            g = Math.trunc(255 * (1 - (ratio - 0.5) / 0.4))
            b = Math.trunc((255 * (ratio - 0.5)) / 0.4)
        } else if (ratio < 1.0) {
            // blue
            r = 0
            g = 0
            b = 255
        } else {
            // dark blue
            r = 0
            g = 0
            b = Math.trunc(255 * (1 - Math.min((ratio - 1.0) / 0.2, 1.0) * 0.5))
        }
    }
    return `#${hex2(r)}${hex2(g)}${hex2(b)}`
}

function hex2(value: number): string {
    return Math.max(0, Math.min(255, value)).toString(16).padStart(2, "0")
}

/**
 * Is this cell light enough that black text reads on it? Uses relative luminance (WCAG), not hue, so the
 * sign in the cell stays readable independent of color.
 */
export function heatCellTextIsDark(fill: string | null): boolean {
    if (!fill || fill.length !== 7) {
        return true
    }
    const channels = [1, 3, 5].map((offset) => {
        const channel = parseInt(fill.slice(offset, offset + 2), 16) / 255
        return channel <= 0.03928
            ? channel / 12.92
            : Math.pow((channel + 0.055) / 1.055, 2.4)
    })
    return (
        0.2126 * channels[0] + 0.7152 * channels[1] + 0.0722 * channels[2]
        > 0.42
    )
}

// Legend — a sign and numbers, not color alone. Magnitude lives in lightness (white = nothing, saturated =
// full), which is colorblind-safe since lightness isn't a color channel. Sign lives only in the color
// family (green/blue vs. yellow/red), which IS the red-green confusion — so each cell also carries a '+'
// or '-', and every band below carries its sign and its kW range.

export interface HeatBand {
    /** 'feedin' (value < 0) or 'delivery' (value >= 0). */
    readonly sign: "feedin" | "delivery"
    /** Lower and upper bound as a fraction of the reference; `toPct` null = "and above". */
    readonly fromPct: number
    readonly toPct: number | null
    /** Sample color from the middle of this band, from the same function the cells use. */
    readonly color: string
    /** This band's kW range at the current reference. */
    readonly range: string
}

/** The four bands per sign, with their kW bounds at this reference. Breakpoints: 0.5 / 0.9 / 1.0 / 1.2. */
export function heatBands(ref_kW: number | null): readonly HeatBand[] {
    if (ref_kW == null || !(ref_kW > 0)) {
        return []
    }
    const formatKw = (fraction: number) => fmtKwNumber(ref_kW * fraction)
    const band = (
        sign: "feedin" | "delivery",
        fromPct: number,
        toPct: number | null,
        at: number,
    ): HeatBand => ({
        sign,
        fromPct,
        toPct,
        color:
            heatmapColor(sign === "feedin" ? -ref_kW * at : ref_kW * at, ref_kW)
            ?? "#ffffff",
        range:
            toPct == null
                ? tf("heat.band.from", { kW: formatKw(fromPct) })
                : `${formatKw(fromPct)} – ${formatKw(toPct)} kW`,
    })
    return [
        band("delivery", 1.0, null, 1.25),
        band("delivery", 0.9, 1.0, 0.95),
        band("delivery", 0.5, 0.9, 0.7),
        band("delivery", 0, 0.5, 0.25),
        band("feedin", 0, 0.5, 0.25),
        band("feedin", 0.5, 0.9, 0.7),
        band("feedin", 0.9, 1.0, 0.95),
        band("feedin", 1.0, null, 1.25),
    ]
}

/** Which bands actually occur in this grid — a legend showing colors that aren't present would be misleading. */
export function heatBandsPresent(
    grid: HeatGrid | null,
    ref_kW: number | null,
): readonly HeatBand[] {
    const all = heatBands(ref_kW)
    if (!grid || ref_kW == null || !(ref_kW > 0)) {
        return all
    }
    return all.filter((band) => {
        for (const row of grid.cells) {
            for (const cell of row) {
                if (cell.samples === 0) {
                    continue
                }
                const isFeedin = cell.value_kW < 0
                if ((band.sign === "feedin") !== isFeedin) {
                    continue
                }
                const ratio = Math.abs(cell.value_kW) / ref_kW
                if (
                    ratio >= band.fromPct
                    && (band.toPct == null ? true : ratio < band.toPct)
                ) {
                    return true
                }
            }
        }
        return false
    })
}

// ECharts option — native heatmap series.

// --lux-text-xs is the type scale's floor and the whole scale this canvas gets: ECharts cannot read a
// custom property, so the token is resolved here, and every label in the option below uses it as-is.
// Nothing derives a smaller size from it (the cell labels and axis ticks used to, at xs-3 and xs-2,
// which put chart text at 9-10px); a sign that will not fit is hidden by heatCellSignFits, not shrunk.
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
    /** Panel width in px; decides whether the sign still fits in a cell. */
    readonly widthPx: number
}

/** Space reserved on the left for month names; the component uses the same constant. */
const GRID_LEFT = 78

/** How wide one cell becomes at this panel width. */
export function heatCellWidth(widthPx: number): number {
    return Math.max(0, (widthPx - GRID_LEFT - 12) / 24)
}

/**
 * Does the '+' or '-' still fit in a cell? A sign is one character at --lux-text-xs and needs 14px.
 */
export function heatCellSignFits(widthPx: number): boolean {
    return heatCellWidth(widthPx) >= 14
}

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
 * Each cell's color comes from `heatmapColor` individually, not from ECharts' own color interpolation:
 * the ramp is a different piecewise function per sign with a hard white floor, and an interpolated
 * `visualMap` would round off those breakpoints. Per-cell `itemStyle.color` wins over the visualMap color,
 * so the exact ramp stays in control.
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
    const { grid, ref, widthPx } = args
    const fontSize = chartFont()
    const text = cssVar("--lux-text") || "#1d1d1b"
    const faint = cssVar("--lux-text-faint") || "#6a6862"
    const border = cssVar("--lux-border") || "#cfe1e0"

    const left = GRID_LEFT
    const cellWidth = heatCellWidth(widthPx)
    const showSign = heatCellSignFits(widthPx)

    const data = [] as Array<Record<string, unknown>>
    for (const row of grid.cells) {
        for (const cell of row) {
            if (cell.samples === 0) {
                continue
            } // no data = no cell, no color
            const fill = heatmapColor(cell.value_kW, ref.ref_kW)
            data.push({
                value: [cell.hour, cell.month, cell.value_kW],
                itemStyle: {
                    color: fill ?? "transparent",
                    borderColor: border,
                    borderWidth: 0.5,
                },
                label: {
                    show: showSign,
                    color: heatCellTextIsDark(fill) ? "#1d1d1b" : "#ffffff",
                    fontSize,
                    formatter: () => (cell.value_kW < 0 ? "-" : "+"),
                },
            })
        }
    }

    return {
        animation: false,
        textStyle: { fontFamily: "inherit", color: text, fontSize },
        grid: { left, right: 12, top: 10, bottom: 34 },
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
            axisLine: { lineStyle: { color: border } },
            axisTick: { show: false },
            axisLabel: {
                color: faint,
                fontSize,
                // Every hour, or every other one. 20, up from 16: the threshold has to clear a
                // two-digit hour at --lux-text-xs, and these ticks used to be drawn at xs-2.
                interval: cellWidth >= 20 ? 0 : 1,
            },
            splitArea: { show: false },
        },
        yAxis: {
            type: "category",
            // January on top, December on the bottom.
            data: heatMonths(),
            inverse: true,
            axisLine: { lineStyle: { color: border } },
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
                        borderColor: cssVar("--lux-text") || "#1d1d1b",
                        borderWidth: 1.5,
                    },
                },
            },
        ],
    }
}
