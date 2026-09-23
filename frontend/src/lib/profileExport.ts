// The Excel export behind the Profielen chart, ported from ChartProfielen's `f_createExport`
// (zero_results_UI/_alp/Agents/ChartProfielen/Code/Functions.java).
//
// Sheet layout, per the original: a `Datum` column, the time-step profiles, then — if the run also kept
// daily averages, which have fewer rows and so cannot share a date column — two empty columns, a second
// `Datum` and the daily columns.
//
// Two deliberate departures from the original, marked again where they happen:
//  1. It scaled every series by the run's `timeStep_h` for kWh, including 24 h averages, making those 96x
//     too small. Here each series is scaled by its own resolution.
//  2. It wrote a zone offset, which changes halfway down a column across a DST boundary. The engine counts
//     flat hours and has no DST, so the offset is dropped.

import writeXlsxFile from "write-excel-file/browser"
import type { Row, SheetData } from "write-excel-file/browser"
import { getResultsData } from "./api.js"
import { assetFlowLabel } from "./charts.js"
import type { AssetFlow } from "./charts.js"
import { t, tf } from "./i18n/labels"
import type { LabelKey } from "./i18n/labels"
import type { UiData } from "./resultsUi"

/** kWh integrates each sample over its own resolution; kW is the raw accumulator value. */
export type ExportUnit = "kWh" | "kW"

/**
 * `UI_Results.c_defaultOrderEC` — the original's fixed carrier order, which the export sorts its columns
 * into (`f_reorderSelectedExportEC`). Mirrors `RapidRunSerializer.EC_ORDER` on the server.
 */
const CARRIER_ORDER: readonly string[] = [
    "ELECTRICITY",
    "METHANE",
    "PETROLEUM_FUEL",
    "HEAT",
    "HYDROGEN",
    "IRON_POWDER",
]

const CARRIER_LABEL: Readonly<Record<string, LabelKey>> = {
    ELECTRICITY: "carrier.electricity",
    METHANE: "carrier.gas",
    PETROLEUM_FUEL: "carrier.fuel",
    HEAT: "carrier.heat",
    HYDROGEN: "carrier.hydrogen",
    IRON_POWDER: "carrier.ironPowder",
}

/**
 * `UI_Results.c_defaultOrderAC` restricted to the electrical flows the menu offered
 * (`f_reorderSelectedExportAC`). `districtHeatDelivery_kW` is deliberately absent: the original exports
 * district heat as the HEAT carrier row, not as an asset profile.
 */
const FLOW_ORDER: readonly string[] = [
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
    "dieselGeneratorProductionElectric_kW",
    "methaneGeneratorProductionElectric_kW",
    "hydrogenFuelCellProductionElectric_kW",
]

/** One tickable row of the dialog. A row the payload cannot answer is offered disabled rather than dropped. */
export interface ExportRow {
    /** A carrier code (`ELECTRICITY`) or an asset-flow category (`pvProductionElectric_kW`). */
    key: string
    label: string
    disabled: boolean
    /** Shown under the label when set. Only the per-connection row uses it; a grey row needs no sentence. */
    reason: string
}

export interface ExportOptions {
    carriers: ExportRow[]
    flows: ExportRow[]
}

/** One column of the sheet: its header, its samples and how many hours each sample covers. */
interface ExportSeries {
    label: string
    values: readonly number[]
    resolution_h: number
}

/** A sample covers a whole day — the `f_getProfileTypeName` branch that prints "Dag gemiddeld ". */
function isDaily(resolution_h: number): boolean {
    return Math.abs(resolution_h - 24) < 0.01
}

/** The run's own time step, which is also the resolution of `yearBalance_kW`. */
function timeStepOf(data: UiData): number {
    const step = data.timeParameters?.timeStep_h
    return step && step > 0 ? step : 0.25
}

/**
 * Every carrier with a year series. ELECTRICITY falls back to `yearBalance_kW`, because `carrierBalances` is
 * newer than the offline snapshots and without it they would export nothing.
 */
