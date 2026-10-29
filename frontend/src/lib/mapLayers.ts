// The Kaartlagen strip as data: which layers a project offers over the map, and in what order.
//
// This is the counterpart of overlays.ts, which does the same for the Gebouwlagen strip. The two strips are
// different things: a building overlay colours the buildings and only one can be on at a time, while a map
// layer draws something extra over the map and any number can be on together.
//
// All five layers below exist: MapView draws them and the demo ships their data. Only the first two have a
// tile in the strip. The other three are marked `hasTile: false`, so this file leaves them out rather than
// offering a tile that does not exist.

import type { LabelKey } from "./i18n/labels"

export const MAP_LAYER_IDS = [
    "net",
    "congestion",
    "congestionTennet",
    "chargers",
    "outages",
    "feeders",
] as const

export type MapLayerId = (typeof MAP_LAYER_IDS)[number]

export interface MapLayerDef {
    readonly id: MapLayerId
    /** Tile tooltip and full name. */
    readonly labelKey: LabelKey
    /** Shorter name for under the picture, when the full one does not fit. Defaults to [labelKey]. */
    readonly shortLabelKey?: LabelKey
    /**
     * Does the strip have a tile for this layer? A layer without one is left out: a tile is a picture of
     * what the layer draws, and there is nothing to show without it.
     */
    readonly hasTile: boolean
    /**
     * The layer carries a sub-choice, shown as a row of options under its tile while it is on. Only read
     * for a layer that has a tile, so it can describe one that is not offered yet.
     */
    readonly choice: "congestionDirection" | "feederLevel" | null
}

export const MAP_LAYER_REGISTRY: readonly MapLayerDef[] = [
    {
        id: "net",
        labelKey: "app.layers.netLines",
        hasTile: true,
        choice: null,
    },
    // The congestion map at two grid levels: the regional feeding areas (HS/MS) and the TenneT station areas
    // (HS/HS). A TenneT area holds several feeding areas, so the two are one choice: switching one on switches
    // the other off (App). Only the region model has the TenneT level; a project lists it to offer it.
    {
        id: "congestion",
        labelKey: "app.layers.congestion",
        shortLabelKey: "app.layers.congestionShort",
        hasTile: true,
        choice: "congestionDirection",
    },
    {
        id: "congestionTennet",
        labelKey: "app.layers.congestionTennet",
        shortLabelKey: "app.layers.congestionTennetShort",
        hasTile: true,
        choice: "congestionDirection",
    },
    {
        id: "chargers",
        labelKey: "app.layers.publicChargers",
        hasTile: false,
        choice: null,
    },
    {
        id: "outages",
        labelKey: "app.layers.outages",
        hasTile: false,
        choice: null,
    },
    {
        id: "feeders",
        labelKey: "app.layers.feeders",
        hasTile: false,
        choice: "feederLevel",
    },
]

const byId: ReadonlyMap<MapLayerId, MapLayerDef> = new Map(
    MAP_LAYER_REGISTRY.map((def) => [def.id, def]),
)

/** The layers a project gets without saying anything: the two the strip has always shown. */
export const defaultMapLayers: readonly MapLayerId[] = ["net", "congestion"]

/** The layers a project asked for, in its own order, with anything the strip cannot draw left out. */
export function resolveMapLayers(
    asked: readonly MapLayerId[] = defaultMapLayers,
): readonly MapLayerDef[] {
    const seen = new Set<MapLayerId>()
    const out: MapLayerDef[] = []
    for (const id of asked) {
        const def = byId.get(id)
        if (!def) {
            console.error(`mapLayers: "${id}" is not a map layer`)
            continue
        }
        if (seen.has(id)) {
            continue
        }
        seen.add(id)
        // overlays.ts renders a listed-but-unavailable entry disabled with its reason. Here there is no
        // tile to render at all, so the layer is dropped instead.
        if (!def.hasTile) {
            console.warn(
                `mapLayers: "${id}" has no tile in the strip, so it is not offered.`,
            )
            continue
        }
        out.push(def)
    }
    return out
}
