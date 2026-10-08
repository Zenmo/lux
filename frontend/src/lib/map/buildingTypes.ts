// The building types the DEFAULT map layer tells apart: houses, generic companies, detailed companies, and
// buildings that hold both houses and companies. MapView paints the map with this table and builds the legend
// rows from it, so a legend swatch cannot promise a colour the map does not draw.

import type { LabelKey } from "../i18n/labels"
import { GC_TYPE_HOUSE, GC_TYPE_UTILITY } from "../filters"

/** A CSS custom-property name from lux/lux-tokens.css. Never a hex. */
export type LuxToken = `--lux-${string}`

/** In legend order. */
export const BUILDING_TYPES = [
    "DETAILED_COMPANY",
    "GENERIC_COMPANY",
    "MIXED",
    "HOUSE",
] as const

export type BuildingType = (typeof BUILDING_TYPES)[number]

/** The values live in lux/lux-tokens.css, one set per theme. */
export const BUILDING_TYPE_TOKENS: Readonly<Record<BuildingType, LuxToken>> = {
    DETAILED_COMPANY: "--lux-map-building-detailed-company",
    GENERIC_COMPANY: "--lux-map-building-generic-company",
    MIXED: "--lux-map-building-mixed",
    HOUSE: "--lux-map-building-house",
}

/** A building with neither a house nor a company connection in it. */
export const OTHER_BUILDING_TOKEN: LuxToken = "--lux-map-other"

/** The outline of every building, whatever its type. */
export const BUILDING_LINE_TOKEN: LuxToken = "--lux-map-building-line"

export const BUILDING_TYPE_LABEL_KEYS: Readonly<
    Record<BuildingType, LabelKey>
> = {
    DETAILED_COMPANY: "map.legend.detailedCompany",
    GENERIC_COMPANY: "map.legend.genericCompany",
    MIXED: "map.legend.mixedBuilding",
    HOUSE: "map.legend.house",
}

/** The two fields of a `/results.gridConnections[]` row that decide its type. */
export interface BuildingConnectionRow {
    readonly type?: string | null
    readonly detailed?: boolean | null
}

type ConnectionType = "HOUSE" | "GENERIC_COMPANY" | "DETAILED_COMPANY"

function connectionType(
    row: BuildingConnectionRow | undefined,
): ConnectionType | null {
    if (row?.type === GC_TYPE_HOUSE) {
        return "HOUSE"
    }
    if (row?.type !== GC_TYPE_UTILITY) {
        return null
    }
    return row?.detailed === true ? "DETAILED_COMPANY" : "GENERIC_COMPANY"
}

/**
 * A building's type, from the rows of the connections inside it. `detailed` is the owner's
 * `p_detailedCompany`: the company filled in the survey. A building with at least one house and at least one
 * company of either kind is MIXED; one with companies only is a detailed company as soon as one of them is.
 * Returns null when no row is a house or a company, which is also the answer for a payload without `type`.
 */
export function buildingTypeOf(
    rows: readonly (BuildingConnectionRow | undefined)[],
): BuildingType | null {
    let hasHouse = false
    let company: "GENERIC_COMPANY" | "DETAILED_COMPANY" | null = null
    for (const row of rows) {
        const type = connectionType(row)
        if (type === "HOUSE") {
            hasHouse = true
        } else if (
            type === "DETAILED_COMPANY"
            || (type === "GENERIC_COMPANY" && company === null)
        ) {
            company = type
        }
    }
    if (hasHouse && company) {
        return "MIXED"
    }
    return company ?? (hasHouse ? "HOUSE" : null)
}
