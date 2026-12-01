// A building layer decides what each building looks like on the map, and what the legend says about it.
// The strip in the map's layers panel offers one tile per layer, and one layer is on at a time.

import { t } from "./i18n/labels"
import type { LabelKey, ProjectLabel } from "./i18n/labels"
import { overlayVar } from "./map/overlayPalette"
import {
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
    /** Set it when the layer reads `consumed_MWh`, so the tile waits for a year run. */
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

/** A library layer that puts each building in one of a fixed set of classes. */
function categoricalLayer(
    id: MapOverlay,
    valueOf: (building: OverlayBuilding) => unknown,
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
            })),
        visualize: (building) => {
            const ordinal = ordinalOf(id, valueOf(building))
            return ordinal == null
                ? null
                : { type: "color", color: overlayVar(id, ordinal + 1) }
        },
    }
}

// The other library layers also colour transformers, loose assets or areas, which this interface can't
// describe yet. App paints those itself.
const LIBRARY_BUILDING_LAYERS: ReadonlyMap<string, BuildingLayer> = new Map(
    [
        categoricalLayer("ENERGY_LABEL", (building) => building.energyLabel),
        categoricalLayer("CUSTOM", (building) => building.buildYear),
        // The parking areas take the same classes. MapView colours those from the map data.
        categoricalLayer("PARKING_TYPE", (building) => building.parkingType),
    ].map((layer) => [layer.id, layer]),
)

/** The library layer with this id, or undefined when that layer is painted by App itself. */
export function libraryBuildingLayer(id: string): BuildingLayer | undefined {
    return LIBRARY_BUILDING_LAYERS.get(id)
}
