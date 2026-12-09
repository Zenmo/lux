// (A-16 sweep: the bucket labels read from the string table, so the legend follows the NL/EN switch.)
// The remake's map-overlay control, as DATA: `OL_MapOverlayTypes` (8 values) + the bucket definitions each
// overlay paints with.
//
// Source: REMAKE_SPEC - Zero_Interface shell.md §3 ("Map area + overlay controls"). In the AnyLogic remake the
// old overlay radio button was replaced by a strip of exactly 8 button slots
// (`rect/txt/image_mapOverlayButton0..7`) plus one `Lagen` collapse toggle. Which overlay lands in which slot
// is NOT hardcoded: `f_initializeMapOverlayButtons` takes `settings.activeMapOverlayTypes()` in settings order
// (force-inserting DEFAULT at index 0).
// `loadedOverlays()` below is that function; the strip component just renders what it returns (issue #5).
//
// THE STRIP SHOWS THE PROJECT'S OWN LIST, AND NOTHING ELSE (21 aug). `loadedOverlays()` used to return the
// project's list AND every remaining enum value behind it, greyed out with the reason — a "blocked-honest"
// deviation from the original, which simply omits what the project did not load. That was written when three
// of the eight were unserved and those extra rows were the record of a real gap. Since G5-F2 all eight are
// served, so they no longer documented a gap: they were eight offers where the project made five, and CUSTOM
// — an override hook whose button text in the source is literally `OVERSCHRIJF DIT VELD`, filled here with an
// example — sat in the picker of every project that never asked for it. The deviation is withdrawn. What the
// strip offers is now exactly the list the project passed to <App>, in that list's own order.
//
// BLOCKED-HONEST RULE, what survives of it. `served` still says whether the engine's JSON carries the numbers
// an overlay paints with, and a slot the project DID list that is unserved still renders DISABLED and marked
// as not available, instead of being hidden or filled with plausible-looking numbers. Today no overlay is in
// that state; the moment a project lists one whose data has not landed, it is visible.
//
// THIS FILE HOLDS NO COLOURS (26 Jul). It used to declare 28 hex literals — VIRIDIS_5, VIRIDIS_3, VIRIDIS_7,
// OKABE_ITO, CONGESTION_COLORS, OVERLAY_UNKNOWN_COLOR — plus a `color` field on every bucket. Since
// lib/map/overlayPalette.ts landed, NOTHING read them: MapView.svelte and the layers panel both look the
// colour up by (layer, rank) in that table, whose values live in lux/dataviz-tokens.css. The literals here had
// already drifted — CONGESTION_COLORS still held the pre-E1 ramp, whose #eab308/#f59e0b pair measures 11.6
// deuteranopia distance against the 168.2 of the shipped pair — so a reader who trusted them was reading a
// colour the map has not painted for weeks. They are deleted rather than repointed: one table owns the
// colours, and this file owns the thresholds, the ranks and the legend text.

import { t } from "./i18n/labels"
import type { LabelKey } from "./i18n/labels"
import type { BuildingLayer } from "./buildingLayers"

/** `OL_MapOverlayTypes` — the enum, in the remake's literal order (REMAKE_DELTA - interface.md §1). */
export const MAP_OVERLAY_TYPES = [
    "DEFAULT",
    "ELECTRICITY_CONSUMPTION",
    "PV_PRODUCTION",
    "GRID_NEIGHBOURS",
    "CONGESTION",
    "ENERGY_LABEL",
    "PARKING_TYPE",
    "CUSTOM",
    "SUPPLY_AREAS",
    "SELF_CONSUMPTION",
    "HEATING_TYPE",
    "GRID_IMPACT",
    "HEAT_STRATEGY",
    "HEAT_GRID",
] as const

export type MapOverlay = (typeof MAP_OVERLAY_TYPES)[number]

export const MAP_OVERLAY_SLOTS = 12

/** What the ⓘ next to a layer in the map legend says, as rows of the string table. */
export interface LayerInfo {
    /** One sentence: what the layer shows. */
    readonly what: LabelKey
    /** How to read it: the colours, the numbers and any choice the layer offers. */
    readonly read: LabelKey
}

