<script lang="ts">
    // This component no longer renders anything itself. It forwards `groups` into the shared
    // map-chrome state (lib/map/mapChrome.svelte.js); the legend window on the map (MapLegendWindow.svelte)
    // reads them from there. The row markup lives in LegendBody.svelte — one definition of a legend row,
    // read by both places that show one.
    //
    // TODO: MapView is this component's only caller. Once it's touched, replace
    // `<MapLegend groups={…} />` with `$effect(() => publishLegend(legendGroups))` and delete this file.
    import { publishLegend, type LegendGroup } from "./mapChrome.svelte.js"

    let { groups = [] }: { groups?: LegendGroup[] } = $props()

    // Clear the legend when the map disappears (dataset switch, portal open) — otherwise the header
    // keeps showing the legend of a map that's no longer there.
    $effect(() => {
        publishLegend(groups)
        return () => publishLegend([])
    })
</script>
