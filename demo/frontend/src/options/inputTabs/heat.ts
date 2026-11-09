import type { InputTab } from "lux-frontend"
import { standardControl } from "lux-frontend"

export const demoHeatTab: InputTab = {
    id: "warmte",
    label: { nl: "Demo Warmte", en: "Demo Heat" },
    pages: [
        {
            label: { nl: "Woningen", en: "Homes" },
            controls: [
                standardControl("household_gas_burner_pct"),
                standardControl("household_heat_pump_pct"),
                standardControl("household_hybrid_heatpump_pct"),
                standardControl("household_ht_district_heating"),
                standardControl("household_lt_district_heating"),
                standardControl("household_airco_pct"),
                standardControl("household_insulation_pct"),
            ],
        },
        {
            label: { nl: "Bedrijven", en: "Companies" },
            controls: [
                standardControl("company_gas_burner_pct"),
                standardControl("company_heat_pump_pct"),
                standardControl("company_hybrid_heatpump_pct"),
                standardControl("company_district_heating_pct"),
                standardControl("company_heat_demand_reduction_pct"),
            ],
        },
    ],
}
