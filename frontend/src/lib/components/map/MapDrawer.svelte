<script lang="ts">
    // THE DRAWER at the bottom centre of the map, with two tabs side by side: "Lagen" picks what the map
    // shows, "Legenda" explains it. A tab folds its part out above the bottom edge and folds it in again.
    // One part is open at a time: opening the other takes its place. The drawer starts folded in.
    //
    // The layer pictures come from the caller as `layers`. The legend rows come from the shared map-chrome
    // state, published by MapView; LegendBody.svelte draws them.
    import type { Snippet } from "svelte"
    import { slide } from "svelte/transition"
    import LegendBody from "../../map/LegendBody.svelte"
    import { mapChrome } from "../../map/mapChrome.svelte.js"
    import { t } from "../../i18n/labels"

    let {
        open = $bindable(null),
        layers,
    }: {
        /** the part that is folded out; null while the drawer is folded in */
        open?: "layers" | "legend" | null
        /** the strip of layer pictures */
        layers: Snippet
    } = $props()

    const TABS = [
        {
            part: "layers",
            label: "map.layers.title",
            testid: "map-layers-toggle",
        },
        {
            part: "legend",
            label: "mapLegend.title",
            testid: "map-legend-toggle",
        },
    ] as const

    const groups = $derived(mapChrome.legendGroups ?? [])
    // Folding out is motion; honour the OS setting the rest of the app honours.
    const motion =
        typeof matchMedia === "function"
        && matchMedia("(prefers-reduced-motion: reduce)").matches
            ? 0
            : 200
</script>

<div class="mdr" data-open={open ?? ""}>
    <div class="mdr__tabs">
        {#each TABS as tab (tab.part)}
            <button
                type="button"
                class="mdr__tab"
                aria-expanded={open === tab.part}
                aria-controls="map-drawer-panel"
                data-testid={tab.testid}
                onclick={() => (open = open === tab.part ? null : tab.part)}
            >
                {t(tab.label)}
                <svg
                    class="mdr__chevron"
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
        {/each}
    </div>
    {#if open}
        <section
            class="mdr__panel"
            id="map-drawer-panel"
            aria-label={t(
                open === "layers" ? "map.layers.title" : "mapLegend.title",
            )}
            transition:slide={{ duration: motion }}
        >
            {#if open === "layers"}
                {@render layers()}
            {:else}
                <div
                    class="mdr__legend lux-scroll"
                    data-testid="map-legend-body"
                >
                    <LegendBody {groups} />
                </div>
            {/if}
        </section>
    {/if}
</div>

<style>
    /* Centred on the visible map: between the two rails from lg up, in the window below that. It stands on
     the attribution line, like the zoom buttons in the corner, and stays clear of those buttons. The box
     itself lets clicks through to the map; only the tabs and the open part take them. */
    .mdr {
        --mdr-left: var(--lux-space-3);
        position: fixed;
        left: var(--mdr-left);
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
        .mdr {
            --mdr-left: var(--lux-dock-left-clear);
        }
    }

    .mdr__tabs {
        display: flex;
        gap: var(--lux-space-1);
    }
    .mdr__tab {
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
        text-transform: uppercase;
        cursor: pointer;
        pointer-events: auto;
    }
    .mdr__tab:hover {
        color: var(--lux-text);
    }
    .mdr__tab:focus-visible {
        outline: 2px solid var(--lux-focus);
        outline-offset: 2px;
    }
    /* Open: the tab is the top of its part, so its foot is flat and the line between the two is gone. */
    .mdr__tab[aria-expanded="true"] {
        border-bottom-color: transparent;
        /* Written out: the radius token is a four-corner shape and cannot be cut in two. */
        border-radius: 10px 0 0 0;
        color: var(--lux-text);
    }
    /* The arrow points the way the part will move. */
    .mdr__chevron {
        transition: transform var(--lux-transition);
    }
    .mdr__tab[aria-expanded="true"] .mdr__chevron {
        transform: rotate(180deg);
    }

    /* -1px: the part's top line runs under the tabs, so an open tab and its part read as one shape. */
    .mdr__panel {
        /* The zoom buttons in the bottom-right corner, and the same room on the left to stay centred. */
        --mdr-side-clear: calc(
            var(--lux-map-zoom-btn) + 2px + var(--lux-space-2)
        );
        box-sizing: border-box;
        max-width: calc(100% - 2 * var(--mdr-side-clear));
        margin-top: -1px;
        padding: var(--lux-space-2);
        border: 1px solid var(--lux-border);
        border-radius: var(--lux-radius-md);
        background: var(--lux-surface);
        box-shadow: var(--lux-shadow-2);
        pointer-events: auto;
    }
    /* The legend's groups side by side; on a narrow map they wrap, and past a third of the window they
     scroll. */
    .mdr__legend {
        display: flex;
        flex-wrap: wrap;
        align-items: flex-start;
        gap: var(--lux-space-2) var(--lux-space-4);
        max-height: calc(var(--lux-window-h) / 3);
        overflow-y: auto;
    }
</style>
