// Net-load heatmap: 12 months x 24 hours, data prep + color scale. This is the data backbone of
// `components/NetloadHeatmap.svelte` — everything here is pure (no DOM except reading CSS tokens for the
// axis chrome at the bottom), so the calculation core can be tested on its own.
//
// One deliberate deviation, stated on screen too: the original fills each cell with the single largest
// individual device-flow in that hour, picked across many per-category channels. The engine doesn't
// serialize per-category time series — only per-category yearly totals, and a single net quarter-hourly
// series. This heatmap therefore uses that net series: per cell, the quarter-hour value with the largest
// absolute magnitude. Same cells, same sign convention (>= 0 offtake, < 0 feed-in), same max-magnitude
// rule — just a net quantity instead of the largest individual flow. The "Max value" scale is unaffected
// by this: its own reference is derived from the same net series either way.
//
// The fixed days-per-month table intentionally has no leap-year logic (February is always 28), matching
// `monthlyBalanceBuckets` in charts.ts.

import { cssVar } from './format.js'
import { t, tf } from './i18n/labels.js'
import type { LabelKey } from './i18n/labels.js'

/** The three scale pills above the grid. */
export type HeatScaleId = 'max' | 'netcap' | 'huis'

export interface HeatScaleDef {
  readonly id: HeatScaleId
  /** The string-table row that names this pill — read it with `t()`. */
  readonly labelKey: LabelKey
  readonly setting: 'MAX' | 'TRAFO' | 'FIVEKW'
}

export const HEAT_SCALE_DEFAULT: HeatScaleId = 'max'

export const HEAT_SCALES: readonly HeatScaleDef[] = [
  { id: 'max', labelKey: 'heat.scale.max', setting: 'MAX' },
  { id: 'netcap', labelKey: 'heat.scale.netcap', setting: 'TRAFO' },
  { id: 'huis', labelKey: 'heat.scale.huis', setting: 'FIVEKW' },
] as const

export const heatMonths = (): string[] =>
  Array.from({ length: 12 }, (_, i) => t(`common.month.full.${i + 1}` as LabelKey))

/** Short form for narrow panels. */
export const heatMonthsShort = (): string[] =>
  Array.from({ length: 12 }, (_, i) => t(`common.month.short.${i + 1}` as LabelKey).toLowerCase())

/** No leap-year logic: February is always 28. Sum x 24h / 0.25h = 35,040, matching the year series length. */
const DAYS_IN_MONTH: readonly number[] = [31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31] as const

export interface HeatCell {
  /** 0 = January … 11 = December */
  readonly month: number
  /** 0 … 23 */
  readonly hour: number
  /** The quarter-hour value with the largest absolute magnitude in this cell, signed. >= 0 offtake, < 0 feed-in. */
  readonly value_kW: number
  /** How many quarter-hours fell into this cell — 0 means no data, no color. */
  readonly samples: number
}

export interface HeatGrid {
  /** 12 rows (month) x 24 columns (hour). */
  readonly cells: readonly (readonly HeatCell[])[]
  /** How many points of the series were actually used. */
  readonly samplesUsed: number
  /** How many the month layout expected (365 x 24 / resolution). */
  readonly samplesExpected: number
  /** Strongest feed-in (most negative) and strongest offtake, with their cell — for the summary line. */
  readonly peakFeedin: HeatCell | null
  readonly peakDelivery: HeatCell | null
}

/**
 * The 12x24 aggregation. Each cell keeps the value with the largest absolute magnitude, sign included —
 * an average would smooth away the peak this chart exists to show. Because every month length is a
 * multiple of 96 quarter-hours, an hour index within a month lines up with the same hour across the
 * whole series, so aggregation doesn't depend on where a month starts.
 */
