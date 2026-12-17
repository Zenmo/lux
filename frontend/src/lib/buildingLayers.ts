// A building layer decides what each building looks like on the map, and what the legend says about it.
// The strip in the map's layers panel offers one tile per layer, and one layer is on at a time.

import { t } from "./i18n/labels"
import type { LabelKey, ProjectLabel } from "./i18n/labels"
import { overlayOwnLineVar, overlayVar } from "./map/overlayPalette"
import {
    bucketOf,
    bucketsFor,
    ordinalOf,
    overlayDef,
    type MapOverlay,
    type OverlayBuilding,
} from "./overlays"

/**
 * What a layer shows on one building. Only a colour for now; a bar or a pie chart over the building can
 * become another `type` later.
 */
export type BuildingVisualization = {
    readonly type: "color"
    /** A hex colour, `rgb()`, `hsl()`, a colour name, or `var(--my-token)` holding one of those. */
    readonly color: string
}

/** One row in the map legend. */
export interface LegendItem {
    readonly label: ProjectLabel
    /** Written the same way as [BuildingVisualization.color]. */
    readonly color: string
    /**
     * The outline of the row's buildings and of its square in the legend. Left out, the outline takes [color].
     * Give one when [color] is close to the map's own colour, such as white.
     */
    readonly outline?: string
}

/**
 * A building colouring. The library's own colourings are built on it, and a project can add its own by
 * putting one in `buildingOverlays`.
 */
export interface BuildingLayer {
    /** Must differ from every other colouring id in the strip, the library's included. */
    readonly id: string
    readonly label: ProjectLabel
    /**
     * Shown behind the ⓘ next to this layer in the map legend. Say what the colours mean and where they come
     * from. Hovering the tile shows only the label.
     */
    readonly note?: ProjectLabel
    /** Set it when the layer reads `consumed_MWh` or `selfConsumption_fr`, so the tile waits for a year run. */
    readonly needsYearRun?: boolean
    /**
     * The legend rows, in order. Gets every building, so a scale can fit the values that are there. The
     * list is empty before the buildings load, and when the strip draws the tile's picture.
     *
     * A building whose colour matches a row is counted in that row and gets the row's hatch pattern, so
     * the colour isn't the only clue. A building with any other colour is painted in that colour as it is.
     * That is how a smooth scale works: give a few rows as stops and colour each building in between.
     */
    readonly legendItems: (
        buildings: readonly OverlayBuilding[],
    ) => readonly LegendItem[]
    /** Return null when the layer has nothing to say about this building. It is then painted as unknown. */
    readonly visualize: (
        building: OverlayBuilding,
    ) => BuildingVisualization | null
}

/** A library string as a label, so a library layer's text still follows the language switch. */
function libraryLabel(key: LabelKey): ProjectLabel {
    return { nl: t(key, "nl"), en: t(key, "en") }
}

/**
 * A library layer that puts each building in one of the classes from `bucketsFor(id)`. `rankOf` returns the
 * class's rank, or null when the building has no value.
 */
function classLayer(
    id: MapOverlay,
    rankOf: (building: OverlayBuilding) => number | null | undefined,
): BuildingLayer {
    const def = overlayDef(id)
    return {
        id,
        label: libraryLabel(def.labelKey),
        // No `note`: the legend explains a library layer with its own texts, from `def.info`.
        needsYearRun: def.requiresResults,
        legendItems: () =>
            bucketsFor(id).map((bucket) => ({
                label: bucket.label,
                color: overlayVar(id, bucket.rank),
                outline: overlayOwnLineVar(id, bucket.rank),
            })),
        visualize: (building) => {
            const rank = rankOf(building)
            return rank == null
                ? null
                : { type: "color", color: overlayVar(id, rank) }
        },
    }
}

/** A library layer whose classes are a fixed list of values, such as the energy labels. */
function categoricalLayer(
    id: MapOverlay,
    valueOf: (building: OverlayBuilding) => unknown,
): BuildingLayer {
    return classLayer(id, (building) => {
        const ordinal = ordinalOf(id, valueOf(building))
        return ordinal == null ? null : ordinal + 1
    })
}

/** A library layer whose classes are ranges of a number. */
function rangeLayer(
    id: MapOverlay,
    valueOf: (building: OverlayBuilding) => number | null,
): BuildingLayer {
    const buckets = bucketsFor(id)
    return classLayer(
        id,
        (building) => bucketOf(valueOf(building), buckets)?.rank,
    )
}

/** The share of its own production a building uses. A building that produces nothing gets the first class. */
function selfConsumptionLayer(): BuildingLayer {
    const buckets = bucketsFor("SELF_CONSUMPTION")
    return classLayer("SELF_CONSUMPTION", (building) => {
        // The server sends a consumption for every building once a year run has finished.
        if (building.consumed_MWh == null) {
            return null
        }
        if (building.selfConsumption_fr == null) {
            return buckets[0].rank
        }
        return bucketOf(building.selfConsumption_fr, buckets)?.rank
    })
}

// The other library layers also colour transformers or areas, which this interface can't describe yet. App
// paints those itself.
const LIBRARY_BUILDING_LAYERS: ReadonlyMap<string, BuildingLayer> = new Map(
    [
        rangeLayer(
            "ELECTRICITY_CONSUMPTION",
            (building) => building.consumed_MWh,
        ),
        rangeLayer("PV_PRODUCTION", (building) => building.installedPvPower_kW),
        selfConsumptionLayer(),
        categoricalLayer("ENERGY_LABEL", (building) => building.energyLabel),
        categoricalLayer("HEATING_TYPE", (building) => building.heatingType),
        categoricalLayer("HEAT_STRATEGY", (building) => building.heatStrategy),
        categoricalLayer("CUSTOM", (building) => building.buildYear),
        // The parking areas take the same classes. MapView colours those from the map data.
        categoricalLayer("PARKING_TYPE", (building) => building.parkingType),
    ].map((layer) => [layer.id, layer]),
)

/** The library layer with this id, or undefined when that layer is painted by App itself. */
export function libraryBuildingLayer(id: string): BuildingLayer | undefined {
    return LIBRARY_BUILDING_LAYERS.get(id)
}