function carrierSeries(data: UiData): Map<string, ExportSeries> {
    const found = new Map<string, ExportSeries>()
    for (const balance of data.carrierBalances ?? []) {
        const values = balance.series_kW ?? []
        if (!balance.carrier || values.length === 0) {
            continue
        }
        found.set(balance.carrier, {
            label: t(CARRIER_LABEL[balance.carrier] ?? "carrier.electricity"),
            values,
            resolution_h:
                balance.resolution_h && balance.resolution_h > 0
                    ? balance.resolution_h
                    : timeStepOf(data),
        })
    }
    const balance = data.yearBalance_kW ?? []
    if (!found.has("ELECTRICITY") && balance.length > 0) {
        found.set("ELECTRICITY", {
            label: t("carrier.electricity"),
            values: balance,
            resolution_h: timeStepOf(data),
        })
    }
    return found
}

/** Every electrical asset flow the payload carries a year series for. */
function flowSeries(data: UiData): Map<string, ExportSeries> {
    const found = new Map<string, ExportSeries>()
    for (const flow of (data.assetFlows ?? []) as AssetFlow[]) {
        const values = flow.series_kW ?? []
        if (
            !flow.category
            || values.length === 0
            || !FLOW_ORDER.includes(flow.category)
        ) {
            continue
        }
        found.set(flow.category, {
            label: assetFlowLabel(flow.category),
            values,
            resolution_h:
                flow.resolution_h && flow.resolution_h > 0
                    ? flow.resolution_h
                    : timeStepOf(data),
        })
    }
    return found
}

/** Rows the payload cannot answer are listed disabled, not dropped: a scenario without wind should say so. */
export function exportOptions(data: UiData): ExportOptions {
    const carriers = carrierSeries(data)
    const flows = flowSeries(data)
    return {
        carriers: CARRIER_ORDER.map((key) => ({
            key,
            label: t(CARRIER_LABEL[key] ?? "carrier.electricity"),
            disabled: !carriers.has(key),
            reason: "",
        })),
        flows: FLOW_ORDER.map((key) => ({
            key,
            label: assetFlowLabel(key),
            disabled: !flows.has(key),
            reason: "",
        })),
    }
}

/** Ticked on open: electricity plus every flow with numbers — `f_initializeExportButtons`. */
export function defaultSelection(options: ExportOptions): string[] {
    const picked = options.carriers
        .filter((row) => !row.disabled && row.key === "ELECTRICITY")
        .map((row) => row.key)
    return picked.concat(
        options.flows.filter((row) => !row.disabled).map((row) => row.key),
    )
}

/** Flat hours from 1 January of the run's own year, leap days included. */
function stampAt(startYear: number, hoursElapsed: number): Date {
    return new Date(
        Date.UTC(startYear, 0, 1) + Math.round(hoursElapsed * 3600_000),
    )
}

const pad2 = (value: number): string => String(value).padStart(2, "0")

/** `yyyy-MM-ddTHH:mm`. No zone offset — see departure 2 at the top of this file. */
function dateTimeText(startYear: number, hoursElapsed: number): string {
    const at = stampAt(startYear, hoursElapsed)
    return (
        `${at.getUTCFullYear()}-${pad2(at.getUTCMonth() + 1)}-${pad2(at.getUTCDate())}`
        + `T${pad2(at.getUTCHours())}:${pad2(at.getUTCMinutes())}`
    )
}

/** `yyyy-MM-dd` — the daily-average block's date column (`f_getDate_days`). */
function dateText(startYear: number, hoursElapsed: number): string {
    const at = stampAt(startYear, hoursElapsed)
    return `${at.getUTCFullYear()}-${pad2(at.getUTCMonth() + 1)}-${pad2(at.getUTCDate())}`
}

