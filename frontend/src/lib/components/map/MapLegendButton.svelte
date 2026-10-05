<script lang="ts">
    // THE LEGEND BUTTON, next to the filter button in the map's top-left corner. It shows and hides the
    // legend window, which stands at the other side of the map, beside the results section. The look is the
    // shared map button (MapControlButton), carrying a list icon.
    import { t } from "../../i18n/labels"
    import MapControlButton from "./MapControlButton.svelte"

    let {
        open = false,
        onclick,
    }: {
        /** is the legend window showing? */
        open?: boolean
        onclick?: () => void
    } = $props()
</script>

<MapControlButton
    pressed={open}
    testid="map-legend-toggle"
    controls="map-legend-window"
    label={t(open ? "mapLegend.hide" : "mapLegend.show")}
    title={t(open ? "mapLegend.hide" : "mapLegend.show")}
    {onclick}
>
    <svg
        viewBox="0 0 24 24"
        width="20"
        height="20"
        fill="none"
        stroke="currentColor"
        stroke-width="2"
        stroke-linecap="round"
        aria-hidden="true"
    >
        <path d="M9 6h12M9 12h12M9 18h12" />
        <path d="M4 6h.01M4 12h.01M4 18h.01" stroke-width="3" />
    </svg>
</MapControlButton>
