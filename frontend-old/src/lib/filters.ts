// The remake's GC FILTER / group-select machine, as DATA: `OL_FilterOptionsGC` + `f_applyFilter`'s stacking
// semantics, expressed over the facts this frontend actually has per grid connection.
//
// Source: REMAKE_SPEC - Zero_Interface shell.md §6 ("GC filter / group select flow") and §7 (FILTER mode), read
// back against the AnyLogic bodies themselves in
// `zero_Interface-Loader-main\_alp\Agents\Zero_Interface\Code\Functions.java`:
//   f_setFilterComboBoxOptions (r.3634)  — WHICH options exist, and in which ADD-ORDER
//   f_setFilter (r.1095)                 — toggle on/off; picking a non-manual filter first clears manual
//   f_applyFilter (r.955)                — stacking: intersect with the running selection, else all active GCs
//   f_removeFilter (r.1222)              — drop one, then re-apply the remainder FROM SCRATCH
//   f_filterCompanies/Houses/Detailed/Estimated/HasPV/HasTransport/HasEV/GridLoops/ManualSelection (r.1180+)
//   f_selectManualFilteredGC (r.1435)    — the map-click toggle, selected/deselected as two sets
// The enum DEFINITION is not in the `_alp` export (same as OL_UIMode — it is results-repo-owned), so this file
// does not invent values: it carries exactly the **10 values attested in the source** plus 3 rows of this
// frontend's own, marked `origin: 'lux2'` and never presented as remake behaviour.
//
// BLOCKED-HONEST RULE, as in overlays.ts. A filter is only `dataSource: 'engine'` when the engine's JSON carries
// the field the AnyLogic predicate reads. Since G3-U6 `/results.gridConnections[]` carries `type` (the GC class
// name — GCHouse / GCUtility / GridConnection) and `isSliderGC`, and since G3-U5 `/geo` carries the engine's own
// building outlines with their `gridConnectionIds`. What it still does NOT carry: the owner record
// (`p_owner.p_detailedCompany`), the asset lists (`c_vehicleAssets` / `c_electricVehicles`) and the REGION GIS
// objects. So:
//   • 'engine'  — the predicate runs on the field the AnyLogic predicate itself reads.
//   • 'derived' — a stated PROXY stands in for one half of the original test; the substitution is on screen,
//                 not hidden in a comment.
//   • 'blocked' — no proxy exists that would not be a guess; the row is shown DISABLED with its reason.
// Flip a row to 'engine' the moment the field lands — nothing else in this file has to change.

import type { LabelKey } from './i18n/labels'

/** `OL_FilterOptionsGC` — the 10 values attested in `Zero_Interface/Code/Functions.java`, plus 3 lux2 rows. */
export const FILTER_IDS = [
  // --- attested in the AnyLogic source ---
  'HOUSES',
  'COMPANIES',
  'DETAILED',
  'SELECTED_NEIGHBORHOOD',
  'GRIDTOPOLOGY_SELECTEDLOOP',
  'HAS_PV',
  'HAS_TRANSPORT',
  'HAS_EV',
  'NONDETAILED',
  'MANUAL_SELECTION',
  // --- this frontend's own, driven by the data /results actually serves per connection ---
  'GC_TYPE',
  'CONSUMPTION_ABOVE',
  'PEAK_ABOVE',
  'NET_EXPORTER',
] as const

export type FilterId = (typeof FILTER_IDS)[number]

/** Where a row's predicate gets its truth. See the blocked-honest rule above. */
export type FilterDataSource = 'engine' | 'derived' | 'blocked'

export interface ThresholdSpec {
  /** which per-connection scalar the threshold compares against */
  readonly field: 'consumed_MWh' | 'peakDelivery_kW'
  readonly unit: string
  readonly initial: number
  readonly step: number
  readonly min: number
}

