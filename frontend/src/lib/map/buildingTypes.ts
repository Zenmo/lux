// The building types the DEFAULT map layer tells apart: houses, generic companies and detailed companies,
// each in its own shade of teal. MapView paints the map with this table and builds the legend rows from it,
// so a legend swatch cannot promise a colour the map does not draw.

import type { LabelKey } from '../i18n/labels'
import { GC_TYPE_HOUSE, GC_TYPE_UTILITY } from '../filters'

/** A CSS custom-property name from lux/lux-tokens.css. Never a hex. */
export type LuxToken = `--lux-${string}`

/** In precedence order: a building holding connections of several types takes the last one present. */
export const BUILDING_TYPES = ['HOUSE', 'GENERIC_COMPANY', 'DETAILED_COMPANY'] as const

export type BuildingType = (typeof BUILDING_TYPES)[number]

/** The values live in lux/lux-tokens.css, one set per theme. */
export const BUILDING_TYPE_TOKENS: Readonly<Record<BuildingType, LuxToken>> = {
  HOUSE: '--lux-map-building-house',
  GENERIC_COMPANY: '--lux-map-building-generic-company',
  DETAILED_COMPANY: '--lux-map-building-detailed-company',
}

/** A building with neither a house nor a company connection in it. */
export const OTHER_BUILDING_TOKEN: LuxToken = '--lux-map-other'

export const BUILDING_TYPE_LABEL_KEYS: Readonly<Record<BuildingType, LabelKey>> = {
  HOUSE: 'map.legend.house',
  GENERIC_COMPANY: 'map.legend.genericCompany',
  DETAILED_COMPANY: 'map.legend.detailedCompany',
}

/** The two fields of a `/results.gridConnections[]` row that decide its type. */
export interface BuildingConnectionRow {
  readonly type?: string | null
  readonly detailed?: boolean | null
}

function connectionType(row: BuildingConnectionRow | undefined): BuildingType | null {
  if (row?.type === GC_TYPE_HOUSE) return 'HOUSE'
  if (row?.type !== GC_TYPE_UTILITY) return null
  return row?.detailed === true ? 'DETAILED_COMPANY' : 'GENERIC_COMPANY'
}

/**
 * A building's type, from the rows of the connections inside it. `detailed` is the owner's
 * `p_detailedCompany`: the company filled in the survey. Returns null when no row is a house or a company,
 * which is also the answer for a payload without `type`, such as the static snapshot.
 */
export function buildingTypeOf(rows: readonly (BuildingConnectionRow | undefined)[]): BuildingType | null {
  let highest = -1
  for (const row of rows) {
    const type = connectionType(row)
    if (type) highest = Math.max(highest, BUILDING_TYPES.indexOf(type))
  }
  return highest < 0 ? null : BUILDING_TYPES[highest]
}
