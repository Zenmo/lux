import type { InputTab } from "lux-frontend"
import { control, ElectricitySliderIds, standardControl } from "lux-frontend"
import PvAmbitionControl from "../../components/PvAmbitionControl.svelte"

/**
 * Lay out the electricity tab by hand, one titled page per topic. Add a `label` to rename its button:
 *
 * ```ts
 * label: { nl: "Stroom", en: "Power" },
 * ```
 *
 * Put the demo's own ambition buttons on the rooftop page, above the two PV sliders they set.
 */
export const demoElectricityTab: InputTab = {
    id: "electricity",
    pages: [
        {
            label: { nl: "Zon op dak", en: "Rooftop solar" },
            controls: [
                control(
                    PvAmbitionControl,
                    {},
                    { sectionLabel: { nl: "SNELKEUZE", en: "QUICK PICK" } },
                ),
                standardControl(ElectricitySliderIds.HOUSEHOLD_ROOFTOP_PV_PCT),
                standardControl(ElectricitySliderIds.COMPANY_ROOFTOP_PV_PCT),
            ],
        },
        {
            label: { nl: "Woningen", en: "Homes" },
            controls: [
                standardControl(ElectricitySliderIds.HOUSEHOLD_BATTERIES_PCT),
                standardControl(
                    ElectricitySliderIds.HOUSEHOLD_ELECTRIC_COOKING_PCT,
                ),
                standardControl(ElectricitySliderIds.HOUSEHOLD_CURTAILMENT),
                standardControl(
                    ElectricitySliderIds.HOUSEHOLD_DEMAND_INCREASE_PCT,
                ),
            ],
        },
        {
            label: { nl: "Grootschalig", en: "Large scale" },
            controls: [
                standardControl(ElectricitySliderIds.LARGE_SCALE_PV_HA),
                standardControl(ElectricitySliderIds.LARGE_SCALE_WIND_MW),
                standardControl(ElectricitySliderIds.GRID_BATTERIES_MWH),
                standardControl(ElectricitySliderIds.GRID_CURTAILMENT),
            ],
        },
        {
            label: { nl: "Bedrijven", en: "Companies" },
            controls: [
                standardControl(
                    ElectricitySliderIds.COMPANY_DEMAND_REDUCTION_PCT,
                ),
                standardControl(ElectricitySliderIds.COMPANY_CURTAILMENT),
            ],
        },
    ],
}
