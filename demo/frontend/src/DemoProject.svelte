<script lang="ts">
    import type { InputTab } from "lux-frontend"
    import {
        App,
        defaultBuildingOverlays,
        ElectricitySliderIds,
        standardControl,
        control,
    } from "lux-frontend"
    import DemoLogo from "./DemoLogo.svelte"
    import PvAmbitionControl from "./PvAmbitionControl.svelte"

    // Household-only electricity controls — every el_households slider, no company/collective ones.
    // Scoped to woonwijk: businesspark doesn't serve these ids, so it stays on the catalog's own tabs.
    //
    // One control is the demo's own. Built-in and custom sit in the same list, so the ambition buttons can
    // open the tab above the two PV sliders they set.
    const electricityTab: InputTab = {
        label: "Demo Electricity",
        icon: "bolt",
        content: [
            control(PvAmbitionControl, {}, { sectionLabel: "SNELKEUZE" }),
            standardControl(ElectricitySliderIds.HOUSEHOLD_ROOFTOP_PV_PCT),
            standardControl(ElectricitySliderIds.COMPANY_ROOFTOP_PV_PCT),
            standardControl(ElectricitySliderIds.HOUSEHOLD_BATTERIES_PCT),
            standardControl(
                ElectricitySliderIds.HOUSEHOLD_ELECTRIC_COOKING_PCT,
            ),
            standardControl(ElectricitySliderIds.HOUSEHOLD_CURTAILMENT),
            standardControl(ElectricitySliderIds.HOUSEHOLD_DEMAND_INCREASE_PCT),
            standardControl(ElectricitySliderIds.LARGE_SCALE_PV_HA),
            standardControl(ElectricitySliderIds.LARGE_SCALE_WIND_MW),
            standardControl(ElectricitySliderIds.GRID_BATTERIES_MWH),
            standardControl(ElectricitySliderIds.GRID_CURTAILMENT),
            standardControl(ElectricitySliderIds.COMPANY_DEMAND_REDUCTION_PCT),
            standardControl(ElectricitySliderIds.COMPANY_CURTAILMENT),
        ],
    }

    // Was ProjectSettings.active_map_overlay_types on the backend, one list per dataset. Only the
    // neighbourhood differs: its homes carry the driveway field the parking colouring reads.
    const woonwijkOverlays = [
        ...defaultBuildingOverlays,
        "PARKING_TYPE",
    ] as const
</script>

<App
    logos={[{ component: DemoLogo, href: "https://lux.energy" }]}
    chartSelectionByDataset={{
        Demo_Woonwijk: { energy: ["profielen", "aansluitingen", "netbelasting", "sankey"], economic: [] },
        Demo_Bedrijventerrein: { energy: ["profielen", "aansluitingen", "netbelasting", "sankey"], economic: [] },
        Demo_Regio: { energy: ["profielen", "aansluitingen", "netbelasting", "sankey"], economic: [] },
    }}
    buildingOverlays={defaultBuildingOverlays}
    buildingOverlaysByDataset={{ Demo_Woonwijk: woonwijkOverlays }}
    inputTabs={{ Demo_Woonwijk: { electricity: electricityTab } }}
/>
