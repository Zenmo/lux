// The remake's map-overlay control, as DATA: `OL_MapOverlayTypes` (8 values) + the bucket definitions each
// overlay paints with.
//
// Source: REMAKE_SPEC - Zero_Interface shell.md §3 ("Map area + overlay controls"). In the AnyLogic remake the
// old overlay radio button was replaced by a strip of exactly 8 button slots
// (`rect/txt/image_mapOverlayButton0..7`) plus one `Lagen` collapse toggle. Which overlay lands in which slot
// is NOT hardcoded: `f_initializeMapOverlayButtons` takes `settings.activeMapOverlayTypes()` in settings order
// (force-inserting DEFAULT at index 0), and only falls back to a fixed list when the project supplies none.
// `loadedOverlays()` below is that function; the strip component just renders what it returns (issue #5).
//
// BLOCKED-HONEST RULE. An overlay is only "served" when the engine's JSON actually carries the numbers it needs.
// Three of the eight do not, and they are shown DISABLED with the reason on the button instead of being hidden
// or filled with plausible-looking numbers:
//   • ENERGY_LABEL  — the engine HAS the field (`GridConnection.p_energyLabel`, enum OL_GridConnectionEnergyLabel
//     A..G/NONE/UNKNOWN) but `/results` does not serialize it. Backend change, not a frontend one.
//   • PARKING_TYPE  — likewise: the loader knows `p_eigenOprit` (own driveway) per house; nothing exposes it.
//   • CUSTOM        — a project override hook by design; its button text in the source is literally
//     `OVERSCHRIJF DIT VELD`. There is no default data and there is not supposed to be.
// That is a deliberate deviation from the original, which simply omits unloaded overlays from the strip:
// showing all 8 with a reason makes the gap auditable on screen. Flip `served` when the data lands.
//
// COLORBLIND RULE (the lead developer is colorblind, DESIGN.md): no overlay may carry meaning by color alone.
// Every bucket therefore also gets a RANK (drawn on the building at high zoom), an OUTLINE WIDTH that grows
// with the rank, and a legend row that spells out the numeric range. Sequential overlays use viridis (
// perceptually uniform and CVD-safe); the categorical overlay uses the Okabe-Ito qualitative palette.

import type { LabelKey } from './i18n/labels'

/** `OL_MapOverlayTypes` — the enum, in the remake's literal order (REMAKE_DELTA - interface.md §1). */
export const MAP_OVERLAY_TYPES = [
  'DEFAULT',
  'ELECTRICITY_CONSUMPTION',
  'PV_PRODUCTION',
  'GRID_NEIGHBOURS',
  'CONGESTION',
  'ENERGY_LABEL',
  'PARKING_TYPE',
  'CUSTOM',
] as const

export type MapOverlay = (typeof MAP_OVERLAY_TYPES)[number]

/** The strip has exactly this many physical slots, in every project. Hard rule from the remake (§0). */
export const MAP_OVERLAY_SLOTS = 8

/** `project_data.project_type()` — the two demo projects lux2 ships. */
export type ProjectType = 'BUSINESSPARK' | 'RESIDENTIAL'

/** Which project each dataset id is. Registry, so a third dataset is one row, not an if. */
export const DATASET_PROJECT_TYPE: Readonly<Record<string, ProjectType>> = {
  businesspark: 'BUSINESSPARK',
  woonwijk: 'RESIDENTIAL',
}

export function projectTypeOf(dataset: string): ProjectType {
  return DATASET_PROJECT_TYPE[dataset] ?? 'BUSINESSPARK'
}

export interface OverlayDef {
  readonly id: MapOverlay
  /** Button text — always from the string table (remake: `map_mapOverlayTypeToName`). */
  readonly labelKey: LabelKey
  /** `map_mapOverlayToImageIndex` — the index into the shared 8-image icon stack (§3.3). */
  readonly imageIndex: number
  /** Which icon this frontend draws for the slot (inline SVG key, not the AnyLogic PNG). */
  readonly icon: 'default' | 'consumption' | 'pv' | 'neighbours' | 'congestion' | 'label' | 'parking' | 'custom'
  /** Does the engine already serialize the numbers this overlay paints with? */
  readonly served: boolean
  /** Needs a completed year run (`v_rapidRunData != null && b_resultsUpToDate`, §3.4). */
  readonly requiresResults: boolean
  /** In which project types the FALLBACK add-order includes it (§3.2 step 2). */
  readonly inFallbackFor: readonly ProjectType[]
  /** Where the numbers come from — or, for an unserved overlay, what is missing. */
  readonly sourceNoteKey: LabelKey
}

