// THE CONGESTION LAYER FROM THE MODEL'S OWN GRID NODES. The layer was built for a static
// `data/<dataset>.congestie.geojson` (the demos still ship one); a project without that file used to get an empty
// layer. The region model gives its grid nodes the national capacity map (`GeoGridNode.capacityMap`), and this
// turns those into the same features, with the same property names the layer and its readout already read:
//
//   vg, naam, rnb, jaar        id, name, operator, year of the numbers
//   afname, opwek              the map's colour code per direction: -1 unknown, 0..3 transparent..red
//   cap_*, ben_*, wacht_*      available, required and queued capacity in MW (_af offtake, _op feed-in)
//
// plus what tells the two grid levels apart:
//
//   niveau                     "RNB" for a regional feeding area (MV), "TenneT" for a TenneT station area (HV)
//   ntype, kv                  the node type code (HVMV/HVHV) and the voltage, where known
//   cgeb_af, cgeb_op           a TenneT station's congestion areas: its capacity is that whole area's
//
// The two levels overlap -- every TenneT area holds several feeding areas -- so the map fills the feeding areas
// and draws the TenneT areas as an outline only (MapView, `congestie-tennet`).

import type { GeoResponse } from "lux-shared"

type Ring = number[][]
type MultiPolygonCoords = Ring[][]

/**
 * A WKT POLYGON or MULTIPOLYGON as GeoJSON MultiPolygon coordinates. WKT and GeoJSON both write "lon lat", so the
 * pairs pass through as they are. Null for anything else or anything unreadable.
 */
export function wktToMultiPolygon(wkt: string | null | undefined): MultiPolygonCoords | null {
    if (!wkt) {
        return null
    }
    const text = wkt.trim()
    const multi = /^MULTIPOLYGON\s*\(/i.test(text)
    if (!multi && !/^POLYGON\s*\(/i.test(text)) {
        return null
    }
    const body = text.slice(text.indexOf("(") + 1, text.lastIndexOf(")"))
    // A polygon is "((ring), (hole))"; in a multipolygon they are separated by "), (" at depth one.
    const polygons = multi ? splitTopLevel(body) : [`(${body})`]
    const coords: MultiPolygonCoords = []
    for (const polygon of polygons) {
        const rings = splitTopLevel(polygon.trim().slice(1, -1)).map(parseRing)
        if (rings.length && rings[0].length >= 4) {
            coords.push(rings.filter((ring) => ring.length >= 4))
        }
    }
    return coords.length ? coords : null
}

/** "(a), (b)" -> ["(a)", "(b)"], splitting only on the commas between the outer brackets. */
function splitTopLevel(text: string): string[] {
    const parts: string[] = []
    let depth = 0
    let start = 0
    for (let i = 0; i < text.length; i++) {
        const c = text[i]
        if (c === "(") {
            depth++
        } else if (c === ")") {
            depth--
        } else if (c === "," && depth === 0) {
            parts.push(text.slice(start, i).trim())
            start = i + 1
        }
    }
    parts.push(text.slice(start).trim())
    return parts.filter((part) => part.length > 0)
}

function parseRing(ring: string): Ring {
    return ring
        .replace(/[()]/g, "")
        .split(",")
        .map((pair) => pair.trim().split(/\s+/).map(Number))
        .filter((pt) => pt.length >= 2 && Number.isFinite(pt[0]) && Number.isFinite(pt[1]))
        .map(([lon, lat]) => [lon, lat])
}

const mw = (kw: number | null | undefined) => (kw == null ? null : kw / 1000)

/**
 * The congestion layer's features for every grid node that has a capacity map and a service area. Null when no
 * node has one, so App can tell "this project has no capacity map" from "an empty one".
 */
export function capacityMapFC(geo: GeoResponse | null): { type: "FeatureCollection"; features: any[] } | null {
    const features: any[] = []
    for (const node of geo?.gridNodesArray ?? []) {
        const map = node.capacityMap
        const coordinates = wktToMultiPolygon(map?.serviceAreaWkt)
        if (!map || !coordinates) {
            continue
        }
        const tennet = map.operator === "TenneT" || node.type === "HVHV"
        features.push({
            type: "Feature",
            geometry: { type: "MultiPolygon", coordinates },
            properties: {
                vg: node.id,
                naam: map.name ?? node.id,
                rnb: map.operator,
                jaar: map.forecastYear,
                afname: map.colorCodeDelivery ?? -1,
                opwek: map.colorCodeFeedIn ?? -1,
                cap_af: mw(map.capacityDelivery_kW),
                ben_af: mw(map.requiredCapacityDelivery_kW),
                wacht_af: mw(map.queueDelivery_kW),
                cap_op: mw(map.capacityFeedIn_kW),
                ben_op: mw(map.requiredCapacityFeedIn_kW),
                wacht_op: mw(map.queueFeedIn_kW),
                niveau: tennet ? "TenneT" : "RNB",
                ntype: node.type,
                kv: map.voltage_kV,
                cgeb_af: map.congestionAreaDelivery,
                cgeb_op: map.congestionAreaFeedIn,
            },
        })
    }
    return features.length ? { type: "FeatureCollection", features } : null
}
