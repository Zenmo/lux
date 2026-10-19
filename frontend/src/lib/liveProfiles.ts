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
    LiveDataScope,
    TimeSeriesMeta,
    createGridConnectionsLiveScope,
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
    chartTextStyle,
    co2CarrierColorVar,
    ecName,
    seriesName,
    tickValues,
    timeStamp,
    timeXAxis,
    tooltipBase,
    windowBalanceOption,
    withNameRoom,
    yUnit,
    niceYRange,
    type NetLoadData,
    type YRange,
} from "./charts.js"
import { cssVar } from "./format.js"
import { hourOfYearFromInstant } from "./map/sunClock.svelte.js"
import type { ScopeView } from "./resultsUi.js"

export type LivePage = "consprod" | "imexp"
export type LiveWindow = "week" | "day"
type LiveSide = "consumption" | "production" | "net"

export const WINDOW_HOURS: Readonly<Record<LiveWindow, number>> = {
    week: 168,
    day: 24,
}
/**
 * The points kept reach this much further back than a week. The picture ends a little behind the newest point
 * (see liveStream), by more simulated time the faster the simulation runs; with only a week kept, its left end
 * then showed an empty strip.
 */
const KEPT_BEYOND_WEEK_H = 24

// ---- what the stream is asked for ---------------------------------------------------------------------------

/**
 * The stream of the selection on screen. A group is streamed as its connections added up, whatever made it
 * (a building, an energy hub, a map filter): the results do not say which, and the sum has a full week of
 * history at once, also for a group made a minute ago.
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
            return (scope?.memberIds?.length ?? 0) >= 2
                ? createGridConnectionsLiveScope([...(scope?.memberIds ?? [])])
                : null
        default:
            return null
    }
}

const ELECTRIC_DEVICES = AssetFlowCategory.values().filter(
    (device) => device.carrier === EnergyCarrier.ELECTRICITY,
)
/** What heat is used for, and the heat the sun makes. Heat from a heat network delivers the same heat. */
const HEAT_DEVICES = [
    AssetFlowCategory.spaceHeating_kW,
    AssetFlowCategory.hotWaterConsumption_kW,
    AssetFlowCategory.ptProductionHeat_kW,
]
/**
 * Heat that comes from outside or from the sun. Heat made inside the selection, by a heat pump or a boiler,
 * already counts in the carrier it was made from.
 */
const OUTSIDE_HEAT_DEVICES = [
    AssetFlowCategory.districtHeatDelivery_kW,
    AssetFlowCategory.ptProductionHeat_kW,
]
const OTHER_CARRIERS = [
    EnergyCarrier.METHANE,
    EnergyCarrier.HYDROGEN,
    EnergyCarrier.PETROLEUM_FUEL,
    EnergyCarrier.IRON_POWDER,
]

const isGroup = (scope: LiveDataScope): boolean =>
    scope instanceof LiveDataScope.GridConnectionsScope
    || scope instanceof LiveDataScope.CoopScope

/**
 * The series one picture needs. A transformer only has its load, on both pages. Import/Export is electricity
 * only; split per connection, a group sends each connection's own electricity instead of its devices.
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
            directions: [Direction.DELIVERY],
        })
    }
    const perConnection = split && isGroup(scope)
    if (page === "imexp") {
        return perConnection
            ? createLiveDataRequest({
                  scope,
                  gridConnectionDirections: [Direction.DELIVERY],
              })
            : createLiveDataRequest({
                  scope,
                  directions: [Direction.DELIVERY],
                  energyCarriers: [EnergyCarrier.ELECTRICITY],
              })
    }
    switch (carrier) {
        case "HEAT":
            return createLiveDataRequest({
                scope,
                assetFlowCategories: HEAT_DEVICES,
            })
        case "ALL":
            return createLiveDataRequest({
                scope,
                assetFlowCategories: [
                    ...ELECTRIC_DEVICES,
                    ...OUTSIDE_HEAT_DEVICES,
                ],
                directions: [Direction.CONSUMPTION, Direction.PRODUCTION],
                energyCarriers: OTHER_CARRIERS,
            })
        default:
            return perConnection
                ? createLiveDataRequest({
                      scope,
                      gridConnectionDirections: [
                          Direction.CONSUMPTION,
                          Direction.PRODUCTION,
                      ],
                  })
                : createLiveDataRequest({
                      scope,
                      assetFlowCategories: ELECTRIC_DEVICES,
                  })
    }
}

// ---- the points kept ----------------------------------------------------------------------------------------

/** One band or line of the picture, with every point kept for it. */
export interface LiveBand {
    readonly key: string
    readonly label: string
    /** The colour token that paints it, shared with its legend row. */
    readonly colorVar: string
    readonly side: LiveSide
    values_kW: number[]
}