/**
 * The overlay registry — one row per enum value, in enum order. Slot ORDER is decided by
 * `loadedOverlays()`; this list is the catalogue, not the strip.
 */
export const OVERLAY_REGISTRY: readonly OverlayDef[] = [
  { id: 'DEFAULT', labelKey: 'map.overlay.default', imageIndex: 0, icon: 'default', served: true,
    requiresResults: false, inFallbackFor: ['BUSINESSPARK', 'RESIDENTIAL'], sourceNoteKey: 'map.overlay.default.note' },
  { id: 'ELECTRICITY_CONSUMPTION', labelKey: 'map.overlay.electricityConsumption', imageIndex: 1, icon: 'consumption',
    served: true, requiresResults: true, inFallbackFor: ['BUSINESSPARK', 'RESIDENTIAL'],
    sourceNoteKey: 'map.overlay.electricityConsumption.note' },
  { id: 'PV_PRODUCTION', labelKey: 'map.overlay.pvProduction', imageIndex: 2, icon: 'pv', served: true,
    requiresResults: true, inFallbackFor: ['BUSINESSPARK', 'RESIDENTIAL'], sourceNoteKey: 'map.overlay.pvProduction.note' },
  { id: 'GRID_NEIGHBOURS', labelKey: 'map.overlay.gridNeighbours', imageIndex: 6, icon: 'neighbours', served: true,
    requiresResults: false, inFallbackFor: ['BUSINESSPARK', 'RESIDENTIAL'], sourceNoteKey: 'map.overlay.gridNeighbours.note' },
  { id: 'CONGESTION', labelKey: 'map.overlay.congestion', imageIndex: 3, icon: 'congestion', served: true,
    requiresResults: true, inFallbackFor: ['BUSINESSPARK', 'RESIDENTIAL'], sourceNoteKey: 'map.overlay.congestion.note' },
  // G5-F2: LIVE. `/results.gridConnections[].energyLabel` is GridConnection.p_energyLabel, the field the loader
  // fills from the project database - the same field the AnyLogic overlay reads. Nothing is derived or guessed.
  { id: 'ENERGY_LABEL', labelKey: 'map.overlay.energyLabel', imageIndex: 5, icon: 'label', served: true,
    requiresResults: false, inFallbackFor: ['RESIDENTIAL'], sourceNoteKey: 'map.overlay.energyLabel.note2' },
  // G5-F2: LIVE. `/results.gridConnections[].eigenOprit` is GCHouse.p_eigenOprit - the same boolean the
  // private-parking EV slider has been load-bearing on since G3.
  { id: 'PARKING_TYPE', labelKey: 'map.overlay.parkingType', imageIndex: 4, icon: 'parking', served: true,
    requiresResults: false, inFallbackFor: ['RESIDENTIAL'], sourceNoteKey: 'map.overlay.parkingType.note2' },
  // G5-F2: LIVE as an EXAMPLE FILL, and badged as such (lib/demoData.ts, the single row of the register).
  // CUSTOM is an override hook by design - its button text in the source is literally "OVERSCHRIJF DIT VELD"
  // and it ships with no data. It is painted here from the building year the project's own geojson carries:
  // real data, our choice of field, so it carries the DEMO DATA badge until a project supplies its own layer.
  { id: 'CUSTOM', labelKey: 'map.overlay.custom', imageIndex: 7, icon: 'custom', served: true,
    requiresResults: false, inFallbackFor: [], sourceNoteKey: 'map.overlay.custom.note2' },
] as const

const byId: ReadonlyMap<MapOverlay, OverlayDef> = new Map(OVERLAY_REGISTRY.map((o) => [o.id, o]))

export function overlayDef(id: MapOverlay): OverlayDef {
  const def = byId.get(id)
  if (!def) throw new Error(`unknown OL_MapOverlayTypes value: ${id}`)
  return def
}

