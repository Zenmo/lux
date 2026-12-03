// Some companies keep their data to themselves: a public version, for one, only shows a company from the
// survey if it agreed to share its data. `/geo` says per building, asset, station and connection whether its
// figures may be shown, and the server applies the rule: a company like that only ever counts in a total of
// enough connections, and the server sets how many. What may not be shown is never selected on its own. A
// click on it selects the whole area, as a click on an empty spot does, and the map draws it see-through with
// a dashed outline.
//
// This module reads those marks once, for the clicks (App) and for the map (MapView).

import type { GeoResponse } from "lux-shared"

export type HiddenData = {
    /** Buildings and loose assets, by the id a map click carries for them (its `pandid`). */
    readonly shapes: ReadonlySet<string>
    readonly nodes: ReadonlySet<string>
    readonly connections: ReadonlySet<string>
}

/** What `/geo` marks as hidden. The model can hold a building twice; it is hidden if either copy is. */
export function hiddenDataOf(geo: GeoResponse | null | undefined): HiddenData {
    const shapes = new Set<string>()
    for (const building of geo?.buildingsArray ?? []) {
        if (!building.dataAccessible && building.id) {
            shapes.add(String(building.id))
        }
    }
    for (const gisObject of geo?.gisObjectsArray ?? []) {
        if (!gisObject.dataAccessible && gisObject.id) {
            shapes.add(String(gisObject.id))
        }
    }
    const nodes = new Set<string>()
    for (const node of geo?.gridNodesArray ?? []) {
        if (!node.dataAccessible && node.id) {
            nodes.add(String(node.id))
        }
    }
    const connections = new Set<string>()
    for (const connection of geo?.connectionsArray ?? []) {
        if (!connection.dataAccessible && connection.id) {
            connections.add(String(connection.id))
        }
    }
    return { shapes, nodes, connections }
}
