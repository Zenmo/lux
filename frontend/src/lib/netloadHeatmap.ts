// Net-load heatmap: 12 months x 24 hours, data prep + color scale. This is the data backbone of
// `components/NetloadHeatmap.svelte` — everything here is pure (no DOM except reading CSS tokens for the
// axis chrome at the bottom), so the calculation core can be tested on its own.
//
// One deliberate deviation, stated on screen too: the original fills each cell with the single largest
// individual device-flow in that hour, picked across many per-category channels. The engine doesn't
// serialize per-category time series — only per-category yearly totals, and a single net quarter-hourly
// series. This heatmap therefore uses that net series: per cell, the quarter-hour value with the largest
// absolute magnitude. Same cells, same sign convention (>= 0 offtake, < 0 feed-in), same max-magnitude
// rule — just a net quantity instead of the largest individual flow. The "Max value" scale is unaffected
// by this: its own reference is derived from the same net series either way.
//
// The fixed days-per-month table intentionally has no leap-year logic (February is always 28), matching
// `monthlyBalanceBuckets` in charts.ts.

import { cssVar } from "./format.js"
import { t, tf } from "./i18n/labels.js"
import type { LabelKey } from "./i18n/labels.js"

/** The three scale pills above the grid. */
export type HeatScaleId = "max" | "netcap" | "huis"

export interface HeatScaleDef {
    readonly id: HeatScaleId
    /** The string-table row that names this pill — read it with `t()`. */
    readonly labelKey: LabelKey
    readonly setting: "MAX" | "TRAFO" | "FIVEKW"
}

export const HEAT_SCALE_DEFAULT: HeatScaleId = "max"

export const HEAT_SCALES: readonly HeatScaleDef[] = [
    { id: "max", labelKey: "heat.scale.max", setting: "MAX" },
    { id: "netcap", labelKey: "heat.scale.netcap", setting: "TRAFO" },
    { id: "huis", labelKey: "heat.scale.huis", setting: "FIVEKW" },
] as const

export const heatMonths = (): string[] =>
    Array.from({ length: 12 }, (_, monthIndex) =>
        t(`common.month.full.${monthIndex + 1}` as LabelKey),
    )

/** Short form for narrow panels. */
export const heatMonthsShort = (): string[] =>
    Array.from({ length: 12 }, (_, monthIndex) =>
        t(`common.month.short.${monthIndex + 1}` as LabelKey).toLowerCase(),
    )

/** No leap-year logic: February is always 28. Sum x 24h / 0.25h = 35,040, matching the year series length. */
const DAYS_IN_MONTH: readonly number[] = [
    31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31,
] as const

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
    /** How many points of the series were actually used. */
    readonly samplesUsed: number
    /** How many the month layout expected (365 x 24 / resolution). */
    readonly samplesExpected: number
    /** Strongest feed-in (most negative) and strongest offtake, with their cell — for the summary line. */
    readonly peakFeedin: HeatCell | null
    readonly peakDelivery: HeatCell | null
}

/**
 * The 12x24 aggregation. Each cell keeps the value with the largest absolute magnitude, sign included —
 * an average would smooth away the peak this chart exists to show. Because every month length is a
 * multiple of 96 quarter-hours, an hour index within a month lines up with the same hour across the
 * whole series, so aggregation doesn't depend on where a month starts.
 */