/**
 * `f_initializeMapOverlayButtons` (§3.2), verbatim rules:
 *  1. a project settings list wins, IN ITS OWN ORDER, with DEFAULT force-inserted at index 0 if absent;
 *  2. otherwise the fallback add-order DEFAULT, ELECTRICITY_CONSUMPTION, PV_PRODUCTION, GRID_NEIGHBOURS,
 *     CONGESTION (+ PARKING_TYPE only for RESIDENTIAL projects);
 *  3. never more than the 8 physical slots.
 *
 * Deviation, stated: the original then hides every slot it did not fill. Here the unfilled enum values are
 * returned too, flagged `enabled: false` with their reason, so the strip can show them greyed out
 * (blocked-honest). `enabled` is the CustomButton `setEnabled` of §1.2.
 */
export interface OverlaySlot {
  readonly def: OverlayDef
  /** true = in the project's loaded list AND its data is served */
  readonly enabled: boolean
  /** true = part of the loaded list (the original would have shown it) */
  readonly loaded: boolean
}

export function loadedOverlays(
  projectType: ProjectType,
  activeMapOverlayTypes: readonly MapOverlay[] | null = null,
): readonly OverlaySlot[] {
  let ordered: MapOverlay[]
  if (activeMapOverlayTypes && activeMapOverlayTypes.length > 0) {
    ordered = activeMapOverlayTypes.filter((id) => byId.has(id))
    if (!ordered.includes('DEFAULT')) ordered.unshift('DEFAULT')
  } else {
    ordered = OVERLAY_REGISTRY.filter((o) => o.inFallbackFor.includes(projectType)).map((o) => o.id)
    if (!ordered.includes('DEFAULT')) ordered.unshift('DEFAULT')
  }
  if (ordered.length > MAP_OVERLAY_SLOTS) ordered = ordered.slice(0, MAP_OVERLAY_SLOTS)

  const inList = new Set(ordered)
  const slots: OverlaySlot[] = ordered.map((id) => {
    const def = overlayDef(id)
    return { def, enabled: def.served, loaded: true }
  })
  // The rest of the enum: shown, with the reason (this frontend's honesty deviation). G5-F2 fix: `enabled`
  // follows `served`, exactly as it does for the loaded slots above. It used to be hardcoded false, which meant
  // an overlay outside this project's fallback list stayed greyed out even after its data landed — the reason
  // ENERGY_LABEL and CUSTOM still read "the backend does not serve this" on a build where it does.
  // `loaded: false` still records that the ORIGINAL would not have shown this slot for this project type.
  for (const def of OVERLAY_REGISTRY) {
    if (inList.has(def.id)) continue
    if (slots.length >= MAP_OVERLAY_SLOTS) break
    slots.push({ def, enabled: def.served, loaded: false })
  }
  return slots
}

// ── Buckets ────────────────────────────────────────────────────────────────────────────────────────────────
// `rank` doubles as the label drawn on the building (1..n) and drives `lineWidth`; `color` never carries the
// meaning on its own.

export interface OverlayBucket {
  /** 1-based; drawn on the building at high zoom and shown in the legend. */
  readonly rank: number
  /** inclusive lower bound, in the overlay's own unit */
  readonly min: number
  /** exclusive upper bound; null = open-ended */
  readonly max: number | null
  readonly color: string
  /** outline width in px — the non-color cue that grows with the rank */
  readonly lineWidth: number
  /** legend text; spells the range out in numbers */
  readonly label: string
}

/** viridis, 5 classes — perceptually uniform, CVD-safe, monotone in lightness. */
const VIRIDIS_5 = ['#fde725', '#7ad151', '#22a884', '#2a788e', '#414487'] as const
/** viridis, 3 classes. */
const VIRIDIS_3 = ['#fde725', '#22a884', '#414487'] as const
/** the congestion ramp already used by the knelpunt layer in this app — kept identical for consistency. */
const CONGESTION_COLORS = ['#22c55e', '#eab308', '#f59e0b', '#dc2626'] as const
/** Okabe-Ito qualitative palette (8), for the categorical grid-loop overlay. */
export const OKABE_ITO = ['#E69F00', '#56B4E9', '#009E73', '#F0E442', '#0072B2', '#D55E00', '#CC79A7', '#999999'] as const

/** Colour used for "no value for this building" in every overlay — never a bucket, always its own legend row. */
export const OVERLAY_UNKNOWN_COLOR = '#6b7280'

const widthFor = (rank: number): number => 0.6 + rank * 0.55