/**
 * `Totaal van gebied` / `Aansluiting <id>` / `Totaal van groep aansluitingen` / `Trafo <id>`.
 *
 * A connection reads `Aansluiting <id>`, not the original's `<ownerID>, <address>`: this payload has neither.
 */
export function sheetName(data: UiData): string {
    const kind = data.scope?.kind ?? "model"
    const id = data.scope?.id ?? ""
    const raw =
        kind === "gc"
            ? tf("export.sheet.connection", { id })
            : kind === "coop"
              ? t("export.sheet.coop")
              : kind === "node"
                ? tf("export.sheet.node", { id })
                : t("export.sheet.area")
    return excelSafeName(raw, 31)
}

/** Excel rejects `: \ / ? * [ ]` in a sheet name, and truncates silently past 31 characters. */
function excelSafeName(raw: string, maxLength: number): string {
    return (raw || "")
        .replace(/[:\\/?*[\]]/g, " ")
        .trim()
        .slice(0, maxLength)
}

/**
 * `f_getEnergyDataExportMap`'s rule: cut at 28 characters, and on a collision append `(n)` where n is how
 * many sheets already start with it — 28 + 3 = the 31 Excel allows. [taken] is appended to.
 */
export function memberSheetName(label: string, taken: string[]): string {
    const base = excelSafeName(label, 28) || "?"
    let name = base
    if (taken.includes(name)) {
        name += `(${taken.filter((one) => one.startsWith(base)).length})`
    }
    taken.push(name)
    return name
}

/** `Export_ModelData_<yyyyMMdd>.xlsx`, as `f_createExport` named it. */
export function exportFileName(now: Date = new Date()): string {
    const stamp = `${now.getFullYear()}${pad2(now.getMonth() + 1)}${pad2(now.getDate())}`
    return `Export_ModelData_${stamp}.xlsx`
}

/** The picked series in the original's column order: carriers first, then electrical flows. */
function pickedSeries(
    data: UiData,
    selection: ReadonlySet<string>,
): ExportSeries[] {
    const carriers = carrierSeries(data)
    const flows = flowSeries(data)
    const picked: ExportSeries[] = []
    for (const key of CARRIER_ORDER) {
        const series = selection.has(key) ? carriers.get(key) : undefined
        if (series) {
            picked.push(series)
        }
    }
    for (const key of FLOW_ORDER) {
        const series = selection.has(key) ? flows.get(key) : undefined
        if (series) {
            picked.push(series)
        }
    }
    return picked
}

/** `f_getProfileTypeName` + the column header the original writes around it. */
function columnHeader(series: ExportSeries, unit: ExportUnit): string {
    const key: LabelKey = isDaily(series.resolution_h)
        ? "export.column.daily"
        : "export.column.net"
    return tf(key, { label: series.label, unit })
}