export function monthHourPeakGrid(
  series_kW: readonly number[] | null | undefined,
  timeStep_h: number,
): HeatGrid {
  const ts = series_kW ?? []
  const res = timeStep_h > 0 ? timeStep_h : 0.25
  const value = Array.from({ length: 12 }, () => new Array<number>(24).fill(0))
  const samples = Array.from({ length: 12 }, () => new Array<number>(24).fill(0))

  let sampleIndex = 0
  let samplesExpected = 0
  for (let m = 0; m < 12; m++) {
    const samplesInMonth = Math.round((DAYS_IN_MONTH[m] * 24) / res)
    samplesExpected += samplesInMonth
    for (let s = 0; s < samplesInMonth; s++, sampleIndex++) {
      const hour = Math.trunc((s * res) % 24)
      if (hour < 0 || hour > 23) continue
      const v = ts[sampleIndex]
      // A partial run (fewer than 35,040 points) shouldn't index past the end of the series.
      if (v == null || !Number.isFinite(v)) continue
      if (samples[m][hour] === 0 || Math.abs(v) > Math.abs(value[m][hour])) value[m][hour] = v
      samples[m][hour]++
    }
  }

  const cells: HeatCell[][] = []
  let peakFeedin: HeatCell | null = null
  let peakDelivery: HeatCell | null = null
  for (let m = 0; m < 12; m++) {
    const row: HeatCell[] = []
    for (let h = 0; h < 24; h++) {
      const cell: HeatCell = { month: m, hour: h, value_kW: value[m][h], samples: samples[m][h] }
      row.push(cell)
      if (cell.samples === 0) continue
      if (cell.value_kW < 0 && (peakFeedin == null || cell.value_kW < peakFeedin.value_kW)) peakFeedin = cell
      if (cell.value_kW >= 0 && (peakDelivery == null || cell.value_kW > peakDelivery.value_kW)) peakDelivery = cell
    }
    cells.push(row)
  }

  return {
    cells,
    samplesUsed: Math.min(sampleIndex, ts.length),
    samplesExpected,
    peakFeedin,
    peakDelivery,
  }
}

/** What the chosen pill treats as 100%, plus whether that number is measured or estimated. */
export interface HeatScaleRef {
  readonly id: HeatScaleId
  readonly label: string
  /** The reference value in kW. `null` = this pill can't be filled; show a written line instead of a grid. */
  readonly ref_kW: number | null
  /** Is this reference a value the engine reports, or an assumption? */
  readonly known: boolean
  /** One line: where this number comes from. Goes under the grid. */
  readonly provenance: string
  /** Set when `ref_kW` is null: why this scale can't show anything. */
  readonly blocked: string | null
}

/** The fields of `/results.netLoad` (and `/scope.netLoad`) this chart needs. */
export interface HeatNetLoad {
  contractedDeliveryCapacity_kW?: number | null
  deliveryCapacityKnown?: boolean | null
  peakDelivery_kW?: number | null
  peakFeedin_kW?: number | null
}

/**
 * The scale reference per pill:
 *  • MAX    — the larger of the engine's own peak offtake and peak feed-in. Falls back to scanning the
 *             grid itself when `netLoad` isn't available.
 *  • TRAFO  — the connection's contracted delivery capacity. At area level the engine may not know this
 *             for certain, in which case it's an assumption and the label says so.
 *  • FIVEKW — a fixed 5 kW, not a measurement.
 */
