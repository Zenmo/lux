// ECharts option builders from the toUiJson payload, themed with LUX dataviz tokens + DESIGN.md §8 rules:
// grid = --lux-border, axis labels = --lux-text-faint (12px), series colours from dataviz, series differ in
// SHAPE (solid vs dashed) not colour alone, capacity = red dashed line + right-edge label.
//
// The builders return ECharts option objects; ChartPanel consumes them via `build: () => option` and reuses the
// instance (setOption), so switching a chart's mode just re-runs the builder. Return type is left as the
// inferred option literal (assignable to ChartPanel's `() => any`); the JS↔TS boundary import of `cssVar` from
// format.js is fine under moduleResolution:bundler.
import { cssVar } from './format.js'
import { t, tf } from './i18n/labels.js'
import type { LabelKey } from './i18n/labels.js'

// A-16 sweep (27 Jul 2026): every user-visible text in this file reads from the string table, so the NL/EN
// header switch reaches the chart internals too (series names, axis names, capacity markers, tooltips). The
// option builders are called from `$derived` in the panels, and `t()` reads the reactive language state on
// every call, so a switch re-renders the charts without a reload.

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
export type NetLoadMode = 'jaar' | 'seizoen' | 'dagnacht' | 'week'
/** ChartBatteries: één weekslice uit de serializer (piekweek bij storeTotalAssetFlows, anders vaste week). */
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
/** Periode-keuze van ChartBatteries (radio_period case 3/1/2; "live" bestaat headless niet). */
export type BatteryMode = 'jaar' | 'winter' | 'zomer'
/** ChartCO2: één drager uit het co2-serializerblok (maandreeks + jaartotaal, in kg). */
export interface Co2Carrier {
  carrier?: string
  monthly_kg?: number[] | null
  total_kg?: number | null
}
export interface Co2Data {
  carriers?: Co2Carrier[] | null
}
/** Drager-selectie van ChartCO2 (cb_energyCarrierSelection): een enum-naam of p_totalName = 'Totaal'. */
export type Co2Selection = string
// ---- L5.3: kosten-payloadvormen (serializer modelCostsOf/gcCostsOf) ---------------------------------------------
/** ChartEnergyCosts: één drager uit het energy-kostenblok (maandreeksen + jaartotalen, in euro's). */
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
/** ChartCAPEXAndOPEX: één actief asset-type met catalogus-levensduur en jaarlijkse CAPEX/OPEX. */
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
/** ChartConnectionCosts: de vier jaarcomponenten + de maandopbouw van de stapelstaafjes. */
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
/** ChartTotalCosts: de drie jaarposten + som. */
export interface TotalCostsData {
  energy_eurpyr?: number | null
  connection_eurpyr?: number | null
  capexOpex_eurpyr?: number | null
  total_eurpyr?: number | null
}
/** Het kostenblok: model-scope (energy+capexOpex) of per-GC (ook connection+total). */
export interface CostsData {
  tariffsAvailable?: boolean
  energy?: EnergyCostsData | null
  capexOpex?: CapexOpexData | null
  connection?: ConnectionCostsData | null
  total?: TotalCostsData | null
}

// ---- E5: type scale and font, read from the tokens ------------------------------------------------------------
// ECharts draws to a canvas and cannot read CSS custom properties, so the tokens are resolved here at build
// time — exactly the way every colour in this file already is (cssVar). Two rules from lux-tokens.css apply:
//   - the type scale is 12/13/15/18/24/34/48 px and text is NEVER smaller than 12 px (lux-tokens.css:42).
//     The E0 audit counted 17 values below that floor in this file (3 x 10 px, 14 x 11 px); they all land on
//     --lux-text-xs, and every other fontSize in the file reads the same token instead of a literal 12.
//   - all chart text follows --lux-font-body, which is Source Sans 3 since 27 juli (Auke: three fonts only —
//     the Holon faces stay for display titles and headings, body and UI text moved to Source Sans 3). It read
//     HOLONline2 until then. Nothing set fontFamily before, so every label rendered in the canvas default
//     sans-serif; the token is what is read here, so this line follows the token wherever it goes next.
// STYLE VALUES ONLY: the strings of this file are A-19 ground; the two token names below are the only ones added.
function chartFontSize(): number {
  return parseFloat(cssVar('--lux-text-xs')) || 12
}
function chartTextStyle() {
  return { fontFamily: cssVar('--lux-font-body'), fontSize: chartFontSize() }
}

// Non-colour cue for the bar / stacked-bar / pie series (E0 audit §7 row 9: those series carried the "which
// series is this" distinction in the legend swatch COLOUR alone, which a colourblind reader cannot use — the
// line charts were already correct, solid vs dashed). ECharts paints a decal over the fill AND repeats it on
// the legend symbol, so one hatch keys the legend, the bar and the prose chip in ResultsPanel at once.
// Numbers only: symbol ('rect') and ink (20 % black) are ECharts' own defaults, so no string literal enters
// this file. Angle is the discriminator, and it survives complete colour loss.
const DECAL: ReadonlyArray<Record<string, unknown>> = [
  { dashArrayX: [1, 0], dashArrayY: [4, 4], rotation: Math.PI / 4 },   // 0  hatch, 45 degrees
  { dashArrayX: [1, 0], dashArrayY: [4, 4], rotation: -Math.PI / 4 },  // 1  hatch, 135 degrees
  { dashArrayX: [1, 0], dashArrayY: [3, 5], rotation: 0 },             // 2  horizontal bands
  { dashArrayX: [1, 0], dashArrayY: [3, 5], rotation: Math.PI / 2 },   // 3  vertical bands
  { dashArrayX: [[5, 6], [6, 5]], dashArrayY: [5, 6], rotation: 0 },   // 4  offset dots
  { dashArrayX: [[8, 8], [8, 8]], dashArrayY: [8, 8], rotation: 0 },   // 5  checkerboard
]
/** The decal pattern for series/slice index i, cycling through the six above. */
function decal(i: number): Record<string, unknown> {
  return DECAL[i % DECAL.length]
}

function axisBase() {
  const border = cssVar('--lux-border')
  const faint = cssVar('--lux-text-faint')
  return {
    axisLine: { lineStyle: { color: border } },
    axisTick: { show: false },
    axisLabel: { color: faint, fontSize: chartFontSize() },
    splitLine: { lineStyle: { color: border, opacity: 0.6 } },
  }
}
function tooltipBase() {
  return {
    trigger: 'axis',
    backgroundColor: cssVar('--lux-overlay'),
    borderColor: cssVar('--lux-border-strong'),
    textStyle: { color: cssVar('--lux-text'), fontSize: chartFontSize() },
    axisPointer: { type: 'line', lineStyle: { color: cssVar('--lux-border-strong') } },
  }
}
/** The 12 short month names from the string table, lower-cased — the compact axis labels. */
const MONTHS = (): string[] => monthsShort().map((m) => m.toLowerCase())
/** The 12 short month names from the string table, as written there (Jan … Dec). */
export function monthsShort(): string[] {
  return Array.from({ length: 12 }, (_, i) => t(`common.month.short.${i + 1}` as LabelKey))
}
/** The 7 short weekday names from the string table (ma … zo), Monday first — see JAN1_DOW. */
export function dowShort(): string[] {
  return Array.from({ length: 7 }, (_, i) => t(`common.dow.short.${i + 1}` as LabelKey))
}
/** The 12 full month names from the string table (Januari … December). */
export function monthsFull(): string[] {
  return Array.from({ length: 12 }, (_, i) => t(`common.month.full.${i + 1}` as LabelKey))
}

// ── HOW PRECISE A YEAR CHART'S X AXIS SHOULD BE ─────────────────────────────────────────────────────────
/**
 * The tick spacings a time axis may use, in hours: quarters, hours, parts of a day, days, weeks, and the
 * ~month the year charts have always used. Each one lands on a round moment — a quarter, a whole hour,
 * midnight, a multiple of a week — so a tick never falls on 6.37 h.
 */
const AXIS_STEPS_H: readonly number[] = [0.25, 0.5, 1, 2, 3, 4, 6, 8, 12, 24, 48, 72, 120, 168, 240, 336, 504, 730]
/**
 * About how many ticks a window should carry — two numbers, because the bands' labels are not the same
 * width. "mrt" and "12 mrt" stand this close together happily; "ma 12 mrt 14:15" needs the room of three.
 */
const AXIS_TICKS = 7
const AXIS_TICKS_FINE = 4
const MONTH_LEN_D: readonly number[] = [31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31]
/** The last minute the flat year has. Past it there is no date to name, and a tick may land exactly on 8760. */
const YEAR_MIN = 365 * 24 * 60

/**
 * An hour of the year as the calendar moment it is, on the same flat non-leap year the rest of this file
 * counts in (dayStamp below, and the engine's own 8760 h run).
 *
 * Minutes first, then days: `hour` arrives as a float off the axis, and taking the remainder of it directly
 * turns 14.999999 into 14:59 instead of 15:00.
 */
