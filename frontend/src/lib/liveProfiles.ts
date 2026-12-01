// PERIODE LIVE OF PROFIELEN: what the chart asks the server's live stream for, the points it keeps for the
// window on screen, and the pictures drawn from them.
//
// The stream (`QUERY /live/data`) brings the model's own series after every tick: per device, per carrier, or
// per connection of a group. Which series a picture needs is chosen here. Which stack a device goes in is the
// device's own side on the shared list, and the total at the top of a stack comes with every event
// (`sideTotal_kW`). Nothing is worked out from the points: they are kept, at most a week and a day of them, and
// drawn.

import {
    AssetFlowCategory,
    AssetFlowSide,
    Direction,
    EnergyCarrier,
    EnergyTotal,
    LiveDataScope,
    TimeSeriesMeta,
    createLiveDataRequest,
    liveEventTimeStamp,
    liveEventTimeStep,
    type LiveDataEvent,
    type LiveDataRequest,
} from "lux-shared"
import {
    AXIS_STEPS_H,
    FADE_ON_FOCUS,
    HOVER_READS_ONLY,
    assetFlowColorVar,
    assetFlowLabel,
    axisBase,
    balanceOption,
    carrierColorVar,
    chartTextStyle,
    dowShort,
    ecName,
    energyTotalColorVar,
    energyTotalLabel,
    monthsShort,
    seriesName,
    timeAxis,
    tooltipBase,
    withNameRoom,
    yUnit,
    niceYRange,
    type NetLoadData,
    type YRange,
} from "./charts.js"
import { cssVar } from "./format.js"
import { SIM_TIMEZONE } from "./map/liveClock.svelte.js"
import type { ScopeView } from "./resultsUi.js"

export type LivePage = "consprod" | "imexp"
export type LiveWindow = "week" | "day"
type LiveSide = "consumption" | "production" | "net"

export const WINDOW: Readonly<Record<LiveWindow, Temporal.Duration>> = {
    week: Temporal.Duration.from({ hours: 168 }),
    day: Temporal.Duration.from({ hours: 24 }),
}
/**
 * The points kept reach this much further back than a week. The picture ends a little behind the newest point
 * (see liveStream), by more simulated time the faster the simulation runs; with only a week kept, its left end
 * then showed an empty strip.
 */
const KEPT_BEYOND_WEEK = Temporal.Duration.from({ hours: 24 })

export const timesOf = (
    step: Temporal.Duration,
    count: number,
): Temporal.Duration =>
    Temporal.Duration.from({
        milliseconds: Math.round(step.total({ unit: "milliseconds" }) * count),
    })

export const stepsBetween = (
    from: Temporal.Instant,
    to: Temporal.Instant,
    step: Temporal.Duration,
): number =>
    to.since(from).total({ unit: "milliseconds" })
    / step.total({ unit: "milliseconds" })

// ---- what the stream is asked for ---------------------------------------------------------------------------

/**
 * The stream of the selection on screen. A group that stands in the model (an energy hub, a map filter, a selected
 * building) streams its own live data, which starts with the past week of its connections.
 */
export function liveScopeOf(
    scope: ScopeView | null | undefined,
): LiveDataScope | null {
    switch (scope?.kind ?? "model") {
        case "model":
            return new LiveDataScope.Model()
        case "gc":
            return scope?.id
                ? new LiveDataScope.GridConnectionScope(scope.id)
                : null
        case "node":
            return scope?.id ? new LiveDataScope.GridNodeScope(scope.id) : null
        case "coop":
            return scope?.id
                ? new LiveDataScope.CoopScope(scope.id)
                : null
        default:
            return null
    }
}

const ELECTRIC_DEVICES = AssetFlowCategory.values().filter(
    (device) => device.carrier === EnergyCarrier.ELECTRICITY,
)

const isGroup = (scope: LiveDataScope): boolean =>
    scope instanceof LiveDataScope.CoopScope

/**
 * The series one picture needs. A transformer only has its load, on both pages. Every carrier together is the
 * final energy used and the primary energy produced, or on Import/Export what each carrier brings in and sends
 * out. Otherwise Import/Export is electricity's net line.
 *
 * Split per connection, a group sends each connection's own part of the same picture instead: its devices summed
 * per side, its final energy and primary production, or its own net line. Import and export of every carrier are
 * not split.
 */