export interface FilterDef {
  readonly id: FilterId
  /** menu text — always through the string table (remake: `map_filterOptionUINames`, verbatim Dutch) */
  readonly labelKey: LabelKey
  /** `remake` = attested in the AnyLogic source; `lux2` = this frontend added it */
  readonly origin: 'remake' | 'lux2'
  readonly dataSource: FilterDataSource
  /**
   * Interactive filters are driven by a MAP PICKER and may legally return zero connections — the original then
   * shows a forced-click prompt instead of the "filter gives no results" error (f_applyFilter, r.1003-1043).
   */
  readonly interactive: boolean
  /** the forced-click prompt of an interactive filter with an empty picker set (verbatim) */
  readonly promptKey: LabelKey | null
  /** one line: what the predicate reads, or exactly which field is missing */
  readonly noteKey: LabelKey
  /** rows the user tunes with a number (lux2 only) */
  readonly threshold: ThresholdSpec | null
}

/**
 * The registry — one row per value, in `f_setFilterComboBoxOptions` ADD-ORDER for the ten attested values
 * (HOUSES → COMPANIES → DETAILED → SELECTED_NEIGHBORHOOD → GRIDTOPOLOGY_SELECTEDLOOP → HAS_PV → HAS_TRANSPORT
 * → HAS_EV → NONDETAILED), then MANUAL_SELECTION (never in the dropdown — it is the `Handmatige selectie`
 * button), then the lux2 rows. Menu ORDER is decided by `filterMenu()`; this list is the catalogue.
 */
export const FILTER_REGISTRY: readonly FilterDef[] = [
  { id: 'HOUSES', labelKey: 'filter.option.houses', origin: 'remake', dataSource: 'engine', interactive: false,
    promptKey: null, noteKey: 'filter.option.houses.note', threshold: null },
  { id: 'COMPANIES', labelKey: 'filter.option.companies', origin: 'remake', dataSource: 'engine', interactive: false,
    promptKey: null, noteKey: 'filter.option.companies.note', threshold: null },
  // G5-F3: LIVE. `/results.gridConnections[].detailed` is p_owner.p_detailedCompany - the exact boolean
  // f_filterDetailed / f_filterEstimated test.
  { id: 'DETAILED', labelKey: 'filter.option.detailed', origin: 'remake', dataSource: 'engine', interactive: false,
    promptKey: null, noteKey: 'filter.option.detailed.note2', threshold: null },
  // G5-F3: LIVE, with a stated substitution. The membership test is the project's own neighbourhood polygon
  // (/geo.regions[]) and the connection's own coordinate, because the headless loader does not build the
  // REGION GIS objects AnyLogic's own containment test would have used. Same boundary, stated method.
  { id: 'SELECTED_NEIGHBORHOOD', labelKey: 'filter.option.neighbourhood', origin: 'remake', dataSource: 'derived',
    interactive: true, promptKey: 'filter.prompt.neighbourhood', noteKey: 'filter.option.neighbourhood.note2', threshold: null },
  { id: 'GRIDTOPOLOGY_SELECTEDLOOP', labelKey: 'filter.option.gridLoop', origin: 'remake', dataSource: 'engine',
    interactive: true, promptKey: 'filter.prompt.loop', noteKey: 'filter.option.gridLoop.note', threshold: null },
  { id: 'HAS_PV', labelKey: 'filter.option.hasPv', origin: 'remake', dataSource: 'derived', interactive: false,
    promptKey: null, noteKey: 'filter.option.hasPv.note', threshold: null },
  // G5-F3: LIVE. vehicleCount = c_vehicleAssets.size(), the collection f_filterHasTransport reads.
  { id: 'HAS_TRANSPORT', labelKey: 'filter.option.hasTransport', origin: 'remake', dataSource: 'engine',
    interactive: false, promptKey: null, noteKey: 'filter.option.hasTransport.note2', threshold: null },
  // G5-F3: LIVE. evCount = c_electricVehicles.size(). Upstream counts only J_EAEV instances here, so an EV that
  // is baked into a quarter-hourly profile is not in it - a property of the source, kept and declared, not a
  // gap in this wiring.
  { id: 'HAS_EV', labelKey: 'filter.option.hasEv', origin: 'remake', dataSource: 'engine', interactive: false,
    promptKey: null, noteKey: 'filter.option.hasEv.note2', threshold: null },
  // G5-F3: LIVE - the complement of DETAILED, on the same field.
  { id: 'NONDETAILED', labelKey: 'filter.option.nonDetailed', origin: 'remake', dataSource: 'engine',
    interactive: false, promptKey: null, noteKey: 'filter.option.nonDetailed.note2', threshold: null },
  { id: 'MANUAL_SELECTION', labelKey: 'filter.option.manual', origin: 'remake', dataSource: 'engine',
    interactive: true, promptKey: 'filter.prompt.manual', noteKey: 'filter.option.manual.note', threshold: null },

  // One row that the menu EXPANDS into one entry per GC class the dataset actually contains — the remake's enum
  // has values for GCHouse and GCUtility only, and the engine reports four classes (GCEnergyProduction and
  // GCPublicCharger are the other two). Data-driven: a fifth class appears in the menu without a code change.
  { id: 'GC_TYPE', labelKey: 'filter.option.gcType', origin: 'lux2', dataSource: 'engine', interactive: false,
    promptKey: null, noteKey: 'filter.option.gcType.note', threshold: null },
  { id: 'CONSUMPTION_ABOVE', labelKey: 'filter.option.consumptionAbove', origin: 'lux2', dataSource: 'engine',
    interactive: false, promptKey: null, noteKey: 'filter.option.consumptionAbove.note',
    threshold: { field: 'consumed_MWh', unit: 'MWh', initial: 100, step: 10, min: 0 } },
  { id: 'PEAK_ABOVE', labelKey: 'filter.option.peakAbove', origin: 'lux2', dataSource: 'engine',
    interactive: false, promptKey: null, noteKey: 'filter.option.peakAbove.note',
    threshold: { field: 'peakDelivery_kW', unit: 'kW', initial: 250, step: 25, min: 0 } },
  { id: 'NET_EXPORTER', labelKey: 'filter.option.netExporter', origin: 'lux2', dataSource: 'engine',
    interactive: false, promptKey: null, noteKey: 'filter.option.netExporter.note', threshold: null },
] as const