export interface OverlayDef {
    readonly id: MapOverlay
    /** Button text — always from the string table (remake: `map_mapOverlayTypeToName`). */
    readonly labelKey: LabelKey
    /** `map_mapOverlayToImageIndex` — the index into the shared 8-image icon stack (§3.3). */
    readonly imageIndex: number
    /** Which icon this frontend draws for the slot (inline SVG key, not the AnyLogic PNG). */
    readonly icon:
        | "default"
        | "consumption"
        | "pv"
        | "neighbours"
        | "congestion"
        | "label"
        | "parking"
        | "custom"
        | "supplyAreas"
        | "selfConsumption"
        | "heatingType"
        | "gridImpact"
        | "heatStrategy"
        | "heatGrid"
    /** Does the engine already serialize the numbers this overlay paints with? */
    readonly served: boolean
    /** Needs a completed year run (`v_rapidRunData != null && b_resultsUpToDate`, §3.4). */
    readonly requiresResults: boolean
    /**
     * What the ⓘ next to this layer in the map legend says. DEFAULT has none: it shows no group of its own,
     * and the legend's buildings group explains the plain map.
     */
    readonly info: LayerInfo | null
}

/**
 * The overlay registry — one row per enum value, in enum order. Slot ORDER is decided by
 * `loadedOverlays()`; this list is the catalogue, not the strip.
 */
export const OVERLAY_REGISTRY: readonly OverlayDef[] = [
    {
        id: "DEFAULT",
        labelKey: "map.overlay.default",
        imageIndex: 0,
        icon: "default",
        served: true,
        requiresResults: false,
        info: null,
    },
    {
        id: "ELECTRICITY_CONSUMPTION",
        labelKey: "map.overlay.electricityConsumption",
        imageIndex: 1,
        icon: "consumption",
        served: true,
        requiresResults: true,
        info: {
            what: "mapLegend.info.electricityConsumption.what",
            read: "mapLegend.info.electricityConsumption.read",
        },
    },
    // Shows the PV that is installed, which the model knows without a year run.
    {
        id: "PV_PRODUCTION",
        labelKey: "map.overlay.pvProduction",
        imageIndex: 2,
        icon: "pv",
        served: true,
        requiresResults: false,
        info: {
            what: "mapLegend.info.pvProduction.what",
            read: "mapLegend.info.pvProduction.read",
        },
    },
    {
        id: "SELF_CONSUMPTION",
        labelKey: "map.overlay.selfConsumption",
        imageIndex: 9,
        icon: "selfConsumption",
        served: true,
        requiresResults: true,
        info: {
            what: "mapLegend.info.selfConsumption.what",
            read: "mapLegend.info.selfConsumption.read",
        },
    },
    {
        id: "HEATING_TYPE",
        labelKey: "map.overlay.heatingType",
        imageIndex: 10,
        icon: "heatingType",
        served: true,
        requiresResults: false,
        info: {
            what: "mapLegend.info.heatingType.what",
            read: "mapLegend.info.heatingType.read",
        },
    },
    {
        id: "GRID_IMPACT",
        labelKey: "map.overlay.gridImpact",
        imageIndex: 11,
        icon: "gridImpact",
        served: true,
        requiresResults: true,
        info: {
            what: "mapLegend.info.gridImpact.what",
            read: "mapLegend.info.gridImpact.read",
        },
    },
    {
        id: "HEAT_STRATEGY",
        labelKey: "map.overlay.heatStrategy",
        imageIndex: 12,
        icon: "heatStrategy",
        served: true,
        requiresResults: false,
        info: {
            what: "mapLegend.info.heatStrategy.what",
            read: "mapLegend.info.heatStrategy.read",
        },
    },
    {
        id: "HEAT_GRID",
        labelKey: "map.overlay.heatGrid",
        imageIndex: 13,
        icon: "heatGrid",
        served: true,
        requiresResults: false,
        info: {
            what: "mapLegend.info.heatGrid.what",
            read: "mapLegend.info.heatGrid.read",
        },
    },
    {
        id: "GRID_NEIGHBOURS",
        labelKey: "map.overlay.gridNeighbours",
        imageIndex: 6,
        icon: "neighbours",
        served: true,
        requiresResults: false,
        info: {
            what: "mapLegend.info.gridNeighbours.what",
            read: "mapLegend.info.gridNeighbours.read",
        },
    },
    {
        id: "CONGESTION",
        labelKey: "map.overlay.congestion",
        imageIndex: 3,
        icon: "congestion",
        served: true,
        requiresResults: true,
        info: {
            what: "mapLegend.info.congestion.what",
            read: "mapLegend.info.congestion.read",
        },
    },
    // `/asset-data` serves each building's worst label, from GridConnection.p_energyLabel, the field the loader
    // fills from the project database.
    {
        id: "ENERGY_LABEL",
        labelKey: "map.overlay.energyLabel",
        imageIndex: 5,
        icon: "label",
        served: true,
        requiresResults: false,
        info: {
            what: "mapLegend.info.energyLabel.what",
            read: "mapLegend.info.energyLabel.read",
        },
    },
    // `/asset-data` serves each building's parking kind, from GCHouse.p_eigenOprit - the same boolean the
    // private-parking EV slider has been load-bearing on since G3.
    {
        id: "PARKING_TYPE",
        labelKey: "map.overlay.parkingType",
        imageIndex: 4,
        icon: "parking",
        served: true,
        requiresResults: false,
        info: {
            what: "mapLegend.info.parkingType.what",
            read: "mapLegend.info.parkingType.read",
        },
    },
    // CUSTOM is an override hook by design - its button text in the source is literally "OVERSCHRIJF DIT VELD"
    // and it ships with no data. It is painted here from the building year.
    {
        id: "CUSTOM",
        labelKey: "map.overlay.custom",
        imageIndex: 7,
        icon: "custom",
        served: true,
        requiresResults: false,
        info: {
            what: "mapLegend.info.custom.what",
            read: "mapLegend.info.custom.read",
        },
    },
    {
        id: "SUPPLY_AREAS",
        labelKey: "map.overlay.supplyAreas",
        imageIndex: 8,
        icon: "supplyAreas",
        served: true,
        requiresResults: false,
        info: {
            what: "mapLegend.info.supplyAreas.what",
            read: "mapLegend.info.supplyAreas.read",
        },
    },
] as const

