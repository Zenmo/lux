<script lang="ts">
    // THE LEGEND, as a window over the map's top-right corner, beside the results section. The legend explains
    // the map, so it lives on the map. The legend button in the top bar (LegendToggle) shows and hides it; the
    // ✕ in its own header hides it too, so there is a way out next to the window itself.
    //
    // The window is a window like the others over the map, so it starts at --lux-header-offset: level with the
    // rails, and below the Calculate bar while that bar is on screen. Its head row is the shared panel header,
    // the one the filter panel has, so the title stands apart from the group headings under it. The window is
    // kept small, so it covers little of the map: a narrow card, a small title and little room around the rows.
    //
    // The rows come from the shared map-chrome state, published by MapView; LegendBody.svelte draws them.
    import { fly } from "svelte/transition"
    import FloatingPanelHeader from "../common/FloatingPanelHeader.svelte"
    import LegendBody from "../../map/LegendBody.svelte"
    import { mapChrome } from "../../map/mapChrome.svelte.js"
    import { t } from "../../i18n/labels"

    let {
        open = false,
        onclose,
    }: {
        open?: boolean
        onclose?: () => void
    } = $props()

    const groups = $derived(mapChrome.legendGroups ?? [])
    // A window sliding out is motion; honour the OS setting the rest of the app honours.
    const motion =
        typeof matchMedia === "function"
        && matchMedia("(prefers-reduced-motion: reduce)").matches
            ? 0
            : 160
</script>

{#if open}
    <section
        class="mlw"
        id="map-legend-window"
        data-testid="map-legend-body"
        aria-label={t("mapLegend.title")}
        transition:fly={{ x: 16, duration: motion }}
    >
        <FloatingPanelHeader
            title={t("mapLegend.title")}
            closeLabel={t("mapLegend.hide")}
            closeTestid="map-legend-close"
            compact
            {onclose}
        />
        <div class="mlw__body lux-scroll">
            <LegendBody {groups} />
        </div>
    </section>
{/if}

<style>
    /* THE WINDOW, at the right edge of the visible map (--lux-map-edge-right), in the same card style as the
     results section next to it: as tall as its rows need, never lower than the layer button in the map's
     bottom-right corner; the rows scroll past that. The space kept free at the bottom is the attribution
     line, the layer button on top of it, and a gutter above and below. */
    .mlw {
        position: fixed;
        top: var(--lux-header-offset);
        right: var(--lux-map-edge-right);
        z-index: 26;
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-2);
        width: 220px;
        max-width: calc(
            var(--lux-window-w) - var(--lux-map-edge-right) - var(--lux-space-3)
        );
        --mlw-bottom-controls: calc(
            var(--lux-map-layer-btn) + var(--lux-space-1) +
                var(--lux-map-attr-h)
        );
        --mlw-gutters: calc(2 * var(--lux-space-3));
        max-height: calc(
            var(--lux-window-h) - var(--lux-header-offset) -
                var(--mlw-bottom-controls) - var(--mlw-gutters)
        );
        padding: var(--lux-space-2);
        border: 1px solid var(--lux-border);
        /* corner-audit: exempt — plain, uniform rounded corners like the results section beside it and the
       scenario panels (the redesign's flat-corner direction), not the house-corner cut. */
        border-radius: 14px;
        background: var(--lux-surface);
    }
    @media (min-width: 1024px) {
        /* No wider than the map between the two rails. */
        .mlw {
            max-width: calc(
                var(--lux-window-w) - var(--lux-dock-left-clear) -
                    var(--lux-map-edge-right)
            );
        }
    }
    .mlw__body {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-2);
        min-height: 0;
        overflow-y: auto;
    }
</style>