export function monthHourPeakGrid(
    series_kW: readonly number[] | null | undefined,
    timeStep_h: number,
): HeatGrid {
    const series = series_kW ?? []
    const resolution = timeStep_h > 0 ? timeStep_h : 0.25
    const peakValue = Array.from({ length: 12 }, () =>
        new Array<number>(24).fill(0),
    )
    const samples = Array.from({ length: 12 }, () =>
        new Array<number>(24).fill(0),
    )

    let sampleIndex = 0
    let samplesExpected = 0
    for (let month = 0; month < 12; month++) {
        const samplesInMonth = Math.round(
            (DAYS_IN_MONTH[month] * 24) / resolution,
        )
        samplesExpected += samplesInMonth
        for (
            let sampleInMonth = 0;
            sampleInMonth < samplesInMonth;
            sampleInMonth++, sampleIndex++
        ) {
            const hour = Math.trunc((sampleInMonth * resolution) % 24)
            if (hour < 0 || hour > 23) {
                continue
            }
            const sampleValue = series[sampleIndex]
            // A partial run (fewer than 35,040 points) shouldn't index past the end of the series.
            if (sampleValue == null || !Number.isFinite(sampleValue)) {
                continue
            }
            if (
                samples[month][hour] === 0
                || Math.abs(sampleValue) > Math.abs(peakValue[month][hour])
            ) {
                peakValue[month][hour] = sampleValue
            }
            samples[month][hour]++
        }
    }

    const cells: HeatCell[][] = []
    let peakFeedin: HeatCell | null = null
    let peakDelivery: HeatCell | null = null
    for (let month = 0; month < 12; month++) {
        const row: HeatCell[] = []
        for (let hour = 0; hour < 24; hour++) {
            const cell: HeatCell = {
                month,
                hour,
                value_kW: peakValue[month][hour],
                samples: samples[month][hour],
            }
            row.push(cell)
            if (cell.samples === 0) {
                continue
            }
            if (
                cell.value_kW < 0
                && (peakFeedin == null || cell.value_kW < peakFeedin.value_kW)
            ) {
                peakFeedin = cell
            }
            if (
                cell.value_kW >= 0
                && (peakDelivery == null
                    || cell.value_kW > peakDelivery.value_kW)
            ) {
                peakDelivery = cell
            }
        }
        cells.push(row)
    }

    return {
        cells,
        samplesUsed: Math.min(sampleIndex, series.length),
        samplesExpected,
        peakFeedin,
        peakDelivery,
    }
}

/** What the chosen pill treats as 100%, plus whether that number is measured or estimated. */
export interface HeatScaleRef {
    readonly id: HeatScaleId
    readonly label: string
    /** The reference value in kW. `null` = this pill can't be filled; show a written line instead of a grid. */
    readonly ref_kW: number | null
    /** Is this reference a value the engine reports, or an assumption? */
    readonly known: boolean
    /** One line: where this number comes from. Goes under the grid. */
    readonly provenance: string
    /** Set when `ref_kW` is null: why this scale can't show anything. */
    readonly blocked: string | null
}

/** The fields of `/results.netLoad` (and `/scope.netLoad`) this chart needs. */
export interface HeatNetLoad {
    contractedDeliveryCapacity_kW?: number | null
    deliveryCapacityKnown?: boolean | null
    peakDelivery_kW?: number | null
    peakFeedin_kW?: number | null
}

/**
 * The scale reference per pill:
 *  • MAX    — the larger of the engine's own peak offtake and peak feed-in. Falls back to scanning the
 *             grid itself when `netLoad` isn't available.
 *  • TRAFO  — the connection's contracted delivery capacity. At area level the engine may not know this
 *             for certain, in which case it's an assumption and the label says so.
 *  • FIVEKW — a fixed 5 kW, not a measurement.
 */
