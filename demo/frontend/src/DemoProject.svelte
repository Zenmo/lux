<script lang="ts">
    import { App } from "lux-frontend"
    import DemoLogo from "./components/DemoLogo.svelte"
    import { demoDatasetIcons } from "./options/datasetIcons"
    // Four options the project gives as a function of the open dataset. A function can read
    // `context.scope` the same way, to follow the selection instead.
    import { demoChartSelection } from "./options/chartSelection"
    import { demoBuildingOverlays } from "./options/buildingOverlays"
    import { demoMapLayers } from "./options/mapLayers"
    import { demoInputTabs } from "./options/inputTabs"

    let {
        onEndSession = undefined,
    }: {
        onEndSession?: () => void | Promise<void>
    } = $props()
</script>

<App
    logos={[{ component: DemoLogo, href: "https://lux.energy" }]}
    datasetPicker={true}
    datasetIcons={demoDatasetIcons}
    chartSelection={demoChartSelection}
    buildingOverlays={demoBuildingOverlays}
    mapLayers={demoMapLayers}
    inputTabs={demoInputTabs}
    {onEndSession}
/>
