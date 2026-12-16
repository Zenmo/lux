/**
 * The CAPEX & maintenance configuration dialog's 15 asset tick-boxes, all ticked by default, in two columns.
 *
 * The engine only ever reports a subset of the 15 asset types for a given run. Rows the engine has no
 * entry for, or reports with a zero count, show disabled with a written reason instead of a number —
 * unticking a row never invents a number, it only narrows the sum over what the engine actually served.
 *
 * Captions are hardcoded rather than routed through the i18n table because they're the dialog's own
 * wording verbatim, which differs from the asset names used elsewhere in the app (e.g. "Zonnepanelen"
 * here vs "PV" in charts.ts).
 */
import type { CapexMaintenanceAsset, CapexMaintenanceAssetType } from "lux-shared"

/** One row of the dialog: the engine's asset key, the dialog's own caption, and which column it stands in. */
import type { LabelKey } from "./i18n/labels.js"

export interface CapexAssetRow {
    /** The name of the asset type, as the payload's `asset` field carries it. */
    key: CapexMaintenanceAssetType["name"]
    /** The string-table row with the check-box caption, verbatim from the original dialog. */
    labelKey: LabelKey
    /** 1 = left column (the first 8 of ASSET_ORDER), 2 = right column (the last 7). */
    column: 1 | 2
}

/** The 15 rows in the engine's asset order, matching the dialog's reading order. */
export const CAPEX_ASSET_ROWS: readonly CapexAssetRow[] = [
    {
        key: "STORAGE_ELECTRIC",
        labelKey: "capex.asset.storageElectric",
        column: 1,
    },
    { key: "PHOTOVOLTAIC", labelKey: "capex.asset.photovoltaic", column: 1 },
    { key: "HEAT_PUMP_AIR", labelKey: "capex.asset.heatPumpAir", column: 1 },
    { key: "HEAT_PUMP_GROUND", labelKey: "capex.asset.heatPumpGround", column: 1 },
    { key: "HEAT_PUMP_WATER", labelKey: "capex.asset.heatPumpWater", column: 1 },
    { key: "PHOTOTHERMAL", labelKey: "capex.asset.photothermal", column: 1 },
    { key: "WINDMILL", labelKey: "capex.asset.windmill", column: 1 },
    { key: "ELECTROLYSER", labelKey: "capex.asset.electrolyser", column: 1 },
    {
        key: "HYDROGEN_STORAGE",
        labelKey: "capex.asset.hydrogenStorage",
        column: 1,
    },
    { key: "STORAGE_HEAT", labelKey: "capex.asset.storageHeat", column: 1 },
    { key: "STORAGE_HEAT_ATES", labelKey: "capex.asset.storageHeatATES", column: 1 },
    { key: "STORAGE_GAS", labelKey: "capex.asset.storageGas", column: 1 },
    { key: "FUEL_CELL", labelKey: "capex.asset.fuelCell", column: 1 },
    {
        key: "DIESEL_GENERATOR",
        labelKey: "capex.asset.dieselGenerator",
        column: 1,
    },
    {
        key: "METHANE_GENERATOR",
        labelKey: "capex.asset.methaneGenerator",
        column: 1,
    },
    { key: "GAS_BURNER", labelKey: "capex.asset.gasBurner", column: 2 },
    { key: "HYDROGEN_BURNER", labelKey: "capex.asset.hydrogenBurner", column: 2 },
    { key: "IRON_POWDER_BURNER", labelKey: "capex.asset.ironPowderBurner", column: 2 },
    { key: "HEAT_DELIVERY_SET", labelKey: "capex.asset.heatDeliverySet", column: 2 },
    { key: "METHANE_CHP", labelKey: "capex.asset.methaneChp", column: 2 },
    { key: "AIR_CONDITIONER", labelKey: "capex.asset.airConditioner", column: 2 },
    {
        key: "ELECTRIC_VEHICLE",
        labelKey: "capex.asset.electricVehicle",
        column: 2,
    },
    { key: "ELECTRIC_VAN", labelKey: "capex.asset.electricVan", column: 2 },
    { key: "ELECTRIC_TRUCK", labelKey: "capex.asset.electricTruck", column: 2 },
    { key: "HYDROGEN_VEHICLE", labelKey: "capex.asset.hydrogenVehicle", column: 2 },
    { key: "HYDROGEN_VAN", labelKey: "capex.asset.hydrogenVan", column: 2 },
    { key: "HYDROGEN_TRUCK", labelKey: "capex.asset.hydrogenTruck", column: 2 },
    { key: "PETROLEUM_FUEL_VEHICLE", labelKey: "capex.asset.petroleumFuelVehicle", column: 2 },
    { key: "PETROLEUM_FUEL_VAN", labelKey: "capex.asset.petroleumFuelVan", column: 2 },
    { key: "PETROLEUM_FUEL_TRUCK", labelKey: "capex.asset.petroleumFuelTruck", column: 2 },
]

