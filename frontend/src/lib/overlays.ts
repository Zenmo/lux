// (A-16 sweep: the bucket labels read from the string table, so the legend follows the NL/EN switch.)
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
// THE STRIP SHOWS THE PROJECT'S OWN LIST, AND NOTHING ELSE (21 aug). `loadedOverlays()` used to return the
// project's list AND every remaining enum value behind it, greyed out with the reason — a "blocked-honest"
// deviation from the original, which simply omits what the project did not load. That was written when three
// of the eight were unserved and those extra rows were the record of a real gap. Since G5-F2 all eight are
// served, so they no longer documented a gap: they were eight offers where the project made five, and CUSTOM
// — an override hook whose button text in the source is literally `OVERSCHRIJF DIT VELD`, filled here with an
// example — sat in the picker of every project that never asked for it. The deviation is withdrawn. What the
// strip offers is now exactly `ProjectSettings.active_map_overlay_types`, served as
// `catalog.settings.activeMapOverlayTypes` (SliderCatalog.settingsMap), in that list's own order.
//
// BLOCKED-HONEST RULE, what survives of it. `served` still says whether the engine's JSON carries the numbers
// an overlay paints with, and a slot the project DID list that is unserved still renders DISABLED with the
// reason on the button, instead of being hidden or filled with plausible-looking numbers. Today no overlay is
// in that state; the moment a project lists one whose data has not landed, it is visible and explained.
//
// COLORBLIND RULE (the lead developer is colorblind, DESIGN.md): no overlay may carry meaning by color alone.
// Every bucket therefore also gets a RANK (drawn on the building at high zoom), an OUTLINE WIDTH that grows
// with the rank, and a legend row that spells out the numeric range.
//
// THIS FILE HOLDS NO COLOURS (26 Jul). It used to declare 28 hex literals — VIRIDIS_5, VIRIDIS_3, VIRIDIS_7,
// OKABE_ITO, CONGESTION_COLORS, OVERLAY_UNKNOWN_COLOR — plus a `color` field on every bucket. Since
// lib/map/overlayPalette.ts landed, NOTHING read them: MapView.svelte and the layers panel both look the
// colour up by (layer, rank) in that table, whose values live in lux/dataviz-tokens.css. The literals here had
// already drifted — CONGESTION_COLORS still held the pre-E1 ramp, whose #eab308/#f59e0b pair measures 11.6
// deuteranopia distance against the 168.2 of the shipped pair — so a reader who trusted them was reading a
// colour the map has not painted for weeks. They are deleted rather than repointed: one table owns the
// colours, and this file owns the thresholds, the ranks, the widths and the legend text.

import { t } from "./i18n/labels"
import type { LabelKey } from "./i18n/labels"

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
] as const

export type MapOverlay = (typeof MAP_OVERLAY_TYPES)[number]

/** The strip has exactly this many physical slots, in every project. Hard rule from the remake (§0). */
export const MAP_OVERLAY_SLOTS = 8

/** `project_data.project_type()` — the two demo projects lux2 ships. */
export type ProjectType = "BUSINESSPARK" | "RESIDENTIAL"

/** Which project each dataset id is. Registry, so a third dataset is one row, not an if. */
export const DATASET_PROJECT_TYPE: Readonly<Record<string, ProjectType>> = {
    businesspark: "BUSINESSPARK",
    woonwijk: "RESIDENTIAL",
    region: "BUSINESSPARK",
}

