import type { MapOverlay, OptionContext } from "lux-frontend"
import { defaultBuildingOverlays } from "lux-frontend"

export const demoBuildingOverlays = ({
    dataset,
}: OptionContext): readonly MapOverlay[] => {
    switch (dataset) {
        // Only the neighbourhood's homes carry the driveway field the parking colouring reads.
        case "Demo_Woonwijk":
            return [...defaultBuildingOverlays, "PARKING_TYPE"]
        case "Demo_Bedrijventerrein":
            return defaultBuildingOverlays
        case "Demo_Regio":
            return [...defaultBuildingOverlays, "SELF_CONSUMPTION", "GRID_IMPACT", "HEAT_GRID"]
        default:
            return defaultBuildingOverlays
    }
}
