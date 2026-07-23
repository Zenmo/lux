// NL number formatting for KPIs/tables. DESIGN.md: tabular-nums on numbers (handled in CSS).
const nl0 = new Intl.NumberFormat('nl-NL', { maximumFractionDigits: 0 })
const nl1 = new Intl.NumberFormat('nl-NL', { maximumFractionDigits: 1 })
// Vaste-decimalen-varianten: de AnyLogic-charts tonen sommige KPI's met DecimalFormat("0.0")/("0.00")
// (bv. batterij-cycli/levensduur, ChartBatteries r.179/372) — altijd precies 1 resp. 2 decimalen.
const nl1f = new Intl.NumberFormat('nl-NL', { minimumFractionDigits: 1, maximumFractionDigits: 1 })
const nl2f = new Intl.NumberFormat('nl-NL', { minimumFractionDigits: 2, maximumFractionDigits: 2 })

export const fmtMWh = (v) => (v == null ? '—' : nl0.format(v))
export const fmt1 = (v) => (v == null ? '—' : nl1.format(v))
export const fmt1f = (v) => (v == null ? '—' : nl1f.format(v))
export const fmt2f = (v) => (v == null ? '—' : nl2f.format(v))
export const fmtPct = (v) => (v == null ? '—' : nl1.format(v * 100) + '%')
// Kosten-KPI's: het origineel toont "€ " + DecimalFormat("#,##0").format(roundToInt(x)) (ChartEnergyCosts
// f_setYearlyKPIs r.31-35 e.a.) — hele euro's met duizendtalscheiding; nl-NL gebruikt daarvoor de punt.
export const fmtEur = (v) => (v == null ? '—' : '€ ' + nl0.format(Math.round(v)))

// Resolve a CSS custom property (e.g. '--dv-net') to its computed value — ECharts needs concrete colours,
// and --dv-net is theme-dependent so this must be called after a theme change.
export function cssVar(name) {
  return getComputedStyle(document.documentElement).getPropertyValue(name).trim()
}
