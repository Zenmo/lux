/**
 * R2 — the 15 tick-boxes of the original's CAPEX/OPEX configuration window.
 *
 * WHAT THIS IS. The AnyLogic app opens a dialog behind "Klik hier om de CAPEX en OPEX berekening te
 * configureren": "Welke assets moeten meegenomen worden in de totaal berekening?", 15 check-boxes in two
 * columns (screenshots `C:\dev\lux2\screenshots-anylogic\chrome_T5NZ95YIuS.png` = main screen, Financieel >
 * CAPEX; `...\chrome_GbaQkUBXQh.png` = the company portal, Financieel > CAPEX). In the source those boxes are
 * `c_includeAssetSelection` (ChartCAPEXAndOPEX/Variables.xml) and every one of them starts TICKED. The chart
 * then works on `c_includeAssetSelection ∩ activeAssets` (f_setChartCAPEXAndOPEXValues r.146-147).
 *
 * WHERE THE 15 KEYS COME FROM — checked, not assumed. The headless engine keeps the same list under the same
 * name: `ASSET_ORDER` in `C:\dev\lux2\backend\merged\src\main\java\energy\lux\results\RapidRunSerializer.java`
 * lines 874-879, with the comment "c_defaultOrderAssets == c_includeAssetSelection … identieke 15-lijsten,
 * alle checkboxen standaard aangevinkt". The order below is that array's order, and the two columns are its
 * first 8 / last 7 — which is exactly how the original splits them on screen. So no tick-box here is invented:
 * all 15 map 1:1 onto an `OL_EnergyAssetType` the engine iterates.
 *
 * WHAT THE ENGINE ACTUALLY SENDS PER RUN is a subset: `capexOpexOf` (same file, r.1051-1052) skips any type not
 * in `getActiveAssets()`, and zeroes CAPEX/OPEX when the count is 0 (r.1058). Measured on the running engine
 * (`GET /results`, 26 Jul): businesspark serves 7 of the 15 (STORAGE_ELECTRIC, PHOTOVOLTAIC, WINDMILL,
 * GAS_BURNER, ELECTRIC_VEHICLE, ELECTRIC_VAN, ELECTRIC_TRUCK), woonwijk serves 2 (GAS_BURNER,
 * ELECTRIC_VEHICLE). The other rows therefore have NO engine numbers to include or exclude, and the modal
 * shows them disabled with the reason written out — never a zero standing in for a missing number.
 *
 * THE ARITHMETIC IS HONEST. Un-ticking does not compute anything new: `capexOpexKpis` (charts.ts:783-802) sums
 * the engine's own per-asset `capex_eurpyr` / `opex_eurpyr`, so leaving an asset out is a sum over a subset of
 * engine-served amounts — the same intersection the original does. `filterCapexOpex` below builds that subset
 * and hands it to the existing function unchanged; there is no second cost implementation.
 *
 * The Dutch captions are the dialog's own (they differ from `f_getAssetName` / `ASSET_NAME` in charts.ts —
 * "Zonnepanelen" here vs "PV" there, "Warmtepompen" vs "Warmtepomp"), copied verbatim off the screenshots
 * including the original's own capitalisation. They are hardcoded for the same reason NotBuiltYet.svelte
 * hardcodes its sentence: the locale tables are owned by the open translation PRs (#42 / #50 / #53) and are
 * off limits, so this goes into the i18n batch afterwards.
 */
import type { CapexOpexAsset, CapexOpexData } from './charts'

/** One row of the dialog: the engine's asset key, the dialog's own caption, and which column it stands in. */
import { t } from './i18n/labels.js'
import type { LabelKey } from './i18n/labels.js'

export interface CapexAssetRow {
  /** `OL_EnergyAssetType.toString()` — the same string the payload's `asset` field carries. */
  key: string
  /** The string-table row with the check-box caption, verbatim from the original dialog (A-16 sweep). */
  labelKey: LabelKey
  /** 1 = left column (the first 8 of ASSET_ORDER), 2 = right column (the last 7). */
  column: 1 | 2
}

/** The 15 rows, in the engine's ASSET_ORDER (RapidRunSerializer.java:874-879) = the dialog's reading order. */
export const CAPEX_ASSET_ROWS: readonly CapexAssetRow[] = [
  { key: 'STORAGE_ELECTRIC', labelKey: 'capex.asset.storageElectric', column: 1 },
  { key: 'PHOTOVOLTAIC', labelKey: 'capex.asset.photovoltaic', column: 1 },
  { key: 'HEAT_PUMP_AIR', labelKey: 'capex.asset.heatPumpAir', column: 1 },
  { key: 'PHOTOTHERMAL', labelKey: 'capex.asset.photothermal', column: 1 },
  { key: 'WINDMILL', labelKey: 'capex.asset.windmill', column: 1 },
  { key: 'ELECTROLYSER', labelKey: 'capex.asset.electrolyser', column: 1 },
  { key: 'HYDROGEN_STORAGE', labelKey: 'capex.asset.hydrogenStorage', column: 1 },
  { key: 'FUEL_CELL', labelKey: 'capex.asset.fuelCell', column: 1 },
  { key: 'DIESEL_GENERATOR', labelKey: 'capex.asset.dieselGenerator', column: 2 },
  { key: 'METHANE_GENERATOR', labelKey: 'capex.asset.methaneGenerator', column: 2 },
  { key: 'GAS_BURNER', labelKey: 'capex.asset.gasBurner', column: 2 },
  { key: 'ELECTRIC_VEHICLE', labelKey: 'capex.asset.electricVehicle', column: 2 },
  { key: 'ELECTRIC_VAN', labelKey: 'capex.asset.electricVan', column: 2 },
  { key: 'ELECTRIC_TRUCK', labelKey: 'capex.asset.electricTruck', column: 2 },
  { key: 'HYDROGEN_TRUCK', labelKey: 'capex.asset.hydrogenTruck', column: 2 },
]

