// ECharts option builders from the results data, themed with LUX dataviz tokens (DESIGN.md §8): grid =
// --lux-border, axis labels = --lux-text-faint, series differ in SHAPE (solid vs dashed) not colour alone,
// capacity = a red dashed line with a right-edge label.
//
// ChartPanel consumes a builder's return via `build: () => option` and calls setOption again on re-render, so
// switching a chart's mode just re-runs the builder.
import { cssVar, fmt1f } from "./format.js"
import { t, tf } from "./i18n/labels.js"
import type { LabelKey } from "./i18n/labels.js"
import type {
    CapexMaintenance,
    CapexMaintenanceAsset,
    ConnectionCostPart,
    ConnectionCosts,
    CurrentSituation,
    EnergyCostAmounts,
    EnergyCosts,
    EnergyCostVariant,
    GroupContractDirection,
    GroupContractValues,
    LoadDurationCurve,
    LoadDurationCurveChart,
    LoadDurationCurvePeriod,
    LoadDurationCurvePeriodGrouped,
    TotalCosts,
    TotalCostsOverTime,
    CostRun,
} from "lux-shared"
import type { SankeyFlow, SankeyNode, SankeyNodeId } from "lux-shared"
import type { ProfilesMember, ProfilesSeries, ProfilesSide } from "lux-shared"
import type { PriceCurveStage, PricesWindow } from "lux-shared"
import { EnergyCostVat } from "lux-shared"

// Every user-visible string reads from the string table via t()/tf(), which reads the reactive language state
// on every call, so an NL/EN switch re-renders the charts without a reload.

interface YearBalanceData {
    yearBalance_kW?: number[] | null
    yearBalanceDaily_kW?: number[] | null
    timeParameters?: { timeStep_h?: number | null }
}
export interface SankeyData {
    flows?: readonly SankeyFlow[] | null
    nodes?: readonly SankeyNode[] | null
}
export interface NetLoadData {
    loadDurationCurveCharts?: readonly LoadDurationCurveChart[] | null
    contractedDeliveryCapacity_kW?: number | null
    contractedFeedinCapacity_kW?: number | null
    deliveryCapacityKnown?: boolean
    feedinCapacityKnown?: boolean
    peakDelivery_kW?: number | null
    peakFeedin_kW?: number | null
}
/** One carrier of the CO2 block: its months and its year total in kg, and its share of all carriers. */
export interface Co2Carrier {
    carrier?: string
    monthly_kg?: number[] | null
    total_kg?: number | null
    share_pct?: number | null
}
/** The CO2 block: the carriers, and all carriers together per month and over the year, in kg. */
export interface Co2Data {
    carriers?: Co2Carrier[] | null
    monthly_kg?: number[] | null
    total_kg?: number | null
}
/** ChartCO2's carrier selection: an enum name, or 'Totaal' for all carriers together. */
export type Co2Selection = string
// ---- cost payload shapes ----------------------------------------------------------------------------
/** The three yearly cost totals, plus their sum. */
export interface TotalCostsData {
    energy_eurpyr?: number | null
    connection_eurpyr?: number | null
    capexMaintenance_eurpyr?: number | null
    total_eurpyr?: number | null
}
/** The costs block. An energy hub also carries the connection and total costs with a group contract (GTO). */
export interface CostsData {
    tariffsAvailable?: boolean
    currentSituation?: CurrentSituation
    energy?: EnergyCosts | null
    capexMaintenance?: CapexMaintenance | null
    connection?: ConnectionCosts | null
    total?: TotalCosts | null
    connectionGto?: ConnectionCosts | null
    totalGto?: TotalCosts | null
    totalOverTime?: readonly TotalCostsOverTime[] | null
}

// ---- Type scale and font, read from the design tokens -----------------------------------------------------
// ECharts draws to a canvas and cannot read CSS custom properties, so tokens are resolved here at build time,
// the same way every colour in this file is (cssVar). Chart text is never smaller than --lux-text-xs and
// always follows --lux-font-body, matching the rest of the UI.
function chartFontSize(): number {
    return parseFloat(cssVar("--lux-text-xs")) || 12
}
export function chartTextStyle() {
    return { fontFamily: cssVar("--lux-font-body"), fontSize: chartFontSize() }
}

// Non-colour cue for bar / stacked-bar / pie series, so a colourblind reader isn't relying on legend swatch
// colour alone (line charts already differ by solid vs dashed). ECharts paints this decal over the fill and
// repeats it on the legend symbol, keying the legend, the bar and the ResultsPanel chip together. The angle is
// the discriminator; symbol and ink are ECharts' own defaults.
const DECAL: ReadonlyArray<Record<string, unknown>> = [
    { dashArrayX: [1, 0], dashArrayY: [4, 4], rotation: Math.PI / 4 }, // 0  hatch, 45 degrees
    { dashArrayX: [1, 0], dashArrayY: [4, 4], rotation: -Math.PI / 4 }, // 1  hatch, 135 degrees
    { dashArrayX: [1, 0], dashArrayY: [3, 5], rotation: 0 }, // 2  horizontal bands
    { dashArrayX: [1, 0], dashArrayY: [3, 5], rotation: Math.PI / 2 }, // 3  vertical bands
    {
        dashArrayX: [
            [5, 6],
            [6, 5],
        ],
        dashArrayY: [5, 6],
        rotation: 0,
    }, // 4  offset dots
    {
        dashArrayX: [
            [8, 8],
            [8, 8],
        ],
        dashArrayY: [8, 8],
        rotation: 0,
    }, // 5  checkerboard
]
/** The decal pattern for series/slice index, cycling through the six above. */
function decal(index: number): Record<string, unknown> {
    return DECAL[index % DECAL.length]
}

export function axisBase() {
    const border = cssVar("--lux-border")
    const faint = cssVar("--lux-text-faint")
    return {
        axisLine: { lineStyle: { color: border } },
        axisTick: { show: false },
        axisLabel: { color: faint, fontSize: chartFontSize() },
        splitLine: { lineStyle: { color: border, opacity: 0.6 } },
    }
}

/**
 * THE UNIT DOWN THE SIDE OF THE PICTURE, NOT ABOVE IT (Auke).
 *
 * ECharts hangs an axis name at the END of its axis, which on a y axis is a horizontal word floating over
 * the top tick. Two things are wrong with it there: it is read BEFORE the scale it names, and it shares
 * that line with whatever the panel already puts on top — the reading tools, a legend, the first label.
 *
 * A quarter-turn anti-clockwise and halfway up the axis is how a scale is normally titled: the word runs
 * bottom-to-top beside its own numbers, out of the picture's way, and cannot be mistaken for a heading.
 *
 * IT COSTS HORIZONTAL ROOM, WHICH IT DID NOT COST BEFORE. Hanging over the top of the axis, the name took
 * none; upright it needs a column of its own beside the tick labels. So every grid drawing one widens its
 * margin by Y_NAME_ROOM — `withNameRoom(labelRoom)` — which is the air between the word and the numbers,
 * the one line of rotated text, and a little air again before the edge of the canvas.
 *
 * `nameGap` is the distance from the axis line to the near edge of the word, and ECharts reserves a box of
 * its own BEYOND that for the word to sit in. The three numbers below are that box, measured against the
 * rendered canvas rather than reasoned about: guessing at them is what left the unit floating a finger's
 * width from the numbers it names, through three different wrong answers.
 *
 * The margin a caller passes is therefore the room its TICK LABELS need, which is what these grids were
 * always written with. Getting the two out of step is the one way to make them collide, so they are always
 * written as a pair: `grid.left: withNameRoom(N)` against `yUnit(unit, N)`.
 */
/** Between the upright word and the numbers it names — the only one of the three that is a choice. */
const Y_NAME_AIR = 8
/** What ECharts reserves beyond `nameGap` for the rotated word, and widens a too-narrow margin to fit. */
const Y_NAME_BOX = 26
/** Its own padding inside that: how much further in than `nameGap` the ink actually starts. */
const Y_NAME_PAD = 10
/** The whole band a grid gives up for an upright unit, beyond the room its tick labels need. */
const Y_NAME_ROOM = Y_NAME_AIR - Y_NAME_PAD + Y_NAME_BOX
/** Axis line to `nameGap`, set so the INK lands `Y_NAME_AIR` clear of the labels once the padding is off. */
const nameGapFor = (labelRoom: number): number =>
    labelRoom + Y_NAME_AIR - Y_NAME_PAD
export const withNameRoom = (labelRoom: number): number =>
    labelRoom + Y_NAME_ROOM
const nlInt = (value: number): string =>
    value.toLocaleString("nl-NL", { maximumFractionDigits: 0 })
export function yUnit(name: string, labelRoom: number) {
    return {
        name,
        nameLocation: "middle",
        nameRotate: 90,
        nameGap: nameGapFor(labelRoom),
        nameTextStyle: {
            color: cssVar("--lux-text-faint"),
            fontSize: chartFontSize(),
        },
    }
}
let measureCtx: CanvasRenderingContext2D | null | undefined
function textWidth(text: string): number {
    if (measureCtx === undefined) {
        measureCtx = document.createElement("canvas").getContext("2d")
    }
    if (!measureCtx) {
        return text.length * 7
    } // no 2d context (jsdom, a blocked canvas): estimate
    measureCtx.font = `${chartFontSize()}px ${cssVar("--lux-font-body")}`
    return Math.ceil(measureCtx.measureText(text).width)
}
/** ECharts' own gap between the tick labels of a value axis and its line. */
const AXIS_LABEL_GAP = 8

/**
 * THE UNIT, PULLED UP AGAINST THE NUMBERS IT NAMES (Auke).
 *
 * `yUnit`'s second argument is the room its tick labels COULD need: a static gap has to survive the widest
 * label that axis will ever draw, so it is written for the worst case. On live data most of these axes draw
 * far narrower labels than the worst case, and the unit then stands in the empty half of the margin — a
 * finger's width away from the numbers it belongs to.
 *
 * This measures the labels the option in hand will ACTUALLY draw — the extent of the series still switched
 * on, formatted the way that axis formats it, in the chart's own font — and moves the margin and the name
 * in together. The static reserve stays as the fallback: an option this cannot read (no grid, no series on
 * the axis, a shape it does not recognise) is left exactly where its builder put it.
 *
 * It runs on the finished option in `ChartPanel`, the one place every chart in this app passes through, so
 * no builder knows about it and none has to be kept in step with it.
 *
 * IT ROUNDS UP, ALWAYS: what it measures is the TICK the axis will end on, not the data behind it — see
 * `measuredLabelRoom`. Reserving a little too much leaves a gap; reserving too little puts the word on top
 * of the numbers, so where the two are in doubt this errs outwards.
 *
 * ECharts 6 has its own last word here (`grid.outerBoundsMode`, on by default): where a name would fall off
 * the canvas it slides the whole grid inwards to rescue it. That is left on deliberately — it is the net
 * under this arithmetic, and once the arithmetic is right it has nothing to do.
 *
 * A `containLabel` grid is left alone: there the margin is ECharts' to size.
 */
export function fitYUnits<T>(option: T): T {
    const opt = option as unknown as Record<string, unknown>
    const grid = opt.grid as Record<string, unknown> | undefined
    if (!grid || Array.isArray(grid) || grid.containLabel === true) {
        return option
    }
    const single = !Array.isArray(opt.yAxis)
    const axes = (single ? [opt.yAxis] : opt.yAxis) as Array<
        Record<string, unknown> | undefined
    >
    if (!axes || axes.length === 0) {
        return option
    }

    const nextGrid = { ...grid }
    let moved = false
    const nextAxes = axes.map((axis, index) => {
        // Only ever an axis `yUnit` built: everything else on the screen is drawn where its builder wanted it.
        if (
            !axis
            || axis.type !== "value"
            || !axis.name
            || axis.nameLocation !== "middle"
        ) {
            return axis
        }
        const room = measuredLabelRoom(opt, axis, index)
        if (room == null) {
            return axis
        }
        moved = true
        // ECharts puts a second y axis on the RIGHT, and `nameGap` is measured outwards there too.
        nextGrid[index === 1 && axes.length > 1 ? "right" : "left"] =
            withNameRoom(room)
        return { ...axis, nameGap: nameGapFor(room) }
    })
    if (!moved) {
        return option
    }
    const alongLeft = (legend: Record<string, unknown>) =>
        legend.left === grid.left ? { ...legend, left: nextGrid.left } : legend
    const legend = opt.legend as Record<string, unknown> | Record<string, unknown>[] | undefined
    return {
        ...opt,
        grid: nextGrid,
        yAxis: single ? nextAxes[0] : nextAxes,
        ...(legend == null ? {} : { legend: Array.isArray(legend) ? legend.map(alongLeft) : alongLeft(legend) }),
    } as unknown as T
}

/**
 * The room this axis's widest drawn label needs, or null when the option says nothing to measure.
 *
 * WHAT IS MEASURED IS A TICK, NOT THE DATA. A tick label is a round number — ECharts ends its axis on one —
 * so a measured extent is snapped up to the same kind of number before it is formatted. Formatting the raw
 * data instead measures a string the axis never draws: a peak of 4823.7391 kW prints as "4,823.739" where
 * the axis will put "5,000", and the unit ends up parked a third of the margin from its numbers.
 *
 * Landing on the tick itself is also why nothing is added for luck here. A spare digit of slack was the
 * same mistake in miniature — it bought protection against a rounding that `niceCeil` has already done,
 * and paid for it in exactly the gap this is here to close.
 */
function measuredLabelRoom(
    opt: Record<string, unknown>,
    axis: Record<string, unknown>,
    index: number,
): number | null {
    const extent = axisExtent(opt, axis, index)
    if (!extent) {
        return null
    }
    const custom = (axis.axisLabel as Record<string, unknown> | undefined)
        ?.formatter
    const format =
        typeof custom === "function"
            ? (custom as (value: number) => string)
            : // ECharts' own default for a value axis: the number, grouped with commas.
              (value: number) => value.toLocaleString("en-US")
    const widest = Math.max(
        textWidth(format(extent.min)),
        textWidth(format(extent.max)),
    )
    return widest + AXIS_LABEL_GAP
}

/**
 * What this axis will span: its own `min`/`max` where the builder pinned them, otherwise the series on it.
 *
 * Stacked series are summed per x, because that is the height the axis has to hold — the tallest single
 * series in a stack is not the top of the picture. A series the reader switched off in the legend is left
 * out for the same reason ECharts leaves it out: it is not on the axis any more, and the numbers shrink
 * with it.
 *
 * A `markLine` is NOT part of it, though every capacity line in this file is one. ECharts does not stretch
 * an axis to reach a mark — it clips it — so counting the feed-in limit at −20.000 kW on a panel that draws
 * 0..5.000 would reserve room for a label the axis never prints, which is exactly the too-wide margin this
 * measurement exists to remove.
 */