export function heatScaleRef(
    id: HeatScaleId,
    netLoad: HeatNetLoad | null | undefined,
    grid: HeatGrid | null,
): HeatScaleRef {
    const labelKey = HEAT_SCALES.find((scale) => scale.id === id)?.labelKey
    const label = labelKey ? t(labelKey) : id

    if (id === "huis") {
        return {
            id,
            label,
            ref_kW: 5,
            known: true,
            blocked: null,
            provenance: t("heat.prov.huis"),
        }
    }

    if (id === "netcap") {
        const capacity = netLoad?.contractedDeliveryCapacity_kW
        if (capacity == null || !Number.isFinite(capacity) || capacity <= 0) {
            return {
                id,
                label,
                ref_kW: null,
                known: false,
                provenance: "",
                blocked: t("heat.blocked.netcap"),
            }
        }
        const known = netLoad?.deliveryCapacityKnown === true
        return {
            id,
            label,
            ref_kW: capacity,
            known,
            blocked: null,
            provenance: tf(
                known ? "heat.prov.netcapKnown" : "heat.prov.netcapEstimated",
                { cap: fmtKW(capacity) },
            ),
        }
    }

    // 'max'
    const peakDelivery = numOrNull(netLoad?.peakDelivery_kW)
    const peakFeedin = numOrNull(netLoad?.peakFeedin_kW)
    let ref: number | null = null
    let how = ""
    if (peakDelivery != null || peakFeedin != null) {
        ref = Math.max(
            Math.max(0, peakDelivery ?? 0),
            Math.abs(Math.min(0, -(peakFeedin ?? 0))),
        )
        how = t("heat.how.fromCurve")
    } else if (grid) {
        let highest = 0
        for (const row of grid.cells) {
            for (const cell of row) {
                if (cell.samples > 0) {
                    highest = Math.max(highest, Math.abs(cell.value_kW))
                }
            }
        }
        ref = highest > 0 ? highest : null
        how = t("heat.how.fromGrid")
    }
    if (ref == null || ref <= 0) {
        return {
            id,
            label,
            ref_kW: null,
            known: false,
            provenance: "",
            blocked: t("heat.blocked.allZero"),
        }
    }
    return {
        id,
        label,
        ref_kW: ref,
        known: true,
        blocked: null,
        provenance: tf("heat.prov.max", { ref: fmtKW(ref), how }),
    }
}

function numOrNull(value: number | null | undefined): number | null {
    return value != null && Number.isFinite(value) ? value : null
}

