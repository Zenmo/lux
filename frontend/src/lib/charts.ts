// ECharts option builders from the toUiJson payload, themed with LUX dataviz tokens (DESIGN.md §8): grid =
// --lux-border, axis labels = --lux-text-faint, series differ in SHAPE (solid vs dashed) not colour alone,
// capacity = a red dashed line with a right-edge label.
//
// ChartPanel consumes a builder's return via `build: () => option` and calls setOption again on re-render, so
// switching a chart's mode just re-runs the builder.
import { cssVar } from "./format.js"
import { t, tf } from "./i18n/labels.js"
import type { LabelKey } from "./i18n/labels.js"

// Every user-visible string reads from the string table via t()/tf(), which reads the reactive language state
// on every call, so an NL/EN switch re-renders the charts without a reload.

// ---- payload shapes (subset of the toUiMap contract we plot) --------------------------------------------------
export interface WeekSlice {
    production_kW?: number[] | null
    consumption_kW?: number[] | null
    /** The same week per DEVICE. Empty on the static snapshot, which carries no asset flows at all. */
    flows?: WeekFlow[] | null
}
/** One device's contribution across a week slice — always 0.25 h over 168 h, so always 672 samples. */
export interface WeekFlow {
    category?: string
    series_kW?: number[] | null
}
interface YearBalanceData {
    yearBalance_kW?: number[] | null
}
export interface SankeyData {
    selfConsumed_MWh?: number | null
    importElectricity_MWh?: number | null
    importMethane_MWh?: number | null
    importPetroleum_MWh?: number | null
    importHeat_MWh?: number | null
    importHydrogen_MWh?: number | null
    exportElectricity_MWh?: number | null
    exportHydrogen_MWh?: number | null
}
/** One load-duration curve: sorted kW samples + the hour extent (AnyLogic x-axis) they span. */
export interface DurationCurve {
    kW?: number[] | null
    hours?: number
}
export interface NetLoadData {
    total?: DurationCurve
    summer?: DurationCurve
    winter?: DurationCurve
    daytime?: DurationCurve
    nighttime?: DurationCurve
    weekday?: DurationCurve
    weekend?: DurationCurve
    contractedDeliveryCapacity_kW?: number | null
    contractedFeedinCapacity_kW?: number | null
    deliveryCapacityKnown?: boolean
    feedinCapacityKnown?: boolean
    peakDelivery_kW?: number | null
    peakFeedin_kW?: number | null
}
export type NetLoadMode = "jaar" | "seizoen" | "dagnacht" | "week"
/** One week slice from the serializer: the peak week when storeTotalAssetFlows is on, otherwise a fixed week. */
export interface BatteryWeek {
    label?: string | null
    weekStart_h?: number | null
    soc_fr?: number[] | null
    balance_kW?: number[] | null
    deliveryCapacity_kW?: number[] | null
    feedinCapacity_kW?: number[] | null
}
export interface BatteriesData {
    capacity_MWh?: number | null
    socYear_fr?: number[] | null
    socResolution_h?: number | null
    cyclesTotal?: number | null
    cyclesSummerWeek?: number | null
    cyclesWinterWeek?: number | null
    lifetime_yr?: number | null
    summerWeek?: BatteryWeek | null
    winterWeek?: BatteryWeek | null
}
/** ChartBatteries' period choice; "live" does not exist headless. */
export type BatteryMode = "jaar" | "winter" | "zomer"
/** One carrier from the CO2 serializer block: a monthly series plus a year total, in kg. */
export interface Co2Carrier {
    carrier?: string
    monthly_kg?: number[] | null
    total_kg?: number | null
}
export interface Co2Data {
    carriers?: Co2Carrier[] | null
}
/** ChartCO2's carrier selection: an enum name, or 'Totaal' for the sum across all carriers. */
export type Co2Selection = string
// ---- cost payload shapes ----------------------------------------------------------------------------
/** One carrier from the energy-costs block: monthly series plus year totals, in euros. */
export interface EnergyCostCarrier {
    carrier?: string
    monthlyImport_eur?: number[] | null
    monthlyExport_eur?: number[] | null
    totalImport_eur?: number | null
    totalExport_eur?: number | null
}
export interface EnergyCostsData {
    carriers?: EnergyCostCarrier[] | null
}
/** One active asset type: its catalog lifetime and yearly CAPEX/OPEX. */
export interface CapexOpexAsset {
    asset?: string
    count?: number | null
    capacity_kW?: number | null
    lifetime_yr?: number | null
    capex_eurpyr?: number | null
    opex_eurpyr?: number | null
}
export interface CapexOpexData {
    assets?: CapexOpexAsset[] | null
}
/** The four yearly connection-cost components, plus their monthly breakdown for the stacked bars. */
export interface ConnectionCostsData {
    physical_eurpyr?: number | null
    contract_eurpyr?: number | null
    transport_eur?: number | null
    peak_eur?: number | null
    total_eur?: number | null
    monthlyPhysical_eur?: number | null
    monthlyContract_eur?: number | null
    monthlyTransport_eur?: number[] | null
    monthlyPeak_eur?: number[] | null
}
/** The three yearly cost totals, plus their sum. */
export interface TotalCostsData {
    energy_eurpyr?: number | null
    connection_eurpyr?: number | null
    capexOpex_eurpyr?: number | null
    total_eurpyr?: number | null
}
/** The costs block: model-scope carries energy + capexOpex; per-connection also carries connection + total. */
export interface CostsData {
    tariffsAvailable?: boolean
    energy?: EnergyCostsData | null
    capexOpex?: CapexOpexData | null
    connection?: ConnectionCostsData | null
    total?: TotalCostsData | null
}