const byId: ReadonlyMap<MapOverlay, OverlayDef> = new Map(
    OVERLAY_REGISTRY.map((def) => [def.id, def]),
)

export function overlayDef(id: MapOverlay): OverlayDef {
    const def = byId.get(id)
    if (!def) {
        throw new Error(`unknown OL_MapOverlayTypes value: ${id}`)
    }
    return def
}

/** What the app knows about one building, for a project's colouring to read. */
export interface OverlayBuilding {
    readonly id: string
    /** For example `HOUSE` or `OFFICE`. */
    readonly buildingType: string | null
    /** `A` to `G`, or null when the building has no known label. */
    readonly energyLabel: string | null
    readonly buildYear: number | null
    /** For example `PRIVATE` for a house with its own driveway, or `PUBLIC`. */
    readonly parkingType: string | null
    readonly installedPvPower_kW: number
    /** The yearly electricity use. Null until a year run has finished. */
    readonly consumed_MWh: number | null
    /**
     * The share of its own electricity production the building uses itself, from 0 to 1. Null until a year run
     * has finished, and for a building that produces nothing.
     */
    readonly selfConsumption_fr: number | null
    /** For example `GAS_BURNER` or `ELECTRIC_HEATPUMP`. */
    readonly heatingType: string | null
    /**
     * How the region's scenario plans to heat this neighbourhood, for example `GAS_GRID` or `DH_SHORT_TERM`.
     * Null for anything that isn't a neighbourhood.
     */
    readonly heatStrategy: string | null
    /**
     * The highest power taken from the grid in the year, as a share of the connection's capacity, so 1 is full.
     * A building with several connections gives its busiest one. Null until a year run has finished, and when
     * no connection has a capacity.
     */
    readonly offtakeLoad_fr: number | null
    /** The same for power fed into the grid. */
    readonly feedinLoad_fr: number | null
    /** The larger of [offtakeLoad_fr] and [feedinLoad_fr]. */
    readonly load_fr: number | null
    /** The highest offtake in the year, in this scenario. Null until a year run has finished. */
    readonly peakDelivery_kW: number | null
    /** The highest feed-in in the year, in this scenario. Null until a year run has finished. */
    readonly peakFeedin_kW: number | null
    /** [peakDelivery_kW] before the scenario's changes, to compare with. */
    readonly originalPeakDelivery_kW: number | null
    /** [peakFeedin_kW] before the scenario's changes, to compare with. */
    readonly originalPeakFeedin_kW: number | null
}

/** What a building layer knows about one transformer or station. */
export interface OverlayGridNode {
    readonly id: string
    /** For example `MVLV` for a neighbourhood transformer. */
    readonly type: string | null
    /**
     * The highest power taken through the node in the year, as a share of its capacity, so 1 is full. Null until
     * a year run has finished, and for a node without a capacity.
     */
    readonly offtakeLoad_fr: number | null
    /** The same for power fed into the grid. */
    readonly feedinLoad_fr: number | null
    /** The larger of [offtakeLoad_fr] and [feedinLoad_fr]. */
    readonly load_fr: number | null
}

