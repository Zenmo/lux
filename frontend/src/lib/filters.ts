// The grid-connection filter / group-select machine, as data: the available filter options plus the
// stacking semantics for applying more than one at once.
//
// Blocked-honest rule (also used in overlays.ts): a filter is only `dataSource: 'engine'` when the
// engine's JSON actually carries the field its predicate needs.
//   • 'engine'  — the predicate reads a field the engine serves directly.
//   • 'derived' — a stated proxy stands in for part of the real test; the substitution is visible on screen.
//   • 'blocked' — no proxy exists that wouldn't be a guess; the row shows disabled with its reason.
// Flip a row to 'engine' the moment the field is served — nothing else in this file has to change.

import type { LabelKey } from "./i18n/labels"
import type { ResultsGridConnectionDto } from "lux-shared"

export const FILTER_IDS = [
    // --- original filter set ---
    "HOUSES",
    "COMPANIES",
    "DETAILED",
    "SELECTED_NEIGHBORHOOD",
    "GRIDTOPOLOGY_SELECTEDLOOP",
    "HAS_PV",
    "HAS_TRANSPORT",
    "HAS_EV",
    "NONDETAILED",
    "MANUAL_SELECTION",
    // --- added here, driven by data /results actually serves per connection ---
    "GC_TYPE",
    "CONSUMPTION_ABOVE",
    "PEAK_ABOVE",
    "NET_EXPORTER",
] as const

export type FilterId = (typeof FILTER_IDS)[number]

/** Where a row's predicate gets its truth. See the blocked-honest rule above. */
export type FilterDataSource = "engine" | "derived" | "blocked"

export interface ThresholdSpec {
    /** which per-connection scalar the threshold compares against */
    readonly field: "consumed_MWh" | "peakDelivery_kW"
    readonly unit: string
    readonly initial: number
    readonly step: number
    readonly min: number
}

export interface FilterDef {
    readonly id: FilterId
    /** menu text, always through the string table */
    readonly labelKey: LabelKey
    /** `remake` = part of the original filter set; `lux2` = added in this frontend */
    readonly origin: "remake" | "lux2"
    readonly dataSource: FilterDataSource
    /** Interactive filters are driven by a map picker and may legally return zero connections — they show
     *  a forced-click prompt instead of the "filter gives no results" error. */
    readonly interactive: boolean
    /** the forced-click prompt of an interactive filter with an empty picker set; the manual selection
     *  has none */
    readonly promptKey: LabelKey | null
    /** one line: what the predicate reads, or exactly which field is missing */
    readonly noteKey: LabelKey
    /** rows the user tunes with a number (lux2 only) */
    readonly threshold: ThresholdSpec | null
}

/**
 * One row per filter, in menu add-order (HOUSES through NONDETAILED, then MANUAL_SELECTION — never in the
 * dropdown itself, it's the manual-selection button — then the lux2-added rows). `filterMenu()` decides
 * the actual displayed order; this list is the catalogue.
 */
