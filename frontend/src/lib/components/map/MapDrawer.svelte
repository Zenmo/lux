<script lang="ts">
    // THE DRAWER at the bottom centre of the map, with two tabs joined into one control: "Kaartlagen" picks
    // what the map shows, "Legenda" explains it. The tabs stay where they are: a tab folds its part out
    // above them and folds it in again. One part is open at a time: opening the other takes its place. The
    // drawer starts folded in. While a part is open, the part and the tabs are one shape, with no line
    // between them.
    //
    // The layer pictures come from the caller as `layers`. The legend rows come from the shared map-chrome
    // state, published by MapView; LegendBody.svelte draws them.
    import { uiRoot } from "../../uiRoot"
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
            : 320

    // On a wider window the tabs stand in the row of the map's source text. Their width is published, so
    // that text can end before them.
    let tabsWidth = $state(0)
    $effect(() => {
        const root = uiRoot()
        root.style.setProperty("--lux-map-tabs-w", `${tabsWidth}px`)
        return () => root.style.removeProperty("--lux-map-tabs-w")
    })
</script>

<div class="mdr" data-open={open ?? ""}>
    <div class="mdr__box">
        <div class="mdr__tabs" bind:offsetWidth={tabsWidth}>
            {#each TABS as tab (tab.part)}
                <button
                    type="button"
                    class="mdr__tab"
                    aria-expanded={open === tab.part}
                    aria-controls="map-drawer-panel"
                    data-testid={tab.testid}
                    onclick={() => (open = open === tab.part ? null : tab.part)}
                >
                    <!-- A small picture of the part: three layers on top of each other, or a list of rows. The
                         lines of the layers are a little thinner, so they stay apart at this size. -->
                    <svg
                        viewBox="0 0 24 24"
                        width="12"
                        height="12"
                        fill="none"
                        stroke="currentColor"
                        stroke-width="2.5"
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        aria-hidden="true"
                    >
                        {#if tab.part === "layers"}
                            <g stroke-width="2.2">
                                <path d="m12 2.8 9 4.4-9 4.4-9-4.4 9-4.4Z" />
                                <path d="m3 12 9 4.4 9-4.4" />
                                <path d="m3 16.8 9 4.4 9-4.4" />
                            </g>
                        {:else}
                            <path d="M9 6h12M9 12h12M9 18h12" />
                            <path
                                d="M4 6h.01M4 12h.01M4 18h.01"
                                stroke-width="3.5"
                            />
                        {/if}
                    </svg>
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
</div>

<style>
    /* Centred on the visible map: between the two rails from lg up, in the window below that. The box
     itself lets clicks through to the map; only the tabs and the open part take them. The open part stays
     clear of the zoom buttons in the corner.
     On a narrow window the tabs stand on the map's source text, like those zoom buttons. From 1280px up
     the strip of map has room for both in one row: there the tabs stand on the bottom line, level with the
     rails and the source text, and that text ends before them (see .mapattr in MapView). */
    .mdr {
        --mdr-left: var(--lux-space-3);
        /* The zoom buttons in the bottom-right corner, and the same room on the left to stay centred. */
        --mdr-side-clear: calc(
            var(--lux-map-zoom-btn) + 2px + var(--lux-space-2)
        );
        position: fixed;
        left: var(--mdr-left);
        right: var(--lux-map-edge-right);
        bottom: calc(
            var(--lux-space-3) + var(--lux-map-attr-h) + var(--lux-space-1)
        );
        z-index: 25;
        display: flex;
        justify-content: center;
        pointer-events: none;
    }
    @container lux-window (min-width: 1024px) {
        .mdr {
            --mdr-left: var(--lux-dock-left-clear);
        }
    }
    @container lux-window (min-width: 1280px) {
        .mdr {
            bottom: var(--lux-space-3);
        }
    }
    /* The part stands on its tabs. In the page the tabs come first, so the keyboard goes from a tab into
     its part. The box is as wide as the wider of the two. */
    .mdr__box {
        display: flex;
        flex-direction: column-reverse;
        align-items: center;
        max-width: calc(100% - 2 * var(--mdr-side-clear));
    }

    /* THE TABS, joined into one control: they share the line between them, and only the outer corners are
     rounded. The corners are written out: the radius token is a four-corner shape and cannot be cut up. */
    .mdr__tabs {
        position: relative;
        z-index: 1;
        display: flex;
        border-radius: var(--lux-radius-md);
        box-shadow: var(--lux-shadow-2);
        pointer-events: auto;
    }
    .mdr__tab {
        display: flex;
        align-items: center;
        gap: var(--lux-space-1_5);
        padding: var(--lux-space-1) var(--lux-space-3);
        border: 1px solid var(--lux-border-overlay);
        background: var(--lux-surface);
        background-clip: padding-box;
        color: var(--lux-text-muted);
        font-family: var(--lux-font-heading);
        font-size: var(--lux-text-xs);
        font-weight: 700;
        letter-spacing: 0.03em;
        cursor: pointer;
    }
    .mdr__tab:first-child {
        border-radius: 10px 0 0 10px;
    }
    .mdr__tab:last-child {
        margin-left: -1px;
        border-radius: 0 0 10px 0;
    }
    .mdr__tab:hover {
        color: var(--lux-text);
    }
    .mdr__tab:focus-visible {
        position: relative;
        outline: 2px solid var(--lux-focus);
        outline-offset: 2px;
    }
    /* OPEN: the tabs are the foot of the part. They reach one line into it and have no line at their top,
     so the part and the tabs read as one shape. Only their bottom corners stay rounded. The tab that is
     not open is a shade apart; the open one has the part's own surface, the full ink and the turned arrow. */
    .mdr:not([data-open=""]) .mdr__tabs {
        margin-top: -1px;
        box-shadow: none;
    }
    .mdr:not([data-open=""]) .mdr__tab {
        border-top-color: transparent;
        background-color: var(--lux-tabrow-bg);
        color: var(--lux-tabrow-fg-muted);
    }
    .mdr:not([data-open=""]) .mdr__tab:hover {
        color: var(--lux-tabrow-fg);
    }
    .mdr:not([data-open=""]) .mdr__tab:first-child {
        border-radius: 0 0 0 10px;
    }
    /* The tabs hang under the part, so they keep a shadow of their own. It is cut off at their top edge:
     it falls beside and below the tabs, and not over the part. */
    .mdr:not([data-open=""]) .mdr__tabs::before {
        content: "";
        position: absolute;
        inset: 0;
        z-index: -1;
        border-radius: 0 0 10px 10px;
        box-shadow: var(--lux-shadow-2);
        clip-path: inset(0 -40px -40px -40px);
    }
    .mdr:not([data-open=""]) .mdr__tab[aria-expanded="true"] {
        background-color: var(--lux-surface);
        color: var(--lux-text);
    }
    /* The arrow points the way the part will move. */
    .mdr__chevron {
        transition: transform var(--lux-transition);
    }
    .mdr__tab[aria-expanded="true"] .mdr__chevron {
        transform: rotate(180deg);
    }

    /* THE OPEN PART. Never narrower than the tabs under it. Its padding has a name, because what stands on
     top of the window has to reach its edge from inside (the sub-choices of the layer pictures). */
    .mdr__panel {
        --mdr-panel-pad: var(--lux-space-2);
        box-sizing: border-box;
        min-width: 100%;
        max-width: 100%;
        padding: var(--mdr-panel-pad);
        border: 1px solid var(--lux-border-overlay);
        border-radius: var(--lux-radius-md);
        background: var(--lux-surface);
        background-clip: padding-box;
        box-shadow: var(--lux-shadow-2);
        pointer-events: auto;
    }
    /* The legend's groups side by side; on a narrow map they wrap, and past a third of the window they
     scroll. Where the window has the room, the legend is wider: more space around and between its groups
     (and before the numbers, see LegendBody). */
    .mdr__legend {
        display: flex;
        flex-wrap: wrap;
        align-items: flex-start;
        gap: var(--lux-space-2) var(--lux-space-4);
        max-height: calc(var(--lux-window-h) / 3);
        overflow-y: auto;
    }
    @container lux-window (min-width: 1440px) {
        .mdr__legend {
            gap: var(--lux-space-2) var(--lux-space-6);
            padding: var(--lux-space-1) var(--lux-space-3);
        }
    }
</style>