export function projectTypeOf(dataset: string): ProjectType {
    return DATASET_PROJECT_TYPE[dataset] ?? "BUSINESSPARK"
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
    /** Does the engine already serialize the numbers this overlay paints with? */
    readonly served: boolean
    /** Needs a completed year run (`v_rapidRunData != null && b_resultsUpToDate`, §3.4). */
    readonly requiresResults: boolean
    /** In which project types the FALLBACK add-order includes it (§3.2 step 2). */
    readonly inFallbackFor: readonly ProjectType[]
    /** Where the numbers come from — or, for an unserved overlay, what is missing. DEFAULT has none. */
    readonly sourceNoteKey: LabelKey | null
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
        inFallbackFor: ["BUSINESSPARK", "RESIDENTIAL"],
        sourceNoteKey: null,
    },
    {
        id: "ELECTRICITY_CONSUMPTION",
        labelKey: "map.overlay.electricityConsumption",
        imageIndex: 1,
        icon: "consumption",
        served: true,
        requiresResults: true,
        inFallbackFor: ["BUSINESSPARK", "RESIDENTIAL"],
        sourceNoteKey: "map.overlay.electricityConsumption.note",
    },
    {
        id: "PV_PRODUCTION",
        labelKey: "map.overlay.pvProduction",
        imageIndex: 2,
        icon: "pv",
        served: true,
        requiresResults: true,
        inFallbackFor: ["BUSINESSPARK", "RESIDENTIAL"],
        sourceNoteKey: "map.overlay.pvProduction.note",
    },
    {
        id: "GRID_NEIGHBOURS",
        labelKey: "map.overlay.gridNeighbours",
        imageIndex: 6,
        icon: "neighbours",
        served: true,
        requiresResults: false,
        inFallbackFor: ["BUSINESSPARK", "RESIDENTIAL"],
        sourceNoteKey: "map.overlay.gridNeighbours.note",
    },
    {
        id: "CONGESTION",
        labelKey: "map.overlay.congestion",
        imageIndex: 3,
        icon: "congestion",
        served: true,
        requiresResults: true,
        inFallbackFor: ["BUSINESSPARK", "RESIDENTIAL"],
        sourceNoteKey: "map.overlay.congestion.note",
    },
    // G5-F2: LIVE. `/results.gridConnections[].energyLabel` is GridConnection.p_energyLabel, the field the loader
    // fills from the project database - the same field the AnyLogic overlay reads. Nothing is derived or guessed.
    {
        id: "ENERGY_LABEL",
        labelKey: "map.overlay.energyLabel",
        imageIndex: 5,
        icon: "label",
        served: true,
        requiresResults: false,
        inFallbackFor: ["RESIDENTIAL"],
        sourceNoteKey: "map.overlay.energyLabel.note2",
    },
    // G5-F2: LIVE. `/results.gridConnections[].eigenOprit` is GCHouse.p_eigenOprit - the same boolean the
    // private-parking EV slider has been load-bearing on since G3.
    //
    // NOT A RESIDENTIAL-ONLY LAYER (issue #129). It used to be `inFallbackFor: ['RESIDENTIAL']`, mirroring the
    // source's `project_type == RESIDENTIAL` rule in `f_initializeMapOverlayButtons`. That rule was written when
    // the layer only had the p_eigenOprit half, which is per HOUSE and therefore says nothing on a business
    // park. Since the layer also paints the parking-space polygons — and a company car park is a parking space
    // like any other — a business park has as much to show here as a neighbourhood. Withdrawn deliberately:
    // this is a deviation from the source's add-order, not an oversight.
    {
        id: "PARKING_TYPE",
        labelKey: "map.overlay.parkingType",
        imageIndex: 4,
        icon: "parking",
        served: true,
        requiresResults: false,
        inFallbackFor: ["BUSINESSPARK", "RESIDENTIAL"],
        sourceNoteKey: "map.overlay.parkingType.note2",
    },
    // G5-F2: LIVE as an EXAMPLE FILL, and badged as such (lib/demoData.ts, the single row of the register).
    // CUSTOM is an override hook by design - its button text in the source is literally "OVERSCHRIJF DIT VELD"
    // and it ships with no data. It is painted here from the building year the project's own geojson carries:
    // real data, our choice of field, so it carries the DEMO DATA badge until a project supplies its own layer.
    {
        id: "CUSTOM",
        labelKey: "map.overlay.custom",
        imageIndex: 7,
        icon: "custom",
        served: true,
        requiresResults: false,
        inFallbackFor: [],
        sourceNoteKey: "map.overlay.custom.note2",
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

/**
 * `f_initializeMapOverlayButtons` (§3.2), verbatim rules:
 *  1. a project settings list wins, IN ITS OWN ORDER, with DEFAULT force-inserted at index 0 if absent;
 *  2. otherwise the fallback add-order DEFAULT, ELECTRICITY_CONSUMPTION, PV_PRODUCTION, GRID_NEIGHBOURS,
 *     CONGESTION, PARKING_TYPE (+ ENERGY_LABEL only for RESIDENTIAL projects);
 *     PARKING_TYPE carried the same RESIDENTIAL-only condition until issue #129 — see its registry row for
 *     why that condition was withdrawn;
 *  3. never more than the 8 physical slots;
 *  4. what the project did not list is not offered — no slot, no greyed-out row (see the header note).
 *
 * Rule 2 is the OFFLINE case and only that: `activeMapOverlayTypes` is null exactly when the app falls back to
 * the static snapshot, which carries no `settings` block. Live, the list always comes from the project.
 *
 * `enabled` is the CustomButton `setEnabled` of §1.2: a LISTED overlay whose data the engine does not serve
 * renders disabled with its reason, rather than vanishing from a list the project did write.
 */
export interface OverlaySlot {
    readonly def: OverlayDef
    /** true = its data is served; a listed-but-unserved overlay renders disabled, with the reason */
    readonly enabled: boolean
}

export function loadedOverlays(
    projectType: ProjectType,
    activeMapOverlayTypes: readonly MapOverlay[] | null = null,
): readonly OverlaySlot[] {
    let ordered: MapOverlay[]
    if (activeMapOverlayTypes && activeMapOverlayTypes.length > 0) {
        ordered = activeMapOverlayTypes.filter((id) => byId.has(id))
        if (!ordered.includes("DEFAULT")) {
            ordered.unshift("DEFAULT")
        }
    } else {
        ordered = OVERLAY_REGISTRY.filter((def) =>
            def.inFallbackFor.includes(projectType),
        ).map((def) => def.id)
        if (!ordered.includes("DEFAULT")) {
            ordered.unshift("DEFAULT")
        }
    }
    if (ordered.length > MAP_OVERLAY_SLOTS) {
        ordered = ordered.slice(0, MAP_OVERLAY_SLOTS)
    }

    return ordered.map((id) => {
        const def = overlayDef(id)
        return { def, enabled: def.served }
    })
}

/**
 * `catalog.settings.activeMapOverlayTypes` — the raw JSON — to the enum values this frontend knows.
 *
 * The backend serves `ProjectSettings.active_map_overlay_types()`, a `List<String>` nothing checks against
 * `OL_MapOverlayTypes`, so a typo or a value from a newer engine arrives as an ordinary string. Unknown and
 * duplicate entries are dropped HERE rather than at the render site: one place decides what the project asked
 * for, and `loadedOverlays()` never has to reason about strings that are not overlays.
 *
 * Returns null when there is no usable list at all (block absent, not an array, or nothing recognisable) — the
 * signal `loadedOverlays()` reads as "no project list, use the fallback add-order".
 */
export function parseActiveMapOverlayTypes(raw: unknown): MapOverlay[] | null {
    if (!Array.isArray(raw)) {
        return null
    }
    const seen = new Set<MapOverlay>()
    const out: MapOverlay[] = []
    for (const value of raw) {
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
// `rank` doubles as the label drawn on the building (1..n) and drives `lineWidth`; `color` never carries the
// meaning on its own.

export interface OverlayBucket {
    /** 1-based; drawn on the building at high zoom, and the key into lib/map/overlayPalette.ts for the colour. */
    readonly rank: number
    /** inclusive lower bound, in the overlay's own unit */
    readonly min: number
    /** exclusive upper bound; null = open-ended */
    readonly max: number | null
    /** outline width in px — the non-color cue that grows with the rank */
    readonly lineWidth: number
    /** legend text; spells the range out in numbers */
    readonly label: string
}

const widthFor = (rank: number): number => 0.6 + rank * 0.55

function ramp(
    bounds: readonly number[],
    classes: number,
    unit: string,
    decimals = 0,
): OverlayBucket[] {
    // bounds = the n-1 cut points; produces `classes` buckets.
    const fmt = (value: number) =>
        value.toLocaleString("nl-NL", {
            minimumFractionDigits: decimals,
            maximumFractionDigits: decimals,
        })
    const out: OverlayBucket[] = []
    for (let i = 0; i < classes; i++) {
        const min = i === 0 ? 0 : bounds[i - 1]
        const max = i < bounds.length ? bounds[i] : null
        const label =
            max == null
                ? `≥ ${fmt(min)} ${unit}`
                : i === 0
                  ? `< ${fmt(max)} ${unit}`
                  : `${fmt(min)}–${fmt(max)} ${unit}`
        out.push({ rank: i + 1, min, max, lineWidth: widthFor(i + 1), label })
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
 *  • CONGESTION — the parent grid node's peak/capacity, same four thresholds (60/80/100 %) as the
 *    transformer-load (knelpunt) layer this app used to have.
 */
export function bucketsFor(
    overlay: MapOverlay,
    projectType: ProjectType,
): readonly OverlayBucket[] {
    switch (overlay) {
        case "ELECTRICITY_CONSUMPTION":
            return projectType === "RESIDENTIAL"
                ? ramp([1500, 2500, 4000, 6000], 5, "kWh")
                : ramp([10, 50, 150, 500], 5, "MWh")
        case "PV_PRODUCTION": {
            const medium = projectType === "RESIDENTIAL" ? 4.5 : 90
            return [
                {
                    rank: 1,
                    min: 0,
                    max: 0.0005,
                    lineWidth: widthFor(1),
                    label: t("map.overlay.bucket.noPv"),
                },
                {
                    rank: 2,
                    min: 0.0005,
                    max: medium,
                    lineWidth: widthFor(2),
                    label: `< ${medium} MWh`,
                },
                {
                    rank: 3,
                    min: medium,
                    max: null,
                    lineWidth: widthFor(3),
                    label: `≥ ${medium} MWh`,
                },
            ]
        }
        case "CONGESTION":
            return [
                {
                    rank: 1,
                    min: 0,
                    max: 0.6,
                    lineWidth: widthFor(1),
                    label: "< 60 %",
                },
                {
                    rank: 2,
                    min: 0.6,
                    max: 0.8,
                    lineWidth: widthFor(2),
                    label: "60–80 %",
                },
                {
                    rank: 3,
                    min: 0.8,
                    max: 1.0,
                    lineWidth: widthFor(3),
                    label: "80–100 %",
                },
                {
                    rank: 4,
                    min: 1.0,
                    max: null,
                    lineWidth: widthFor(4),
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
                lineWidth: widthFor(index + 1),
                label,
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
            // classes, via `parkingOrdinalOfBuilding` below. Buildings come from the project's Buildings sheet
            // (`private_parking` -> GCHouse.p_eigenOprit), parking polygons from its ParkingSpaces sheet.
            return PARKING_SPACE_TYPES.map((type, index) => ({
                rank: index + 1,
                min: index,
                max: index + 1,
                lineWidth: widthFor(index + 1),
                label: t(PARKING_SPACE_LABEL_KEYS[type]),
            }))
        case "CUSTOM":
            // The example fill: building year, five classes on the Dutch construction eras. Badged (see demoData.ts).
            // Oldest = darkest: overlayPalette.ts lists CUSTOM's viridis tokens REVERSED for that.
            return [
                {
                    rank: 1,
                    min: 0,
                    max: 1,
                    lineWidth: widthFor(1),
                    label: t("map.overlay.bucket.before1945"),
                },
                {
                    rank: 2,
                    min: 1,
                    max: 2,
                    lineWidth: widthFor(2),
                    label: "1945-1975",
                },
                {
                    rank: 3,
                    min: 2,
                    max: 3,
                    lineWidth: widthFor(3),
                    label: "1975-1992",
                },
                {
                    rank: 4,
                    min: 3,
                    max: 4,
                    lineWidth: widthFor(4),
                    label: "1992-2005",
                },
                {
                    rank: 5,
                    min: 4,
                    max: 5,
                    lineWidth: widthFor(5),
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
// The overlay above paints BUILDINGS from `p_eigenOprit`; that is the source's
// `f_setColorsBasedOnParkingType_objects`. The source ALSO carries parking-space polygons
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

/**
 * A BUILDING's class on the same scale, from the `p_eigenOprit` of the houses it contains — the field the
 * loader fills from the `private_parking` column of the project's Buildings sheet.
 *
 * `f_setColorsBasedOnParkingType_objects`, verbatim: a building holding at least one house WITHOUT a
 * driveway is public parking; a building whose houses all have one is private parking; a building with no
 * houses in it at all keeps the unknown colour. Note which way the dominance runs — ONE public-parking house
 * makes the whole building public, so this is not the "worst class wins" reduction the other categorical
 * overlays use, and it does not fall out of the class ORDER either. It lives here rather than at the call
 * site so there is one place that decides it.
 *
 * Returns null for "no house said anything" — painted as onbekend, never as a class. That is also the
 * answer for every building on a project without houses (a business park), where the sheet has no
 * `private_parking` to read: the layer then says nothing about buildings rather than inventing a class for
 * them, and its parking polygons carry what there is to know.
 */
export function parkingOrdinalOfBuilding(
    eigenOpritValues: readonly unknown[],
): number | null {
    let sawHouse = false
    let sawPublic = false
    for (const value of eigenOpritValues) {
        if (value == null) {
            continue
        } // not a house, or the row says nothing
        sawHouse = true
        if (value === false) {
            sawPublic = true
        }
    }
    if (!sawHouse) {
        return null
    }
    return PARKING_SPACE_TYPES.indexOf(sawPublic ? "PUBLIC" : "PRIVATE")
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

/** Is this overlay painted from categories rather than from a measured quantity? */
export function isCategorical(overlay: MapOverlay): boolean {
    return (
        overlay === "ENERGY_LABEL"
        || overlay === "PARKING_TYPE"
        || overlay === "CUSTOM"
    )
}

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
// literals: GRID_NEIGHBOURS gets its colour from overlayPalette.ts' QUAL_CYCLE, keyed on the same rank, in both
// readers (the map and the legend). The rank IS the identity of a loop; the colour is a rendering decision.

/** Honest counter for the session report: how many of the 8 enum values this frontend actually paints. */
export function servedOverlayCount(): { total: number; served: number } {
    return {
        total: OVERLAY_REGISTRY.length,
        served: OVERLAY_REGISTRY.filter((def) => def.served).length,
    }
}
