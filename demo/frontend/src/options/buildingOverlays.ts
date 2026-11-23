import type { BuildingOverlayEntry, OptionContext } from "lux-frontend"
import { defaultBuildingOverlays } from "lux-frontend"
import { heatPumpReadiness } from "../components/heatPumpReadiness"

export const demoBuildingOverlays = ({
    dataset,
}: OptionContext): readonly BuildingOverlayEntry[] => {
    switch (dataset) {
        // Only the neighbourhood's homes carry the driveway field the parking colouring reads.
        case "Demo_Woonwijk":
            return [
                ...defaultBuildingOverlays,
                "PARKING_TYPE",
                heatPumpReadiness,
            ]
        case "Demo_Bedrijventerrein":
            return defaultBuildingOverlays
        case "Demo_Regio":
            return [...defaultBuildingOverlays, "SELF_CONSUMPTION", "GRID_IMPACT", "HEAT_GRID"]
        default:
            return defaultBuildingOverlays
    }
}
