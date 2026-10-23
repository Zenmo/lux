import { t, tf, type LabelKey } from "./i18n/labels"
import {
    assetFlowColorVar,
    assetFlowLabel,
    carrierColorVar,
    ecName,
    SANKEY_NODE,
    LDC_COLOR,
    loadDurationCurveChartOf,
} from "./charts.js"
import type { SankeyData, NetLoadData } from "./charts.js"
import type {
    LoadDurationCurvePeriod,
    ProfilesPeriod,
    TotalsPart,
    TotalsPeriod,
    TotalsPeriodTotal,
    TotalsSide,
    TotalsSplit,
} from "lux-shared"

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

/** The menu's period id of each period the profile results serve. */
export const PROFILES_PERIOD_ID: Readonly<
    Record<ProfilesPeriod["name"], string>
> = {
    YEAR: "jaar",
    PEAK_WEEK_DELIVERY: "pwOfftake",
    PEAK_WEEK_FEEDIN: "pwFeedin",
    PEAK_DAY_DELIVERY: "pdOfftake",
    PEAK_DAY_FEEDIN: "pdFeedin",
    SUMMER_WEEK: "wZomer",
    WINTER_WEEK: "wWinter",
    SUMMER_DAY: "dZomer",
    WINTER_DAY: "dWinter",
}

/** The menu's period id of each period the totals serve. */
export const TOTALS_PERIOD_ID: Readonly<Record<TotalsPeriod["name"], string>> =
    {
        YEAR: "jaar",
        WINTER_WEEK: "wWinter",
        SUMMER_WEEK: "wZomer",
        DAYTIME: "dag",
        NIGHTTIME: "nacht",
        WEEKDAY: "weekdagen",
        WEEKEND: "weekend",
    }

/** The menu's carrier each split of the totals belongs to. */
export const TOTALS_SPLIT_CARRIER: Readonly<
    Record<TotalsSplit["name"], string>
> = {
    SELF_CONSUMPTION: "ELECTRICITY",
    DEVICES: "ELECTRICITY",
    HEAT: "HEAT",
    ALL_CARRIERS: "ALL",
}

/** Which split of the totals the menu's carrier and view stand for. */
export function totalsSplitOf(
    carrier: string | null,
    view: string | null,
): TotalsSplit["name"] {
    if (carrier === "HEAT") {
        return "HEAT"
    }
    if (carrier === "ALL") {
        return "ALL_CARRIERS"
    }
    return view === "apparaten" ? "DEVICES" : "SELF_CONSUMPTION"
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

const SIDE_TITLE: Readonly<Record<TotalsSide["name"], LabelKey>> = {
    CONSUMPTION: "common.consumption",
    PRODUCTION: "common.production",
    USE: "rc.tot.heatUse",
    SOURCE: "rc.tot.heatSource",
    IMPORT: "common.import",
    EXPORT: "common.export",
}

const ITEM_LABEL: Readonly<Record<string, LabelKey>> = {
    LOCALLY_GENERATED: "rc.tot.locallyGenerated",
    EXTERNAL_SOURCES: "rc.tot.externalSources",
    LOCALLY_USED: "rc.tot.locallyUsed",
    RETURNED_TO_GRID: "rc.tot.returnedToGrid",
    AMBIENT_HEAT: "rc.tot.ambientHeat",
}
const ITEM_COLOR: Readonly<Record<string, string>> = {
    LOCALLY_GENERATED: "--dv-pv",
    EXTERNAL_SOURCES: "--dv-cat-5",
    LOCALLY_USED: "--dv-pv",
    RETURNED_TO_GRID: "--dv-batt",
    AMBIENT_HEAT: "--dv-flow-wind",
}

// In the heat split a device stands for what it does for heat, which its own name does not say.
const HEAT_DEVICE_LABEL: Readonly<Record<string, LabelKey>> = {
    heatPumpElectricityConsumption_kW: "rc.tot.heatPumpElectricity",
    electricHeaterElectricityConsumption_kW: "rc.tot.electricHeaterElectricity",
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

function partLabel(part: TotalsPart, split: TotalsSplit["name"]): string {
    switch (part.kind) {
        case "device":
            return split === "HEAT" && HEAT_DEVICE_LABEL[part.key]
                ? t(HEAT_DEVICE_LABEL[part.key])
                : assetFlowLabel(part.key)
        case "carrier":
            return split === "HEAT" && part.key === "HEAT"
                ? t("flow.districtHeatDelivery")
                : ecName(part.key)
        case "losses":
            return part.key === "HEAT"
                ? t("rc.tot.districtHeatLoss")
                : tf("rc.tot.fuelLoss", { carrier: ecName(part.key) })
        default:
            return t(ITEM_LABEL[part.key])
    }
}

/**
 * A part's colour. The electricity devices take the fixed colour order by place, as they always did. In the
 * heat bars a device keeps its own colour and a carrier and its losses share the carrier's colour, so gas on
 * the source side and its losses on the use side read as one thing.
 */
function partColorVar(
    part: TotalsPart,
    split: TotalsSplit["name"],
    place: number,
): string {
    switch (part.kind) {
        case "item":
            return ITEM_COLOR[part.key]
        case "carrier":
        case "losses":
            return carrierColorVar(part.key)
        default:
            return split === "HEAT"
                ? assetFlowColorVar(part.key)
                : QUAL[place % QUAL.length]
    }
}

/**
 * The two bars of one period and split, as the server sends them: the parts with their names and colours,
 * and the total and shares the results work out from the parts.
 */
export function totalsBars(
    periodTotal: TotalsPeriodTotal | undefined,
): BarSpec[] {
    if (!periodTotal) {
        return []
    }
    const split = periodTotal.split.name
    return periodTotal.sides.map((side) => {
        const shares = side.shares_pct
        return {
            title: t(SIDE_TITLE[side.side.name]),
            total_MWh: side.total_MWh,
            parts: side.parts.map((part, i) => ({
                label: partLabel(part, split),
                mwh: part.value_MWh,
                colorVar: partColorVar(part, split, i),
                shareOfBar: shares[i],
            })),
        }
    })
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