const byId: ReadonlyMap<FilterId, FilterDef> = new Map(FILTER_REGISTRY.map((f) => [f.id, f]))

export function filterDef(id: FilterId): FilterDef {
  const def = byId.get(id)
  if (!def) throw new Error(`unknown OL_FilterOptionsGC value: ${id}`)
  return def
}

// ── The per-connection facts a predicate may read ───────────────────────────────────────────────────────────

/**
 * Everything this frontend knows about one grid connection, joined from the two ENGINE endpoints:
 *  • `/results.gridConnections[]` — id, active, `type`, `isSliderGC` (both G3-U6) and the six energy scalars;
 *  • `/geo` — the parent node, hence the grid loop, plus the engine's own building outlines with the
 *    connection ids they contain (`buildings[].gridConnectionIds`, G3-U5).
 * No static file feeds this: the building↔connection join is the engine's `c_containedGridConnections`.
 */
export interface GcFacts {
  readonly id: string
  readonly active: boolean
  /** G3-U6 `/results.type` — the GC class name the engine reports: `GCHouse`, `GCUtility`, `GridConnection`, … */
  readonly type: string
  /** G3-U6 `/results.isSliderGC` — `p_isSliderGC`, the area-level slider connection (solar/wind farm, battery) */
  readonly isSliderGC: boolean
  readonly produced_MWh: number
  readonly consumed_MWh: number
  readonly import_MWh: number
  readonly export_MWh: number
  readonly peakDelivery_kW: number
  readonly peakFeedin_kW: number
  /** engine building (GIS_Building `p_id`) this connection sits in, or null when it has no outline */
  readonly buildingId: string | null
  /** id of the loop node the parent chain ends in (SUBMV/MVMV/HVMV), null without a `/geo` entry */
  readonly loopId: string | null
  /**
   * `GC.c_connectedGISObjects.size() > 0` — does the engine give this connection a GIS object at all?
   * `f_filterHasPV` (r.1206) uses exactly that test "to prevent selecting slider PVGC"; here it is the union of
   * "has an engine building" and "`/geo` gave it coordinates".
   */
  readonly hasGisObject: boolean
  // ── G5-F3: the four attribute keys the engine now serves per connection ────────────────────────────────────
  /** `p_owner.p_detailedCompany` - the owner filled in a survey. null = no owner record (slider GCs). */
  readonly detailed: boolean | null
  /** `c_vehicleAssets.size()` */
  readonly vehicleCount: number
  /** `c_electricVehicles.size()` */
  readonly evCount: number
  /** `/geo.connections[].regionId` - which neighbourhood polygon this connection's coordinate falls in. */
  readonly regionId: string | null
}