export function heatScaleRef(
  id: HeatScaleId,
  netLoad: HeatNetLoad | null | undefined,
  grid: HeatGrid | null,
): HeatScaleRef {
  const lk = HEAT_SCALES.find((s) => s.id === id)?.labelKey
  const label = lk ? t(lk) : id

  if (id === 'huis') {
    return {
      id, label, ref_kW: 5, known: true, blocked: null,
      provenance: t('heat.prov.huis'),
    }
  }

  if (id === 'netcap') {
    const cap = netLoad?.contractedDeliveryCapacity_kW
    if (cap == null || !Number.isFinite(cap) || cap <= 0) {
      return {
        id, label, ref_kW: null, known: false,
        provenance: '',
        blocked: t('heat.blocked.netcap'),
      }
    }
    const known = netLoad?.deliveryCapacityKnown === true
    return {
      id, label, ref_kW: cap, known, blocked: null,
      provenance: tf(known ? 'heat.prov.netcapKnown' : 'heat.prov.netcapEstimated', { cap: fmtKW(cap) }),
    }
  }

  // 'max'
  const pd = numOrNull(netLoad?.peakDelivery_kW)
  const pf = numOrNull(netLoad?.peakFeedin_kW)
  let ref: number | null = null
  let how = ''
  if (pd != null || pf != null) {
    ref = Math.max(Math.max(0, pd ?? 0), Math.abs(Math.min(0, -(pf ?? 0))))
    how = t('heat.how.fromCurve')
  } else if (grid) {
    let hi = 0
    for (const row of grid.cells) for (const c of row) if (c.samples > 0) hi = Math.max(hi, Math.abs(c.value_kW))
    ref = hi > 0 ? hi : null
    how = t('heat.how.fromGrid')
  }
  if (ref == null || ref <= 0) {
    return {
      id, label, ref_kW: null, known: false, provenance: '',
      blocked: t('heat.blocked.allZero'),
    }
  }
  return { id, label, ref_kW: ref, known: true, blocked: null, provenance: tf('heat.prov.max', { ref: fmtKW(ref), how }) }
}

function numOrNull(v: number | null | undefined): number | null {
  return v != null && Number.isFinite(v) ? v : null
}

/** Dutch-locale thousands separator, kW suffix. */
export function fmtKW(v: number): string {
  return `${Math.round(v).toLocaleString('nl-NL')} kW`
}

/**
 * Two branches on the sign of the value:
 *   value >= 0 (offtake)   white -> yellow -> orange -> red -> dark red
 *   value <  0 (feed-in)   white -> green -> blue -> dark blue
 * In both, t = |value| / reference, capped at 1.2 — anything above the reference lands on the saturated
 * end color. Uses `Math.trunc` (not `Math.round`) to match the integer truncation the ramp is defined by.
 *
 * Returns `null` when there's no reference: no color is the honest answer, not a gray that implies a value.
 */
export function heatmapColor(value_kW: number, ref_kW: number | null): string | null {
  if (ref_kW == null || !(ref_kW > 0) || !Number.isFinite(value_kW)) return null
  let r: number, g: number, b: number
  if (value_kW >= 0) {
    const t = Math.min(value_kW / ref_kW, 1.2)
    if (t < 0.5) {            // white -> yellow
      r = 255; g = 255; b = Math.trunc(255 * (1 - t / 0.5))
    } else if (t < 0.9) {     // yellow -> orange
      r = 255; g = Math.trunc(255 * (1 - ((t - 0.5) / 0.4) * 0.5)); b = 0
    } else if (t < 1.0) {     // orange -> red
      r = 255; g = Math.trunc(128 * (1 - (t - 0.9) / 0.1)); b = 0
    } else {                  // red -> dark red
      r = Math.trunc(255 * (1 - Math.min((t - 1.0) / 0.2, 1.0) * 0.5)); g = 0; b = 0
    }
  } else {
    const t = Math.min(Math.abs(value_kW) / ref_kW, 1.2)
    if (t < 0.5) {            // white -> green
      r = Math.trunc(255 * (1 - t / 0.5)); g = 255; b = Math.trunc(255 * (1 - t / 0.5))
    } else if (t < 0.9) {     // green -> blue
      r = 0; g = Math.trunc(255 * (1 - (t - 0.5) / 0.4)); b = Math.trunc((255 * (t - 0.5)) / 0.4)
    } else if (t < 1.0) {     // blue
      r = 0; g = 0; b = 255
    } else {                  // dark blue
      r = 0; g = 0; b = Math.trunc(255 * (1 - Math.min((t - 1.0) / 0.2, 1.0) * 0.5))
    }
  }
  return `#${hex2(r)}${hex2(g)}${hex2(b)}`
}

