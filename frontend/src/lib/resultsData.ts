import { t, tf, type LabelKey } from "./i18n/labels"
import {
    peakWeekStartIndex,
    assetFlowLabel,
    assetFlowColorVar,
    co2CarrierColorVar,
    ecName,
    SANKEY_NODE,
    LDC_COLOR,
    loadDurationCurveChartOf,
    DAY_FROM_H,
    DAY_TO_H,
    JAN1_DOW,
    WEEKEND_FROM_DOW,
} from "./charts.js"
import type { SankeyData, NetLoadData, AssetFlow } from "./charts.js"
import type {
    LoadDurationCurvePeriod,
    PeriodBars,
    TotalsBarPart,
    TotalsBarPartKind,
    TotalsBarSide,
    TotalsPeriod,
} from "lux-shared"

export interface Win {
    from: number
    samples: number
}

export interface PeriodShape {
    readonly side: "summer" | "winter" | null
    readonly fixed: boolean
    readonly day: boolean
    readonly week: string | null
}
const NO_WEEK: PeriodShape = {
    side: null,
    fixed: false,
    day: false,
    week: null,
}
const PERIOD_SHAPE: Readonly<Record<string, PeriodShape>> = {
    pwOfftake: { side: "winter", fixed: false, day: false, week: "pwOfftake" },
    pwFeedin: { side: "summer", fixed: false, day: false, week: "pwFeedin" },
    pdOfftake: { side: "winter", fixed: false, day: true, week: "pwOfftake" },
    pdFeedin: { side: "summer", fixed: false, day: true, week: "pwFeedin" },
    wWinter: { side: "winter", fixed: true, day: false, week: "wWinter" },
    wZomer: { side: "summer", fixed: true, day: false, week: "wZomer" },
    dWinter: { side: "winter", fixed: true, day: true, week: "wWinter" },
    dZomer: { side: "summer", fixed: true, day: true, week: "wZomer" },
    week: { side: "winter", fixed: false, day: false, week: "week" },
    oneDay: { side: "winter", fixed: false, day: true, week: "week" },
}
export function periodShape(period: string | null | undefined): PeriodShape {
    return (period && PERIOD_SHAPE[period]) || NO_WEEK
}

export function peakDayStart(
    balance: readonly number[],
    resolution: number,
    direction: "delivery" | "feedin",
): number | null {
    const perDay = Math.round(24 / resolution)
    if (balance.length < perDay) {
        return null
    }
    let best = 0
    for (let i = 1; i < balance.length; i++) {
        const value = balance[i]
        if (!isFinite(value)) {
            continue
        }
        if (
            direction === "delivery"
                ? value > balance[best]
                : value < balance[best]
        ) {
            best = i
        }
    }
    return Math.min(Math.floor(best / perDay) * perDay, balance.length - perDay)
}

export function fixedDayIndex(
    balance: readonly number[] | null | undefined,
    resolution: number,
    weekFrom: number,
    direction: "delivery" | "feedin",
): number {
    const series = balance || []
    const perDay = Math.round(24 / resolution)
    let best = 0,
        bestValue: number | null = null
    for (let day = 0; day < 7; day++) {
        for (
            let sampleIndex = weekFrom + day * perDay;
            sampleIndex < weekFrom + (day + 1) * perDay
            && sampleIndex < series.length;
            sampleIndex++
        ) {
            const value = series[sampleIndex]
            if (value == null || !isFinite(value)) {
                continue
            }
            if (
                bestValue == null
                || (direction === "delivery"
                    ? value > bestValue
                    : value < bestValue)
            ) {
                bestValue = value
                best = day
            }
        }
    }
    return best
}

// The server sends no start hour for the engine's fixed weeks. So a fixed week opens on the peak week of its side.
function fixedWeekStart(
    side: "summer" | "winter",
    balance: readonly number[] | null | undefined,
    resolution: number,
): number | null {
    return peakWeekStartIndex(
        (balance || []) as number[],
        resolution,
        side === "summer" ? "feedin" : "delivery",
    )
}