export function liveRequestOf(
    scope: LiveDataScope,
    page: LivePage,
    carrier: string,
    split: boolean,
): LiveDataRequest {
    if (scope instanceof LiveDataScope.GridNodeScope) {
        return createLiveDataRequest({
            scope,
            directions: [Direction.NET_LOAD],
        })
    }
    const perGridConnection = split && isGroup(scope)
    if (carrier === "ALL") {
        return page === "imexp"
            ? createLiveDataRequest({
                  scope,
                  directions: [Direction.IMPORT, Direction.EXPORT],
                  energyCarriers: EnergyCarrier.values(),
              })
            : createLiveDataRequest({
                  scope,
                  energyTotals: EnergyTotal.values(),
                  perGridConnection,
              })
    }
    if (page === "imexp") {
        return createLiveDataRequest({
            scope,
            directions: [Direction.NET_LOAD],
            energyCarriers: [EnergyCarrier.ELECTRICITY],
            perGridConnection,
        })
    }
    return createLiveDataRequest({
        scope,
        assetFlowCategories:
            carrier === "HEAT" ? AssetFlowCategory.HEAT_DEVICES : ELECTRIC_DEVICES,
        perGridConnection,
    })
}

// ---- the points kept ----------------------------------------------------------------------------------------

/** One band or line of the picture, with every point kept for it. */
export interface LiveBand {
    readonly key: string
    readonly label: string
    /** The colour token that paints it, shared with its legend row. */
    readonly colorVar: string
    readonly side: LiveSide
    /** A carrier's import or export, which is only drawn while something crosses (see `bandsOn`). */
    readonly crossing: boolean
    values_kW: number[]
}

/** The latest points the stream has brought, at the model's time step from `start` on. */
export interface LivePoints {
    start: Temporal.Instant
    step: Temporal.Duration
    length: number
    bands: LiveBand[]
    consumptionTotal_kW: number[]
    productionTotal_kW: number[]
}

export function noLivePoints(): LivePoints {
    return {
        start: Temporal.Instant.fromEpochMilliseconds(0),
        step: Temporal.Duration.from({ minutes: 15 }),
        length: 0,
        bands: [],
        consumptionTotal_kW: [],
        productionTotal_kW: [],
    }
}

// Import is drawn in the upper stack, where consumption is, and export in the lower one.
const sideOf = (direction: Direction): LiveSide =>
    direction === Direction.CONSUMPTION || direction === Direction.IMPORT
        ? "consumption"
        : direction === Direction.PRODUCTION || direction === Direction.EXPORT
          ? "production"
          : "net"
const isCrossing = (direction: Direction): boolean =>
    direction === Direction.IMPORT || direction === Direction.EXPORT

/**
 * One connection's band, called by its name. A connection keeps its colour by the order it first came in, the
 * same on both sides of the picture.
 */
function memberBand(
    gridConnectionId: string,
    name: string,
    what: string,
    side: LiveSide,
    points: LivePoints,
): Omit<LiveBand, "values_kW"> {
    const known = new Set(
        points.bands
            .filter((band) => band.key.startsWith("member:"))
            .map((band) => band.key.split(":")[1]),
    )
    const slot = known.has(gridConnectionId)
        ? [...known].indexOf(gridConnectionId)
        : known.size
    return {
        key: `member:${gridConnectionId}:${what}`,
        label: name,
        colorVar: `--dv-gc-${(slot % 10) + 1}`,
        side,
        crossing: false,
    }
}