function hex2(v: number): string {
  return Math.max(0, Math.min(255, v)).toString(16).padStart(2, '0')
}

/**
 * Is this cell light enough that black text reads on it? Uses relative luminance (WCAG), not hue, so the
 * sign in the cell stays readable independent of color.
 */
export function heatCellTextIsDark(fill: string | null): boolean {
  if (!fill || fill.length !== 7) return true
  const c = [1, 3, 5].map((i) => {
    const s = parseInt(fill.slice(i, i + 2), 16) / 255
    return s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4)
  })
  return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2] > 0.42
}

// Legend — words and numbers, not color alone. Magnitude lives in lightness (white = nothing, saturated =
// full), which is colorblind-safe since lightness isn't a color channel. Sign lives only in the color
// family (green/blue vs. yellow/red), which IS the red-green confusion — so each cell also carries a '+'
// or '-' (see the component), and every band below names its own words and numbers.

export interface HeatBand {
  /** 'feedin' (value < 0) or 'delivery' (value >= 0). */
  readonly sign: 'feedin' | 'delivery'
  /** Lower and upper bound as a fraction of the reference; `toPct` null = "and above". */
  readonly fromPct: number
  readonly toPct: number | null
  /** Sample color from the middle of this band, from the same function the cells use. */
  readonly color: string
  /** Words: what this band means. */
  readonly words: string
  /** Numbers: this band's kW range at the current reference. */
  readonly range: string
}

/** The four bands per sign, with their kW bounds at this reference. Breakpoints: 0.5 / 0.9 / 1.0 / 1.2. */
export function heatBands(ref_kW: number | null): readonly HeatBand[] {
  if (ref_kW == null || !(ref_kW > 0)) return []
  const kw = (p: number) => Math.round(ref_kW * p).toLocaleString('nl-NL')
  const band = (
    sign: 'feedin' | 'delivery', fromPct: number, toPct: number | null, at: number, words: string,
  ): HeatBand => ({
    sign,
    fromPct,
    toPct,
    color: heatmapColor(sign === 'feedin' ? -ref_kW * at : ref_kW * at, ref_kW) ?? '#ffffff',
    words,
    range: toPct == null
      ? `vanaf ${kw(fromPct)} kW`
      : `${kw(fromPct)} – ${kw(toPct)} kW`,
  })
  return [
    band('delivery', 1.0, null, 1.25, t('heat.band.deliveryOver')),
    band('delivery', 0.9, 1.0, 0.95, t('heat.band.deliveryJustUnder')),
    band('delivery', 0.5, 0.9, 0.7, t('heat.band.deliveryOverHalf')),
    band('delivery', 0, 0.5, 0.25, t('heat.band.deliveryToHalf')),
    band('feedin', 0, 0.5, 0.25, t('heat.band.feedinToHalf')),
    band('feedin', 0.5, 0.9, 0.7, t('heat.band.feedinOverHalf')),
    band('feedin', 0.9, 1.0, 0.95, t('heat.band.feedinJustUnder')),
    band('feedin', 1.0, null, 1.25, t('heat.band.feedinOver')),
  ]
}

/** Which bands actually occur in this grid — a legend showing colors that aren't present would be misleading. */
export function heatBandsPresent(grid: HeatGrid | null, ref_kW: number | null): readonly HeatBand[] {
  const all = heatBands(ref_kW)
  if (!grid || ref_kW == null || !(ref_kW > 0)) return all
  return all.filter((b) => {
    for (const row of grid.cells) {
      for (const c of row) {
        if (c.samples === 0) continue
        const isFeedin = c.value_kW < 0
        if ((b.sign === 'feedin') !== isFeedin) continue
        const t = Math.abs(c.value_kW) / ref_kW
        if (t >= b.fromPct && (b.toPct == null ? true : t < b.toPct)) return true
      }
    }
    return false
  })
}