/** One item in a project's `buildingOverlays` list: a library colouring, or the project's own. */
export type BuildingOverlayEntry = MapOverlay | BuildingLayer

export function isBuildingLayer(
    entry: BuildingOverlayEntry,
): entry is BuildingLayer {
    return (
        typeof entry === "object"
        && typeof (entry as Partial<BuildingLayer>).visualize === "function"
    )
}

/**
 * `f_initializeMapOverlayButtons` (§3.2), verbatim rules:
 *  1. the project settings list, IN ITS OWN ORDER, with DEFAULT force-inserted at index 0 if absent;
 *  3. what the project did not list is not offered — no slot, no greyed-out row (see the header note).
 *
 * `enabled` is the CustomButton `setEnabled` of §1.2: a LISTED overlay whose data the engine does not serve
 * renders disabled and marked as not available, rather than vanishing from a list the project did write.
 */
interface OverlaySlotBase {
    readonly id: string
    /** true = its data is served; a listed-but-unserved overlay renders disabled, marked as not available */
    readonly enabled: boolean
    readonly requiresResults: boolean
}

export type OverlaySlot =
    | (OverlaySlotBase & { readonly def: OverlayDef })
    | (OverlaySlotBase & { readonly custom: BuildingLayer })

export function loadedOverlays(
    buildingOverlays: readonly BuildingOverlayEntry[] | null = null,
): readonly OverlaySlot[] {
    let ordered = [...(buildingOverlays ?? [])]
    if (!ordered.includes("DEFAULT")) {
        ordered.unshift("DEFAULT")
    }
    if (ordered.length > MAP_OVERLAY_SLOTS) {
        const droppedIds = ordered
            .slice(MAP_OVERLAY_SLOTS)
            .map((entry) => (isBuildingLayer(entry) ? entry.id : entry))
        console.warn(
            `buildingOverlays: the strip holds ${MAP_OVERLAY_SLOTS} colourings, so ${droppedIds.join(", ")} is not offered.`,
        )
        ordered = ordered.slice(0, MAP_OVERLAY_SLOTS)
    }

    return ordered.map((entry): OverlaySlot => {
        if (isBuildingLayer(entry)) {
            return {
                id: entry.id,
                enabled: true,
                requiresResults: entry.needsYearRun ?? false,
                custom: entry,
            }
        }
        const def = overlayDef(entry)
        return {
            id: def.id,
            enabled: def.served,
            requiresResults: def.requiresResults,
            def,
        }
    })
}

/**
 * The five building colourings every LUX project has offered. A starting point for a project's own list,
 * not a default: say nothing and the strip holds DEFAULT alone.
 */
export const defaultBuildingOverlays: readonly MapOverlay[] = [
    "DEFAULT",
    "ELECTRICITY_CONSUMPTION",
    "PV_PRODUCTION",
    "HEATING_TYPE",
    "GRID_NEIGHBOURS",
    "CONGESTION",
    "SUPPLY_AREAS",
] as const

/**
 * The colourings a project asked for: the library colourings this frontend knows, and the project's own.
 *
 * The list crosses a package boundary from a project that may not be typed, so a typo or a value from a
 * newer engine arrives as an ordinary string. Unknown and duplicate entries are dropped here rather than at
 * the render site: one place decides what the project asked for, and `loadedOverlays()` never has to reason
 * about strings that are not overlays.
 *
 * Returns null when there is no usable list at all (none passed, or nothing recognisable) — the signal
 * `loadedOverlays()` reads as "no project list", which leaves DEFAULT only.
 */
export function resolveBuildingOverlays(
    raw: readonly (string | BuildingLayer)[] | null | undefined,
): BuildingOverlayEntry[] | null {
    if (!raw) {
        return null
    }
    const seen = new Set<string>()
    const out: BuildingOverlayEntry[] = []
    for (const value of raw) {
        if (
            value
            && typeof value === "object"
            && isBuildingLayer(value)
        ) {
            // The list may come from untyped code, so check the fields the strip and the map read.
            if (
                typeof value.id !== "string"
                || !value.id
                || typeof value.legendItems !== "function"
            ) {
                console.error(
                    `buildingOverlays: "${String(value.id)}" is not a valid colouring`,
                )
                continue
            }
            // Refuse a project id that clashes, so a project colouring can't hide a library one.
            if (seen.has(value.id) || byId.has(value.id as MapOverlay)) {
                console.error(
                    `buildingOverlays: id "${value.id}" is already in use`,
                )
                continue
            }
            seen.add(value.id)
            out.push(value)
            continue
        }
        const id = String(value) as MapOverlay
        if (!byId.has(id) || seen.has(id)) {
            continue
        }
        seen.add(id)
        out.push(id)
    }
    return out.length > 0 ? out : null
}

