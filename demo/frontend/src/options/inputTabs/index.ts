import type { InputTab, OptionContext } from "lux-frontend"
import { demoElectricityTab } from "./electricity"
import { demoHeatTab } from "./heat"

export const demoInputTabs = ({
    dataset,
}: OptionContext): readonly InputTab[] => {
    switch (dataset) {
        case "Demo_Woonwijk":
            return [demoElectricityTab, demoHeatTab]
        // The HOUSEHOLD_* sliders in electricity.ts only exist for a dataset with houses (ElectricityInputs.java),
        // and the businesspark has only companies — so it keeps the catalog's own tabs.
        case "Demo_Bedrijventerrein":
            return []
        default:
            return []
    }
}