function ramp(bounds: readonly number[], colors: readonly string[], unit: string, decimals = 0): OverlayBucket[] {
  // bounds = the n-1 cut points; produces n buckets.
  const fmt = (n: number) => n.toLocaleString('nl-NL', { minimumFractionDigits: decimals, maximumFractionDigits: decimals })
  const out: OverlayBucket[] = []
  for (let i = 0; i < colors.length; i++) {
    const min = i === 0 ? 0 : bounds[i - 1]
    const max = i < bounds.length ? bounds[i] : null
    const label = max == null ? `≥ ${fmt(min)} ${unit}` : i === 0 ? `< ${fmt(max)} ${unit}` : `${fmt(min)}–${fmt(max)} ${unit}`
    out.push({ rank: i + 1, min, max, color: colors[i], lineWidth: widthFor(i + 1), label })
  }
  return out
}

/**
 * `f_setMapOverlay` per overlay (§3.4). Thresholds are the source's own:
 *  • ELECTRICITY_CONSUMPTION — RESIDENTIAL buckets the household profile at 0/1500/2500/4000/6000 kWh,
 *    other project types bucket the yearly total at 10/50/150/500 MWh.
 *  • PV_PRODUCTION — 3 buckets: none / below medium / at-or-above medium, medium = 100 kWp (5 kWp RESIDENTIAL).
 *    DEVIATION, stated on the legend: `/results` serves produced_MWh per connection, not installed kWp, so the
 *    kWp threshold is converted with the Dutch rule of thumb 0.9 MWh per kWp per year → 90 MWh (4.5 MWh
 *    residential). Swap this for the real kWp the moment the catalog exposes it.
 *  • CONGESTION — the parent grid node's peak/capacity, same four thresholds (60/80/100 %) as this app's
 *    existing knelpunt layer.
 */
export function bucketsFor(overlay: MapOverlay, projectType: ProjectType): readonly OverlayBucket[] {
  switch (overlay) {
    case 'ELECTRICITY_CONSUMPTION':
      return projectType === 'RESIDENTIAL'
        ? ramp([1500, 2500, 4000, 6000], VIRIDIS_5, 'kWh')
        : ramp([10, 50, 150, 500], VIRIDIS_5, 'MWh')
    case 'PV_PRODUCTION': {
      const medium = projectType === 'RESIDENTIAL' ? 4.5 : 90
      return [
        { rank: 1, min: 0, max: 0.0005, color: VIRIDIS_3[0], lineWidth: widthFor(1), label: 'geen opwek' },
        { rank: 2, min: 0.0005, max: medium, color: VIRIDIS_3[1], lineWidth: widthFor(2), label: `< ${medium} MWh` },
        { rank: 3, min: medium, max: null, color: VIRIDIS_3[2], lineWidth: widthFor(3), label: `≥ ${medium} MWh` },
      ]
    }
    case 'CONGESTION':
      return [
        { rank: 1, min: 0, max: 0.6, color: CONGESTION_COLORS[0], lineWidth: widthFor(1), label: '< 60 %' },
        { rank: 2, min: 0.6, max: 0.8, color: CONGESTION_COLORS[1], lineWidth: widthFor(2), label: '60–80 %' },
        { rank: 3, min: 0.8, max: 1.0, color: CONGESTION_COLORS[2], lineWidth: widthFor(3), label: '80–100 %' },
        { rank: 4, min: 1.0, max: null, color: CONGESTION_COLORS[3], lineWidth: widthFor(4), label: '≥ 100 %' },
      ]
    // ── G5-F2 ────────────────────────────────────────────────────────────────────────────────────────────
    // Three CATEGORICAL overlays. The bucket record is numeric, so a category is expressed as the half-open
    // interval [i, i+1) and the paint layer converts a value to its ordinal with `ordinalOf` below. That keeps
    // ONE bucket type, one legend renderer and one colourblind rule for every overlay.
    case 'ENERGY_LABEL':
      // The source's own classes, in their own order: A is best. A ninth class is deliberately absent -
      // NONE/UNKNOWN is not a bucket, it is painted as "onbekend" like any missing value (bucketOf returns
      // null), so an unlabelled building can never be mistaken for a labelled one.
      return ENERGY_LABEL_ORDER.map((label, i) => ({
        rank: i + 1, min: i, max: i + 1, color: VIRIDIS_7[i], lineWidth: widthFor(i + 1), label,
      }))
    case 'PARKING_TYPE':
      // GCHouse.p_eigenOprit: own driveway / public parking / not a house (or unknown). Three classes, from
      // the Okabe-Ito palette because they are unordered.
      return [
        { rank: 1, min: 0, max: 1, color: OKABE_ITO[2], lineWidth: widthFor(1), label: 'eigen oprit' },
        { rank: 2, min: 1, max: 2, color: OKABE_ITO[4], lineWidth: widthFor(2), label: 'openbaar parkeren' },
        { rank: 3, min: 2, max: 3, color: OKABE_ITO[7], lineWidth: widthFor(3), label: 'geen woning / onbekend' },
      ]
    case 'CUSTOM':
      // The example fill: building year, five classes on the Dutch construction eras. Badged (see demoData.ts).
      return [
        { rank: 1, min: 0, max: 1, color: VIRIDIS_5[4], lineWidth: widthFor(1), label: 'voor 1945' },
        { rank: 2, min: 1, max: 2, color: VIRIDIS_5[3], lineWidth: widthFor(2), label: '1945-1975' },
        { rank: 3, min: 2, max: 3, color: VIRIDIS_5[2], lineWidth: widthFor(3), label: '1975-1992' },
        { rank: 4, min: 3, max: 4, color: VIRIDIS_5[1], lineWidth: widthFor(4), label: '1992-2005' },
        { rank: 5, min: 4, max: 5, color: VIRIDIS_5[0], lineWidth: widthFor(5), label: 'vanaf 2005' },
      ]
    default:
      return []
  }
}

