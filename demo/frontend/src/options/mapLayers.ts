import type {MapLayerEntry, OptionContext} from "lux-frontend"
import {defaultMapLayers} from "lux-frontend"
import {chargingPowerLayer} from "../components/chargingPowerLayer"

export const demoMapLayers = ({
    dataset,
}: OptionContext): readonly MapLayerEntry[] => {
    switch (dataset) {
        // There's no chargers file for the region.
        case "Demo_Regio":
            return defaultMapLayers
        default:
            return [...defaultMapLayers, chargingPowerLayer]
    }
}