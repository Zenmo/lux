import type { InputTab, OptionContext } from "lux-frontend"
import { presetTab } from "lux-frontend"
import { demoElectricityTab } from "./electricity"
import { demoHeatTab } from "./heat"

export const demoInputTabs = ({
    dataset,
}: OptionContext): readonly InputTab[] => {
    switch (dataset) {
        case "Demo_Woonwijk":
            // The demo has no layout of its own for mobility, so keep the preset one.
            // A tab left out of this list is hidden.
            return [demoElectricityTab, demoHeatTab, presetTab("mobility")]
        // The HOUSEHOLD_* sliders in electricity.ts only exist for a dataset with houses (ElectricityInputs.java),
        // and the businesspark has only companies — so it keeps the preset tabs.
        case "Demo_Bedrijventerrein":
            return []
        default:
            return []
    }
}