function axisExtent(
    opt: Record<string, unknown>,
    axis: Record<string, unknown>,
    index: number,
): { min: number; max: number } | null {
    const pinnedMin = typeof axis.min === "number" ? axis.min : null
    const pinnedMax = typeof axis.max === "number" ? axis.max : null
    if (pinnedMin != null && pinnedMax != null) {
        return { min: pinnedMin, max: pinnedMax }
    }
    const extent = drawnYExtent(opt, null, [], index)
    if (!extent) {
        return null
    }
    // A pinned end IS the top tick and is measured as it stands; a measured one is only where the data stops,
    // so it is rounded up the way the axis will round it.
    return {
        min: pinnedMin ?? niceCeil(extent.min),
        max: pinnedMax ?? niceCeil(extent.max),
    }
}

/** Up to the next round number, the way an axis ends: 4823.7 -> 5000, -18200 -> -20000, 0.42 -> 0.5. */
function niceCeil(value: number): number {
    const size = Math.abs(value)
    if (!(size > 0) || !Number.isFinite(size)) {
        return value
    }
    const step = Math.pow(10, Math.floor(Math.log10(size)))
    return Math.sign(value) * Math.ceil(size / step) * step
}

// ---- the y range of what is on screen ---------------------------------------------------------------------------

type XWindow = { min: number; max: number }
export type YRange = { min: number; max: number; interval: number }

/** The x range a builder pinned on its axis, or null when it left the axis to the data. */
export function pinnedXWindow(option: unknown): XWindow | null {
    const opt = option as Record<string, unknown> | null | undefined
    const xAxis = opt?.xAxis
    const axis = (Array.isArray(xAxis) ? xAxis[0] : xAxis) as
        Record<string, unknown> | undefined
    return typeof axis?.min === "number" && typeof axis?.max === "number"
        ? { min: axis.min, max: axis.max }
        : null
}

/** The first index at or past `x`, in points sorted by x. */
function firstIndexFrom(points: unknown[], x: number): number {
    let low = 0
    let high = points.length
    while (low < high) {
        const middle = (low + high) >> 1
        if (Number((points[middle] as unknown[])[0]) < x) {
            low = middle + 1
        } else {
            high = middle
        }
    }
    return low
}

/** The last index at or before `x`, in points sorted by x. */
function lastIndexTo(points: unknown[], x: number): number {
    let low = 0
    let high = points.length
    while (low < high) {
        const middle = (low + high) >> 1
        if (Number((points[middle] as unknown[])[0]) <= x) {
            low = middle + 1
        } else {
            high = middle
        }
    }
    return low - 1
}

/**
 * The lowest and highest point the series on one y-axis draw, between two x values or over all their data.
 *
 * Stacked series are summed per x, positive and negative values each on their own, the way ECharts stacks
 * them. A series switched off in the legend does not count. Inside a window, the point just past each end
 * counts too, because the line runs on to it.
 */
export function drawnYExtent(
    option: unknown,
    window: XWindow | null,
    hidden: readonly string[] = [],
    axisIndex = 0,
): { min: number; max: number } | null {
    const opt = (option ?? {}) as Record<string, unknown>
    const legend = (Array.isArray(opt.legend) ? opt.legend[0] : opt.legend) as
        | Record<string, unknown>
        | undefined
    const off = (legend?.selected ?? {}) as Record<string, boolean>
    const series = (Array.isArray(opt.series) ? opt.series : []) as Array<
        Record<string, unknown>
    >
    const stacks = new Map<string, Map<number, number>>()
    let min = Infinity
    let max = -Infinity
    for (const one of series) {
        if (!one || Number(one.yAxisIndex ?? 0) !== axisIndex) {
            continue
        }
        const name = String(one.name)
        if (off[name] === false || hidden.includes(name)) {
            continue
        }
        const points = one.data
        if (!Array.isArray(points) || points.length === 0) {
            continue
        }
        let from = 0
        let to = points.length - 1
        if (window && Array.isArray(points[0])) {
            from = Math.max(0, firstIndexFrom(points, window.min) - 1)
            to = Math.min(to, lastIndexTo(points, window.max) + 1)
        }
        const stack = typeof one.stack === "string" ? one.stack : null
        for (let i = from; i <= to; i++) {
            const point: unknown = points[i]
            let x = i
            let y: unknown = point
            if (Array.isArray(point)) {
                x = Number(point[0])
                y = point[1]
            } else if (point && typeof point === "object") {
                y = (point as Record<string, unknown>).value
            }
            let value = Number(y)
            if (y == null || !Number.isFinite(value)) {
                continue
            }
            if (stack) {
                const key = `${stack}${value < 0 ? "-" : "+"}`
                let sums = stacks.get(key)
                if (!sums) {
                    sums = new Map()
                    stacks.set(key, sums)
                }
                value += sums.get(x) ?? 0
                sums.set(x, value)
            }
            if (value < min) {
                min = value
            }
            if (value > max) {
                max = value
            }
        }
    }
    return Number.isFinite(min) && Number.isFinite(max) ? { min, max } : null
}

/** Takes the float noise off a product, so 3 * 0.1 is 0.3 and not 0.30000000000000004. */
const roundOff = (value: number): number => Number(value.toPrecision(12))

/**
 * A round y range around what a chart draws, the way ECharts rounds an axis it scales itself. Zero is always
 * on it. About five steps of 1, 2, 3 or 5 times a power of ten, and each end on the first step past the data,
 * so the highest point keeps only a little room above it.
 */
export function niceYRange(extent: {
    min: number
    max: number
}): YRange | null {
    const low = Math.min(0, extent.min)
    const high = Math.max(0, extent.max)
    const rough = (high - low) / 5
    if (!(rough > 0) || !Number.isFinite(rough)) {
        return null
    }
    const power = 10 ** Math.floor(Math.log10(rough))
    const fraction = rough / power
    const step =
        fraction < 1.5
            ? 1
            : fraction < 2.5
              ? 2
              : fraction < 4
                ? 3
                : fraction < 7
                  ? 5
                  : 10
    const interval = roundOff(step * power)
    return {
        min: roundOff(Math.floor(roundOff(low / interval)) * interval),
        max: roundOff(Math.ceil(roundOff(high / interval)) * interval),
        interval,
    }
}
export function tooltipBase() {
    return {
        trigger: "axis",
        backgroundColor: cssVar("--lux-overlay"),
        borderColor: cssVar("--lux-border-strong"),
        textStyle: { color: cssVar("--lux-text"), fontSize: chartFontSize() },
        axisPointer: {
            type: "line",
            lineStyle: { color: cssVar("--lux-border-strong") },
        },
    }
}
/** The 12 short month names from the string table, lower-cased — the compact axis labels. */
const MONTHS = (): string[] => monthsShort().map((month) => month.toLowerCase())
/** The 12 short month names from the string table, as written there (Jan … Dec). */
export function monthsShort(): string[] {
    return Array.from({ length: 12 }, (_, i) =>
        t(`common.month.short.${i + 1}` as LabelKey),
    )
}
/** The 7 short weekday names from the string table (ma … zo), Monday first — see JAN1_DOW. */
export function dowShort(): string[] {
    return Array.from({ length: 7 }, (_, i) =>
        t(`common.dow.short.${i + 1}` as LabelKey),
    )
}
/** The 12 full month names from the string table (Januari … December). */
export function monthsFull(): string[] {
    return Array.from({ length: 12 }, (_, i) =>
        t(`common.month.full.${i + 1}` as LabelKey),
    )
}

// ── HOW PRECISE A YEAR CHART'S X AXIS SHOULD BE ─────────────────────────────────────────────────────────
/**
 * The tick spacings a time axis may use, in hours: quarters, hours, parts of a day, days, weeks, and the
 * ~month the year charts have always used. Each one lands on a round moment — a quarter, a whole hour,
 * midnight, a multiple of a week — so a tick never falls on 6.37 h.
 */
export const AXIS_STEPS_H: readonly number[] = [
    0.25, 0.5, 1, 2, 3, 4, 6, 8, 12, 24, 48, 72, 120, 168, 240, 336, 504, 730,
]
/**
 * About how many ticks a window should carry — two numbers, because the bands' labels are not the same
 * width. "mrt" and "12 mrt" stand this close together happily; "ma 12 mrt 14:15" needs the room of three.
 */
const AXIS_TICKS = 7
const AXIS_TICKS_FINE = 4
const MONTH_LEN_D: readonly number[] = [
    31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31,
]
/** The last minute the flat year has. Past it there is no date to name, and a tick may land exactly on 8760. */
const YEAR_MIN = 365 * 24 * 60

/**
 * An hour of the year as the calendar moment it is, on the same flat non-leap year the rest of this file
 * counts in (dayStamp below, and the engine's own 8760 h run).
 *
 * Minutes first, then days: `hour` arrives as a float off the axis, and taking the remainder of it directly
 * turns 14.999999 into 14:59 instead of 15:00.
 */
function calAt(hour: number): {
    day: number
    month: number
    hour: number
    minute: number
    dow: number
} {
    const min = Math.min(Math.max(0, Math.round(hour * 60)), YEAR_MIN - 1)
    const minOfDay = min % 1440
    const doy = Math.floor(min / 1440)
    let day = doy,
        month = 0
    while (month < 11 && day >= MONTH_LEN_D[month]) {
        day -= MONTH_LEN_D[month]
        month++
    }
    return {
        day: day + 1,
        month,
        hour: Math.floor(minOfDay / 60),
        minute: minOfDay % 60,
        dow: (doy + JAN1_DOW) % 7,
    }
}
const pad2 = (num: number): string => String(num).padStart(2, "0")
// The weekday of 1 January in the calendar the dates on the axes are written in (0 = Monday).
const JAN1_DOW = 2

/**
 * THE X AXIS OF A TIME CHART, AT THE PRECISION THE WINDOW IN FRONT OF THE READER DESERVES.
 *
 * Zoomed out, a year is read in months, and months were all the axis ever said. The label never followed the
 * zoom, so a window a fortnight wide printed the same month name over and over: several ticks, one word, and
 * nothing to say which day was on screen.
 *
 * The SPACING is chosen first, so the window carries about AXIS_TICKS of them; the precision then follows the
 * spacing, because those two cannot be chosen apart. A month name is only a name while the ticks are a month
 * apart — closer than that and it repeats, which is the whole bug — so the axis steps down to the day, and
 * then to the minute, exactly as the spacing crosses those units:
 *
 *   spacing >= a month   "mrt"              (from about four months on screen)
 *   spacing >= a day     "12 mrt"           (about 2.5 days .. four months)
 *   spacing <  a day     "ma 12 mrt 14:15"  (under about 2.5 days)
 *
 * THE WEEKDAY RIDES WITH THE CLOCK, in the finest band only. It is what you want once the window is short
 * enough to be a working day rather than a stretch of the year — and it is also the widest the label may get,
 * so it cannot be spent a band earlier without pushing "12 mrt" off a week-long window that today fits seven.
 *
 * `startHour` is where this chart's x = 0 sits in the year. The year charts count from the year's own start
 * and leave it at 0; a peak week or peak day re-bases its x to zero and passes the window's absolute start,
 * which is the only reason those axes can name a date at all.
 *
 * The month band keeps the ORIGINAL h / 730 reading instead of the tick's true calendar month. Over the full
 * year the two differ once — 730 h is 31 January, not February — and the old arithmetic is the one that
 * prints twelve DIFFERENT month names down the axis, which is the only thing that band is for. Below it,
 * where a label has to identify a real moment, the calendar answers.
 */
export function timeAxis(
    span: number,
    full = 8760,
    startHour = 0,
): { interval: number; formatter: (hour: number) => string } {
    const width = span > 0 && isFinite(span) ? span : full
    const pick = (want: number): number =>
        AXIS_STEPS_H.find((step) => step >= width / want)
        ?? AXIS_STEPS_H[AXIS_STEPS_H.length - 1]
    let interval = pick(AXIS_TICKS)
    if (interval < 24) {
        interval = pick(AXIS_TICKS_FINE)
    } // the long labels get fewer, wider slots
    const months = MONTHS()
    // `Math.min(11, …)` rather than `% 12`: the last tick of a full year sits ON 8760, and a modulo sends it
    // back round to January — the old axis ended "… nov dec jan". A year has one December and stops there.
    if (interval >= 730) {
        // Past the twelfth slot there is no thirteenth month, only the instant the year ends on — and a tick
        // sits exactly there, at 8760. Blank rather than clamped: clamping printed "dec" twice in a row.
        return {
            interval,
            formatter: (hour: number) => {
                const monthIndex = Math.round((hour + startHour) / 730)
                return monthIndex > 11 ? "" : months[monthIndex] || ""
            },
        }
    }
    if (interval >= 24) {
        return {
            interval,
            formatter: (hour: number) => {
                const cal = calAt(hour + startHour)
                return `${cal.day} ${months[cal.month]}`
            },
        }
    }
    const dows = dowShort()
    return {
        interval,
        formatter: (hour: number) => {
            const cal = calAt(hour + startHour)
            return `${dows[cal.dow]} ${cal.day} ${months[cal.month]} ${pad2(cal.hour)}:${pad2(cal.minute)}`
        },
    }
}
/**
 * The ticks a window should carry, as MOMENTS rather than as offsets from its own left edge.
 *
 * ECharts places its own ticks at `min + k * interval`. On a window that begins at 21:00 — which is exactly
 * where the peak-week scan tends to begin — that makes every 24 h tick another 21:00, every 8 h tick read
 * 05:00 / 13:00 / 21:00, and float drift print "10:59". Handing ECharts the list instead (`customValues`)
 * puts the ticks on the round moments the labels claim: midnights at a day's step, whole hours below it.
 */
export function tickValues(
    from: number,
    to: number,
    interval: number,
): number[] {
    const out: number[] = []
    const first = Math.ceil(from / interval - 1e-6) * interval
    for (
        let tick = first;
        tick <= to + 1e-6 && out.length < 400;
        tick += interval
    ) {
        out.push(Math.round(tick * 1e6) / 1e6)
    }
    return out
}

/**
 * A whole x axis over a stretch of the year, labelled and ticked to the window the reader is looking at.
 * `min`/`max` are the axis's own bounds in hours of the year; `range` is the zoom inside them, when there is
 * one — the ticks follow the zoom, the bounds do not (a time bar keeps its full scale under the picture).
 */
export function timeXAxis(
    min: number,
    max: number,
    range?: { min: number; max: number } | null,
) {
    const axisSpec = timeAxis(
        range ? range.max - range.min : max - min,
        max - min,
    )
    const from = range ? Math.max(min, range.min) : min
    const to = range ? Math.min(max, range.max) : max
    const base = axisBase()
    // A pan moves the window without rebuilding the chart, so ticks are kept for one window on either side.
    const span = to - from
    const values = tickValues(from - span, to + span, axisSpec.interval)
    return {
        type: "value",
        min,
        max,
        interval: axisSpec.interval,
        ...base,
        // `hideOverlap`: the finest band's labels are long, and a window that happens to fit five of them side
        // by side must drop one rather than print them over each other.
        axisLabel: {
            ...base.axisLabel,
            formatter: axisSpec.formatter,
            hideOverlap: true,
            customValues: values,
        },
        splitLine: { ...base.splitLine, customValues: values },
    }
}