/** `OL_GridConnectionEnergyLabel` A..G - the paintable classes, in the enum's own order. */
export const ENERGY_LABEL_ORDER = ['A', 'B', 'C', 'D', 'E', 'F', 'G'] as const

/** viridis, 7 classes - perceptually uniform and CVD-safe, and monotone in lightness so A..G reads as a ramp. */
const VIRIDIS_7 = ['#fde725', '#addc30', '#5ec962', '#28ae80', '#21918c', '#31688e', '#443983'] as const

/** Which construction era a building year falls in - the CUSTOM example fill's five classes. */
const BUILD_YEAR_CUTS = [1945, 1975, 1992, 2005] as const

/**
 * G5-F2 - value to ordinal, per categorical overlay. Returns null for "no value for this object", which
 * `bucketOf` then paints as "onbekend" rather than as class 1. One place decides what unknown means.
 */
export function ordinalOf(overlay: MapOverlay, value: unknown): number | null {
  switch (overlay) {
    case 'ENERGY_LABEL': {
      const i = ENERGY_LABEL_ORDER.indexOf(String(value ?? '') as (typeof ENERGY_LABEL_ORDER)[number])
      return i < 0 ? null : i        // NONE / UNKNOWN / missing -> onbekend, never a class
    }
    case 'PARKING_TYPE':
      if (value === true) return 0
      if (value === false) return 1
      return 2                        // not a house, or the field is absent: its own visible class
    case 'CUSTOM': {
      const y = typeof value === 'number' ? value : Number(value)
      if (!Number.isFinite(y) || y <= 0) return null
      let i = 0
      while (i < BUILD_YEAR_CUTS.length && y >= BUILD_YEAR_CUTS[i]) i++
      return i
    }
    default:
      return null
  }
}

/** Is this overlay painted from categories rather than from a measured quantity? */
export function isCategorical(overlay: MapOverlay): boolean {
  return overlay === 'ENERGY_LABEL' || overlay === 'PARKING_TYPE' || overlay === 'CUSTOM'
}

/** Which bucket a value falls in — returns null when there is no value (painted as "onbekend", never bucket 1). */
export function bucketOf(value: number | null | undefined, buckets: readonly OverlayBucket[]): OverlayBucket | null {
  if (value == null || !Number.isFinite(value)) return null
  for (const b of buckets) {
    if (value >= b.min && (b.max == null || value < b.max)) return b
  }
  return null
}

/** Categorical colour for grid loop k (GRID_NEIGHBOURS) — cycles the CVD-safe palette; rank = k+1 as the label. */
export function loopColor(index: number): string {
  return OKABE_ITO[index % OKABE_ITO.length]
}

/** Honest counter for the session report: how many of the 8 enum values this frontend actually paints. */
export function servedOverlayCount(): { total: number; served: number } {
  return { total: OVERLAY_REGISTRY.length, served: OVERLAY_REGISTRY.filter((o) => o.served).length }
}