// ---- Type scale and font, read from the design tokens -----------------------------------------------------
// ECharts draws to a canvas and cannot read CSS custom properties, so tokens are resolved here at build time,
// the same way every colour in this file is (cssVar). Chart text is never smaller than --lux-text-xs and
// always follows --lux-font-body, matching the rest of the UI.
function chartFontSize(): number {
    return parseFloat(cssVar("--lux-text-xs")) || 12
}
function chartTextStyle() {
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

function axisBase() {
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
const withNameRoom = (labelRoom: number): number => labelRoom + Y_NAME_ROOM
/** The tick-label format those two axes use, named so the measurement and the axis cannot drift apart. */
const nlInt = (value: number): string =>
    value.toLocaleString("nl-NL", { maximumFractionDigits: 0 })
function yUnit(name: string, labelRoom: number) {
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
/**
 * The same pair, for the two grids that size their own margin (`containLabel`).
 *
 * There the label room is not a number in this file — ECharts measures the drawn labels and grows the
 * margin to fit them — so a static `nameGap` cannot be right: too small and the word lands on the numbers,
 * too large and it falls off the left edge of the canvas. Measuring the widest label the axis can draw
 * gives the same number ECharts will arrive at, close enough to place the word against.
 *
 * `max` is the top of the data, and a tick label is a round number at or below it, so its formatted width
 * is an upper bound on every tick — which is the direction that is safe to be wrong in.
 */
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
/** The tick-label room of a value axis whose grid measures itself, as `yUnit`'s second argument wants it. */
const labelRoomFor = (max: number, format: (value: number) => string): number =>
    textWidth(format(max)) + AXIS_LABEL_GAP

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
 * A `containLabel` grid is left alone: there the margin is ECharts' to size, and the two axes that sit in
 * one already measure themselves where they are built (`labelRoomFor`).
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
    return {
        ...opt,
        grid: nextGrid,
        yAxis: single ? nextAxes[0] : nextAxes,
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

    const off = ((opt.legend as Record<string, unknown> | undefined)?.selected
        ?? {}) as Record<string, boolean>
    const series = (Array.isArray(opt.series) ? opt.series : []) as Array<
        Record<string, unknown>
    >
    const stacks = new Map<string, Map<number, number>>()
    let min = Infinity
    let max = -Infinity

    const hold = (value: unknown): void => {
        const y = Number(value)
        if (!Number.isFinite(y)) {
            return
        }
        if (y < min) {
            min = y
        }
        if (y > max) {
            max = y
        }
    }

    for (const one of series) {
        if (!one || Number(one.yAxisIndex ?? 0) !== index) {
            continue
        }
        if (off[String(one.name)] === false) {
            continue
        }
        if (!Array.isArray(one.data)) {
            continue
        }
        const stack = typeof one.stack === "string" ? one.stack : null
        const running = stack
            ? (stacks.get(stack) ?? new Map<number, number>())
            : null
        if (stack && running) {
            stacks.set(stack, running)
        }
        one.data.forEach((point: unknown, i: number) => {
            let x = i
            let y: unknown = point
            if (Array.isArray(point)) {
                x = Number(point[0])
                y = point[1]
            } else if (point && typeof point === "object") {
                y = (point as Record<string, unknown>).value
            }
            const value = Number(y)
            if (!Number.isFinite(value)) {
                return
            }
            if (!running) {
                hold(value)
                return
            }
            const sum = (running.get(x) ?? 0) + value
            running.set(x, sum)
            hold(sum)
        })
    }
    if (!Number.isFinite(min) || !Number.isFinite(max)) {
        return null
    }
    // A pinned end IS the top tick and is measured as it stands; a measured one is only where the data stops,
    // so it is rounded up the way the axis will round it.
    return { min: pinnedMin ?? niceCeil(min), max: pinnedMax ?? niceCeil(max) }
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
function tooltipBase() {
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
const AXIS_STEPS_H: readonly number[] = [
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
    // Same calendar the weekday/weekend split counts in (JAN1_DOW, below) — one year, one first Monday.
    return {
        day: day + 1,
        month,
        hour: Math.floor(minOfDay / 60),
        minute: minOfDay % 60,
        dow: (doy + JAN1_DOW) % 7,
    }
}
const pad2 = (num: number): string => String(num).padStart(2, "0")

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
function tickValues(from: number, to: number, interval: number): number[] {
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
function timeXAxis(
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
    const values = tickValues(from, to, axisSpec.interval)
    const base = axisBase()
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
export function yearHandleLabel(hour: number): string {
    const cal = calAt(hour)
    return `${cal.day} ${MONTHS()[cal.month]}`
}

/**
 * Split a signed series at its zero crossings, so the two clamped halves never share a stretch of x.
 *
 * Without this, two neighbouring samples of opposite sign would have both fills drawn over the whole gap
 * between them — e.g. the afname half running +700 → 0 across it while the teruglevering half runs 0 → -3000
 * across that same stretch, so a hover between them could show both at once. Inserting the point where the
 * line actually crosses zero gives each half its own sub-interval: left of the crossing only one is non-zero,
 * right of it only the other, and they touch at exactly one x. The net line is built from the same list, so
 * all three series share one set of x values and one axis pointer lands on all of them.
 */
function withZeroCrossings(
    points: ReadonlyArray<readonly [number, number]>,
): Array<[number, number]> {
    const out: Array<[number, number]> = []
    for (let i = 0; i < points.length; i++) {
        const [x, y] = points[i]
        out.push([x, y])
        const next = points[i + 1]
        if (!next) {
            continue
        }
        const [x2, y2] = next
        // Strictly opposite signs only: a sample that already IS zero is the crossing, and needs no help.
        if ((y < 0 && y2 > 0) || (y > 0 && y2 < 0)) {
            out.push([x + (x2 - x) * (y / (y - y2)), 0])
        }
    }
    return out
}

/**
 * The net-load line over the two clamped halves. It carries the SAME numbers as the fills — above zero it
 * runs along the top of the afname area, below zero along the bottom of the teruglevering one — but as ONE
 * continuous trace, so the balance can be followed straight through zero instead of being read off two fills
 * that each stop at the axis. It is also the series the tooltip quotes: the only one of the three that holds
 * the true value at every x.
 */
function netLineSeries(
    points: ReadonlyArray<readonly [number, number]>,
    width: number,
) {
    return {
        name: seriesName.net(),
        type: "line",
        showSymbol: false,
        z: 3,
        data: points.map(([x, y]) => [x, y]),
        lineStyle: { width, color: cssVar("--dv-net"), opacity: 0.9 },
    }
}

// No `sampling: 'lttb'` on the three balance series: lttb re-samples each series SEPARATELY on its own y
// values and hands the tooltip the sampled point, so a bucket covering a deep export hour could return the
// zero-crossing instead of the trough. Both builders already downsample in JS before ECharts sees the data
// (the year one to 3h buckets keyed on the largest |value|, preserving the sign extreme), so lttb would be a
// second, conflicting reducer on top of a deliberate first one — dropped so the drawn line, the crossings and
// the quoted tooltip value agree.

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
    /** One duration curve, keyed the way `gridCurveRows` keys its rows. */
    ldc: (key: string): string => {
        switch (key) {
            case "summer":
                return t("chart.ldc.summerWeek")
            case "winter":
                return t("chart.ldc.winterWeek")
            case "daytime":
                return "overdag"
            case "nighttime":
                return "'s nachts"
            case "weekday":
                return "weekdagen"
            case "weekend":
                return "weekenddagen"
            default:
                return t("chart.ldc.year")
        }
    },
    /**
     * One band of a per-connection profile stack, keyed by CONNECTION ID and never by its label: ECharts
     * addresses a series by name, so the name has to be unique, and two connections of the same owner carry the
     * same label by design (a survey company with two meters is one "Demo bedrijf C" twice). The prefix keeps
     * a connection id like "verbruik" from colliding with the aggregate series above.
     */
    member: (id: string): string => `gc:${id}`,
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

// THE TIME BAR is the slider under a year chart. You drag it to pick a stretch of the year. Both year charts
// use this one size, so the bar looks the same everywhere. It is taller than the ECharts default, so it is
// easy to see and to grab.
const TIME_BAR_HEIGHT = 24
const TIME_BAR_BOTTOM = 6
/** The space under the plot for the x-axis labels. */
const AXIS_LABEL_ROOM = 26
/** The plot's bottom margin: room for the x-axis labels, plus the time bar when the chart has one. */
const plotBottom = (hasTimeBar: boolean): number =>
    hasTimeBar
        ? AXIS_LABEL_ROOM + TIME_BAR_BOTTOM + TIME_BAR_HEIGHT
        : AXIS_LABEL_ROOM

/**
 * The room a chart's time bar takes under its plot, or 0 when it has no time bar. A chart that is drawn this much
 * taller than its sibling ends up with a plot of the same height.
 */
export function timeBarRoom(
    option: { dataZoom?: unknown } | null | undefined,
): number {
    const zooms = option?.dataZoom
    const hasBar =
        Array.isArray(zooms)
        && zooms.some((zoom) => (zoom as { type?: string })?.type === "slider")
    return hasBar ? TIME_BAR_BOTTOM + TIME_BAR_HEIGHT : 0
}

// Net electricity balance over the year. Green below 0 = teruglevering, red above 0 = afname (also stated in
// axis + tooltip so it is not colour-only). 35040 pts → 3h buckets keyed on the largest |value| (below), which
// is the only downsampling this chart does; see the note on netLineSeries for why lttb is not stacked on top.
export function yearBalanceOption(
    data: YearBalanceData,
    caps?: NetLoadData,
    range?: { min: number; max: number } | null,
) {
    // Downsample 35040 quarter-hourly points to ~2920 (one per 3h bucket = the largest-|magnitude| value, so the
    // sign extreme the green/red visualMap keys on is preserved). x-ordered; keeps the option small + fast.
    const source = data.yearBalance_kW || []
    const bucket = 12 // 12 × 0.25h = 3h
    const pairs: Array<[number, number]> = []
    for (
        let bucketStart = 0;
        bucketStart < source.length;
        bucketStart += bucket
    ) {
        let peak = 0,
            seen = false
        for (
            let sampleIndex = bucketStart;
            sampleIndex < Math.min(bucketStart + bucket, source.length);
            sampleIndex++
        ) {
            const sample = source[sampleIndex]
            if (!seen || Math.abs(sample) > Math.abs(peak)) {
                peak = sample
                seen = true
            }
        }
        if (seen) {
            pairs.push([bucketStart * 0.25, peak])
        }
    }
    const points = withZeroCrossings(pairs)
    const netSeries = netLineSeries(points, 1)
    const netName = netSeries.name
    const green = cssVar("--dv-batt") // #009988 teal/green (Tol Vibrant, colourblind-safe)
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
            bottom: plotBottom(true),
        },
        // Draggable period selector (no wheel-zoom, so it doesn't hijack page scroll); dragging inside pans once zoomed in.
        dataZoom: [
            {
                type: "slider",
                xAxisIndex: 0,
                height: TIME_BAR_HEIGHT,
                bottom: TIME_BAR_BOTTOM,
                borderColor: cssVar("--lux-border"),
                backgroundColor: "transparent",
                fillerColor: green + "22",
                dataBackground: {
                    lineStyle: { color: cssVar("--lux-border"), width: 0.5 },
                    areaStyle: { color: cssVar("--lux-surface-2") },
                },
                selectedDataBackground: {
                    lineStyle: { color: green, width: 0.5 },
                    areaStyle: { color: green + "33" },
                },
                handleStyle: {
                    color: cssVar("--lux-surface"),
                    borderColor: cssVar("--lux-accent"),
                },
                moveHandleStyle: { color: cssVar("--lux-accent") },
                textStyle: {
                    color: cssVar("--lux-text-faint"),
                    fontSize: chartFontSize(),
                },
                labelFormatter: yearHandleLabel,
            },
            {
                type: "inside",
                xAxisIndex: 0,
                zoomOnMouseWheel: false,
                moveOnMouseWheel: false,
                moveOnMouseMove: true,
            },
        ],
        tooltip: {
            ...tooltipBase(),
            valueFormatter: (value: number) => `${Math.round(value)} kW`,
            formatter: (
                params: Array<{ seriesName?: string; value: [number, number] }>,
            ) => {
                const hour = params[0].value[0]
                // params[0] would be the feedin half, clamped to 0 above the axis — every import hour would read "0 kW".
                // netAt reads the net line instead, which holds the true value on both sides of zero.
                const kW = netAt(params, netName)
                const direction = t(kW < 0 ? "common.feedin" : "common.offtake")
                const day = Math.floor(hour / 24) + 1
                return tf("chart.balans.tooltip", {
                    day,
                    time: `${String(Math.floor(hour % 24)).padStart(2, "0")}:00`,
                    kW: Math.round(kW),
                    dir: direction,
                })
            },
        },
        xAxis: timeXAxis(0, 8760, range),
        yAxis: { type: "value", ...yUnit("kW", 60), ...axisBase() },
        series: [
            // Two clamped area series instead of a visualMap (which crashes on a line): below-zero = teruglevering
            // (green), above-zero = afname (red). Meaning is carried by position (above/below zero) + tooltip text +
            // caption, not colour alone (DESIGN.md §0.3).
            {
                name: seriesName.feedin(),
                type: "line",
                showSymbol: false,
                data: points.map(([x, y]) => [x, Math.min(y, 0)]),
                lineStyle: { width: 0.6, color: green },
                areaStyle: { color: green, opacity: 0.55 },
            },
            {
                name: seriesName.offtake(),
                type: "line",
                showSymbol: false,
                data: points.map(([x, y]) => [x, Math.max(y, 0)]),
                lineStyle: { width: 0.6, color: red },
                areaStyle: { color: red, opacity: 0.5 },
            },
            netSeries,
            decorSeries([zeroLine, ...capData]),
        ],
    }
}

// Typical-week production vs consumption (672 pts). Series differ by SHAPE: production solid, consumption dashed.
export function weekOption(week: WeekSlice | undefined | null) {
    const production = (week?.production_kW || []).map((value, i) => [
        i * 0.25,
        value,
    ])
    const consumption = (week?.consumption_kW || []).map((value, i) => [
        i * 0.25,
        value,
    ])
    const days = ["ma", "di", "wo", "do", "vr", "za", "zo"]
    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: { left: withNameRoom(56), right: 16, top: 16, bottom: 26 },
        legend: { show: false },
        tooltip: {
            ...tooltipBase(),
            valueFormatter: (value: number) => `${Math.round(value)} kW`,
        },
        xAxis: {
            type: "value",
            min: 0,
            max: 168,
            interval: 24,
            ...axisBase(),
            axisLabel: {
                color: cssVar("--lux-text-faint"),
                fontSize: chartFontSize(),
                formatter: (hour: number) =>
                    days[Math.round(hour / 24) % 7] || "",
            },
        },
        yAxis: { type: "value", ...yUnit("kW", 56), ...axisBase() },
        series: [
            {
                name: t("chart.series.production"),
                type: "line",
                data: production,
                showSymbol: false,
                lineStyle: { width: 1.8, color: cssVar("--dv-cat-1") },
            },
            {
                name: t("chart.series.consumption"),
                type: "line",
                data: consumption,
                showSymbol: false,
                lineStyle: {
                    width: 1.8,
                    color: cssVar("--dv-cat-4"),
                    type: "dashed",
                },
            },
        ],
    }
}

// ChartSankey — the whole-area energy flow diagram. An edge is drawn only when its value exceeds a 0.001 MWh
// threshold; nodes appear only if an edge touches them. Node ids stay English/internal; the displayed name
// comes from the string table.
export const SANKEY_NODE = {
    ownGeneration: "--dv-pv",
    consumption: "--dv-base",
    importElectricity: "--dv-cat-2",
    importGas: "--dv-cat-4",
    importFuel: "--dv-cat-7",
    importHeatNet: "--dv-cap",
    importHydrogen: "--dv-cat-3",
    exportElectricity: "--dv-cat-1",
    exportHydrogen: "--dv-cat-3",
} as const
const sankeyName = (id: keyof typeof SANKEY_NODE): string =>
    t(`chart.sankey.${id}` as LabelKey)

export function sankeyOption(sankey: SankeyData | undefined | null) {
    const data0 = sankey || {}
    const EPS = 0.001 // only draw a flow above 0.001 MWh
    // [source, target, value]
    const candidates: Array<
        [keyof typeof SANKEY_NODE, keyof typeof SANKEY_NODE, number]
    > = [
        ["ownGeneration", "consumption", data0.selfConsumed_MWh ?? 0],
        ["importElectricity", "consumption", data0.importElectricity_MWh ?? 0],
        ["importGas", "consumption", data0.importMethane_MWh ?? 0],
        ["importFuel", "consumption", data0.importPetroleum_MWh ?? 0],
        ["importHeatNet", "consumption", data0.importHeat_MWh ?? 0],
        ["importHydrogen", "consumption", data0.importHydrogen_MWh ?? 0],
        [
            "ownGeneration",
            "exportElectricity",
            data0.exportElectricity_MWh ?? 0,
        ],
        ["ownGeneration", "exportHydrogen", data0.exportHydrogen_MWh ?? 0],
    ]
    const links = candidates
        .filter(([, , value]) => value > EPS)
        .map(([source, target, value]) => ({
            source: sankeyName(source),
            target: sankeyName(target),
            value,
            srcId: source,
            tgtId: target,
        }))
    const used = new Set<keyof typeof SANKEY_NODE>()
    for (const link of links) {
        used.add(link.srcId)
        used.add(link.tgtId)
    }
    // A sink's name sits inside the picture. ECharts labels every node on its right by default, which would put
    // the last column's text off the diagram against the panel edge, where it wraps or clips in a rail this
    // narrow. Nodes that are only ever a target are labelled on their left instead, so both columns read inward.
    const isSink = (id: keyof typeof SANKEY_NODE): boolean =>
        links.every((link) => link.srcId !== id)
    const data = [...used].map((id) => ({
        name: sankeyName(id),
        itemStyle: { color: cssVar(SANKEY_NODE[id]) },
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
// down to peak feed-in (-kW, right). `mode` selects the sub-plot (year / summer+winter / day+night /
// weekday+weekend). The curves are already sorted and downsampled in the serializer; x is the duration as a %
// of the period. Contracted-capacity envelope: +delivery / -feed-in reference lines, dashed+faint when the
// capacity is estimated rather than contracted.
function durationSeries(
    name: string,
    curve: DurationCurve | null | undefined,
    color: string,
    dashed = false,
) {
    const values = curve?.kW || []
    const hours = curve?.hours || 0
    const count = values.length
    // x = the point's position on the hour axis; samples are uniformly index-sampled, so map the downsampled
    // index back onto [0, hours]. Different-length sub-curves (weekday vs weekend) keep their true relative
    // widths instead of both being stretched to full width.
    return {
        name,
        type: "line",
        showSymbol: false,
        sampling: "lttb",
        data: values.map((y, i) => [
            count > 1 ? (i / (count - 1)) * hours : 0,
            y,
        ]),
        lineStyle: { width: 1.6, color, type: dashed ? "dashed" : "solid" },
    }
}

export function netLoadOption(
    nl: NetLoadData | undefined | null,
    mode: NetLoadMode = "jaar",
    hidden: readonly string[] = [],
) {
    const netLoad = nl || {}
    const netColor = cssVar("--dv-net")
    const blue = cssVar("--dv-cat-2")
    const green = cssVar("--dv-cat-1")
    const cap = cssVar("--dv-cap")

    // The first plotted curve is blue, the second green.
    let series: ReturnType<typeof durationSeries>[]
    if (mode === "seizoen") {
        series = [
            durationSeries(seriesName.ldc("summer"), netLoad.summer, blue),
            durationSeries(seriesName.ldc("winter"), netLoad.winter, green),
        ]
    } else if (mode === "dagnacht") {
        series = [
            durationSeries(seriesName.ldc("daytime"), netLoad.daytime, blue),
            durationSeries(
                seriesName.ldc("nighttime"),
                netLoad.nighttime,
                green,
            ),
        ]
    } else if (mode === "week") {
        series = [
            durationSeries(seriesName.ldc("weekday"), netLoad.weekday, blue),
            durationSeries(seriesName.ldc("weekend"), netLoad.weekend, green),
        ]
    } else {
        series = [
            durationSeries(seriesName.ldc("total"), netLoad.total, netColor),
        ]
    }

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

    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: { left: withNameRoom(64), right: 16, top: 16, bottom: 30 },
        // The chart's OWN legend names the curves only. The two limits are real series now, so without this they
        // would appear here too; they are switched from the legend UNDER the chart instead, which is where every
        // other row of this card lives.
        legend:
            mode === "jaar"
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
            name: t("chart.ldc.axisDuration"),
            nameLocation: "middle",
            nameGap: 22,
            nameTextStyle: {
                color: cssVar("--lux-text-faint"),
                fontSize: chartFontSize(),
            },
            ...axisBase(),
            axisLabel: {
                color: cssVar("--lux-text-faint"),
                fontSize: chartFontSize(),
                formatter: (value: number) => uur(value),
            },
        },
        yAxis: { type: "value", ...yUnit("kW", 64), ...axisBase() },
        series: [...series, ...capSeries],
    }
}

// Compact hour label for the duration axis: "6.3k u" above a thousand, else "512 u".
function uur(hour: number): string {
    const suffix = t("chart.ldc.hourSuffix")
    return hour >= 1000
        ? `${(hour / 1000).toFixed(1)}k ${suffix}`
        : `${Math.round(hour)} ${suffix}`
}

// ---- ChartBatteries (L5.1) ------------------------------------------------------------------------------------

// Battery SOC. Year = the quarter-hourly SOC series; summer/winter = the peak-week slice (summer around the
// highest feed-in, winter around the highest offtake). Y = SOC fraction 0..1, labelled as %.
export function batterySocOption(
    batteries: BatteriesData | undefined | null,
    mode: BatteryMode = "jaar",
) {
    const data = batteries || {}
    const batt = cssVar("--dv-batt")
    let pairs: Array<[number, number]>
    let xMax: number
    let interval: number
    let xFormatter: (hour: number) => string
    if (mode === "jaar") {
        const resolution = data.socResolution_h || 0.25
        const source = data.socYear_fr || []
        // Keep both the min and max point per 3h bucket so SOC excursions don't get averaged away — same
        // reasoning as the year-balance chart's 3h bucketing above.
        const bucket = Math.max(1, Math.round(3 / resolution))
        pairs = []
        for (
            let bucketStart = 0;
            bucketStart < source.length;
            bucketStart += bucket
        ) {
            let lowIndex = bucketStart,
                highIndex = bucketStart
            for (
                let sampleIndex = bucketStart;
                sampleIndex < Math.min(bucketStart + bucket, source.length);
                sampleIndex++
            ) {
                if (source[sampleIndex] < source[lowIndex]) {
                    lowIndex = sampleIndex
                }
                if (source[sampleIndex] > source[highIndex]) {
                    highIndex = sampleIndex
                }
            }
            const first = Math.min(lowIndex, highIndex),
                second = Math.max(lowIndex, highIndex)
            pairs.push([first * resolution, source[first]])
            if (second !== first) {
                pairs.push([second * resolution, source[second]])
            }
        }
        xMax = 8760
        interval = 730
        xFormatter = (hour) => MONTHS()[Math.round(hour / 730) % 12] || ""
    } else {
        const week = mode === "zomer" ? data.summerWeek : data.winterWeek
        const soc = week?.soc_fr || []
        // x-step from the series length: the slice is always exactly 7*24 h, so 168/length is the true signal
        // resolution (0.25 h for quarter-hourly data).
        const weekRes = soc.length ? 168 / soc.length : 0.25
        pairs = soc.map((value, i) => [i * weekRes, value])
        xMax = 168
        interval = 24
        xFormatter = (hour) =>
            hour >= 168 ? "" : `d${Math.round(hour / 24) + 1}`
    }
    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: { left: withNameRoom(52), right: 16, top: 14, bottom: 26 },
        tooltip: {
            ...tooltipBase(),
            formatter: (params: Array<{ value: [number, number] }>) => {
                const point = params[0]
                return `${uur(point.value[0])}: SOC ${Math.round(point.value[1] * 100)}%`
            },
        },
        xAxis: {
            type: "value",
            min: 0,
            max: xMax,
            interval,
            ...axisBase(),
            axisLabel: {
                color: cssVar("--lux-text-faint"),
                fontSize: chartFontSize(),
                formatter: xFormatter,
            },
        },
        yAxis: {
            type: "value",
            min: 0,
            max: 1,
            ...yUnit("SOC", 52),
            ...axisBase(),
            axisLabel: {
                color: cssVar("--lux-text-faint"),
                fontSize: chartFontSize(),
                formatter: (value: number) => `${Math.round(value * 100)}%`,
            },
        },
        series: [
            {
                name: t("chart.batteries.soc"),
                type: "line",
                showSymbol: false,
                sampling: "lttb",
                data: pairs,
                lineStyle: { width: 1.4, color: batt },
                areaStyle: { color: batt, opacity: 0.25 },
            },
        ],
    }
}

// Net grid load in the battery peak week: the net-power line plus the delivery/feed-in capacity envelope.
// Dashed = estimated, matching the other capacity charts.
export function batteryWeekLoadOption(
    week: BatteryWeek | undefined | null,
    caps?: NetLoadData,
) {
    const weekData = week || {}
    const net = cssVar("--dv-net")
    const cap = cssVar("--dv-cap")
    const deliveryKnown = caps?.deliveryCapacityKnown ?? false
    const feedinKnown = caps?.feedinCapacityKnown ?? false
    const deliveryLabel = t(
        deliveryKnown
            ? "chart.batteries.peakDelivery"
            : "chart.batteries.peakDeliveryEst",
    )
    const feedinLabel = t(
        feedinKnown
            ? "chart.batteries.peakFeedin"
            : "chart.batteries.peakFeedinEst",
    )
    // x-step per series from its length — slices always cover exactly 168 h, see batterySocOption.
    const toXY = (values: number[] | null | undefined) => {
        const safeValues = values || []
        const resolution = safeValues.length ? 168 / safeValues.length : 0.25
        return safeValues.map(
            (value, i) => [i * resolution, value] as [number, number],
        )
    }
    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: { left: withNameRoom(60), right: 16, top: 26, bottom: 26 },
        legend: {
            top: 0,
            textStyle: {
                color: cssVar("--lux-text-faint"),
                fontSize: chartFontSize(),
            },
        },
        tooltip: {
            ...tooltipBase(),
            valueFormatter: (value: number) => `${Math.round(value)} kW`,
        },
        xAxis: {
            type: "value",
            min: 0,
            max: 168,
            interval: 24,
            ...axisBase(),
            axisLabel: {
                color: cssVar("--lux-text-faint"),
                fontSize: chartFontSize(),
                formatter: (hour: number) =>
                    hour >= 168 ? "" : `d${Math.round(hour / 24) + 1}`,
            },
        },
        yAxis: { type: "value", ...yUnit("kW", 60), ...axisBase() },
        // Series order: the capacity envelope first, then the (thicker) net-power line on top.
        series: [
            {
                name: deliveryLabel,
                type: "line",
                showSymbol: false,
                data: toXY(weekData.deliveryCapacity_kW),
                lineStyle: {
                    width: 1,
                    color: cap,
                    type: deliveryKnown ? "solid" : "dashed",
                },
            },
            {
                name: feedinLabel,
                type: "line",
                showSymbol: false,
                data: toXY(weekData.feedinCapacity_kW),
                lineStyle: {
                    width: 1,
                    color: cap,
                    type: feedinKnown ? "solid" : "dashed",
                },
            },
            {
                name: t("chart.batteries.netPower"),
                type: "line",
                showSymbol: false,
                sampling: "lttb",
                data: toXY(weekData.balance_kW),
                lineStyle: { width: 2.2, color: net },
            },
        ],
    }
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

/** Monthly series (kg) for the selection: one carrier, or 'Totaal' for the sum across all carriers. */
export function co2MonthlyKg(
    co2: Co2Data | undefined | null,
    selected: Co2Selection,
): number[] {
    const carriers = co2?.carriers || []
    const sum = new Array<number>(12).fill(0)
    for (const carrier of carriers) {
        if (selected !== "Totaal" && carrier.carrier !== selected) {
            continue
        }
        const monthly = carrier.monthly_kg || []
        for (let i = 0; i < 12; i++) {
            sum[i] += monthly[i] ?? 0
        }
    }
    return sum
}

/** Year total (kg) for the selection — the KPI input, summed across months. */
export function co2TotalKg(
    co2: Co2Data | undefined | null,
    selected: Co2Selection,
): number {
    return co2MonthlyKg(co2, selected).reduce(
        (total, value) => total + value,
        0,
    )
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
                const total = rows.reduce((sum, row) => sum + row.value, 0)
                const head = `${months[params[0]?.dataIndex ?? 0]} - <b>${tonText(total)} ton</b>`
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
                data: Array.from(
                    { length: 12 },
                    (_, month) => (carrier.monthly_kg?.[month] ?? 0) / 1000,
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
        value: (carrier.total_kg ?? 0) / 1000,
        itemStyle: {
            color: cssVar(co2CarrierColorVar(carrier.carrier ?? "")),
            decal: decal(i),
        },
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
                `${point.name}: ${(point.value ?? 0).toLocaleString("nl-NL", { maximumFractionDigits: 1 })} ton (${point.percent ?? 0}%)`,
        },
        series: [
            {
                type: "pie",
                radius: ["38%", "72%"],
                center: ["50%", "52%"],
                label: {
                    color: cssVar("--lux-text"),
                    fontSize: chartFontSize(),
                    formatter: (point: { name?: string; percent?: number }) =>
                        `${point.name} ${point.percent ?? 0}%`,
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
}
/** The asset name in the active language; an unknown asset keeps its raw enum name. */
export function assetName(asset: string): string {
    const key = ASSET_NAME[asset]
    return key ? t(key) : asset
}

/**
 * Monthly series (euro) for the carrier selection: one carrier, or 'Totaal' for the sum across carriers.
 * Net = import − export per month.
 */
export function energyCostsMonthly(
    costs: EnergyCostsData | undefined | null,
    selected: string,
): { imp: number[]; exp: number[]; net: number[] } {
    const imp = new Array<number>(12).fill(0)
    const exp = new Array<number>(12).fill(0)
    for (const carrier of costs?.carriers || []) {
        if (selected !== "Totaal" && carrier.carrier !== selected) {
            continue
        }
        const monthlyImp = carrier.monthlyImport_eur || [],
            monthlyExp = carrier.monthlyExport_eur || []
        for (let i = 0; i < 12; i++) {
            imp[i] += monthlyImp[i] ?? 0
            exp[i] += monthlyExp[i] ?? 0
        }
    }
    return { imp, exp, net: imp.map((value, i) => value - exp[i]) }
}

/** Year totals (euro) for the selection — the KPI input, summed per series. */
export function energyCostsTotals(
    costs: EnergyCostsData | undefined | null,
    selected: string,
): { imp: number; exp: number; net: number } {
    const monthly = energyCostsMonthly(costs, selected)
    const sum = (values: number[]) =>
        values.reduce((total, value) => total + value, 0)
    return {
        imp: sum(monthly.imp),
        exp: sum(monthly.exp),
        net: sum(monthly.net),
    }
}

// Monthly energy costs: import-cost and export-revenue bars (rounded to 2 decimals) on a fixed scale, plus the
// net-cost line on its own symmetric axis (−max..max). Colours: import --dv-cat-1, export --dv-pv, net --dv-net
// (flips with the theme).
export function energyCostsOption(
    costs: EnergyCostsData | undefined | null,
    selected: string,
) {
    const monthly = energyCostsMonthly(costs, selected)
    const round2 = (value: number) => Math.round(value * 100) / 100
    const imp = monthly.imp.map(round2),
        exp = monthly.exp.map(round2),
        net = monthly.net.map(round2)
    let maxChart = 0
    for (let i = 0; i < 12; i++) {
        maxChart = Math.max(maxChart, monthly.imp[i], monthly.exp[i])
    }
    maxChart = maxChart * 1.2 + 1 // +1 avoids a [0,0] axis when the selected carrier is inactive
    const impColor = cssVar("--dv-cat-1")
    const expColor = cssVar("--dv-pv")
    const netColor = cssVar("--dv-net")
    const eur = (value: number) =>
        `€ ${value.toLocaleString("nl-NL", { maximumFractionDigits: 0 })}`
    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: {
            left: withNameRoom(64),
            right: withNameRoom(64),
            top: 26,
            bottom: 26,
        },
        legend: {
            top: 0,
            textStyle: {
                color: cssVar("--lux-text-faint"),
                fontSize: chartFontSize(),
            },
        },
        tooltip: {
            ...tooltipBase(),
            valueFormatter: (value: number) => eur(value),
        },
        xAxis: {
            type: "category",
            data: MONTHS,
            ...axisBase(),
            splitLine: { show: false },
        },
        yAxis: [
            {
                // bar axis: fixed scale
                type: "value",
                min: 0,
                max: maxChart,
                ...yUnit("€", 64),
                ...axisBase(),
                axisLabel: {
                    color: cssVar("--lux-text-faint"),
                    fontSize: chartFontSize(),
                    formatter: (value: number) =>
                        value.toLocaleString("nl-NL", {
                            maximumFractionDigits: 0,
                        }),
                },
            },
            {
                // net-cost line axis: symmetric −max..max
                type: "value",
                min: -maxChart,
                max: maxChart,
                ...yUnit(t("chart.axis.netEur"), 64),
                ...axisBase(),
                splitLine: { show: false },
                axisLabel: {
                    color: cssVar("--lux-text-faint"),
                    fontSize: chartFontSize(),
                    formatter: (value: number) =>
                        value.toLocaleString("nl-NL", {
                            maximumFractionDigits: 0,
                        }),
                },
            },
        ],
        series: [
            {
                name: "Importkosten",
                type: "bar",
                data: imp,
                itemStyle: { color: impColor, decal: decal(0) },
                barMaxWidth: 16,
            },
            {
                name: "Exportopbrengst",
                type: "bar",
                data: exp,
                itemStyle: { color: expColor, decal: decal(1) },
                barMaxWidth: 16,
            },
            {
                name: t("chart.series.netEnergyCosts"),
                type: "line",
                yAxisIndex: 1,
                data: net,
                showSymbol: true,
                symbolSize: 5,
                lineStyle: { width: 2, color: netColor },
                itemStyle: { color: netColor },
            },
        ],
    }
}

/**
 * CAPEX/OPEX KPIs for an asset selection or 'Totaal'. Per asset, its catalog lifetime; for 'Totaal', a fixed
 * 20-year lifetime so all totals cover the same period. Lifetime totals = yearly amount × lifetime.
 */
export function capexOpexKpis(
    costs: CapexOpexData | undefined | null,
    selected: string,
): {
    lifetime_yr: number
    capex_eurpyr: number
    opex_eurpyr: number
    capexTotal_eur: number
    opexTotal_eur: number
    combined_eurpyr: number
    combinedTotal_eur: number
} {
    let lifetime = 0,
        capex = 0,
        opex = 0
    for (const asset of costs?.assets || []) {
        if (selected !== "Totaal" && asset.asset !== selected) {
            continue
        }
        if ((asset.count ?? 0) > 0) {
            // only assets with count > 0 contribute and set the lifetime
            lifetime = asset.lifetime_yr ?? 0
            capex += asset.capex_eurpyr ?? 0
            opex += asset.opex_eurpyr ?? 0
        }
    }
    if (selected === "Totaal") {
        lifetime = 20
    } // fixed lifetime so totals share one period
    return {
        lifetime_yr: lifetime,
        capex_eurpyr: capex,
        opex_eurpyr: opex,
        capexTotal_eur: capex * lifetime,
        opexTotal_eur: opex * lifetime,
        combined_eurpyr: capex + opex,
        combinedTotal_eur: (capex + opex) * lifetime,
    }
}

// Monthly connection costs: 12 stacked bars with four components — physical and contract as yearly amount/12,
// transport and peak per month — on a fixed scale.
export function connectionCostsOption(
    connectionCosts: ConnectionCostsData | undefined | null,
) {
    const connectionCostsSafe = connectionCosts || {}
    const phys = new Array<number>(12).fill(
        connectionCostsSafe.monthlyPhysical_eur ?? 0,
    )
    const contract = new Array<number>(12).fill(
        connectionCostsSafe.monthlyContract_eur ?? 0,
    )
    const transport = Array.from(
        { length: 12 },
        (_, i) => connectionCostsSafe.monthlyTransport_eur?.[i] ?? 0,
    )
    const peak = Array.from(
        { length: 12 },
        (_, i) => connectionCostsSafe.monthlyPeak_eur?.[i] ?? 0,
    )
    let maxChart = 0
    for (let i = 0; i < 12; i++) {
        maxChart = Math.max(
            maxChart,
            phys[i] + contract[i] + transport[i] + peak[i],
        )
    }
    maxChart *= 1.2 // headroom
    const eur = (value: number) =>
        `€ ${value.toLocaleString("nl-NL", { maximumFractionDigits: 0 })}`
    const bar = (name: string, data: number[], token: string, i: number) => ({
        name,
        type: "bar",
        stack: "kosten",
        data: data.map((value) => Math.round(value * 100) / 100),
        itemStyle: { color: cssVar(token), decal: decal(i) },
        barMaxWidth: 22,
    })
    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: { left: withNameRoom(64), right: 16, top: 44, bottom: 26 },
        legend: {
            top: 0,
            textStyle: {
                color: cssVar("--lux-text-faint"),
                fontSize: chartFontSize(),
            },
        },
        tooltip: {
            ...tooltipBase(),
            valueFormatter: (value: number) => eur(value),
        },
        xAxis: {
            type: "category",
            data: MONTHS,
            ...axisBase(),
            splitLine: { show: false },
        },
        yAxis: {
            type: "value",
            min: 0,
            max: maxChart > 0 ? maxChart : 1,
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
            bar(t("chart.connCosts.physical"), phys, "--dv-cat-6", 0),
            bar(t("chart.connCosts.fixedContract"), contract, "--dv-cap", 1),
            bar(t("chart.connCosts.transport"), transport, "--dv-cat-4", 2),
            bar(t("chart.connCosts.monthlyPeak"), peak, "--dv-cat-1", 3),
        ],
    }
}

// Total cost distribution: the three yearly cost categories as a pie, values rounded to whole numbers.
export function totalCostsOption(total: TotalCostsData | undefined | null) {
    const totalSafe = total || {}
    const slices: Array<[string, number | null | undefined, string]> = [
        [t("chart.totalCosts.energy"), totalSafe.energy_eurpyr, "--dv-cat-1"],
        [
            t("common.gridConnectionCosts"),
            totalSafe.connection_eurpyr,
            "--dv-cat-6",
        ],
        ["CAPEX & OPEX", totalSafe.capexOpex_eurpyr, "--dv-cat-4"],
    ]
    const data = slices.map(([name, value, token], i) => ({
        name,
        value: Math.round(value ?? 0),
        itemStyle: { color: cssVar(token), decal: decal(i) },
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
                label: {
                    color: cssVar("--lux-text"),
                    fontSize: chartFontSize(),
                    formatter: (point: { name?: string; percent?: number }) =>
                        `${point.name} ${point.percent ?? 0}%`,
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

// Battery capacity display: unit scaling kWh (<1 MWh) / MWh / GWh (>1000 MWh), then rounding — >100 whole
// number, >10 one decimal, else two decimals.
export function batteryCapacityText(cap_MWh: number | null | undefined): {
    value: string
    unit: string
} {
    let amount = cap_MWh ?? 0
    let unit = "MWh"
    if (amount < 1) {
        unit = "kWh"
        amount = amount * 1000
    } else if (amount < 1000) {
        unit = "MWh"
    } else if (amount > 1000) {
        unit = "GWh"
        amount = amount / 1000
    }
    amount = Math.max(0, amount)
    const value =
        amount > 100
            ? String(Math.round(amount))
            : amount > 10
              ? amount.toFixed(1).replace(".", ",")
              : amount.toFixed(2).replace(".", ",")
    return { value, unit }
}

// ---- L5.5 maandweergave (ChartBalans) ---------------------------------------------------------------------------

// Monthly net-electricity balance: the year balance series (35,040 quarter-hour points) is aggregated
// client-side into 12 month buckets — feed-in (balance < 0) and offtake (balance >= 0) separately, in kWh,
// then /1000 to MWh. February is always 28 days; this does not account for leap years. Colours: feed-in
// --dv-batt (green), offtake --dv-cap (red), matching the year-balance envelope — meaning via position/legend,
// not colour alone.
const BALANS_MONTHS = monthsShort
export function monthlyBalanceBuckets(
    yearBalance_kW: number[] | null | undefined,
    timeStep_h: number,
): { export_MWh: number[]; import_MWh: number[] } {
    const balance = yearBalance_kW || []
    const resolution = timeStep_h > 0 ? timeStep_h : 0.25
    const daysPerMonth = [31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31]
    const exp = new Array<number>(12).fill(0)
    const imp = new Array<number>(12).fill(0)
    let stepsInPreviousMonths = 0
    for (let month = 0; month < 12; month++) {
        const stepsInThisMonth = Math.round(
            (daysPerMonth[month] * 24) / resolution,
        )
        for (
            let step = stepsInPreviousMonths;
            step < stepsInPreviousMonths + stepsInThisMonth;
            step++
        ) {
            const value = balance[step]
            if (value == null) {
                continue
            } // defensive guard for a partial run
            if (value < 0) {
                exp[month] += -value * resolution
            } else {
                imp[month] += value * resolution
            }
        }
        stepsInPreviousMonths += stepsInThisMonth
    }
    return {
        export_MWh: exp.map((value) => value / 1000),
        import_MWh: imp.map((value) => value / 1000),
    }
}

export function monthlyBalanceOption(
    yearBalance_kW: number[] | null | undefined,
    timeStep_h: number,
) {
    const monthly = monthlyBalanceBuckets(yearBalance_kW, timeStep_h)
    const green = cssVar("--dv-batt")
    const red = cssVar("--dv-cap")
    const mwh = (value: number) =>
        `${value.toLocaleString("nl-NL", { maximumFractionDigits: 0 })} MWh`
    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: { left: withNameRoom(60), right: 16, top: 28, bottom: 26 },
        legend: {
            top: 0,
            textStyle: {
                color: cssVar("--lux-text-faint"),
                fontSize: chartFontSize(),
            },
        },
        tooltip: {
            ...tooltipBase(),
            valueFormatter: (value: number) => mwh(value),
        },
        xAxis: {
            type: "category",
            data: BALANS_MONTHS(),
            ...axisBase(),
            splitLine: { show: false },
        },
        yAxis: {
            type: "value",
            min: 0,
            ...yUnit("MWh", 60),
            ...axisBase(),
            axisLabel: {
                color: cssVar("--lux-text-faint"),
                fontSize: chartFontSize(),
                formatter: (value: number) =>
                    value.toLocaleString("nl-NL", { maximumFractionDigits: 0 }),
            },
        },
        series: [
            {
                name: "teruglevering",
                type: "bar",
                data: monthly.export_MWh,
                itemStyle: { color: green, decal: decal(0) },
                barMaxWidth: 18,
            },
            {
                name: "afname",
                type: "bar",
                data: monthly.import_MWh,
                itemStyle: { color: red, decal: decal(1) },
                barMaxWidth: 18,
            },
        ],
    }
}

// ---- L5.5 apparaten-uitsplitsing (ChartProfielen) ---------------------------------------------------------------

/** One asset-flow entry from the serializer: its enum name plus the year total (MWh). */
export interface AssetFlow {
    category?: string
    integral_MWh?: number | null
    /** The category's YEAR series, at the resolution the engine kept it. Empty on a pre-year-profile payload. */
    series_kW?: number[] | null
    /** Hours per sample of `series_kW`: 0.25 for a full profile, 24 for daily averages. */
    resolution_h?: number | null
    /** `J_RapidRunData.storeTotalAssetFlows` — the engine stored the full profile, not daily averages. */
    full?: boolean
}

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
}
/** Token name for a category — exported so the legend swatch and the band read the same variable. */
export function assetFlowColorVar(category: string | undefined): string {
    return (category && ASSET_FLOW_TOKEN[category]) || "--dv-unknown"
}
/** Resolved colour for a category. `--dv-unknown` is the honest grey for a category nobody has coloured yet. */
export function assetFlowColor(category: string | undefined): string {
    return cssVar(assetFlowColorVar(category))
}

// The electrical asset-flow categories — only these appear in the electricity device breakdown.
const ASSET_FLOW_ELECTRIC: ReadonlySet<string> = new Set([
    "fixedConsumptionElectric_kW",
    "batteriesChargingPower_kW",
    "batteriesDischargingPower_kW",
    "CHPProductionElectric_kW",
    "electricHobConsumption_kW",
    "electrolyserElectricityConsumption_kW",
    "evChargingPower_kW",
    "heatPumpElectricityConsumption_kW",
    "pvProductionElectric_kW",
    "V2GPower_kW",
    "windProductionElectric_kW",
    "airConditionersElectricPower_kW",
    "hydrogenFuelCellProductionElectric_kW",
    "dieselGeneratorProductionElectric_kW",
    "methaneGeneratorProductionElectric_kW",
])

// The consumption-side flows — these go to the demand chart; the rest (generation/feed-in) goes to the supply chart.
const ASSET_FLOW_CONSUMPTION: ReadonlySet<string> = new Set([
    "fixedConsumptionElectric_kW",
    "batteriesChargingPower_kW",
    "districtHeatDelivery_kW",
    "electricHobConsumption_kW",
    "electrolyserElectricityConsumption_kW",
    "evChargingPower_kW",
    "heatPumpElectricityConsumption_kW",
    "airConditionersElectricPower_kW",
])

/** Are there electrical asset flows to break down? (Empty means no device detail is available.) */
export function hasAssetFlows(flows: AssetFlow[] | null | undefined): boolean {
    return (flows || []).some(
        (flow) => flow.category && ASSET_FLOW_ELECTRIC.has(flow.category),
    )
}

// Device breakdown: horizontal bars of the year total (MWh) per active electrical device, split into
// consumption and generation/feed-in. Category order follows the serializer's enum order. Two series keep the
// legend tidy; colours are --dv-cat-4 for consumption, --dv-pv for generation.
export function assetFlowsOption(flows: AssetFlow[] | null | undefined) {
    const electric = (flows || []).filter(
        (flow) => flow.category && ASSET_FLOW_ELECTRIC.has(flow.category),
    )
    const cats = electric.map((flow) => flow.category as string)
    const labels = cats.map((cat) => assetFlowLabel(cat))
    const consumeColor = cssVar("--dv-cat-4")
    const supplyColor = cssVar("--dv-pv")
    // yAxis category: bars run top-to-bottom in serializer order, so reverse the array — ECharts draws the
    // first category at the bottom.
    const idx = cats.map((_, i) => i).reverse()
    const yLabels = idx.map((i) => labels[i])
    const consumeData = idx.map((i) =>
        ASSET_FLOW_CONSUMPTION.has(cats[i])
            ? Math.abs(electric[i].integral_MWh ?? 0)
            : null,
    )
    const supplyData = idx.map((i) =>
        ASSET_FLOW_CONSUMPTION.has(cats[i])
            ? null
            : Math.abs(electric[i].integral_MWh ?? 0),
    )
    const mwh = (value: number) =>
        `${value.toLocaleString("nl-NL", { maximumFractionDigits: 0 })} MWh`
    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: { left: 8, right: 20, top: 28, bottom: 24, containLabel: true },
        legend: {
            top: 0,
            textStyle: {
                color: cssVar("--lux-text-faint"),
                fontSize: chartFontSize(),
            },
        },
        tooltip: {
            ...tooltipBase(),
            formatter: (
                params: Array<{
                    seriesName: string
                    value: number | null
                    axisValue: string
                }>,
            ) => {
                const point = params.find(
                    (candidate) => candidate.value != null,
                )
                return point
                    ? `${point.axisValue}<br/>${point.seriesName}: ${mwh(point.value as number)}`
                    : ""
            },
        },
        xAxis: {
            type: "value",
            min: 0,
            name: t("chart.axis.mwhPerYear"),
            nameLocation: "middle",
            nameGap: 26,
            nameTextStyle: {
                color: cssVar("--lux-text-faint"),
                fontSize: chartFontSize(),
            },
            ...axisBase(),
            axisLabel: {
                color: cssVar("--lux-text-faint"),
                fontSize: chartFontSize(),
                formatter: (value: number) =>
                    value.toLocaleString("nl-NL", { maximumFractionDigits: 0 }),
            },
        },
        yAxis: {
            type: "category",
            data: yLabels,
            ...axisBase(),
            splitLine: { show: false },
            axisLabel: {
                color: cssVar("--lux-text-faint"),
                fontSize: chartFontSize(),
            },
        },
        series: [
            {
                name: "verbruik",
                type: "bar",
                data: consumeData,
                itemStyle: { color: consumeColor, decal: decal(0) },
                barMaxWidth: 16,
            },
            {
                name: t("chart.series.supply"),
                type: "bar",
                data: supplyData,
                itemStyle: { color: supplyColor, decal: decal(1) },
                barMaxWidth: 16,
            },
        ],
    }
}

// ── THE YEAR PROFILE ─────────────────────────────────────────────────────────────────────────────────────────
// Consumption and production over the whole year, stacked per asset-flow category — the same categories the
// device-breakdown bars total up, drawn as a time series instead of one number each.
//
// WHERE THE RESOLUTION COMES FROM. `J_RapidRunData.storeTotalAssetFlows` decides how the engine kept these
// accumulators: 0.25 h (35 040 samples) when it is on, 24 h daily averages (365) when it is off. The payload
// carries both the flag (`full`) and the measured `resolution_h`, and this file draws whichever it is given.
// The ZOOM follows from that and nothing else: at 24 h there is no finer picture to zoom into, so the chart
// ships no time bar and the panel's zoom tool stays away. `yearFlowsZoomable` is that one decision, exported
// so the panel and the chart cannot disagree about it.

/** The categories one side of the year profile draws, in serializer (enum ordinal) order. */
export function yearFlowSeries(
    flows: AssetFlow[] | null | undefined,
    kind: "consumption" | "production",
): AssetFlow[] {
    const wantConsumption = kind === "consumption"
    return (flows || []).filter((flow) => {
        if (!flow.category || !ASSET_FLOW_ELECTRIC.has(flow.category)) {
            return false
        }
        if (ASSET_FLOW_CONSUMPTION.has(flow.category) !== wantConsumption) {
            return false
        }
        return (flow.series_kW?.length ?? 0) > 0
    })
}

/** Is there anything to draw for the year profile at all? (Either side counts.) */
export function hasYearFlows(flows: AssetFlow[] | null | undefined): boolean {
    return (
        yearFlowSeries(flows, "consumption").length > 0
        || yearFlowSeries(flows, "production").length > 0
    )
}

/**
 * May the reader zoom into the year profile? Only when EVERY series it draws is a full profile — a stack of
 * one full and one daily series has no common finer picture, and offering a zoom that cannot deliver one is
 * the lie this flag exists to prevent.
 */
export function yearFlowsZoomable(
    flows: AssetFlow[] | null | undefined,
): boolean {
    const all = [
        ...yearFlowSeries(flows, "consumption"),
        ...yearFlowSeries(flows, "production"),
    ]
    return all.length > 0 && all.every((flow) => flow.full === true)
}

export function storeTotalAssetFlows(
    flows: AssetFlow[] | null | undefined,
): boolean {
    const withSeries = (flows || []).filter(
        (flow) => (flow.series_kW?.length ?? 0) > 0,
    )
    if (withSeries.length === 0) {
        return true
    }
    return withSeries.every(
        (flow) =>
            flow.full === true
            || (flow.resolution_h != null && flow.resolution_h < 24),
    )
}

/** Hours per sample of the drawn series (they all share one, being one accumulator set). */
function yearFlowResolution(picked: AssetFlow[]): number {
    const resolution = picked.find(
        (flow) => (flow.resolution_h ?? 0) > 0,
    )?.resolution_h
    if (resolution && isFinite(resolution)) {
        return resolution
    }
    // No resolution on the wire (an older payload): measure it off the longest series against a 8760 h year.
    const longest = Math.max(
        ...picked.map((flow) => flow.series_kW?.length ?? 0),
        1,
    )
    return 8760 / longest
}

/** How many samples to collapse into one drawn point, given how wide a stretch is on screen. */
const YEAR_TARGET_POINTS = 2200
function yearBucket(
    samples: number,
    resolution: number,
    range?: { min: number; max: number } | null,
): number {
    // The bucket follows the ZOOM, not the data: at full-year view a quarter-hourly series is 35 040 samples
    // and is collapsed ~16:1, and as the reader narrows the time bar the same code hands back finer buckets
    // until, about a fortnight in, it is drawing the raw quarter-hours. That is what makes the zoom worth
    // offering — a fixed bucket would let you magnify a smooth line and never reach the profile underneath.
    const visible = range
        ? Math.max(1, Math.round((range.max - range.min) / resolution))
        : samples
    return Math.max(1, Math.ceil(visible / YEAR_TARGET_POINTS))
}

/**
 * Mean per bucket, NOT peak. On a stack the parts have to keep summing to the whole: taking each series'
 * own extreme inside a bucket would pick a different quarter-hour per series and draw a total that never
 * happened. (The net-balance year chart does take the extreme — it is one signed line, where preserving the
 * sign extreme is the point, and there is no total to break.)
 */
function bucketMean(
    source: readonly number[],
    bucket: number,
): Array<[number, number]> {
    if (bucket <= 1) {
        return source.map((value, i) => [i, value] as [number, number])
    }
    const out: Array<[number, number]> = []
    for (
        let bucketStart = 0;
        bucketStart < source.length;
        bucketStart += bucket
    ) {
        const bucketEnd = Math.min(bucketStart + bucket, source.length)
        let sum = 0
        for (
            let sampleIndex = bucketStart;
            sampleIndex < bucketEnd;
            sampleIndex++
        ) {
            sum += source[sampleIndex]
        }
        out.push([bucketStart, sum / (bucketEnd - bucketStart)])
    }
    return out
}

/**
 * One side of the year profile. `range` is the stretch the time bar is showing, in hours.
 *
 * `bar` says whether THIS panel draws the time bar, and that is the whole one-control rule:
 *  - `bar: true`  — the panel carries the slider, so its axis stays the whole year and the slider windows it.
 *    `range` then only picks the bucket, and the slider's own background keeps showing the whole year.
 *  - `bar: false` — the panel is a FOLLOWER of the other one's slider: no bar of its own, and `range` is the
 *    axis, so the two stacks are always over the same stretch of the year instead of drifting apart.
 * Consumptie/Productie used to give each of its two panels a bar; they moved independently and said different
 * things about the same year. The supply panel keeps the bar, the demand panel follows it.
 */
export function yearFlowsOption(
    flows: AssetFlow[] | null | undefined,
    kind: "consumption" | "production",
    range?: { min: number; max: number } | null,
    bar = true,
) {
    const picked = yearFlowSeries(flows, kind)
    const resolution = yearFlowResolution(picked)
    const samples = Math.max(
        ...picked.map((flow) => flow.series_kW?.length ?? 0),
        1,
    )
    const bucket = yearBucket(samples, resolution, range)
    const zoomable =
        bar && picked.length > 0 && picked.every((flow) => flow.full === true)
    const hours = samples * resolution
    const accent = cssVar("--lux-accent-fill")
    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: {
            left: withNameRoom(60),
            right: 16,
            top: 12,
            bottom: plotBottom(zoomable),
        },
        // The time bar exists only where there is something finer to reach — see the header note.
        dataZoom: zoomable
            ? [
                  {
                      type: "slider",
                      xAxisIndex: 0,
                      height: TIME_BAR_HEIGHT,
                      bottom: TIME_BAR_BOTTOM,
                      borderColor: cssVar("--lux-border"),
                      backgroundColor: "transparent",
                      fillerColor: accent + "22",
                      dataBackground: {
                          lineStyle: {
                              color: cssVar("--lux-border"),
                              width: 0.5,
                          },
                          areaStyle: { color: cssVar("--lux-surface-2") },
                      },
                      handleStyle: {
                          color: cssVar("--lux-surface-2"),
                          borderColor: cssVar("--lux-border-strong"),
                      },
                      labelFormatter: yearHandleLabel,
                      textStyle: {
                          color: cssVar("--lux-text-faint"),
                          fontSize: chartFontSize(),
                      },
                  },
                  {
                      type: "inside",
                      xAxisIndex: 0,
                      zoomOnMouseWheel: false,
                      moveOnMouseWheel: false,
                      moveOnMouseMove: true,
                  },
              ]
            : undefined,
        legend: { show: false },
        tooltip: {
            ...tooltipBase(),
            formatter: (
                params: Array<{ seriesName: string; value: [number, number] }>,
            ) => {
                const rows = params
                    .map((point) => ({
                        label: point.seriesName,
                        value: point.value?.[1] ?? 0,
                    }))
                    .filter((row) => Math.abs(row.value) >= 0.05)
                    .sort((a, b) => Math.abs(b.value) - Math.abs(a.value))
                const total = params.reduce(
                    (sum, point) => sum + (point.value?.[1] ?? 0),
                    0,
                )
                const when = params[0]?.value?.[0]
                const head = `${timeStamp(when ?? 0)} — <b>${Math.round(total)} kW</b>`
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
        // A follower has no bar to window it, so the WINDOW is its axis; the panel that owns the bar keeps the
        // whole year and lets the handles do the windowing. Both halves are handed the same `range`, so both
        // label to the same precision either way.
        xAxis: timeXAxis(
            !bar && range ? range.min : 0,
            !bar && range ? range.max : hours,
            range,
        ),
        yAxis: { type: "value", ...yUnit("kW", 60), ...axisBase() },
        series: picked.map((flow) => ({
            name: assetFlowLabel(flow.category as string),
            type: "line",
            stack: "flow",
            data: bucketMean(flow.series_kW || [], bucket).map(
                ([bucketStart, value]) =>
                    [bucketStart * resolution, Math.abs(value)] as [
                        number,
                        number,
                    ],
            ),
            showSymbol: false,
            lineStyle: { width: 0, opacity: 0 }, // fills only, same call as the per-connection stack
            areaStyle: { color: assetFlowColor(flow.category), opacity: 1 },
            emphasis: { focus: "series" },
        })),
    }
}

// ── THE WEEK AND DAY PROFILES, per device ───────────────────────────────────────────────────────────────────
// The same breakdown as the year profile, over a week slice or one of its days. The engine keeps its own week
// accumulators for these (am_assetFlowsSummerWeek_kW / ...WinterWeek...), and unlike the year pair they are
// ALWAYS 0.25 h over 168 h — `storeTotalAssetFlows` does not branch them — so there is no resolution question
// here and no zoom gate: a week slice is 672 samples, full stop.

/** The categories one side of a week profile draws, in serializer (enum ordinal) order. */
export function weekFlowSeries(
    week: WeekSlice | undefined | null,
    kind: "consumption" | "production",
): WeekFlow[] {
    const wantConsumption = kind === "consumption"
    return (week?.flows || []).filter((flow) => {
        if (!flow.category || !ASSET_FLOW_ELECTRIC.has(flow.category)) {
            return false
        }
        if (ASSET_FLOW_CONSUMPTION.has(flow.category) !== wantConsumption) {
            return false
        }
        return (flow.series_kW?.length ?? 0) > 0
    })
}

/**
 * Can this week slice be drawn per device at all? False on the static offline snapshot — it carries
 * `summerWeek`/`winterWeek` but no flows — which is exactly when the panel keeps the old aggregate curve.
 */
export function hasWeekFlows(week: WeekSlice | undefined | null): boolean {
    return (
        weekFlowSeries(week, "consumption").length > 0
        || weekFlowSeries(week, "production").length > 0
    )
}

/** The stacked body both the week and the day builder return; `xy` and the axis are the only difference. */
function stackedFlowOption(
    picked: readonly WeekFlow[],
    xy: (arr: number[] | null | undefined) => Array<[number, number]>,
    xAxis: Record<string, unknown>,
    stamp: (x: number) => string,
) {
    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: { left: withNameRoom(56), right: 16, top: 16, bottom: 26 },
        legend: { show: false },
        tooltip: {
            ...tooltipBase(),
            formatter: (
                params: Array<{ seriesName: string; value: [number, number] }>,
            ) => {
                const rows = params
                    .map((point) => ({
                        label: point.seriesName,
                        value: point.value?.[1] ?? 0,
                    }))
                    .filter((row) => Math.abs(row.value) >= 0.05)
                    .sort((a, b) => Math.abs(b.value) - Math.abs(a.value))
                const total = params.reduce(
                    (sum, point) => sum + (point.value?.[1] ?? 0),
                    0,
                )
                const head = `${stamp(params[0]?.value?.[0] ?? 0)} — <b>${Math.round(total)} kW</b>`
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
        xAxis,
        yAxis: { type: "value", ...yUnit("kW", 56), ...axisBase() },
        series: picked.map((flow) => ({
            name: assetFlowLabel(flow.category as string),
            type: "line",
            stack: "flow",
            data: xy(flow.series_kW).map(
                ([x, y]) => [x, Math.abs(y)] as [number, number],
            ),
            showSymbol: false,
            lineStyle: { width: 0, opacity: 0 }, // fills only, same call as the other two stacks
            areaStyle: { color: assetFlowColor(flow.category), opacity: 1 },
            emphasis: { focus: "series" },
        })),
    }
}

/**
 * THE AXIS OF A WINDOW CUT OUT OF THE YEAR, in HOURS OF THAT YEAR — not 0..168 with the start carried
 * alongside.
 *
 * These windows used to re-base their x to zero, which is fine while the labels only count ("d1..d7"): the
 * numbers mean nothing so their phase means nothing either. Dates are not like that. ECharts puts its ticks
 * on multiples of `interval` IN AXIS UNITS, so on a re-based axis a 24 h tick lands 24 h after whatever
 * quarter-hour the peak-week scan happened to start on — 21:00, say — and an 8 h tick lands on 05:00, 13:00,
 * 21:00, with float drift printing "10:59". Measured on the running chart before this: `do 16 jan 03:00,
 * 10:59, 18:59`. Counted from the START OF THE YEAR the same multiples are midnights and whole hours, so the
 * ticks fall where a reader expects to find them and the label needs no offset of its own.
 *
 * The series data is shifted to match (each builder adds `startHour` to its x), which also puts the shared
 * zoom window and ChartPanel's `natural` bounds in the same units as the year charts'.
 */
function windowAxis(
    startHour: number,
    hours: number,
    range?: { min: number; max: number } | null,
) {
    return timeXAxis(startHour, startHour + hours, range)
}
/** A week slice is always exactly 168 h — see the header note on the engine's week accumulators. */
const weekAxis = (
    startHour: number,
    range?: { min: number; max: number } | null,
) => windowAxis(startHour, 168, range)

/** Consumption or production over the week slice, stacked per device. */
export function weekFlowsOption(
    week: WeekSlice | undefined | null,
    kind: "consumption" | "production",
    startHour = 0,
    range?: { min: number; max: number } | null,
) {
    const resolution = 0.25
    return stackedFlowOption(
        weekFlowSeries(week, kind),
        (values) =>
            (values || []).map(
                (value, i) =>
                    [startHour + i * resolution, value] as [number, number],
            ),
        weekAxis(startHour, range),
        timeStamp,
    )
}

/** The same stack over one of the week's seven days — same slicing rule as weekDaySlice. */
export function dayFlowsOption(
    week: WeekSlice | undefined | null,
    dayIndex: number,
    kind: "consumption" | "production",
    startHour = 0,
    range?: { min: number; max: number } | null,
) {
    const picked = weekFlowSeries(week, kind).map((flow) => {
        const values = flow.series_kW || []
        const perDay = Math.max(1, Math.round(values.length / 7))
        const from = Math.max(0, Math.min(dayIndex, 6)) * perDay
        return { ...flow, series_kW: values.slice(from, from + perDay) }
    })
    const origin = dayOrigin(startHour, dayIndex)
    return stackedFlowOption(
        picked,
        (values) => dayXY(values, origin),
        dayAxis(origin, range),
        timeStamp,
    )
}

// ── GTO and gelijktijdigheid ─────────────────────────────────────────────────────────────────────────────────
// The engine serializes both at MODEL scope (`/results.gto` and `/results.gelijktijdigheid`), with the same
// keys as the coop block on `/coop` — one builder serves both scopes.

/** `/results.gto` payload shape. */
export interface GtoData {
    hasOriginalRun?: boolean
    scope?: string
    memberCount?: number
    gtoDelivery_kW?: number | null
    gtoFeedin_kW?: number | null
    peakIndividualDelivery_kW?: number | null
    peakIndividualFeedin_kW?: number | null
    peakCollectiveDelivery_kW?: number | null
    peakCollectiveFeedin_kW?: number | null
    contractedDelivery_kW?: number | null
    contractedFeedin_kW?: number | null
}

/** `/results.gelijktijdigheid` payload shape. */
export interface GelijktijdigheidData {
    productionTotal_MWh?: number | null
    import_MWh?: number | null
    export_MWh?: number | null
    totalCustomerDelivery_MWh?: number | null
    batteryPresent?: boolean
}

const num = (value: number | null | undefined): number =>
    typeof value === "number" && Number.isFinite(value) ? value : 0

/**
 * GTO: four quantities side by side, per direction (offtake / feed-in) — the group assignment (GTO), the sum
 * of individual peaks, the coincident peak, and the contracted capacity. The difference between the first two
 * IS the point of the chart: how much capacity is saved by contracting the connections as one group.
 */
export function gtoOption(gto: GtoData | null | undefined) {
    const gtoSafe = gto ?? {}
    const cats = [
        t("chart.gto.group"),
        t("chart.gto.sumIndividual"),
        t("chart.gto.coincidentPeak"),
        t("chart.gto.contracted"),
    ]
    const delivery = [
        num(gtoSafe.gtoDelivery_kW),
        num(gtoSafe.peakIndividualDelivery_kW),
        num(gtoSafe.peakCollectiveDelivery_kW),
        num(gtoSafe.contractedDelivery_kW),
    ]
    const feedin = [
        num(gtoSafe.gtoFeedin_kW),
        num(gtoSafe.peakIndividualFeedin_kW),
        num(gtoSafe.peakCollectiveFeedin_kW),
        num(gtoSafe.contractedFeedin_kW),
    ]
    const kw = (value: number) =>
        `${value.toLocaleString("nl-NL", { maximumFractionDigits: 1 })} kW`
    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: {
            left: Y_NAME_ROOM,
            right: 20,
            top: 30,
            bottom: 30,
            containLabel: true,
        },
        legend: {
            top: 0,
            textStyle: {
                color: cssVar("--lux-text-faint"),
                fontSize: chartFontSize(),
            },
        },
        tooltip: {
            ...tooltipBase(),
            formatter: (
                params: Array<{
                    seriesName: string
                    value: number
                    axisValue: string
                }>,
            ) =>
                `${params[0]?.axisValue ?? ""}<br/>`
                + params
                    .map((point) => `${point.seriesName}: ${kw(point.value)}`)
                    .join("<br/>"),
        },
        xAxis: {
            type: "category",
            data: cats,
            ...axisBase(),
            splitLine: { show: false },
            axisLabel: {
                color: cssVar("--lux-text-faint"),
                fontSize: chartFontSize(),
                interval: 0,
            },
        },
        yAxis: {
            type: "value",
            min: 0,
            ...yUnit(
                "kW",
                labelRoomFor(Math.max(...delivery, ...feedin), nlInt),
            ),
            ...axisBase(),
            axisLabel: {
                color: cssVar("--lux-text-faint"),
                fontSize: chartFontSize(),
                formatter: nlInt,
            },
        },
        series: [
            {
                name: "afname",
                type: "bar",
                data: delivery,
                itemStyle: { color: cssVar("--dv-cat-4"), decal: decal(0) },
                barMaxWidth: 40,
            },
            {
                name: "teruglevering",
                type: "bar",
                data: feedin,
                itemStyle: { color: cssVar("--dv-pv"), decal: decal(1) },
                barMaxWidth: 40,
            },
        ],
    }
}

/**
 * The year's electricity balance as bars — generation, import, export and customer delivery.
 * `totalCustomerDelivery_MWh` is genuinely 0 in this mode (its accumulator is only filled on the live-step
 * path, never on the rapid-run path), so it is shown with that explanation rather than hidden.
 */
export function gelijktijdigheidOption(
    gelijk: GelijktijdigheidData | null | undefined,
) {
    const gelijkSafe = gelijk ?? {}
    const rows = [
        {
            label: t("common.generation"),
            value: num(gelijkSafe.productionTotal_MWh),
            color: cssVar("--dv-pv"),
        },
        {
            label: t("common.import"),
            value: num(gelijkSafe.import_MWh),
            color: cssVar("--dv-cat-4"),
        },
        {
            label: t("common.export"),
            value: num(gelijkSafe.export_MWh),
            color: cssVar("--dv-cat-2"),
        },
        {
            label: t("chart.gelijk.customerDelivery"),
            value: num(gelijkSafe.totalCustomerDelivery_MWh),
            color: cssVar("--dv-cat-6"),
        },
    ]
    const mwh = (value: number) =>
        `${value.toLocaleString("nl-NL", { maximumFractionDigits: 0 })} MWh`
    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: {
            left: Y_NAME_ROOM,
            right: 20,
            top: 20,
            bottom: 24,
            containLabel: true,
        },
        tooltip: {
            ...tooltipBase(),
            formatter: (point: { name: string; value: number }) =>
                `${point.name}: ${mwh(point.value)}`,
        },
        xAxis: {
            type: "category",
            data: rows.map((row) => row.label),
            ...axisBase(),
            splitLine: { show: false },
            axisLabel: {
                color: cssVar("--lux-text-faint"),
                fontSize: chartFontSize(),
                interval: 0,
            },
        },
        yAxis: {
            type: "value",
            min: 0,
            ...yUnit(
                t("chart.axis.mwhPerYear"),
                labelRoomFor(Math.max(...rows.map((row) => row.value)), nlInt),
            ),
            ...axisBase(),
            axisLabel: {
                color: cssVar("--lux-text-faint"),
                fontSize: chartFontSize(),
                formatter: nlInt,
            },
        },
        series: [
            {
                type: "bar",
                barMaxWidth: 56,
                data: rows.map((row, i) => ({
                    value: row.value,
                    itemStyle: { color: row.color, decal: decal(i) },
                })),
            },
        ],
    }
}

/**
 * The reading that makes the GTO chart worth having: how many kW (and %) the group assignment saves versus
 * the sum of the individual peaks. Positive = a saving from coincidence.
 */
export function gtoSaving(gto: GtoData | null | undefined): {
    kW: number
    pct: number
} {
    const gtoSafe = gto ?? {}
    const individual = num(gtoSafe.peakIndividualDelivery_kW)
    const group = num(gtoSafe.gtoDelivery_kW)
    return {
        kW: individual - group,
        pct: individual > 0 ? (1 - group / individual) * 100 : 0,
    }
}

// ==============================================================================================================
// PROFIELEN and TOTALEN, as two thin re-readings of blocks the payload already carries (the week slices, and
// the sankey's per-carrier import/export totals) — neither needs a new engine call or serializer field.
// ==============================================================================================================

/**
 * PROFIELEN as the original splits it: not one chart with two lines, but TWO stacked charts — "Consumptie"
 * on top, "Productie" under it — over the same representative week `weekOption` plots as a pair. Same numbers,
 * same WeekSlice; only the split is new.
 * Shape, not colour, keeps them apart when they are read one under the other: productie draws solid,
 * consumptie dashed — exactly the convention weekOption already uses (DESIGN.md §0.3).
 */
export function weekSeriesOption(
    week: WeekSlice | undefined | null,
    kind: "consumption" | "production",
    startHour = 0,
    range?: { min: number; max: number } | null,
) {
    const isProd = kind === "production"
    const source = (isProd ? week?.production_kW : week?.consumption_kW) || []
    const points = source.map((value, i) => [startHour + i * 0.25, value])
    const color = cssVar(isProd ? "--dv-cat-1" : "--dv-cat-4")
    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: { left: withNameRoom(56), right: 16, top: 16, bottom: 26 },
        legend: { show: false },
        tooltip: {
            ...tooltipBase(),
            valueFormatter: (value: number) => `${Math.round(value)} kW`,
        },
        xAxis: weekAxis(startHour, range),
        yAxis: { type: "value", ...yUnit("kW", 56), ...axisBase() },
        series: [
            {
                name: isProd ? "productie" : "verbruik",
                type: "line",
                data: points,
                showSymbol: false,
                lineStyle: isProd
                    ? { width: 1.8, color }
                    : { width: 1.8, color, type: "dashed" },
                areaStyle: { color, opacity: 0.22 },
            },
        ],
    }
}

// ── PER-CONNECTION PROFILES ────────────────────────────────────────────────────────────────────────────────
// When the selection holds more than one grid connection, the engine builds an EnergyCoop and the profile
// charts draw ITS rapid-run data — one band, the group's. These two builders draw the same quantity as a
// STACK of the members' own contributions instead: same numbers, two readings. The parts sum to the whole by
// construction (`/results-data` reads both off the same per-connection accumulators, one pass), so the toggle
// never changes the total silhouette — only whether you can see who is inside it.

/** One member of the selection, with the week slice the panel already picked (summer or winter). */
export interface MemberSeries {
    readonly id: string
    /** what the legend prints — the owner's name where the engine has one */
    readonly label: string
    readonly week?: WeekSlice | null
}

/** The ten per-connection fills, by POSITION in the selection. See dataviz-tokens.css §7b. */
const GC_SLOTS = 10
/** Colour for a member at the given position. Beyond the tenth the hues repeat, which the reader asked for. */
function gcColor(index: number): string {
    return cssVar(`--dv-gc-${(index % GC_SLOTS) + 1}`)
}

/**
 * The stacked option both the week and the day view return. `xy` is the only difference between them, so it
 * is a parameter rather than a second copy of forty lines.
 *
 * No band edge: a hairline between stacked bands (the usual dataviz rule for a surface gap) backfires here — a
 * quarter-hourly profile is jagged, so the hairline becomes a bright zigzag that redraws every sample and
 * out-shouts the fills it was meant to separate. The ten distinct hues already give edge-to-edge separation
 * without a stroke; colour does the work alone.
 *
 * That also removes the only lap cue the CHART carried (the edge used to switch dash pattern past the tenth
 * member). ECharts has no texture for an area fill — `AreaStyleOption` is `color` + `opacity`, no `decal`, so
 * there is no second channel to move it to. Past ten members the hues therefore repeat with nothing on the
 * chart to tell lap 1 from lap 2; the LEGEND still does, by naming every band and hatching the repeated
 * swatches, and the stack order is fixed so a band's position identifies it.
 */
function stackedMembersOption(
    members: readonly MemberSeries[],
    kind: "consumption" | "production",
    xy: (arr: number[] | null | undefined) => Array<[number, number]>,
    xAxis: Record<string, unknown>,
) {
    const isProd = kind === "production"
    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: { left: withNameRoom(56), right: 16, top: 16, bottom: 26 },
        legend: { show: false },
        tooltip: {
            ...tooltipBase(),
            // Ten stacked bands would otherwise print ten rows over the chart. The total is the number the reader
            // came for; the members follow, largest first, and a long tail is counted rather than listed.
            formatter: (
                params: Array<{ seriesName: string; value: [number, number] }>,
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
                const total = params.reduce(
                    (sum, point) => sum + (point.value?.[1] ?? 0),
                    0,
                )
                const head = `<b>${Math.round(total)} kW</b> ${tf("rc.prof.split.tooltipTotal", { n: params.length })}`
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
        xAxis,
        yAxis: { type: "value", ...yUnit("kW", 56), ...axisBase() },
        series: members.map((member, i) => ({
            name: seriesName.member(member.id),
            type: "line",
            stack: "gc",
            data: xy(
                isProd
                    ? member.week?.production_kW
                    : member.week?.consumption_kW,
            ),
            showSymbol: false,
            lineStyle: { width: 0, opacity: 0 }, // see the note above: fills only, no band edge
            areaStyle: { color: gcColor(i), opacity: 1 },
            emphasis: { focus: "series" },
        })),
    }
}

/** Consumption or production over the week, stacked per connection. */
export function weekMembersOption(
    members: readonly MemberSeries[],
    kind: "consumption" | "production",
    startHour = 0,
    range?: { min: number; max: number } | null,
) {
    const xy = (values: number[] | null | undefined): Array<[number, number]> =>
        (values || []).map(
            (value, i) => [startHour + i * 0.25, value] as [number, number],
        )
    return stackedMembersOption(members, kind, xy, weekAxis(startHour, range))
}

/** The same stack over one of the week's seven days — the day-zoom counterpart, same slicing as daySeriesOption. */
export function dayMembersOption(
    members: readonly MemberSeries[],
    dayIndex: number,
    kind: "consumption" | "production",
    startHour = 0,
    range?: { min: number; max: number } | null,
) {
    const sliced = members.map((member) => ({
        ...member,
        week: weekDaySlice(member.week, dayIndex),
    }))
    const origin = dayOrigin(startHour, dayIndex)
    return stackedMembersOption(
        sliced,
        kind,
        (values) => dayXY(values, origin),
        dayAxis(origin, range),
    )
}

/** The carrier filter of TOTALEN's radio row 1 (Elektriciteit / Warmte / Alle energiedragers). */
export type TotalsCarrier = "ELECTRICITY" | "HEAT" | "ALL"

/** One legend row of TOTALEN: the carrier's name, its MWh and its share — the original prints all three. */
export interface CarrierTotalRow {
    readonly key: string
    readonly label: string
    readonly mwh: number
    readonly pct: number
    /** token name of the fill, so the panel's legend swatch and the bar segment read the same colour */
    readonly colorVar: string
    /** index into the DECAL table, so the legend swatch can repeat the bar's hatch (shape cue) */
    readonly decalIndex: number
}

// Order: Elektriciteit, Gas, Diesel & Benzine, Warmte, Waterstof. The first three use the measured totals-bar
// palette (--lux-total-*); Warmte and Waterstof have no measured counterpart, so they fall back to LUX's own
// series tokens.
const TOTALS_ORDER: ReadonlyArray<{
    key: string
    labelKey: LabelKey
    colorVar: string
    imp: keyof SankeyData
    exp?: keyof SankeyData
}> = [
    {
        key: "ELECTRICITY",
        labelKey: "carrier.electricity",
        colorVar: "--lux-total-electricity",
        imp: "importElectricity_MWh",
        exp: "exportElectricity_MWh",
    },
    {
        key: "METHANE",
        labelKey: "carrier.gas",
        colorVar: "--lux-total-gas",
        imp: "importMethane_MWh",
    },
    {
        key: "PETROLEUM_FUEL",
        labelKey: "carrier.fuel",
        colorVar: "--lux-total-fuel",
        imp: "importPetroleum_MWh",
    },
    {
        key: "HEAT",
        labelKey: "carrier.heat",
        colorVar: "--lux-series-gas",
        imp: "importHeat_MWh",
    },
    {
        key: "HYDROGEN",
        labelKey: "carrier.hydrogen",
        colorVar: "--lux-series-electrolyser",
        imp: "importHydrogen_MWh",
        exp: "exportHydrogen_MWh",
    },
]

/**
 * The import (or export) total per energy carrier over the year, with each carrier's share of that direction.
 * Source is the sankey block the payload already carries — the same numbers the Energiestromen diagram draws,
 * read as a table instead of as bands. Carriers with nothing in that direction are left out, exactly as the
 * original's legend does.
 */
export function carrierTotals(
    sankey: SankeyData | undefined | null,
    carrier: TotalsCarrier,
    dir: "import" | "export",
): CarrierTotalRow[] {
    const sankeySafe = sankey || {}
    const picked: Array<{
        key: string
        label: string
        mwh: number
        colorVar: string
        decalIndex: number
    }> = []
    TOTALS_ORDER.forEach((entry, i) => {
        if (carrier !== "ALL" && carrier !== entry.key) {
            return
        }
        const field = dir === "import" ? entry.imp : entry.exp
        if (!field) {
            return
        }
        const mwh = num(sankeySafe[field] as number | null | undefined)
        if (mwh <= 0) {
            return
        }
        picked.push({
            key: entry.key,
            label: t(entry.labelKey),
            mwh,
            colorVar: entry.colorVar,
            decalIndex: i,
        })
    })
    const total = picked.reduce((sum, row) => sum + row.mwh, 0)
    return picked.map((row) => ({
        ...row,
        pct: total > 0 ? (row.mwh / total) * 100 : 0,
    }))
}

/**
 * TOTALEN: import and export as two horizontal stacked bars, one segment per energy carrier. Every segment
 * carries a decal so the stack is readable without colour; the panel prints the carrier name, its MWh and its
 * % next to the bars.
 */
export function carrierTotalsOption(
    sankey: SankeyData | undefined | null,
    carrier: TotalsCarrier,
) {
    const imp = carrierTotals(sankey, carrier, "import")
    const exp = carrierTotals(sankey, carrier, "export")
    // ECharts stacks a category axis bottom-up, so listing Export first puts Import on the top row.
    const cats = ["Export", "Import"]
    const keys: string[] = []
    for (const row of [...imp, ...exp]) {
        if (!keys.includes(row.key)) {
            keys.push(row.key)
        }
    }
    const fmtMwh = (value: number) =>
        `${value.toLocaleString("nl-NL", { maximumFractionDigits: 0 })} MWh`
    const series = keys.map((key) => {
        const impRow = imp.find((row) => row.key === key)
        const expRow = exp.find((row) => row.key === key)
        const ref = impRow || expRow
        return {
            name: ref ? ref.label : key,
            type: "bar",
            stack: "totaal",
            barMaxWidth: 34,
            itemStyle: {
                color: cssVar(ref ? ref.colorVar : "--dv-base"),
                decal: decal(ref ? ref.decalIndex : 0),
            },
            data: [expRow ? expRow.mwh : 0, impRow ? impRow.mwh : 0],
        }
    })
    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: { left: 8, right: 24, top: 14, bottom: 24, containLabel: true },
        legend: { show: false },
        tooltip: {
            ...tooltipBase(),
            valueFormatter: (value: number) => fmtMwh(value),
        },
        xAxis: {
            type: "value",
            min: 0,
            name: t("chart.axis.mwhPerYear"),
            nameTextStyle: {
                color: cssVar("--lux-text-faint"),
                fontSize: chartFontSize(),
            },
            ...axisBase(),
            axisLabel: {
                color: cssVar("--lux-text-faint"),
                fontSize: chartFontSize(),
                formatter: (value: number) =>
                    value.toLocaleString("nl-NL", { maximumFractionDigits: 0 }),
            },
        },
        yAxis: {
            type: "category",
            data: cats,
            ...axisBase(),
            splitLine: { show: false },
        },
        series: series.length
            ? series
            : [{ type: "bar", barMaxWidth: 34, data: [0, 0] }],
    }
}

// ================================================================================================================
// TOTALEN's period splits (Zomer/Winter week · Dag/Nacht · Week/Weekend) and PROFIELEN's day resolution are
// pure client-side re-readings of `yearBalance_kW` — neither needs a new engine call or serializer field.
//
// Slicing and integrating `yearBalance_kW` reproduces the sankey's electricity import/export totals exactly,
// so a period slice is the same quantity over less time, not an estimate.
//
// The three period definitions are measured against the engine's own duration curves rather than chosen
// arbitrarily, and match them exactly on both datasets:
//   DAY        hour-of-day in (6, 18] is day, else night — checked against netLoad.daytime/nighttime
//   WEEKEND    Saturday+Sunday, with 1 January = Wednesday — checked against netLoad.weekday/weekend
//   PEAK WEEK  the 672 quarter-hours around the year's extreme, clamped to the year: winter around the
//              maximum (highest offtake), summer around the minimum (highest feed-in) — checked against
//              netLoad.winter/summer
//
// Scope: electricity only. Gas, diesel & petrol, heat and hydrogen have year totals, monthly amounts and
// monthly CO2 figures but no time series at any resolution, so there is nothing to slice for those carriers —
// the panel shows "not yet built" there instead of fabricating a split.
// ================================================================================================================

/** TOTALEN's period-split choice (radio row 2). */
export type TotalsPeriod = "jaar" | "zomerwinter" | "dagnacht" | "weekweekend"

/** One period group of the split: what was summed, and how much import/export it held. */
export interface PeriodBucket {
    readonly key: string
    /** group name on the axis and in the legend */
    readonly label: string
    /** what exactly was summed, in words — the panel puts this under the chart */
    readonly note: string
    readonly import_MWh: number
    readonly export_MWh: number
    /** share of the YEAR import/export (%), so "how big is this slice" is readable */
    readonly importPct: number
    readonly exportPct: number
    /** how many quarter-hours the group holds, and the hour span that is */
    readonly samples: number
    readonly hours: number
}

// Hour-of-day (6, 18] is day; 1 January = Wednesday.
export const DAY_FROM_H = 6
export const DAY_TO_H = 18
export const JAN1_DOW = 2 // 0 = Monday
export const WEEKEND_FROM_DOW = 5 // Saturday

/**
 * The start index of the peak week: the 7×24 h window around the year's extreme, clamped to the year. `dir` =
 * 'delivery' centres on the maximum (highest offtake), 'feedin' on the minimum (highest feed-in). Returns null
 * if the series doesn't hold a full week.
 */
export function peakWeekStartIndex(
    yearBalance_kW: number[] | null | undefined,
    timeStep_h: number,
    dir: "delivery" | "feedin",
): number | null {
    const balance = yearBalance_kW || []
    const resolution = timeStep_h > 0 ? timeStep_h : 0.25
    const week = Math.round(168 / resolution)
    if (balance.length < week) {
        return null
    }
    let best = 0
    for (let i = 1; i < balance.length; i++) {
        const value = balance[i]
        if (!isFinite(value)) {
            continue
        }
        if (
            dir === "delivery" ? value > balance[best] : value < balance[best]
        ) {
            best = i
        }
    }
    return Math.max(
        0,
        Math.min(best - Math.round(week / 2), balance.length - week),
    )
}

/** The absolute index of the start of day `dayIndex` (0-based) in the peak week. */
export function peakWeekDayStartIndex(
    yearBalance_kW: number[] | null | undefined,
    timeStep_h: number,
    dir: "delivery" | "feedin",
    dayIndex: number,
): number | null {
    const start = peakWeekStartIndex(yearBalance_kW, timeStep_h, dir)
    if (start == null) {
        return null
    }
    const resolution = timeStep_h > 0 ? timeStep_h : 0.25
    const perDay = Math.round(24 / resolution)
    return start + Math.max(0, Math.min(dayIndex, 6)) * perDay
}

/** Import/export (MWh) of the net balance over a half-open index window. */
function balanceWindow(
    balance: number[],
    from: number,
    to: number,
    resolution: number,
): { import_MWh: number; export_MWh: number; samples: number } {
    let imp = 0,
        exp = 0,
        count = 0
    const end = Math.min(to, balance.length)
    for (let i = Math.max(0, from); i < end; i++) {
        const value = balance[i]
        if (value == null || !isFinite(value)) {
            continue
        }
        if (value > 0) {
            imp += value
        } else {
            exp -= value
        }
        count++
    }
    return {
        import_MWh: (imp * resolution) / 1000,
        export_MWh: (exp * resolution) / 1000,
        samples: count,
    }
}

/** Import/export (MWh) over the quarter-hours for which `keep(i)` is true. */
function balanceMask(
    balance: number[],
    resolution: number,
    keep: (i: number) => boolean,
): { import_MWh: number; export_MWh: number; samples: number } {
    let imp = 0,
        exp = 0,
        count = 0
    for (let i = 0; i < balance.length; i++) {
        const value = balance[i]
        if (value == null || !isFinite(value) || !keep(i)) {
            continue
        }
        if (value > 0) {
            imp += value
        } else {
            exp -= value
        }
        count++
    }
    return {
        import_MWh: (imp * resolution) / 1000,
        export_MWh: (exp * resolution) / 1000,
        samples: count,
    }
}

/**
 * The period groups of TOTALEN for electricity, sliced from `yearBalance_kW`.
 *
 * Returns an empty list when the series can't support the split, so the panel shows "not yet built" rather
 * than a half-formed number:
 *   • zomerwinter  needs at least one full week of quarter-hours
 *   • dagnacht     needs whole days (otherwise the hour-of-day rule would shift)
 *   • weekweekend  needs exactly a 365-day year, since the weekend rule is pinned to that calendar
 *                  (1 January = Wednesday)
 */
export function electricityPeriodBuckets(
    yearBalance_kW: number[] | null | undefined,
    timeStep_h: number,
    period: TotalsPeriod,
): PeriodBucket[] {
    const balance = yearBalance_kW || []
    const resolution = timeStep_h > 0 ? timeStep_h : 0.25
    const perDay = Math.round(24 / resolution)
    const week = 7 * perDay
    if (balance.length < 1 || perDay < 1) {
        return []
    }

    const year = balanceWindow(balance, 0, balance.length, resolution)
    const pack = (
        key: string,
        label: string,
        note: string,
        totals: { import_MWh: number; export_MWh: number; samples: number },
    ): PeriodBucket => ({
        key,
        label,
        note,
        import_MWh: totals.import_MWh,
        export_MWh: totals.export_MWh,
        importPct:
            year.import_MWh > 0
                ? (totals.import_MWh / year.import_MWh) * 100
                : 0,
        exportPct:
            year.export_MWh > 0
                ? (totals.export_MWh / year.export_MWh) * 100
                : 0,
        samples: totals.samples,
        hours: totals.samples * resolution,
    })

    if (period === "jaar") {
        return [pack("jaar", t("common.year"), t("period.year.note"), year)]
    }

    if (period === "zomerwinter") {
        if (balance.length < week) {
            return []
        }
        const summerStart = peakWeekStartIndex(balance, resolution, "feedin")
        const winterStart = peakWeekStartIndex(balance, resolution, "delivery")
        if (summerStart == null || winterStart == null) {
            return []
        }
        return [
            pack(
                "zomer",
                t("common.summerWeek"),
                t("period.summerWeek.note"),
                balanceWindow(
                    balance,
                    summerStart,
                    summerStart + week,
                    resolution,
                ),
            ),
            pack(
                "winter",
                t("common.winterWeek"),
                t("period.winterWeek.note"),
                balanceWindow(
                    balance,
                    winterStart,
                    winterStart + week,
                    resolution,
                ),
            ),
        ]
    }

    if (period === "dagnacht") {
        if (balance.length % perDay !== 0) {
            return []
        } // not whole days -> the hour-of-day rule would shift
        const isDay = (i: number): boolean => {
            const hour = (i % perDay) * resolution
            return hour > DAY_FROM_H && hour <= DAY_TO_H
        }
        return [
            pack(
                "dag",
                t("common.day"),
                t("period.day.note"),
                balanceMask(balance, resolution, isDay),
            ),
            pack(
                "nacht",
                t("common.night"),
                t("period.night.note"),
                balanceMask(balance, resolution, (i) => !isDay(i)),
            ),
        ]
    }

    // weekweekend
    if (balance.length !== 365 * perDay) {
        return []
    } // the weekend rule is pinned to this year's calendar
    const isWeekend = (i: number): boolean =>
        (Math.floor(i / perDay) + JAN1_DOW) % 7 >= WEEKEND_FROM_DOW
    return [
        pack(
            "weekdagen",
            t("common.weekdays"),
            t("period.weekdays.note"),
            balanceMask(balance, resolution, (i) => !isWeekend(i)),
        ),
        pack(
            "weekend",
            t("common.weekend"),
            t("period.weekend.note"),
            balanceMask(balance, resolution, isWeekend),
        ),
    ]
}

/**
 * The split as horizontal bars: each period group gets an Import and an Export bar with the MWh/% legend next
 * to it. Import and Export sit on their own axis rows, so the axis text carries the difference; each also
 * gets its own hatch (decal 0 vs 1). Colour carries nothing here — the carrier is the same throughout
 * (electricity).
 */
export function periodSplitOption(buckets: readonly PeriodBucket[]) {
    const rows: Array<{ cat: string; dir: "import" | "export"; mwh: number }> =
        []
    for (const bucket of buckets) {
        rows.push({
            cat: `${bucket.label} · Import`,
            dir: "import",
            mwh: bucket.import_MWh,
        })
        rows.push({
            cat: `${bucket.label} · Export`,
            dir: "export",
            mwh: bucket.export_MWh,
        })
    }
    const shown = rows.slice().reverse() // ECharts fills a category axis from the bottom up
    const color = cssVar("--lux-total-electricity")
    const fmtMwh = (value: number) =>
        `${value.toLocaleString("nl-NL", { maximumFractionDigits: 0 })} MWh`
    const bar = (
        name: string,
        dir: "import" | "export",
        decalIndex: number,
    ) => ({
        name,
        type: "bar",
        stack: "periode",
        barMaxWidth: 22,
        itemStyle: { color, decal: decal(decalIndex) },
        data: shown.map((row) => (row.dir === dir ? row.mwh : null)),
    })
    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: { left: 8, right: 24, top: 26, bottom: 26, containLabel: true },
        legend: {
            top: 0,
            textStyle: {
                color: cssVar("--lux-text-faint"),
                fontSize: chartFontSize(),
            },
        },
        tooltip: {
            ...tooltipBase(),
            valueFormatter: (value: number) => fmtMwh(value),
        },
        xAxis: {
            type: "value",
            min: 0,
            name: "MWh",
            nameTextStyle: {
                color: cssVar("--lux-text-faint"),
                fontSize: chartFontSize(),
            },
            ...axisBase(),
            axisLabel: {
                color: cssVar("--lux-text-faint"),
                fontSize: chartFontSize(),
                formatter: (value: number) =>
                    value.toLocaleString("nl-NL", { maximumFractionDigits: 0 }),
            },
        },
        yAxis: {
            type: "category",
            data: shown.map((row) => row.cat),
            ...axisBase(),
            splitLine: { show: false },
        },
        series: [bar("Import", "import", 0), bar("Export", "export", 1)],
    }
}

// ---- PROFIELEN day resolution -----------------------------------------------------------------------------------
// A week slice is 7 equal days (672 quarter-hours = 7×96), so pulling out one day is pure re-indexing: no
// interpolation, no aggregation, the same quarter-hour values.

/** One day (0-based, clamped to 0..6) from a 7-day week slice. Pure re-indexing. */
export function weekDaySlice(
    week: WeekSlice | undefined | null,
    dayIndex: number,
): WeekSlice {
    const production = week?.production_kW || []
    const consumption = week?.consumption_kW || []
    const len = Math.max(production.length, consumption.length)
    const perDay = Math.max(1, Math.round(len / 7))
    const from = Math.max(0, Math.min(dayIndex, 6)) * perDay
    const to = from + perDay
    return {
        production_kW: production.slice(from, to),
        consumption_kW: consumption.slice(from, to),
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

/** Which hour of the year day `dayIndex` of a week slice starts at. Same clamp as weekDaySlice. */
function dayOrigin(weekStartHour: number, dayIndex: number): number {
    return weekStartHour + Math.max(0, Math.min(dayIndex, 6)) * 24
}

/**
 * x-step from the series length: a day slice always covers exactly 24 h, so 24/length is the true resolution.
 * `origin` is the hour of the year this day starts at — see windowAxis; 0 for callers that don't know it.
 */
function dayXY(
    values: number[] | null | undefined,
    origin = 0,
): Array<[number, number]> {
    const safeValues = values || []
    const resolution = safeValues.length ? 24 / safeValues.length : 0.25
    return safeValues.map(
        (value, i) => [origin + i * resolution, value] as [number, number],
    )
}

/** Production vs. consumption over one day — the day counterpart of weekOption, same shape convention. */
export function dayOption(
    week: WeekSlice | undefined | null,
    dayIndex: number,
) {
    const slice = weekDaySlice(week, dayIndex)
    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: { left: withNameRoom(56), right: 16, top: 16, bottom: 26 },
        legend: { show: false },
        tooltip: {
            ...tooltipBase(),
            valueFormatter: (value: number) => `${Math.round(value)} kW`,
        },
        xAxis: dayAxis(),
        yAxis: { type: "value", ...yUnit("kW", 56), ...axisBase() },
        series: [
            {
                name: "productie",
                type: "line",
                data: dayXY(slice.production_kW),
                showSymbol: false,
                lineStyle: { width: 1.8, color: cssVar("--dv-cat-1") },
            },
            {
                name: "verbruik",
                type: "line",
                data: dayXY(slice.consumption_kW),
                showSymbol: false,
                lineStyle: {
                    width: 1.8,
                    color: cssVar("--dv-cat-4"),
                    type: "dashed",
                },
            },
        ],
    }
}

/** One series over one day — the day counterpart of weekSeriesOption (Consumptie on top, Productie below). */
export function daySeriesOption(
    week: WeekSlice | undefined | null,
    dayIndex: number,
    kind: "consumption" | "production",
    startHour = 0,
    range?: { min: number; max: number } | null,
) {
    const isProd = kind === "production"
    const slice = weekDaySlice(week, dayIndex)
    const color = cssVar(isProd ? "--dv-cat-1" : "--dv-cat-4")
    const origin = dayOrigin(startHour, dayIndex)
    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: { left: withNameRoom(56), right: 16, top: 16, bottom: 26 },
        legend: { show: false },
        tooltip: {
            ...tooltipBase(),
            valueFormatter: (value: number) => `${Math.round(value)} kW`,
        },
        xAxis: dayAxis(origin, range),
        yAxis: { type: "value", ...yUnit("kW", 56), ...axisBase() },
        series: [
            {
                name: isProd ? "productie" : "verbruik",
                type: "line",
                data: dayXY(
                    isProd ? slice.production_kW : slice.consumption_kW,
                    origin,
                ),
                showSymbol: false,
                lineStyle: isProd
                    ? { width: 1.8, color }
                    : { width: 1.8, color, type: "dashed" },
                areaStyle: { color, opacity: 0.22 },
            },
        ],
    }
}

export function windowBalanceOption(
    yearBalance_kW: number[] | null | undefined,
    timeStep_h: number,
    startIndex: number,
    samples: number,
    caps?: NetLoadData,
    range?: { min: number; max: number } | null,
) {
    const balance = yearBalance_kW || []
    const resolution = timeStep_h > 0 ? timeStep_h : 0.25
    const from = Math.max(
        0,
        Math.min(startIndex, Math.max(0, balance.length - samples)),
    )
    const slice = balance.slice(from, from + samples)
    const hours = slice.length * resolution
    // Where this window starts in the year. `from` is an absolute index into the year balance, so both the axis
    // and the points can be counted in hours of the year and name real dates, instead of counting "d1..d7" from
    // the left edge of whatever week the peak scan picked.
    const startHour = from * resolution
    const points = withZeroCrossings(
        slice.map(
            (value, i) =>
                [startHour + i * resolution, value] as [number, number],
        ),
    )
    const netSeries = netLineSeries(points, 1.2)
    const netName = netSeries.name
    const green = cssVar("--dv-batt")
    const red = cssVar("--dv-cap")
    const isDay = hours <= 24.01
    const xAxis = isDay
        ? dayAxis(startHour, range)
        : windowAxis(startHour, hours, range)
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
        tooltip: {
            ...tooltipBase(),
            formatter: (
                params: Array<{ seriesName?: string; value: [number, number] }>,
            ) => {
                const kW = netAt(params, netName)
                return `${timeStamp(params[0].value[0])}<br/>${Math.round(kW)} kW (${t(kW < 0 ? "common.feedin" : "common.offtake")})`
            },
        },
        xAxis,
        yAxis: { type: "value", ...yUnit("kW", 60), ...axisBase() },
        series: [
            {
                name: seriesName.feedin(),
                type: "line",
                showSymbol: false,
                data: points.map(([x, y]) => [x, Math.min(y, 0)]),
                lineStyle: { width: 0.8, color: green },
                areaStyle: { color: green, opacity: 0.55 },
            },
            {
                name: seriesName.offtake(),
                type: "line",
                showSymbol: false,
                data: points.map(([x, y]) => [x, Math.max(y, 0)]),
                lineStyle: { width: 0.8, color: red },
                areaStyle: { color: red, opacity: 0.5 },
            },
            netSeries,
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

/**
 * One day from the net-electricity balance, from an absolute quarter-hour index. Same sign convention as the
 * year balance: below zero = feed-in, above zero = offtake, meaning via position + tooltip text, not colour.
 */
export function dayBalanceOption(
    yearBalance_kW: number[] | null | undefined,
    timeStep_h: number,
    startIndex: number,
) {
    const balance = yearBalance_kW || []
    const resolution = timeStep_h > 0 ? timeStep_h : 0.25
    const perDay = Math.round(24 / resolution)
    const from = Math.max(
        0,
        Math.min(startIndex, Math.max(0, balance.length - perDay)),
    )
    const points = dayXY(balance.slice(from, from + perDay))
    const green = cssVar("--dv-batt")
    const red = cssVar("--dv-cap")
    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: { left: withNameRoom(60), right: 16, top: 16, bottom: 26 },
        legend: { show: false },
        tooltip: {
            ...tooltipBase(),
            formatter: (params: Array<{ value: [number, number] }>) => {
                const hour = params[0].value[0]
                // both series are clamped; the non-zero one is the true value at this quarter-hour
                const kW = params.reduce(
                    (acc, point) =>
                        Math.abs(point.value[1]) > Math.abs(acc)
                            ? point.value[1]
                            : acc,
                    0,
                )
                const hourStr = String(Math.floor(hour)).padStart(2, "0")
                const minuteStr = String(Math.round((hour % 1) * 60)).padStart(
                    2,
                    "0",
                )
                return `${hourStr}:${minuteStr}<br/>${Math.round(kW)} kW (${kW < 0 ? "teruglevering" : "afname"})`
            },
        },
        xAxis: dayAxis(),
        yAxis: { type: "value", ...yUnit("kW", 60), ...axisBase() },
        series: [
            {
                name: "teruglevering",
                type: "line",
                showSymbol: false,
                data: points.map(([x, y]) => [x, Math.min(y, 0)]),
                lineStyle: { width: 0.8, color: green },
                areaStyle: { color: green, opacity: 0.55 },
                markLine: {
                    symbol: "none",
                    silent: true,
                    lineStyle: {
                        color: cssVar("--lux-border-strong"),
                        width: 1,
                    },
                    data: [{ yAxis: 0 }],
                    label: { show: false },
                },
            },
            {
                name: "afname",
                type: "line",
                showSymbol: false,
                data: points.map(([x, y]) => [x, Math.max(y, 0)]),
                lineStyle: { width: 0.8, color: red },
                areaStyle: { color: red, opacity: 0.5 },
            },
        ],
    }
}