export const FILTER_REGISTRY: readonly FilterDef[] = [
    {
        id: "HOUSES",
        labelKey: "filter.option.houses",
        origin: "remake",
        dataSource: "engine",
        interactive: false,
        promptKey: null,
        noteKey: "filter.option.houses.note",
        threshold: null,
    },
    {
        id: "COMPANIES",
        labelKey: "filter.option.companies",
        origin: "remake",
        dataSource: "engine",
        interactive: false,
        promptKey: null,
        noteKey: "filter.option.companies.note",
        threshold: null,
    },
    {
        id: "DETAILED",
        labelKey: "filter.option.detailed",
        origin: "remake",
        dataSource: "engine",
        interactive: false,
        promptKey: null,
        noteKey: "filter.option.detailed.note2",
        threshold: null,
    },
    // Substitution: membership uses the project's own neighbourhood polygon plus the connection's coordinate,
    // since the engine has no region-containment object of its own — same boundary, a stated alternate method.
    {
        id: "SELECTED_NEIGHBORHOOD",
        labelKey: "filter.option.neighbourhood",
        origin: "remake",
        dataSource: "derived",
        interactive: true,
        promptKey: "filter.prompt.neighbourhood",
        noteKey: "filter.option.neighbourhood.note2",
        threshold: null,
    },
    {
        id: "GRIDTOPOLOGY_SELECTEDLOOP",
        labelKey: "filter.option.gridLoop",
        origin: "remake",
        dataSource: "engine",
        interactive: true,
        promptKey: "filter.prompt.loop",
        noteKey: "filter.option.gridLoop.note",
        threshold: null,
    },
    {
        id: "HAS_PV",
        labelKey: "filter.option.hasPv",
        origin: "remake",
        dataSource: "derived",
        interactive: false,
        promptKey: null,
        noteKey: "filter.option.hasPv.note",
        threshold: null,
    },
    {
        id: "HAS_TRANSPORT",
        labelKey: "filter.option.hasTransport",
        origin: "remake",
        dataSource: "engine",
        interactive: false,
        promptKey: null,
        noteKey: "filter.option.hasTransport.note2",
        threshold: null,
    },
    // Counts only fleet vehicle assets — an EV folded into a quarter-hourly load profile isn't counted here,
    // a property of the underlying data this filter inherits rather than a gap in this wiring.
    {
        id: "HAS_EV",
        labelKey: "filter.option.hasEv",
        origin: "remake",
        dataSource: "engine",
        interactive: false,
        promptKey: null,
        noteKey: "filter.option.hasEv.note2",
        threshold: null,
    },
    // The complement of DETAILED, on the same field.
    {
        id: "NONDETAILED",
        labelKey: "filter.option.nonDetailed",
        origin: "remake",
        dataSource: "engine",
        interactive: false,
        promptKey: null,
        noteKey: "filter.option.nonDetailed.note2",
        threshold: null,
    },
    {
        id: "MANUAL_SELECTION",
        labelKey: "filter.option.manual",
        origin: "remake",
        dataSource: "engine",
        interactive: true,
        promptKey: null,
        noteKey: "filter.option.manual.note",
        threshold: null,
    },

    // Expands into one menu entry per grid-connection class the dataset actually contains (beyond the
    // house/company classes above) — a new class appears in the menu with no code change.
    {
        id: "GC_TYPE",
        labelKey: "filter.option.gcType",
        origin: "lux2",
        dataSource: "engine",
        interactive: false,
        promptKey: null,
        noteKey: "filter.option.gcType.note",
        threshold: null,
    },
    {
        id: "CONSUMPTION_ABOVE",
        labelKey: "filter.option.consumptionAbove",
        origin: "lux2",
        dataSource: "engine",
        interactive: false,
        promptKey: null,
        noteKey: "filter.option.consumptionAbove.note",
        threshold: {
            field: "consumed_MWh",
            unit: "MWh",
            initial: 100,
            step: 10,
            min: 0,
        },
    },
    {
        id: "PEAK_ABOVE",
        labelKey: "filter.option.peakAbove",
        origin: "lux2",
        dataSource: "engine",
        interactive: false,
        promptKey: null,
        noteKey: "filter.option.peakAbove.note",
        threshold: {
            field: "peakDelivery_kW",
            unit: "kW",
            initial: 250,
            step: 25,
            min: 0,
        },
    },
    {
        id: "NET_EXPORTER",
        labelKey: "filter.option.netExporter",
        origin: "lux2",
        dataSource: "engine",
        interactive: false,
        promptKey: null,
        noteKey: "filter.option.netExporter.note",
        threshold: null,
    },
] as const

const byId: ReadonlyMap<FilterId, FilterDef> = new Map(
    FILTER_REGISTRY.map((def) => [def.id, def]),
)

export function filterDef(id: FilterId): FilterDef {
    const def = byId.get(id)
    if (!def) {
        throw new Error(`unknown OL_FilterOptionsGC value: ${id}`)
    }
    return def
}

// ── The per-connection facts a predicate may read ───────────────────────────────────────────────────────────

/**
 * Everything this frontend knows about one grid connection, joined from two engine endpoints:
 * `/results.gridConnections[]` (id, active, type, energy scalars) and `/geo` (parent node → grid loop,
 * plus building outlines with the connection ids they contain). No static file feeds this.
 */
