<script lang="ts">
    import type {
        ChartSelection,
        InputTab,
        MapOverlay,
        OptionContext,
        ProjectLabels,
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

    // The demo's own strings, in both languages, under keys the library's table doesn't have. A label
    // option takes one of these keys, a library key, or plain text.
    const labels: ProjectLabels = {
        nl: {
            "demo.tab.electricity": "Demo Elektriciteit",
            "demo.section.quickPick": "SNELKEUZE",
            "demo.pv.title": "Zonne-ambitie",
            "demo.pv.low": "Laag",
            "demo.pv.mid": "Midden",
            "demo.pv.high": "Hoog",
        },
        en: {
            "demo.tab.electricity": "Demo Electricity",
            "demo.section.quickPick": "QUICK PICK",
            "demo.pv.title": "Solar ambition",
            "demo.pv.low": "Low",
            "demo.pv.mid": "Medium",
            "demo.pv.high": "High",
        },
    }

    // Household-only electricity controls — every el_households slider, no company/collective ones.
    // Scoped to woonwijk: businesspark doesn't serve these ids, so it stays on the catalog's own tabs.
    //
    // One control is the demo's own. Built-in and custom sit in the same list, so the ambition buttons can
    // open the tab above the two PV sliders they set.
    const electricityTab: InputTab = {
        label: "demo.tab.electricity",
        icon: "bolt",
        content: [
            control(
                PvAmbitionControl,
                {},
                { sectionLabel: "demo.section.quickPick" },
            ),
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

    // Two options the project gives as a function of the open dataset. A function can read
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
</script>

<App
    logos={[{ component: DemoLogo, href: "https://lux.energy" }]}
    {labels}
    chartSelection={chartsFor}
    buildingOverlays={overlaysFor}
    inputTabs={{ Demo_Woonwijk: { electricity: electricityTab } }}
/>
