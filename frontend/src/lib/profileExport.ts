// ── THE PROFIELEN EXCEL EXPORT ────────────────────────────────────────────────────────────────────────────
// The AnyLogic LUX had a menu at the top right of the Profielen chart: tick the energy carriers and the
// electrical asset profiles you want, choose kWh or kW, press Download, and get an `Export_ModelData_<date>`
// workbook. Issue #275 asks for the same thing here, in the same workbook layout.
//
// The original is `zero_results_UI/_alp/Agents/ChartProfielen/Code/Functions.java` — `f_createExport`,
// `f_getEnergyDataObjectExportMap`, `f_getGridNodeExportMap`, `f_getDate_ISO8601`, `f_getDate_days` and
// `f_getProfileTypeName`. What that file does, column for column:
//
//   * one sheet per exported object, named after it;
//   * the series split into the ones at the run's time step and the DAILY AVERAGES (24 h), because the two
//     have different row counts and cannot share a date column;
//   * a `Datum` column, then the time-step columns;
//   * two empty columns, then a second `Datum` and the daily-average columns, when both kinds are present;
//   * a header per column reading `Netto <device> profiel [kWh]` / `Dag gemiddeld <device> profiel [kWh]`.
//
// This module is everything about that which is not markup: which rows the dialog offers, which of them the
// payload can actually answer, and the sheet those choices produce. `ProfileExportDialog.svelte` draws it.
//
// TWO DELIBERATE DEVIATIONS FROM THE ORIGINAL, both marked again at the line that makes them:
//
//  1. UNIT SCALING. AnyLogic multiplies every series by the run's `timeStep_h` when the unit is kWh —
//     including the 24 h daily averages, which come out 96× too small under a `[kWh]` header. Each series is
//     scaled by ITS OWN resolution here. Identical to the original for the time-step series, which is the
//     common case and the only case when `storeTotalAssetFlows` is on.
//  2. THE TIMESTAMP. AnyLogic wrote `yyyy-MM-dd'T'HH:mmXXX` in the JVM's default zone, so an export crossing
//     a DST boundary repeats or skips an hour and changes offset halfway down the column. The engine counts
//     flat hours from 1 January and has no DST, so the offset is dropped and the calendar is walked in UTC:
//     `yyyy-MM-ddTHH:mm`, which is still ISO 8601 (local time, unspecified offset) and still sorts.
import writeXlsxFile from 'write-excel-file/browser'
import type { Row, SheetData } from 'write-excel-file/browser'
import { getResultsData } from './api.js'
import { assetFlowLabel } from './charts.js'
import type { AssetFlow } from './charts.js'
import { t, tf } from './i18n/labels'
import type { LabelKey } from './i18n/labels'
import type { UiData } from './resultsUi'

/** kWh integrates each sample over its own resolution; kW is the raw accumulator value. */
export type ExportUnit = 'kWh' | 'kW'

/**
 * `UI_Results.c_defaultOrderEC` — the original's fixed carrier order, which the export sorts its columns
 * into (`f_reorderSelectedExportEC`). Mirrors `RapidRunSerializer.EC_ORDER` on the server.
 */
const CARRIER_ORDER: readonly string[] = [
  'ELECTRICITY', 'METHANE', 'PETROLEUM_FUEL', 'HEAT', 'HYDROGEN', 'IRON_POWDER',
]

const CARRIER_LABEL: Readonly<Record<string, LabelKey>> = {
  ELECTRICITY: 'carrier.electricity',
  METHANE: 'carrier.gas',
  PETROLEUM_FUEL: 'carrier.fuel',
  HEAT: 'carrier.heat',
  HYDROGEN: 'carrier.hydrogen',
  IRON_POWDER: 'carrier.ironPowder',
}

/**
 * `UI_Results.c_defaultOrderAC` restricted to the electrical flows the menu offered
 * (`f_reorderSelectedExportAC`). `districtHeatDelivery_kW` is deliberately absent: the original exports
 * district heat as the HEAT carrier row, not as an asset profile.
 */