export interface GcFacts {
    readonly id: string
    readonly active: boolean
    /** the grid-connection class the engine reports: `GCHouse`, `GCUtility`, `GridConnection`, … */
    readonly type: string
    readonly produced_MWh: number
    readonly consumed_MWh: number
    readonly import_MWh: number
    readonly export_MWh: number
    readonly peakDelivery_kW: number
    readonly peakFeedin_kW: number
    /** installed PV capacity in kW, joined in from /assets — see FactsInput.installedPVOf */
    readonly installedPV_kW: number
    /** engine building this connection sits in, or null when it has no outline */
    readonly buildingId: string | null
    /** id of the MS ring the connection hangs under, null under no ring or without a `/geo` entry */
    readonly loopId: string | null
    /** does the engine give this connection a GIS object at all — the union of "has a building" and
     *  "`/geo` gave it coordinates" */
    readonly hasGisObject: boolean
    /** the owner filled in a survey; null = no owner record (slider connections) */
    readonly detailed: boolean | null
    readonly vehicleCount: number
    readonly evCount: number
    /** which neighbourhood polygon this connection's coordinate falls in */
    readonly regionId: string | null
}

/**
 * Can this connection be part of an energy hub?
 *
 * A hub is about businesses, so a house can never join one. Everything else can, as long as it is drawn on
 * the map. The map check keeps out the area's own slider connections: the loader builds them at latitude
 * and longitude 0, so they have no GIS object and a user can never point at them.
 *
 * A hub also needs at least two of these and at least one company, but that is a rule about the whole
 * selection rather than about one connection. The server checks it as well, because a request can arrive
 * without the interface.
 */
export function canJoinEnergyHub(fact: GcFacts): boolean {
    return fact.type !== GC_TYPE_HOUSE && fact.hasGisObject
}

export const GC_TYPE_HOUSE = "GCHouse"
export const GC_TYPE_UTILITY = "GCUtility"

// What the filter calls each kind of connection. The engine reports a kind by its own technical name,
// which means nothing to a user.
const GC_TYPE_LABELS = new Map<string, LabelKey>([
    [GC_TYPE_HOUSE, "filter.option.houses"],
    [GC_TYPE_UTILITY, "filter.option.companies"],
    ["GCEnergyProduction", "filter.type.energyProduction"],
    ["GCGridBattery", "filter.type.gridBattery"],
    ["GCPublicCharger", "filter.type.publicCharger"],
    ["GCNeighborhood", "filter.type.neighbourhood"],
    ["GCDistrictHeating", "filter.type.districtHeating"],
    ["GCEnergyConversion", "filter.type.energyConversion"],
])

/** The name of a kind of connection. A kind without a name of its own is called "other". */
export function gcTypeLabelKey(type: string): LabelKey {
    return GC_TYPE_LABELS.get(type) ?? "filter.type.other"
}

export interface FactsInput {
    readonly rows: readonly ResultsGridConnectionDto[]
    /** gcId → engine building id */
    readonly buildingOf: ReadonlyMap<string, string>
    /** gcId → id of its MS ring (App.svelte's `ringOfConn`) */
    readonly loopOf: (gcId: string) => string | null
    /** ids `/geo.connections[]` carries, i.e. the connections the engine gave coordinates */
    readonly geoIds: ReadonlySet<string>
    /** gcId → neighbourhood id */
    readonly regionOf?: ReadonlyMap<string, string>
    /**
     * Installed PV in kW per connection id. `/assets` (AssetData.gridConnections[]) is the only
     * endpoint that serves it — `/results` does not — so App joins it in from its own read.
     */
    readonly installedPVOf?: ReadonlyMap<string, number>
}