/** Raw `/results.gridConnections[]` row (the six scalars are absent for an inactive connection). */
export interface ResultsGcRow {
  id: string
  active?: boolean
  /** G3-U6 */
  type?: string | null
  /** G3-U6 */
  isSliderGC?: boolean
  produced_MWh?: number | null
  consumed_MWh?: number | null
  import_MWh?: number | null
  export_MWh?: number | null
  peakDelivery_kW?: number | null
  peakFeedin_kW?: number | null
  /** G5-B1 */
  energyLabel?: string | null
  /** G5-B1 */
  eigenOprit?: boolean | null
  /** G5-B1 */
  detailed?: boolean | null
  /** G5-B1 */
  vehicleCount?: number | null
  /** G5-B1 */
  evCount?: number | null
}

/** The engine GC class names this frontend distinguishes (`gcType()` = `getClass().getSimpleName()`). */
export const GC_TYPE_HOUSE = 'GCHouse'
export const GC_TYPE_UTILITY = 'GCUtility'

export interface FactsInput {
  readonly rows: readonly ResultsGcRow[]
  /** gcId → engine building id, from `/geo.buildings[].gridConnectionIds` */
  readonly buildingOf: ReadonlyMap<string, string>
  /** gcId → loop node id (App.svelte's `loopOf`, the port of f_selectGridLoop's parent walk) */
  readonly loopOf: (gcId: string) => string | null
  /** ids `/geo.connections[]` carries, i.e. the connections the engine gave coordinates */
  readonly geoIds: ReadonlySet<string>
  /** G5-F3: gcId -> neighbourhood id, from `/geo.connections[].regionId` */
  readonly regionOf?: ReadonlyMap<string, string>
}

export function buildFacts(input: FactsInput): readonly GcFacts[] {
  const n = (v: number | null | undefined): number => (typeof v === 'number' && Number.isFinite(v) ? v : 0)
  return input.rows.map((r) => {
    const buildingId = input.buildingOf.get(r.id) ?? null
    return {
      id: r.id,
      active: r.active !== false,
      type: r.type ?? '',
      isSliderGC: r.isSliderGC === true,
      produced_MWh: n(r.produced_MWh),
      consumed_MWh: n(r.consumed_MWh),
      import_MWh: n(r.import_MWh),
      export_MWh: n(r.export_MWh),
      peakDelivery_kW: n(r.peakDelivery_kW),
      peakFeedin_kW: n(r.peakFeedin_kW),
      buildingId,
      loopId: input.geoIds.has(r.id) ? input.loopOf(r.id) : null,
      hasGisObject: buildingId != null || input.geoIds.has(r.id),
      detailed: typeof r.detailed === 'boolean' ? r.detailed : null,
      vehicleCount: n(r.vehicleCount),
      evCount: n(r.evCount),
      regionId: input.regionOf?.get(r.id) ?? null,
    }
  })
}

// ── Which options the menu offers ───────────────────────────────────────────────────────────────────────────