// ── Buckets ────────────────────────────────────────────────────────────────────────────────────────────────
// `rank` is the class number in the legend (1..n) and the key to its colour.

export interface OverlayBucket {
    /** 1-based; shown in the legend, and the key into lib/map/overlayPalette.ts for the colour. */
    readonly rank: number
    /** inclusive lower bound, in the overlay's own unit */
    readonly min: number
    /** exclusive upper bound; null = open-ended */
    readonly max: number | null
    /** legend text; spells the range out in numbers */
    readonly label: string
}

function ramp(
    cuts: readonly number[],
    unit: string,
    { from = 0, firstRank = 1 }: { from?: number; firstRank?: number } = {},
): OverlayBucket[] {
    // At most one decimal, so a cut at 1.5 reads "1,5" and a cut at 3 reads "3".
    const fmt = (value: number) =>
        value.toLocaleString("nl-NL", { maximumFractionDigits: 1 })
    const out: OverlayBucket[] = []
    for (let i = 0; i <= cuts.length; i++) {
        const rank = firstRank + i
        const min = i === 0 ? from : cuts[i - 1]
        const max = i < cuts.length ? cuts[i] : null
        const label =
            max == null
                ? `≥ ${fmt(min)} ${unit}`
                : i === 0
                  ? `< ${fmt(max)} ${unit}`
                  : `${fmt(min)}–${fmt(max)} ${unit}`
        out.push({ rank, min, max, label })
    }
    return out
}

// Six classes of yearly use. A home sits around 3 MWh, so the first boundary splits the homes; the other
// four spread the companies.
const CONSUMPTION_CUTS_MWH = [3, 10, 50, 150, 500] as const
// Classes of installed PV. A home roof stays below 10 kWp; a solar farm is far above 500 kWp.
const PV_CUTS_KWP = [10, 25, 100, 500] as const
const NO_PV_KWP = 0.0005