// ECharts option — native heatmap series.

/** How a cell carries its text: the sign (colorblind fallback) or the full value. */
export type HeatCellText = 'sign' | 'value'

function chartFont(): number {
  const v = parseFloat(cssVar('--lux-text-xs') || '')
  return Number.isFinite(v) && v > 0 ? v : 12
}

/** Compact kW: MW with one decimal once values reach the thousands, otherwise whole kW. */
export function fmtCompact(v: number): string {
  const a = Math.abs(v)
  if (a >= 1000) return `${(v / 1000).toLocaleString('nl-NL', { maximumFractionDigits: 1 })} MW`
  return `${Math.round(v).toLocaleString('nl-NL')} kW`
}

export interface HeatOptionArgs {
  readonly grid: HeatGrid
  readonly ref: HeatScaleRef
  /** Text in the cells. 'sign' shows only '+'/'-', 'value' shows the compact value. */
  readonly cellText: HeatCellText
  /** Panel width in px; decides whether text still fits in a cell. */
  readonly widthPx: number
}

/** Space reserved on the left for month names; the component uses the same constant. */
const GRID_LEFT = 78

/** How wide one cell becomes at this panel width. */
export function heatCellWidth(widthPx: number): number {
  return Math.max(0, (widthPx - GRID_LEFT - 12) / 24)
}

/**
 * Does the requested text still fit in a cell? One rule shared by the option builder and the component,
 * so the component's text-mode toggle is never a dead control. A sign is one character (>= 13px); a value
 * like "-20.3 MW" needs upward of forty.
 */
export function heatCellTextFits(widthPx: number, cellText: HeatCellText): boolean {
  const w = heatCellWidth(widthPx)
  return cellText === 'value' ? w >= 40 : w >= 13
}

/**
 * A color list along the real ramp, from -reference (left) to +reference (right), for the `visualMap`
 * below. Used only as a fallback path; individual cells get their color from `heatmapColor`.
 */
function rampStops(ref_kW: number, n = 41): string[] {
  const out: string[] = []
  for (let i = 0; i < n; i++) {
    const v = -ref_kW + (2 * ref_kW * i) / (n - 1)
    out.push(heatmapColor(v, ref_kW) ?? '#ffffff')
  }
  return out
}

/**
 * The option for a native ECharts `heatmap` series.
 *
 * Each cell's color comes from `heatmapColor` individually, not from ECharts' own color interpolation:
 * the ramp is a different piecewise function per sign with a hard white floor, and an interpolated
 * `visualMap` would round off those breakpoints. Per-cell `itemStyle.color` wins over the visualMap color,
 * so the exact ramp stays in control.
 *
 * A `visualMap` is still required, even though it's invisible (`show: false`) and the legend under the
 * grid does the explaining: ECharts throws in development mode if a heatmap series has no visualMap
 * targeting it — silently working in production but crashing the dev server, which is the wrong place to
 * find that out. Its own color list follows the same ramp, so the required-but-unused fallback path can't
 * produce a different-looking chart than the real one.
 *
 * January is on top (`inverse: true` on the category y-axis).
 */