/** One sheet, as rows. Empty when nothing is picked, so the dialog never offers a blank file. */
export function buildSheet(
    data: UiData,
    selection: ReadonlySet<string>,
    unit: ExportUnit,
): SheetData {
    const picked = pickedSeries(data, selection)
    if (picked.length === 0) {
        return []
    }
    const startYear = data.timeParameters?.startYear ?? new Date().getFullYear()
    const stepSeries = picked.filter((series) => !isDaily(series.resolution_h))
    const dailySeries = picked.filter((series) => isDaily(series.resolution_h))

    const columns: { header: string; cells: (string | number | null)[] }[] = []
    const dateColumn = (series: ExportSeries[], asDay: boolean): void => {
        const rows = Math.max(...series.map((one) => one.values.length))
        const resolution = series[0].resolution_h
        const cells = new Array<string | number | null>(rows)
        for (let row = 0; row < rows; row++) {
            const hours = row * resolution
            cells[row] = asDay
                ? dateText(startYear, hours)
                : dateTimeText(startYear, hours)
        }
        columns.push({ header: t("export.column.date"), cells })
    }
    const valueColumns = (series: ExportSeries[]): void => {
        for (const one of series) {
            // Departure 1: each series integrates over its own resolution, not the run's time step.
            const factor = unit === "kWh" ? one.resolution_h : 1
            columns.push({
                header: columnHeader(one, unit),
                cells: one.values.map((value) =>
                    Number.isFinite(value) ? value * factor : null,
                ),
            })
        }
    }

    if (stepSeries.length > 0) {
        dateColumn(stepSeries, false)
        valueColumns(stepSeries)
        // Two empty columns between the blocks, as the original writes them.
        if (dailySeries.length > 0) {
            columns.push({ header: "", cells: [] }, { header: "", cells: [] })
        }
    }
    if (dailySeries.length > 0) {
        dateColumn(dailySeries, true)
        valueColumns(dailySeries)
    }

    const bodyRows = Math.max(...columns.map((column) => column.cells.length))
    const sheet: SheetData = [
        columns.map((column) => ({
            value: column.header,
            type: String,
        })) as Row,
    ]
    for (let row = 0; row < bodyRows; row++) {
        sheet.push(
            columns.map((column) => {
                const cell = column.cells[row]
                if (cell == null) {
                    return null
                }
                return typeof cell === "number"
                    ? { value: cell, type: Number }
                    : { value: cell, type: String }
            }) as Row,
        )
    }
    return sheet
}

/** Which connections a group export writes sheets for, and the dataset to read them from. */
export interface PerMemberExport {
    dataset: string
    /** From `ResultsData.members`; the label names the sheet. */
    members: readonly { id: string; label: string }[]
}

/**
 * One sheet per connection — the original's `checkbox_exportPerGCCoop`.
 *
 * A member's year profiles are what connection scope already serves, so each is read here, at export time,
 * rather than riding along in the coop payload: at ~2 MB of JSON each they would roughly double an ordinary
 * recompute per connection, for data nothing on screen draws.
 *
 * Sequential because the engine answers from one in-process model behind a `synchronized` block — parallel
 * would not land sooner and would hold every member's series at once. A member that fails to load is skipped
 * so the rest of the book still arrives.
 */
async function memberSheets(
    perMember: PerMemberExport,
    selection: ReadonlySet<string>,
    unit: ExportUnit,
    taken: string[],
    onProgress?: (done: number, total: number) => void,
): Promise<{ data: SheetData; sheet: string }[]> {
    const sheets: { data: SheetData; sheet: string }[] = []
    const total = perMember.members.length
    for (let index = 0; index < total; index++) {
        const member = perMember.members[index]
        onProgress?.(index + 1, total)
        try {
            const memberData = (await getResultsData(perMember.dataset, {
                kind: "gc",
                id: member.id,
            })) as unknown as UiData
            const sheet = buildSheet(memberData, selection, unit)
            if (sheet.length > 0) {
                sheets.push({
                    data: sheet,
                    sheet: memberSheetName(member.label || member.id, taken),
                })
            }
        } catch (error) {
            console.error(
                `[profile-export] could not read connection ${member.id}; its sheet is left out`,
                error,
            )
        }
    }
    return sheets
}

/**
 * Build the workbook and hand it to the browser's downloader; resolves once the file has been offered.
 * With [perMember] the book opens on the group total, then a sheet per connection — the original's order.
 */
export async function downloadProfileWorkbook(
    data: UiData,
    selection: ReadonlySet<string>,
    unit: ExportUnit,
    perMember: PerMemberExport | null = null,
    onProgress?: (done: number, total: number) => void,
): Promise<void> {
    const sheet = buildSheet(data, selection, unit)
    if (sheet.length === 0) {
        return
    }
    const taken = [sheetName(data)]
    const sheets = [{ data: sheet, sheet: taken[0] }]
    if (perMember && perMember.members.length > 0) {
        sheets.push(
            ...(await memberSheets(
                perMember,
                selection,
                unit,
                taken,
                onProgress,
            )),
        )
    }
    await writeXlsxFile(sheets).toFile(exportFileName())
}