export function bucketsFor(overlay: MapOverlay): readonly OverlayBucket[] {
    switch (overlay) {
        case "ELECTRICITY_CONSUMPTION":
            return ramp(CONSUMPTION_CUTS_MWH, "MWh")
        case "PV_PRODUCTION":
            return [
                {
                    rank: 1,
                    min: 0,
                    max: NO_PV_KWP,
                    label: t("map.overlay.bucket.noPv"),
                },
                ...ramp(PV_CUTS_KWP, "kWp", { from: NO_PV_KWP, firstRank: 2 }),
            ]
        case "SELF_CONSUMPTION":
            return [
                {
                    rank: 1,
                    min: Number.NEGATIVE_INFINITY,
                    max: 0,
                    label: t("map.overlay.bucket.noGeneration"),
                },
                {
                    rank: 2,
                    min: 0,
                    max: 0.25,
                    label: "0–25 %",
                },
                {
                    rank: 3,
                    min: 0.25,
                    max: 0.5,
                    label: "25–50 %",
                },
                {
                    rank: 4,
                    min: 0.5,
                    max: 0.75,
                    label: "50–75 %",
                },
                {
                    rank: 5,
                    min: 0.75,
                    max: null,
                    label: "75–100 %",
                },
            ]
        case "CONGESTION":
            return [
                {
                    rank: 1,
                    min: 0,
                    max: 0.6,
                    label: "< 60 %",
                },
                {
                    rank: 2,
                    min: 0.6,
                    max: 0.8,
                    label: "60–80 %",
                },
                {
                    rank: 3,
                    min: 0.8,
                    max: 1.0,
                    label: "80–100 %",
                },
                {
                    rank: 4,
                    min: 1.0,
                    max: null,
                    label: "≥ 100 %",
                },
            ]
        // ── G5-F2 ────────────────────────────────────────────────────────────────────────────────────────────
        // Three CATEGORICAL overlays. The bucket record is numeric, so a category is expressed as the half-open
        // interval [i, i+1) and the paint layer converts a value to its ordinal with `ordinalOf` below. That keeps
        // ONE bucket type, one legend renderer and one colourblind rule for every overlay.
        case "ENERGY_LABEL":
            // The source's own classes, in their own order: A is best. A ninth class is deliberately absent -
            // NONE/UNKNOWN is not a bucket, it is painted as "onbekend" like any missing value (bucketOf returns
            // null), so an unlabelled building can never be mistaken for a labelled one.
            return ENERGY_LABEL_ORDER.map((label, index) => ({
                rank: index + 1,
                min: index,
                max: index + 1,
                label,
            }))
        case "GRID_IMPACT":
            return GRID_IMPACT_BUCKETS.map(({ min, max, range, direction }, index) => ({
                rank: index + 1,
                min,
                max,
                label: range == null || direction == null ? t("map.overlay.bucket.noChange") : `${range} ${t(direction === "lower" ? "map.overlay.bucket.lower" : "map.overlay.bucket.higher")}`,
            }))
        case "HEAT_STRATEGY":
            return HEAT_STRATEGIES.map((strategy, index) => ({
                rank: index + 1,
                min: index,
                max: index + 1,
                label: t(HEAT_STRATEGY_LABEL_KEYS[strategy]),
            }))
        case "HEATING_TYPE":
            return HEATING_TYPES.map((type, index) => ({
                rank: index + 1,
                min: index,
                max: index + 1,
                label: t(HEATING_TYPE_LABEL_KEYS[type]),
            }))
        case "PARKING_TYPE":
            // The five `OL_ParkingSpaceType` classes of the PARKING SPACES — see PARKING_SPACE_TYPES below.
            //
            // ONE SCALE FOR BOTH KINDS OF OBJECT, which is the source's own design and what this overlay
            // replaced its first two shapes with. `f_createParkingSpaces` paints a parking POLYGON with
            // v_parkingSpaceColor_private/public/electric; `f_setColorsBasedOnParkingType_objects` paints a
            // BUILDING with those same three variables — a house with its own driveway is drawn as private
            // parking, a house without as public parking. So a building is not a separate class set with its own
            // legend (which is what "eigen oprit / openbaar parkeren / geen woning" was): it lands on these very
            // classes, with the kind the server works out for it from the project's Buildings sheet
            // (`private_parking` -> GCHouse.p_eigenOprit). Parking polygons come from its ParkingSpaces sheet.
            return PARKING_SPACE_TYPES.map((type, index) => ({
                rank: index + 1,
                min: index,
                max: index + 1,
                label: t(PARKING_SPACE_LABEL_KEYS[type]),
            }))
        case "CUSTOM":
            // Building year, five classes on the Dutch construction eras.
            // Oldest = darkest: overlayPalette.ts lists CUSTOM's viridis tokens REVERSED for that.
            return [
                {
                    rank: 1,
                    min: 0,
                    max: 1,
                    label: t("map.overlay.bucket.before1945"),
                },
                {
                    rank: 2,
                    min: 1,
                    max: 2,
                    label: "1945-1975",
                },
                {
                    rank: 3,
                    min: 2,
                    max: 3,
                    label: "1975-1992",
                },
                {
                    rank: 4,
                    min: 3,
                    max: 4,
                    label: "1992-2005",
                },
                {
                    rank: 5,
                    min: 4,
                    max: 5,
                    label: t("map.overlay.bucket.from2005"),
                },
            ]
        default:
            return []
    }
}

/** `OL_GridConnectionEnergyLabel` A..G - the paintable classes, in the enum's own order. */
export const ENERGY_LABEL_ORDER = ["A", "B", "C", "D", "E", "F", "G"] as const

// ── PARKING SPACES — the second half of the Parkeertype overlay (issue #129) ─────────────────────────────
// The overlay above paints BUILDINGS with the parking kind the server works out from `p_eigenOprit`. The
// source ALSO carries parking-space polygons
// (`ParkingSpaces_<project>.xlsx` -> `OL_GISObjectType.PARKING`), and gives them a colour of their own in
// `f_createParkingSpaces`:
//
//     case PRIVATE: case DISABLED: case KISS_AND_RIDE: -> v_parkingSpaceColor_private
//     case PUBLIC:                                     -> v_parkingSpaceColor_public
//     case ELECTRIC:                                   -> v_parkingSpaceColor_electric
//
// SAME STRUCTURE, MISSING CATEGORIES ADDED. The three the source names keep their identity and lead this
// list, in the order its own legend prints them (`f_setParkingSpaceLegendItem`: PUBLIC, PRIVATE, ELECTRIC).
// What follows are the two that switch silently folded into private: a disabled bay and a kiss-and-ride bay
// were loadable types that the map then drew as if they were someone's driveway. They are their own class
// here, so the five values of `OL_ParkingSpaceType` map one-to-one onto five classes.
//
// A row whose `type` column is empty is NOT class 1: `ordinalOf` returns null and the map paints
// it with the unknown token, the same rule every other categorical overlay follows — and the same thing the
// source did with `v_parkingSpaceColor_unkown`.
export const PARKING_SPACE_TYPES = [
    "PUBLIC",
    "PRIVATE",
    "ELECTRIC",
    "DISABLED",
    "KISS_AND_RIDE",
] as const