/** A moment as words, for a tooltip head: the same reading as the finest axis band. */
export function timeStamp(hour: number): string {
    const cal = calAt(hour)
    return `${dowShort()[cal.dow]} ${cal.day} ${MONTHS()[cal.month]} ${pad2(cal.hour)}:${pad2(cal.minute)}`
}
/** A day as words, for a tooltip head over daily averages. */
function dayStamp(hour: number): string {
    const cal = calAt(hour)
    return `${dowShort()[cal.dow]} ${cal.day} ${MONTHS()[cal.month]}`
}

/**
 * The net-load line beside the two fills. It is also the series the tooltip quotes.
 */
function netLineSeries(
    points: ReadonlyArray<readonly [number, number]>,
    width: number,
    z = 3,
) {
    return {
        name: seriesName.net(),
        type: "line",
        showSymbol: false,
        z,
        data: points,
        lineStyle: { width, color: cssVar("--dv-net"), opacity: 0.9 },
    }
}

/**
 * ECharts crashes on a visual map made of two open-ended pieces, and a zero-wide piece makes it swap the
 * colours. A thin band next to zero avoids both.
 */
const ZERO_BAND_KW = 0.001

/**
 * The export fill, the import fill and the net line of a balance chart, all over the same values. The visual
 * maps colour each fill only on its own side of zero.
 */
function balanceSeries(
    points: ReadonlyArray<readonly [number, number]>,
    fillWidth: number,
    netWidth: number,
    netZ = 3,
) {
    const green = cssVar("--dv-batt")
    const red = cssVar("--dv-cap")
    return {
        visualMap: [
            {
                show: false,
                type: "piecewise",
                seriesIndex: 0,
                dimension: 1,
                pieces: [
                    { lt: 0, color: green },
                    { gte: 0, lte: ZERO_BAND_KW, color: "transparent" },
                ],
                outOfRange: { color: "transparent" },
            },
            {
                show: false,
                type: "piecewise",
                seriesIndex: 1,
                dimension: 1,
                pieces: [
                    { gte: -ZERO_BAND_KW, lte: 0, color: "transparent" },
                    { gt: 0, color: red },
                ],
                outOfRange: { color: "transparent" },
            },
        ],
        series: [
            {
                name: seriesName.feedin(),
                type: "line",
                showSymbol: false,
                data: points,
                lineStyle: { width: fillWidth },
                areaStyle: { opacity: 0.55 },
                ...FADE_ON_FOCUS,
            },
            {
                name: seriesName.offtake(),
                type: "line",
                showSymbol: false,
                data: points,
                lineStyle: { width: fillWidth },
                areaStyle: { opacity: 0.5 },
                ...FADE_ON_FOCUS,
            },
            { ...netLineSeries(points, netWidth, netZ), ...FADE_ON_FOCUS },
        ],
    }
}

/**
 * The name every toggleable series carries, in one place.
 *
 * The legend under a chart in the results column is clickable, and a click hides the series it names through
 * ECharts' `legend.selected`, which addresses a series BY NAME. The name is a contract between this file and
 * ResultsPanel: both sides read it from here so they cannot drift apart.
 *
 * The label a legend ROW shows is a separate matter: `gridCurveRows` names the day/night and week/weekend
 * curves 'Overdag' / 'Weekdagen' while the chart calls those series 'overdag' / 'weekdagen'. The row keeps its
 * own wording and addresses the series through `ldc(key)`, so no text moves.
 */
export const seriesName = {
    consumption: (): string => "verbruik",
    production: (): string => "productie",
    feedin: (): string => t("common.feedin"),
    offtake: (): string => t("common.offtake"),
    net: (): string => t("results.prof.carrier.net"),
    /** The contracted-capacity lines of ChartNetbelasting, named exactly as their legend row reads. */
    capDelivery: (known: boolean): string =>
        t("rc.grid.importLimit") + (known ? "" : ` (${t("common.estimated")})`),
    capFeedin: (known: boolean): string =>
        t("rc.grid.exportLimit") + (known ? "" : ` (${t("common.estimated")})`),
    /** One duration curve, by the period the results give it. */
    ldc: (period: LoadDurationCurvePeriod["name"]): string => {
        switch (period) {
            case "TOTAL":
                return t("chart.ldc.year")
            case "SUMMER":
                return t("chart.ldc.summerWeek")
            case "WINTER":
                return t("chart.ldc.winterWeek")
            case "DAYTIME":
                return "overdag"
            case "NIGHTTIME":
                return "'s nachts"
            case "WEEKDAY":
                return "weekdagen"
            case "WEEKEND":
                return "weekenddagen"
        }
    },
    /**
     * One band of a per-connection profile stack, keyed by CONNECTION ID and never by its label: ECharts
     * addresses a series by name, so the name has to be unique, and two connections of the same owner carry the
     * same label by design (a survey company with two meters is one "Demo bedrijf C" twice). The prefix keeps
     * a connection id like "verbruik" from colliding with the aggregate series above.
     */
    member: (id: string): string => `gc:${id}`,
    currentSituation: (): string => t("chart.gto.currentSituation"),
    scenario: (): string => t("chart.gto.scenario"),
} as const

/**
 * The series that carries a chart's REFERENCE lines — the zero rule and the contracted-capacity envelope.
 * It gets its own empty-data series (ECharts still draws a markLine on `data: []`) rather than hanging off the
 * 'teruglevering'/'afname' series, so toggling either of those off in the legend cannot take the reference
 * lines down with it. It is never named in `legend.selected`, so no legend row can switch it off either — a
 * reference line is the frame, not a reading.
 */
function decorSeries(lines: Array<Record<string, unknown>>) {
    return {
        name: "__decor",
        type: "line",
        data: [] as number[][],
        silent: true,
        markLine: {
            symbol: "none",
            silent: true,
            data: lines,
            label: { show: false },
        },
    }
}

/** The hovered value, taken from the net line; the clamped halves read 0 on the wrong side of the axis. */
function netAt(
    params: Array<{ seriesName?: string; value: [number, number] }>,
    netName: string,
): number {
    const net = params.find((point) => point.seriesName === netName)
    if (net) {
        return net.value[1]
    }
    return params.reduce(
        (acc, point) =>
            Math.abs(point.value[1]) > Math.abs(acc) ? point.value[1] : acc,
        0,
    )
}

const AXIS_LABEL_ROOM = 26

// Hovering a chart shows its values but highlights nothing, so the colours stay still under the pointer.
export const HOVER_READS_ONLY = {
    axisPointer: { triggerEmphasis: false },
} as const
// Only a legend row highlights a series. The other series then fade back.
export const FADE_ON_FOCUS = {
    silent: true,
    emphasis: { focus: "series" },
    blur: { areaStyle: { opacity: 0.12 }, lineStyle: { opacity: 0.12 } },
} as const

export const TIME_BAR_HEIGHT = 24
/** The time bar under a year view. `edges` line its handles up with the plot area of the chart above it. */
export function timeBarOption(
    hours: number,
    shadow: readonly number[],
    shadowStep_h: number,
    edges: { left: number; right: number },
    realtime: boolean,
) {
    const accent = cssVar("--lux-accent-fill")
    return {
        animation: false,
        grid: { left: edges.left, right: edges.right, top: 0, bottom: 0 },
        xAxis: { type: "value", min: 0, max: hours, show: false },
        yAxis: { type: "value", show: false },
        series: [
            {
                type: "line",
                silent: true,
                showSymbol: false,
                lineStyle: { opacity: 0 },
                data: shadow.map(
                    (value, i) => [i * shadowStep_h, value] as [number, number],
                ),
            },
        ],
        dataZoom: [
            {
                type: "slider",
                xAxisIndex: 0,
                filterMode: "none",
                realtime,
                left: edges.left,
                right: edges.right,
                top: 4,
                height: TIME_BAR_HEIGHT,
                borderColor: cssVar("--lux-border"),
                backgroundColor: "transparent",
                fillerColor: accent + "22",
                dataBackground: {
                    lineStyle: { color: cssVar("--lux-border"), width: 0.5 },
                    areaStyle: { color: cssVar("--lux-surface-2") },
                },
                handleStyle: {
                    color: cssVar("--lux-surface-2"),
                    borderColor: cssVar("--lux-border-strong"),
                },
                showDetail: false,
            },
        ],
    }
}

// Net electricity balance over the year. Green below 0 = teruglevering, red above 0 = afname (also stated in
// axis + tooltip so it is not colour-only). `daily` draws the engine's daily averages instead of every time step.
// `range` is the stretch of the year on screen, set by the time bar under the chart.
export function yearBalanceOption(
    data: YearBalanceData,
    caps?: NetLoadData,
    range?: { min: number; max: number } | null,
    daily = false,
) {
    const resolution = daily
        ? HOURS_PER_DAY
        : data.timeParameters?.timeStep_h || 0.25
    const source =
        (daily ? data.yearBalanceDaily_kW : data.yearBalance_kW) || []
    const points = source.map(
        (value, i) => [i * resolution, value] as [number, number],
    )
    // Over a whole year the net line is a dense band. Drawn under the fills, it lets their colours show.
    const balanceParts = balanceSeries(points, 0.6, 1, 1)
    const netName = seriesName.net()
    const red = cssVar("--dv-cap") // #cc3311
    // Contracted-capacity envelope (same source/style as ChartNetbelasting): +offtake / -feedin, dashed =
    // estimated. Meaning via SHAPE (dashed line) + label, not colour alone.
    const capsSafe = caps || {}
    const delivery = capsSafe.contractedDeliveryCapacity_kW,
        feedin = capsSafe.contractedFeedinCapacity_kW
    const deliveryKnown = capsSafe.deliveryCapacityKnown ?? false,
        feedinKnown = capsSafe.feedinCapacityKnown ?? false
    const capData: Array<Record<string, unknown>> = []
    if (delivery != null && isFinite(delivery) && delivery > 0) {
        capData.push({
            yAxis: delivery,
            lineStyle: {
                color: red,
                type: deliveryKnown ? "solid" : "dashed",
                width: deliveryKnown ? 1.2 : 1,
            },
            label: {
                formatter: tf(
                    deliveryKnown
                        ? "chart.cap.delivery"
                        : "chart.cap.deliveryEst",
                    { kW: Math.round(delivery) },
                ),
                color: red,
                position: "insideStartTop",
                fontSize: chartFontSize(),
            },
        })
    }
    if (feedin != null && isFinite(feedin) && feedin > 0) {
        capData.push({
            yAxis: -feedin,
            lineStyle: {
                color: red,
                type: feedinKnown ? "solid" : "dashed",
                width: feedinKnown ? 1.2 : 1,
            },
            label: {
                formatter: tf(
                    feedinKnown ? "chart.cap.feedin" : "chart.cap.feedinEst",
                    { kW: Math.round(feedin) },
                ),
                color: red,
                position: "insideStartBottom",
                fontSize: chartFontSize(),
            },
        })
    }
    // The zero rule rides with the capacity envelope on the decoration series, so neither half can take it down.
    const zeroLine = {
        yAxis: 0,
        lineStyle: { color: cssVar("--lux-border-strong"), width: 1 },
    }
    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: {
            left: withNameRoom(60),
            right: 16,
            top: 12,
            bottom: AXIS_LABEL_ROOM,
        },
        ...HOVER_READS_ONLY,
        tooltip: {
            ...tooltipBase(),
            valueFormatter: (value: number) => `${Math.round(value)} kW`,
            formatter: (
                params: Array<{ seriesName?: string; value: [number, number] }>,
            ) => {
                const hour = params[0].value[0]
                const kW = netAt(params, netName)
                const direction = t(kW < 0 ? "common.feedin" : "common.offtake")
                return tf("chart.balans.tooltip", {
                    when: daily
                        ? `${dayStamp(hour)} (${t("chart.dailyAverage")})`
                        : timeStamp(hour),
                    kW: Math.round(kW),
                    dir: direction,
                })
            },
        },
        xAxis: timeXAxis(range?.min ?? 0, range?.max ?? 8760, range),
        yAxis: { type: "value", ...yUnit("kW", 60), ...axisBase() },
        // Meaning is carried by position (above/below zero) + tooltip text + caption, not colour alone
        // (DESIGN.md §0.3).
        visualMap: balanceParts.visualMap,
        series: [...balanceParts.series, decorSeries([zeroLine, ...capData])],
    }
}

// ChartSankey — the energy flow diagram. The service decides which flows and bars are drawn. Here a bar gets
// its name, from the string table, and its colour.
export const SANKEY_NODE: Readonly<
    Record<SankeyNodeId["name"], { labelKey: LabelKey; colorVar: string }>
> = {
    OWN_GENERATION: {
        labelKey: "chart.sankey.ownGeneration",
        colorVar: "--dv-pv",
    },
    CONSUMPTION: {
        labelKey: "chart.sankey.consumption",
        colorVar: "--dv-base",
    },
    IMPORT_ELECTRICITY: {
        labelKey: "chart.sankey.importElectricity",
        colorVar: "--dv-cat-2",
    },
    IMPORT_METHANE: {
        labelKey: "chart.sankey.importGas",
        colorVar: "--dv-cat-4",
    },
    IMPORT_PETROLEUM_FUEL: {
        labelKey: "chart.sankey.importFuel",
        colorVar: "--dv-cat-7",
    },
    IMPORT_HEAT: {
        labelKey: "chart.sankey.importHeatNet",
        colorVar: "--dv-cap",
    },
    IMPORT_HYDROGEN: {
        labelKey: "chart.sankey.importHydrogen",
        colorVar: "--dv-cat-3",
    },
    EXPORT_ELECTRICITY: {
        labelKey: "chart.sankey.exportElectricity",
        colorVar: "--dv-cat-1",
    },
    EXPORT_HYDROGEN: {
        labelKey: "chart.sankey.exportHydrogen",
        colorVar: "--dv-cat-3",
    },
}
const sankeyName = (id: SankeyNodeId): string =>
    t(SANKEY_NODE[id.name].labelKey)