/** The 15 keys in ASSET_ORDER order — the sort key for anything that has to stay in the original's order. */
export const CAPEX_ASSET_KEYS: readonly string[] = CAPEX_ASSET_ROWS.map((r) => r.key)

/**
 * The start state of the dialog: all 15 ticked (Variables.xml, quoted at RapidRunSerializer.java:870-871).
 * A fresh array per call, so each mounting screen keeps its own selection — the original has one dialog per
 * result panel too.
 */
export function defaultIncludedAssets(): string[] {
  return [...CAPEX_ASSET_KEYS]
}

/**
 * What a row can be. Only the first two are clickable; the last two carry a written reason instead of a
 * number, because the engine sent nothing for them in this run.
 *  - `included` — the engine serves it in this run and the box is ticked: it counts in the total.
 *  - `excluded` — the engine serves it, the box is un-ticked: left out of the total.
 *  - `zero`     — the engine sent the type but with count 0, so its CAPEX/OPEX are 0: nothing to leave out.
 *  - `absent`   — the engine sent no entry for this type in this run: no numbers exist to include.
 */
export type CapexRowState = 'included' | 'excluded' | 'zero' | 'absent'

export interface CapexRowModel extends CapexAssetRow {
  state: CapexRowState
  /** true for `zero` and `absent`: the box cannot be ticked because there is nothing behind it. */
  disabled: boolean
  /** How many of this asset the engine counted in this run; null when it sent no entry at all. */
  count: number | null
  /** The written reason for a disabled row; empty for the two live states. */
  reason: string
}

const REASON_ABSENT = (): string => t('capex.reason.absent')
const REASON_ZERO = (): string => t('capex.reason.zero')

/**
 * Build the 15 rows for the dialog from the payload's asset list plus the current tick state. Pure: no
 * fetching, no engine call — it reads exactly what `GET /results` (or `GET /scope`) already put in the payload.
 */
export function capexRowModel(
  assets: readonly CapexOpexAsset[] | null | undefined,
  included: readonly string[],
): CapexRowModel[] {
  const byKey = new Map<string, CapexOpexAsset>()
  for (const a of assets ?? []) if (a.asset) byKey.set(a.asset, a)
  const on = new Set(included)
  return CAPEX_ASSET_ROWS.map((row) => {
    const served = byKey.get(row.key)
    if (!served) return { ...row, state: 'absent' as const, disabled: true, count: null, reason: REASON_ABSENT() }
    const count = served.count ?? 0
    if (count <= 0) return { ...row, state: 'zero' as const, disabled: true, count, reason: REASON_ZERO() }
    const state: CapexRowState = on.has(row.key) ? 'included' : 'excluded'
    return { ...row, state, disabled: false, count, reason: '' }
  })
}

/** The keys the engine really serves in this run (entry present AND count > 0), in the original's order. */
export function servedAssetKeys(assets: readonly CapexOpexAsset[] | null | undefined): string[] {
  return capexRowModel(assets, []).filter((r) => !r.disabled).map((r) => r.key)
}

/**
 * The asset-pick list for the existing segmented control / dropdown: served ∩ ticked, in ASSET_ORDER order.
 * Un-ticking an asset therefore removes its button, and the panels' existing "fall back to Totaal when the
 * pick no longer exists" line (f_setChartCAPEXAndOPEX r.22-28) does the rest — no new fallback logic.
 */
export function includedAssetTypes(
  assets: readonly CapexOpexAsset[] | null | undefined,
  included: readonly string[],
): string[] {
  const on = new Set(included)
  return servedAssetKeys(assets).filter((k) => on.has(k))
}

/**
 * The same CAPEX/OPEX block with the un-ticked assets dropped, ready for the EXISTING `capexOpexKpis`.
 * Returns the input unchanged when nothing is filtered out, so the identity of an untouched payload survives.
 */
export function filterCapexOpex(
  costs: CapexOpexData | null | undefined,
  included: readonly string[],
): CapexOpexData | null | undefined {
  if (!costs) return costs
  const on = new Set(included)
  const all = costs.assets ?? []
  const kept = all.filter((a) => on.has(a.asset ?? ''))
  if (kept.length === all.length) return costs
  return { ...costs, assets: kept }
}

/** Tick/un-tick one key, keeping the list in the original's order — handed straight back to the caller. */
export function toggleIncluded(included: readonly string[], key: string): string[] {
  const on = new Set(included)
  if (on.has(key)) on.delete(key)
  else on.add(key)
  return CAPEX_ASSET_KEYS.filter((k) => on.has(k))
}