export function resolveWin(
    period: string,
    balance: readonly number[] | null | undefined,
    resolution: number,
): Win | null {
    const series = balance || []
    const week = Math.round(168 / resolution)
    const day = Math.round(24 / resolution)
    if (period === "jaar") {
        return series.length ? { from: 0, samples: series.length } : null
    }
    const shape = periodShape(period)
    if (shape.fixed && shape.side) {
        const start = fixedWeekStart(shape.side, series, resolution)
        if (start == null) {
            return null
        }
        if (!shape.day) {
            return { from: start, samples: week }
        }
        return {
            from:
                start
                + fixedDayIndex(
                    series,
                    resolution,
                    start,
                    shape.side === "summer" ? "feedin" : "delivery",
                )
                    * day,
            samples: day,
        }
    }
    // Live's two windows. The model year has no "now", so the honest week and day to open on are the ones the
    // reader is looking for anyway: the week and the day of the highest offtake.
    if (period === "week") {
        const start = peakWeekStartIndex(
            series as number[],
            resolution,
            "delivery",
        )
        return start == null ? null : { from: start, samples: week }
    }
    if (period === "oneDay") {
        const start = peakDayStart(series, resolution, "delivery")
        return start == null ? null : { from: start, samples: day }
    }
    if (period === "pwOfftake" || period === "pwFeedin") {
        const start = peakWeekStartIndex(
            series as number[],
            resolution,
            period === "pwOfftake" ? "delivery" : "feedin",
        )
        return start == null ? null : { from: start, samples: week }
    }
    if (period === "pdOfftake" || period === "pdFeedin") {
        const start = peakDayStart(
            series,
            resolution,
            period === "pdOfftake" ? "delivery" : "feedin",
        )
        return start == null ? null : { from: start, samples: day }
    }
    return null
}

// THE TIME BAR'S OWN RANGE. Two grips over the period's window, in absolute quarter-hour indices so the
// numbers under the picture are read off exactly the samples the picture draws. `t0`/`t1` are fractions of
// that window (0..1), which is what a grip position is; the window can move under them (a period change
// drops the trim entirely) without the fractions meaning something different.
export function trimWin(win: Win | null, t0: number, t1: number): Win | null {
    if (!win) {
        return null
    }
    const low = Math.max(0, Math.min(t0, t1))
    const high = Math.min(1, Math.max(t0, t1))
    const from = win.from + Math.round(low * win.samples)
    const to = win.from + Math.round(high * win.samples)
    const samples = Math.max(2, to - from)
    return { from, samples }
}

export function maskFor(
    period: string,
    resolution: number,
): ((i: number) => boolean) | null {
    const perDay = Math.round(24 / resolution)
    if (period === "dag") {
        return (i) => {
            const hour = (i % perDay) * resolution
            return hour > DAY_FROM_H && hour <= DAY_TO_H
        }
    }
    if (period === "nacht") {
        return (i) => {
            const hour = (i % perDay) * resolution
            return !(hour > DAY_FROM_H && hour <= DAY_TO_H)
        }
    }
    if (period === "weekdagen") {
        return (i) => (Math.floor(i / perDay) + JAN1_DOW) % 7 < WEEKEND_FROM_DOW
    }
    if (period === "weekend") {
        return (i) =>
            (Math.floor(i / perDay) + JAN1_DOW) % 7 >= WEEKEND_FROM_DOW
    }
    return null
}

export interface NetStats {
    import_MWh: number
    export_MWh: number
    peakDelivery_kW: number
    peakFeedin_kW: number
    meanImp_kW: number
    meanExp_kW: number
    hours: number
    samples: number
}

export function netStats(
    balance: readonly number[] | null | undefined,
    resolution: number,
    win: Win | null,
    keep?: ((i: number) => boolean) | null,
): NetStats {
    const series = balance || []
    const from = win ? Math.max(0, win.from) : 0
    const to = win
        ? Math.min(series.length, win.from + win.samples)
        : series.length
    let imported = 0,
        exported = 0,
        peak = 0,
        trough = 0,
        count = 0
    for (let i = from; i < to; i++) {
        const value = series[i]
        if (value == null || !isFinite(value) || (keep && !keep(i))) {
            continue
        }
        if (value > 0) {
            imported += value
        } else {
            exported -= value
        }
        if (value > peak) {
            peak = value
        }
        if (value < trough) {
            trough = value
        }
        count++
    }
    return {
        import_MWh: (imported * resolution) / 1000,
        export_MWh: (exported * resolution) / 1000,
        peakDelivery_kW: peak,
        peakFeedin_kW: -trough,
        meanImp_kW: count ? imported / count : 0,
        meanExp_kW: count ? exported / count : 0,
        hours: count * resolution,
        samples: count,
    }
}

export interface BarPart {
    label: string
    mwh: number
    colorVar: string
    shareOfBar: number
}
export interface BarSpec {
    title: string
    total_MWh: number
    parts: BarPart[]
}