export function sankeyOption(sankey: SankeyData | undefined | null) {
    const flows = sankey?.flows ?? []
    const links = flows.map((flow) => ({
        source: sankeyName(flow.source),
        target: sankeyName(flow.target),
        value: flow.value_MWh,
    }))
    const used = new Set<SankeyNodeId>()
    for (const flow of flows) {
        used.add(flow.source)
        used.add(flow.target)
    }
    // A sink's name sits inside the picture. ECharts labels every node on its right by default, which would put
    // the last column's text off the diagram against the panel edge, where it wraps or clips in a rail this
    // narrow. Nodes that are only ever a target are labelled on their left instead, so both columns read inward.
    const isSink = (id: SankeyNodeId): boolean =>
        flows.every((flow) => flow.source !== id)
    const data = [...used].map((id) => ({
        name: sankeyName(id),
        itemStyle: { color: cssVar(SANKEY_NODE[id.name].colorVar) },
        ...(isSink(id) ? { label: { position: "left" as const } } : {}),
    }))
    return {
        animation: false,
        textStyle: chartTextStyle(),
        tooltip: {
            trigger: "item",
            backgroundColor: cssVar("--lux-overlay"),
            borderColor: cssVar("--lux-border-strong"),
            textStyle: {
                color: cssVar("--lux-text"),
                fontSize: chartFontSize(),
            },
            formatter: (point: {
                dataType?: string
                name?: string
                value?: number
                data?: { source?: string; target?: string }
            }) =>
                point.dataType === "edge"
                    ? `${point.data?.source} → ${point.data?.target}<br/>${Math.round(point.value ?? 0).toLocaleString("nl-NL")} MWh`
                    : `${point.name}`,
        },
        series: [
            {
                type: "sankey",
                left: 8,
                right: 8,
                top: 12,
                bottom: 12,
                nodeWidth: 14,
                nodeGap: 12,
                draggable: false,
                emphasis: { focus: "adjacency" },
                label: {
                    color: cssVar("--lux-text"),
                    fontSize: chartFontSize(),
                },
                lineStyle: { color: "source", opacity: 0.4, curveness: 0.5 },
                data,
                links,
            },
        ],
    }
}

// ChartNetbelasting — net-load duration curves: the electricity balance sorted from peak delivery (+kW, left)
// down to peak feed-in (-kW, right). The menu's period picks one of the four served charts (year /
// summer+winter / day+night / weekday+weekend), and each chart brings the curves it shows. The server
// sends each curve sorted and thinned, with the hour of every point.
// Contracted-capacity envelope: +delivery / -feed-in reference lines, dashed+faint when the
// capacity is estimated rather than contracted.
function durationSeries(
    name: string,
    curve: LoadDurationCurve | null | undefined,
    color: string,
    dashed = false,
) {
    const values = curve?.kW || []
    const time_h = curve?.time_h || []
    return {
        name,
        type: "line",
        showSymbol: false,
        sampling: "lttb",
        data: values.map((y, i) => [time_h[i] ?? 0, y]),
        lineStyle: { width: 1.6, color, type: dashed ? "dashed" : "solid" },
    }
}

/** The menu's period ids, as the results name the same grouped periods. */
const SERVED_PERIOD_GROUPED: Readonly<
    Record<string, LoadDurationCurvePeriodGrouped["name"]>
> = {
    jaar: "YEAR",
    seizoen: "SEASON",
    dagnacht: "DAY_NIGHT",
    weekweekend: "WEEK_WEEKEND",
}

/** The colour of each duration curve. In a pair the first curve is blue and the second green. */
export const LDC_COLOR: Readonly<
    Record<LoadDurationCurvePeriod["name"], string>
> = {
    TOTAL: "--dv-net",
    SUMMER: "--dv-cat-2",
    WINTER: "--dv-cat-1",
    DAYTIME: "--dv-cat-2",
    NIGHTTIME: "--dv-cat-1",
    WEEKDAY: "--dv-cat-2",
    WEEKEND: "--dv-cat-1",
}

/** The served chart the menu's choice stands for: its curves and its figures. Any other choice reads as the year. */
export function loadDurationCurveChartOf(
    netLoad: NetLoadData | null | undefined,
    period: string | null | undefined,
): LoadDurationCurveChart | undefined {
    const name = SERVED_PERIOD_GROUPED[period ?? ""] ?? "YEAR"
    return (netLoad?.loadDurationCurveCharts || []).find(
        (served) => served.periodGrouped.name === name,
    )
}

export function netLoadOption(
    nl: NetLoadData | undefined | null,
    period: string | null = "jaar",
    hidden: readonly string[] = [],
) {
    const netLoad = nl || {}
    const served = loadDurationCurveChartOf(nl, period)
    const cap = cssVar("--dv-cap")

    // The results give the curves of the chart in the order they are drawn.
    const series = (served?.curves ?? []).map((curve) =>
        durationSeries(
            seriesName.ldc(curve.period.name),
            curve,
            cssVar(LDC_COLOR[curve.period.name]),
        ),
    )

    // Contracted-capacity envelope, one flat line each (only when a finite capacity exists).
    const delivery = netLoad.contractedDeliveryCapacity_kW
    const feedin = netLoad.contractedFeedinCapacity_kW
    const deliveryKnown = netLoad.deliveryCapacityKnown ?? false
    const feedinKnown = netLoad.feedinCapacityKnown ?? false
    // Each limit is its own series (empty data, markLine only) rather than a markLine riding on the first curve:
    // hanging it on curve 0 would switch the limit off along with that curve, and a limit with no series has no
    // name for a legend row to address.
    //
    // A limit is left out at build time rather than deselected through `legend.selected`: ECharts does not apply
    // `legend.selected` to a markLine whose series carries no data, so that route silently keeps drawing the
    // dashed line and its label. Filtering `hidden` here is why this builder takes that argument at all.
    const capSeries: Array<Record<string, unknown>> = []
    const capOn = (name: string): boolean => !hidden.includes(name)
    if (
        delivery != null
        && isFinite(delivery)
        && delivery > 0
        && capOn(seriesName.capDelivery(deliveryKnown))
    ) {
        capSeries.push({
            ...decorSeries([
                {
                    yAxis: delivery,
                    lineStyle: {
                        color: cap,
                        type: deliveryKnown ? "solid" : "dashed",
                        width: deliveryKnown ? 1.5 : 1,
                    },
                    label: {
                        formatter: tf(
                            deliveryKnown
                                ? "chart.ldc.capDelivery"
                                : "chart.ldc.capDeliveryEst",
                            { kW: Math.round(delivery) },
                        ),
                        color: cap,
                        position: "insideEndTop",
                        fontSize: chartFontSize(),
                    },
                },
            ]),
            name: seriesName.capDelivery(deliveryKnown),
        })
    }
    if (
        feedin != null
        && isFinite(feedin)
        && feedin > 0
        && capOn(seriesName.capFeedin(feedinKnown))
    ) {
        capSeries.push({
            ...decorSeries([
                {
                    yAxis: -feedin,
                    lineStyle: {
                        color: cap,
                        type: feedinKnown ? "solid" : "dashed",
                        width: feedinKnown ? 1.5 : 1,
                    },
                    label: {
                        formatter: tf(
                            feedinKnown
                                ? "chart.ldc.capFeedin"
                                : "chart.ldc.capFeedinEst",
                            { kW: Math.round(feedin) },
                        ),
                        color: cap,
                        position: "insideEndBottom",
                        fontSize: chartFontSize(),
                    },
                },
            ]),
            name: seriesName.capFeedin(feedinKnown),
        })
    }

    // The axis ends where the longest curve ends, on a whole hour: 8760 h for a whole year.
    const durationMax = served?.axisEnd_h ?? 0
    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: { left: withNameRoom(64), right: 16, top: 16, bottom: 30 },
        // The chart's OWN legend names the curves only. The two limits are real series now, so without this they
        // would appear here too; they are switched from the legend UNDER the chart instead, which is where every
        // other row of this card lives.
        legend:
            series.length < 2
                ? { show: false }
                : {
                      top: 0,
                      data: series.map((curve) => curve.name),
                      textStyle: {
                          color: cssVar("--lux-text-faint"),
                          fontSize: chartFontSize(),
                      },
                  },
        tooltip: {
            ...tooltipBase(),
            formatter: (
                params: Array<{ seriesName: string; value: [number, number] }>,
            ) =>
                params
                    .map(
                        (point) =>
                            `${point.seriesName}: ${Math.round(point.value[1])} kW`,
                    )
                    .join("<br/>")
                + `<br/><span style="opacity:.6">${tf("chart.ldc.tooltipDuration", { hours: uur(params[0].value[0]) })}</span>`,
        },
        xAxis: {
            type: "value",
            min: 0,
            max: durationMax > 0 ? durationMax : undefined,
            name: t("chart.ldc.axisDuration"),
            nameLocation: "middle",
            nameGap: 22,
            nameTextStyle: {
                color: cssVar("--lux-text-faint"),
                fontSize: chartFontSize(),
            },
            ...axisBase(),
            axisTick: { show: false, customValues: durationTicks(durationMax) },
            axisLabel: {
                color: cssVar("--lux-text-faint"),
                fontSize: chartFontSize(),
                formatter: (value: number) => uur(value),
                customValues: durationTicks(durationMax),
            },
        },
        yAxis: { type: "value", ...yUnit("kW", 64), ...axisBase() },
        series: [...series, ...capSeries],
    }
}

// Round hours along the duration axis, and its end itself: 0, 2.000, 4.000, 6.000, 8.760.
function durationTicks(max: number): number[] {
    if (!(max > 0)) {
        return [0]
    }
    const rough = max / 5
    const power = 10 ** Math.floor(Math.log10(rough))
    const step =
        [1, 2, 2.5, 5, 10].map((n) => n * power).find((s) => s >= rough)
        ?? 10 * power
    const ticks: number[] = []
    for (let hour = 0; hour <= max - step / 2; hour += step) {
        ticks.push(hour)
    }
    return [...ticks, max]
}

// Whole hours, for the duration axis and its tooltip: "6.300 u".
function uur(hour: number): string {
    return `${nlInt(Math.round(hour))} ${t("chart.ldc.hourSuffix")}`
}

// ---- ChartCO2 (L5.2) --------------------------------------------------------------------------------------------

// The carrier display names, one string-table key per enum value.
export const EC_NAME: Readonly<Record<string, LabelKey>> = {
    ELECTRICITY: "carrier.electricity",
    HEAT: "carrier.heat",
    METHANE: "carrier.gas",
    PETROLEUM_FUEL: "carrier.fuel",
    HYDROGEN: "carrier.hydrogen",
    IRON_POWDER: "carrier.ironPowder",
}
/** The carrier name in the active language; an unknown carrier keeps its raw enum name. */
export function ecName(carrier: string): string {
    const key = EC_NAME[carrier]
    return key ? t(key) : carrier
}

// Carrier colours: the same token assignment as the sankey import nodes, for consistency within the panel.
// IRON_POWDER has no sankey counterpart, so it gets its own token.
const CO2_CARRIER_COLOR: Readonly<Record<string, string>> = {
    ELECTRICITY: "--dv-cat-2",
    METHANE: "--dv-cat-4",
    PETROLEUM_FUEL: "--dv-cat-7",
    HEAT: "--dv-cap",
    HYDROGEN: "--dv-cat-3",
    IRON_POWDER: "--dv-cat-6",
}
/** A carrier's token, shared by its bars, its pie slice and its legend swatch. */
export function co2CarrierColorVar(carrier: string): string {
    return CO2_CARRIER_COLOR[carrier] ?? "--dv-base"
}

/** The served numbers of the selection: one carrier, or the whole block for 'Totaal'. */
function co2Selected(
    co2: Co2Data | undefined | null,
    selected: Co2Selection,
): Co2Carrier | Co2Data | undefined | null {
    return selected === "Totaal"
        ? co2
        : co2?.carriers?.find((carrier) => carrier.carrier === selected)
}

/** Year total (kg) of the selection, as served — the KPI input. */
export function co2TotalKg(
    co2: Co2Data | undefined | null,
    selected: Co2Selection,
): number | null | undefined {
    return co2Selected(co2, selected)?.total_kg
}

/** The CO2 block is served in kg; the chart shows ton. */
export function kgToTon(kilograms: number | null | undefined): number {
    return (kilograms ?? 0) / 1000
}

// Monthly CO2 emissions in tonnes, drawn like the Profielen panels: the axis picks its own round ticks, the unit
// runs up its side, and the tooltip opens with the month's total. 'Totaal' stacks one series per carrier, so the
// carrier mix shows month by month; a single carrier is one series in its own colour.
export function co2MonthlyOption(
    co2: Co2Data | undefined | null,
    selected: Co2Selection,
) {
    const stacked = selected === "Totaal"
    const carriers = (co2?.carriers || []).filter(
        (carrier) => stacked || carrier.carrier === selected,
    )
    const monthTotals = co2Selected(co2, selected)?.monthly_kg
    const months = MONTHS()
    const tonText = (value: number) =>
        value.toLocaleString("nl-NL", { maximumFractionDigits: 2 })
    const base = axisBase()
    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: { left: withNameRoom(56), right: 16, top: 12, bottom: 26 },
        legend: { show: false },
        tooltip: {
            ...tooltipBase(),
            formatter: (
                params: Array<{
                    seriesName: string
                    value: number
                    dataIndex: number
                }>,
            ) => {
                const rows = params.map((point) => ({
                    label: point.seriesName,
                    value: Number(point.value) || 0,
                }))
                const month = params[0]?.dataIndex ?? 0
                const head = `${months[month]} - <b>${tonText(kgToTon(monthTotals?.[month]))} ton</b>`
                const shown = rows
                    .filter((row) => row.value >= 0.005)
                    .sort((a, b) => b.value - a.value)
                return [
                    head,
                    ...shown.map(
                        (row) => `${row.label}: ${tonText(row.value)} ton`,
                    ),
                ].join("<br/>")
            },
        },
        // Every month named, as on the Profielen year axis; a narrow card drops overlapping names instead.
        xAxis: {
            type: "category",
            data: months,
            ...base,
            splitLine: { show: false },
            axisLabel: { ...base.axisLabel, interval: 0, hideOverlap: true },
        },
        yAxis: { type: "value", ...yUnit("ton", 56), ...base },
        series: carriers.map((carrier, index) => {
            const color = cssVar(co2CarrierColorVar(carrier.carrier ?? ""))
            return {
                name: ecName(carrier.carrier ?? "?"),
                type: "bar",
                stack: "co2",
                data: Array.from({ length: 12 }, (_, month) =>
                    kgToTon(carrier.monthly_kg?.[month]),
                ),
                itemStyle: stacked ? { color, decal: decal(index) } : { color },
                barMaxWidth: 26,
                emphasis: { focus: "series" },
            }
        }),
    }
}

// Total distribution per carrier: each carrier's year total in tonnes with its display name. Only shown for
// the 'Totaal' selection.
export function co2PieOption(co2: Co2Data | undefined | null) {
    const carriers = co2?.carriers || []
    const data = carriers.map((carrier, i) => ({
        name: ecName(carrier.carrier ?? "?"),
        value: kgToTon(carrier.total_kg),
        share_pct: carrier.share_pct,
        itemStyle: {
            color: cssVar(co2CarrierColorVar(carrier.carrier ?? "")),
            decal: decal(i),
        },
    }))
    // The served share of all carriers, so a slice says the same as its legend row.
    const shareText = (point: { data?: { share_pct?: number | null } }) => {
        const share = point.data?.share_pct
        return share == null
            ? ""
            : `${share.toLocaleString("nl-NL", { maximumFractionDigits: 1 })}%`
    }
    return {
        animation: false,
        textStyle: chartTextStyle(),
        tooltip: {
            trigger: "item",
            backgroundColor: cssVar("--lux-overlay"),
            borderColor: cssVar("--lux-border-strong"),
            textStyle: {
                color: cssVar("--lux-text"),
                fontSize: chartFontSize(),
            },
            formatter: (point: {
                name?: string
                value?: number
                data?: { share_pct?: number | null }
            }) => {
                const share = shareText(point)
                return `${point.name}: ${(point.value ?? 0).toLocaleString("nl-NL", { maximumFractionDigits: 1 })} ton${share ? ` (${share})` : ""}`
            },
        },
        series: [
            {
                type: "pie",
                radius: ["38%", "72%"],
                center: ["50%", "52%"],
                label: {
                    color: cssVar("--lux-text"),
                    fontSize: chartFontSize(),
                    formatter: (point: {
                        name?: string
                        data?: { share_pct?: number | null }
                    }) => `${point.name} ${shareText(point)}`,
                },
                labelLine: {
                    lineStyle: { color: cssVar("--lux-border-strong") },
                },
                itemStyle: {
                    borderColor: cssVar("--lux-surface"),
                    borderWidth: 1.5,
                },
                data,
            },
        ],
    }
}

