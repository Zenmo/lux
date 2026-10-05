import { t } from "./i18n/labels"
import {
    peakWeekStartIndex,
    assetFlowLabel,
    carrierTotals,
    SANKEY_NODE,
    DAY_FROM_H,
    DAY_TO_H,
    JAN1_DOW,
    WEEKEND_FROM_DOW,
} from "./charts.js"
import type {
    SankeyData,
    NetLoadData,
    AssetFlow,
    DurationCurve,
    TotalsCarrier,
} from "./charts.js"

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

export interface FixedWeeks {
    summer_h: number | null
    winter_h: number | null
}
export function fixedWeeksOf(
    batteries:
        | {
              summerWeek?: { weekStart_h?: number | null } | null
              winterWeek?: { weekStart_h?: number | null } | null
          }
        | null
        | undefined,
): FixedWeeks {
    return {
        summer_h: batteries?.summerWeek?.weekStart_h ?? null,
        winter_h: batteries?.winterWeek?.weekStart_h ?? null,
    }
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

function fixedWeekStart(
    side: "summer" | "winter",
    balance: readonly number[] | null | undefined,
    resolution: number,
    fixed: FixedWeeks | null | undefined,
): number | null {
    const series = balance || []
    const week = Math.round(168 / resolution)
    const h = side === "summer" ? fixed?.summer_h : fixed?.winter_h
    if (h == null || !isFinite(h)) {
        return peakWeekStartIndex(
            series as number[],
            resolution,
            side === "summer" ? "feedin" : "delivery",
        )
    }
    if (series.length < week) {
        return null
    }
    return Math.max(
        0,
        Math.min(Math.round(h / resolution), series.length - week),
    )
}

export function resolveWin(
    period: string,
    balance: readonly number[] | null | undefined,
    resolution: number,
    fixed?: FixedWeeks | null,
): Win | null {
    const series = balance || []
    const week = Math.round(168 / resolution)
    const day = Math.round(24 / resolution)
    if (period === "jaar") {
        return series.length ? { from: 0, samples: series.length } : null
    }
    const shape = periodShape(period)
    if (shape.fixed && shape.side) {
        const start = fixedWeekStart(shape.side, series, resolution, fixed)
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

export function hoursOverLimits(
    balance: readonly number[] | null | undefined,
    resolution: number,
    deliveryLimit: number | null | undefined,
    feedinLimit: number | null | undefined,
    win?: Win | null,
    keep?: ((i: number) => boolean) | null,
): { overDel_h: number; overFeed_h: number } {
    const series = balance || []
    const from = win ? Math.max(0, win.from) : 0
    const to = win
        ? Math.min(series.length, win.from + win.samples)
        : series.length
    let overDeliveryCount = 0,
        overFeedinCount = 0
    for (let i = from; i < to; i++) {
        const value = series[i]
        if (value == null || !isFinite(value) || (keep && !keep(i))) {
            continue
        }
        if (
            deliveryLimit != null
            && deliveryLimit > 0
            && value > deliveryLimit
        ) {
            overDeliveryCount++
        }
        if (feedinLimit != null && feedinLimit > 0 && -value > feedinLimit) {
            overFeedinCount++
        }
    }
    return {
        overDel_h: overDeliveryCount * resolution,
        overFeed_h: overFeedinCount * resolution,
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

export function carrierBars(
    sankey: SankeyData | null | undefined,
    carrier: TotalsCarrier,
): BarSpec[] {
    const imported = carrierTotals(sankey, carrier, "import").map((row) => ({
        label: row.label,
        mwh: row.mwh,
        colorVar: row.colorVar,
    }))
    const exported = carrierTotals(sankey, carrier, "export").map((row) => ({
        label: row.label,
        mwh: row.mwh,
        colorVar: row.colorVar,
    }))
    return [
        withShares(t("common.import"), imported),
        withShares(t("common.export"), exported),
    ]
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
    sharePct: number
    colorVar: string
}

export function flowLegendRows(
    sankey: SankeyData | null | undefined,
): FlowRow[] {
    const data = sankey || {}
    const EPS = 0.001
    const own =
        Math.max(0, data.selfConsumed_MWh ?? 0)
        + Math.max(0, data.exportElectricity_MWh ?? 0)
        + Math.max(0, data.exportHydrogen_MWh ?? 0)
    const src: Array<[string, number, string]> = [
        [t("chart.sankey.ownGeneration"), own, SANKEY_NODE.ownGeneration],
        [
            t("chart.sankey.importElectricity"),
            data.importElectricity_MWh ?? 0,
            SANKEY_NODE.importElectricity,
        ],
        [
            t("chart.sankey.importGas"),
            data.importMethane_MWh ?? 0,
            SANKEY_NODE.importGas,
        ],
        [
            t("chart.sankey.importFuel"),
            data.importPetroleum_MWh ?? 0,
            SANKEY_NODE.importFuel,
        ],
        [
            t("chart.sankey.importHeatNet"),
            data.importHeat_MWh ?? 0,
            SANKEY_NODE.importHeatNet,
        ],
        [
            t("chart.sankey.importHydrogen"),
            data.importHydrogen_MWh ?? 0,
            SANKEY_NODE.importHydrogen,
        ],
    ]
    const use =
        Math.max(0, data.selfConsumed_MWh ?? 0)
        + Math.max(0, data.importElectricity_MWh ?? 0)
        + Math.max(0, data.importMethane_MWh ?? 0)
        + Math.max(0, data.importPetroleum_MWh ?? 0)
        + Math.max(0, data.importHeat_MWh ?? 0)
        + Math.max(0, data.importHydrogen_MWh ?? 0)
    const dst: Array<[string, number, string]> = [
        [t("chart.sankey.consumption"), use, SANKEY_NODE.consumption],
        [
            t("chart.sankey.exportElectricity"),
            data.exportElectricity_MWh ?? 0,
            SANKEY_NODE.exportElectricity,
        ],
        [
            t("chart.sankey.exportHydrogen"),
            data.exportHydrogen_MWh ?? 0,
            SANKEY_NODE.exportHydrogen,
        ],
    ]
    const totalIn =
        src.reduce((sum, [, value]) => sum + Math.max(0, value), 0) || 1
    return [...src, ...dst]
        .filter(([, value]) => value > EPS)
        .map(([label, mwh, colorVar]) => ({
            label,
            mwh,
            sharePct: (Math.max(0, mwh) / totalIn) * 100,
            colorVar,
        }))
}

export interface GridCurveRow {
    key: string
    label: string
    colorVar: string
    curve: DurationCurve | undefined
    peakDelivery_kW: number
    peakFeedin_kW: number
}

export function gridCurveRows(
    netLoad: NetLoadData | null | undefined,
    period: string,
): GridCurveRow[] {
    const data = netLoad || {}
    const peaks = (curve: DurationCurve | undefined) => {
        const arr = curve?.kW || []
        return {
            peakDelivery_kW: arr.length ? Math.max(arr[0], 0) : 0,
            peakFeedin_kW: arr.length ? Math.max(-arr[arr.length - 1], 0) : 0,
        }
    }
    const row = (
        key: string,
        label: string,
        colorVar: string,
        curve: DurationCurve | undefined,
    ): GridCurveRow => ({ key, label, colorVar, curve, ...peaks(curve) })
    if (period === "seizoen") {
        return [
            row("summer", t("chart.ldc.summerWeek"), "--dv-cat-2", data.summer),
            row("winter", t("chart.ldc.winterWeek"), "--dv-cat-1", data.winter),
        ]
    }
    if (period === "dagnacht") {
        return [
            row("daytime", t("rc.period.daytime"), "--dv-cat-2", data.daytime),
            row(
                "nighttime",
                t("rc.period.night"),
                "--dv-cat-1",
                data.nighttime,
            ),
        ]
    }
    if (period === "weekweekend") {
        return [
            row("weekday", t("common.weekdays"), "--dv-cat-2", data.weekday),
            row("weekend", t("common.weekend"), "--dv-cat-1", data.weekend),
        ]
    }
    return [row("total", t("chart.ldc.year"), "--dv-net", data.total)]
}

export function gridMasksFor(
    period: string,
    resolution: number,
): Array<
    | { key: string; keep: ((i: number) => boolean) | null; win?: undefined }
    | { key: string; keep?: undefined; win: "pwFeedin" | "pwOfftake" }
> {
    if (period === "dagnacht") {
        return [
            { key: "daytime", keep: maskFor("dag", resolution) },
            { key: "nighttime", keep: maskFor("nacht", resolution) },
        ]
    }
    if (period === "weekweekend") {
        return [
            { key: "weekday", keep: maskFor("weekdagen", resolution) },
            { key: "weekend", keep: maskFor("weekend", resolution) },
        ]
    }
    if (period === "seizoen") {
        return [
            { key: "summer", win: "pwFeedin" },
            { key: "winter", win: "pwOfftake" },
        ]
    }
    return [{ key: "total", keep: null }]
}