/**
 * The presence gates of `f_setFilterComboBoxOptions` (r.3634), measured off the facts instead of asserted:
 * the source adds HOUSES only when `energyModel.Houses` is non-empty, COMPANIES only for `UtilityConnections`,
 * DETAILED only when a survey company exists, SELECTED_NEIGHBORHOOD only above one REGION GIS object,
 * GRIDTOPOLOGY_SELECTEDLOOP only when grid loops are defined, and HAS_TRANSPORT/HAS_EV only with companies or
 * a vehicle asset present.
 */
export interface PresenceFacts {
  /** `energyModel.Houses.size()` — measured off the engine's own `type` field */
  readonly houses: number
  /** `energyModel.UtilityConnections.size()` */
  readonly companies: number
  /** every GC class the dataset contains, with its count, in descending order — the census the panel shows */
  readonly types: readonly (readonly [string, number])[]
  readonly loops: number
  // ── G5-F3: the gates f_setFilterComboBoxOptions actually applies for the five rows that went live ──────────
  /** how many connections have an owner with survey data (the source adds DETAILED only above zero) */
  readonly detailed: number
  /** how many own at least one vehicle */
  readonly withTransport: number
  /** how many own at least one EV */
  readonly withEv: number
  /** how many distinct neighbourhood polygons the project supplies */
  readonly regions: number
}

export function presenceOf(
  facts: readonly GcFacts[],
  loopIds: ReadonlySet<string>,
  regionIds: ReadonlySet<string> = new Set(),
): PresenceFacts {
  const counts = new Map<string, number>()
  for (const f of facts) counts.set(f.type, (counts.get(f.type) ?? 0) + 1)
  return {
    houses: counts.get(GC_TYPE_HOUSE) ?? 0,
    companies: counts.get(GC_TYPE_UTILITY) ?? 0,
    types: [...counts.entries()].sort((a, b) => b[1] - a[1]),
    loops: loopIds.size,
    detailed: facts.filter((f) => f.detailed === true).length,
    withTransport: facts.filter((f) => f.vehicleCount > 0).length,
    withEv: facts.filter((f) => f.evCount > 0).length,
    regions: regionIds.size,
  }
}

export interface FilterMenuRow {
  readonly def: FilterDef
  /** can the user pick it right now? */
  readonly enabled: boolean
  /**
   * Why not, when disabled: `blocked` = the engine does not serve the field; `absent` = the source's own
   * presence gate says this project has nothing to filter on (the original hides the row entirely).
   */
  readonly disabledReason: 'blocked' | 'absent' | null
  /** for the expanded GC_TYPE rows: which class this entry filters on, and how many carry it */
  readonly arg?: string
  readonly count?: number
}

/**
 * The dropdown, in ADD-ORDER. DEVIATION, stated (same one overlays.ts makes): the original OMITS every option
 * whose gate fails, so a missing filter is invisible. Here every attested value is returned, disabled, with its
 * reason — the gap is auditable on screen. `MANUAL_SELECTION` is deliberately NOT here: it is the panel button.
 */
export function filterMenu(presence: PresenceFacts): readonly FilterMenuRow[] {
  const row = (id: FilterId, gate: boolean): FilterMenuRow => {
    const def = filterDef(id)
    if (def.dataSource === 'blocked') return { def, enabled: false, disabledReason: 'blocked' }
    if (!gate) return { def, enabled: false, disabledReason: 'absent' }
    return { def, enabled: true, disabledReason: null }
  }
  const gcTypeDef = filterDef('GC_TYPE')
  // One entry per class the remake's enum has NO value for (GCHouse/GCUtility are HOUSES/COMPANIES above).
  const typeRows: FilterMenuRow[] = presence.types
    .filter(([t]) => t !== GC_TYPE_HOUSE && t !== GC_TYPE_UTILITY && t !== '')
    .map(([t, n]) => ({ def: gcTypeDef, enabled: true, disabledReason: null, arg: t, count: n }))
  return [
    row('HOUSES', presence.houses > 0),
    row('COMPANIES', presence.companies > 0),
    // G5-F3: the source's own presence gates, measured off the facts instead of hardcoded to false.
    row('DETAILED', presence.detailed > 0),
    row('SELECTED_NEIGHBORHOOD', presence.regions > 0),
    row('GRIDTOPOLOGY_SELECTEDLOOP', presence.loops > 0),
    row('HAS_PV', true),
    row('HAS_TRANSPORT', presence.withTransport > 0),
    row('HAS_EV', presence.withEv > 0),
    row('NONDETAILED', presence.detailed > 0 || presence.companies > 0),
    ...typeRows,
    row('CONSUMPTION_ABOVE', true),
    row('PEAK_ABOVE', true),
    row('NET_EXPORTER', true),
  ]
}

