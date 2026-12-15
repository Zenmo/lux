// The "Kabels & lijnen" map layer: the engine's cables.

import type { GeoResponse } from "lux-shared"
import type { ExpressionSpecification, GeoJSONSource } from "maplibre-gl"
import NetTile from "../components/map/NetTile.svelte"
import { t, type LabelKey, type ProjectLabel } from "../i18n/labels"
import type { MapLayer, MapLayerLegendRow } from "../mapLayers"
import { uiRoot } from "../uiRoot"
import { zoomScaled } from "./zoomScale"

const SOURCE_ID = "net"
const LINE_LAYER_ID = "net-line"

// Medium and low voltage cables differ in colour and width. A pastel line vanishes on a pale map, so each
// kind has a deeper colour for those. The lines are thin on purpose: they cross every building.
interface CableKind {
    /** The cable `type` in /geo. */
    readonly type: string
    readonly labelKey: LabelKey
    readonly token: string
    readonly paleMapToken: string
    readonly width: number
}
/** Drawn top to bottom. The last kind is the fallback for an unknown type. */
const CABLE_KINDS: readonly CableKind[] = [
    {
        type: "MV_CABLE",
        labelKey: "map.legend.mvCable",
        token: "--dv-cable-mv",
        paleMapToken: "--dv-cable-mv-pale-map",
        width: 1.5,
    },
    {
        type: "LV_CABLE",
        labelKey: "map.legend.lvCable",
        token: "--dv-cable-lv",
        paleMapToken: "--dv-cable-lv-pale-map",
        width: 1.0,
    },
]

/** Both languages, so the text follows the language switch. */
function libraryLabel(key: LabelKey): ProjectLabel {
    return { nl: t(key, "nl"), en: t(key, "en") }
}

const tokenOf = (kind: CableKind, pale: boolean) =>
    pale ? kind.paleMapToken : kind.token

/** MapLibre can't read CSS variables. Grey means the token is missing. */
function resolveToken(name: string) {
    const value = getComputedStyle(uiRoot()).getPropertyValue(name).trim()
    return value || "#6b7280"
}

function cableMatch(valueOf: (kind: CableKind) => string | number) {
    const expression: any[] = ["match", ["get", "type"]]
    for (const kind of CABLE_KINDS.slice(0, -1)) {
        expression.push(kind.type, valueOf(kind))
    }
    expression.push(valueOf(CABLE_KINDS[CABLE_KINDS.length - 1]))
    return expression as ExpressionSpecification
}

const cableColor = (pale: boolean) =>
    cableMatch((kind) => resolveToken(tokenOf(kind, pale)))

/** A cable can come in several pieces. */
function cableFeatures(geo: GeoResponse | null): GeoJSON.FeatureCollection {
    return {
        type: "FeatureCollection",
        features: (geo?.cablesArray ?? []).map((cable) => ({
            type: "Feature",
            geometry: {
                type: "MultiLineString",
                // /geo gives each point as [lat, lon]; GeoJSON wants [lon, lat].
                coordinates: cable.linesArray.map((line) =>
                    line.map(([lat, lon]) => [lon, lat]),
                ),
            },
            properties: { id: cable.id, type: cable.type ?? "" },
        })),
    }
}

/** Only the kinds in the area, low voltage first. */
function legendRows(
    geo: GeoResponse | null,
    pale: boolean,
): MapLayerLegendRow[] {
    const typesInArea = new Set(
        (geo?.cablesArray ?? []).map((cable) => cable.type),
    )
    return CABLE_KINDS.filter((kind) => typesInArea.has(kind.type))
        .reverse()
        .map((kind) => ({
            label: libraryLabel(kind.labelKey),
            shape: "line",
            color: `var(${tokenOf(kind, pale)})`,
        }))
}

export const netLayer: MapLayer = {
    id: "net",
    label: libraryLabel("app.layers.netLines"),
    tile: NetTile,
    addToMap: (map, context) => {
        map.addSource(SOURCE_ID, {
            type: "geojson",
            data: cableFeatures(context.geo()),
        })
        // On top, the cables would cut through every shape.
        context.addLayer(
            {
                id: LINE_LAYER_ID,
                type: "line",
                source: SOURCE_ID,
                layout: {
                    "line-cap": "round",
                    "line-join": "round",
                    "line-sort-key": cableMatch(
                        (kind) =>
                            CABLE_KINDS.length - CABLE_KINDS.indexOf(kind),
                    ),
                },
                paint: {
                    "line-color": cableColor(context.paleBasemap()),
                    "line-width": zoomScaled(cableMatch((kind) => kind.width)),
                    "line-opacity": 0.9,
                },
            },
            "bottom",
        )
        context.setLegend(legendRows(context.geo(), context.paleBasemap()))

        context.onGeoChange((geo) => {
            map.getSource<GeoJSONSource>(SOURCE_ID)?.setData(cableFeatures(geo))
            context.setLegend(legendRows(geo, context.paleBasemap()))
        })
        context.onBasemapChange((pale) => {
            map.setPaintProperty(LINE_LAYER_ID, "line-color", cableColor(pale))
            context.setLegend(legendRows(context.geo(), pale))
        })

        return () => {
            if (map.getLayer(LINE_LAYER_ID)) {
                map.removeLayer(LINE_LAYER_ID)
            }
            if (map.getSource(SOURCE_ID)) {
                map.removeSource(SOURCE_ID)
            }
        }
    },
}