/** What a series is called and how it is painted. Each connection keeps its colour by the order it came in. */
function bandOf(
    meta: TimeSeriesMeta,
    points: LivePoints,
): Omit<LiveBand, "values_kW"> {
    if (meta instanceof TimeSeriesMeta.AssetFlowMeta) {
        const device = meta.assetFlowCategoriesArray[0]
        return {
            key: `device:${device.name}`,
            label: assetFlowLabel(device.name),
            colorVar: assetFlowColorVar(device.name),
            side:
                device.side === AssetFlowSide.CONSUMPTION
                    ? "consumption"
                    : "production",
            crossing: false,
        }
    }
    if (meta instanceof TimeSeriesMeta.EnergyMeta) {
        const energyTotal = meta.energyTotal
        return {
            key: `energy:${energyTotal.name}`,
            label: energyTotalLabel(energyTotal.name),
            colorVar: energyTotalColorVar(energyTotal.name),
            side:
                energyTotal.side === AssetFlowSide.CONSUMPTION
                    ? "consumption"
                    : "production",
            crossing: false,
        }
    }
    if (meta instanceof TimeSeriesMeta.GridConnectionMeta) {
        return memberBand(
            meta.gridConnectionId,
            meta.name,
            meta.direction.name,
            sideOf(meta.direction),
            points,
        )
    }
    if (meta instanceof TimeSeriesMeta.GridConnectionAssetFlowMeta) {
        return memberBand(
            meta.gridConnectionId,
            meta.name,
            meta.side.name,
            meta.side === AssetFlowSide.CONSUMPTION ? "consumption" : "production",
            points,
        )
    }
    if (meta instanceof TimeSeriesMeta.GridConnectionEnergyMeta) {
        return memberBand(
            meta.gridConnectionId,
            meta.name,
            meta.energyTotal.name,
            meta.energyTotal.side === AssetFlowSide.CONSUMPTION
                ? "consumption"
                : "production",
            points,
        )
    }
    const carrierMeta = meta as TimeSeriesMeta.CarrierMeta
    const carrier = carrierMeta.energyCarriersArray[0]
    const side = sideOf(carrierMeta.direction)
    // A carrier takes the colour it has in the year's stack of every carrier together.
    return {
        key: `carrier:${carrierMeta.direction.name}:${carrier.name}`,
        label: side === "net" ? seriesName.net() : ecName(carrier.name),
        colorVar: side === "net" ? "--dv-net" : carrierColorVar(carrier.name),
        side,
        crossing: isCrossing(carrierMeta.direction),
    }
}

/**
 * Adds an event's points to the ones kept and drops the oldest beyond a week and a day. An event that starts at
 * or before the last point kept starts over: the model was replaced, or began its year again. A device that the
 * stream no longer sends goes once all its points kept are zero.
 */
export function addLiveEvent(points: LivePoints, event: LiveDataEvent): void {
    const series = event.timeSeriesArray
    const count = series[0]?.valuesKwArray.length ?? 0
    if (count === 0) {
        return
    }
    const start = liveEventTimeStamp(event)
    const step = liveEventTimeStep(event)
    if (
        points.length === 0
        || Temporal.Instant.compare(start, newestOf(points)) <= 0
        || Temporal.Duration.compare(step, points.step) !== 0
    ) {
        Object.assign(points, noLivePoints(), { start, step })
    }
    const filled = new Set<string>()
    for (const one of series) {
        const look = bandOf(one.meta, points)
        let band = points.bands.find((kept) => kept.key === look.key)
        if (!band) {
            band = { ...look, values_kW: new Array(points.length).fill(0) }
            points.bands.push(band)
        }
        band.values_kW.push(...one.valuesKwArray)
        filled.add(band.key)
    }
    for (const band of points.bands) {
        if (!filled.has(band.key)) {
            band.values_kW.push(...new Array(count).fill(0))
        }
    }
    points.consumptionTotal_kW.push(
        ...event.sideTotal_kW(AssetFlowSide.CONSUMPTION),
    )
    points.productionTotal_kW.push(
        ...event.sideTotal_kW(AssetFlowSide.PRODUCTION),
    )
    points.length += count

    const kept = Math.round(
        stepsBetween(
            points.start,
            points.start.add(WINDOW.week).add(KEPT_BEYOND_WEEK),
            points.step,
        ),
    )
    const drop = points.length - kept
    if (drop > 0) {
        for (const band of points.bands) {
            band.values_kW.splice(0, drop)
        }
        points.consumptionTotal_kW.splice(0, drop)
        points.productionTotal_kW.splice(0, drop)
        points.start = instantAt(points, drop)
        points.length = kept
    }

    // A device that is gone from the model and has nothing left in the points kept
    points.bands = points.bands.filter(
        (band) =>
            !band.key.startsWith("device:")
            || filled.has(band.key)
            || band.values_kW.some((value_kW) => value_kW !== 0),
    )
}