/** The latest points the stream has brought, at the model's time step from `startHour` on. */
export interface LivePoints {
    startHour: number
    stepH: number
    length: number
    bands: LiveBand[]
    consumptionTotal_kW: number[]
    productionTotal_kW: number[]
}

export function noLivePoints(): LivePoints {
    return {
        startHour: 0,
        stepH: 0.25,
        length: 0,
        bands: [],
        consumptionTotal_kW: [],
        productionTotal_kW: [],
    }
}

const sideOf = (direction: Direction): LiveSide =>
    direction === Direction.CONSUMPTION
        ? "consumption"
        : direction === Direction.PRODUCTION
          ? "production"
          : "net"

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
        }
    }
    if (meta instanceof TimeSeriesMeta.GridConnectionMeta) {
        const known = new Set(
            points.bands
                .filter((band) => band.key.startsWith("member:"))
                .map((band) => band.key.split(":")[1]),
        )
        const slot = known.has(meta.gridConnectionId)
            ? [...known].indexOf(meta.gridConnectionId)
            : known.size
        return {
            key: `member:${meta.gridConnectionId}:${meta.direction.name}`,
            label: meta.name,
            colorVar: `--dv-gc-${(slot % 10) + 1}`,
            side: sideOf(meta.direction),
        }
    }
    const carrierMeta = meta as TimeSeriesMeta.CarrierMeta
    const carrier = carrierMeta.energyCarriersArray[0]
    const side = sideOf(carrierMeta.direction)
    return {
        key: `carrier:${carrierMeta.direction.name}:${carrier.name}`,
        label: side === "net" ? seriesName.net() : ecName(carrier.name),
        colorVar:
            side === "net" ? "--dv-net" : co2CarrierColorVar(carrier.name),
        side,
    }
}

/**
 * Adds an event's points to the ones kept and drops the oldest beyond a week and a day. An event that starts at
 * or before the last point kept starts over: the model was replaced, or began its year again.
 */
export function addLiveEvent(points: LivePoints, event: LiveDataEvent): void {
    const series = event.timeSeriesArray
    const count = series[0]?.valuesKwArray.length ?? 0
    if (count === 0) {
        return
    }
    const startHour = hourOfYearFromInstant(liveEventTimeStamp(event)).hour
    const stepH = liveEventTimeStep(event).total({ unit: "hours" })
    const lastHour = points.startHour + (points.length - 1) * points.stepH
    if (
        points.length === 0
        || startHour <= lastHour + 1e-6
        || stepH !== points.stepH
    ) {
        Object.assign(points, noLivePoints(), { startHour, stepH })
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
        (WINDOW_HOURS.week + KEPT_BEYOND_WEEK_H) / points.stepH,
    )
    const drop = points.length - kept
    if (drop > 0) {
        for (const band of points.bands) {
            band.values_kW.splice(0, drop)
        }
        points.consumptionTotal_kW.splice(0, drop)
        points.productionTotal_kW.splice(0, drop)
        points.startHour += drop * points.stepH
        points.length = kept
    }
}

// ---- what is on screen --------------------------------------------------------------------------------------

/** The stretch of time on screen, in hours of the year. */
export interface LiveFrame {
    readonly min: number
    readonly max: number
}

/** The stretch that ends at [edgeHour]: always a full week or day, so new points come in from the right. */
export const liveFrameOf = (
    edgeHour: number,
    window: LiveWindow,
): LiveFrame => ({
    min: edgeHour - WINDOW_HOURS[window],
    max: edgeHour,
})