/** The 15 keys in canonical order — the sort key for anything that must match the dialog's order. */
export const CAPEX_ASSET_KEYS: readonly string[] = CAPEX_ASSET_ROWS.map(
    (row) => row.key,
)

/** Default state: all 15 ticked. A fresh array per call, so each mounted screen keeps its own selection. */
export function defaultIncludedAssets(): string[] {
    return [...CAPEX_ASSET_KEYS]
}

/**
 * What a row can be. Only the first two are clickable; the last two carry a written reason instead of a
 * number, because the engine sent nothing for them in this run.
 *  - `included` — the engine serves it in this run and the box is ticked: it counts in the total.
 *  - `excluded` — the engine serves it, the box is un-ticked: left out of the total.
 *  - `zero`     — the engine sent the type but with count 0, so its CAPEX & maintenance are 0: nothing to leave out.
 *  - `absent`   — the engine sent no entry for this type in this run: no numbers exist to include.
 */
export type CapexRowState = "included" | "excluded" | "zero" | "absent"

export interface CapexRowModel extends CapexAssetRow {
    state: CapexRowState
    /** true for `zero` and `absent`: the box cannot be ticked because there is nothing behind it. */
    disabled: boolean
    /** How many of this asset the engine counted in this run; null when it sent no entry at all. */
    count: number | null
}

/**
 * Build the 15 rows for the dialog from the payload's asset list plus the current tick state. Pure: no
 * fetching, no engine call — it reads exactly what `GET /results` (or `GET /scope`) already put in the payload.
 */
export function capexRowModel(
    assets: readonly CapexMaintenanceAsset[] | null | undefined,
    included: readonly string[],
): CapexRowModel[] {
    const byKey = new Map<string, CapexMaintenanceAsset>()
    for (const asset of assets ?? []) {
        byKey.set(asset.asset.name, asset)
    }
    const includedSet = new Set(included)
    return CAPEX_ASSET_ROWS.map((row) => {
        const served = byKey.get(row.key)
        if (!served) {
            return {
                ...row,
                state: "absent" as const,
                disabled: true,
                count: null,
            }
        }
        const count = served.count ?? 0
        if (count <= 0) {
            return {
                ...row,
                state: "zero" as const,
                disabled: true,
                count,
            }
        }
        const state: CapexRowState = includedSet.has(row.key)
            ? "included"
            : "excluded"
        return { ...row, state, disabled: false, count }
    })
}

/** The keys the engine really serves in this run (entry present AND count > 0), in the original's order. */
export function servedAssetKeys(
    assets: readonly CapexMaintenanceAsset[] | null | undefined,
): string[] {
    return capexRowModel(assets, [])
        .filter((row) => !row.disabled)
        .map((row) => row.key)
}

/**
 * served ∩ ticked, in canonical order — feeds the chart-type picker. Unticking an asset removes its
 * button; the panel's existing fallback-to-total logic handles a pick that no longer exists.
 */
export function includedAssetTypes(
    assets: readonly CapexMaintenanceAsset[] | null | undefined,
    included: readonly string[],
): string[] {
    const includedSet = new Set(included)
    return servedAssetKeys(assets).filter((key) => includedSet.has(key))
}

/** Tick/un-tick one key, keeping the list in the original's order — handed straight back to the caller. */
export function toggleIncluded(
    included: readonly string[],
    key: string,
): string[] {
    const includedSet = new Set(included)
    if (includedSet.has(key)) {
        includedSet.delete(key)
    } else {
        includedSet.add(key)
    }
    return CAPEX_ASSET_KEYS.filter((key) => includedSet.has(key))
}