function withShares(
    title: string,
    parts: Array<{ label: string; mwh: number; colorVar: string }>,
): BarSpec {
    const kept = parts.filter((part) => part.mwh > 0.0005)
    const total = kept.reduce((sum, part) => sum + part.mwh, 0)
    return {
        title,
        total_MWh: total,
        parts: kept.map((part) => ({
            ...part,
            shareOfBar: total > 0 ? (part.mwh / total) * 100 : 0,
        })),
    }
}

export function selfconsBars(sankey: SankeyData | null | undefined): BarSpec[] {
    const data = sankey || {}
    const self = Math.max(0, data.selfConsumed_MWh ?? 0)
    const imported = Math.max(0, data.importElectricity_MWh ?? 0)
    const exported = Math.max(0, data.exportElectricity_MWh ?? 0)
    return [
        withShares(t("common.consumption"), [
            {
                label: t("rc.tot.locallyGenerated"),
                mwh: self,
                colorVar: "--dv-pv",
            },
            {
                label: t("rc.tot.externalSources"),
                mwh: imported,
                colorVar: "--dv-cat-5",
            },
        ]),
        withShares(t("common.production"), [
            { label: t("rc.tot.locallyUsed"), mwh: self, colorVar: "--dv-pv" },
            {
                label: t("rc.tot.returnedToGrid"),
                mwh: exported,
                colorVar: "--dv-batt",
            },
        ]),
    ]
}