export type ParkingSpaceType = (typeof PARKING_SPACE_TYPES)[number]

const PARKING_SPACE_LABEL_KEYS: Readonly<Record<ParkingSpaceType, LabelKey>> = {
    PUBLIC: "map.overlay.bucket.parking.public",
    PRIVATE: "map.overlay.bucket.parking.private",
    ELECTRIC: "map.overlay.bucket.parking.electric",
    DISABLED: "map.overlay.bucket.parking.disabled",
    KISS_AND_RIDE: "map.overlay.bucket.parking.kissAndRide",
}

const NO_CHANGE_FR = 0.01

const GRID_IMPACT_BUCKETS: ReadonlyArray<{ min: number; max: number | null; range: string | null; direction: "lower" | "higher" | null }> = [
    { min: Number.NEGATIVE_INFINITY, max: -0.5, range: "> 50 %", direction: "lower" },
    { min: -0.5, max: -0.25, range: "25–50 %", direction: "lower" },
    { min: -0.25, max: -0.1, range: "10–25 %", direction: "lower" },
    { min: -0.1, max: -NO_CHANGE_FR, range: "1–10 %", direction: "lower" },
    { min: -NO_CHANGE_FR, max: NO_CHANGE_FR, range: null, direction: null },
    { min: NO_CHANGE_FR, max: 0.1, range: "1–10 %", direction: "higher" },
    { min: 0.1, max: 0.25, range: "10–25 %", direction: "higher" },
    { min: 0.25, max: 0.5, range: "25–50 %", direction: "higher" },
    { min: 0.5, max: null, range: "> 50 %", direction: "higher" },
]

export function gridImpactBucket(current: number | null | undefined, original: number | null | undefined): OverlayBucket | null {
    if (current == null || original == null || !Number.isFinite(current) || !Number.isFinite(original)) {
        return null
    }
    const buckets = bucketsFor("GRID_IMPACT")
    if (original <= 0) {
        return current <= 0 ? bucketOf(0, buckets) : buckets[buckets.length - 1]
    }
    return bucketOf((current - original) / original, buckets)
}

export const HEAT_STRATEGIES = [
    "GAS_GRID",
    "DH_SHORT_TERM",
    "DH_LONG_TERM",
    "ALL_ELECTRIC_2040",
    "ALL_ELECTRIC_2050",
    "SAVINGS",
    "NEW_CONSTRUCTION",
    "BUSINESS_PARK",
    "UNKNOWN",
] as const

export type HeatStrategyClass = (typeof HEAT_STRATEGIES)[number]

const HEAT_STRATEGY_LABEL_KEYS: Readonly<Record<HeatStrategyClass, LabelKey>> = {
    GAS_GRID: "map.overlay.bucket.heatStrategy.gasGrid",
    DH_SHORT_TERM: "map.overlay.bucket.heatStrategy.dhShortTerm",
    DH_LONG_TERM: "map.overlay.bucket.heatStrategy.dhLongTerm",
    ALL_ELECTRIC_2040: "map.overlay.bucket.heatStrategy.allElectric2040",
    ALL_ELECTRIC_2050: "map.overlay.bucket.heatStrategy.allElectric2050",
    SAVINGS: "map.overlay.bucket.heatStrategy.savings",
    NEW_CONSTRUCTION: "map.overlay.bucket.heatStrategy.newConstruction",
    BUSINESS_PARK: "map.overlay.bucket.heatStrategy.businessPark",
    UNKNOWN: "map.overlay.bucket.heatStrategy.excluded",
}

export const HEATING_TYPES = [
    "GAS_BURNER",
    "GAS_CHP",
    "HYBRID_HEATPUMP",
    "ELECTRIC_HEATPUMP",
    "DISTRICTHEAT",
    "LT_DISTRICTHEAT",
    "HYDROGENBURNER",
    "MIXED",
    "CUSTOM",
    "NONE",
] as const

export type HeatingTypeClass = (typeof HEATING_TYPES)[number]

