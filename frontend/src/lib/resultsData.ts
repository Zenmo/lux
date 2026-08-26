import { t } from './i18n/labels'
import { peakWeekStartIndex, assetFlowLabel, carrierTotals, SANKEY_NODE, DAY_FROM_H, DAY_TO_H, JAN1_DOW, WEEKEND_FROM_DOW } from './charts.js'
import type { SankeyData, NetLoadData, AssetFlow, DurationCurve, TotalsCarrier } from './charts.js'

export interface Win { from: number; samples: number }

export function peakDayStart(bal: readonly number[], res: number, dir: 'delivery' | 'feedin'): number | null {
  const perDay = Math.round(24 / res)
  if (bal.length < perDay) return null
  let best = 0
  for (let i = 1; i < bal.length; i++) {
    const v = bal[i]
    if (!isFinite(v)) continue
    if (dir === 'delivery' ? v > bal[best] : v < bal[best]) best = i
  }
  return Math.min(Math.floor(best / perDay) * perDay, bal.length - perDay)
}

export function resolveWin(period: string, bal: readonly number[] | null | undefined, res: number): Win | null {
  const b = bal || []
  const week = Math.round(168 / res)
  const day = Math.round(24 / res)
  if (period === 'jaar') return b.length ? { from: 0, samples: b.length } : null
  // Live's two windows. The model year has no "now", so the honest week and day to open on are the ones the
  // reader is looking for anyway: the week and the day of the highest offtake.
  if (period === 'week') {
    const s = peakWeekStartIndex(b as number[], res, 'delivery')
    return s == null ? null : { from: s, samples: week }
  }
  if (period === 'oneDay') {
    const s = peakDayStart(b, res, 'delivery')
    return s == null ? null : { from: s, samples: day }
  }
  if (period === 'pwWinter' || period === 'pwZomer') {
    const s = peakWeekStartIndex(b as number[], res, period === 'pwWinter' ? 'delivery' : 'feedin')
    return s == null ? null : { from: s, samples: week }
  }
  if (period === 'pdWinter' || period === 'pdZomer') {
    const s = peakDayStart(b, res, period === 'pdWinter' ? 'delivery' : 'feedin')
    return s == null ? null : { from: s, samples: day }
  }
  return null
}

// THE TIME BAR'S OWN RANGE. Two grips over the period's window, in absolute quarter-hour indices so the
// numbers under the picture are read off exactly the samples the picture draws. `t0`/`t1` are fractions of
// that window (0..1), which is what a grip position is; the window can move under them (a period change
// drops the trim entirely) without the fractions meaning something different.
export function trimWin(win: Win | null, t0: number, t1: number): Win | null {
  if (!win) return null
  const lo = Math.max(0, Math.min(t0, t1))
  const hi = Math.min(1, Math.max(t0, t1))
  const from = win.from + Math.round(lo * win.samples)
  const to = win.from + Math.round(hi * win.samples)
  const samples = Math.max(2, to - from)
  return { from, samples }
}

export function maskFor(period: string, res: number): ((i: number) => boolean) | null {
  const perDay = Math.round(24 / res)
  if (period === 'dag') return (i) => { const h = (i % perDay) * res; return h > DAY_FROM_H && h <= DAY_TO_H }
  if (period === 'nacht') return (i) => { const h = (i % perDay) * res; return !(h > DAY_FROM_H && h <= DAY_TO_H) }
  if (period === 'weekdagen') return (i) => ((Math.floor(i / perDay) + JAN1_DOW) % 7) < WEEKEND_FROM_DOW
  if (period === 'weekend') return (i) => ((Math.floor(i / perDay) + JAN1_DOW) % 7) >= WEEKEND_FROM_DOW
  return null
}

export interface NetStats {
  import_MWh: number; export_MWh: number
  peakDelivery_kW: number; peakFeedin_kW: number
  meanImp_kW: number; meanExp_kW: number
  hours: number; samples: number
}

export function netStats(bal: readonly number[] | null | undefined, res: number, win: Win | null, keep?: ((i: number) => boolean) | null): NetStats {
  const b = bal || []
  const from = win ? Math.max(0, win.from) : 0
  const to = win ? Math.min(b.length, win.from + win.samples) : b.length
  let imp = 0, exp = 0, pk = 0, tr = 0, n = 0
  for (let i = from; i < to; i++) {
    const v = b[i]
    if (v == null || !isFinite(v) || (keep && !keep(i))) continue
    if (v > 0) imp += v; else exp -= v
    if (v > pk) pk = v
    if (v < tr) tr = v
    n++
  }
  return {
    import_MWh: (imp * res) / 1000, export_MWh: (exp * res) / 1000,
    peakDelivery_kW: pk, peakFeedin_kW: -tr,
    meanImp_kW: n ? imp / n : 0, meanExp_kW: n ? exp / n : 0,
    hours: n * res, samples: n,
  }
}