// ---- L5.3: de 4 kosten-charts ----------------------------------------------------------------------------------

// The asset display names, one string-table key per enum value.
export const ASSET_NAME: Readonly<Record<string, LabelKey>> = {
    STORAGE_ELECTRIC: "asset.storageElectric",
    PHOTOVOLTAIC: "asset.photovoltaic",
    HEAT_PUMP_AIR: "asset.heatPumpAir",
    PHOTOTHERMAL: "asset.photothermal",
    WINDMILL: "asset.windmill",
    ELECTROLYSER: "asset.electrolyser",
    HYDROGEN_STORAGE: "asset.hydrogenStorage",
    FUEL_CELL: "asset.fuelCell",
    DIESEL_GENERATOR: "asset.dieselGenerator",
    METHANE_GENERATOR: "asset.methaneGenerator",
    GAS_BURNER: "asset.gasBurner",
    ELECTRIC_VEHICLE: "asset.electricVehicle",
    ELECTRIC_VAN: "asset.electricVan",
    ELECTRIC_TRUCK: "asset.electricTruck",
    HYDROGEN_TRUCK: "asset.hydrogenTruck",
    STORAGE_HEAT: "asset.storageHeat",
    HYDROGEN_VEHICLE: "asset.hydrogenVehicle",
    HYDROGEN_VAN: "asset.hydrogenVan",
    PETROLEUM_FUEL_VEHICLE: "asset.petroleumFuelVehicle",
    PETROLEUM_FUEL_VAN: "asset.petroleumFuelVan",
    PETROLEUM_FUEL_TRUCK: "asset.petroleumFuelTruck",
    STORAGE_GAS: "asset.storageGas",
    HYDROGEN_BURNER: "asset.hydrogenBurner",
    HEAT_DELIVERY_SET: "asset.heatDeliverySet",
    HEAT_PUMP_GROUND: "asset.heatPumpGround",
    HEAT_PUMP_WATER: "asset.heatPumpWater",
    METHANE_CHP: "asset.methaneChp",
    AIR_CONDITIONER: "asset.airConditioner",
}
/** The asset name in the active language; an unknown asset keeps its raw enum name. */
export function assetName(asset: string): string {
    const key = ASSET_NAME[asset]
    return key ? t(key) : asset
}

/** The energy costs with or without VAT, as the chosen view says. The chart opens without. */
export function energyCostVariant(
    costs: EnergyCosts | undefined | null,
    view: string | null,
): EnergyCostVariant | undefined {
    return costs?.variant(
        view === "inclVat"
            ? EnergyCostVat.INCLUDING_VAT
            : EnergyCostVat.EXCLUDING_VAT,
    )
}

export function capexMaintenanceVariant(
    capexMaintenance: CapexMaintenance | undefined | null,
    view: string | null,
): CapexMaintenance | undefined {
    return capexMaintenance?.variant(
        view === "inclVat"
            ? EnergyCostVat.INCLUDING_VAT
            : EnergyCostVat.EXCLUDING_VAT,
    )
}

export function connectionCostsVariant(
    connection: ConnectionCosts | undefined | null,
    view: string | null,
): ConnectionCosts | undefined {
    return connection?.variant(
        view === "inclVat"
            ? EnergyCostVat.INCLUDING_VAT
            : EnergyCostVat.EXCLUDING_VAT,
    )
}

export function totalCostsVariant(
    total: TotalCosts | undefined | null,
    view: string | null,
): TotalCosts | undefined {
    return total?.variant(
        view === "inclVat"
            ? EnergyCostVat.INCLUDING_VAT
            : EnergyCostVat.EXCLUDING_VAT,
    )
}

export function totalCostsOverTimeVariants(
    runs: readonly TotalCostsOverTime[] | undefined | null,
    view: string | null,
): TotalCostsOverTime[] {
    const vat =
        view === "inclVat"
            ? EnergyCostVat.INCLUDING_VAT
            : EnergyCostVat.EXCLUDING_VAT
    return (runs ?? []).map((run) => run.variant(vat))
}

/** The served amounts of the selection: one carrier, or all carriers together for 'Totaal'. */
export function energyCostAmounts(
    variant: EnergyCostVariant | undefined,
    selected: string,
): EnergyCostAmounts | undefined {
    return selected === "Totaal"
        ? variant?.allCarriers
        : variant?.carriers.find((carrier) => carrier.carrier === selected)
              ?.amounts
}

// Monthly energy costs: import costs up and export revenue down, in one bar per month, and the net costs as
// a line, all on one axis in euro. Colours: import --dv-cat-1, export --dv-cat-4, net --dv-net
// (flips with the theme). The legend is the panel's own, under the chart.
export function energyCostsOption(amounts: EnergyCostAmounts | undefined) {
    const round2 = (value: number) => Math.round(value * 100) / 100
    const bar = (name: string, values: readonly number[], token: string) => ({
        name,
        type: "bar",
        stack: "energyCosts",
        data: values.map(round2),
        itemStyle: { color: cssVar(token) },
        barMaxWidth: 16,
        emphasis: { focus: "series" },
    })
    const netColor = cssVar("--dv-net")
    const base = axisBase()
    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: { left: withNameRoom(64), right: 16, top: 12, bottom: 26 },
        legend: { show: false },
        tooltip: {
            ...tooltipBase(),
            // `|| 0`: a negative zero would read as "-0".
            valueFormatter: (value: number) => `€ ${nlInt(value || 0)}`,
        },
        xAxis: {
            type: "category",
            data: MONTHS(),
            ...base,
            splitLine: { show: false },
        },
        yAxis: { type: "value", ...yUnit("€", 64), ...base },
        series: [
            bar(
                t("results.costs.importCosts"),
                amounts?.monthlyImportCosts_eur ?? [],
                "--dv-cat-1",
            ),
            bar(
                t("results.costs.exportRevenue"),
                (amounts?.monthlyExportRevenue_eur ?? []).map((value) => (value === 0 ? 0 : -value)),
                "--dv-cat-4",
            ),
            {
                name: t("chart.series.netEnergyCosts"),
                type: "line",
                data: (amounts?.monthlyNetCosts_eur ?? []).map(round2),
                showSymbol: true,
                symbolSize: 5,
                lineStyle: { width: 2, color: netColor },
                itemStyle: { color: netColor },
            },
        ],
    }
}

/**
 * The costs of the assets year by year: the investment at the start and the costs of each year after it
 * (bars), and all of it added up (line).
 */
export function capexMaintenanceOption(cumulativeCosts_eur: readonly number[]) {
    const lastYear = Math.max(0, cumulativeCosts_eur.length - 1)
    const totalAt = lastYear + 1
    const yearTicks = Array.from({ length: lastYear + 1 }, (_, year) => year)
    const positions = Array.from({ length: totalAt + 1 }, (_, x) => x)
    const barShare = 0.7
    const edgeRoom = (1 - barShare) / 2
    const cumulative = (year: number) => Math.round(cumulativeCosts_eur[year] ?? 0)
    const step = (year: number) => cumulative(year) - cumulative(year - 1)
    const investment = cumulative(0)
    const total = cumulative(lastYear)
    const faint = cssVar("--lux-text-faint")
    const fontSize = chartFontSize()
    const whole = (value: number) =>
        value.toLocaleString("nl-NL", { maximumFractionDigits: 0 })
    const investmentName = t("results.capex.investment")
    const maintenanceName = t("results.capex.maintenancePerYear")
    const totalName = t("chart.capex.totalOverLifetime")
    const at = (value: (x: number) => number | null) =>
        positions.map((x) => [x, value(x) ?? "-"])
    const segment = (name: string, token: string, value: (x: number) => number | null) => ({
        name,
        type: "bar",
        stack: "waterfall",
        data: at(value),
        itemStyle: { color: cssVar(token) },
        barWidth: `${barShare * 100}%`,
        emphasis: { focus: "series" },
    })
    const series: Record<string, unknown>[] = [
        {
            name: "base",
            type: "bar",
            stack: "waterfall",
            data: at((x) => (x >= 1 && x <= lastYear ? cumulative(x - 1) : null)),
            itemStyle: { color: "transparent" },
            barWidth: `${barShare * 100}%`,
            silent: true,
            tooltip: { show: false },
            emphasis: { disabled: true },
        },
        segment(investmentName, "--dv-cat-2", (x) => (x === 0 ? investment : null)),
        segment(maintenanceName, "--dv-cat-4", (x) => (x >= 1 && x <= lastYear ? step(x) : null)),
        segment(totalName, "--dv-base", (x) => (x === totalAt ? total : null)),
    ]
    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: { left: withNameRoom(64), right: 16, top: 16, bottom: 68, outerBoundsMode: "none" },
        legend: {
            bottom: 0,
            left: withNameRoom(64),
            padding: [5, 5, 5, 0],
            itemGap: 20,
            itemWidth: 12,
            itemHeight: 12,
            icon: "rect",
            data: [{ name: investmentName }, { name: maintenanceName }, { name: totalName }],
            textStyle: { color: faint, fontSize },
        },
        tooltip: {
            ...tooltipBase(),
            trigger: "item",
            formatter: (param: { dataIndex: number; seriesName: string; marker: string }) => {
                const x = param.dataIndex
                const heading = x === totalAt ? totalName : `${t("common.year")} ${x}`
                const amount = x === totalAt ? total : x === 0 ? investment : step(x)
                const addedUp = x >= 1 && x <= lastYear ? `<br/>${t("chart.capex.costsAddedUp")}: € ${whole(cumulative(x))}` : ""
                return `${heading}<br/>${param.marker}${param.seriesName}: € ${whole(amount)}${addedUp}`
            },
        },
        // A value axis, so the mark can stand between two years. One year of room on either side keeps the
        // first and the last bar whole.
        xAxis: {
            type: "value",
            min: -edgeRoom,
            max: totalAt + edgeRoom,
            interval: 1,
            name: t("common.year"),
            nameLocation: "middle",
            nameGap: 24,
            nameTextStyle: { color: faint, fontSize: chartFontSize() },
            ...axisBase(),
            splitLine: { show: false },
            axisTick: { customValues: yearTicks },
            axisLabel: {
                color: faint,
                fontSize: chartFontSize(),
                customValues: yearTicks.filter((year) => year % 5 === 0),
                formatter: (year: number) =>
                    year >= 0 && year <= lastYear && year % 5 === 0
                        ? String(year)
                        : "",
            },
        },
        yAxis: {
            type: "value",
            ...yUnit("€", 64),
            ...axisBase(),
            axisLabel: {
                color: faint,
                fontSize: chartFontSize(),
                formatter: (value: number) => whole(value),
            },
        },
        series,
    }
}

export const WATERFALL_MAX_YEARS = 50

export function totalCostsWaterfall(assets: readonly CapexMaintenanceAsset[], energy_eurpyr: number, connection_eurpyr: number, horizon_yr: number | null) {
    const lives = assets
        .filter((asset) => (asset.count ?? 0) > 0 && asset.lifetime_yr != null && Number.isFinite(asset.lifetime_yr) && asset.lifetime_yr > 0)
        .map((asset) => ({ name: assetName(asset.asset.name), investment_eur: asset.investment_eur, maintenance_eurpyr: asset.maintenancePerYear_eurpyr, years: Math.ceil(asset.lifetime_yr as number) }))
    const longestYear = Math.min(WATERFALL_MAX_YEARS, lives.length > 0 ? Math.max(...lives.map((life) => life.years)) : 20)
    const lastYear = horizon_yr ?? longestYear
    const years = Array.from({ length: lastYear + 1 }, (_, year) => year)
    const replacedIn = (year: number) =>
        lives.filter((life) => year > 1 && (year - 1) % life.years === 0)
    const capexIn = (year: number) =>
        year === 0 ? lives.reduce((sum, life) => sum + life.investment_eur, 0) : replacedIn(year).reduce((sum, life) => sum + life.investment_eur, 0)
    const maintenanceIn = (year: number) =>
        year === 0 ? 0 : lives.reduce((sum, life) => sum + life.maintenance_eurpyr, 0)
    const components = [
        { name: t("chart.totalWaterfall.capex"), token: "--dv-cat-2", inYear: capexIn },
        { name: t("results.capex.maintenancePerYear"), token: "--dv-cat-4", inYear: maintenanceIn },
        { name: t("common.gridConnectionCosts"), token: "--dv-cat-6", inYear: (year: number) => (year === 0 ? 0 : connection_eurpyr) },
        { name: t("chart.totalCosts.energy"), token: "--dv-cat-1", inYear: (year: number) => (year === 0 ? 0 : energy_eurpyr) },
    ].map((component) => {
        const perYear = years.map((year) => Math.round(component.inYear(year)))
        return { name: component.name, token: component.token, perYear, total: perYear.reduce((sum, value) => sum + value, 0) }
    })
    const yearSum = years.map((year) => components.reduce((sum, component) => sum + component.perYear[year], 0))
    const total_eur = yearSum.reduce((sum, value) => sum + value, 0)
    const replacements = years.map((year) => replacedIn(year).map((life) => ({ name: life.name, investment_eur: Math.round(life.investment_eur) })))
    return { longestYear, lastYear, components, yearSum, total_eur, replacements }
}

