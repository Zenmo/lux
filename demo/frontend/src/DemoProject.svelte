<script lang="ts">
    import type {
        ChartSelection,
        InputTab,
        MapOverlay,
        OptionContext,
    } from "lux-frontend"
    import {
        App,
        defaultBuildingOverlays,
        ElectricitySliderIds,
        standardControl,
        control,
    } from "lux-frontend"
    import DemoLogo from "./DemoLogo.svelte"
    import PvAmbitionControl from "./PvAmbitionControl.svelte"

    // Lay out the electricity tab by hand, one titled page per topic.
    //
    // Put the demo's own ambition buttons on the rooftop page, above the two PV sliders they set.
    const electricityTab: InputTab = {
        id: "electricity",
        label: { nl: "Demo Elektriciteit", en: "Demo Electricity" },
        pages: [
            {
                label: { nl: "Zon op dak", en: "Rooftop solar" },
                controls: [
                    control(
                        PvAmbitionControl,
                        {},
                        { sectionLabel: { nl: "SNELKEUZE", en: "QUICK PICK" } },
                    ),
                    standardControl(
                        ElectricitySliderIds.HOUSEHOLD_ROOFTOP_PV_PCT,
                    ),
                    standardControl(
                        ElectricitySliderIds.COMPANY_ROOFTOP_PV_PCT,
                    ),
                ],
            },
            {
                label: { nl: "Woningen", en: "Homes" },
                controls: [
                    standardControl(
                        ElectricitySliderIds.HOUSEHOLD_BATTERIES_PCT,
                    ),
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

    const heatTab: InputTab = {
        id: "warmte",
        label: { nl: "Demo Warmte", en: "Demo Heat" },
        pages: [
            {
                label: { nl: "Woningen", en: "Homes" },
                controls: [
                    standardControl("household_gas_burner_pct"),
                    standardControl("household_heat_pump_pct"),
                    standardControl("household_hybrid_heatpump_pct"),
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

    // Three options the project gives as a function of the open dataset. A function can read
    // `context.scope` the same way, to follow the selection instead.
    const overlaysFor = ({ dataset }: OptionContext): readonly MapOverlay[] => {
        switch (dataset) {
            // Only the neighbourhood's homes carry the driveway field the parking colouring reads.
            case "Demo_Woonwijk":
                return [...defaultBuildingOverlays, "PARKING_TYPE"]
            case "Demo_Bedrijventerrein":
                return defaultBuildingOverlays
            default:
                return defaultBuildingOverlays
        }
    }
    const chartsFor = ({ dataset }: OptionContext): ChartSelection => {
        switch (dataset) {
            // The neighbourhood has no economic data to chart.
            case "Demo_Woonwijk":
                return { economic: [] }
            case "Demo_Bedrijventerrein":
                return {}
            default:
                return {}
        }
    }
    const tabsFor = ({ dataset }: OptionContext): readonly InputTab[] => {
        switch (dataset) {
            case "Demo_Woonwijk":
                return [electricityTab, heatTab]
            // The HOUSEHOLD_* sliders above only exist for a dataset with houses (ElectricityInputs.java),
            // and the businesspark has only companies — so it keeps the catalog's own tabs.
            case "Demo_Bedrijventerrein":
                return []
            default:
                return []
        }
    }
</script>

<App
    logos={[{ component: DemoLogo, href: "https://lux.energy" }]}
    datasetIcons={{
        Demo_Bedrijventerrein: "factory",
        Demo_Woonwijk: "home",
        Demo_Regio: "region",
    }}
    chartSelection={chartsFor}
    buildingOverlays={overlaysFor}
    inputTabs={tabsFor}
/>