export function hoursOverLimits(bal: readonly number[] | null | undefined, res: number, del: number | null | undefined, feed: number | null | undefined, win?: Win | null, keep?: ((i: number) => boolean) | null): { overDel_h: number; overFeed_h: number } {
  const b = bal || []
  const from = win ? Math.max(0, win.from) : 0
  const to = win ? Math.min(b.length, win.from + win.samples) : b.length
  let od = 0, of_ = 0
  for (let i = from; i < to; i++) {
    const v = b[i]
    if (v == null || !isFinite(v) || (keep && !keep(i))) continue
    if (del != null && del > 0 && v > del) od++
    if (feed != null && feed > 0 && -v > feed) of_++
  }
  return { overDel_h: od * res, overFeed_h: of_ * res }
}

export interface BarPart { label: string; mwh: number; colorVar: string; shareOfBar: number }
export interface BarSpec { title: string; total_MWh: number; parts: BarPart[] }

function withShares(title: string, parts: Array<{ label: string; mwh: number; colorVar: string }>): BarSpec {
  const kept = parts.filter((p) => p.mwh > 0.0005)
  const total = kept.reduce((a, p) => a + p.mwh, 0)
  return { title, total_MWh: total, parts: kept.map((p) => ({ ...p, shareOfBar: total > 0 ? (p.mwh / total) * 100 : 0 })) }
}

export function selfconsBars(s: SankeyData | null | undefined): BarSpec[] {
  const d = s || {}
  const self = Math.max(0, d.selfConsumed_MWh ?? 0)
  const imp = Math.max(0, d.importElectricity_MWh ?? 0)
  const exp = Math.max(0, d.exportElectricity_MWh ?? 0)
  return [
    withShares(t('common.consumption'), [
      { label: t('rc.tot.locallyGenerated'), mwh: self, colorVar: '--dv-pv' },
      { label: t('rc.tot.externalSources'), mwh: imp, colorVar: '--dv-cat-5' },
    ]),
    withShares(t('common.production'), [
      { label: t('rc.tot.locallyUsed'), mwh: self, colorVar: '--dv-pv' },
      { label: t('rc.tot.returnedToGrid'), mwh: exp, colorVar: '--dv-batt' },
    ]),
  ]
}

const QUAL = ['--dv-qual-1', '--dv-qual-2', '--dv-qual-3', '--dv-qual-5', '--dv-qual-6', '--dv-qual-7', '--dv-qual-8', '--dv-qual-4'] // Okabe-Ito, fixed order; yellow last (weakest on white)
const DEVICE_CONSUMPTION: ReadonlySet<string> = new Set([
  'fixedConsumptionElectric_kW', 'batteriesChargingPower_kW', 'districtHeatDelivery_kW',
  'electricHobConsumption_kW', 'electrolyserElectricityConsumption_kW', 'evChargingPower_kW',
  'heatPumpElectricityConsumption_kW', 'airConditionersElectricPower_kW',
])
const DEVICE_ELECTRIC: ReadonlySet<string> = new Set([
  'fixedConsumptionElectric_kW', 'batteriesChargingPower_kW', 'batteriesDischargingPower_kW',
  'CHPProductionElectric_kW', 'electricHobConsumption_kW', 'electrolyserElectricityConsumption_kW',
  'evChargingPower_kW', 'heatPumpElectricityConsumption_kW', 'pvProductionElectric_kW', 'V2GPower_kW',
  'windProductionElectric_kW', 'airConditionersElectricPower_kW', 'hydrogenFuelCellProductionElectric_kW',
  'dieselGeneratorProductionElectric_kW', 'methaneGeneratorProductionElectric_kW',
])

export function deviceBars(flows: AssetFlow[] | null | undefined): BarSpec[] {
  const electric = (flows || []).filter((f) => f.category && DEVICE_ELECTRIC.has(f.category))
  const cons: Array<{ label: string; mwh: number; colorVar: string }> = []
  const prod: Array<{ label: string; mwh: number; colorVar: string }> = []
  let ci = 0, pi = 0
  for (const f of electric) {
    const cat = f.category as string
    const mwh = Math.abs(f.integral_MWh ?? 0)
    if (DEVICE_CONSUMPTION.has(cat)) cons.push({ label: assetFlowLabel(cat), mwh, colorVar: QUAL[ci++ % QUAL.length] })
    else prod.push({ label: assetFlowLabel(cat), mwh, colorVar: QUAL[pi++ % QUAL.length] })
  }
  return [withShares(t('common.consumption'), cons), withShares(t('common.production'), prod)]
}

export function carrierBars(s: SankeyData | null | undefined, carrier: TotalsCarrier): BarSpec[] {
  const imp = carrierTotals(s, carrier, 'import').map((r) => ({ label: r.label, mwh: r.mwh, colorVar: r.colorVar }))
  const exp = carrierTotals(s, carrier, 'export').map((r) => ({ label: r.label, mwh: r.mwh, colorVar: r.colorVar }))
  return [withShares(t('common.import'), imp), withShares(t('common.export'), exp)]
}