export function totalCostsWaterfallOption(waterfall: ReturnType<typeof totalCostsWaterfall>, step_yr: number) {
    const { lastYear, yearSum } = waterfall
    const periods = [
        { from: 0, to: 0 },
        ...Array.from({ length: Math.ceil(lastYear / step_yr) }, (_, i) => ({ from: i * step_yr + 1, to: Math.min((i + 1) * step_yr, lastYear) })),
    ]
    const sumOver = (values: readonly number[], period: { from: number; to: number }) =>
        values.slice(period.from, period.to + 1).reduce((sum, value) => sum + value, 0)
    const components = waterfall.components.map((component) => ({ ...component, color: cssVar(component.token), perPeriod: periods.map((period) => sumOver(component.perYear, period)) }))
    const periodSum = periods.map((period) => sumOver(yearSum, period))
    const before = periods.map((_, i) => periodSum.slice(0, i).reduce((sum, value) => sum + value, 0))
    const lastPeriod = periods.length - 1
    const totalAt = lastPeriod + 1
    const positions = Array.from({ length: totalAt + 1 }, (_, x) => x)
    const ticks = positions.slice(0, totalAt)
    const barShare = 0.7
    const edgeRoom = (1 - barShare) / 2
    const faint = cssVar("--lux-text-faint")
    const fontSize = chartFontSize()
    const whole = (value: number) =>
        value.toLocaleString("nl-NL", { maximumFractionDigits: 0 })
    const amountAt = (component: (typeof components)[number], x: number) =>
        x === totalAt ? component.total : (component.perPeriod[x] ?? 0)
    const totalName = tf("results.totalWaterfall.totalAfter", { years: lastYear })
    const at = (value: (x: number) => number) =>
        positions.map((x) => [x, value(x)])
    const startAt = (x: number) => (x >= 1 && x <= lastPeriod ? before[x] : 0)
    const signedSum = (x: number, sign: number) =>
        components.reduce((sum, component) => sum + (Math.sign(amountAt(component, x)) === sign ? amountAt(component, x) : 0), 0)
    const highest = Math.max(0, ...positions.map((x) => startAt(x) + signedSum(x, 1)))
    const lowest = Math.min(0, ...positions.map((x) => startAt(x) + signedSum(x, -1)))
    const magnitude = Math.pow(10, Math.floor(Math.log10(Math.max(1, (highest - lowest) / 5))))
    const yStep = [1, 2, 2.5, 5, 10].map((m) => m * magnitude).find((step) => step * 5 >= highest - lowest) ?? 10 * magnitude
    const labelled = (x: number) => x <= lastPeriod && (step_yr > 1 || periods[x].to % 5 === 0)
    const periodName = (x: number) =>
        periods[x].from === periods[x].to ? `${t("common.year")} ${periods[x].to}` : `${t("common.year")} ${periods[x].from}–${periods[x].to}`
    const replacementLines = (x: number) => {
        const replaced = new Map<string, number>()
        for (let year = periods[x].from; year <= periods[x].to; year++) {
            for (const one of waterfall.replacements[year] ?? []) {
                replaced.set(one.name, (replaced.get(one.name) ?? 0) + one.investment_eur)
            }
        }
        return [...replaced].map(([name, amount]) => `&nbsp;&nbsp;${tf("chart.totalWaterfall.replacement", { asset: name })}: € ${whole(amount)}`)
    }
    const net = waterfall.total_eur
    const netName = t("chart.totalWaterfall.net")
    const netColor = cssVar("--dv-net")
    const stackOf = (stack: string, keep: (value: number) => boolean): Record<string, unknown>[] => [
        {
            name: "base",
            type: "bar",
            stack,
            stackStrategy: "all",
            data: at(startAt),
            itemStyle: { color: "transparent" },
            barWidth: `${barShare * 100}%`,
            barGap: "-100%",
            silent: true,
            tooltip: { show: false },
            emphasis: { disabled: true },
        },
        ...components.map((component) => ({
            name: component.name,
            type: "bar",
            stack,
            stackStrategy: "all",
            data: at((x) => (keep(amountAt(component, x)) ? amountAt(component, x) : 0)),
            itemStyle: { color: component.color },
            barWidth: `${barShare * 100}%`,
            barGap: "-100%",
            emphasis: { focus: "none", itemStyle: { opacity: 0.75 } },
            legendHoverLink: false,
        })),
    ]
    const series: Record<string, unknown>[] = [
        ...stackOf("costs", (value) => value > 0),
        ...stackOf("revenue", (value) => value < 0),
        {
            name: netName,
            type: "scatter",
            data: [[totalAt, net]],
            symbol: "rect",
            symbolSize: [18, 3],
            itemStyle: { color: netColor },
            emphasis: { disabled: true },
            z: 3,
        },
    ]
    const swatch = (color: string) =>
        `<span style="display:inline-block;width:10px;height:10px;margin-right:6px;background:${color}"></span>`
    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: { left: withNameRoom(64), right: 16, top: 16, bottom: 96, outerBoundsMode: "none" },
        legend: {
            bottom: 0,
            left: withNameRoom(64),
            padding: [5, 5, 5, 0],
            itemGap: 20,
            itemWidth: 12,
            itemHeight: 12,
            icon: "rect",
            data: [
                ...components.map((component) => ({ name: component.name })),
                { name: netName, icon: "path://M0,0M0,6H25V8H0ZM25,14" },
            ],
            textStyle: { color: faint, fontSize },
        },
        tooltip: {
            ...tooltipBase(),
            trigger: "axis",
            axisPointer: { type: "none" },
            formatter: (params: { axisValue: number }[]) => {
                const x = Math.min(totalAt, Math.max(0, Math.round(params[0]?.axisValue ?? 0)))
                const heading = x === totalAt ? totalName : periodName(x)
                const lines = components
                    .filter((component) => amountAt(component, x) !== 0)
                    .flatMap((component) => [
                        `${swatch(component.color)}${component.name}: € ${whole(amountAt(component, x))}`,
                        ...(component === components[0] && x !== totalAt ? replacementLines(x) : []),
                    ])
                const netLine = x === totalAt
                    ? `${swatch(netColor)}${netName}: € ${whole(net)}`
                    : `${t(periods[x].from === periods[x].to ? "chart.totalWaterfall.netYear" : "chart.totalWaterfall.netPeriod")}: € ${whole(periodSum[x])}`
                return [heading, ...lines, netLine].join("<br/>")
            },
        },
        xAxis: {
            type: "value",
            min: -edgeRoom,
            max: totalAt + edgeRoom,
            interval: 1,
            name: t("common.year"),
            nameLocation: "middle",
            nameGap: 24,
            nameTextStyle: { color: faint, fontSize },
            ...axisBase(),
            splitLine: { show: false },
            axisTick: { customValues: ticks },
            axisLabel: {
                color: faint,
                fontSize,
                customValues: ticks.filter(labelled),
                formatter: (x: number) => (x >= 0 && labelled(x) ? String(periods[x].to) : ""),
            },
        },
        yAxis: {
            type: "value",
            min: Math.floor(lowest / yStep) * yStep,
            max: Math.max(Math.ceil(highest / yStep) * yStep, Math.floor(lowest / yStep) * yStep + yStep),
            interval: yStep,
            ...yUnit("€", 64),
            ...axisBase(),
            axisLabel: {
                color: faint,
                fontSize,
                formatter: (value: number) => whole(value),
            },
        },
        series,
    }
}

export function capexMaintenancePiesOption(
    assets: readonly CapexMaintenanceAsset[],
) {
    const sliceOf = (asset: CapexMaintenanceAsset, value: number, index: number) => ({
        name: assetName(asset.asset.name),
        value: Math.round(value),
        itemStyle: { color: cssVar(`--dv-qual-${(index % 8) + 1}`) },
    })
    const investment = assets
        .map((asset, index) => sliceOf(asset, asset.investment_eur, index))
        .filter((slice) => slice.value > 0)
    const maintenance = assets
        .map((asset, index) => sliceOf(asset, asset.maintenancePerYear_eurpyr, index))
        .filter((slice) => slice.value > 0)
    const shares = (data: typeof investment, unit: string) => {
        const sum = data.reduce((total, slice) => total + slice.value, 0)
        const pct = new Map<string, string>()
        for (const slice of data) {
            const share = sum > 0 ? (slice.value / sum) * 100 : 0
            const amount = `€ ${slice.value.toLocaleString("nl-NL")}${unit}`
            pct.set(slice.name, `${share > 0 && share < 1 ? "<1%" : `${Math.round(share)}%`} · ${amount}`)
        }
        return pct
    }
    const { legend, height } = bottomLegend([investment.map((slice) => slice.name), maintenance.map((slice) => slice.name)], 16)
    const columnShares = [shares(investment, ""), shares(maintenance, ` ${t("results.unit.perYear")}`)]
    const legends = legend.map((column, i) => ({
        ...column,
        formatter: (name: string) => `${name}  ${columnShares[i].get(name) ?? ""}`,
    }))
    const pie = (
        side: "left" | "right",
        data: typeof investment,
        tooltipKey: LabelKey,
    ) => ({
        type: "pie",
        left: side === "left" ? 0 : "50%",
        right: side === "left" ? "50%" : 0,
        top: 28,
        bottom: height + 16,
        radius: ["45%", "85%"],
        center: ["50%", "50%"],
        label: { show: false },
        labelLine: { show: false },
        itemStyle: {
            borderColor: cssVar("--lux-surface"),
            borderWidth: 1.5,
        },
        tooltip: {
            formatter: (point: {
                name?: string
                value?: number
                percent?: number
            }) =>
                tf(tooltipKey, {
                    name: point.name ?? "",
                    value: (point.value ?? 0).toLocaleString("nl-NL"),
                    pct: point.percent ?? 0,
                }),
        },
        data,
    })
    const heading = (left: string, text: string) => ({
        text,
        left,
        top: 0,
        textAlign: "center",
        textStyle: {
            color: cssVar("--lux-text"),
            fontFamily: cssVar("--lux-font-heading"),
            fontSize: chartFontSize(),
            fontWeight: "normal",
        },
    })
    return {
        animation: false,
        textStyle: chartTextStyle(),
        title: [
            heading("25%", t("results.capex.investment")),
            heading("75%", t("results.capex.maintenancePerYear")),
        ],
        tooltip: {
            trigger: "item",
            backgroundColor: cssVar("--lux-overlay"),
            borderColor: cssVar("--lux-border-strong"),
            textStyle: {
                color: cssVar("--lux-text"),
                fontSize: chartFontSize(),
            },
        },
        legend: legends,
        series: [
            pie("left", investment, "chart.capex.investmentTooltip"),
            pie("right", maintenance, "chart.pie.tooltip"),
        ],
    }
}

/** The twelve months of one cost part of the connection costs, as served. */
function connectionCostMonths(
    connectionCosts: ConnectionCosts | undefined | null,
    part: ConnectionCostPart["name"],
): number[] {
    const months =
        connectionCosts?.parts.find((candidate) => candidate.part.name === part)
            ?.monthly_eur ?? []
    return Array.from({ length: 12 }, (_, i) => months[i] ?? 0)
}

function bottomLegend(columns: readonly (readonly string[])[], left: number) {
    const fontSize = chartFontSize()
    const itemGap = 6
    const rows = Math.max(...columns.map((names) => names.length))
    const height = rows * Math.max(14, fontSize + 2) + (rows - 1) * itemGap
    const legend = columns.map((names, i) => ({
        orient: "vertical",
        bottom: 0,
        left: i === 0 ? left : "50%",
        itemGap,
        data: [...names],
        textStyle: { color: cssVar("--lux-text-faint"), fontSize },
    }))
    return { legend, height }
}

// Monthly connection costs: 12 stacked bars with the four cost parts.
export function connectionCostsOption(
    connectionCosts: ConnectionCosts | undefined | null,
) {
    const phys = connectionCostMonths(connectionCosts, "PHYSICAL_CONNECTION")
    const contract = connectionCostMonths(connectionCosts, "FIXED_CONTRACT")
    const transport = connectionCostMonths(connectionCosts, "TRANSPORT")
    const peak = connectionCostMonths(connectionCosts, "MONTHLY_PEAKS")
    const eur = (value: number) =>
        `€ ${value.toLocaleString("nl-NL", { maximumFractionDigits: 0 })}`
    const bar = (name: string, data: number[], token: string) => ({
        name,
        type: "bar",
        stack: "kosten",
        data: data.map((value) => Math.round(value * 100) / 100),
        itemStyle: { color: cssVar(token) },
        barMaxWidth: 22,
    })
    const names = {
        phys: t("chart.connCosts.physical"),
        contract: t("chart.connCosts.fixedContract"),
        transport: t("chart.connCosts.transport"),
        peak: t("chart.connCosts.monthlyPeak"),
    }
    const left = withNameRoom(64)
    const { legend, height } = bottomLegend([[names.phys, names.transport], [names.contract, names.peak]], left)
    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: { left, right: 16, top: 8, bottom: 26 + height + 20 },
        legend,
        tooltip: {
            ...tooltipBase(),
            valueFormatter: (value: number) => eur(value),
        },
        xAxis: {
            type: "category",
            data: MONTHS(),
            ...axisBase(),
            splitLine: { show: false },
        },
        yAxis: {
            type: "value",
            min: 0,
            ...yUnit("€", 64),
            ...axisBase(),
            axisLabel: {
                color: cssVar("--lux-text-faint"),
                fontSize: chartFontSize(),
                formatter: (value: number) =>
                    value.toLocaleString("nl-NL", { maximumFractionDigits: 0 }),
            },
        },
        series: [
            bar(names.phys, phys, "--dv-cat-2"),
            bar(names.contract, contract, "--dv-cap"),
            bar(names.transport, transport, "--dv-cat-4"),
            bar(names.peak, peak, "--dv-cat-1"),
        ],
    }
}

export function gtoComparisonOption(
    gto: ConnectionCosts | undefined | null,
    smallConnections_eur: number,
    cumulative: ConnectionCosts | undefined | null,
) {
    const monthlyTotal = (costs: ConnectionCosts | undefined | null) => {
        const parts = (
            ["PHYSICAL_CONNECTION", "FIXED_CONTRACT", "TRANSPORT", "MONTHLY_PEAKS"] as const
        ).map((part) => connectionCostMonths(costs, part))
        return Array.from({ length: 12 }, (_, i) =>
            parts.reduce((sum, months) => sum + months[i], 0),
        )
    }
    const withGto = monthlyTotal(gto).map((value) => value + smallConnections_eur / 12)
    const withoutGto = monthlyTotal(cumulative)
    const eur = (value: number) =>
        `€ ${value.toLocaleString("nl-NL", { maximumFractionDigits: 0 })}`
    const bar = (name: string, data: number[], token: string) => ({
        name,
        type: "bar",
        data: data.map((value) => Math.round(value * 100) / 100),
        itemStyle: { color: cssVar(token) },
        barMaxWidth: 14,
    })
    const withGtoName = t("results.conn.withGto")
    const withoutGtoName = t("results.conn.withoutGroupContract")
    const left = withNameRoom(64)
    const { legend, height } = bottomLegend([[withGtoName], [withoutGtoName]], left)
    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: { left, right: 16, top: 8, bottom: 26 + height + 20 },
        legend,
        tooltip: {
            ...tooltipBase(),
            valueFormatter: (value: number) => eur(value),
        },
        xAxis: {
            type: "category",
            data: MONTHS(),
            ...axisBase(),
            splitLine: { show: false },
        },
        yAxis: {
            type: "value",
            min: 0,
            ...yUnit("€", 64),
            ...axisBase(),
            axisLabel: {
                color: cssVar("--lux-text-faint"),
                fontSize: chartFontSize(),
                formatter: (value: number) =>
                    value.toLocaleString("nl-NL", { maximumFractionDigits: 0 }),
            },
        },
        series: [
            bar(withGtoName, withGto, "--dv-cat-1"),
            bar(withoutGtoName, withoutGto, "--dv-cat-6"),
        ],
    }
}

