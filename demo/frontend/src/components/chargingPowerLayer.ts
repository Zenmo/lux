import {type MapLayer, resolveAssetUrl} from "lux-frontend"
import ChargingPowerTile from "./ChargingPowerTile.svelte"

// Use one colour for the map and the legend. MapLibre can't read CSS variables.
const CHARGER_COLOR = "#14b8a6"

/** Public chargers. A bigger circle means more power. Click one to zoom in. */
export const chargingPowerLayer: MapLayer = {
    id: "chargingPower",
    label: {nl: "Laadvermogen", en: "Charging power"},
    tile: ChargingPowerTile,
    addToMap: (map, context) => {
        const sourceId = "demo-charging-power"
        const layerId = "demo-charging-power-circles"
        let switchedOff = false

        // Each demo area has its own file of public chargers.
        const {dataset} = context.current()
        fetch(resolveAssetUrl(`data/${dataset}.chargers.geojson`))
            .then((response) => (response.ok ? response.json() : null))
            .then((chargers) => {
                if (!chargers || switchedOff) {
                    return
                }
                map.addSource(sourceId, {type: "geojson", data: chargers})
                context.addLayer({
                    id: layerId,
                    type: "circle",
                    source: sourceId,
                    paint: {
                        "circle-color": CHARGER_COLOR,
                        "circle-opacity": 0.85,
                        "circle-stroke-color": "#ffffff",
                        "circle-stroke-width": 1,
                        // `totkw` is the total power of all plugs on the charger.
                        "circle-radius": [
                            "interpolate",
                            ["linear"],
                            ["get", "totkw"],
                            0,
                            4,
                            300,
                            16,
                        ],
                    },
                })
                // Not before, or the legend would show chargers the map can't.
                context.setLegend([
                    {
                        label: {nl: "Openbare laadpaal", en: "Public charger"},
                        color: CHARGER_COLOR,
                        shape: "dot",
                    },
                ])
            })
            .catch((error) =>
                console.error("chargingPower: loading chargers failed", error),
            )

        context.onFeatureClick(layerId, (feature) => {
            if (feature.geometry.type === "Point") {
                const [longitude, latitude] = feature.geometry.coordinates
                map.easeTo({
                    center: [longitude, latitude],
                    zoom: Math.max(map.getZoom(), 17),
                })
            }
        })

        return () => {
            switchedOff = true
            if (map.getLayer(layerId)) {
                map.removeLayer(layerId)
            }
            if (map.getSource(sourceId)) {
                map.removeSource(sourceId)
            }
        }
    },
}