// ---- what is on screen --------------------------------------------------------------------------------------

/** The stretch of time on screen. */
export interface LiveFrame {
    readonly min: Temporal.Instant
    readonly max: Temporal.Instant
}

/** The stretch that ends at [edge]: always a full week or day, so new points come in from the right. */
export const liveFrameOf = (
    edge: Temporal.Instant,
    window: LiveWindow,
): LiveFrame => ({
    min: edge.subtract(WINDOW[window]),
    max: edge,
})

export const instantAt = (points: LivePoints, index: number): Temporal.Instant =>
    points.start.add(timesOf(points.step, index))

export const newestOf = (points: LivePoints): Temporal.Instant =>
    instantAt(points, points.length - 1)

/** The kept points inside [frame], with one more on either side so the lines run to the edges. */
function indicesIn(
    points: LivePoints,
    frame: LiveFrame,
): { from: number; to: number } {
    return {
        from: Math.max(
            0,
            Math.floor(stepsBetween(points.start, frame.min, points.step)) - 1,
        ),
        to: Math.min(
            points.length - 1,
            Math.ceil(stepsBetween(points.start, frame.max, points.step)) + 1,
        ),
    }
}

/** The lowest and the highest value one picture reaches inside [frame], for the scale of its y-axis. */
export function extentIn(
    points: LivePoints,
    frame: LiveFrame,
    side: LiveSide,
): { min: number; max: number } {
    const { from, to } = indicesIn(points, frame)
    const lists =
        side === "consumption"
            ? [points.consumptionTotal_kW]
            : side === "production"
              ? [points.productionTotal_kW]
              : points.bands
                    .filter((band) => band.side === "net")
                    .map((band) => band.values_kW)
    let min = 0
    let max = 0
    for (const values_kW of lists) {
        for (let i = from; i <= to; i++) {
            min = Math.min(min, values_kW[i] ?? 0)
            max = Math.max(max, values_kW[i] ?? 0)
        }
    }
    return { min, max }
}

/** Room above the highest value when the y-axis is set anew, so a rising week needs few steps of scale. */
const HEADROOM = 1.25

/**
 * A y-axis that keeps its scale while the picture moves: it grows at once when the values would stick out, and
 * shrinks only when they use less than half of it. A scale that followed every redraw made the bands look
 * thinner and wider by turns.
 */
export function steadyRange(
    previous: YRange | null,
    extent: { min: number; max: number },
): YRange | null {
    if (
        previous
        && extent.min >= previous.min
        && extent.max <= previous.max
        && extent.max - extent.min >= (previous.max - previous.min) / 2
    ) {
        return previous
    }
    return niceYRange({
        min: extent.min * HEADROOM,
        max: extent.max * HEADROOM,
    })
}

/** The share of the stretch at either end where a tick has no label. */
const LABEL_EDGE = 0.12

/**
 * The time axis of [frame]. The ticks move with the picture, which a still axis never had to survive:
 * - A label near either end half stuck out: it was held at the border while its tick moved on, jumped once it
 *   was let go, and pushed its neighbours out of sight. Near the ends a tick is drawn without its label.
 * - Within a day a label names the date and the time, and one step apart such labels nearly touch. The axis
 *   then hid every other one, and which one changed as the ticks moved. They stand a step further apart.
 */
