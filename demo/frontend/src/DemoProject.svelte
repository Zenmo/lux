<script lang="ts">
    import type {InputTab} from "lux-frontend"
    import {App, ElectricitySliderIds} from "lux-frontend"
    import DemoLogo from "./DemoLogo.svelte"

    // Household-only electricity controls — every el_households slider, no company/collective ones.
    // Scoped to woonwijk: businesspark doesn't serve these ids, so it stays on the catalog's own tabs.
    const electricityTab: InputTab = {
        label: "Demo Electricity",
        icon: "bolt",
        sliderIds: [
            ElectricitySliderIds.HOUSEHOLD_ROOFTOP_PV_PCT,
            ElectricitySliderIds.HOUSEHOLD_BATTERIES_PCT,
            ElectricitySliderIds.HOUSEHOLD_ELECTRIC_COOKING_PCT,
            ElectricitySliderIds.HOUSEHOLD_CURTAILMENT,
            ElectricitySliderIds.HOUSEHOLD_DEMAND_INCREASE_PCT,
            ElectricitySliderIds.LARGE_SCALE_PV_HA,
            ElectricitySliderIds.LARGE_SCALE_WIND_MW,
            ElectricitySliderIds.GRID_BATTERIES_MWH,
            ElectricitySliderIds.GRID_CURTAILMENT,
            ElectricitySliderIds.COMPANY_ROOFTOP_PV_PCT,
            ElectricitySliderIds.COMPANY_DEMAND_REDUCTION_PCT,
            ElectricitySliderIds.COMPANY_CURTAILMENT,
        ],
    }
</script>

<App
    logos={[{ component: DemoLogo, href: "https://lux.energy"}]}
    chartSelectionByDataset={{
        Demo_Woonwijk: { energy: ["profielen", "aansluitingen", "netbelasting", "sankey"], economic: [] },
        Demo_Bedrijventerrein: { energy: ["profielen", "aansluitingen", "netbelasting", "sankey"], economic: [] },
        Demo_Regio: { energy: ["profielen", "aansluitingen", "netbelasting", "sankey"], economic: [] },
    }}
    inputTabs={{ Demo_Woonwijk: { electricity: electricityTab } }}
/>