// ── Applying the stack ──────────────────────────────────────────────────────────────────────────────────────

/** One row of `c_selectedFilterOptions`, with the number a threshold row / the class a GC_TYPE row carries. */
export interface ActiveFilter {
  readonly id: FilterId
  readonly threshold?: number
  /** GC_TYPE only: the engine class name this entry filters on */
  readonly arg?: string
}

/** Stable key of an active row — GC_TYPE appears once per class, so the id alone is not unique. */
export function activeKey(a: ActiveFilter): string {
  return a.arg ? `${a.id}:${a.arg}` : a.id
}

/** The picker state the interactive filters read (`c_filterSelectedGridLoops`, the two manual collections). */
export interface PickerState {
  readonly loops: readonly string[]
  readonly manualSelected: readonly string[]
  readonly manualDeselected: readonly string[]
  /** G5-F3: `c_filterSelectedNeighborhoods` - which neighbourhood polygons the user picked */
  readonly regions?: readonly string[]
}

export const EMPTY_PICKERS: PickerState = { loops: [], manualSelected: [], manualDeselected: [], regions: [] }

export interface SelectionResult {
  /** `c_selectedGridConnections` after the whole stack */
  readonly ids: readonly string[]
  /** the forced-click prompt an interactive filter raised instead of returning zero (verbatim, §7.3) */
  readonly promptKey: LabelKey | null
  /** a non-interactive filter that legally cannot return zero and did — the caller reverts it and shows the error */
  readonly revertedId: FilterId | null
  /** `activeKey` of that same row, so the caller can drop exactly one GC_TYPE entry */
  readonly revertedKey?: string
}

function matches(f: GcFacts, af: ActiveFilter): boolean {
  switch (af.id) {
    // f_filterHouses / f_filterCompanies: `GC instanceof GCHouse` / `GCUtility` — G3-U6 serves that class name.
    case 'HOUSES': return f.type === GC_TYPE_HOUSE
    case 'COMPANIES': return f.type === GC_TYPE_UTILITY
    // f_filterHasPV: an active PV asset flow AND a GIS object (the guard that keeps the slider PV farms out).
    // Second half exact (`isSliderGC` + `hasGisObject`); first half a stated proxy — /results carries yearly
    // production per connection, not the asset-flow list.
    case 'HAS_PV': return f.produced_MWh > 0 && f.hasGisObject && !f.isSliderGC
    // G5-F3 — the four rows that went live. Each reads exactly the field its AnyLogic predicate reads.
    case 'DETAILED': return f.detailed === true
    case 'NONDETAILED': return f.detailed !== true
    case 'HAS_TRANSPORT': return f.vehicleCount > 0
    case 'HAS_EV': return f.evCount > 0
    case 'GC_TYPE': return f.type === af.arg
    case 'CONSUMPTION_ABOVE': return f.consumed_MWh >= (af.threshold ?? 0)
    case 'PEAK_ABOVE': return f.peakDelivery_kW >= (af.threshold ?? 0)
    case 'NET_EXPORTER': return f.export_MWh > f.import_MWh
    default: return false
  }
}

