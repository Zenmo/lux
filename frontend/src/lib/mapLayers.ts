// The layers in the Kaartlagen strip. Unlike the building colourings in overlays.ts, a map layer draws
// something extra over the map, and several can be on at once.
//
// The cables are a `MapLayer`, like a project's own layer. MapView draws the rest itself.

import type { GeoResponse } from "lux-shared"
import type {
    AddLayerObject,
    MapGeoJSONFeature,
    Map as MaplibreMap,
} from "maplibre-gl"
import type { Component } from "svelte"
import type { LabelKey, ProjectLabel } from "./i18n/labels"
import type { LuxContext } from "./luxContext"
import type { MapLegendRow } from "./map/mapChrome.svelte.js"
import { netLayer } from "./map/netLayer"
import type { LayerInfo } from "./overlays"

export const MAP_LAYER_IDS = [
    "net",
    "congestion",
    "chargers",
    "outages",
    "feeders",
] as const

export type MapLayerId = (typeof MAP_LAYER_IDS)[number]

export type CapacitySource = "totaal" | "tennet" | "rnb"

export type CapacityDirection = "afname" | "opwek"

export interface MapLayerDef {
    readonly id: MapLayerId
    /** Full name. */
    readonly labelKey: LabelKey
    /**
     * Shorter name for under the picture and on hover, when the full one does not fit. Defaults to
     * [labelKey].
     */
    readonly shortLabelKey?: LabelKey
    /** What the ⓘ next to this layer's group in the map legend says. Absent = no ⓘ. */
    readonly info?: LayerInfo
    /** A layer without a tile isn't offered in the strip. */
    readonly hasTile: boolean
    /** The options shown under the tile while the layer is on. */
    readonly choice: "congestionDirection" | "feederLevel" | null
}

export const MAP_LAYER_REGISTRY: readonly MapLayerDef[] = [
    {
        id: "congestion",
        labelKey: "app.layers.congestion",
        shortLabelKey: "app.layers.congestionShort",
        info: {
            what: "mapLegend.info.capacity.what",
            read: "mapLegend.info.capacity.read",
        },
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

/**
 * A layer over the map, with a tile in the Kaartlagen strip. A project can add its own.
 *
 * Switching it on calls [addToMap]. Switching it off, or opening another dataset, calls the function
 * [addToMap] returned.
 */
export interface MapLayer {
    /** Must not clash with any other layer id, the library's included. */
    readonly id: string
    readonly label: ProjectLabel
    /** Shown under the tile if [label] is too long. */
    readonly shortLabel?: ProjectLabel
    /** The tile's picture: an `<svg>` at 100% width and height. Left out, the tile shows an empty map. */
    readonly tile?: Component
    /** The legend while the layer is on. Change it with `context.setLegend`. */
    readonly legend?: readonly MapLayerLegendRow[]
    /** Return a function that removes everything it added. */
    readonly addToMap: (
        map: MaplibreMap,
        context: MapLayerContext,
    ) => () => void
}

/** [color] can be any CSS colour, including `var(--my-token)`. */
export interface MapLayerLegendRow {
    readonly label: ProjectLabel
    readonly color: string
    readonly shape?: MapLegendRow["shape"]
}

/** Helpers the library gives a layer while it is on the map. */
export interface MapLayerContext {
    /** What the app shows right now. */
    readonly current: () => LuxContext
    /**
     * Use this instead of `map.addLayer`, which would cover the transformers and the selection.
     *
     * `"top"`: above the buildings, below the selection and the transformers.
     * `"bottom"`: right above the basemap, under everything else. Good for lines across the whole area.
     */
    readonly addLayer: (
        layer: AddLayerObject,
        position?: "top" | "bottom",
    ) => void
    /** For example once the layer's data has loaded. */
    readonly setLegend: (rows: readonly MapLayerLegendRow[]) => void
    /** The open area's buildings, connections, grid nodes and cables. Null while loading. */
    readonly geo: () => GeoResponse | null
    /** For example when a scenario switches a connection off. */
    readonly onGeoChange: (
        listener: (geo: GeoResponse | null) => void,
    ) => () => void
    /** A light basemap needs deeper colours for thin lines. */
    readonly paleBasemap: () => boolean
    /** Also called when the theme changes. */
    readonly onBasemapChange: (listener: (pale: boolean) => void) => () => void
    /** For example after a year run or a new selection. */
    readonly onResultsChange: (
        listener: (context: LuxContext) => void,
    ) => () => void
    /**
     * Use this instead of `map.on("click")`. The app gives each click to the smallest shape under the
     * pointer only, so clicking your shape doesn't also select the building below it.
     */
    readonly onFeatureClick: (
        layerId: string,
        handler: (feature: MapGeoJSONFeature) => void,
    ) => void
}

/** A library layer id, or a project's own layer. */
export type MapLayerEntry = MapLayerId | MapLayer

/** One tile in the Kaartlagen strip. */
export type OfferedMapLayer = MapLayerDef | MapLayer

export function isMapLayer(
    layer: MapLayerEntry | OfferedMapLayer,
): layer is MapLayer {
    return typeof layer === "object" && "addToMap" in layer
}

/** Library layers that are a [MapLayer]. */
const LIBRARY_MAP_LAYERS: ReadonlyMap<string, MapLayer> = new Map([
    [netLayer.id, netLayer],
])

const byId: ReadonlyMap<string, MapLayerDef> = new Map(
    MAP_LAYER_REGISTRY.map((def) => [def.id, def]),
)

/** The ⓘ texts of the library's own [MapLayer]s. */
const LIBRARY_MAP_LAYER_INFO: ReadonlyMap<string, LayerInfo> = new Map([
    [
        netLayer.id,
        { what: "mapLegend.info.net.what", read: "mapLegend.info.net.read" },
    ],
])

/** What the ⓘ next to a layer's group in the map legend says, when the layer has one. */
export function mapLayerInfo(id: string): LayerInfo | undefined {
    return byId.get(id)?.info ?? LIBRARY_MAP_LAYER_INFO.get(id)
}

/** What a project gets if it doesn't set `mapLayers`. */
export const defaultMapLayers: readonly MapLayerId[] = ["net", "congestion"]

/** The layers a project asked for, in its order, minus any the strip can't show. */
export function resolveMapLayers(
    asked: readonly MapLayerEntry[] = defaultMapLayers,
): readonly OfferedMapLayer[] {
    const seen = new Set<string>()
    const out: OfferedMapLayer[] = []
    for (const entry of asked) {
        if (isMapLayer(entry)) {
            // A clashing id could hide a library layer.
            if (
                seen.has(entry.id)
                || byId.has(entry.id)
                || LIBRARY_MAP_LAYERS.has(entry.id)
            ) {
                console.error(
                    `mapLayers: layer id "${entry.id}" is already in use`,
                )
                continue
            }
            seen.add(entry.id)
            out.push(entry)
            continue
        }
        if (seen.has(entry)) {
            continue
        }
        const libraryLayer = LIBRARY_MAP_LAYERS.get(entry)
        if (libraryLayer) {
            seen.add(entry)
            out.push(libraryLayer)
            continue
        }
        const def = byId.get(entry)
        if (!def) {
            console.error(`mapLayers: "${entry}" is not a map layer`)
            continue
        }
        seen.add(entry)
        if (!def.hasTile) {
            console.warn(
                `mapLayers: "${entry}" has no tile in the strip, so it is not offered.`,
            )
            continue
        }
        out.push(def)
    }
    return out
}