export const TOTAL_COSTS_LINE_STYLE = {
    current: { colorVar: "--dv-cat-5", lineType: "solid" },
    compared: { colorVar: "--dv-cat-1", lineType: "dashed" },
} as const

export function totalCostsLineStyle(run: TotalCostsOverTime) {
    return run.run.name === "CURRENT" || run.run.name === "CURRENT_WITH_GTO" ? TOTAL_COSTS_LINE_STYLE.current : TOTAL_COSTS_LINE_STYLE.compared
}

const TOTAL_COSTS_RUN_LABEL: Record<CostRun["name"], LabelKey> = {
    ORIGINAL: "chart.totalCosts.run.ORIGINAL",
    CURRENT: "chart.totalCosts.run.CURRENT",
    CURRENT_WITH_GTO: "chart.totalCosts.run.CURRENT_WITH_GTO",
}

export function totalCostsRunName(run: CostRun["name"]): string {
    return t(TOTAL_COSTS_RUN_LABEL[run])
}

export function longestAssetLifetime_yr(assets: readonly CapexMaintenanceAsset[]): number {
    const lifetimes = assets.map((asset) => asset.lifetime_yr).filter((lifetime): lifetime is number => lifetime != null && Number.isFinite(lifetime) && lifetime > 0)
    return lifetimes.length > 0 ? Math.ceil(Math.max(...lifetimes)) : 20
}

export function totalCostsOverTimeOption(
    runs: readonly TotalCostsOverTime[],
    against: TotalCostsOverTime | undefined,
    years_yr: number,
) {
    const faint = cssVar("--lux-text-faint")
    const whole = (value: number) =>
        value.toLocaleString("nl-NL", { maximumFractionDigits: 0 })
    const cumulative = new Map(runs.map((run) => [run, run.cumulativeCostsOver_eur(years_yr)]))
    const lastYear = Math.max(0, ...runs.map((run) => (cumulative.get(run)?.length ?? 1) - 1))
    const markColor = cssVar("--dv-cat-4")
    const series = runs.map((run) => {
        const style = totalCostsLineStyle(run)
        const color = cssVar(style.colorVar)
        const payback_yr = against && run !== against ? run.paybackTime_yr(against) : null
        return {
            name: totalCostsRunName(run.run.name),
            type: "line",
            data: (cumulative.get(run) ?? []).map((value, year) => [year, Math.round(value)]),
            showSymbol: false,
            lineStyle: { width: 2, color, type: style.lineType },
            itemStyle: { color },
            markLine:
                payback_yr == null || payback_yr <= 0 || payback_yr > lastYear
                    ? undefined
                    : {
                          silent: true,
                          symbol: "none",
                          lineStyle: { color: markColor, type: "dashed", width: 1 },
                          label: {
                              position: "insideEndTop",
                              rotate: 0,
                              distance: 0,
                              align: payback_yr > lastYear / 2 ? "right" : "left",
                              verticalAlign: "top",
                              offset: [payback_yr > lastYear / 2 ? -8 : 8, 10],
                              color: markColor,
                              fontSize: chartFontSize(),
                              formatter: tf("chart.totalCosts.paybackMark", { years: fmtYears(payback_yr) }),
                          },
                          data: [{ xAxis: payback_yr }],
                      },
        }
    })
    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: { left: withNameRoom(72), right: 24, top: 24, bottom: 40 },
        legend: { show: false },
        tooltip: {
            ...tooltipBase(),
            valueFormatter: (value: number) => `€ ${whole(value)}`,
        },
        xAxis: {
            type: "value",
            min: 0,
            max: lastYear,
            interval: 1,
            name: t("common.year"),
            nameLocation: "middle",
            nameGap: 24,
            nameTextStyle: { color: faint, fontSize: chartFontSize() },
            ...axisBase(),
            splitLine: { show: false },
            axisLabel: {
                color: faint,
                fontSize: chartFontSize(),
                formatter: (year: number) => (year % 5 === 0 ? String(year) : ""),
            },
        },
        yAxis: {
            type: "value",
            ...yUnit("€", 72),
            ...axisBase(),
            axisLabel: {
                color: faint,
                fontSize: chartFontSize(),
                formatter: (value: number) => whole(value),
            },
        },
        series,
    }
}

function fmtYears(years: number): string {
    return years.toLocaleString("nl-NL", { maximumFractionDigits: 1 })
}

export function totalCostsSlices(total: TotalCostsData | undefined | null) {
    const totalSafe = total || {}
    const slices: Array<[string, number | null | undefined, string]> = [
        [t("chart.totalCosts.energy"), totalSafe.energy_eurpyr, "--dv-cat-1"],
        [
            t("common.gridConnectionCosts"),
            totalSafe.connection_eurpyr,
            "--dv-cat-6",
        ],
        [t("results.chartTitle.capexMaintenance"), totalSafe.capexMaintenance_eurpyr, "--dv-cat-4"],
    ]
    const shown = slices
        .filter(([, value]) => value != null)
        .map(([name, value, colorVar]) => ({ name, value: Math.round(value as number), colorVar }))
    const sum = shown.reduce((acc, slice) => acc + slice.value, 0)
    return shown.map((slice) => ({ ...slice, share_pct: sum === 0 ? null : (slice.value / sum) * 100 }))
}

// Total cost distribution: the three yearly cost categories as a pie, values rounded to whole numbers.
export function totalCostsOption(total: TotalCostsData | undefined | null) {
    const data = totalCostsSlices(total).map((slice) => ({
        name: slice.name,
        value: slice.value,
        itemStyle: { color: cssVar(slice.colorVar) },
    }))
    return {
        animation: false,
        textStyle: chartTextStyle(),
        tooltip: {
            trigger: "item",
            backgroundColor: cssVar("--lux-overlay"),
            borderColor: cssVar("--lux-border-strong"),
            textStyle: {
                color: cssVar("--lux-text"),
                fontSize: chartFontSize(),
            },
            formatter: (point: {
                name?: string
                value?: number
                percent?: number
            }) =>
                tf("chart.pie.tooltip", {
                    name: point.name ?? "",
                    value: (point.value ?? 0).toLocaleString("nl-NL"),
                    pct: point.percent ?? 0,
                }),
        },
        series: [
            {
                type: "pie",
                radius: ["38%", "72%"],
                center: ["50%", "52%"],
                label: { show: false },
                labelLine: { show: false },
                itemStyle: {
                    borderColor: cssVar("--lux-surface"),
                    borderWidth: 1.5,
                },
                data,
            },
        ],
    }
}

// The group contract of a group of connections: four quantities in kW, the current situation next to the
// scenario. Without a current situation only the scenario is drawn.
export function groupContractOption(
    direction: GroupContractDirection | undefined | null,
) {
    const bars = (values: GroupContractValues | undefined | null) => [
        values?.groupContractCapacity_kW ?? null,
        values?.cumulativeIndividualPeak_kW ?? null,
        values?.collectivePeak_kW ?? null,
        values?.cumulativeContractedCapacity_kW ?? null,
    ]
    const bar = (name: string, data: Array<number | null>, token: string) => ({
        name,
        type: "bar",
        data,
        itemStyle: { color: cssVar(token) },
        barMaxWidth: 26,
        emphasis: { focus: "series" },
    })
    const base = axisBase()
    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: { left: withNameRoom(56), right: 16, top: 12, bottom: 40 },
        legend: { show: false },
        tooltip: {
            ...tooltipBase(),
            // `|| 0`: a negative zero would read as "-0".
            valueFormatter: (value: number | null) =>
                value == null ? "-" : `${nlInt(value || 0)} kW`,
        },
        // Each name on two lines, so all four fit under their bars on a narrow card.
        xAxis: {
            type: "category",
            data: [
                t("results.chart.gto"),
                t("chart.gto.peakIndividual"),
                t("chart.gto.peakCollective"),
                t("chart.gto.cumulativeGtv"),
            ],
            ...base,
            splitLine: { show: false },
            axisLabel: {
                ...base.axisLabel,
                interval: 0,
                formatter: (name: string) => name.replace(" ", "\n"),
            },
        },
        yAxis: { type: "value", min: 0, ...yUnit("kW", 56), ...base },
        series: [
            ...(direction?.currentSituation
                ? [
                      bar(
                          seriesName.currentSituation(),
                          bars(direction.currentSituation),
                          "--dv-cat-1",
                      ),
                  ]
                : []),
            bar(seriesName.scenario(), bars(direction?.scenario), "--dv-cat-4"),
        ],
    }
}

// ---- L5.5 apparaten-uitsplitsing (ChartProfielen) ---------------------------------------------------------------

// The device display labels, one string-table key per enum value.
export const ASSET_FLOW_LABEL: Readonly<Record<string, LabelKey>> = {
    fixedConsumptionElectric_kW: "flow.fixedConsumptionElectric",
    batteriesChargingPower_kW: "flow.batteriesCharging",
    batteriesDischargingPower_kW: "flow.batteriesDischarging",
    CHPProductionElectric_kW: "flow.chpProductionElectric",
    districtHeatDelivery_kW: "flow.districtHeatDelivery",
    electricHobConsumption_kW: "flow.electricHob",
    electrolyserElectricityConsumption_kW: "flow.electrolyserConsumption",
    evChargingPower_kW: "flow.evCharging",
    heatPumpElectricityConsumption_kW: "flow.heatPumpConsumption",
    ptProductionHeat_kW: "flow.ptProductionHeat",
    pvProductionElectric_kW: "flow.pvProductionElectric",
    V2GPower_kW: "flow.v2g",
    windProductionElectric_kW: "flow.windProductionElectric",
    airConditionersElectricPower_kW: "flow.airConditioners",
    dieselGeneratorProductionElectric_kW: "flow.dieselGeneratorElectric",
    methaneGeneratorProductionElectric_kW: "flow.methaneGeneratorElectric",
    hydrogenFuelCellProductionElectric_kW: "flow.hydrogenFuelCellElectric",
    // hydrogenForTransport_kW and petroleumFuelForTransport_kW have no source label; these two names were
    // reconstructed in the style of the others so the series has a name instead of a bare enum key.
    hydrogenForTransport_kW: "flow.hydrogenForTransport",
    petroleumFuelForTransport_kW: "flow.petroleumForTransport",
    spaceHeating_kW: "flow.spaceHeating",
    hotWaterConsumption_kW: "flow.hotWater",
    electricHeaterElectricityConsumption_kW: "flow.electricHeater",
}
/** The asset-flow label in the active language; an unknown category keeps its raw enum name. */
export function assetFlowLabel(category: string): string {
    const key = ASSET_FLOW_LABEL[category]
    return key ? t(key) : category
}

/**
 * The token that paints one asset-flow category — see dataviz-tokens.css §7c for where the values come from
 * and what they were measured at.
 *
 * Colour follows the DEVICE, not its slot in the stack: "zon" is the same amber in the year chart, the week
 * chart and the day chart, and stays that colour when a filter removes the band above it. That is the
 * dataviz rule "colour follows the entity, never its rank", and it is why this is a lookup rather than an
 * index into a palette.
 */
const ASSET_FLOW_TOKEN: Readonly<Record<string, string>> = {
    fixedConsumptionElectric_kW: "--dv-flow-fixed-consumption",
    heatPumpElectricityConsumption_kW: "--dv-flow-heat-pump",
    evChargingPower_kW: "--dv-flow-ev-charging",
    electricHobConsumption_kW: "--dv-flow-electric-hob",
    batteriesChargingPower_kW: "--dv-flow-batteries-charging",
    electrolyserElectricityConsumption_kW: "--dv-flow-electrolyser",
    airConditionersElectricPower_kW: "--dv-flow-air-conditioning",
    pvProductionElectric_kW: "--dv-flow-pv",
    windProductionElectric_kW: "--dv-flow-wind",
    batteriesDischargingPower_kW: "--dv-flow-batteries-discharge",
    CHPProductionElectric_kW: "--dv-flow-chp",
    V2GPower_kW: "--dv-flow-v2g",
    methaneGeneratorProductionElectric_kW: "--dv-flow-methane-generator",
    dieselGeneratorProductionElectric_kW: "--dv-flow-diesel-generator",
    hydrogenFuelCellProductionElectric_kW: "--dv-flow-hydrogen-fuelcell",
    districtHeatDelivery_kW: "--dv-flow-district-heat",
    ptProductionHeat_kW: "--dv-flow-pt-heat",
    spaceHeating_kW: "--dv-flow-space-heating",
    hotWaterConsumption_kW: "--dv-flow-hot-water",
    electricHeaterElectricityConsumption_kW: "--dv-flow-electric-heater",
}
/** Token name for a category — exported so the legend swatch and the band read the same variable. */
export function assetFlowColorVar(category: string | undefined): string {
    return (category && ASSET_FLOW_TOKEN[category]) || "--dv-unknown"
}
/** Resolved colour for a category. `--dv-unknown` is the honest grey for a category nobody has coloured yet. */
export function assetFlowColor(category: string | undefined): string {
    return cssVar(assetFlowColorVar(category))
}

const HOURS_PER_DAY = 24

// ── PROFIELEN ────────────────────────────────────────────────────────────────────────────────────────────────
// The server sends every period ready to draw: per carrier selection a stack of series per device or per
// carrier, cut out of the year at the period's own hours, the total of each side, and for a group each
// connection's own part. These builders only place the series on a time axis, name them and colour them.

// The colour of an energy carrier, the same wherever carriers stand side by side.
const CARRIER_TOKEN: Readonly<Record<string, string>> = {
    ELECTRICITY: "--lux-total-electricity",
    METHANE: "--lux-total-gas",
    PETROLEUM_FUEL: "--lux-total-fuel",
    HEAT: "--lux-series-gas",
    HYDROGEN: "--lux-series-electrolyser",
}
export function carrierColorVar(carrier: string): string {
    return CARRIER_TOKEN[carrier] ?? "--dv-unknown"
}

/** What the legend and the tooltip call a series of a profile stack: its device, or its carrier. */
export function profileSeriesLabel(series: ProfilesSeries): string {
    return series.key in ASSET_FLOW_LABEL
        ? assetFlowLabel(series.key)
        : ecName(series.key)
}
export function profileSeriesColorVar(series: ProfilesSeries): string {
    return series.key in ASSET_FLOW_LABEL
        ? assetFlowColorVar(series.key)
        : carrierColorVar(series.key)
}

/** Where a profile window sits in the year, and how its series are spaced. */
export interface ProfileAxis {
    readonly start_h: number
    readonly hours: number
    readonly resolution_h: number
    readonly year: boolean
}

/**
 * THE AXIS OF A WINDOW CUT OUT OF THE YEAR, in HOURS OF THAT YEAR — not 0..168 with the start carried
 * alongside. ECharts puts its ticks on multiples of `interval` IN AXIS UNITS, so counted from the START OF THE
 * YEAR those multiples are midnights and whole hours, and the labels can name real dates.
 */