/**
 * `f_applyFilter` (r.955) for a whole stack, re-applied FROM SCRATCH — which is exactly what `f_removeFilter`
 * (r.1222) does after dropping a row, so one function covers add, remove and reorder. Rules kept verbatim:
 *  1. the first filter starts from ALL ACTIVE connections; every later filter INTERSECTS with the running
 *     selection (`c_selectedFilterOptions.size() > 1 && c_selectedGridConnections.size() > 0`);
 *  2. an interactive filter with an empty picker set does not filter — it raises its prompt, and keeps the
 *     running selection when it is not the only filter (`filterCanReturnZero`);
 *  3. MANUAL_SELECTION starts EMPTY when it is the only filter, then adds `c_manualFilterSelectedGC` and
 *     subtracts `c_manualFilterDeselectedGC` (f_filterManualSelection, r.1410);
 *  4. a non-interactive filter that yields zero is not allowed to stand: the caller gets `revertedId` and shows
 *     `Geselecteerde filter geeft geen resultaten. De filter is gedeactiveerd.`
 */
export function applyFilters(
  facts: readonly GcFacts[],
  active: readonly ActiveFilter[],
  pickers: PickerState = EMPTY_PICKERS,
): SelectionResult {
  const allActive = facts.filter((f) => f.active)
  if (active.length === 0) return { ids: [], promptKey: null, revertedId: null }

  let selected: GcFacts[] = []
  let promptKey: LabelKey | null = null
  const loops = new Set(pickers.loops)
  const manualSel = new Set(pickers.manualSelected)
  const manualDes = new Set(pickers.manualDeselected)

  for (let i = 0; i < active.length; i++) {
    const af = active[i]
    const def = filterDef(af.id)
    const stacking = i > 0 && selected.length > 0
    const pool = stacking ? selected : allActive
    let canReturnZero = false

    if (af.id === 'SELECTED_NEIGHBORHOOD') {
      // G5-F3 — an interactive filter: same shape as the grid-loop one. With no neighbourhood picked it does
      // not filter, it raises its forced-click prompt (f_applyFilter r.1003-1043).
      const regions = new Set(pickers.regions ?? [])
      if (regions.size > 0) {
        selected = pool.filter((f) => f.regionId != null && regions.has(f.regionId))
      } else {
        promptKey = def.promptKey
        if (stacking) selected = [...pool]
        else { selected = []; canReturnZero = true }
      }
    } else if (af.id === 'GRIDTOPOLOGY_SELECTEDLOOP') {
      if (loops.size > 0) {
        selected = pool.filter((f) => f.loopId != null && loops.has(f.loopId))
      } else {
        promptKey = def.promptKey
        if (stacking) selected = [...pool]
        else { selected = []; canReturnZero = true }
      }
    } else if (af.id === 'MANUAL_SELECTION') {
      // f_filterManualSelection: start from the running selection when stacking, otherwise from nothing.
      const out = stacking ? [...pool] : []
      const have = new Set(out.map((f) => f.id))
      for (const f of allActive) {
        if (manualSel.has(f.id) && !have.has(f.id)) { out.push(f); have.add(f.id) }
      }
      selected = out.filter((f) => !manualDes.has(f.id))
      if (manualSel.size === 0 && !stacking) { promptKey = def.promptKey; canReturnZero = true }
    } else if (def.dataSource === 'blocked') {
      // Never reachable through the UI (blocked rows cannot be picked) — but if one ever is, it must not
      // silently pass everything through.
      selected = []
      canReturnZero = true
    } else {
      selected = pool.filter((f) => matches(f, af))
    }

    if (selected.length === 0 && !canReturnZero) {
      // f_applyFilter r.1060-1067: revert this filter and tell the user, instead of showing an empty area.
      return { ids: [], promptKey, revertedId: af.id, revertedKey: activeKey(af) }
    }
  }
  return { ids: selected.map((f) => f.id), promptKey, revertedId: null }
}

/** Honest counter for the session report: how many rows this frontend can actually run today. */
export function liveFilterCount(): { total: number; live: number; remake: number; remakeLive: number } {
  const live = FILTER_REGISTRY.filter((f) => f.dataSource !== 'blocked')
  const remake = FILTER_REGISTRY.filter((f) => f.origin === 'remake')
  return {
    total: FILTER_REGISTRY.length,
    live: live.length,
    remake: remake.length,
    remakeLive: remake.filter((f) => f.dataSource !== 'blocked').length,
  }
}