function frameAxis(frame: LiveFrame) {
    const span = frame.max.since(frame.min)
    const span_h = span.total({ unit: "hours" })
    const fitted_h = timeAxis(span_h).interval
    const interval_h =
        fitted_h < 24
            ? (AXIS_STEPS_H.find((step) => step > fitted_h) ?? fitted_h)
            : fitted_h
    const ticks = ticksIn(
        frame.min.subtract(span),
        frame.max.add(span),
        interval_h,
    )
    const name = labelOf(interval_h)
    const edge = timesOf(span, LABEL_EDGE)
    const first = frame.min.add(edge).epochMilliseconds
    const last = frame.max.subtract(edge).epochMilliseconds
    const base = axisBase()
    return {
        type: "time",
        min: frame.min.epochMilliseconds,
        max: frame.max.epochMilliseconds,
        ...base,
        axisLabel: {
            ...base.axisLabel,
            hideOverlap: true,
            customValues: ticks,
            formatter: (epochMs: number) =>
                epochMs < first || epochMs > last ? "" : name(epochMs),
        },
        splitLine: { ...base.splitLine, customValues: ticks },
    }
}

const zonedAt = (epochMs: number): Temporal.ZonedDateTime =>
    Temporal.Instant.fromEpochMilliseconds(epochMs).toZonedDateTimeISO(
        SIM_TIMEZONE,
    )

const pad2 = (num: number): string => String(num).padStart(2, "0")

const monthOf = (moment: Temporal.ZonedDateTime): string =>
    monthsShort()[moment.month - 1].toLowerCase()

const dayOf = (moment: Temporal.ZonedDateTime): string =>
    `${moment.day} ${monthOf(moment)}`

function momentStamp(epochMs: number): string {
    const moment = zonedAt(epochMs)
    return `${dowShort()[moment.dayOfWeek - 1]} ${dayOf(moment)} ${pad2(moment.hour)}:${pad2(moment.minute)}`
}

function labelOf(interval_h: number): (epochMs: number) => string {
    if (interval_h >= 730) {
        return (epochMs) => monthOf(zonedAt(epochMs))
    }
    if (interval_h >= 24) {
        return (epochMs) => dayOf(zonedAt(epochMs))
    }
    return momentStamp
}

function ticksIn(
    from: Temporal.Instant,
    to: Temporal.Instant,
    interval_h: number,
): number[] {
    const ticks = new Set<number>()
    const last = to.toZonedDateTimeISO(SIM_TIMEZONE)
    let day = from.toZonedDateTimeISO(SIM_TIMEZONE).startOfDay()
    while (Temporal.ZonedDateTime.compare(day, last) <= 0 && ticks.size < 400) {
        if (interval_h >= 24) {
            if ((day.dayOfYear - 1) % Math.round(interval_h / 24) === 0) {
                ticks.add(day.epochMilliseconds)
            }
        } else {
            for (let minutes = 0; minutes < 24 * 60; minutes += interval_h * 60) {
                const time = Temporal.PlainTime.from({
                    hour: Math.floor(minutes / 60),
                    minute: minutes % 60,
                })
                ticks.add(day.withPlainTime(time).epochMilliseconds)
            }
        }
        day = day.add({ days: 1 })
    }
    return [...ticks].filter(
        (tick) =>
            tick >= from.epochMilliseconds && tick <= to.epochMilliseconds,
    )
}

const xOf = (points: LivePoints): { x0: number; dx: number } => ({
    x0: points.start.epochMilliseconds,
    dx: points.step.total({ unit: "milliseconds" }),
})

/** A y-axis on [range], or one that follows the values while there is no range yet. */
const yAxisOn = (range: YRange | null, labelRoom: number) => ({
    type: "value",
    ...yUnit("kW", labelRoom),
    ...axisBase(),
    ...(range ?? {}),
})

// ---- the pictures -------------------------------------------------------------------------------------------

/**
 * The bands of one side, in the order they are stacked. A carrier's import or export of which nothing crosses in
 * the points kept is left out, as the year leaves it out: the model counts heat as used and made in every heated
 * building, and none of it leaves the building.
 */
function bandsOn(points: LivePoints, side: LiveSide): LiveBand[] {
    return points.bands.filter(
        (band) =>
            band.side === side
            && (!band.crossing || band.values_kW.some((value_kW) => value_kW > 0)),
    )
}

