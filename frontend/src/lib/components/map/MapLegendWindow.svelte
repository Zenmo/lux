<script lang="ts">
    // THE LEGEND, at the bottom centre of the map. It explains the map, so it lives on the map. A tab with its
    // name is always there; pressing it folds the legend out above the bottom edge, and folds it in again.
    // It is wide and low, with the groups side by side, so it covers little of the map.
    //
    // The rows come from the shared map-chrome state, published by MapView; LegendBody.svelte draws them.
    import { slide } from "svelte/transition"
    import LegendBody from "../../map/LegendBody.svelte"
    import { mapChrome } from "../../map/mapChrome.svelte.js"
    import { t } from "../../i18n/labels"

    let { open = $bindable(false) }: { open?: boolean } = $props()

    const groups = $derived(mapChrome.legendGroups ?? [])
    const hint = $derived(t(open ? "mapLegend.hide" : "mapLegend.show"))
    // Folding out is motion; honour the OS setting the rest of the app honours.
    const motion =
        typeof matchMedia === "function"
        && matchMedia("(prefers-reduced-motion: reduce)").matches
            ? 0
            : 200
</script>

<div class="mlw" data-open={open}>
    <button
        type="button"
        class="mlw__tab"
        aria-expanded={open}
        aria-controls="map-legend-window"
        data-testid="map-legend-toggle"
        title={hint}
        onclick={() => (open = !open)}
    >
        {t("mapLegend.title")}
        <svg
            class="mlw__chevron"
            viewBox="0 0 24 24"
            width="12"
            height="12"
            fill="none"
            stroke="currentColor"
            stroke-width="3"
            stroke-linecap="round"
            stroke-linejoin="round"
            aria-hidden="true"
        >
            <path d="m6 15 6-6 6 6" />
        </svg>
    </button>
    {#if open}
        <section
            class="mlw__panel"
            id="map-legend-window"
            data-testid="map-legend-body"
            aria-label={t("mapLegend.title")}
            transition:slide={{ duration: motion }}
        >
            <div class="mlw__body lux-scroll">
                <LegendBody {groups} />
            </div>
        </section>
    {/if}
</div>

<style>
    /* Centred on the visible map: between the two rails from lg up, in the window below that. It stands on
     the attribution line, like the zoom buttons in the corner, and stays clear of those buttons. The box
     itself lets clicks through to the map; only the tab and the legend take them. */
    .mlw {
        --mlw-left: var(--lux-space-3);
        position: fixed;
        left: var(--mlw-left);
        right: var(--lux-map-edge-right);
        bottom: calc(
            var(--lux-space-3) + var(--lux-map-attr-h) + var(--lux-space-1)
        );
        z-index: 25;
        display: flex;
        flex-direction: column;
        align-items: center;
        pointer-events: none;
    }
    @media (min-width: 1024px) {
        .mlw {
            --mlw-left: var(--lux-dock-left-clear);
        }
    }

    .mlw__tab {
        display: flex;
        align-items: center;
        gap: var(--lux-space-1_5);
        padding: var(--lux-space-1) var(--lux-space-3);
        border: 1px solid var(--lux-border);
        border-radius: var(--lux-radius-md);
        background: var(--lux-surface);
        box-shadow: var(--lux-shadow-2);
        color: var(--lux-text-muted);
        font-family: var(--lux-font-heading);
        font-size: var(--lux-text-xs);
        font-weight: 700;
        letter-spacing: 0.08em;
        cursor: pointer;
        pointer-events: auto;
    }
    .mlw__tab:hover {
        color: var(--lux-text);
    }
    .mlw__tab:focus-visible {
        outline: 2px solid var(--lux-focus);
        outline-offset: 2px;
    }
    /* Open: the tab is the top of the legend, so its foot is flat and the line between the two is gone. */
    .mlw__tab[aria-expanded="true"] {
        border-bottom-color: transparent;
        /* Written out: the radius token is a four-corner shape and cannot be cut in two. */
        border-radius: 10px 0 0 0;
        color: var(--lux-text);
    }
    /* The arrow points the way the legend will move. */
    .mlw__chevron {
        transition: transform var(--lux-transition);
    }
    .mlw__tab[aria-expanded="true"] .mlw__chevron {
        transform: rotate(180deg);
    }

    /* -1px: the legend's top line runs under the tab, so the two read as one shape. */
    .mlw__panel {
        box-sizing: border-box;
        max-width: calc(100% - 2 * var(--mlw-side-clear));
        margin-top: -1px;
        padding: var(--lux-space-2) var(--lux-space-3);
        border: 1px solid var(--lux-border);
        border-radius: var(--lux-radius-md);
        background: var(--lux-surface);
        box-shadow: var(--lux-shadow-2);
        pointer-events: auto;
        /* The zoom buttons in the bottom-right corner, and the same room on the left to stay centred. */
        --mlw-side-clear: calc(var(--lux-map-control) + var(--lux-space-3));
    }
    /* The groups side by side; on a narrow map they wrap, and past a third of the window they scroll. */
    .mlw__body {
        display: flex;
        flex-wrap: wrap;
        align-items: flex-start;
        gap: var(--lux-space-2) var(--lux-space-4);
        max-height: calc(var(--lux-window-h) / 3);
        overflow-y: auto;
    }
</style>