export function netloadHeatmapOption(args: HeatOptionArgs) {
  const { grid, ref, cellText, widthPx } = args
  const fs = chartFont()
  const text = cssVar('--lux-text') || '#1d1d1b'
  const faint = cssVar('--lux-text-faint') || '#6a6862'
  const border = cssVar('--lux-border') || '#cfe1e0'

  const left = GRID_LEFT
  const cellW = heatCellWidth(widthPx)
  const showText = heatCellTextFits(widthPx, cellText)

  const data = [] as Array<Record<string, unknown>>
  for (const row of grid.cells) {
    for (const c of row) {
      if (c.samples === 0) continue // no data = no cell, no color
      const fill = heatmapColor(c.value_kW, ref.ref_kW)
      data.push({
        value: [c.hour, c.month, c.value_kW],
        itemStyle: { color: fill ?? 'transparent', borderColor: border, borderWidth: 0.5 },
        label: {
          show: showText,
          color: heatCellTextIsDark(fill) ? '#1d1d1b' : '#ffffff',
          fontSize: Math.max(9, fs - 3),
          formatter: () => (cellText === 'value'
            ? `${c.value_kW < 0 ? '-' : '+'}${fmtCompact(Math.abs(c.value_kW))}`
            : (c.value_kW < 0 ? '-' : '+')),
        },
      })
    }
  }

  return {
    animation: false,
    textStyle: { fontFamily: 'inherit', color: text, fontSize: fs },
    grid: { left, right: 12, top: 10, bottom: 34 },
    tooltip: {
      trigger: 'item',
      backgroundColor: cssVar('--lux-overlay') || '#ffffff',
      borderColor: cssVar('--lux-border-strong') || '#55554f',
      textStyle: { color: text, fontSize: fs },
      formatter: (p: { value: [number, number, number] }) => {
        const [h, m, v] = p.value
        const pct = ref.ref_kW ? (Math.abs(v) / ref.ref_kW) * 100 : null
        const word = t(v < 0 ? 'common.feedin' : 'common.offtake')
        const hh = `${String(h).padStart(2, '0')}:00 – ${String((h + 1) % 24).padStart(2, '0')}:00`
        const lines = [
          `<b>${heatMonths()[m]}</b>, ${hh}`,
          tf('heat.tooltipValue', { word, kW: Math.round(Math.abs(v)).toLocaleString('nl-NL') }),
        ]
        if (pct != null) {
          // Against the 5kW-house scale a percentage can run into the hundreds of thousands and stop being
          // readable; past 1000% a multiple ("400x") reads better for the same number.
          const est = ref.known ? '' : t('heat.estimatedSuffix')
          lines.push(pct >= 1000
            ? tf('heat.tooltipMultiple', { x: (pct / 100).toLocaleString('nl-NL', { maximumFractionDigits: 0 }), label: ref.label, est })
            : tf('heat.tooltipPercent', { pct: pct.toLocaleString('nl-NL', { maximumFractionDigits: pct >= 100 ? 0 : 1 }), label: ref.label, est }))
        }
        lines.push(`<span style="opacity:.7">${t('heat.strongestInCell')}</span>`)
        return lines.join('<br>')
      },
    },
    xAxis: {
      type: 'category',
      data: Array.from({ length: 24 }, (_, h) => String(h)),
      name: t('heat.axisHourOfDay'),
      nameLocation: 'middle',
      nameGap: 22,
      nameTextStyle: { color: faint, fontSize: fs },
      axisLine: { lineStyle: { color: border } },
      axisTick: { show: false },
      axisLabel: { color: faint, fontSize: Math.max(9, fs - 2), interval: cellW >= 16 ? 0 : 1 },
      splitArea: { show: false },
    },
    yAxis: {
      type: 'category',
      // January on top, December on the bottom.
      data: heatMonths(),
      inverse: true,
      axisLine: { lineStyle: { color: border } },
      axisTick: { show: false },
      axisLabel: { color: faint, fontSize: Math.max(9, fs - 2) },
      splitArea: { show: false },
    },
    // Required for a heatmap series (see the function doc above); invisible, colors follow the same ramp.
    visualMap: {
      show: false,
      type: 'continuous',
      seriesIndex: 0,
      dimension: 2,
      min: -(ref.ref_kW ?? 1),
      max: ref.ref_kW ?? 1,
      inRange: { color: rampStops(ref.ref_kW ?? 1) },
    },
    series: [{
      type: 'heatmap',
      data,
      progressive: 0,
      emphasis: { itemStyle: { borderColor: cssVar('--lux-text') || '#1d1d1b', borderWidth: 1.5 } },
    }],
  }
}