/** Dutch-locale thousands separator, kW suffix. */
export function fmtKW(value: number): string {
    return `${Math.round(value).toLocaleString("nl-NL")} kW`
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

// Legend — words and numbers, not color alone. Magnitude lives in lightness (white = nothing, saturated =
// full), which is colorblind-safe since lightness isn't a color channel. Sign lives only in the color
// family (green/blue vs. yellow/red), which IS the red-green confusion — so each cell also carries a '+'
// or '-' (see the component), and every band below names its own words and numbers.

export interface HeatBand {
    /** 'feedin' (value < 0) or 'delivery' (value >= 0). */
    readonly sign: "feedin" | "delivery"
    /** Lower and upper bound as a fraction of the reference; `toPct` null = "and above". */
    readonly fromPct: number
    readonly toPct: number | null
    /** Sample color from the middle of this band, from the same function the cells use. */
    readonly color: string
    /** Words: what this band means. */
    readonly words: string
    /** Numbers: this band's kW range at the current reference. */
    readonly range: string
}

/** The four bands per sign, with their kW bounds at this reference. Breakpoints: 0.5 / 0.9 / 1.0 / 1.2. */
export function heatBands(ref_kW: number | null): readonly HeatBand[] {
    if (ref_kW == null || !(ref_kW > 0)) {
        return []
    }
    const formatKw = (fraction: number) =>
        Math.round(ref_kW * fraction).toLocaleString("nl-NL")
    const band = (
        sign: "feedin" | "delivery",
        fromPct: number,
        toPct: number | null,
        at: number,
        words: string,
    ): HeatBand => ({
        sign,
        fromPct,
        toPct,
        color:
            heatmapColor(sign === "feedin" ? -ref_kW * at : ref_kW * at, ref_kW)
            ?? "#ffffff",
        words,
        range:
            toPct == null
                ? `vanaf ${formatKw(fromPct)} kW`
                : `${formatKw(fromPct)} – ${formatKw(toPct)} kW`,
    })
    return [
        band("delivery", 1.0, null, 1.25, t("heat.band.deliveryOver")),
        band("delivery", 0.9, 1.0, 0.95, t("heat.band.deliveryJustUnder")),
        band("delivery", 0.5, 0.9, 0.7, t("heat.band.deliveryOverHalf")),
        band("delivery", 0, 0.5, 0.25, t("heat.band.deliveryToHalf")),
        band("feedin", 0, 0.5, 0.25, t("heat.band.feedinToHalf")),
        band("feedin", 0.5, 0.9, 0.7, t("heat.band.feedinOverHalf")),
        band("feedin", 0.9, 1.0, 0.95, t("heat.band.feedinJustUnder")),
        band("feedin", 1.0, null, 1.25, t("heat.band.feedinOver")),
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

/** How a cell carries its text: the sign (colorblind fallback) or the full value. */
export type HeatCellText = "sign" | "value"

// --lux-text-xs is the type scale's floor and the whole scale this canvas gets: ECharts cannot read a
// custom property, so the token is resolved here, and every label in the option below uses it as-is.
// Nothing derives a smaller size from it (the cell labels and axis ticks used to, at xs-3 and xs-2,
// which put chart text at 9-10px); a label that will not fit is hidden by heatCellTextFits, not shrunk.
function chartFont(): number {
    const parsed = parseFloat(cssVar("--lux-text-xs") || "")
    return Number.isFinite(parsed) && parsed > 0 ? parsed : 12
}

/** Compact kW: MW with one decimal once values reach the thousands, otherwise whole kW. */
export function fmtCompact(value: number): string {
    const absolute = Math.abs(value)
    if (absolute >= 1000) {
        return `${(value / 1000).toLocaleString("nl-NL", { maximumFractionDigits: 1 })} MW`
    }
    return `${Math.round(value).toLocaleString("nl-NL")} kW`
}

export interface HeatOptionArgs {
    readonly grid: HeatGrid
    readonly ref: HeatScaleRef
    /** Text in the cells. 'sign' shows only '+'/'-', 'value' shows the compact value. */
    readonly cellText: HeatCellText
    /** Panel width in px; decides whether text still fits in a cell. */
    readonly widthPx: number
}

/** Space reserved on the left for month names; the component uses the same constant. */
const GRID_LEFT = 78

/** How wide one cell becomes at this panel width. */
export function heatCellWidth(widthPx: number): number {
    return Math.max(0, (widthPx - GRID_LEFT - 12) / 24)
}

/**
 * Does the requested text still fit in a cell? One rule shared by the option builder and the component,
 * so the component's text-mode toggle is never a dead control. A sign is one character (>= 14px); a value
 * like "-20.3 MW" needs upward of fifty-three.
 *
 * Both thresholds are measured against --lux-text-xs, which is what chartFont() now returns for cell
 * labels too. They were 13 and 40 while the labels were drawn at xs-3 (9px); scaled by 12/9 that is
 * 17 and 53. The sign keeps the tighter 14 because a "+" is far narrower than the ".3 MW" the value
 * threshold has to clear, and 17 would switch the sign off on panels where it still reads fine.
 */
export function heatCellTextFits(
    widthPx: number,
    cellText: HeatCellText,
): boolean {
    const cellWidth = heatCellWidth(widthPx)
    return cellText === "value" ? cellWidth >= 53 : cellWidth >= 14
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
    const { grid, ref, cellText, widthPx } = args
    const fontSize = chartFont()
    const text = cssVar("--lux-text") || "#1d1d1b"
    const faint = cssVar("--lux-text-faint") || "#6a6862"
    const border = cssVar("--lux-border") || "#cfe1e0"

    const left = GRID_LEFT
    const cellWidth = heatCellWidth(widthPx)
    const showText = heatCellTextFits(widthPx, cellText)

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
                    show: showText,
                    color: heatCellTextIsDark(fill) ? "#1d1d1b" : "#ffffff",
                    fontSize,
                    formatter: () =>
                        cellText === "value"
                            ? `${cell.value_kW < 0 ? "-" : "+"}${fmtCompact(Math.abs(cell.value_kW))}`
                            : cell.value_kW < 0
                              ? "-"
                              : "+",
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
                        kW: Math.round(Math.abs(value)).toLocaleString("nl-NL"),
                    }),
                ]
                if (percent != null) {
                    // Against the 5kW-house scale a percentage can run into the hundreds of thousands and stop being
                    // readable; past 1000% a multiple ("400x") reads better for the same number.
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