export function buildFacts(input: FactsInput): readonly GcFacts[] {
    const toNumber = (value: number | null | undefined): number =>
        typeof value === "number" && Number.isFinite(value) ? value : 0
    return input.rows.map((row) => {
        const id = row.id ?? ""
        const buildingId = input.buildingOf.get(id) ?? null
        return {
            id,
            active: row.active !== false,
            type: row.type ?? "",
            produced_MWh: toNumber(row.produced_MWh),
            consumed_MWh: toNumber(row.consumed_MWh),
            import_MWh: toNumber(row.import_MWh),
            export_MWh: toNumber(row.export_MWh),
            peakDelivery_kW: toNumber(row.peakDelivery_kW),
            peakFeedin_kW: toNumber(row.peakFeedin_kW),
            installedPV_kW: toNumber(input.installedPVOf?.get(id)),
            buildingId,
            loopId: input.geoIds.has(id) ? input.loopOf(id) : null,
            hasGisObject: buildingId != null || input.geoIds.has(id),
            detailed: typeof row.detailed === "boolean" ? row.detailed : null,
            vehicleCount: toNumber(row.vehicleCount),
            evCount: toNumber(row.evCount),
            regionId: input.regionOf?.get(id) ?? null,
        }
    })
}

// ── Which options the menu offers ───────────────────────────────────────────────────────────────────────────

/**
 * Presence gates for the menu, measured off the actual facts: HOUSES only shows when there's at least
 * one house, COMPANIES only with at least one company, DETAILED only when a surveyed company exists,
 * SELECTED_NEIGHBORHOOD only with at least one region, GRIDTOPOLOGY_SELECTEDLOOP only with a grid loop
 * to pick, and HAS_TRANSPORT/HAS_EV only when at least one connection has that asset.
 */
export interface PresenceFacts {
    /** how many connections are switched on; every other count here is over those only */
    readonly total: number
    readonly houses: number
    readonly companies: number
    /** every grid-connection class the dataset contains, with its count, descending — the panel's census */
    readonly types: readonly (readonly [string, number])[]
    /** how many grid loops (MS rings) the model carries — 0 means the loop filter has nothing to pick */
    readonly loops: number
    readonly detailed: number
    readonly withTransport: number
    readonly withEv: number
    readonly regions: number
}

export function presenceOf(
    facts: readonly GcFacts[],
    loopIds: ReadonlySet<string>,
    regionIds: ReadonlySet<string> = new Set(),
): PresenceFacts {
    // A filter never selects a connection that is switched off, so the menu does not count one either.
    const active = facts.filter((fact) => fact.active)
    const counts = new Map<string, number>()
    for (const fact of active) {
        counts.set(fact.type, (counts.get(fact.type) ?? 0) + 1)
    }
    return {
        total: active.length,
        houses: counts.get(GC_TYPE_HOUSE) ?? 0,
        companies: counts.get(GC_TYPE_UTILITY) ?? 0,
        types: [...counts.entries()].sort((left, right) => right[1] - left[1]),
        loops: loopIds.size,
        detailed: active.filter((fact) => fact.detailed === true).length,
        withTransport: active.filter((fact) => fact.vehicleCount > 0).length,
        withEv: active.filter((fact) => fact.evCount > 0).length,
        regions: regionIds.size,
    }
}

export interface FilterMenuRow {
    readonly def: FilterDef
    /** can the user pick it right now? */
    readonly enabled: boolean
    /** why not, when disabled: `blocked` = the engine doesn't serve the field; `absent` = this project has
     *  nothing to filter on */
    readonly disabledReason: "blocked" | "absent" | null
    /** for the expanded GC_TYPE rows: which class this entry filters on, and how many carry it */
    readonly arg?: string
    readonly count?: number
}

/**
 * The dropdown, in add-order. A filter whose presence gate fails is returned DISABLED with its reason
 * rather than omitted — so a missing filter is visible on screen. `MANUAL_SELECTION` is deliberately not
 * here: it's the panel's own button, not a dropdown row. `GRIDTOPOLOGY_SELECTEDLOOP` is the one row that
 * is left out altogether when its gate fails.
 */
/**
 * Build the filter menu.
 *
 * [energyHubSelection] is true while the user is choosing the buildings for an energy hub. A hub cannot
 * hold houses, so the menu then leaves out the rows that only select houses. The other rows stay, because a
 * neighbourhood or a grid loop is still a useful way to pick companies. What those rows select is narrowed
 * afterwards, by [canJoinEnergyHub].
 */
