import type { InputTab } from "lux-frontend"
import { HeatSliderIds, standardControl } from "lux-frontend"

export const demoHeatTab: InputTab = {
    id: "warmte",
    pages: [
        {
            label: { nl: "Woningen", en: "Homes" },
            controls: [
                standardControl(HeatSliderIds.HOUSEHOLD_GAS_BURNER_PCT),
                standardControl(HeatSliderIds.HOUSEHOLD_HEAT_PUMP_PCT),
                standardControl(HeatSliderIds.HOUSEHOLD_HYBRID_HEATPUMP_PCT),
                standardControl(HeatSliderIds.HOUSEHOLD_HT_DISTRICT_HEATING),
                standardControl(HeatSliderIds.HOUSEHOLD_LT_DISTRICT_HEATING),
                standardControl(HeatSliderIds.HOUSEHOLD_AIRCO_PCT),
                standardControl(HeatSliderIds.HOUSEHOLD_INSULATION_PCT),
            ],
        },
        {
            label: { nl: "Bedrijven", en: "Companies" },
            controls: [
                standardControl(HeatSliderIds.COMPANY_GAS_BURNER_PCT),
                standardControl(HeatSliderIds.COMPANY_HEAT_PUMP_PCT),
                standardControl(HeatSliderIds.COMPANY_HYBRID_HEATPUMP_PCT),
                standardControl(HeatSliderIds.COMPANY_DISTRICT_HEATING_PCT),
                standardControl(
                    HeatSliderIds.COMPANY_HEAT_DEMAND_REDUCTION_PCT,
                ),
            ],
        },
    ],
}