function windowAxis(
    startHour: number,
    hours: number,
    range?: { min: number; max: number } | null,
) {
    return timeXAxis(startHour, startHour + hours, range)
}

function profileXAxis(
    axis: ProfileAxis,
    range?: { min: number; max: number } | null,
) {
    if (axis.year) {
        return timeXAxis(range?.min ?? 0, range?.max ?? axis.hours, range)
    }
    return axis.hours <= 24.01
        ? dayAxis(axis.start_h, range)
        : windowAxis(axis.start_h, axis.hours, range)
}

function profileGrid(axis: ProfileAxis) {
    return axis.year
        ? {
              left: withNameRoom(60),
              right: 16,
              top: 12,
              bottom: AXIS_LABEL_ROOM,
          }
        : { left: withNameRoom(56), right: 16, top: 16, bottom: 26 }
}

/**
 * One side of a profile stack: consumption or production, one band per series. `daily` draws the daily
 * averages the server sends next to the values per time step. The tooltip opens with the side's total as the
 * server sends it, which counts every band, also one the legend has switched off.
 */
export function profileStackOption(
    side: ProfilesSide | null | undefined,
    axis: ProfileAxis,
    daily = false,
    range?: { min: number; max: number } | null,
) {
    const resolution = daily ? HOURS_PER_DAY : axis.resolution_h
    const total = (daily ? side?.totalDaily_kW : side?.total_kW) ?? []
    const stamp = (hour: number): string =>
        daily
            ? `${dayStamp(hour)} (${t("chart.dailyAverage")})`
            : timeStamp(hour)
    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: profileGrid(axis),
        legend: { show: false },
        ...HOVER_READS_ONLY,
        tooltip: {
            ...tooltipBase(),
            formatter: (
                params: Array<{
                    seriesName: string
                    value: [number, number]
                    dataIndex: number
                }>,
            ) => {
                const rows = params
                    .map((point) => ({
                        label: point.seriesName,
                        value: point.value?.[1] ?? 0,
                    }))
                    .filter((row) => Math.abs(row.value) >= 0.05)
                    .sort((a, b) => Math.abs(b.value) - Math.abs(a.value))
                const index = params[0]?.dataIndex ?? 0
                const head = `${stamp(params[0]?.value?.[0] ?? 0)} — <b>${Math.round(total[index] ?? 0)} kW</b>`
                return [
                    head,
                    ...rows
                        .slice(0, 8)
                        .map(
                            (row) =>
                                `${row.label}: ${Math.round(row.value)} kW`,
                        ),
                ].join("<br/>")
            },
        },
        xAxis: profileXAxis(axis, range),
        yAxis: {
            type: "value",
            ...yUnit("kW", axis.year ? 60 : 56),
            ...axisBase(),
        },
        series: (side?.series ?? []).map((series) => ({
            name: profileSeriesLabel(series),
            type: "line",
            stack: "flow",
            data: ((daily ? series.daily_kW : series.kW) ?? []).map(
                (value, i) =>
                    [axis.start_h + i * resolution, value] as [number, number],
            ),
            showSymbol: false,
            lineStyle: { width: 0, opacity: 0 }, // fills only, same call as the per-connection stack
            areaStyle: {
                color: cssVar(profileSeriesColorVar(series)),
                opacity: 1,
            },
            ...FADE_ON_FOCUS,
        })),
    }
}

// ── PER-CONNECTION PROFILES ────────────────────────────────────────────────────────────────────────────────
// A group's electricity drawn as a stack of its connections' own parts instead of per device. The server cuts
// each connection's part out of the same window, so the parts add up to the group.

/** The ten per-connection fills, by POSITION in the selection. See dataviz-tokens.css §7b. */
const GC_SLOTS = 10
/** Colour for a member at the given position. Beyond the tenth the hues repeat, which the reader asked for. */
function gcColor(index: number): string {
    return cssVar(`--dv-gc-${(index % GC_SLOTS) + 1}`)
}

/**
 * Consumption or production of a group over a window, stacked per connection. No band edge: a hairline
 * between jagged quarter-hour bands becomes a bright zigzag that out-shouts the fills. Past ten members the
 * hues repeat, and the legend names every band. The tooltip opens with the group's total as the server sends
 * it, and lists the largest members.
 */
export function profileMembersOption(
    members: readonly ProfilesMember[],
    kind: "consumption" | "production",
    total_kW: readonly number[],
    axis: ProfileAxis,
    range?: { min: number; max: number } | null,
) {
    const isProd = kind === "production"
    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: profileGrid(axis),
        legend: { show: false },
        ...HOVER_READS_ONLY,
        tooltip: {
            ...tooltipBase(),
            formatter: (
                params: Array<{
                    seriesName: string
                    value: [number, number]
                    dataIndex: number
                }>,
            ) => {
                const byName = new Map(
                    members.map((member) => [
                        seriesName.member(member.id),
                        member.label,
                    ]),
                )
                const rows = params
                    .map((point) => ({
                        label: byName.get(point.seriesName) ?? point.seriesName,
                        value: point.value?.[1] ?? 0,
                    }))
                    .filter((row) => Math.abs(row.value) >= 0.05)
                    .sort((a, b) => Math.abs(b.value) - Math.abs(a.value))
                const index = params[0]?.dataIndex ?? 0
                const head = `<b>${Math.round(total_kW[index] ?? 0)} kW</b> ${tf("rc.prof.split.tooltipTotal", { n: params.length })}`
                const shown = rows
                    .slice(0, 8)
                    .map((row) => `${row.label}: ${Math.round(row.value)} kW`)
                if (rows.length > 8) {
                    shown.push(
                        tf("rc.prof.split.tooltipMore", { n: rows.length - 8 }),
                    )
                }
                return [head, ...shown].join("<br/>")
            },
        },
        xAxis: profileXAxis(axis, range),
        yAxis: { type: "value", ...yUnit("kW", 56), ...axisBase() },
        series: members.map((member, i) => ({
            name: seriesName.member(member.id),
            type: "line",
            stack: "gc",
            data: (isProd ? member.production_kW : member.consumption_kW).map(
                (value, j) =>
                    [axis.start_h + j * axis.resolution_h, value] as [
                        number,
                        number,
                    ],
            ),
            showSymbol: false,
            lineStyle: { width: 0, opacity: 0 }, // see the note above: fills only, no band edge
            areaStyle: { color: gcColor(i), opacity: 1 },
            ...FADE_ON_FOCUS,
        })),
    }
}

// ── DAY-AHEAD PRICES ───────────────────────────────────────────────────────────────────────────────────────
// The price an aggregator planned on: the day-ahead price, and the curve after each kind of asset was planned on
// it and moved it with its market feedback. Each stage takes the colour of the assets that moved it there.

const PRICE_STAGE_LABEL: Readonly<Record<PriceCurveStage["name"], LabelKey>> = {
    DAY_AHEAD: "results.prices.stage.dayAhead",
    AFTER_HEAT_PUMPS: "results.prices.stage.afterHeatPumps",
    AFTER_EVS: "results.prices.stage.afterEvs",
    AFTER_BATTERIES: "results.prices.stage.afterBatteries",
}
const PRICE_STAGE_COLOR: Readonly<Record<PriceCurveStage["name"], string>> = {
    DAY_AHEAD: "--dv-net",
    AFTER_HEAT_PUMPS: "--dv-hp",
    AFTER_EVS: "--dv-ev",
    AFTER_BATTERIES: "--dv-batt",
}

export function priceStageLabel(stage: PriceCurveStage["name"]): string {
    return t(PRICE_STAGE_LABEL[stage])
}
export function priceStageColorVar(stage: PriceCurveStage["name"]): string {
    return PRICE_STAGE_COLOR[stage]
}

/** Up to this span the year is drawn per time step; wider, a year of quarter hours is a dense band. */
const PRICES_PER_TIME_STEP_MAX_SPAN_H = 31 * 24

/**
 * Does the price chart draw daily averages? Only the year has them, and it draws them until it is zoomed in
 * to a month or less.
 */
export function pricesDrawDaily(
    window: PricesWindow,
    range: { min: number; max: number } | null | undefined,
): boolean {
    return (
        window.period.name === "YEAR"
        && (!range || range.max - range.min > PRICES_PER_TIME_STEP_MAX_SPAN_H)
    )
}

/**
 * The price curves of one window, one line per stage. The day-ahead price is dashed, so it reads apart from
 * the planned curves also where they lie on top of it. A day or time step the aggregator did not plan is a
 * gap. [range] is the zoomed x range, in hours of the year.
 */
export function pricesOption(
    window: PricesWindow,
    range?: { min: number; max: number } | null,
) {
    const daily = pricesDrawDaily(window, range)
    const resolution_h = daily ? HOURS_PER_DAY : window.resolution_h
    const axis: ProfileAxis = {
        start_h: window.start_h,
        hours: window.hours,
        resolution_h,
        year: window.period.name === "YEAR",
    }
    const stamp = (hour: number): string =>
        daily
            ? `${dayStamp(hour)} (${t("chart.dailyAverage")})`
            : timeStamp(hour)
    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: profileGrid(axis),
        legend: { show: false },
        ...HOVER_READS_ONLY,
        tooltip: {
            ...tooltipBase(),
            formatter: (
                params: Array<{
                    seriesName: string
                    value: [number, number | null]
                }>,
            ) =>
                [
                    stamp(params[0]?.value?.[0] ?? 0),
                    ...params
                        .filter((point) => point.value?.[1] != null)
                        .map(
                            (point) =>
                                `${point.seriesName}: ${fmt1f(point.value[1])} €/MWh`,
                        ),
                ].join("<br/>"),
        },
        xAxis: profileXAxis(axis, range),
        yAxis: {
            type: "value",
            scale: true,
            ...yUnit("€/MWh", 56),
            ...axisBase(),
        },
        series: window.curves.map((curve) => {
            const color = cssVar(priceStageColorVar(curve.stage.name))
            const dayAhead = curve.stage.name === "DAY_AHEAD"
            return {
                name: priceStageLabel(curve.stage.name),
                type: "line",
                data: (daily ? curve.daily_eurpMWh : curve.values_eurpMWh).map(
                    (value, i) =>
                        [window.start_h + i * resolution_h, value ?? null] as [
                            number,
                            number | null,
                        ],
                ),
                showSymbol: false,
                lineStyle: {
                    color,
                    width: dayAhead ? 1.5 : 1.8,
                    type: dayAhead ? "dashed" : "solid",
                },
                itemStyle: { color },
                ...FADE_ON_FOCUS,
            }
        }),
    }
}

/**
 * THE AXIS OF A ONE-DAY WINDOW. `startHour` is that day's own start in the year, so the ticks can say WHICH
 * day this is — "wo 12 mrt 06:00" rather than the bare "06:00" the peak-day charts used to print, which told
 * the reader the clock and left the date to the Periode cell three panels away.
 *
 * `null` means the caller cannot say where in the year its day sits — the per-connection panels draw a week
 * slice the payload gives no date for — and then the axis keeps the plain clock it always had. A day with no
 * date is better than a wrong one.
 */
function dayAxis(
    startHour: number | null = null,
    range?: { min: number; max: number } | null,
) {
    if (startHour == null) {
        return {
            type: "value",
            min: 0,
            max: 24,
            interval: 6,
            ...axisBase(),
            axisLabel: {
                color: cssVar("--lux-text-faint"),
                fontSize: chartFontSize(),
                formatter: (hour: number) => `${pad2(Math.round(hour))}:00`,
            },
        }
    }
    return windowAxis(startHour, 24, range)
}

/**
 * The net line of a window as the server cuts it out of the year: `start_h` is where the window starts in the
 * year, so the axis can name real dates.
 */
export function windowBalanceOption(
    balance_kW: readonly number[] | null | undefined,
    start_h: number,
    resolution_h: number,
    caps?: NetLoadData,
    range?: { min: number; max: number } | null,
) {
    const values = balance_kW || []
    const resolution = resolution_h > 0 ? resolution_h : 0.25
    const hours = values.length * resolution
    const startHour = start_h
    const points = values.map(
        (value, i) => [startHour + i * resolution, value] as [number, number],
    )
    const isDay = hours <= 24.01
    const xAxis = isDay
        ? dayAxis(startHour, range)
        : windowAxis(startHour, hours, range)
    return balanceOption(points, xAxis, timeStamp, caps)
}

export function balanceOption(
    points: ReadonlyArray<readonly [number, number]>,
    xAxis: object,
    stamp: (x: number) => string,
    caps?: NetLoadData,
) {
    const balanceParts = balanceSeries(points, 0.8, 1.2)
    const netName = seriesName.net()
    const red = cssVar("--dv-cap")
    const capsSafe = caps || {}
    const delivery = capsSafe.contractedDeliveryCapacity_kW,
        feedin = capsSafe.contractedFeedinCapacity_kW
    const deliveryKnown = capsSafe.deliveryCapacityKnown ?? false,
        feedinKnown = capsSafe.feedinCapacityKnown ?? false
    const capData: Array<Record<string, unknown>> = []
    if (delivery != null && isFinite(delivery) && delivery > 0) {
        capData.push({
            yAxis: delivery,
            lineStyle: {
                color: red,
                type: deliveryKnown ? "solid" : "dashed",
                width: deliveryKnown ? 1.2 : 1,
            },
            label: {
                formatter: tf(
                    deliveryKnown
                        ? "chart.cap.delivery"
                        : "chart.cap.deliveryEst",
                    { kW: Math.round(delivery) },
                ),
                color: red,
                position: "insideStartTop",
                fontSize: chartFontSize(),
            },
        })
    }
    if (feedin != null && isFinite(feedin) && feedin > 0) {
        capData.push({
            yAxis: -feedin,
            lineStyle: {
                color: red,
                type: feedinKnown ? "solid" : "dashed",
                width: feedinKnown ? 1.2 : 1,
            },
            label: {
                formatter: tf(
                    feedinKnown ? "chart.cap.feedin" : "chart.cap.feedinEst",
                    { kW: Math.round(feedin) },
                ),
                color: red,
                position: "insideStartBottom",
                fontSize: chartFontSize(),
            },
        })
    }
    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: { left: withNameRoom(60), right: 16, top: 16, bottom: 26 },
        legend: { show: false },
        ...HOVER_READS_ONLY,
        tooltip: {
            ...tooltipBase(),
            formatter: (
                params: Array<{ seriesName?: string; value: [number, number] }>,
            ) => {
                const kW = netAt(params, netName)
                return `${stamp(params[0].value[0])}<br/>${Math.round(kW)} kW (${t(kW < 0 ? "common.feedin" : "common.offtake")})`
            },
        },
        xAxis,
        yAxis: { type: "value", ...yUnit("kW", 60), ...axisBase() },
        visualMap: balanceParts.visualMap,
        series: [
            ...balanceParts.series,
            decorSeries([
                {
                    yAxis: 0,
                    lineStyle: {
                        color: cssVar("--lux-border-strong"),
                        width: 1,
                    },
                },
                ...capData,
            ]),
        ],
    }
}
