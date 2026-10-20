// The building types the DEFAULT map layer tells apart: houses, generic companies, detailed companies, and
// buildings that hold both houses and companies. The server says which type a building is (`/asset-data`).
// MapView paints the map with this table and builds the legend rows from it, so a legend swatch cannot
// promise a colour the map does not draw.

import type { BuildingType as ServedBuildingType } from "lux-shared"
import type { LabelKey } from "../i18n/labels"

/** A CSS custom-property name from lux/lux-tokens.css. Never a hex. */
export type LuxToken = `--lux-${string}`

export type BuildingType = ServedBuildingType["name"]

/** In legend order. */
export const BUILDING_TYPES: readonly BuildingType[] = [
    "DETAILED_COMPANY",
    "GENERIC_COMPANY",
    "MIXED",
    "HOUSE",
]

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