/** One side of Consumptie/Productie or of every carrier's Import/Export, stacked per device, carrier or connection. */
export function liveStackOption(
    points: LivePoints,
    side: "consumption" | "production",
    frame: LiveFrame,
    range: YRange | null,
) {
    const bands = bandsOn(points, side)
    const total_kW =
        side === "consumption"
            ? points.consumptionTotal_kW
            : points.productionTotal_kW
    const { from, to } = indicesIn(points, frame)
    const { x0, dx } = xOf(points)
    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: { left: withNameRoom(56), right: 16, top: 16, bottom: 26 },
        legend: { show: false },
        ...HOVER_READS_ONLY,
        tooltip: {
            ...tooltipBase(),
            formatter: (
                params: Array<{
                    seriesName: string
                    dataIndex: number
                    value: [number, number]
                }>,
            ) => {
                const first = params[0]
                if (!first) {
                    return ""
                }
                const rows = params
                    .map((point) => ({
                        label: point.seriesName,
                        value_kW: point.value?.[1] ?? 0,
                    }))
                    .filter((row) => Math.abs(row.value_kW) >= 0.05)
                    .sort((a, b) => Math.abs(b.value_kW) - Math.abs(a.value_kW))
                const head = `${momentStamp(first.value[0])} — <b>${Math.round(total_kW[from + first.dataIndex] ?? 0)} kW</b>`
                return [
                    head,
                    ...rows
                        .slice(0, 8)
                        .map(
                            (row) =>
                                `${row.label}: ${Math.round(row.value_kW)} kW`,
                        ),
                ].join("<br/>")
            },
        },
        xAxis: frameAxis(frame),
        yAxis: yAxisOn(range, 56),
        series: bands.map((band) => ({
            name: band.label,
            type: "line",
            stack: side,
            data: band.values_kW
                .slice(from, to + 1)
                .map(
                    (value_kW, k) =>
                        [x0 + (from + k) * dx, Math.abs(value_kW)] as [
                            number,
                            number,
                        ],
                ),
            showSymbol: false,
            lineStyle: { width: 0, opacity: 0 },
            areaStyle: { color: cssVar(band.colorVar), opacity: 1 },
            ...FADE_ON_FOCUS,
        })),
    }
}

/** Each connection's net line of a group, one line per connection. */
export function liveMemberLinesOption(
    points: LivePoints,
    frame: LiveFrame,
    range: YRange | null,
) {
    const bands = points.bands.filter((band) => band.side === "net")
    const { from, to } = indicesIn(points, frame)
    const { x0, dx } = xOf(points)
    return {
        animation: false,
        textStyle: chartTextStyle(),
        grid: { left: withNameRoom(60), right: 16, top: 16, bottom: 26 },
        legend: { show: false },
        ...HOVER_READS_ONLY,
        tooltip: { ...tooltipBase() },
        xAxis: frameAxis(frame),
        yAxis: yAxisOn(range, 60),
        series: bands.map((band) => ({
            name: band.label,
            type: "line",
            data: band.values_kW
                .slice(from, to + 1)
                .map(
                    (value_kW, k) =>
                        [x0 + (from + k) * dx, value_kW] as [number, number],
                ),
            showSymbol: false,
            lineStyle: { width: 1.5, color: cssVar(band.colorVar) },
            ...FADE_ON_FOCUS,
        })),
    }
}

/** Import/Export: the same picture as a peak week or day of the year, with the capacity lines. */
export function liveBalanceOption(
    points: LivePoints,
    frame: LiveFrame,
    range: YRange | null,
    caps?: NetLoadData,
) {
    const net = points.bands.find((band) => band.side === "net")
    const { from, to } = indicesIn(points, frame)
    const { x0, dx } = xOf(points)
    const option = balanceOption(
        (net?.values_kW ?? [])
            .slice(from, to + 1)
            .map(
                (value_kW, k) =>
                    [x0 + (from + k) * dx, value_kW] as [number, number],
            ),
        frameAxis(frame),
        momentStamp,
        caps,
    )
    return {
        ...option,
        yAxis: { ...option.yAxis, ...(range ?? {}) },
    }
}

/** The legend rows of the bands on one side, in the order they are stacked. */
export function liveLegendRows(points: LivePoints, side: LiveSide) {
    return bandsOn(points, side)
        .map((band) => ({
            label: band.label,
            toggle: band.label,
            colorVar: band.colorVar,
        }))
}