const HEATING_TYPE_LABEL_KEYS: Readonly<Record<HeatingTypeClass, LabelKey>> = {
    GAS_BURNER: "map.overlay.bucket.heating.gasBurner",
    GAS_CHP: "map.overlay.bucket.heating.gasChp",
    HYBRID_HEATPUMP: "map.overlay.bucket.heating.hybridHeatpump",
    ELECTRIC_HEATPUMP: "map.overlay.bucket.heating.electricHeatpump",
    DISTRICTHEAT: "map.overlay.bucket.heating.districtHeat",
    LT_DISTRICTHEAT: "map.overlay.bucket.heating.ltDistrictHeat",
    HYDROGENBURNER: "map.overlay.bucket.heating.hydrogenBurner",
    MIXED: "map.overlay.bucket.heating.mixed",
    CUSTOM: "map.overlay.bucket.heating.custom",
    NONE: "map.overlay.bucket.heating.none",
}

/** Which construction era a building year falls in - the CUSTOM example fill's five classes. */
const BUILD_YEAR_CUTS = [1945, 1975, 1992, 2005] as const

/**
 * G5-F2 - value to ordinal, per categorical overlay. Returns null for "no value for this object", which
 * `bucketOf` then paints as "onbekend" rather than as class 1. One place decides what unknown means.
 */
export function ordinalOf(overlay: MapOverlay, value: unknown): number | null {
    switch (overlay) {
        case "ENERGY_LABEL": {
            const index = ENERGY_LABEL_ORDER.indexOf(
                String(value ?? "") as (typeof ENERGY_LABEL_ORDER)[number],
            )
            return index < 0 ? null : index // NONE / UNKNOWN / missing -> onbekend, never a class
        }
        case "PARKING_TYPE": {
            // `/geo.parkingSpaces[].type`. A space whose type column the project left empty is NOT class 1: it
            // returns null and paints as "onbekend", the rule every other categorical overlay follows.
            const index = PARKING_SPACE_TYPES.indexOf(
                String(value ?? "") as ParkingSpaceType,
            )
            return index < 0 ? null : index
        }
        case "HEAT_STRATEGY": {
            const index = HEAT_STRATEGIES.indexOf(
                String(value ?? "") as HeatStrategyClass,
            )
            return index < 0 ? HEAT_STRATEGIES.indexOf("UNKNOWN") : index
        }
        case "HEATING_TYPE": {
            const index = HEATING_TYPES.indexOf(
                String(value ?? "") as HeatingTypeClass,
            )
            return index < 0 ? null : index
        }
        case "CUSTOM": {
            const year = typeof value === "number" ? value : Number(value)
            if (!Number.isFinite(year) || year <= 0) {
                return null
            }
            let index = 0
            while (
                index < BUILD_YEAR_CUTS.length
                && year >= BUILD_YEAR_CUTS[index]
            ) {
                index++
            }
            return index
        }
        default:
            return null
    }
}

export function coloursAssets(overlay: MapOverlay | string): boolean {
    return overlay !== "DEFAULT"
}

export const SUPPLY_AREA_LEVELS = [
    "LVLV",
    "MVLV",
    "MVMV",
    "HVMV",
    "HVHV",
] as const

export type SupplyAreaLevel = (typeof SUPPLY_AREA_LEVELS)[number]

export const HEAT_GRID_LEVELS = ["ROOT", "TRANSPORT", "DISTRIBUTION"] as const

export type HeatGridLevel = (typeof HEAT_GRID_LEVELS)[number]

/** Which bucket a value falls in — returns null when there is no value (painted as "onbekend", never bucket 1). */
export function bucketOf(
    value: number | null | undefined,
    buckets: readonly OverlayBucket[],
): OverlayBucket | null {
    if (value == null || !Number.isFinite(value)) {
        return null
    }
    for (const bucket of buckets) {
        if (value >= bucket.min && (bucket.max == null || value < bucket.max)) {
            return bucket
        }
    }
    return null
}

// `loopColor(k)` used to live here and hand out an OKABE_ITO hex per grid loop. Deleted with the rest of the
// literals: GRID_NEIGHBOURS gets its colour from overlayPalette.ts' QUAL_CYCLE (no grey), keyed on the same rank, in both
// readers (the map and the legend). The rank IS the identity of a loop; the colour is a rendering decision.

/** Honest counter for the session report: how many of the 8 enum values this frontend actually paints. */
export function servedOverlayCount(): { total: number; served: number } {
    return {
        total: OVERLAY_REGISTRY.length,
        served: OVERLAY_REGISTRY.filter((def) => def.served).length,
    }
}