const QUAL = [
    "--dv-qual-1",
    "--dv-qual-2",
    "--dv-qual-3",
    "--dv-qual-5",
    "--dv-qual-6",
    "--dv-qual-7",
    "--dv-qual-8",
    "--dv-qual-4",
] // Okabe-Ito, fixed order; yellow last (weakest on white)
const DEVICE_CONSUMPTION: ReadonlySet<string> = new Set([
    "fixedConsumptionElectric_kW",
    "batteriesChargingPower_kW",
    "districtHeatDelivery_kW",
    "electricHobConsumption_kW",
    "electrolyserElectricityConsumption_kW",
    "evChargingPower_kW",
    "heatPumpElectricityConsumption_kW",
    "airConditionersElectricPower_kW",
])
const DEVICE_ELECTRIC: ReadonlySet<string> = new Set([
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

export function deviceBars(flows: AssetFlow[] | null | undefined): BarSpec[] {
    const electric = (flows || []).filter(
        (flow) => flow.category && DEVICE_ELECTRIC.has(flow.category),
    )
    const consumptionParts: Array<{
        label: string
        mwh: number
        colorVar: string
    }> = []
    const productionParts: Array<{
        label: string
        mwh: number
        colorVar: string
    }> = []
    let consumptionIndex = 0,
        productionIndex = 0
    for (const flow of electric) {
        const category = flow.category as string
        const mwh = Math.abs(flow.integral_MWh ?? 0)
        if (DEVICE_CONSUMPTION.has(category)) {
            consumptionParts.push({
                label: assetFlowLabel(category),
                mwh,
                colorVar: QUAL[consumptionIndex++ % QUAL.length],
            })
        } else {
            productionParts.push({
                label: assetFlowLabel(category),
                mwh,
                colorVar: QUAL[productionIndex++ % QUAL.length],
            })
        }
    }
    return [
        withShares(t("common.consumption"), consumptionParts),
        withShares(t("common.production"), productionParts),
    ]
}

// The bars of heat and of all energy carriers arrive ready made: the total and each part's share are in the
// results. What is left here is which name and colour a part gets.

/** The menu's period ids, as the results name the same periods. */
const SERVED_PERIOD: Readonly<Record<string, TotalsPeriod["name"]>> = {
    jaar: "YEAR",
    wWinter: "WINTER_WEEK",
    wZomer: "SUMMER_WEEK",
    dag: "DAYTIME",
    nacht: "NIGHTTIME",
    weekdagen: "WEEKDAY",
    weekend: "WEEKEND",
}
const BAR_TITLE: Readonly<Record<TotalsBarSide["name"], LabelKey>> = {
    USE: "rc.tot.heatUse",
    SOURCE: "rc.tot.heatSource",
    IMPORT: "common.import",
    EXPORT: "common.export",
}
/** A part of a heat bar that is not named after an energy carrier: its name and its colour. */
const HEAT_PART: Readonly<
    Partial<Record<TotalsBarPartKind["name"], [LabelKey, string]>>
> = {
    SPACE_HEATING: ["rc.tot.spaceHeating", "--dv-cat-5"],
    HOT_WATER: ["rc.tot.hotWater", "--dv-qual-5"],
    DISTRICT_HEAT_LOSS: ["rc.tot.districtHeatLoss", "--dv-qual-8"],
    DISTRICT_HEAT: [
        "flow.districtHeatDelivery",
        assetFlowColorVar("districtHeatDelivery_kW"),
    ],
    HEAT_PUMP_ELECTRICITY: [
        "rc.tot.heatPumpElectricity",
        assetFlowColorVar("heatPumpElectricityConsumption_kW"),
    ],
    AMBIENT_HEAT: ["rc.tot.ambientHeat", "--dv-qual-2"],
    ELECTRIC_HEATER_ELECTRICITY: [
        "rc.tot.electricHeaterElectricity",
        "--dv-qual-3",
    ],
    SOLAR_HEAT: [
        "flow.ptProductionHeat",
        assetFlowColorVar("ptProductionHeat_kW"),
    ],
}

/** The periods the results hold bars for, as the menu's ids and in the menu's order. */
export function servedPeriodIds(
    periods: readonly PeriodBars[] | null | undefined,
): string[] {
    const held = new Set<string>(
        (periods || []).map((served) => served.period.name),
    )
    return Object.keys(SERVED_PERIOD).filter((id) =>
        held.has(SERVED_PERIOD[id]),
    )
}

function servedPart(part: TotalsBarPart): BarPart {
    const carrier = part.carrier?.name ?? ""
    const heatPart = HEAT_PART[part.kind.name]
    // A fuel and what is lost of it share the fuel's colour. They never stand in the same bar.
    const label = heatPart
        ? t(heatPart[0])
        : part.kind.name === "FUEL_LOSS"
          ? tf("rc.tot.fuelLoss", { carrier: ecName(carrier) })
          : ecName(carrier)
    return {
        label,
        mwh: part.value_MWh,
        colorVar: heatPart ? heatPart[1] : co2CarrierColorVar(carrier),
        shareOfBar: part.share_pct,
    }
}

/** The two bars of heat or of all energy carriers for the chosen period, ready to draw. */
export function servedBars(
    periods: readonly PeriodBars[] | null | undefined,
    period: string | null,
): BarSpec[] {
    const served = (periods || []).find(
        (candidate) =>
            candidate.period.name === SERVED_PERIOD[period ?? "jaar"],
    )
    return (served?.bars || []).map((bar) => ({
        title: t(BAR_TITLE[bar.side.name]),
        total_MWh: bar.total_MWh,
        parts: bar.parts.map(servedPart),
    }))
}

export function windowBars(stats: NetStats): BarSpec[] {
    return [
        withShares(t("common.import"), [
            {
                label: t("carrier.electricity"),
                mwh: stats.import_MWh,
                colorVar: "--dv-cat-5",
            },
        ]),
        withShares(t("common.export"), [
            {
                label: t("carrier.electricity"),
                mwh: stats.export_MWh,
                colorVar: "--dv-batt",
            },
        ]),
    ]
}

export interface FlowRow {
    label: string
    mwh: number
    colorVar: string
}

export function flowLegendRows(
    sankey: SankeyData | null | undefined,
): FlowRow[] {
    return (sankey?.nodes ?? []).map((node) => {
        const { labelKey, colorVar } = SANKEY_NODE[node.node.name]
        return { label: t(labelKey), mwh: node.total_MWh, colorVar }
    })
}

export interface GridCurveRow {
    period: LoadDurationCurvePeriod["name"]
    label: string
    colorVar: string
    peakDelivery_kW: number
    peakFeedin_kW: number
}

/** How the legend names each duration curve. */
const CURVE_LABEL: Readonly<Record<LoadDurationCurvePeriod["name"], LabelKey>> =
    {
        TOTAL: "chart.ldc.year",
        SUMMER: "chart.ldc.summerWeek",
        WINTER: "chart.ldc.winterWeek",
        DAYTIME: "rc.period.daytime",
        NIGHTTIME: "rc.period.night",
        WEEKDAY: "common.weekdays",
        WEEKEND: "common.weekend",
    }

/** One legend row per curve of the chart, as the results give them. */
export function gridCurveRows(
    netLoad: NetLoadData | null | undefined,
    period: string,
): GridCurveRow[] {
    return (loadDurationCurveChartOf(netLoad, period)?.curves ?? []).map(
        (curve) => ({
            period: curve.period.name,
            label: t(CURVE_LABEL[curve.period.name]),
            colorVar: LDC_COLOR[curve.period.name],
            peakDelivery_kW: curve.peakDelivery_kW ?? 0,
            peakFeedin_kW: curve.peakFeedin_kW ?? 0,
        }),
    )
}