export function windowBars(stats: NetStats): BarSpec[] {
  return [
    withShares(t('common.import'), [{ label: t('carrier.electricity'), mwh: stats.import_MWh, colorVar: '--dv-cat-5' }]),
    withShares(t('common.export'), [{ label: t('carrier.electricity'), mwh: stats.export_MWh, colorVar: '--dv-batt' }]),
  ]
}

export interface FlowRow { label: string; mwh: number; sharePct: number; colorVar: string }

export function flowLegendRows(s: SankeyData | null | undefined): FlowRow[] {
  const d = s || {}
  const EPS = 0.001
  const own = Math.max(0, d.selfConsumed_MWh ?? 0) + Math.max(0, d.exportElectricity_MWh ?? 0) + Math.max(0, d.exportHydrogen_MWh ?? 0)
  const src: Array<[string, number, string]> = [
    [t('chart.sankey.ownGeneration'), own, SANKEY_NODE.ownGeneration],
    [t('chart.sankey.importElectricity'), d.importElectricity_MWh ?? 0, SANKEY_NODE.importElectricity],
    [t('chart.sankey.importGas'), d.importMethane_MWh ?? 0, SANKEY_NODE.importGas],
    [t('chart.sankey.importFuel'), d.importPetroleum_MWh ?? 0, SANKEY_NODE.importFuel],
    [t('chart.sankey.importHeatNet'), d.importHeat_MWh ?? 0, SANKEY_NODE.importHeatNet],
    [t('chart.sankey.importHydrogen'), d.importHydrogen_MWh ?? 0, SANKEY_NODE.importHydrogen],
  ]
  const use = Math.max(0, d.selfConsumed_MWh ?? 0) + Math.max(0, d.importElectricity_MWh ?? 0) + Math.max(0, d.importMethane_MWh ?? 0) + Math.max(0, d.importPetroleum_MWh ?? 0) + Math.max(0, d.importHeat_MWh ?? 0) + Math.max(0, d.importHydrogen_MWh ?? 0)
  const dst: Array<[string, number, string]> = [
    [t('chart.sankey.consumption'), use, SANKEY_NODE.consumption],
    [t('chart.sankey.exportElectricity'), d.exportElectricity_MWh ?? 0, SANKEY_NODE.exportElectricity],
    [t('chart.sankey.exportHydrogen'), d.exportHydrogen_MWh ?? 0, SANKEY_NODE.exportHydrogen],
  ]
  const totalIn = src.reduce((a, [, v]) => a + Math.max(0, v), 0) || 1
  return [...src, ...dst].filter(([, v]) => v > EPS).map(([label, mwh, colorVar]) => ({ label, mwh, sharePct: (Math.max(0, mwh) / totalIn) * 100, colorVar }))
}

export interface GridCurveRow { key: string; label: string; colorVar: string; curve: DurationCurve | undefined; peakDelivery_kW: number; peakFeedin_kW: number }

export function gridCurveRows(nl: NetLoadData | null | undefined, period: string): GridCurveRow[] {
  const d = nl || {}
  const peaks = (c: DurationCurve | undefined) => {
    const arr = c?.kW || []
    return { peakDelivery_kW: arr.length ? Math.max(arr[0], 0) : 0, peakFeedin_kW: arr.length ? Math.max(-arr[arr.length - 1], 0) : 0 }
  }
  const row = (key: string, label: string, colorVar: string, curve: DurationCurve | undefined): GridCurveRow => ({ key, label, colorVar, curve, ...peaks(curve) })
  if (period === 'seizoen') return [row('summer', t('chart.ldc.summerWeek'), '--dv-cat-2', d.summer), row('winter', t('chart.ldc.winterWeek'), '--dv-cat-1', d.winter)]
  if (period === 'dagnacht') return [row('daytime', t('rc.period.daytime'), '--dv-cat-2', d.daytime), row('nighttime', t('rc.period.night'), '--dv-cat-1', d.nighttime)]
  if (period === 'weekweekend') return [row('weekday', t('common.weekdays'), '--dv-cat-2', d.weekday), row('weekend', t('common.weekend'), '--dv-cat-1', d.weekend)]
  return [row('total', t('chart.ldc.year'), '--dv-net', d.total)]
}

export function gridMasksFor(period: string, res: number): Array<{ key: string; keep: ((i: number) => boolean) | null; win?: undefined } | { key: string; keep?: undefined; win: 'pwZomer' | 'pwWinter' }> {
  if (period === 'dagnacht') return [{ key: 'daytime', keep: maskFor('dag', res) }, { key: 'nighttime', keep: maskFor('nacht', res) }]
  if (period === 'weekweekend') return [{ key: 'weekday', keep: maskFor('weekdagen', res) }, { key: 'weekend', keep: maskFor('weekend', res) }]
  if (period === 'seizoen') return [{ key: 'summer', win: 'pwZomer' }, { key: 'winter', win: 'pwWinter' }]
  return [{ key: 'total', keep: null }]
}
