// The loose assets the map draws with a shape of their own: charging areas, solar farms, wind farms and
// batteries. MapView paints them with this table and builds their legend rows from it, so a legend swatch
// cannot promise a colour the map does not draw.

import type { GeoConnection, GeoGisObject, GeoResponse } from "lux-shared"
import type { LabelKey } from "../i18n/labels"
import type { DvToken } from "./overlayPalette"

/** In legend order. The names are the shape types `/geo` sends along with a connection. */
export const ASSET_TYPES = [
    "CHARGER",
    "SOLARFARM",
    "WINDFARM",
    "BATTERY",
    "ELECTROLYSER",
    "DIESEL_GEN",
    "METHANE_GEN",
    "FUEL_CELL",
    "DISTRICTHEATING",
] as const

export type AssetType = (typeof ASSET_TYPES)[number]

/** The fill colour per asset type. The values live in lux/dataviz-tokens.css. */
export const ASSET_TYPE_TOKENS: Readonly<Record<AssetType, DvToken>> = {
    CHARGER: "--dv-gis-charger",
    SOLARFARM: "--dv-gis-solarfarm",
    WINDFARM: "--dv-gis-windfarm",
    BATTERY: "--dv-gis-battery",
    ELECTROLYSER: "--dv-gis-electrolyser",
    DIESEL_GEN: "--dv-gis-diesel-gen",
    METHANE_GEN: "--dv-gis-methane-gen",
    FUEL_CELL: "--dv-gis-fuel-cell",
    DISTRICTHEATING: "--dv-gis-district-heating",
}

/** The outline colour of an asset type: a darker shade of its fill, so the shape reads on any map. */
export function assetLineToken(type: AssetType): DvToken {
    return `${ASSET_TYPE_TOKENS[type]}-line`
}

export const ASSET_TYPE_LABEL_KEYS: Readonly<Record<AssetType, LabelKey>> = {
    CHARGER: "map.legend.publicCharger",
    SOLARFARM: "customgc.add.solarpark",
    WINDFARM: "customgc.add.windpark",
    BATTERY: "customgc.add.battery",
    ELECTROLYSER: "asset.electrolyser",
    DIESEL_GEN: "asset.dieselGenerator",
    METHANE_GEN: "asset.methaneGenerator",
    FUEL_CELL: "asset.fuelCell",
    DISTRICTHEATING: "asset.districtHeating",
}

export function hasOwnShape(gisObject: GeoGisObject): boolean {
    return (gisObject.pointsArray?.length ?? 0) > 2
}

export function assetObjectsOf(geo: GeoResponse | null): GeoGisObject[] {
    return (geo?.gisObjectsArray ?? []).filter(
        (gisObject) =>
            (ASSET_TYPES as readonly string[]).includes(gisObject.type ?? "")
            && (hasOwnShape(gisObject) || gisObject.type === "CHARGER"),
    )
}

/** The connections of a `/geo` payload that the map draws as a loose asset: the right type, and a shape. A
 *  charging station needs no shape of its own: the map then draws it itself. */
export function assetConnectionsOf(geo: GeoResponse | null): GeoConnection[] {
    const connectionIds = new Set(assetObjectsOf(geo).flatMap((gisObject) => gisObject.gridConnectionIdsArray))
    return (geo?.connectionsArray ?? []).filter((conn) => connectionIds.has(String(conn.id)))
}