export function filterMenu(
    presence: PresenceFacts,
    energyHubSelection = false,
): readonly FilterMenuRow[] {
    const row = (id: FilterId, gate: boolean): FilterMenuRow => {
        const def = filterDef(id)
        if (def.dataSource === "blocked") {
            return { def, enabled: false, disabledReason: "blocked" }
        }
        if (!gate) {
            return { def, enabled: false, disabledReason: "absent" }
        }
        return { def, enabled: true, disabledReason: null }
    }
    const gcTypeDef = filterDef("GC_TYPE")
    // One entry per class not already covered by HOUSES/COMPANIES above.
    const typeRows: FilterMenuRow[] = presence.types
        .filter(
            ([type]) =>
                type !== GC_TYPE_HOUSE
                && type !== GC_TYPE_UTILITY
                && type !== "",
        )
        .map(([type, count]) => ({
            def: gcTypeDef,
            enabled: true,
            disabledReason: null,
            arg: type,
            count,
        }))
    return [
        // A hub cannot hold houses, so the houses row is gone while one is being put together.
        ...(energyHubSelection ? [] : [row("HOUSES", presence.houses > 0)]),
        row("COMPANIES", presence.companies > 0),
        row("DETAILED", presence.detailed > 0),
        row("SELECTED_NEIGHBORHOOD", presence.regions > 0),
        ...(presence.loops > 0 ? [row("GRIDTOPOLOGY_SELECTEDLOOP", true)] : []),
        row("HAS_PV", true),
        row("HAS_TRANSPORT", presence.withTransport > 0),
        row("HAS_EV", presence.withEv > 0),
        row("NONDETAILED", presence.detailed > 0 || presence.companies > 0),
        // The three filters on a measured value (yearly use, peak, net feed-in) are not offered for now.
        ...typeRows,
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
export function activeKey(activeFilter: ActiveFilter): string {
    return activeFilter.arg
        ? `${activeFilter.id}:${activeFilter.arg}`
        : activeFilter.id
}

/** What an active filter is called: a type filter by the name of its type, any other by its own name. */
export function activeLabelKey(activeFilter: ActiveFilter): LabelKey {
    return activeFilter.id === "GC_TYPE" && activeFilter.arg
        ? gcTypeLabelKey(activeFilter.arg)
        : filterDef(activeFilter.id).labelKey
}

/** The picker state the interactive filters read (`c_filterSelectedGridLoops`, the two manual collections). */
export interface PickerState {
    readonly loops: readonly string[]
    readonly manualSelected: readonly string[]
    readonly manualDeselected: readonly string[]
    /** G5-F3: `c_filterSelectedNeighborhoods` - which neighbourhood polygons the user picked */
    readonly regions?: readonly string[]
}

export const EMPTY_PICKERS: PickerState = {
    loops: [],
    manualSelected: [],
    manualDeselected: [],
    regions: [],
}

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

function matches(fact: GcFacts, activeFilter: ActiveFilter): boolean {
    switch (activeFilter.id) {
        case "HOUSES":
            return fact.type === GC_TYPE_HOUSE
        case "COMPANIES":
            return fact.type === GC_TYPE_UTILITY
        // Installed PV > 0 (from /assets), so wind farms and batteries don't match. The GIS-object check
        // also keeps the area's slider solar farms out: they sit at 0,0, which `/geo` skips.
        case "HAS_PV":
            return fact.installedPV_kW > 0 && fact.hasGisObject
        case "DETAILED":
            return fact.detailed === true
        case "NONDETAILED":
            return fact.detailed !== true
        case "HAS_TRANSPORT":
            return fact.vehicleCount > 0
        case "HAS_EV":
            return fact.evCount > 0
        case "GC_TYPE":
            return fact.type === activeFilter.arg
        case "CONSUMPTION_ABOVE":
            return fact.consumed_MWh >= (activeFilter.threshold ?? 0)
        case "PEAK_ABOVE":
            return fact.peakDelivery_kW >= (activeFilter.threshold ?? 0)
        case "NET_EXPORTER":
            return fact.export_MWh > fact.import_MWh
        default:
            return false
    }
}

/**
 * Applies a whole filter stack, re-applied from scratch each time (so dropping one row is just applying
 * the rest again — no separate remove path).
 *  1. the first filter starts from all active connections; every later filter intersects with the running
 *     selection;
 *  2. an interactive filter with an empty picker set doesn't filter — it raises its prompt, and keeps the
 *     running selection when it isn't the only filter;
 *  3. MANUAL_SELECTION starts empty when it's the only filter, then adds the manually-selected ids and
 *     subtracts the manually-deselected ones;
 *  4. a non-interactive filter that yields zero isn't allowed to stand: the caller gets `revertedId` and
 *     shows a "this filter returned no results and was turned off" message.
 */
export function applyFilters(
    facts: readonly GcFacts[],
    active: readonly ActiveFilter[],
    pickers: PickerState = EMPTY_PICKERS,
): SelectionResult {
    const allActive = facts.filter((fact) => fact.active)
    if (active.length === 0) {
        return { ids: [], promptKey: null, revertedId: null }
    }

    let selected: GcFacts[] = []
    let promptKey: LabelKey | null = null
    const loops = new Set(pickers.loops)
    const manualSel = new Set(pickers.manualSelected)
    const manualDes = new Set(pickers.manualDeselected)

    for (let i = 0; i < active.length; i++) {
        const activeFilter = active[i]
        const def = filterDef(activeFilter.id)
        const stacking = i > 0 && selected.length > 0
        const pool = stacking ? selected : allActive
        let canReturnZero = false

        if (activeFilter.id === "SELECTED_NEIGHBORHOOD") {
            // An interactive filter, same shape as the grid-loop one below: with nothing picked it doesn't
            // filter, it raises its forced-click prompt.
            const regions = new Set(pickers.regions ?? [])
            if (regions.size > 0) {
                selected = pool.filter(
                    (fact) =>
                        fact.regionId != null && regions.has(fact.regionId),
                )
            } else {
                promptKey = def.promptKey
                if (stacking) {
                    selected = [...pool]
                } else {
                    selected = []
                    canReturnZero = true
                }
            }
        } else if (activeFilter.id === "GRIDTOPOLOGY_SELECTEDLOOP") {
            if (loops.size > 0) {
                selected = pool.filter(
                    (fact) => fact.loopId != null && loops.has(fact.loopId),
                )
            } else {
                promptKey = def.promptKey
                if (stacking) {
                    selected = [...pool]
                } else {
                    selected = []
                    canReturnZero = true
                }
            }
        } else if (activeFilter.id === "MANUAL_SELECTION") {
            const out = stacking ? [...pool] : []
            const have = new Set(out.map((fact) => fact.id))
            for (const fact of allActive) {
                if (manualSel.has(fact.id) && !have.has(fact.id)) {
                    out.push(fact)
                    have.add(fact.id)
                }
            }
            selected = out.filter((fact) => !manualDes.has(fact.id))
            if (manualSel.size === 0 && !stacking) {
                canReturnZero = true
            }
        } else if (def.dataSource === "blocked") {
            // Never reachable through the UI (blocked rows cannot be picked) — but if one ever is, it must not
            // silently pass everything through.
            selected = []
            canReturnZero = true
        } else {
            selected = pool.filter((fact) => matches(fact, activeFilter))
        }

        if (selected.length === 0 && !canReturnZero) {
            // Revert this filter and tell the user, instead of showing an empty area.
            return {
                ids: [],
                promptKey,
                revertedId: activeFilter.id,
                revertedKey: activeKey(activeFilter),
            }
        }
    }
    return { ids: selected.map((fact) => fact.id), promptKey, revertedId: null }
}

/** Honest counter for the session report: how many rows this frontend can actually run today. */
export function liveFilterCount(): {
    total: number
    live: number
    remake: number
    remakeLive: number
} {
    const live = FILTER_REGISTRY.filter((def) => def.dataSource !== "blocked")
    const remake = FILTER_REGISTRY.filter((def) => def.origin === "remake")
    return {
        total: FILTER_REGISTRY.length,
        live: live.length,
        remake: remake.length,
        remakeLive: remake.filter((def) => def.dataSource !== "blocked").length,
    }
}
