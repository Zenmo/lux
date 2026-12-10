import { uiRoot } from "./uiRoot"

// Dutch-locale number formatting for KPIs/tables (tabular-nums styling lives in CSS).
const nl0 = new Intl.NumberFormat("nl-NL", { maximumFractionDigits: 0 })
const nl1 = new Intl.NumberFormat("nl-NL", { maximumFractionDigits: 1 })
// Fixed-decimal variants: some KPIs (e.g. battery cycle count / lifetime) always show exactly 1 or 2 decimals.
const nl1f = new Intl.NumberFormat("nl-NL", {
    minimumFractionDigits: 1,
    maximumFractionDigits: 1,
})
const nl2f = new Intl.NumberFormat("nl-NL", {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
})

export const fmtMWh = (v?: number | null) => (v == null ? "—" : nl0.format(v))
export const fmt0 = (v?: number | null) => (v == null ? "—" : nl0.format(v))
export const fmt1 = (v?: number | null) => (v == null ? "—" : nl1.format(v))
export const fmt1f = (v?: number | null) => (v == null ? "—" : nl1f.format(v))
export const fmt2f = (v?: number | null) => (v == null ? "—" : nl2f.format(v))
export const fmtPct = (v?: number | null) =>
    v == null ? "—" : nl1.format(v * 100) + "%"
// Cost KPIs: whole euros with thousands separators (nl-NL uses a period for that).
export const fmtEur = (v?: number | null) =>
    v == null ? "—" : "€ " + nl0.format(Math.round(v))
// A difference in whole euros, with its sign in front: "+ € 1.200", "− € 300", "€ 0".
export function fmtEurChange(v?: number | null): string {
    if (v == null) {
        return ""
    }
    const rounded = Math.round(v)
    const sign = rounded > 0 ? "+ " : rounded < 0 ? "− " : ""
    return sign + "€ " + nl0.format(Math.abs(rounded))
}
// A price per kW or kWh, with a fixed number of decimals: "€ 0,0250".
export const fmtEurPrice = (v: number | null | undefined, decimals: number) =>
    v == null
        ? "—"
        : "€ "
          + v.toLocaleString("nl-NL", {
              minimumFractionDigits: decimals,
              maximumFractionDigits: decimals,
          })

// Resolve a CSS custom property (e.g. '--dv-net') to its computed value — ECharts needs concrete colours,
// and --dv-net is theme-dependent so this must be called after a theme change.
export function cssVar(name: string) {
    return getComputedStyle(uiRoot())
        .getPropertyValue(name)
        .trim()
}
