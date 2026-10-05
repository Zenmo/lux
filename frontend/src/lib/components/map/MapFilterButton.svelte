<script lang="ts">
    // THE BUILDING SELECTION, as a button of its own on the map: top-left, right beside the scenario rail, with
    // the filter panel it opens hanging directly below it. What it opens is a way of picking buildings ON the
    // map, so it sits on the map. The look is the shared map button (MapControlButton), carrying the funnel.
    //
    // Once something is picked, the count shows as a badge on the corner while the panel is open.
    import { t } from "../../i18n/labels"
    import MapControlButton from "./MapControlButton.svelte"

    let {
        open = false,
        count = 0,
        blocked = false,
        onclick,
    }: {
        open?: boolean
        /** how many connections the selection holds; shown while the panel is open */
        count?: number
        blocked?: boolean
        onclick?: () => void
    } = $props()
</script>

<MapControlButton
    pressed={open}
    testid="filter-button"
    label={open && count
        ? `${t("filter.panel.open")} (${count})`
        : t("filter.panel.open")}
    title={t("filter.panel.title")}
    count={open ? count : 0}
    {blocked}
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
        stroke-linejoin="round"
        aria-hidden="true"
    >
        <path d="M3 5h18l-7 8v6l-4 2v-8L3 5Z" />
    </svg>
</MapControlButton>