export const newestHourOf = (points: LivePoints): number =>
    points.startHour + (points.length - 1) * points.stepH

/** The kept points inside [frame], with one more on either side so the lines run to the edges. */
function indicesIn(
    points: LivePoints,
    frame: LiveFrame,
): { from: number; to: number } {
    return {
        from: Math.max(
            0,
            Math.floor((frame.min - points.startHour) / points.stepH) - 1,
        ),
        to: Math.min(
            points.length - 1,
            Math.ceil((frame.max - points.startHour) / points.stepH) + 1,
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
 * Before the start of the year there is no date to name.
 */
function frameAxis(frame: LiveFrame) {
    const axis = timeXAxis(frame.min, frame.max)
    const interval =
        axis.interval < 24
            ? (AXIS_STEPS_H.find((step) => step > axis.interval)
              ?? axis.interval)
            : axis.interval
    const span_h = frame.max - frame.min
    const ticks = tickValues(frame.min - span_h, frame.max + span_h, interval)
    const name = axis.axisLabel.formatter
    const edge_h = span_h * LABEL_EDGE
    return {
        ...axis,
        interval,
        axisLabel: {
            ...axis.axisLabel,
            customValues: ticks,
            formatter: (hour: number) =>
                hour < 0
                || hour < frame.min + edge_h
                || hour > frame.max - edge_h
                    ? ""
                    : name(hour),
        },
        splitLine: { ...axis.splitLine, customValues: ticks },
    }
}

/** A y-axis on [range], or one that follows the values while there is no range yet. */
const yAxisOn = (range: YRange | null, labelRoom: number) => ({
    type: "value",
    ...yUnit("kW", labelRoom),
    ...axisBase(),
    ...(range ?? {}),
})

// ---- the pictures -------------------------------------------------------------------------------------------

/** One side of Consumptie/Productie, stacked per device, carrier or connection. */
export function liveStackOption(
    points: LivePoints,
    side: "consumption" | "production",
    frame: LiveFrame,
    range: YRange | null,
) {
    const bands = points.bands.filter((band) => band.side === side)
    const total_kW =
        side === "consumption"
            ? points.consumptionTotal_kW
            : points.productionTotal_kW
    const { from, to } = indicesIn(points, frame)
    const hourAt = (i: number): number => points.startHour + i * points.stepH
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
                const head = `${timeStamp(first.value[0])} — <b>${Math.round(total_kW[from + first.dataIndex] ?? 0)} kW</b>`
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
                        [hourAt(from + k), Math.abs(value_kW)] as [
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
    const hourAt = (i: number): number => points.startHour + i * points.stepH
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
                        [hourAt(from + k), value_kW] as [number, number],
                ),
            showSymbol: false,
            lineStyle: { width: 1.5, color: cssVar(band.colorVar) },
            ...FADE_ON_FOCUS,
        })),
    }
}

/**
 * Import/Export: the same picture as a peak week or day of the year, with the capacity lines. That chart counts
 * its start in time steps from the beginning of the year, so the live points are put at their own steps; the
 * stretch on screen and the y-axis are the live ones.
 */
export function liveBalanceOption(
    points: LivePoints,
    frame: LiveFrame,
    range: YRange | null,
    caps?: NetLoadData,
) {
    const net = points.bands.find((band) => band.side === "net")
    const { from, to } = indicesIn(points, frame)
    const firstStep = Math.round(points.startHour / points.stepH)
    const atTheirSteps: number[] = []
    atTheirSteps.length = firstStep
    const option = windowBalanceOption(
        atTheirSteps.concat(net?.values_kW ?? []),
        points.stepH,
        firstStep + from,
        to - from + 1,
        caps,
    )
    return {
        ...option,
        xAxis: frameAxis(frame),
        yAxis: { ...option.yAxis, ...(range ?? {}) },
    }
}

/** The legend rows of the bands on one side, in the order they are stacked. */
export function liveLegendRows(points: LivePoints, side: LiveSide) {
    return points.bands
        .filter((band) => band.side === side)
        .map((band) => ({
            label: band.label,
            toggle: band.label,
            colorVar: band.colorVar,
        }))
}