const FLOW_ORDER: readonly string[] = [
  'fixedConsumptionElectric_kW', 'batteriesChargingPower_kW', 'batteriesDischargingPower_kW',
  'CHPProductionElectric_kW', 'electricHobConsumption_kW', 'electrolyserElectricityConsumption_kW',
  'evChargingPower_kW', 'heatPumpElectricityConsumption_kW', 'pvProductionElectric_kW', 'V2GPower_kW',
  'windProductionElectric_kW', 'airConditionersElectricPower_kW', 'dieselGeneratorProductionElectric_kW',
  'methaneGeneratorProductionElectric_kW', 'hydrogenFuelCellProductionElectric_kW',
]

/** One tickable row of the dialog. A row the payload cannot answer is offered disabled rather than dropped. */
export interface ExportRow {
  /** A carrier code (`ELECTRICITY`) or an asset-flow category (`pvProductionElectric_kW`). */
  key: string
  label: string
  disabled: boolean
  /**
   * Why it is disabled, in words, for the rows that carry one. Empty for the carrier and profile rows: the
   * reason is the same sentence for every one of them, and repeating it up to fifteen times down the dialog
   * said less than the grey row already does. The one row that keeps it is the per-connection option, where
   * the reason is particular and would not be guessable.
   */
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
 * Every carrier the payload carries a year series for.
 *
 * ELECTRICITY falls back to `yearBalance_kW` when `carrierBalances` is absent — that block is newer than the
 * payload, and the static offline snapshots predate it, so without the fallback the export would be empty
 * exactly where the chart in front of it is not.
 */
function carrierSeries(data: UiData): Map<string, ExportSeries> {
  const found = new Map<string, ExportSeries>()
  for (const balance of data.carrierBalances ?? []) {
    const values = balance.series_kW ?? []
    if (!balance.carrier || values.length === 0) continue
    found.set(balance.carrier, {
      label: t(CARRIER_LABEL[balance.carrier] ?? 'carrier.electricity'),
      values,
      resolution_h: balance.resolution_h && balance.resolution_h > 0 ? balance.resolution_h : timeStepOf(data),
    })
  }
  const balance = data.yearBalance_kW ?? []
  if (!found.has('ELECTRICITY') && balance.length > 0) {
    found.set('ELECTRICITY', {
      label: t('carrier.electricity'),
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
    if (!flow.category || values.length === 0 || !FLOW_ORDER.includes(flow.category)) continue
    found.set(flow.category, {
      label: assetFlowLabel(flow.category),
      values,
      resolution_h: flow.resolution_h && flow.resolution_h > 0 ? flow.resolution_h : timeStepOf(data),
    })
  }
  return found
}

/**
 * What this payload can be asked for.
 *
 * Rows it cannot answer are listed disabled rather than dropped: the reader of a scenario without wind
 * should see that wind was considered and is not there, which is the same rule `CapexConfigModal` follows.
 * They carry no [ExportRow.reason] — see that field for why.
 */
export function exportOptions(data: UiData): ExportOptions {
  const carriers = carrierSeries(data)
  const flows = flowSeries(data)
  return {
    carriers: CARRIER_ORDER.map((key) => ({
      key,
      label: t(CARRIER_LABEL[key] ?? 'carrier.electricity'),
      disabled: !carriers.has(key),
      reason: '',
    })),
    flows: FLOW_ORDER.map((key) => ({
      key,
      label: assetFlowLabel(key),
      disabled: !flows.has(key),
      reason: '',
    })),
  }
}

/**
 * What is ticked when the dialog opens: electricity plus every flow that has numbers.
 *
 * The original starts from `c_selectedExportEC = {ELECTRICITY}` and then ticks whatever
 * `f_initializeExportButtons` finds present, which is this.
 */
export function defaultSelection(options: ExportOptions): string[] {
  const picked = options.carriers.filter((row) => !row.disabled && row.key === 'ELECTRICITY').map((row) => row.key)
  return picked.concat(options.flows.filter((row) => !row.disabled).map((row) => row.key))
}

/** The engine's calendar: flat hours from 1 January of the run's own year, leap days and all. */
function stampAt(startYear: number, hoursElapsed: number): Date {
  return new Date(Date.UTC(startYear, 0, 1) + Math.round(hoursElapsed * 3600_000))
}

const pad2 = (value: number): string => String(value).padStart(2, '0')

/** `yyyy-MM-ddTHH:mm` — see the deviation note at the top of this file for the missing offset. */
function dateTimeText(startYear: number, hoursElapsed: number): string {
  const at = stampAt(startYear, hoursElapsed)
  return `${at.getUTCFullYear()}-${pad2(at.getUTCMonth() + 1)}-${pad2(at.getUTCDate())}` +
    `T${pad2(at.getUTCHours())}:${pad2(at.getUTCMinutes())}`
}

/** `yyyy-MM-dd` — the daily-average block's date column (`f_getDate_days`). */
function dateText(startYear: number, hoursElapsed: number): string {
  const at = stampAt(startYear, hoursElapsed)
  return `${at.getUTCFullYear()}-${pad2(at.getUTCMonth() + 1)}-${pad2(at.getUTCDate())}`
}

/**
 * The sheet name, which is also what the original names the exported object: `Totaal van gebied`,
 * `Totaal van groep aansluitingen`, `Trafo <id>`.
 *
 * A grid connection reads `Aansluiting <id>` rather than the original's `<ownerID>, <address>`: this payload
 * carries the id and no owner or address, and inventing a shape for data we do not have would be worse than
 * naming the sheet after what we do.
 */
export function sheetName(data: UiData): string {
  const kind = data.scope?.kind ?? 'model'
  const id = data.scope?.id ?? ''
  const raw = kind === 'gc' ? tf('export.sheet.connection', { id })
    : kind === 'coop' ? t('export.sheet.coop')
      : kind === 'node' ? tf('export.sheet.node', { id })
        : t('export.sheet.area')
  return excelSafeName(raw, 31)
}

/** Excel rejects `: \ / ? * [ ]` in a sheet name, and truncates silently past 31 characters. */
function excelSafeName(raw: string, maxLength: number): string {
  return (raw || '').replace(/[:\\/?*[\]]/g, ' ').trim().slice(0, maxLength)
}

/**
 * ONE MEMBER'S SHEET NAME, under Excel's 31-character ceiling.
 *
 * The original's rule, verbatim (`f_getEnergyDataExportMap`): cut the name at 28 characters always, and if
 * that collides with a sheet already in the book, append `(n)` where n is how many sheets already start with
 * it — 28 + 3 = the 31 Excel allows. [taken] is the names already used, and is appended to.
 *
 * The original builds the name from `p_ownerID + ", " + address`; here it is `MemberSlices.label`, which the
 * server already fills with "owner name, else address, else the id" for the chart legends.
 */
export function memberSheetName(label: string, taken: string[]): string {
  const base = excelSafeName(label, 28) || '?'
  let name = base
  if (taken.includes(name)) name += `(${taken.filter((one) => one.startsWith(base)).length})`
  taken.push(name)
  return name
}

/** `Export_ModelData_<yyyyMMdd>.xlsx` — the original's own file name (`f_createExport`). */
export function exportFileName(now: Date = new Date()): string {
  const stamp = `${now.getFullYear()}${pad2(now.getMonth() + 1)}${pad2(now.getDate())}`
  return `Export_ModelData_${stamp}.xlsx`
}

/** The picked series, in the original's column order: the carriers first, then the electrical flows. */
function pickedSeries(data: UiData, selection: ReadonlySet<string>): ExportSeries[] {
  const carriers = carrierSeries(data)
  const flows = flowSeries(data)
  const picked: ExportSeries[] = []
  for (const key of CARRIER_ORDER) {
    const series = selection.has(key) ? carriers.get(key) : undefined
    if (series) picked.push(series)
  }
  for (const key of FLOW_ORDER) {
    const series = selection.has(key) ? flows.get(key) : undefined
    if (series) picked.push(series)
  }
  return picked
}

/** `f_getProfileTypeName` + the column header the original writes around it. */
function columnHeader(series: ExportSeries, unit: ExportUnit): string {
  const key: LabelKey = isDaily(series.resolution_h) ? 'export.column.daily' : 'export.column.net'
  return tf(key, { label: series.label, unit })
}

/**
 * The workbook's one sheet, as rows.
 *
 * Empty when nothing is picked, which is what stops the dialog offering a download of a blank file.
 */
export function buildSheet(data: UiData, selection: ReadonlySet<string>, unit: ExportUnit): SheetData {
  const picked = pickedSeries(data, selection)
  if (picked.length === 0) return []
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
      cells[row] = asDay ? dateText(startYear, hours) : dateTimeText(startYear, hours)
    }
    columns.push({ header: t('export.column.date'), cells })
  }
  const valueColumns = (series: ExportSeries[]): void => {
    for (const one of series) {
      // DEVIATION 1 (see the file header): each series integrates over ITS OWN resolution, where the
      // original used the run's time step for all of them.
      const factor = unit === 'kWh' ? one.resolution_h : 1
      columns.push({
        header: columnHeader(one, unit),
        cells: one.values.map((value) => (Number.isFinite(value) ? value * factor : null)),
      })
    }
  }

  if (stepSeries.length > 0) {
    dateColumn(stepSeries, false)
    valueColumns(stepSeries)
    // The original leaves two empty columns between the two blocks.
    if (dailySeries.length > 0) columns.push({ header: '', cells: [] }, { header: '', cells: [] })
  }
  if (dailySeries.length > 0) {
    dateColumn(dailySeries, true)
    valueColumns(dailySeries)
  }

  const bodyRows = Math.max(...columns.map((column) => column.cells.length))
  const sheet: SheetData = [columns.map((column) => ({ value: column.header, type: String })) as Row]
  for (let row = 0; row < bodyRows; row++) {
    sheet.push(columns.map((column) => {
      const cell = column.cells[row]
      if (cell == null) return null
      return typeof cell === 'number' ? { value: cell, type: Number } : { value: cell, type: String }
    }) as Row)
  }
  return sheet
}

/** Which connections a group export writes a sheet for, and the dataset to read them from. */
export interface PerMemberExport {
  dataset: string
  /** `ResultsData.members` — the ids and the labels the sheets are named after. */
  members: readonly { id: string; label: string }[]
}

/**
 * ONE SHEET PER CONNECTION IN THE GROUP — the original's `checkbox_exportPerGCCoop`.
 *
 * The year profiles of a single connection are what CONNECTION scope already serves, so this reads each
 * member through the endpoint the results column uses for it rather than asking for a new one. That is also
 * why it is read HERE, at the moment of export, instead of riding along in the coop payload: a member's year
 * balance plus its asset flows measures about 2 MB of JSON, so carrying every member's would roughly double
 * the payload of an ordinary recompute per connection — for data nothing on screen draws.
 *
 * Sequential on purpose. The engine answers these from one in-process model behind a `synchronized` block,
 * so firing them in parallel would not make them land sooner, and it would hold every member's series in
 * memory at once. [onProgress] is called before each read so the dialog can count sheets out loud.
 *
 * A member that fails to load is SKIPPED rather than failing the export: the group total and the members
 * that did load are still worth having, and [onProgress] has already named the one being fetched.
 */
async function memberSheets(
  perMember: PerMemberExport, selection: ReadonlySet<string>, unit: ExportUnit,
  taken: string[], onProgress?: (done: number, total: number) => void,
): Promise<{ data: SheetData; sheet: string }[]> {
  const sheets: { data: SheetData; sheet: string }[] = []
  const total = perMember.members.length
  for (let index = 0; index < total; index++) {
    const member = perMember.members[index]
    onProgress?.(index + 1, total)
    try {
      const memberData = await getResultsData(perMember.dataset, { kind: 'gc', id: member.id }) as unknown as UiData
      const sheet = buildSheet(memberData, selection, unit)
      if (sheet.length > 0) sheets.push({ data: sheet, sheet: memberSheetName(member.label || member.id, taken) })
    } catch (error) {
      console.error(`[profile-export] could not read connection ${member.id}; its sheet is left out`, error)
    }
  }
  return sheets
}

/**
 * Build the workbook and hand it to the browser's downloader.
 *
 * Resolves once the file has been offered; the dialog keeps its busy state until then, the way the original
 * held its "Excel export wordt gemaakt..." overlay. With [perMember] the book opens on the group total and
 * then carries a sheet per connection, which is the order the original writes them in.
 */
export async function downloadProfileWorkbook(
  data: UiData, selection: ReadonlySet<string>, unit: ExportUnit,
  perMember: PerMemberExport | null = null,
  onProgress?: (done: number, total: number) => void,
): Promise<void> {
  const sheet = buildSheet(data, selection, unit)
  if (sheet.length === 0) return
  const taken = [sheetName(data)]
  const sheets = [{ data: sheet, sheet: taken[0] }]
  if (perMember && perMember.members.length > 0) {
    sheets.push(...await memberSheets(perMember, selection, unit, taken, onProgress))
  }
  await writeXlsxFile(sheets).toFile(exportFileName())
}