function calAt(hour: number): { day: number; month: number; hh: number; mm: number; dow: number } {
  const min = Math.min(Math.max(0, Math.round(hour * 60)), YEAR_MIN - 1)
  const minOfDay = min % 1440
  const doy = Math.floor(min / 1440)
  let d = doy, m = 0
  while (m < 11 && d >= MONTH_LEN_D[m]) { d -= MONTH_LEN_D[m]; m++ }
  // Same calendar the weekday/weekend split counts in (JAN1_DOW, below) — one year, one first Monday.
  return { day: d + 1, month: m, hh: Math.floor(minOfDay / 60), mm: minOfDay % 60, dow: (doy + JAN1_DOW) % 7 }
}
const pad2 = (n: number): string => String(n).padStart(2, '0')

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
export function timeAxis(span: number, full = 8760, startHour = 0): { interval: number; formatter: (h: number) => string } {
  const width = span > 0 && isFinite(span) ? span : full
  const pick = (want: number): number =>
    AXIS_STEPS_H.find((st) => st >= width / want) ?? AXIS_STEPS_H[AXIS_STEPS_H.length - 1]
  let interval = pick(AXIS_TICKS)
  if (interval < 24) interval = pick(AXIS_TICKS_FINE)   // the long labels get fewer, wider slots
  const months = MONTHS()
  // `Math.min(11, …)` rather than `% 12`: the last tick of a full year sits ON 8760, and a modulo sends it
  // back round to January — the old axis ended "… nov dec jan". A year has one December and stops there.
  if (interval >= 730) {
    // Past the twelfth slot there is no thirteenth month, only the instant the year ends on — and a tick
    // sits exactly there, at 8760. Blank rather than clamped: clamping printed "dec" twice in a row.
    return {
      interval,
      formatter: (h: number) => {
        const i = Math.round((h + startHour) / 730)
        return i > 11 ? '' : months[i] || ''
      },
    }
  }
  if (interval >= 24) {
    return { interval, formatter: (h: number) => { const c = calAt(h + startHour); return `${c.day} ${months[c.month]}` } }
  }
  const dows = dowShort()
  return {
    interval,
    formatter: (h: number) => {
      const c = calAt(h + startHour)
      return `${dows[c.dow]} ${c.day} ${months[c.month]} ${pad2(c.hh)}:${pad2(c.mm)}`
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
  for (let v = first; v <= to + 1e-6 && out.length < 400; v += interval) out.push(Math.round(v * 1e6) / 1e6)
  return out
}

/**
 * A whole x axis over a stretch of the year, labelled and ticked to the window the reader is looking at.
 * `min`/`max` are the axis's own bounds in hours of the year; `range` is the zoom inside them, when there is
 * one — the ticks follow the zoom, the bounds do not (a time bar keeps its full scale under the picture).
 */
function timeXAxis(min: number, max: number, range?: { min: number; max: number } | null) {
  const ax = timeAxis(range ? range.max - range.min : max - min, max - min)
  const lo = range ? Math.max(min, range.min) : min
  const hi = range ? Math.min(max, range.max) : max
  const values = tickValues(lo, hi, ax.interval)
  const base = axisBase()
  return {
    type: 'value', min, max, interval: ax.interval, ...base,
    // `hideOverlap`: the finest band's labels are long, and a window that happens to fit five of them side
    // by side must drop one rather than print them over each other.
    axisLabel: { ...base.axisLabel, formatter: ax.formatter, hideOverlap: true, customValues: values },
    splitLine: { ...base.splitLine, customValues: values },
  }
}

/** A moment as words, for a tooltip head: the same reading as the finest axis band. */
export function timeStamp(hour: number): string {
  const c = calAt(hour)
  return `${dowShort()[c.dow]} ${c.day} ${MONTHS()[c.month]} ${pad2(c.hh)}:${pad2(c.mm)}`
}
export function yearHandleLabel(h: number): string {
  const c = calAt(h)
  return `${c.day} ${MONTHS()[c.month]}`
}

/**
 * Split a signed series at its zero crossings, so the two clamped halves never share a stretch of x.
 *
 * Feedback batch 4, "there is import and export in the graph between two samples I can hover over. This
 * should not be possible": between two neighbouring samples of opposite sign the chart drew BOTH fills over
 * the WHOLE gap — the afname half ran +700 → 0 across it while the teruglevering half ran 0 → -3000 across
 * that same stretch. Inserting the point where the line actually crosses zero gives each half its own
 * sub-interval: left of the crossing only one is non-zero, right of it only the other, and they touch at
 * exactly one x. The net line is built from the same list, so all three series share one set of x values and
 * one axis pointer lands on all of them.
 */
function withZeroCrossings(pts: ReadonlyArray<readonly [number, number]>): Array<[number, number]> {
  const out: Array<[number, number]> = []
  for (let i = 0; i < pts.length; i++) {
    const [x, y] = pts[i]
    out.push([x, y])
    const next = pts[i + 1]
    if (!next) continue
    const [x2, y2] = next
    // Strictly opposite signs only: a sample that already IS zero is the crossing, and needs no help.
    if ((y < 0 && y2 > 0) || (y > 0 && y2 < 0)) out.push([x + (x2 - x) * (y / (y - y2)), 0])
  }
  return out
}

/**
 * The net-load line over the two clamped halves (feedback batch 4: "can you draw a line that represents the
 * net load, besides the import and export in the same graph?"). It carries the SAME numbers as the fills —
 * above zero it runs along the top of the afname area, below zero along the bottom of the teruglevering one —
 * but as ONE continuous trace in the theme's own ink, so the balance can be followed straight through zero
 * instead of being read off two fills that each stop at the axis. It is also the series the tooltip quotes:
 * it is the only one of the three that holds the true value at every x.
 */
function netLineSeries(pts: ReadonlyArray<readonly [number, number]>, width: number) {
  return {
    name: seriesName.net(), type: 'line', showSymbol: false, z: 3,
    data: pts.map(([x, y]) => [x, y]),
    lineStyle: { width, color: cssVar('--dv-net'), opacity: 0.9 },
  }
}

// WHY NO `sampling: 'lttb'` ON THE THREE BALANCE SERIES, measured on the running app (20 Aug 2026):
// lttb re-samples each series SEPARATELY, on its own y values, and it hands the tooltip the sampled point.
// With 418 interpolated zero points now in the year series, the bucket that covers a deep export hour could
// return the CROSSING instead of the trough - hovering hour 2121 (true -15.765 kW) read "0 kW (afname)",
// which is the very complaint of feedback batch 4. Both builders already downsample in JS before ECharts sees
// the data (the year one to 3h buckets keyed on the largest |value|, so the sign extreme survives), so lttb
// was a second, different reducer stacked on a deliberate first one. Dropping it makes the drawn line, the
// crossings and the quoted number the same numbers: ~3.3k points over three line series, which ECharts draws
// without breaking a sweat.

/**
 * THE NAME EVERY TOGGLEABLE SERIES CARRIES, in one place.
 *
 * The legend under a chart in the results column is clickable, and a click hides the series it names through
 * ECharts' `legend.selected`, which addresses a series BY NAME. So the name is now a contract between this
 * file and ResultsPanel, not an incidental string: read it from here on both sides and the two cannot drift.
 *
 * Two of these were drifting already. `yearBalanceOption` hardcoded the Dutch 'teruglevering'/'afname' while
 * `windowBalanceOption` built the same two names through `t()`, so on the English interface the same two
 * series were called different things depending only on the chosen period - invisible until something started
 * addressing them by name. Both read `t()` now.
 *
 * The label a legend ROW shows is a separate matter and stays where it was: `gridCurveRows` names the
 * day/night and week/weekend curves 'Overdag' / 'Weekdagen' while the chart calls those series 'overdag' /
 * 'weekdagen'. The row keeps its own wording and addresses the series through `ldc(key)`, so no text moves.
 */
export const seriesName = {
  consumption: (): string => 'verbruik',
  production: (): string => 'productie',
  feedin: (): string => t('common.feedin'),
  offtake: (): string => t('common.offtake'),
  net: (): string => t('results.prof.carrier.net'),
  /** The contracted-capacity lines of ChartNetbelasting, named exactly as their legend row reads. */
  capDelivery: (known: boolean): string => t('rc.grid.importLimit') + (known ? '' : ` (${t('common.estimated')})`),
  capFeedin: (known: boolean): string => t('rc.grid.exportLimit') + (known ? '' : ` (${t('common.estimated')})`),
  /** One duration curve, keyed the way `gridCurveRows` keys its rows. */
  ldc: (key: string): string => {
    switch (key) {
      case 'summer': return t('chart.ldc.summerWeek')
      case 'winter': return t('chart.ldc.winterWeek')
      case 'daytime': return 'overdag'
      case 'nighttime': return "'s nachts"
      case 'weekday': return 'weekdagen'
      case 'weekend': return 'weekenddagen'
      default: return t('chart.ldc.year')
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
 * The series that carries a chart's REFERENCE lines - the zero rule and the contracted-capacity envelope.
 *
 * They used to hang off the 'teruglevering' and 'afname' series, which was harmless until those two became
 * toggleable: hiding the export half took the zero rule down with it, and hiding the import half took the
 * capacity envelope. Measured on the running chart: an ECharts series with `data: []` still draws its
 * markLine, so the reference lines get a carrier of their own. It is never named in a `legend.selected` map,
 * so no legend row can switch it off - which is right, because a reference line is the frame, not a reading.
 */
function decorSeries(lines: Array<Record<string, unknown>>) {
  return { name: '__decor', type: 'line', data: [] as number[][], silent: true,
    markLine: { symbol: 'none', silent: true, data: lines, label: { show: false } } }
}

/** The hovered value, taken from the net line; the clamped halves read 0 on the wrong side of the axis. */
function netAt(ps: Array<{ seriesName?: string; value: [number, number] }>, netName: string): number {
  const net = ps.find((p) => p.seriesName === netName)
  if (net) return net.value[1]
  return ps.reduce((acc, p) => (Math.abs(p.value[1]) > Math.abs(acc) ? p.value[1] : acc), 0)
}

// Net electricity balance over the year. Green below 0 = teruglevering, red above 0 = afname (also stated in
// axis + tooltip so it is not colour-only). 35040 pts → 3h buckets keyed on the largest |value| (below), which
// is the only downsampling this chart does; see the note on netLineSeries for why lttb is not stacked on top.
export function yearBalanceOption(data: YearBalanceData, caps?: NetLoadData, range?: { min: number; max: number } | null) {
  // Downsample 35040 quarter-hourly points to ~2920 (one per 3h bucket = the largest-|magnitude| value, so the
  // sign extreme the green/red visualMap keys on is preserved). x-ordered; keeps the option small + fast.
  const src = data.yearBalance_kW || []
  const bucket = 12 // 12 × 0.25h = 3h
  const pairs: Array<[number, number]> = []
  for (let i = 0; i < src.length; i += bucket) {
    let peak = 0, seen = false
    for (let j = i; j < Math.min(i + bucket, src.length); j++) {
      const v = src[j]
      if (!seen || Math.abs(v) > Math.abs(peak)) { peak = v; seen = true }
    }
    if (seen) pairs.push([i * 0.25, peak])
  }
  const pts = withZeroCrossings(pairs)
  const netSeries = netLineSeries(pts, 1)
  const netName = netSeries.name
  const green = cssVar('--dv-batt') // #009988 teal/green (Tol Vibrant, colourblind-safe)
  const red = cssVar('--dv-cap')    // #cc3311
  // Gecontracteerde-capaciteit-envelop (zelfde bron/stijl als ChartNetbelasting): +afname / -teruglevering,
  // gestreept = geschat. Betekenis via SHAPE (streeplijn) + label, niet kleur alleen.
  const c = caps || {}
  const del = c.contractedDeliveryCapacity_kW, feed = c.contractedFeedinCapacity_kW
  const delKnown = c.deliveryCapacityKnown ?? false, feedKnown = c.feedinCapacityKnown ?? false
  const capData: Array<Record<string, unknown>> = []
  if (del != null && isFinite(del) && del > 0) {
    capData.push({ yAxis: del, lineStyle: { color: red, type: delKnown ? 'solid' : 'dashed', width: delKnown ? 1.2 : 1 },
      label: { formatter: tf(delKnown ? 'chart.cap.delivery' : 'chart.cap.deliveryEst', { kW: Math.round(del) }), color: red, position: 'insideStartTop', fontSize: chartFontSize() } })
  }
  if (feed != null && isFinite(feed) && feed > 0) {
    capData.push({ yAxis: -feed, lineStyle: { color: red, type: feedKnown ? 'solid' : 'dashed', width: feedKnown ? 1.2 : 1 },
      label: { formatter: tf(feedKnown ? 'chart.cap.feedin' : 'chart.cap.feedinEst', { kW: Math.round(feed) }), color: red, position: 'insideStartBottom', fontSize: chartFontSize() } })
  }
  // The zero rule rides with the capacity envelope on the decoration series, so neither half can take it down.
  const zeroLine = { yAxis: 0, lineStyle: { color: cssVar('--lux-border-strong'), width: 1 } }
  return {
    animation: false,
    textStyle: chartTextStyle(),
    grid: { left: 60, right: 16, top: 12, bottom: 46 },
    // Sleepbare periode-selector (geen wheel-zoom -> kaapt de pagina-scroll niet); binnen-drag pant wanneer ingezoomd.
    dataZoom: [
      {
        type: 'slider', xAxisIndex: 0, height: 14, bottom: 6,
        borderColor: cssVar('--lux-border'), backgroundColor: 'transparent',
        fillerColor: green + '22',
        dataBackground: { lineStyle: { color: cssVar('--lux-border'), width: 0.5 }, areaStyle: { color: cssVar('--lux-surface-2') } },
        selectedDataBackground: { lineStyle: { color: green, width: 0.5 }, areaStyle: { color: green + '33' } },
        handleStyle: { color: cssVar('--lux-surface'), borderColor: cssVar('--lux-accent') },
        moveHandleStyle: { color: cssVar('--lux-accent') },
        textStyle: { color: cssVar('--lux-text-faint'), fontSize: chartFontSize() },
        labelFormatter: yearHandleLabel,
      },
      { type: 'inside', xAxisIndex: 0, zoomOnMouseWheel: false, moveOnMouseWheel: false, moveOnMouseMove: true },
    ],
    tooltip: {
      ...tooltipBase(),
      valueFormatter: (v: number) => `${Math.round(v)} kW`,
      formatter: (ps: Array<{ seriesName?: string; value: [number, number] }>) => {
        const h = ps[0].value[0]
        // Feedback batch 4: this read ps[0] — the TERUGLEVERING half — so every import hour was quoted as
        // "0 kW (afname)", because that half is clamped to 0 above the axis. netAt asks the net line instead.
        const kW = netAt(ps, netName)
        const dir = t(kW < 0 ? 'common.feedin' : 'common.offtake')
        const day = Math.floor(h / 24) + 1
        return tf('chart.balans.tooltip', { day, time: `${String(Math.floor(h % 24)).padStart(2, '0')}:00`, kW: Math.round(kW), dir })
      },
    },
    xAxis: timeXAxis(0, 8760, range),
    yAxis: { type: 'value', name: 'kW', nameTextStyle: { color: cssVar('--lux-text-faint') }, ...axisBase() },
    series: [
      // Two clamped area series instead of a visualMap (which crashes on a line): below-zero = teruglevering
      // (green), above-zero = afname (red). Meaning is carried by position (above/below zero) + tooltip text +
      // caption, not colour alone (DESIGN.md §0.3).
      {
        name: seriesName.feedin(), type: 'line', showSymbol: false,
        data: pts.map(([x, y]) => [x, Math.min(y, 0)]),
        lineStyle: { width: 0.6, color: green }, areaStyle: { color: green, opacity: 0.55 },
      },
      {
        name: seriesName.offtake(), type: 'line', showSymbol: false,
        data: pts.map(([x, y]) => [x, Math.max(y, 0)]),
        lineStyle: { width: 0.6, color: red }, areaStyle: { color: red, opacity: 0.5 },
      },
      netSeries,
      decorSeries([zeroLine, ...capData]),
    ],
  }
}

// Typical-week production vs consumption (672 pts). Series differ by SHAPE: production solid, consumption dashed.
export function weekOption(week: WeekSlice | undefined | null) {
  const prod = (week?.production_kW || []).map((v, i) => [i * 0.25, v])
  const cons = (week?.consumption_kW || []).map((v, i) => [i * 0.25, v])
  const days = ['ma', 'di', 'wo', 'do', 'vr', 'za', 'zo']
  return {
    animation: false,
    textStyle: chartTextStyle(),
    grid: { left: 56, right: 16, top: 16, bottom: 26 },
    legend: { show: false },
    tooltip: { ...tooltipBase(), valueFormatter: (v: number) => `${Math.round(v)} kW` },
    xAxis: {
      type: 'value', min: 0, max: 168, interval: 24, ...axisBase(),
      axisLabel: { color: cssVar('--lux-text-faint'), fontSize: chartFontSize(), formatter: (h: number) => days[Math.round(h / 24) % 7] || '' },
    },
    yAxis: { type: 'value', name: 'kW', nameTextStyle: { color: cssVar('--lux-text-faint') }, ...axisBase() },
    series: [
      { name: t('chart.series.production'), type: 'line', data: prod, showSymbol: false, lineStyle: { width: 1.8, color: cssVar('--dv-cat-1') } },
      { name: t('chart.series.consumption'), type: 'line', data: cons, showSymbol: false, lineStyle: { width: 1.8, color: cssVar('--dv-cat-4'), type: 'dashed' } },
    ],
  }
}

// ChartSankey — the whole-area energy flow diagram. Faithful port of ChartSankey/Functions.java f_addFlows: an
// edge is drawn only when its MWh value exceeds AnyLogic's 0.001 threshold; nodes appear only if an edge touches
// them. Values are exact engine getters (self-consumption + per-carrier grid import/export). Colours use LUX
// dataviz tokens (the frontend's own palette) rather than the old AnyLogic colours; the flow VALUES are faithful.
// The node ids stay English/internal; the DISPLAYED name comes from the string table (A-16 sweep).
export const SANKEY_NODE = {
  ownGeneration: '--dv-pv',
  consumption: '--dv-base',
  importElectricity: '--dv-cat-2',
  importGas: '--dv-cat-4',
  importFuel: '--dv-cat-7',
  importHeatNet: '--dv-cap',
  importHydrogen: '--dv-cat-3',
  exportElectricity: '--dv-cat-1',
  exportHydrogen: '--dv-cat-3',
} as const
const sankeyName = (id: keyof typeof SANKEY_NODE): string => t(`chart.sankey.${id}` as LabelKey)

export function sankeyOption(s: SankeyData | undefined | null) {
  const d = s || {}
  const EPS = 0.001 // AnyLogic threshold: only draw a flow above 0.001 MWh
  // [source, target, value] in the AnyLogic f_addFlows order.
  const candidates: Array<[keyof typeof SANKEY_NODE, keyof typeof SANKEY_NODE, number]> = [
    ['ownGeneration', 'consumption', d.selfConsumed_MWh ?? 0],
    ['importElectricity', 'consumption', d.importElectricity_MWh ?? 0],
    ['importGas', 'consumption', d.importMethane_MWh ?? 0],
    ['importFuel', 'consumption', d.importPetroleum_MWh ?? 0],
    ['importHeatNet', 'consumption', d.importHeat_MWh ?? 0],
    ['importHydrogen', 'consumption', d.importHydrogen_MWh ?? 0],
    ['ownGeneration', 'exportElectricity', d.exportElectricity_MWh ?? 0],
    ['ownGeneration', 'exportHydrogen', d.exportHydrogen_MWh ?? 0],
  ]
  const links = candidates
    .filter(([, , v]) => v > EPS)
    .map(([source, target, v]) => ({ source: sankeyName(source), target: sankeyName(target), value: v, srcId: source, tgtId: target }))
  const used = new Set<keyof typeof SANKEY_NODE>()
  for (const l of links) { used.add(l.srcId); used.add(l.tgtId) }
  // A SINK'S NAME SITS INSIDE THE PICTURE. ECharts labels every node on its right, which puts the last
  // column's text off the diagram and against the panel edge, where it wraps or is clipped in a rail this
  // narrow. The nodes that are only ever a target are labelled on their left instead, so both columns read
  // inward and the diagram keeps its full width. Feedback batch 2.
  const isSink = (id: keyof typeof SANKEY_NODE): boolean => links.every((l) => l.srcId !== id)
  const data = [...used].map((id) => ({
    name: sankeyName(id),
    itemStyle: { color: cssVar(SANKEY_NODE[id]) },
    ...(isSink(id) ? { label: { position: 'left' as const } } : {}),
  }))
  return {
    animation: false,
    textStyle: chartTextStyle(),
    tooltip: {
      trigger: 'item',
      backgroundColor: cssVar('--lux-overlay'),
      borderColor: cssVar('--lux-border-strong'),
      textStyle: { color: cssVar('--lux-text'), fontSize: chartFontSize() },
      formatter: (p: { dataType?: string; name?: string; value?: number; data?: { source?: string; target?: string } }) =>
        p.dataType === 'edge'
          ? `${p.data?.source} → ${p.data?.target}<br/>${Math.round(p.value ?? 0).toLocaleString('nl-NL')} MWh`
          : `${p.name}`,
    },
    series: [
      {
        type: 'sankey', left: 8, right: 8, top: 12, bottom: 12,
        nodeWidth: 14, nodeGap: 12, draggable: false,
        emphasis: { focus: 'adjacency' },
        label: { color: cssVar('--lux-text'), fontSize: chartFontSize() },
        lineStyle: { color: 'source', opacity: 0.4, curveness: 0.5 },
        data,
        links,
      },
    ],
  }
}

// ChartNetbelasting — net-load duration curves (belastingduurkrommes). Faithful port of ChartNetbelasting/
// Functions.java f_addDataToPlots: the ELECTRICITY balance sorted from peak delivery (+kW, left) down to peak
// feed-in (-kW, right). `mode` selects the AnyLogic sub-plot (jaar / zomer+winter / dag+nacht / weekdag+weekend).
// The curves are already engine-sorted + downsampled in the serializer; x is the duration as a % of the period.
// Contracted-capacity envelope: +delivery / -feed-in reference lines, dashed+faint when the capacity is estimated
// (AnyLogic: "Geschatte ..." vs "Gecontracteerde ..."), matching the known/estimated styling of the original.
function durationSeries(name: string, curve: DurationCurve | null | undefined, color: string, dashed = false) {
  const arr = curve?.kW || []
  const hours = curve?.hours || 0
  const n = arr.length
  // x = the point's position on the AnyLogic hour-axis; the samples are uniformly index-sampled, so map the
  // downsampled index back onto [0, hours]. Different-length sub-curves (weekday vs weekend) thus keep their
  // true relative widths instead of both being stretched to full width.
  return {
    name, type: 'line', showSymbol: false, sampling: 'lttb',
    data: arr.map((y, i) => [n > 1 ? (i / (n - 1)) * hours : 0, y]),
    lineStyle: { width: 1.6, color, type: dashed ? 'dashed' : 'solid' },
  }
}

export function netLoadOption(nl: NetLoadData | undefined | null, mode: NetLoadMode = 'jaar', hidden: readonly string[] = []) {
  const d = nl || {}
  const netColor = cssVar('--dv-net')
  const blue = cssVar('--dv-cat-2')
  const green = cssVar('--dv-cat-1')
  const cap = cssVar('--dv-cap')

  // AnyLogic ChartNetbelasting colours the first plotted curve blue, the second green (setColor 0/1).
  let series: ReturnType<typeof durationSeries>[]
  if (mode === 'seizoen') {
    series = [
      durationSeries(seriesName.ldc('summer'), d.summer, blue),
      durationSeries(seriesName.ldc('winter'), d.winter, green),
    ]
  } else if (mode === 'dagnacht') {
    series = [
      durationSeries(seriesName.ldc('daytime'), d.daytime, blue),
      durationSeries(seriesName.ldc('nighttime'), d.nighttime, green),
    ]
  } else if (mode === 'week') {
    series = [
      durationSeries(seriesName.ldc('weekday'), d.weekday, blue),
      durationSeries(seriesName.ldc('weekend'), d.weekend, green),
    ]
  } else {
    series = [durationSeries(seriesName.ldc('total'), d.total, netColor)]
  }

  // Contracted-capacity envelope, one flat line each (only when a finite capacity exists).
  const del = d.contractedDeliveryCapacity_kW
  const feed = d.contractedFeedinCapacity_kW
  const delKnown = d.deliveryCapacityKnown ?? false
  const feedKnown = d.feedinCapacityKnown ?? false
  // EACH LIMIT IS ITS OWN SERIES, not a markLine riding on the first curve. Two reasons, both from the
  // clickable legend: hanging them on curve 0 meant switching that curve off switched the limits off with it,
  // and a limit that no series carries has no name for a legend row to address. Empty data, markLine only.
  //
  // AND A LIMIT IS LEFT OUT, not deselected. `legend.selected` is how every other series here is switched off,
  // but measured on the running chart it does NOT reach a markLine whose series has no data: the row said OFF,
  // the option said false, and the dashed line and its label were still drawn - byte-identical PNG. So the
  // limits are filtered at build time instead, which is why this builder takes `hidden` at all.
  const capSeries: Array<Record<string, unknown>> = []
  const capOn = (name: string): boolean => !hidden.includes(name)
  if (del != null && isFinite(del) && del > 0 && capOn(seriesName.capDelivery(delKnown))) {
    capSeries.push({ ...decorSeries([{
      yAxis: del,
      lineStyle: { color: cap, type: delKnown ? 'solid' : 'dashed', width: delKnown ? 1.5 : 1 },
      label: { formatter: tf(delKnown ? 'chart.ldc.capDelivery' : 'chart.ldc.capDeliveryEst', { kW: Math.round(del) }), color: cap, position: 'insideEndTop', fontSize: chartFontSize() },
    }]), name: seriesName.capDelivery(delKnown) })
  }
  if (feed != null && isFinite(feed) && feed > 0 && capOn(seriesName.capFeedin(feedKnown))) {
    capSeries.push({ ...decorSeries([{
      yAxis: -feed,
      lineStyle: { color: cap, type: feedKnown ? 'solid' : 'dashed', width: feedKnown ? 1.5 : 1 },
      label: { formatter: tf(feedKnown ? 'chart.ldc.capFeedin' : 'chart.ldc.capFeedinEst', { kW: Math.round(feed) }), color: cap, position: 'insideEndBottom', fontSize: chartFontSize() },
    }]), name: seriesName.capFeedin(feedKnown) })
  }

  return {
    animation: false,
    textStyle: chartTextStyle(),
    grid: { left: 64, right: 16, top: 16, bottom: 30 },
    // The chart's OWN legend names the curves only. The two limits are real series now, so without this they
    // would appear here too; they are switched from the legend UNDER the chart instead, which is where every
    // other row of this card lives.
    legend: mode === 'jaar'
      ? { show: false }
      : { top: 0, data: series.map((se) => se.name), textStyle: { color: cssVar('--lux-text-faint'), fontSize: chartFontSize() } },
    tooltip: {
      ...tooltipBase(),
      formatter: (ps: Array<{ seriesName: string; value: [number, number] }>) =>
        ps.map((p) => `${p.seriesName}: ${Math.round(p.value[1])} kW`).join('<br/>') +
        `<br/><span style="opacity:.6">${tf('chart.ldc.tooltipDuration', { hours: uur(ps[0].value[0]) })}</span>`,
    },
    xAxis: {
      type: 'value', min: 0, name: t('chart.ldc.axisDuration'), nameLocation: 'middle', nameGap: 22,
      nameTextStyle: { color: cssVar('--lux-text-faint'), fontSize: chartFontSize() }, ...axisBase(),
      axisLabel: { color: cssVar('--lux-text-faint'), fontSize: chartFontSize(), formatter: (v: number) => uur(v) },
    },
    yAxis: { type: 'value', name: 'kW', nameTextStyle: { color: cssVar('--lux-text-faint') }, ...axisBase() },
    series: [...series, ...capSeries],
  }
}

// Compact hour label for the duration axis: "6.3k u" above a thousand, else "512 u".
function uur(h: number): string {
  const u = t('chart.ldc.hourSuffix')
  return h >= 1000 ? `${(h / 1000).toFixed(1)}k ${u}` : `${Math.round(h)} ${u}`
}

// ---- ChartBatteries (L5.1) ------------------------------------------------------------------------------------

// Batterij-SOC. Jaar = de daggemiddelde/kwartier-SOC-reeks uit getBatteriesSOCts_fr (f_addSOC_total r.4-7);
// zomer/winter = de piekweek-slice (f_addSOC_Week r.20-49: zomer rond de hoogste invoeding, winter rond de
// hoogste afname). Y = SOC-fractie 0..1, als % gelabeld. Kleur --dv-batt (origineel:
// uI_Results.v_electricityBaseloadDemandColor — LUX-palet i.p.v. de AnyLogic-kleur; de WAARDEN zijn faithful).
export function batterySocOption(b: BatteriesData | undefined | null, mode: BatteryMode = 'jaar') {
  const d = b || {}
  const batt = cssVar('--dv-batt')
  let pairs: Array<[number, number]>
  let xMax: number
  let interval: number
  let xFormatter: (h: number) => string
  if (mode === 'jaar') {
    const res = d.socResolution_h || 0.25
    const src = d.socYear_fr || []
    // 35.040 kwartierpunten -> per 3-uur-bucket het min- ÉN maxpunt behouden (SOC-excursies mogen niet
    // wegmiddelen; zelfde payload-motief als de 3h-bucketing van de jaarbalans-grafiek hierboven).
    const bucket = Math.max(1, Math.round(3 / res))
    pairs = []
    for (let i = 0; i < src.length; i += bucket) {
      let lo = i, hi = i
      for (let j = i; j < Math.min(i + bucket, src.length); j++) {
        if (src[j] < src[lo]) lo = j
        if (src[j] > src[hi]) hi = j
      }
      const first = Math.min(lo, hi), second = Math.max(lo, hi)
      pairs.push([first * res, src[first]])
      if (second !== first) pairs.push([second * res, src[second]])
    }
    xMax = 8760; interval = 730
    xFormatter = (h) => MONTHS()[Math.round(h / 730) % 12] || ''
  } else {
    const week = mode === 'zomer' ? d.summerWeek : d.winterWeek
    const soc = week?.soc_fr || []
    // x-stap uit de reekslengte: de slice is door de getPeakWeekStart_h-clamp (J_RapidRunData r.760-763)
    // altijd exact 7*24 h, dus 168/lengte = de echte signaalresolutie (0,25 h bij kwartierdata).
    const wres = soc.length ? 168 / soc.length : 0.25
    pairs = soc.map((v, i) => [i * wres, v])
    xMax = 168; interval = 24
    xFormatter = (h) => (h >= 168 ? '' : `d${Math.round(h / 24) + 1}`)
  }
  return {
    animation: false,
    textStyle: chartTextStyle(),
    grid: { left: 52, right: 16, top: 14, bottom: 26 },
    tooltip: {
      ...tooltipBase(),
      formatter: (ps: Array<{ value: [number, number] }>) => {
        const p = ps[0]
        return `${uur(p.value[0])}: SOC ${Math.round(p.value[1] * 100)}%`
      },
    },
    xAxis: {
      type: 'value', min: 0, max: xMax, interval, ...axisBase(),
      axisLabel: { color: cssVar('--lux-text-faint'), fontSize: chartFontSize(), formatter: xFormatter },
    },
    yAxis: {
      type: 'value', min: 0, max: 1, name: 'SOC', nameTextStyle: { color: cssVar('--lux-text-faint') },
      ...axisBase(),
      axisLabel: { color: cssVar('--lux-text-faint'), fontSize: chartFontSize(), formatter: (v: number) => `${Math.round(v * 100)}%` },
    },
    series: [
      {
        name: t('chart.batteries.soc'), type: 'line', showSymbol: false, sampling: 'lttb',
        data: pairs,
        lineStyle: { width: 1.4, color: batt }, areaStyle: { color: batt, opacity: 0.25 },
      },
    ],
  }
}

// "Netto belasting net" in de batterij-piekweek (f_addElectricityGridLoad_Week r.266-366): netto vermogen
// (origineel lijndikte 4.0) + de leverings-/terugleveringscapaciteits-envelop (dikte 1). Labels verbatim
// r.268-280: "Piek leveringscapaciteit" wanneer gecontracteerd bekend, anders "Geschatte piek ...capaciteit";
// het origineel wisselt daarvoor van kleur (known/estimated) — hier gestreept = geschat, zoals de andere kaarten.
export function batteryWeekLoadOption(week: BatteryWeek | undefined | null, caps?: NetLoadData) {
  const w = week || {}
  const net = cssVar('--dv-net')
  const cap = cssVar('--dv-cap')
  const delKnown = caps?.deliveryCapacityKnown ?? false
  const feedKnown = caps?.feedinCapacityKnown ?? false
  const delLabel = t(delKnown ? 'chart.batteries.peakDelivery' : 'chart.batteries.peakDeliveryEst')
  const feedLabel = t(feedKnown ? 'chart.batteries.peakFeedin' : 'chart.batteries.peakFeedinEst')
  // x-stap per reeks uit de lengte (slices/weekaccumulatoren beslaan altijd exact 168 h — zie batterySocOption).
  const toXY = (arr: number[] | null | undefined) => {
    const a = arr || []
    const res = a.length ? 168 / a.length : 0.25
    return a.map((v, i) => [i * res, v] as [number, number])
  }
  return {
    animation: false,
    textStyle: chartTextStyle(),
    grid: { left: 60, right: 16, top: 26, bottom: 26 },
    legend: { top: 0, textStyle: { color: cssVar('--lux-text-faint'), fontSize: chartFontSize() } },
    tooltip: { ...tooltipBase(), valueFormatter: (v: number) => `${Math.round(v)} kW` },
    xAxis: {
      type: 'value', min: 0, max: 168, interval: 24, ...axisBase(),
      axisLabel: { color: cssVar('--lux-text-faint'), fontSize: chartFontSize(), formatter: (h: number) => (h >= 168 ? '' : `d${Math.round(h / 24) + 1}`) },
    },
    yAxis: { type: 'value', name: 'kW', nameTextStyle: { color: cssVar('--lux-text-faint') }, ...axisBase() },
    // Reeks-volgorde als het origineel (r.315-321): eerst de envelop, dan het (dikkere) netto vermogen.
    series: [
      { name: delLabel, type: 'line', showSymbol: false, data: toXY(w.deliveryCapacity_kW),
        lineStyle: { width: 1, color: cap, type: delKnown ? 'solid' : 'dashed' } },
      { name: feedLabel, type: 'line', showSymbol: false, data: toXY(w.feedinCapacity_kW),
        lineStyle: { width: 1, color: cap, type: feedKnown ? 'solid' : 'dashed' } },
      { name: t('chart.batteries.netPower'), type: 'line', showSymbol: false, sampling: 'lttb', data: toXY(w.balance_kW),
        lineStyle: { width: 2.2, color: net } },
    ],
  }
}

// ---- ChartCO2 (L5.2) --------------------------------------------------------------------------------------------

// f_getECName (UI_Results/Functions.java r.289-306) — de NL-dragernamen, verbatim.
export const EC_NAME: Readonly<Record<string, LabelKey>> = {
  ELECTRICITY: 'carrier.electricity',
  HEAT: 'carrier.heat',
  METHANE: 'carrier.gas',
  PETROLEUM_FUEL: 'carrier.fuel',
  HYDROGEN: 'carrier.hydrogen',
  IRON_POWDER: 'carrier.ironPowder',
}
/** The carrier name in the active language; an unknown carrier keeps its raw enum name. */
export function ecName(carrier: string): string {
  const k = EC_NAME[carrier]
  return k ? t(k) : carrier
}

// Dragerkleuren: LUX-tokens, per drager DEZELFDE toewijzing als de sankey-importknopen (consistentie binnen het
// panel). Origineel: uI_Results.cm_consumptionColors (lightGreen/peru/(212,186,157)/(132,132,132)/dodgerBlue/
// (170,39,4)) — kleuren zijn LUX-palet, de WAARDEN zijn faithful. IRON_POWDER zit niet in de sankey -> --dv-cat-6.
const CO2_CARRIER_COLOR: Readonly<Record<string, string>> = {
  ELECTRICITY: '--dv-cat-2',
  METHANE: '--dv-cat-4',
  PETROLEUM_FUEL: '--dv-cat-7',
  HEAT: '--dv-cap',
  HYDROGEN: '--dv-cat-3',
  IRON_POWDER: '--dv-cat-6',
}

// c_monthsOfTheYear (ChartCO2/Variables.xml) — verbatim, incl. "Mar" (niet "mrt").
// A-16 sweep: this now reads the shared 12 short-month rows, which spell March "Mrt" — the one Dutch
// character this sweep changed (the source's "Mar" was a typo the remake carried).
const CO2_MONTHS = monthsShort

/** Maandreeks (kg) voor de selectie: één drager, of 'Totaal' = de elementgewijze som (f_setChartCO2Values r.216-218). */
export function co2MonthlyKg(co2: Co2Data | undefined | null, selected: Co2Selection): number[] {
  const carriers = co2?.carriers || []
  const sum = new Array<number>(12).fill(0)
  for (const c of carriers) {
    if (selected !== 'Totaal' && c.carrier !== selected) continue
    const m = c.monthly_kg || []
    for (let i = 0; i < 12; i++) sum[i] += m[i] ?? 0
  }
  return sum
}

/** Jaartotaal (kg) voor de selectie — de KPI-input van f_setYearlyKPIs (r.222: sumArray over de maanden). */
export function co2TotalKg(co2: Co2Data | undefined | null, selected: Co2Selection): number {
  return co2MonthlyKg(co2, selected).reduce((a, b) => a + b, 0)
}

// Maandelijkse CO2-uitstoot, faithful f_setMonthlyChart (ChartCO2/Functions.java r.65-84): waarden in ton
// (kg/1000, r.74), vaste y-schaal 0..max*1,2 (r.81-82), maandlabels c_monthsOfTheYear. Eén staafkleur voor
// alle maanden én alle drager-selecties — zo doet het origineel het ook (r.75: altijd v_electricityDemandColor,
// lightGreen); hier --dv-cat-1 uit het LUX-palet.
export function co2MonthlyOption(co2: Co2Data | undefined | null, selected: Co2Selection) {
  const ton = co2MonthlyKg(co2, selected).map((kg) => kg / 1000)
  const maxTon = Math.max(...ton, 0) * 1.2 // r.81-82: setFixedScale(0, max*1.2)
  const bar = cssVar('--dv-cat-1')
  return {
    animation: false,
    textStyle: chartTextStyle(),
    grid: { left: 56, right: 16, top: 14, bottom: 26 },
    tooltip: {
      ...tooltipBase(),
      valueFormatter: (v: number) => `${v.toLocaleString('nl-NL', { maximumFractionDigits: 1 })} ton`,
    },
    xAxis: { type: 'category', data: CO2_MONTHS(), ...axisBase(), splitLine: { show: false } },
    yAxis: {
      type: 'value', min: 0, max: maxTon > 0 ? maxTon : 1, name: 'ton CO₂',
      nameTextStyle: { color: cssVar('--lux-text-faint') }, ...axisBase(),
      axisLabel: { color: cssVar('--lux-text-faint'), fontSize: chartFontSize(),
        formatter: (v: number) => v.toLocaleString('nl-NL', { maximumFractionDigits: 1 }) },
    },
    series: [
      { name: 'CO₂-uitstoot', type: 'bar', data: ton, itemStyle: { color: bar }, barMaxWidth: 26 },
    ],
  }
}

// Totaalverdeling per drager, faithful f_setPieChart (r.328-346): per drager het jaartotaal in ton
// (sumArray/1000, r.332) met de dragernaam (f_getECName). Alleen zichtbaar bij selectie 'Totaal', zoals het
// origineel (button_selectedSupportChart: VisibleCode v_selectedEnergyCarrier == p_totalName). De
// custom-CO2-toevoegingen (r.336-342) bestaan headless niet (map altijd leeg — geen aanroeper in de demo's).
export function co2PieOption(co2: Co2Data | undefined | null) {
  const carriers = co2?.carriers || []
  const data = carriers.map((c, i) => ({
    name: ecName(c.carrier ?? '?'),
    value: ((c.total_kg ?? 0) / 1000),
    itemStyle: { color: cssVar(CO2_CARRIER_COLOR[c.carrier ?? ''] ?? '--dv-base'), decal: decal(i) },
  }))
  return {
    animation: false,
    textStyle: chartTextStyle(),
    tooltip: {
      trigger: 'item',
      backgroundColor: cssVar('--lux-overlay'),
      borderColor: cssVar('--lux-border-strong'),
      textStyle: { color: cssVar('--lux-text'), fontSize: chartFontSize() },
      formatter: (p: { name?: string; value?: number; percent?: number }) =>
        `${p.name}: ${(p.value ?? 0).toLocaleString('nl-NL', { maximumFractionDigits: 1 })} ton (${p.percent ?? 0}%)`,
    },
    series: [
      {
        type: 'pie', radius: ['38%', '72%'], center: ['50%', '52%'],
        label: { color: cssVar('--lux-text'), fontSize: chartFontSize(),
          formatter: (p: { name?: string; percent?: number }) => `${p.name} ${p.percent ?? 0}%` },
        labelLine: { lineStyle: { color: cssVar('--lux-border-strong') } },
        itemStyle: { borderColor: cssVar('--lux-surface'), borderWidth: 1.5 },
        data,
      },
    ],
  }
}

// ---- L5.3: de 4 kosten-charts ----------------------------------------------------------------------------------

// f_getAssetName (UI_Results/Functions.java r.1024-1059) — de NL-assetnamen, verbatim (incl. de spelling
// "Elektrische autos" en "Electrolyser" van het origineel).
export const ASSET_NAME: Readonly<Record<string, LabelKey>> = {
  STORAGE_ELECTRIC: 'asset.storageElectric',
  PHOTOVOLTAIC: 'asset.photovoltaic',
  HEAT_PUMP_AIR: 'asset.heatPumpAir',
  PHOTOTHERMAL: 'asset.photothermal',
  WINDMILL: 'asset.windmill',
  ELECTROLYSER: 'asset.electrolyser',
  HYDROGEN_STORAGE: 'asset.hydrogenStorage',
  FUEL_CELL: 'asset.fuelCell',
  DIESEL_GENERATOR: 'asset.dieselGenerator',
  METHANE_GENERATOR: 'asset.methaneGenerator',
  GAS_BURNER: 'asset.gasBurner',
  ELECTRIC_VEHICLE: 'asset.electricVehicle',
  ELECTRIC_VAN: 'asset.electricVan',
  ELECTRIC_TRUCK: 'asset.electricTruck',
  HYDROGEN_TRUCK: 'asset.hydrogenTruck',
}
/** The asset name in the active language; an unknown asset keeps its raw enum name. */
export function assetName(asset: string): string {
  const k = ASSET_NAME[asset]
  return k ? t(k) : asset
}

/**
 * Maandreeksen (euro) voor de EC-selectie: één drager of 'Totaal' = elementgewijze som over de dragers —
 * exact f_setChartEnergyCostsValues r.325-331 (som per EC, daarna netto = import − export per maand).
 */
export function energyCostsMonthly(costs: EnergyCostsData | undefined | null, selected: string):
  { imp: number[]; exp: number[]; net: number[] } {
  const imp = new Array<number>(12).fill(0)
  const exp = new Array<number>(12).fill(0)
  for (const c of costs?.carriers || []) {
    if (selected !== 'Totaal' && c.carrier !== selected) continue
    const mi = c.monthlyImport_eur || [], me = c.monthlyExport_eur || []
    for (let i = 0; i < 12; i++) { imp[i] += mi[i] ?? 0; exp[i] += me[i] ?? 0 }
  }
  return { imp, exp, net: imp.map((v, i) => v - exp[i]) }
}

/** Jaartotalen (euro) voor de selectie — de KPI-input van f_setYearlyKPIs (r.333-335: sumArray per reeks). */
export function energyCostsTotals(costs: EnergyCostsData | undefined | null, selected: string):
  { imp: number; exp: number; net: number } {
  const m = energyCostsMonthly(costs, selected)
  const sum = (a: number[]) => a.reduce((x, y) => x + y, 0)
  return { imp: sum(m.imp), exp: sum(m.exp), net: sum(m.net) }
}

// Maandelijkse energiekosten, faithful f_setMonthlyChart (ChartEnergyCosts r.121-158): importkosten- en
// exportopbrengst-staafjes (afgerond op 2 decimalen, r.130/135) met vaste schaal 0..max*1,2+1 (r.149-152) en
// de netto-kostenlijn op een symmetrische as −max..max (r.153, plot_netEnergyCostsMonthly). Kleuren: import =
// v_electricityDemandColor (lightGreen) → --dv-cat-1; export = v_electricitySupplyColor (yellow) → --dv-pv;
// netto = v_netECCostColor (black) → --dv-net (flipt met het thema). LUX-palet, waarden faithful.
export function energyCostsOption(costs: EnergyCostsData | undefined | null, selected: string) {
  const m = energyCostsMonthly(costs, selected)
  const r2 = (v: number) => Math.round(v * 100) / 100 // roundToDecimal(x, 2), r.124/130/135/139
  const imp = m.imp.map(r2), exp = m.exp.map(r2), net = m.net.map(r2)
  let maxChart = 0
  for (let i = 0; i < 12; i++) maxChart = Math.max(maxChart, m.imp[i], m.exp[i]) // r.142
  maxChart = maxChart * 1.2 + 1 // r.149-150 (+1 tegen [0 0]-asfouten bij een inactieve drager)
  const impColor = cssVar('--dv-cat-1')
  const expColor = cssVar('--dv-pv')
  const netColor = cssVar('--dv-net')
  const eur = (v: number) => `€ ${v.toLocaleString('nl-NL', { maximumFractionDigits: 0 })}`
  return {
    animation: false,
    textStyle: chartTextStyle(),
    grid: { left: 64, right: 64, top: 26, bottom: 26 },
    legend: { top: 0, textStyle: { color: cssVar('--lux-text-faint'), fontSize: chartFontSize() } },
    tooltip: { ...tooltipBase(), valueFormatter: (v: number) => eur(v) },
    xAxis: { type: 'category', data: MONTHS, ...axisBase(), splitLine: { show: false } },
    yAxis: [
      { // staafjes-as: vaste schaal 0..max*1,2+1 (r.151-152)
        type: 'value', min: 0, max: maxChart, name: '€', nameTextStyle: { color: cssVar('--lux-text-faint') },
        ...axisBase(),
        axisLabel: { color: cssVar('--lux-text-faint'), fontSize: chartFontSize(), formatter: (v: number) => v.toLocaleString('nl-NL', { maximumFractionDigits: 0 }) },
      },
      { // netto-lijn-as: symmetrisch −max..max (r.153, setFixedVerticalScale)
        type: 'value', min: -maxChart, max: maxChart, name: t('chart.axis.netEur'), nameTextStyle: { color: cssVar('--lux-text-faint') },
        ...axisBase(), splitLine: { show: false },
        axisLabel: { color: cssVar('--lux-text-faint'), fontSize: chartFontSize(), formatter: (v: number) => v.toLocaleString('nl-NL', { maximumFractionDigits: 0 }) },
      },
    ],
    series: [
      { name: 'Importkosten', type: 'bar', data: imp, itemStyle: { color: impColor, decal: decal(0) }, barMaxWidth: 16 },
      { name: 'Exportopbrengst', type: 'bar', data: exp, itemStyle: { color: expColor, decal: decal(1) }, barMaxWidth: 16 },
      { name: t('chart.series.netEnergyCosts'), type: 'line', yAxisIndex: 1, data: net, showSymbol: true, symbolSize: 5,
        lineStyle: { width: 2, color: netColor }, itemStyle: { color: netColor } }, // r.146: lineWidth 2, POINT_CIRCLE
    ],
  }
}

/**
 * KPI's van ChartCAPEXAndOPEX voor een asset-selectie of 'Totaal', faithful f_setChartCAPEXAndOPEXValues
 * r.144-197 + f_setYearlyKPIs r.209-212: per asset de catalogus-levensduur; bij 'Totaal' een VASTE levensduur
 * van 20 jaar (r.191-193, zodat alle totalen over dezelfde periode gaan — bewuste keuze van het origineel);
 * lifetime-totalen = jaarbedrag × levensduur.
 */
export function capexOpexKpis(costs: CapexOpexData | undefined | null, selected: string): {
  lifetime_yr: number; capex_eurpyr: number; opex_eurpyr: number
  capexTotal_eur: number; opexTotal_eur: number; combined_eurpyr: number; combinedTotal_eur: number
} {
  let lifetime = 0, capex = 0, opex = 0
  for (const a of costs?.assets || []) {
    if (selected !== 'Totaal' && a.asset !== selected) continue
    if ((a.count ?? 0) > 0) { // r.166-170: alleen assets met aantal > 0 tellen mee / zetten de levensduur
      lifetime = a.lifetime_yr ?? 0
      capex += a.capex_eurpyr ?? 0
      opex += a.opex_eurpyr ?? 0
    }
  }
  if (selected === 'Totaal') lifetime = 20 // r.192-193
  return {
    lifetime_yr: lifetime, capex_eurpyr: capex, opex_eurpyr: opex,
    capexTotal_eur: capex * lifetime, opexTotal_eur: opex * lifetime,
    combined_eurpyr: capex + opex, combinedTotal_eur: (capex + opex) * lifetime,
  }
}

// Maandelijkse aansluitkosten, faithful f_setMonthlyChart (ChartConnectionCosts r.168-228): 12 stapelstaafjes
// met vier componenten — fysiek en contract als jaarbedrag/12 (r.176-177), transport en piek per maand
// (r.183-186) — en vaste schaal 0..max*1,2 (r.221). Serienamen verbatim r.194-209. Kleuren origineel
// purple/red/orange/green → LUX: --dv-cat-6 (magenta), --dv-cap (rood), --dv-cat-4 (oranje), --dv-cat-1
// (groen); waarden faithful.
export function connectionCostsOption(conn: ConnectionCostsData | undefined | null) {
  const c = conn || {}
  const phys = new Array<number>(12).fill(c.monthlyPhysical_eur ?? 0)
  const contract = new Array<number>(12).fill(c.monthlyContract_eur ?? 0)
  const transport = Array.from({ length: 12 }, (_, i) => c.monthlyTransport_eur?.[i] ?? 0)
  const peak = Array.from({ length: 12 }, (_, i) => c.monthlyPeak_eur?.[i] ?? 0)
  let maxChart = 0
  for (let i = 0; i < 12; i++) maxChart = Math.max(maxChart, phys[i] + contract[i] + transport[i] + peak[i]) // r.212-217
  maxChart *= 1.2 // r.221
  const eur = (v: number) => `€ ${v.toLocaleString('nl-NL', { maximumFractionDigits: 0 })}`
  const bar = (name: string, data: number[], token: string, i: number) => ({
    name, type: 'bar', stack: 'kosten', data: data.map((v) => Math.round(v * 100) / 100),
    itemStyle: { color: cssVar(token), decal: decal(i) }, barMaxWidth: 22,
  })
  return {
    animation: false,
    textStyle: chartTextStyle(),
    grid: { left: 64, right: 16, top: 44, bottom: 26 },
    legend: { top: 0, textStyle: { color: cssVar('--lux-text-faint'), fontSize: chartFontSize() } },
    tooltip: { ...tooltipBase(), valueFormatter: (v: number) => eur(v) },
    xAxis: { type: 'category', data: MONTHS, ...axisBase(), splitLine: { show: false } },
    yAxis: {
      type: 'value', min: 0, max: maxChart > 0 ? maxChart : 1, name: '€',
      nameTextStyle: { color: cssVar('--lux-text-faint') }, ...axisBase(),
      axisLabel: { color: cssVar('--lux-text-faint'), fontSize: chartFontSize(), formatter: (v: number) => v.toLocaleString('nl-NL', { maximumFractionDigits: 0 }) },
    },
    series: [ // stapel-volgorde verbatim r.191-209
      bar(t('chart.connCosts.physical'), phys, '--dv-cat-6', 0),
      bar(t('chart.connCosts.fixedContract'), contract, '--dv-cap', 1),
      bar(t('chart.connCosts.transport'), transport, '--dv-cat-4', 2),
      bar(t('chart.connCosts.monthlyPeak'), peak, '--dv-cat-1', 3),
    ],
  }
}

// Totale-kostenverdeling, faithful f_setPieChart (ChartTotalCosts r.68-76): de drie jaarposten als pie, waarden
// roundToInt (r.72), labels + "[€/yr]" verbatim r.73. Kleuren origineel mediumSeaGreen/deepPink/darkOrange
// (map_catagoryToColor, Variables.xml r.20-24) → LUX: --dv-cat-1 / --dv-cat-6 / --dv-cat-4; waarden faithful.
export function totalCostsOption(total: TotalCostsData | undefined | null) {
  const tc = total || {}
  const slices: Array<[string, number | null | undefined, string]> = [
    [t('chart.totalCosts.energy'), tc.energy_eurpyr, '--dv-cat-1'],
    [t('common.gridConnectionCosts'), tc.connection_eurpyr, '--dv-cat-6'],
    ['CAPEX & OPEX', tc.capexOpex_eurpyr, '--dv-cat-4'],
  ]
  const data = slices.map(([name, v, token], i) => ({
    name, value: Math.round(v ?? 0), itemStyle: { color: cssVar(token), decal: decal(i) },
  }))
  return {
    animation: false,
    textStyle: chartTextStyle(),
    tooltip: {
      trigger: 'item',
      backgroundColor: cssVar('--lux-overlay'),
      borderColor: cssVar('--lux-border-strong'),
      textStyle: { color: cssVar('--lux-text'), fontSize: chartFontSize() },
      formatter: (p: { name?: string; value?: number; percent?: number }) =>
        tf('chart.pie.tooltip', { name: p.name ?? '', value: (p.value ?? 0).toLocaleString('nl-NL'), pct: p.percent ?? 0 }),
    },
    series: [
      {
        type: 'pie', radius: ['38%', '72%'], center: ['50%', '52%'],
        label: { color: cssVar('--lux-text'), fontSize: chartFontSize(),
          formatter: (p: { name?: string; percent?: number }) => `${p.name} ${p.percent ?? 0}%` },
        labelLine: { lineStyle: { color: cssVar('--lux-border-strong') } },
        itemStyle: { borderColor: cssVar('--lux-surface'), borderWidth: 1.5 },
        data,
      },
    ],
  }
}

// Batterijcapaciteit-weergave, verbatim f_addBatteryCapacity (ChartBatteries r.211-252): eenheid-schaling
// kWh (<1 MWh) / MWh / GWh (>1000 MWh), daarna afronding: >100 -> geheel, >10 -> 1 decimaal, anders 2 decimalen.
export function batteryCapacityText(cap_MWh: number | null | undefined): { value: string; unit: string } {
  let v = cap_MWh ?? 0
  let unit = 'MWh'
  if (v < 1) { unit = 'kWh'; v = v * 1000 }
  else if (v < 1000) { unit = 'MWh' }
  else if (v > 1000) { unit = 'GWh'; v = v / 1000 }
  v = Math.max(0, v)
  const value = v > 100 ? String(Math.round(v)) : v > 10 ? v.toFixed(1).replace('.', ',') : v.toFixed(2).replace('.', ',')
  return { value, unit }
}

// ---- L5.5 maandweergave (ChartBalans) ---------------------------------------------------------------------------

// Maandelijkse netto-elektriciteitsbalans, faithful f_setMonthlyCharts (ChartBalans/Functions.java r.1158-1207):
// de bestaande jaar-balansreeks (yearBalance_kW, 35.040 kwartierpunten) wordt CLIENT-SIDE naar 12 maandbuckets
// geaggregeerd — teruglevering (balans < 0) en afname (balans >= 0) apart, in kWh (r.1189-1194), /1000 -> MWh
// (r.1202/1205). De dagen-per-maand-tabel + de DODE schrikkeljaar-conditie (r.1176-1179: `%100!=0 && %400==0`
// kan nooit beide waar zijn -> februari blijft altijd 28) zijn bug-compat overgenomen; steps-per-maand =
// roundToInt(dagen*24/resolutie) (r.1187). Kleuren: teruglevering --dv-batt (groen), afname --dv-cap (rood),
// zoals de jaarbalans-envelop; betekenis via positie/legenda, niet kleur alleen.
const BALANS_MONTHS = monthsShort
export function monthlyBalanceBuckets(yearBalance_kW: number[] | null | undefined, timeStep_h: number):
  { export_MWh: number[]; import_MWh: number[] } {
  const bal = yearBalance_kW || []
  const res = timeStep_h > 0 ? timeStep_h : 0.25
  // r.1176: vaste dagen-per-maand; de schrikkeljaar-tak (r.1177-1179) vuurt nooit -> hier weggelaten, feb = 28.
  const daysPerMonth = [31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31]
  const exp = new Array<number>(12).fill(0)
  const imp = new Array<number>(12).fill(0)
  let stepsInPreviousMonths = 0
  for (let i = 0; i < 12; i++) {
    const stepsInThisMonth = Math.round((daysPerMonth[i] * 24) / res) // roundToInt, r.1187
    for (let j = stepsInPreviousMonths; j < stepsInPreviousMonths + stepsInThisMonth; j++) {
      const v = bal[j]
      if (v == null) continue // array-guard (het origineel loopt exact tot 35.040; defensief bij deelruns)
      if (v < 0) exp[i] += -v * res // r.1189-1190 (kWh)
      else imp[i] += v * res         // r.1192-1193
    }
    stepsInPreviousMonths += stepsInThisMonth
  }
  return { export_MWh: exp.map((v) => v / 1000), import_MWh: imp.map((v) => v / 1000) } // r.1202/1205
}

export function monthlyBalanceOption(yearBalance_kW: number[] | null | undefined, timeStep_h: number) {
  const m = monthlyBalanceBuckets(yearBalance_kW, timeStep_h)
  const green = cssVar('--dv-batt')
  const red = cssVar('--dv-cap')
  const mwh = (v: number) => `${v.toLocaleString('nl-NL', { maximumFractionDigits: 0 })} MWh`
  return {
    animation: false,
    textStyle: chartTextStyle(),
    grid: { left: 60, right: 16, top: 28, bottom: 26 },
    legend: { top: 0, textStyle: { color: cssVar('--lux-text-faint'), fontSize: chartFontSize() } },
    tooltip: { ...tooltipBase(), valueFormatter: (v: number) => mwh(v) },
    xAxis: { type: 'category', data: BALANS_MONTHS(), ...axisBase(), splitLine: { show: false } },
    yAxis: {
      type: 'value', min: 0, name: 'MWh', nameTextStyle: { color: cssVar('--lux-text-faint') }, ...axisBase(),
      axisLabel: { color: cssVar('--lux-text-faint'), fontSize: chartFontSize(), formatter: (v: number) => v.toLocaleString('nl-NL', { maximumFractionDigits: 0 }) },
    },
    series: [
      { name: 'teruglevering', type: 'bar', data: m.export_MWh, itemStyle: { color: green, decal: decal(0) }, barMaxWidth: 18 },
      { name: 'afname', type: 'bar', data: m.import_MWh, itemStyle: { color: red, decal: decal(1) }, barMaxWidth: 18 },
    ],
  }
}

// ---- L5.5 apparaten-uitsplitsing (ChartProfielen) ---------------------------------------------------------------

/** Eén asset-flow uit het serializer-blok: de faithful enum-naam + het jaartotaal (MWh). */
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

// lm_assetFlowLabels (UI_Results/AOC.UI_Results.xml r.27-43) — de NL-apparaatlabels, VERBATIM.
export const ASSET_FLOW_LABEL: Readonly<Record<string, LabelKey>> = {
  fixedConsumptionElectric_kW: 'flow.fixedConsumptionElectric',
  batteriesChargingPower_kW: 'flow.batteriesCharging',
  batteriesDischargingPower_kW: 'flow.batteriesDischarging',
  CHPProductionElectric_kW: 'flow.chpProductionElectric',
  districtHeatDelivery_kW: 'flow.districtHeatDelivery',
  electricHobConsumption_kW: 'flow.electricHob',
  electrolyserElectricityConsumption_kW: 'flow.electrolyserConsumption',
  evChargingPower_kW: 'flow.evCharging',
  heatPumpElectricityConsumption_kW: 'flow.heatPumpConsumption',
  ptProductionHeat_kW: 'flow.ptProductionHeat',
  pvProductionElectric_kW: 'flow.pvProductionElectric',
  V2GPower_kW: 'flow.v2g',
  windProductionElectric_kW: 'flow.windProductionElectric',
  airConditionersElectricPower_kW: 'flow.airConditioners',
  dieselGeneratorProductionElectric_kW: 'flow.dieselGeneratorElectric',
  methaneGeneratorProductionElectric_kW: 'flow.methaneGeneratorElectric',
  hydrogenFuelCellProductionElectric_kW: 'flow.hydrogenFuelCellElectric',
  // GERECONSTRUEERD: de twee categorieën die zero_engine@6b95330 (PR #309) aan OL_AssetFlowCategories
  // toevoegde hebben in de UI-remake NOG GEEN label — lm_assetFlowLabels (UI_Results/AOC.UI_Results.xml
  // r.27-43) en cm_assetFlowColors (r.45-62) stoppen bij hydrogenFuelCellProductionElectric_kW. Deze twee
  // NL-teksten zijn dus niet team-authored maar in de stijl van de bestaande labels gereconstrueerd, zodat
  // de reeks een naam heeft zodra hij verschijnt in plaats van de kale enum-naam.
  hydrogenForTransport_kW: 'flow.hydrogenForTransport',
  petroleumFuelForTransport_kW: 'flow.petroleumForTransport',
}
/** The asset-flow label in the active language; an unknown category keeps its raw enum name. */
export function assetFlowLabel(category: string): string {
  const k = ASSET_FLOW_LABEL[category]
  return k ? t(k) : category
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
  fixedConsumptionElectric_kW: '--dv-flow-fixed-consumption',
  heatPumpElectricityConsumption_kW: '--dv-flow-heat-pump',
  evChargingPower_kW: '--dv-flow-ev-charging',
  electricHobConsumption_kW: '--dv-flow-electric-hob',
  batteriesChargingPower_kW: '--dv-flow-batteries-charging',
  electrolyserElectricityConsumption_kW: '--dv-flow-electrolyser',
  airConditionersElectricPower_kW: '--dv-flow-air-conditioning',
  pvProductionElectric_kW: '--dv-flow-pv',
  windProductionElectric_kW: '--dv-flow-wind',
  batteriesDischargingPower_kW: '--dv-flow-batteries-discharge',
  CHPProductionElectric_kW: '--dv-flow-chp',
  V2GPower_kW: '--dv-flow-v2g',
  methaneGeneratorProductionElectric_kW: '--dv-flow-methane-generator',
  dieselGeneratorProductionElectric_kW: '--dv-flow-diesel-generator',
  hydrogenFuelCellProductionElectric_kW: '--dv-flow-hydrogen-fuelcell',
  districtHeatDelivery_kW: '--dv-flow-district-heat',
  ptProductionHeat_kW: '--dv-flow-pt-heat',
}
/** Token name for a category — exported so the legend swatch and the band read the same variable. */
export function assetFlowColorVar(category: string | undefined): string {
  return (category && ASSET_FLOW_TOKEN[category]) || '--dv-unknown'
}
/** Resolved colour for a category. `--dv-unknown` is the honest grey for a category nobody has coloured yet. */
export function assetFlowColor(category: string | undefined): string {
  return cssVar(assetFlowColorVar(category))
}

// v_electricAssetFlows (UI_Results/AOC.UI_Results.xml r.74-89) — de elektrische stromen; ChartProfielen
// f_addElectricityFlows_Year (r.49-57) tekent alléén deze categorieën in de elektriciteits-uitsplitsing.
const ASSET_FLOW_ELECTRIC: ReadonlySet<string> = new Set([
  'fixedConsumptionElectric_kW', 'batteriesChargingPower_kW', 'batteriesDischargingPower_kW',
  'CHPProductionElectric_kW', 'electricHobConsumption_kW', 'electrolyserElectricityConsumption_kW',
  'evChargingPower_kW', 'heatPumpElectricityConsumption_kW', 'pvProductionElectric_kW', 'V2GPower_kW',
  'windProductionElectric_kW', 'airConditionersElectricPower_kW', 'hydrogenFuelCellProductionElectric_kW',
  'dieselGeneratorProductionElectric_kW', 'methaneGeneratorProductionElectric_kW',
])

// v_consumptionAssetFlows (UI_Results/AOC.UI_Results.xml r.64-72) — de verbruiks-stromen; f_addElectricityFlows_Year
// r.51-55 stuurt deze naar de vraag-grafiek en de rest (opwek/teruglevering) naar de aanbod-grafiek.
const ASSET_FLOW_CONSUMPTION: ReadonlySet<string> = new Set([
  'fixedConsumptionElectric_kW', 'batteriesChargingPower_kW', 'districtHeatDelivery_kW',
  'electricHobConsumption_kW', 'electrolyserElectricityConsumption_kW', 'evChargingPower_kW',
  'heatPumpElectricityConsumption_kW', 'airConditionersElectricPower_kW',
])

/** Zijn er elektrische asset-flows om uit te splitsen? (lege staat = geen apparaat-detail). */
export function hasAssetFlows(flows: AssetFlow[] | null | undefined): boolean {
  return (flows || []).some((f) => f.category && ASSET_FLOW_ELECTRIC.has(f.category))
}

// Apparaten-uitsplitsing: horizontale staven van het jaartotaal (MWh) per actief ELEKTRISCH apparaat, gesplitst
// in verbruik (v_consumptionAssetFlows) en opwek/teruglevering — faithful ChartProfielen f_addElectricityFlows_Year
// (r.49-57). Categorie-volgorde = de enum-/serializer-volgorde (activeAssetFlows is een EnumSet -> ordinal). Twee
// series geven een nette legenda; kleuren uit het LUX-palet (--dv-cat-4 verbruik, --dv-pv opwek) i.p.v. de
// AnyLogic cm_assetFlowColors — de WAARDEN (jaarintegralen) zijn faithful.
export function assetFlowsOption(flows: AssetFlow[] | null | undefined) {
  const electric = (flows || []).filter((f) => f.category && ASSET_FLOW_ELECTRIC.has(f.category))
  const cats = electric.map((f) => f.category as string)
  const labels = cats.map((c) => assetFlowLabel(c))
  const consumeColor = cssVar('--dv-cat-4')
  const supplyColor = cssVar('--dv-pv')
  // yAxis category: staven van boven naar beneden in serializer-volgorde -> array omdraaien (ECharts tekent
  // de eerste categorie onderaan).
  const idx = cats.map((_, i) => i).reverse()
  const yLabels = idx.map((i) => labels[i])
  const consumeData = idx.map((i) => (ASSET_FLOW_CONSUMPTION.has(cats[i]) ? Math.abs(electric[i].integral_MWh ?? 0) : null))
  const supplyData = idx.map((i) => (ASSET_FLOW_CONSUMPTION.has(cats[i]) ? null : Math.abs(electric[i].integral_MWh ?? 0)))
  const mwh = (v: number) => `${v.toLocaleString('nl-NL', { maximumFractionDigits: 0 })} MWh`
  return {
    animation: false,
    textStyle: chartTextStyle(),
    grid: { left: 8, right: 20, top: 28, bottom: 24, containLabel: true },
    legend: { top: 0, textStyle: { color: cssVar('--lux-text-faint'), fontSize: chartFontSize() } },
    tooltip: {
      ...tooltipBase(),
      formatter: (ps: Array<{ seriesName: string; value: number | null; axisValue: string }>) => {
        const p = ps.find((q) => q.value != null)
        return p ? `${p.axisValue}<br/>${p.seriesName}: ${mwh(p.value as number)}` : ''
      },
    },
    xAxis: {
      type: 'value', min: 0, name: t('chart.axis.mwhPerYear'), nameLocation: 'middle', nameGap: 26,
      nameTextStyle: { color: cssVar('--lux-text-faint'), fontSize: chartFontSize() }, ...axisBase(),
      axisLabel: { color: cssVar('--lux-text-faint'), fontSize: chartFontSize(), formatter: (v: number) => v.toLocaleString('nl-NL', { maximumFractionDigits: 0 }) },
    },
    yAxis: { type: 'category', data: yLabels, ...axisBase(), splitLine: { show: false },
      axisLabel: { color: cssVar('--lux-text-faint'), fontSize: chartFontSize() } },
    series: [
      { name: 'verbruik', type: 'bar', data: consumeData, itemStyle: { color: consumeColor, decal: decal(0) }, barMaxWidth: 16 },
      { name: t('chart.series.supply'), type: 'bar', data: supplyData, itemStyle: { color: supplyColor, decal: decal(1) }, barMaxWidth: 16 },
    ],
  }
}

// ── THE YEAR PROFILE (ChartProfielen f_addElectricityFlows_Year) ────────────────────────────────────────────
// Verbruik and Productie over the whole year, stacked per asset-flow category — the same categories the
// Apparaten bars total up, drawn as a time series instead of as one number each.
//
// WHERE THE RESOLUTION COMES FROM. `J_RapidRunData.storeTotalAssetFlows` decides how the engine kept these
// accumulators: 0.25 h (35 040 samples) when it is on, 24 h daily averages (365) when it is off. The payload
// carries both the flag (`full`) and the measured `resolution_h`, and this file draws whichever it is given.
// The ZOOM follows from that and nothing else: at 24 h there is no finer picture to zoom into, so the chart
// ships no time bar and the panel's zoom tool stays away. `yearFlowsZoomable` is that one decision, exported
// so the panel and the chart cannot disagree about it.

/** The categories one side of the year profile draws, in serializer (enum ordinal) order. */
export function yearFlowSeries(
  flows: AssetFlow[] | null | undefined, kind: 'consumption' | 'production',
): AssetFlow[] {
  const wantConsumption = kind === 'consumption'
  return (flows || []).filter((f) => {
    if (!f.category || !ASSET_FLOW_ELECTRIC.has(f.category)) return false
    if (ASSET_FLOW_CONSUMPTION.has(f.category) !== wantConsumption) return false
    return (f.series_kW?.length ?? 0) > 0
  })
}

/** Is there anything to draw for the year profile at all? (Either side counts.) */
export function hasYearFlows(flows: AssetFlow[] | null | undefined): boolean {
  return yearFlowSeries(flows, 'consumption').length > 0 || yearFlowSeries(flows, 'production').length > 0
}

/**
 * May the reader zoom into the year profile? Only when EVERY series it draws is a full profile — a stack of
 * one full and one daily series has no common finer picture, and offering a zoom that cannot deliver one is
 * the lie this flag exists to prevent.
 */
export function yearFlowsZoomable(flows: AssetFlow[] | null | undefined): boolean {
  const all = [...yearFlowSeries(flows, 'consumption'), ...yearFlowSeries(flows, 'production')]
  return all.length > 0 && all.every((f) => f.full === true)
}

/**
 * `J_RapidRunData.storeTotalAssetFlows`, READ BACK OFF THE PAYLOAD — the one place the frontend decides what
 * the engine kept for this run, and the thing the Periode list is built from (issue #153).
 *
 * The flag is not a field of its own on `ResultsData`: it rides on every `AssetFlow` row as `full`, because
 * that is where it has its consequence — 0.25 h and 35 040 samples when it is on, 24 h daily averages (365)
 * when it is off (RapidRunSerializer.assetFlowsOf). Every row comes out of one accumulator set, so they
 * cannot disagree; `every` rather than `some` is what makes a half-filled payload read as "not the full
 * profile" instead of as one.
 *
 * NO ROWS, NO ANSWER — AND THEN IT IS TRUE. A payload carrying no year series at all says nothing about the
 * flag: the static offline snapshot has no asset flows, and neither does a run older than that block. The
 * engine's own default is true (`J_RapidRunData:23`, and EnergyModel passes true at all three construction
 * sites), so "cannot tell" opens the column the reader has today rather than a degraded one nobody asked for.
 *
 * Note this is a WIDER question than `yearFlowsZoomable`, which asks whether the two panels in front of the
 * reader may be zoomed and so looks only at the electric categories they draw. This one asks what the RUN
 * stored, and the Periode list has to be the same list on every carrier and on both pages.
 */
export function storeTotalAssetFlows(flows: AssetFlow[] | null | undefined): boolean {
  const withSeries = (flows || []).filter((f) => (f.series_kW?.length ?? 0) > 0)
  if (withSeries.length === 0) return true
  // `full` IS the flag; `resolution_h` is the same fact measured off the data, and is what answers for a
  // payload old enough to carry the series but not the flag beside it (ResultsData.AssetFlow).
  return withSeries.every((f) => f.full === true || (f.resolution_h != null && f.resolution_h < 24))
}

/** Hours per sample of the drawn series (they all share one, being one accumulator set). */
function yearFlowResolution(picked: AssetFlow[]): number {
  const r = picked.find((f) => (f.resolution_h ?? 0) > 0)?.resolution_h
  if (r && isFinite(r)) return r
  // No resolution on the wire (an older payload): measure it off the longest series against a 8760 h year.
  const n = Math.max(...picked.map((f) => f.series_kW?.length ?? 0), 1)
  return 8760 / n
}

/** How many samples to collapse into one drawn point, given how wide a stretch is on screen. */
const YEAR_TARGET_POINTS = 2200
function yearBucket(samples: number, res: number, range?: { min: number; max: number } | null): number {
  // The bucket follows the ZOOM, not the data: at full-year view a quarter-hourly series is 35 040 samples
  // and is collapsed ~16:1, and as the reader narrows the time bar the same code hands back finer buckets
  // until, about a fortnight in, it is drawing the raw quarter-hours. That is what makes the zoom worth
  // offering — a fixed bucket would let you magnify a smooth line and never reach the profile underneath.
  const visible = range ? Math.max(1, Math.round((range.max - range.min) / res)) : samples
  return Math.max(1, Math.ceil(visible / YEAR_TARGET_POINTS))
}

/**
 * Mean per bucket, NOT peak. On a stack the parts have to keep summing to the whole: taking each series'
 * own extreme inside a bucket would pick a different quarter-hour per series and draw a total that never
 * happened. (The net-balance year chart does take the extreme — it is one signed line, where preserving the
 * sign extreme is the point, and there is no total to break.)
 */
function bucketMean(src: readonly number[], bucket: number): Array<[number, number]> {
  if (bucket <= 1) return src.map((v, i) => [i, v] as [number, number])
  const out: Array<[number, number]> = []
  for (let i = 0; i < src.length; i += bucket) {
    const to = Math.min(i + bucket, src.length)
    let sum = 0
    for (let j = i; j < to; j++) sum += src[j]
    out.push([i, sum / (to - i)])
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
  kind: 'consumption' | 'production',
  range?: { min: number; max: number } | null,
  bar = true,
) {
  const picked = yearFlowSeries(flows, kind)
  const res = yearFlowResolution(picked)
  const samples = Math.max(...picked.map((f) => f.series_kW?.length ?? 0), 1)
  const bucket = yearBucket(samples, res, range)
  const zoomable = bar && picked.length > 0 && picked.every((f) => f.full === true)
  const hours = samples * res
  const accent = cssVar('--lux-accent-fill')
  return {
    animation: false,
    textStyle: chartTextStyle(),
    grid: { left: 60, right: 16, top: 12, bottom: zoomable ? 46 : 26 },
    // The time bar exists only where there is something finer to reach — see the header note.
    dataZoom: zoomable
      ? [
          { type: 'slider', xAxisIndex: 0, height: 14, bottom: 6,
            borderColor: cssVar('--lux-border'), backgroundColor: 'transparent', fillerColor: accent + '22',
            dataBackground: { lineStyle: { color: cssVar('--lux-border'), width: 0.5 }, areaStyle: { color: cssVar('--lux-surface-2') } },
            handleStyle: { color: cssVar('--lux-surface-2'), borderColor: cssVar('--lux-border-strong') },
            labelFormatter: yearHandleLabel,
            textStyle: { color: cssVar('--lux-text-faint'), fontSize: chartFontSize() } },
          { type: 'inside', xAxisIndex: 0, zoomOnMouseWheel: false, moveOnMouseWheel: false, moveOnMouseMove: true },
        ]
      : undefined,
    legend: { show: false },
    tooltip: {
      ...tooltipBase(),
      formatter: (ps: Array<{ seriesName: string; value: [number, number] }>) => {
        const rows = ps.map((p) => ({ label: p.seriesName, v: p.value?.[1] ?? 0 }))
          .filter((r) => Math.abs(r.v) >= 0.05)
          .sort((a, b) => Math.abs(b.v) - Math.abs(a.v))
        const total = ps.reduce((s, p) => s + (p.value?.[1] ?? 0), 0)
        const when = ps[0]?.value?.[0]
        const head = `${timeStamp(when ?? 0)} — <b>${Math.round(total)} kW</b>`
        return [head, ...rows.slice(0, 8).map((r) => `${r.label}: ${Math.round(r.v)} kW`)].join('<br/>')
      },
    },
    // A follower has no bar to window it, so the WINDOW is its axis; the panel that owns the bar keeps the
    // whole year and lets the handles do the windowing. Both halves are handed the same `range`, so both
    // label to the same precision either way.
    xAxis: timeXAxis(!bar && range ? range.min : 0, !bar && range ? range.max : hours, range),
    yAxis: { type: 'value', name: 'kW', nameTextStyle: { color: cssVar('--lux-text-faint') }, ...axisBase() },
    series: picked.map((f, i) => ({
      name: assetFlowLabel(f.category as string),
      type: 'line',
      stack: 'flow',
      data: bucketMean(f.series_kW || [], bucket).map(([i0, v]) => [i0 * res, Math.abs(v)] as [number, number]),
      showSymbol: false,
      lineStyle: { width: 0, opacity: 0 },   // fills only, same call as the per-connection stack
      areaStyle: { color: assetFlowColor(f.category), opacity: 1 },
      emphasis: { focus: 'series' },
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
  week: WeekSlice | undefined | null, kind: 'consumption' | 'production',
): WeekFlow[] {
  const wantConsumption = kind === 'consumption'
  return (week?.flows || []).filter((f) => {
    if (!f.category || !ASSET_FLOW_ELECTRIC.has(f.category)) return false
    if (ASSET_FLOW_CONSUMPTION.has(f.category) !== wantConsumption) return false
    return (f.series_kW?.length ?? 0) > 0
  })
}

/**
 * Can this week slice be drawn per device at all? False on the static offline snapshot — it carries
 * `summerWeek`/`winterWeek` but no flows — which is exactly when the panel keeps the old aggregate curve.
 */
export function hasWeekFlows(week: WeekSlice | undefined | null): boolean {
  return weekFlowSeries(week, 'consumption').length > 0 || weekFlowSeries(week, 'production').length > 0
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
    grid: { left: 56, right: 16, top: 16, bottom: 26 },
    legend: { show: false },
    tooltip: {
      ...tooltipBase(),
      formatter: (ps: Array<{ seriesName: string; value: [number, number] }>) => {
        const rows = ps.map((p) => ({ label: p.seriesName, v: p.value?.[1] ?? 0 }))
          .filter((r) => Math.abs(r.v) >= 0.05)
          .sort((a, b) => Math.abs(b.v) - Math.abs(a.v))
        const total = ps.reduce((s, p) => s + (p.value?.[1] ?? 0), 0)
        const head = `${stamp(ps[0]?.value?.[0] ?? 0)} — <b>${Math.round(total)} kW</b>`
        return [head, ...rows.slice(0, 8).map((r) => `${r.label}: ${Math.round(r.v)} kW`)].join('<br/>')
      },
    },
    xAxis,
    yAxis: { type: 'value', name: 'kW', nameTextStyle: { color: cssVar('--lux-text-faint') }, ...axisBase() },
    series: picked.map((f, i) => ({
      name: assetFlowLabel(f.category as string),
      type: 'line',
      stack: 'flow',
      data: xy(f.series_kW).map(([x, v]) => [x, Math.abs(v)] as [number, number]),
      showSymbol: false,
      lineStyle: { width: 0, opacity: 0 },   // fills only, same call as the other two stacks
      areaStyle: { color: assetFlowColor(f.category), opacity: 1 },
      emphasis: { focus: 'series' },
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
function windowAxis(startHour: number, hours: number, range?: { min: number; max: number } | null) {
  return timeXAxis(startHour, startHour + hours, range)
}
/** A week slice is always exactly 168 h — see the header note on the engine's week accumulators. */
const weekAxis = (startHour: number, range?: { min: number; max: number } | null) => windowAxis(startHour, 168, range)

/** Consumption or production over the week slice, stacked per device. */
export function weekFlowsOption(
  week: WeekSlice | undefined | null, kind: 'consumption' | 'production',
  startHour = 0, range?: { min: number; max: number } | null,
) {
  const res = 0.25
  return stackedFlowOption(
    weekFlowSeries(week, kind),
    (a) => (a || []).map((v, i) => [startHour + i * res, v] as [number, number]),
    weekAxis(startHour, range),
    timeStamp,
  )
}

/** The same stack over one of the week's seven days — same slicing rule as weekDaySlice. */
export function dayFlowsOption(
  week: WeekSlice | undefined | null, dayIndex: number, kind: 'consumption' | 'production',
  startHour = 0, range?: { min: number; max: number } | null,
) {
  const picked = weekFlowSeries(week, kind).map((f) => {
    const a = f.series_kW || []
    const perDay = Math.max(1, Math.round(a.length / 7))
    const from = Math.max(0, Math.min(dayIndex, 6)) * perDay
    return { ...f, series_kW: a.slice(from, from + perDay) }
  })
  const origin = dayOrigin(startHour, dayIndex)
  return stackedFlowOption(
    picked, (a) => dayXY(a, origin), dayAxis(origin, range),
    timeStamp,
  )
}

// ── G5-F1: GTO + gelijktijdigheid ────────────────────────────────────────────────────────────────────────────
// Twee grafieken die tot nu toe in het register stonden met `available: false`. De engine serialiseert hun
// getallen nu ook op MODEL-scope (`/results.gto` en `/results.gelijktijdigheid`), met exact dezelfde sleutels
// als het coop-blok op `/coop` — één bouwer bedient dus beide scopes.

/** `/results.gto` — ChartGTO f_setGTOBarChart_noOriginalRapidRun (r.163-216). */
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

/** `/results.gelijktijdigheid` — ChartGelijktijdigheid f_setElectricityBalanceChartYear (r.487-542). */
export interface GelijktijdigheidData {
  productionTotal_MWh?: number | null
  import_MWh?: number | null
  export_MWh?: number | null
  totalCustomerDelivery_MWh?: number | null
  batteryPresent?: boolean
}

const num = (v: number | null | undefined): number => (typeof v === 'number' && Number.isFinite(v) ? v : 0)

/**
 * ChartGTO: vier grootheden naast elkaar, per richting (afname / teruglevering). De volgorde is die van het
 * origineel: de groepsopgave (GTO), de som van de individuele pieken, de gelijktijdige piek en de
 * gecontracteerde capaciteit. Het verschil tussen de eerste twee IS het punt van de grafiek — hoeveel
 * capaciteit je bespaart door de aansluitingen als één groep te contracteren.
 */
export function gtoOption(gto: GtoData | null | undefined) {
  const g = gto ?? {}
  const cats = [t('chart.gto.group'), t('chart.gto.sumIndividual'), t('chart.gto.coincidentPeak'), t('chart.gto.contracted')]
  const delivery = [num(g.gtoDelivery_kW), num(g.peakIndividualDelivery_kW),
    num(g.peakCollectiveDelivery_kW), num(g.contractedDelivery_kW)]
  const feedin = [num(g.gtoFeedin_kW), num(g.peakIndividualFeedin_kW),
    num(g.peakCollectiveFeedin_kW), num(g.contractedFeedin_kW)]
  const kw = (v: number) => `${v.toLocaleString('nl-NL', { maximumFractionDigits: 1 })} kW`
  return {
    animation: false,
    textStyle: chartTextStyle(),
    grid: { left: 8, right: 20, top: 30, bottom: 30, containLabel: true },
    legend: { top: 0, textStyle: { color: cssVar('--lux-text-faint'), fontSize: chartFontSize() } },
    tooltip: {
      ...tooltipBase(),
      formatter: (ps: Array<{ seriesName: string; value: number; axisValue: string }>) =>
        `${ps[0]?.axisValue ?? ''}<br/>` + ps.map((p) => `${p.seriesName}: ${kw(p.value)}`).join('<br/>'),
    },
    xAxis: { type: 'category', data: cats, ...axisBase(), splitLine: { show: false },
      axisLabel: { color: cssVar('--lux-text-faint'), fontSize: chartFontSize(), interval: 0 } },
    yAxis: { type: 'value', min: 0, name: 'kW', nameTextStyle: { color: cssVar('--lux-text-faint'), fontSize: chartFontSize() },
      ...axisBase(),
      axisLabel: { color: cssVar('--lux-text-faint'), fontSize: chartFontSize(),
        formatter: (v: number) => v.toLocaleString('nl-NL', { maximumFractionDigits: 0 }) } },
    series: [
      { name: 'afname', type: 'bar', data: delivery, itemStyle: { color: cssVar('--dv-cat-4'), decal: decal(0) }, barMaxWidth: 40 },
      { name: 'teruglevering', type: 'bar', data: feedin, itemStyle: { color: cssVar('--dv-pv'), decal: decal(1) }, barMaxWidth: 40 },
    ],
  }
}

/**
 * ChartGelijktijdigheid: de elektriciteitsbalans van het jaar als staafjes — opwek, import, export en
 * klantlevering. `totalCustomerDelivery_MWh` is getrouw 0 (de accumulator wordt alleen in het live-step-pad
 * gevuld, nooit in het rapid-run-pad; EnergyCoop.java:793) en wordt daarom mét die uitleg getoond in plaats van
 * weggelaten.
 */
export function gelijktijdigheidOption(g: GelijktijdigheidData | null | undefined) {
  const d = g ?? {}
  const rows = [
    { label: t('common.generation'), v: num(d.productionTotal_MWh), color: cssVar('--dv-pv') },
    { label: t('common.import'), v: num(d.import_MWh), color: cssVar('--dv-cat-4') },
    { label: t('common.export'), v: num(d.export_MWh), color: cssVar('--dv-cat-2') },
    { label: t('chart.gelijk.customerDelivery'), v: num(d.totalCustomerDelivery_MWh), color: cssVar('--dv-cat-6') },
  ]
  const mwh = (v: number) => `${v.toLocaleString('nl-NL', { maximumFractionDigits: 0 })} MWh`
  return {
    animation: false,
    textStyle: chartTextStyle(),
    grid: { left: 8, right: 20, top: 20, bottom: 24, containLabel: true },
    tooltip: { ...tooltipBase(), formatter: (p: { name: string; value: number }) => `${p.name}: ${mwh(p.value)}` },
    xAxis: { type: 'category', data: rows.map((r) => r.label), ...axisBase(), splitLine: { show: false },
      axisLabel: { color: cssVar('--lux-text-faint'), fontSize: chartFontSize(), interval: 0 } },
    yAxis: { type: 'value', min: 0, name: t('chart.axis.mwhPerYear'),
      nameTextStyle: { color: cssVar('--lux-text-faint'), fontSize: chartFontSize() }, ...axisBase(),
      axisLabel: { color: cssVar('--lux-text-faint'), fontSize: chartFontSize(),
        formatter: (v: number) => v.toLocaleString('nl-NL', { maximumFractionDigits: 0 }) } },
    series: [{
      type: 'bar', barMaxWidth: 56,
      data: rows.map((r, i) => ({ value: r.v, itemStyle: { color: r.color, decal: decal(i) } })),
    }],
  }
}

/**
 * De aflezing die de GTO-grafiek waard maakt: hoeveel kW (en %) de groepsopgave scheelt met de som van de
 * losse pieken. Positief = besparing door gelijktijdigheid.
 */
export function gtoSaving(gto: GtoData | null | undefined): { kW: number; pct: number } {
  const g = gto ?? {}
  const individual = num(g.peakIndividualDelivery_kW)
  const group = num(g.gtoDelivery_kW)
  return { kW: individual - group, pct: individual > 0 ? (1 - group / individual) * 100 : 0 }
}

// ==============================================================================================================
// Z2 — the two readings the ORIGINAL's right column shows and this file did not have yet.
// (plan "Svelte UI in the AnyLogic order", zone Z2; screenshots chrome_qj2sOwbncI.png = PROFIELEN and
//  chrome_p2nu40RPj7.png = TOTALEN, both in C:\dev\lux2\screenshots-anylogic\.)
// Neither adds an engine call or a serializer field: both are thin re-readings of blocks the payload already
// carries (the week slices, and the sankey's per-carrier import/export totals). Guards, tokens and style follow
// the builders above verbatim.
// ==============================================================================================================

/**
 * PROFIELEN as the original splits it: not one chart with two lines, but TWO stacked charts — "Consumptie"
 * on top, "Productie" under it — over the same representative week `weekOption` plots as a pair. Same numbers,
 * same WeekSlice; only the split is new.
 * Shape, not colour, keeps them apart when they are read one under the other: productie draws solid,
 * consumptie dashed — exactly the convention weekOption already uses (DESIGN.md §0.3).
 */
export function weekSeriesOption(
  week: WeekSlice | undefined | null, kind: 'consumption' | 'production',
  startHour = 0, range?: { min: number; max: number } | null,
) {
  const isProd = kind === 'production'
  const src = (isProd ? week?.production_kW : week?.consumption_kW) || []
  const pts = src.map((v, i) => [startHour + i * 0.25, v])
  const color = cssVar(isProd ? '--dv-cat-1' : '--dv-cat-4')
  return {
    animation: false,
    textStyle: chartTextStyle(),
    grid: { left: 56, right: 16, top: 16, bottom: 26 },
    legend: { show: false },
    tooltip: { ...tooltipBase(), valueFormatter: (v: number) => `${Math.round(v)} kW` },
    xAxis: weekAxis(startHour, range),
    yAxis: { type: 'value', name: 'kW', nameTextStyle: { color: cssVar('--lux-text-faint') }, ...axisBase() },
    series: [{
      name: isProd ? 'productie' : 'verbruik',
      type: 'line',
      data: pts,
      showSymbol: false,
      lineStyle: isProd ? { width: 1.8, color } : { width: 1.8, color, type: 'dashed' },
      areaStyle: { color, opacity: 0.22 },
    }],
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
/** Colour for the i-th member. Beyond the tenth the hues repeat, which the reader asked for. */
function gcColor(i: number): string {
  return cssVar(`--dv-gc-${(i % GC_SLOTS) + 1}`)
}

/**
 * The stacked option both the week and the day view return. `xy` is the only difference between them, so it
 * is a parameter rather than a second copy of forty lines.
 *
 * NO BAND EDGE (Auke, 21 Aug). The first cut separated the bands with a hairline in the panel's own surface
 * colour — the dataviz "surface gap between stacked segments". On these series that rule backfires: a
 * quarter-hourly profile is jagged, so the hairline is not a quiet gap but a bright zigzag that redraws every
 * sample and out-shouts the fills it was meant to separate. The fills already touch edge-to-edge in ten
 * distinct hues, which is separation enough; the stroke is off, and the colour does the work alone.
 *
 * That also removes the only lap cue the CHART carried (the edge used to switch dash pattern past the tenth
 * member). ECharts has no texture for an area fill — `AreaStyleOption` is `color` + `opacity`, no `decal`, so
 * there is no second channel to move it to. Past ten members the hues therefore repeat with nothing on the
 * chart to tell lap 1 from lap 2; the LEGEND still does, by naming every band and hatching the repeated
 * swatches, and the stack order is fixed so a band's position identifies it.
 */
function stackedMembersOption(
  members: readonly MemberSeries[],
  kind: 'consumption' | 'production',
  xy: (arr: number[] | null | undefined) => Array<[number, number]>,
  xAxis: Record<string, unknown>,
) {
  const isProd = kind === 'production'
  return {
    animation: false,
    textStyle: chartTextStyle(),
    grid: { left: 56, right: 16, top: 16, bottom: 26 },
    legend: { show: false },
    tooltip: {
      ...tooltipBase(),
      // Ten stacked bands would otherwise print ten rows over the chart. The total is the number the reader
      // came for; the members follow, largest first, and a long tail is counted rather than listed.
      formatter: (ps: Array<{ seriesName: string; value: [number, number] }>) => {
        const byName = new Map(members.map((m) => [seriesName.member(m.id), m.label]))
        const rows = ps.map((p) => ({ label: byName.get(p.seriesName) ?? p.seriesName, v: p.value?.[1] ?? 0 }))
          .filter((r) => Math.abs(r.v) >= 0.05)
          .sort((a, b) => Math.abs(b.v) - Math.abs(a.v))
        const total = ps.reduce((s, p) => s + (p.value?.[1] ?? 0), 0)
        const head = `<b>${Math.round(total)} kW</b> ${tf('rc.prof.split.tooltipTotal', { n: ps.length })}`
        const shown = rows.slice(0, 8).map((r) => `${r.label}: ${Math.round(r.v)} kW`)
        if (rows.length > 8) shown.push(tf('rc.prof.split.tooltipMore', { n: rows.length - 8 }))
        return [head, ...shown].join('<br/>')
      },
    },
    xAxis,
    yAxis: { type: 'value', name: 'kW', nameTextStyle: { color: cssVar('--lux-text-faint') }, ...axisBase() },
    series: members.map((m, i) => ({
      name: seriesName.member(m.id),
      type: 'line',
      stack: 'gc',
      data: xy(isProd ? m.week?.production_kW : m.week?.consumption_kW),
      showSymbol: false,
      lineStyle: { width: 0, opacity: 0 },   // see the note above: fills only, no band edge
      areaStyle: { color: gcColor(i), opacity: 1 },
      emphasis: { focus: 'series' },
    })),
  }
}

/** Consumption or production over the week, stacked per connection. */
export function weekMembersOption(
  members: readonly MemberSeries[], kind: 'consumption' | 'production',
  startHour = 0, range?: { min: number; max: number } | null,
) {
  const xy = (a: number[] | null | undefined): Array<[number, number]> =>
    (a || []).map((v, i) => [startHour + i * 0.25, v] as [number, number])
  return stackedMembersOption(members, kind, xy, weekAxis(startHour, range))
}

/** The same stack over one of the week's seven days — the day-zoom counterpart, same slicing as daySeriesOption. */
export function dayMembersOption(
  members: readonly MemberSeries[], dayIndex: number, kind: 'consumption' | 'production',
  startHour = 0, range?: { min: number; max: number } | null,
) {
  const sliced = members.map((m) => ({ ...m, week: weekDaySlice(m.week, dayIndex) }))
  const origin = dayOrigin(startHour, dayIndex)
  return stackedMembersOption(sliced, kind, (a) => dayXY(a, origin), dayAxis(origin, range))
}

/** The carrier filter of the original's TOTALEN radio row 1 (Elektriciteit / Warmte / Alle energiedragers). */
export type TotalsCarrier = 'ELECTRICITY' | 'HEAT' | 'ALL'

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

// Order and naming follow the original's own legend (chrome_p2nu40RPj7.png: Elektriciteit, Gas,
// Diesel & Benzine). The first three colours are the ORIGINAL's measured totals-bar palette
// (--lux-total-*, atlas "Measured palette"); Warmte and Waterstof have no measured counterpart there —
// they never appear in that screenshot — so they fall back to LUX's own series tokens.
const TOTALS_ORDER: ReadonlyArray<{
  key: string; labelKey: LabelKey; colorVar: string; imp: keyof SankeyData; exp?: keyof SankeyData
}> = [
  { key: 'ELECTRICITY', labelKey: 'carrier.electricity', colorVar: '--lux-total-electricity', imp: 'importElectricity_MWh', exp: 'exportElectricity_MWh' },
  { key: 'METHANE', labelKey: 'carrier.gas', colorVar: '--lux-total-gas', imp: 'importMethane_MWh' },
  { key: 'PETROLEUM_FUEL', labelKey: 'carrier.fuel', colorVar: '--lux-total-fuel', imp: 'importPetroleum_MWh' },
  { key: 'HEAT', labelKey: 'carrier.heat', colorVar: '--lux-series-gas', imp: 'importHeat_MWh' },
  { key: 'HYDROGEN', labelKey: 'carrier.hydrogen', colorVar: '--lux-series-electrolyser', imp: 'importHydrogen_MWh', exp: 'exportHydrogen_MWh' },
]

/**
 * The import (or export) total per energy carrier over the year, with each carrier's share of that direction.
 * Source is the sankey block the payload already carries — the same numbers the Energiestromen diagram draws,
 * read as a table instead of as bands. Carriers with nothing in that direction are left out, exactly as the
 * original's legend does.
 */
export function carrierTotals(
  s: SankeyData | undefined | null,
  carrier: TotalsCarrier,
  dir: 'import' | 'export',
): CarrierTotalRow[] {
  const d = s || {}
  const picked: Array<{ key: string; label: string; mwh: number; colorVar: string; decalIndex: number }> = []
  TOTALS_ORDER.forEach((c, i) => {
    if (carrier !== 'ALL' && carrier !== c.key) return
    const field = dir === 'import' ? c.imp : c.exp
    if (!field) return
    const mwh = num(d[field] as number | null | undefined)
    if (mwh <= 0) return
    picked.push({ key: c.key, label: t(c.labelKey), mwh, colorVar: c.colorVar, decalIndex: i })
  })
  const total = picked.reduce((a, r) => a + r.mwh, 0)
  return picked.map((r) => ({ ...r, pct: total > 0 ? (r.mwh / total) * 100 : 0 }))
}

/**
 * TOTALEN: import and export as two horizontal stacked bars, one segment per energy carrier — the original's
 * own shape (chrome_p2nu40RPj7.png). Every segment carries a decal, so the stack is readable without colour;
 * the panel prints the carrier name, its MWh and its % next to the bars, which is what the original does too.
 */
export function carrierTotalsOption(s: SankeyData | undefined | null, carrier: TotalsCarrier) {
  const imp = carrierTotals(s, carrier, 'import')
  const exp = carrierTotals(s, carrier, 'export')
  // ECharts stacks a category axis bottom-up, so Export first puts Import on the top row — the original's order.
  const cats = ['Export', 'Import']
  const keys: string[] = []
  for (const r of [...imp, ...exp]) if (!keys.includes(r.key)) keys.push(r.key)
  const fmtMwh = (v: number) => `${v.toLocaleString('nl-NL', { maximumFractionDigits: 0 })} MWh`
  const series = keys.map((k) => {
    const ri = imp.find((r) => r.key === k)
    const re = exp.find((r) => r.key === k)
    const ref = ri || re
    return {
      name: ref ? ref.label : k,
      type: 'bar',
      stack: 'totaal',
      barMaxWidth: 34,
      itemStyle: { color: cssVar(ref ? ref.colorVar : '--dv-base'), decal: decal(ref ? ref.decalIndex : 0) },
      data: [re ? re.mwh : 0, ri ? ri.mwh : 0],
    }
  })
  return {
    animation: false,
    textStyle: chartTextStyle(),
    grid: { left: 8, right: 24, top: 14, bottom: 24, containLabel: true },
    legend: { show: false },
    tooltip: { ...tooltipBase(), valueFormatter: (v: number) => fmtMwh(v) },
    xAxis: {
      type: 'value', min: 0, name: t('chart.axis.mwhPerYear'),
      nameTextStyle: { color: cssVar('--lux-text-faint'), fontSize: chartFontSize() },
      ...axisBase(),
      axisLabel: { color: cssVar('--lux-text-faint'), fontSize: chartFontSize(),
        formatter: (v: number) => v.toLocaleString('nl-NL', { maximumFractionDigits: 0 }) },
    },
    yAxis: { type: 'category', data: cats, ...axisBase(), splitLine: { show: false } },
    series: series.length ? series : [{ type: 'bar', barMaxWidth: 34, data: [0, 0] }],
  }
}

// ================================================================================================================
// R1 — TOTALEN's period splits (Zomer/Winter week · Dag/Nacht · Week/Weekend) and PROFIELEN's day resolution.
//
// Both are pure client-side re-readings of series the payload already carries; neither adds an engine call or a
// serializer field. What made them buildable is ONE measured fact plus THREE measured definitions.
//
// THE FACT — measured on GET /results?dataset=businesspark (35.040 kwartieren, timeStep_h = 0,25):
//   som van de POSITIEVE kwartieren x 0,25 / 1000 =  2.500,6200 MWh = sankey.importElectricity_MWh (rel. fout 0)
//   som van de NEGATIEVE kwartieren x 0,25 / 1000 = 25.682,0407 MWh = sankey.exportElectricity_MWh (rel. fout 0)
// `yearBalance_kW` is dus niet zomaar "een" nettoreeks: gesneden en geïntegreerd levert hij EXACT de twee
// dragergetallen op die de Jaar-weergave voor elektriciteit afdrukt. Een periode-slice ervan is daarmee dezelfde
// grootheid over minder tijd — geen schatting.
//
// THE DEFINITIONS zijn niet gekozen maar TERUGGEMETEN uit de eigen duurkrommes van de engine, en daarna
// element-voor-element gecontroleerd: eigen slice -> aflopend sorteren -> zelfde index-downsampling -> vergelijken.
// Alle drie komen uit op maxAbsDiff = 0,000e+0, op BEIDE datasets (businesspark én woonwijk):
//   DAG      uur-van-de-dag in (6, 18]  -> 48 van de 96 kwartieren (18:00 is dag, 18:15 is nacht)
//            getoetst aan netLoad.daytime.kW / nighttime.kW (elk 2000 punten)
//   WEEKEND  dag-van-de-week zaterdag+zondag, met 1 januari = woensdag (index 2, 0 = maandag)
//            getoetst aan netLoad.weekday.kW / weekend.kW (elk 2000 punten)
//   PIEKWEEK de 672 kwartieren rond het jaarextreem, geklemd op het jaar (de AnyLogic getPeakWeekStart_h-clamp):
//            winter rond het maximum (hoogste afname), zomer rond het minimum (hoogste invoeding). Getoetst aan
//            netLoad.winter.kW / summer.kW (672 punten, niet gedownsampled). Op businesspark landt de afleiding
//            op index 1176 en 8160 = exact de weekStart_h die het batterijblok zelf meldt (294 h en 2040 h); op
//            woonwijk staat die weekStart_h op null, dus daar is de afleiding de ENIGE route — en ook daar 0,000e+0.
//
// WAT HIER NIET STAAT, en waarom: de splitsingen dienen ALLEEN elektriciteit. Gas, diesel & benzine, warmte en
// waterstof hebben jaartotalen (sankey), maandbedragen (costs) en maand-kilo's CO2 (co2) — en geen tijdreeks op
// welke resolutie dan ook. Er is voor die dragers niets te snijden, dus houdt het paneel daar het
// "nog niet gebouwd"-vlak aan in plaats van een verdeling te verzinnen.
// ================================================================================================================

/** De periode-splitsing van de originele TOTALEN-radiorij 2 (chrome_p2nu40RPj7.png). */
export type TotalsPeriod = 'jaar' | 'zomerwinter' | 'dagnacht' | 'weekweekend'

/** Eén periodegroep van de splitsing: wat er gesommeerd is, en hoeveel import/export daarin zat. */
export interface PeriodBucket {
  readonly key: string
  /** groepsnaam op de as en in de legenda */
  readonly label: string
  /** wat precies gesommeerd is, in woorden — het paneel zet dit onder de grafiek */
  readonly note: string
  readonly import_MWh: number
  readonly export_MWh: number
  /** aandeel van de JAARimport resp. -export (%), zodat "hoe groot is dit stuk" leesbaar is */
  readonly importPct: number
  readonly exportPct: number
  /** hoeveel kwartieren de groep bevat, en de urenspanne die dat is */
  readonly samples: number
  readonly hours: number
}

// De drie gemeten constanten uit de kop hierboven. Uur-van-de-dag > 6 t/m 18 = dag; 1 januari = woensdag.
export const DAY_FROM_H = 6
export const DAY_TO_H = 18
export const JAN1_DOW = 2 // 0 = maandag
export const WEEKEND_FROM_DOW = 5 // zaterdag

/**
 * De start-index van de piekweek: het venster van 7x24 uur rond het jaarextreem, geklemd op het jaar (de
 * AnyLogic getPeakWeekStart_h-clamp). `dir` = 'delivery' -> rond het maximum (hoogste afname), 'feedin' -> rond
 * het minimum (hoogste invoeding). null als de reeks geen hele week bevat.
 *
 * Geverifieerd: op businesspark levert dit 1176 (winter) en 8160 (zomer) = exact de weekStart_h van het
 * batterijblok, en de gesorteerde slices vallen samen met netLoad.winter/summer (maxAbsDiff 0,000e+0).
 */
export function peakWeekStartIndex(
  yearBalance_kW: number[] | null | undefined,
  timeStep_h: number,
  dir: 'delivery' | 'feedin',
): number | null {
  const bal = yearBalance_kW || []
  const res = timeStep_h > 0 ? timeStep_h : 0.25
  const week = Math.round(168 / res)
  if (bal.length < week) return null
  let best = 0
  for (let i = 1; i < bal.length; i++) {
    const v = bal[i]
    if (!isFinite(v)) continue
    if (dir === 'delivery' ? v > bal[best] : v < bal[best]) best = i
  }
  return Math.max(0, Math.min(best - Math.round(week / 2), bal.length - week))
}

/** De absolute index van het begin van dag `dayIndex` (0-based) in de piekweek. */
export function peakWeekDayStartIndex(
  yearBalance_kW: number[] | null | undefined,
  timeStep_h: number,
  dir: 'delivery' | 'feedin',
  dayIndex: number,
): number | null {
  const start = peakWeekStartIndex(yearBalance_kW, timeStep_h, dir)
  if (start == null) return null
  const res = timeStep_h > 0 ? timeStep_h : 0.25
  const perDay = Math.round(24 / res)
  return start + Math.max(0, Math.min(dayIndex, 6)) * perDay
}

/** Import/export (MWh) van de nettobalans over een half-open index-venster. */
function balanceWindow(bal: number[], from: number, to: number, res: number):
  { import_MWh: number; export_MWh: number; samples: number } {
  let imp = 0, exp = 0, n = 0
  const hi = Math.min(to, bal.length)
  for (let i = Math.max(0, from); i < hi; i++) {
    const v = bal[i]
    if (v == null || !isFinite(v)) continue
    if (v > 0) imp += v
    else exp -= v
    n++
  }
  return { import_MWh: (imp * res) / 1000, export_MWh: (exp * res) / 1000, samples: n }
}

/** Import/export (MWh) over de kwartieren waarvoor `keep(i)` waar is. */
function balanceMask(bal: number[], res: number, keep: (i: number) => boolean):
  { import_MWh: number; export_MWh: number; samples: number } {
  let imp = 0, exp = 0, n = 0
  for (let i = 0; i < bal.length; i++) {
    const v = bal[i]
    if (v == null || !isFinite(v) || !keep(i)) continue
    if (v > 0) imp += v
    else exp -= v
    n++
  }
  return { import_MWh: (imp * res) / 1000, export_MWh: (exp * res) / 1000, samples: n }
}

/**
 * De periodegroepen van TOTALEN voor ELEKTRICITEIT, gesneden uit `yearBalance_kW`.
 *
 * Geeft een LEGE lijst terug als de reeks de splitsing niet kan dragen — dan houdt het paneel het
 * "nog niet gebouwd"-vlak aan in plaats van een half getal te tonen:
 *   • zomerwinter  vereist minstens één hele week aan kwartieren;
 *   • dagnacht     vereist hele dagen (de uur-van-de-dag-regel gaat anders schuiven);
 *   • weekweekend  vereist exact een jaar van 365 dagen, want de weekendregel hangt aan de kalender
 *                  (1 januari = woensdag) en die is alleen op dat jaar teruggemeten.
 */
export function electricityPeriodBuckets(
  yearBalance_kW: number[] | null | undefined,
  timeStep_h: number,
  period: TotalsPeriod,
): PeriodBucket[] {
  const bal = yearBalance_kW || []
  const res = timeStep_h > 0 ? timeStep_h : 0.25
  const perDay = Math.round(24 / res)
  const week = 7 * perDay
  if (bal.length < 1 || perDay < 1) return []

  const year = balanceWindow(bal, 0, bal.length, res)
  const pack = (
    key: string, label: string, note: string,
    tot: { import_MWh: number; export_MWh: number; samples: number },
  ): PeriodBucket => ({
    key, label, note,
    import_MWh: tot.import_MWh, export_MWh: tot.export_MWh,
    importPct: year.import_MWh > 0 ? (tot.import_MWh / year.import_MWh) * 100 : 0,
    exportPct: year.export_MWh > 0 ? (tot.export_MWh / year.export_MWh) * 100 : 0,
    samples: tot.samples, hours: tot.samples * res,
  })

  if (period === 'jaar') {
    return [pack('jaar', t('common.year'), t('period.year.note'), year)]
  }

  if (period === 'zomerwinter') {
    if (bal.length < week) return []
    const sStart = peakWeekStartIndex(bal, res, 'feedin')
    const wStart = peakWeekStartIndex(bal, res, 'delivery')
    if (sStart == null || wStart == null) return []
    return [
      pack('zomer', t('common.summerWeek'), t('period.summerWeek.note'),
        balanceWindow(bal, sStart, sStart + week, res)),
      pack('winter', t('common.winterWeek'), t('period.winterWeek.note'),
        balanceWindow(bal, wStart, wStart + week, res)),
    ]
  }

  if (period === 'dagnacht') {
    if (bal.length % perDay !== 0) return [] // geen hele dagen -> de uur-van-de-dag-regel zou schuiven
    const isDay = (i: number): boolean => {
      const h = (i % perDay) * res
      return h > DAY_FROM_H && h <= DAY_TO_H
    }
    return [
      pack('dag', t('common.day'), t('period.day.note'), balanceMask(bal, res, isDay)),
      pack('nacht', t('common.night'), t('period.night.note'), balanceMask(bal, res, (i) => !isDay(i))),
    ]
  }

  // weekweekend
  if (bal.length !== 365 * perDay) return [] // de weekendregel hangt aan de kalender van dit jaar
  const isWeekend = (i: number): boolean => ((Math.floor(i / perDay) + JAN1_DOW) % 7) >= WEEKEND_FROM_DOW
  return [
    pack('weekdagen', t('common.weekdays'), t('period.weekdays.note'), balanceMask(bal, res, (i) => !isWeekend(i))),
    pack('weekend', t('common.weekend'), t('period.weekend.note'), balanceMask(bal, res, isWeekend)),
  ]
}

/**
 * De splitsing als liggende staven — het origineel zet per periodegroep een Import- en een Export-staaf onder
 * elkaar met de MWh/%-legenda ernaast (chrome_p2nu40RPj7.png).
 * Import en Export staan op EIGEN asrijen, dus de as-tekst draagt het verschil; daarbovenop krijgen ze een eigen
 * arcering (decal 0 vs 1). Kleur draagt hier niets — de drager is één en dezelfde (elektriciteit).
 */
export function periodSplitOption(buckets: readonly PeriodBucket[]) {
  const rows: Array<{ cat: string; dir: 'import' | 'export'; mwh: number }> = []
  for (const b of buckets) {
    rows.push({ cat: `${b.label} · Import`, dir: 'import', mwh: b.import_MWh })
    rows.push({ cat: `${b.label} · Export`, dir: 'export', mwh: b.export_MWh })
  }
  const shown = rows.slice().reverse() // ECharts vult een category-as van onder naar boven
  const color = cssVar('--lux-total-electricity')
  const fmtMwh = (v: number) => `${v.toLocaleString('nl-NL', { maximumFractionDigits: 0 })} MWh`
  const bar = (name: string, dir: 'import' | 'export', decalIndex: number) => ({
    name, type: 'bar', stack: 'periode', barMaxWidth: 22,
    itemStyle: { color, decal: decal(decalIndex) },
    data: shown.map((r) => (r.dir === dir ? r.mwh : null)),
  })
  return {
    animation: false,
    textStyle: chartTextStyle(),
    grid: { left: 8, right: 24, top: 26, bottom: 26, containLabel: true },
    legend: { top: 0, textStyle: { color: cssVar('--lux-text-faint'), fontSize: chartFontSize() } },
    tooltip: { ...tooltipBase(), valueFormatter: (v: number) => fmtMwh(v) },
    xAxis: {
      type: 'value', min: 0, name: 'MWh',
      nameTextStyle: { color: cssVar('--lux-text-faint'), fontSize: chartFontSize() },
      ...axisBase(),
      axisLabel: { color: cssVar('--lux-text-faint'), fontSize: chartFontSize(),
        formatter: (v: number) => v.toLocaleString('nl-NL', { maximumFractionDigits: 0 }) },
    },
    yAxis: { type: 'category', data: shown.map((r) => r.cat), ...axisBase(), splitLine: { show: false } },
    series: [bar('Import', 'import', 0), bar('Export', 'export', 1)],
  }
}

// ---- R1: PROFIELEN resolutie "Dag" ------------------------------------------------------------------------------
// Het origineel biedt onder Resolutie naast Week ook Dag. Een weekslice is 7 gelijke dagen (672 kwartieren = 7x96),
// dus een dag eruit halen is zuivere herindexering: geen interpolatie, geen aggregatie, dezelfde kwartierwaarden.

/** Eén dag (0-based, geklemd op 0..6) uit een weekslice van 7 dagen. Pure herindexering. */
export function weekDaySlice(week: WeekSlice | undefined | null, dayIndex: number): WeekSlice {
  const prod = week?.production_kW || []
  const cons = week?.consumption_kW || []
  const len = Math.max(prod.length, cons.length)
  const perDay = Math.max(1, Math.round(len / 7))
  const from = Math.max(0, Math.min(dayIndex, 6)) * perDay
  const to = from + perDay
  return { production_kW: prod.slice(from, to), consumption_kW: cons.slice(from, to) }
}

/** De 24-uursas van de dag-weergaves: 00:00 - 24:00, label elke 6 uur (de rechterkolom is smal). */
/**
 * THE AXIS OF A ONE-DAY WINDOW. `startHour` is that day's own start in the year, so the ticks can say WHICH
 * day this is — "wo 12 mrt 06:00" rather than the bare "06:00" the peak-day charts used to print, which told
 * the reader the clock and left the date to the Periode cell three panels away.
 *
 * `null` means the caller cannot say where in the year its day sits — the per-connection panels draw a week
 * slice the payload gives no date for — and then the axis keeps the plain clock it always had. A day with no
 * date is better than a wrong one.
 */
function dayAxis(startHour: number | null = null, range?: { min: number; max: number } | null) {
  if (startHour == null) {
    return {
      type: 'value', min: 0, max: 24, interval: 6, ...axisBase(),
      axisLabel: {
        color: cssVar('--lux-text-faint'), fontSize: chartFontSize(),
        formatter: (h: number) => `${pad2(Math.round(h))}:00`,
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
 * x-stap uit de reekslengte: een dagslice beslaat altijd exact 24 h, dus 24/lengte = de echte resolutie.
 * `origin` is het uur van het jaar waar die dag begint — zie windowAxis; 0 voor de bouwers die dat niet weten.
 */
function dayXY(arr: number[] | null | undefined, origin = 0): Array<[number, number]> {
  const a = arr || []
  const res = a.length ? 24 / a.length : 0.25
  return a.map((v, i) => [origin + i * res, v] as [number, number])
}

/** Productie vs. verbruik over één dag — de dag-tegenhanger van weekOption, zelfde vorm-conventie. */
export function dayOption(week: WeekSlice | undefined | null, dayIndex: number) {
  const slice = weekDaySlice(week, dayIndex)
  return {
    animation: false,
    textStyle: chartTextStyle(),
    grid: { left: 56, right: 16, top: 16, bottom: 26 },
    legend: { show: false },
    tooltip: { ...tooltipBase(), valueFormatter: (v: number) => `${Math.round(v)} kW` },
    xAxis: dayAxis(),
    yAxis: { type: 'value', name: 'kW', nameTextStyle: { color: cssVar('--lux-text-faint') }, ...axisBase() },
    series: [
      { name: 'productie', type: 'line', data: dayXY(slice.production_kW), showSymbol: false,
        lineStyle: { width: 1.8, color: cssVar('--dv-cat-1') } },
      { name: 'verbruik', type: 'line', data: dayXY(slice.consumption_kW), showSymbol: false,
        lineStyle: { width: 1.8, color: cssVar('--dv-cat-4'), type: 'dashed' } },
    ],
  }
}

/** Één reeks over één dag — de dag-tegenhanger van weekSeriesOption (Consumptie boven, Productie eronder). */
export function daySeriesOption(
  week: WeekSlice | undefined | null, dayIndex: number, kind: 'consumption' | 'production',
  startHour = 0, range?: { min: number; max: number } | null,
) {
  const isProd = kind === 'production'
  const slice = weekDaySlice(week, dayIndex)
  const color = cssVar(isProd ? '--dv-cat-1' : '--dv-cat-4')
  const origin = dayOrigin(startHour, dayIndex)
  return {
    animation: false,
    textStyle: chartTextStyle(),
    grid: { left: 56, right: 16, top: 16, bottom: 26 },
    legend: { show: false },
    tooltip: { ...tooltipBase(), valueFormatter: (v: number) => `${Math.round(v)} kW` },
    xAxis: dayAxis(origin, range),
    yAxis: { type: 'value', name: 'kW', nameTextStyle: { color: cssVar('--lux-text-faint') }, ...axisBase() },
    series: [{
      name: isProd ? 'productie' : 'verbruik',
      type: 'line',
      data: dayXY(isProd ? slice.production_kW : slice.consumption_kW, origin),
      showSymbol: false,
      lineStyle: isProd ? { width: 1.8, color } : { width: 1.8, color, type: 'dashed' },
      areaStyle: { color, opacity: 0.22 },
    }],
  }
}

export function windowBalanceOption(yearBalance_kW: number[] | null | undefined, timeStep_h: number, startIndex: number, samples: number, caps?: NetLoadData, range?: { min: number; max: number } | null) {
  const bal = yearBalance_kW || []
  const res = timeStep_h > 0 ? timeStep_h : 0.25
  const from = Math.max(0, Math.min(startIndex, Math.max(0, bal.length - samples)))
  const slice = bal.slice(from, from + samples)
  const hours = slice.length * res
  // Where this window starts in the year. `from` is an absolute index into the year balance, so both the axis
  // and the points can be counted in hours of the year and name real dates, instead of counting "d1..d7" from
  // the left edge of whatever week the peak scan picked.
  const startHour = from * res
  const pts = withZeroCrossings(slice.map((v, i) => [startHour + i * res, v] as [number, number]))
  const netSeries = netLineSeries(pts, 1.2)
  const netName = netSeries.name
  const green = cssVar('--dv-batt')
  const red = cssVar('--dv-cap')
  const isDay = hours <= 24.01
  const xAxis = isDay ? dayAxis(startHour, range) : windowAxis(startHour, hours, range)
  const c = caps || {}
  const del = c.contractedDeliveryCapacity_kW, feed = c.contractedFeedinCapacity_kW
  const delKnown = c.deliveryCapacityKnown ?? false, feedKnown = c.feedinCapacityKnown ?? false
  const capData: Array<Record<string, unknown>> = []
  if (del != null && isFinite(del) && del > 0) {
    capData.push({ yAxis: del, lineStyle: { color: red, type: delKnown ? 'solid' : 'dashed', width: delKnown ? 1.2 : 1 },
      label: { formatter: tf(delKnown ? 'chart.cap.delivery' : 'chart.cap.deliveryEst', { kW: Math.round(del) }), color: red, position: 'insideStartTop', fontSize: chartFontSize() } })
  }
  if (feed != null && isFinite(feed) && feed > 0) {
    capData.push({ yAxis: -feed, lineStyle: { color: red, type: feedKnown ? 'solid' : 'dashed', width: feedKnown ? 1.2 : 1 },
      label: { formatter: tf(feedKnown ? 'chart.cap.feedin' : 'chart.cap.feedinEst', { kW: Math.round(feed) }), color: red, position: 'insideStartBottom', fontSize: chartFontSize() } })
  }
  return {
    animation: false,
    textStyle: chartTextStyle(),
    grid: { left: 60, right: 16, top: 16, bottom: 26 },
    legend: { show: false },
    tooltip: {
      ...tooltipBase(),
      formatter: (ps: Array<{ seriesName?: string; value: [number, number] }>) => {
        const kW = netAt(ps, netName)
        return `${timeStamp(ps[0].value[0])}<br/>${Math.round(kW)} kW (${t(kW < 0 ? 'common.feedin' : 'common.offtake')})`
      },
    },
    xAxis,
    yAxis: { type: 'value', name: 'kW', nameTextStyle: { color: cssVar('--lux-text-faint') }, ...axisBase() },
    series: [
      { name: seriesName.feedin(), type: 'line', showSymbol: false,
        data: pts.map(([x, y]) => [x, Math.min(y, 0)]),
        lineStyle: { width: 0.8, color: green }, areaStyle: { color: green, opacity: 0.55 } },
      { name: seriesName.offtake(), type: 'line', showSymbol: false,
        data: pts.map(([x, y]) => [x, Math.max(y, 0)]),
        lineStyle: { width: 0.8, color: red }, areaStyle: { color: red, opacity: 0.5 } },
      netSeries,
      decorSeries([{ yAxis: 0, lineStyle: { color: cssVar('--lux-border-strong'), width: 1 } }, ...capData]),
    ],
  }
}

/**
 * Één dag uit de netto-elektriciteitsbalans, vanaf een absolute kwartier-index. Zelfde tekenconventie als de
 * jaarbalans: onder nul = teruglevering, boven nul = afname, betekenis via positie + tooltip-tekst, niet kleur.
 */
export function dayBalanceOption(
  yearBalance_kW: number[] | null | undefined, timeStep_h: number, startIndex: number,
) {
  const bal = yearBalance_kW || []
  const res = timeStep_h > 0 ? timeStep_h : 0.25
  const perDay = Math.round(24 / res)
  const from = Math.max(0, Math.min(startIndex, Math.max(0, bal.length - perDay)))
  const pts = dayXY(bal.slice(from, from + perDay))
  const green = cssVar('--dv-batt')
  const red = cssVar('--dv-cap')
  return {
    animation: false,
    textStyle: chartTextStyle(),
    grid: { left: 60, right: 16, top: 16, bottom: 26 },
    legend: { show: false },
    tooltip: {
      ...tooltipBase(),
      formatter: (ps: Array<{ value: [number, number] }>) => {
        const h = ps[0].value[0]
        // beide reeksen zijn geklemd; de niet-nul is de echte waarde op dit kwartier
        const kW = ps.reduce((acc, p) => (Math.abs(p.value[1]) > Math.abs(acc) ? p.value[1] : acc), 0)
        const hh = String(Math.floor(h)).padStart(2, '0')
        const mm = String(Math.round((h % 1) * 60)).padStart(2, '0')
        return `${hh}:${mm}<br/>${Math.round(kW)} kW (${kW < 0 ? 'teruglevering' : 'afname'})`
      },
    },
    xAxis: dayAxis(),
    yAxis: { type: 'value', name: 'kW', nameTextStyle: { color: cssVar('--lux-text-faint') }, ...axisBase() },
    series: [
      { name: 'teruglevering', type: 'line', showSymbol: false,
        data: pts.map(([x, y]) => [x, Math.min(y, 0)]),
        lineStyle: { width: 0.8, color: green }, areaStyle: { color: green, opacity: 0.55 },
        markLine: { symbol: 'none', silent: true, lineStyle: { color: cssVar('--lux-border-strong'), width: 1 },
          data: [{ yAxis: 0 }], label: { show: false } } },
      { name: 'afname', type: 'line', showSymbol: false,
        data: pts.map(([x, y]) => [x, Math.max(y, 0)]),
        lineStyle: { width: 0.8, color: red }, areaStyle: { color: red, opacity: 0.5 } },
    ],
  }
}
