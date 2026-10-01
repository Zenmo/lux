<script lang="ts">
    // THE LEGEND, as a window that folds out from the results section. It used to be a button in the header
    // opening a popover; the legend explains the map, so it lives beside the map now.
    //
    // Folded, it is only a small flap on the left side of the results bar — the same surface, border and
    // colour as that bar, fixed against its straight left edge just below the rounded corner, so it reads as
    // part of the results section rather than as another button on the map. A click folds the window out TO
    // THE LEFT of the flap; the flap stays where it was with its chevron turned round, so the same spot folds
    // it back in.
    //
    // The window is a window like the others over the map, so it starts at --lux-header-offset: level with the
    // rails, and below the Calculate bar while that bar is on screen (the opened window is wide enough to
    // reach it). The flap belongs to the results bar and stays with it.
    //
    // The rows come from the shared map-chrome state, published by MapView; LegendBody.svelte draws them.
    // Open is never colour alone: `aria-expanded`, the chevron's direction, and the window itself.
    import { fly } from "svelte/transition"
    import LegendBody from "../../map/LegendBody.svelte"
    import { mapChrome } from "../../map/mapChrome.svelte.js"
    import { t } from "../../i18n/labels"

    let open = $state(false)
    const groups = $derived(mapChrome.legendGroups ?? [])
    // A window sliding out is motion; honour the OS setting the rest of the app honours.
    const motion =
        typeof matchMedia === "function"
        && matchMedia("(prefers-reduced-motion: reduce)").matches
            ? 0
            : 160
</script>

<div class="mlw" data-testid="map-legend" data-open={open}>
    {#if open}
        <section
            class="mlw__window"
            id="map-legend-window"
            data-testid="map-legend-body"
            aria-label={t("mapLegend.title")}
            transition:fly={{ x: 16, duration: motion }}
        >
            <p class="mlw__title">{t("mapLegend.title")}</p>
            <div class="mlw__body lux-scroll">
                <LegendBody {groups} />
            </div>
        </section>
    {/if}
    <button
        type="button"
        class="mlw__flap"
        data-testid="map-legend-toggle"
        aria-expanded={open}
        aria-controls="map-legend-window"
        title={t(open ? "mapLegend.hide" : "mapLegend.show")}
        aria-label={t(open ? "mapLegend.hide" : "mapLegend.show")}
        onclick={() => (open = !open)}
    >
        <svg
            viewBox="0 0 24 24"
            width="13"
            height="13"
            fill="none"
            stroke="currentColor"
            stroke-width="2.2"
            stroke-linecap="round"
            aria-hidden="true"
        >
            <path d="M9 6h12M9 12h12M9 18h12" />
            <path d="M4 6h.01M4 12h.01M4 18h.01" />
        </svg>
        <!-- Points the way the window moves: out to the left when folded, back in to the right when open. -->
        <svg
            class="mlw__chev"
            class:mlw__chev--in={open}
            viewBox="0 0 24 24"
            width="10"
            height="10"
            fill="none"
            stroke="currentColor"
            stroke-width="3"
            stroke-linecap="round"
            stroke-linejoin="round"
            aria-hidden="true"
        >
            <path d="m15 6-6 6 6 6" />
        </svg>
    </button>
</div>

<style>
    /* Both parts are fixed to the viewport; the wrapper only carries the numbers they share. `--mlw-bar` is
     the distance from the window's right edge to the results bar's left edge: the rail's width, the gutter
     on its right, minus the rail's own 4px of left padding. Below lg the app stacks and both fall back to
     the window's own corner. */
    .mlw {
        display: contents;
        --mlw-flap-w: var(--lux-map-tab);
        --mlw-bar: var(--lux-space-3);
    }
    @media (min-width: 1024px) {
        .mlw {
            --mlw-bar: calc(
                var(--lux-rail-right-w) + var(--lux-zone-gap) -
                    var(--lux-space-1)
            );
        }
    }
    @media (min-width: 1700px) {
        .mlw {
            --mlw-bar: calc(
                var(--lux-rail-right-w-wide) + var(--lux-zone-gap) -
                    var(--lux-space-1)
            );
        }
    }

    /* THE FLAP, against the results bar (ResultsBar.svelte `.rc-top`: surface, 1px border, 14px top corners).
     It starts below that 14px corner, where the bar's left edge runs straight, and overlaps the bar's border
     by 1px so the two read as one piece. */
    .mlw__flap {
        position: fixed;
        top: calc(var(--lux-header-gap) + 19px);
        right: calc(var(--mlw-bar) - 1px);
        z-index: 26;
        display: flex;
        flex-direction: column;
        align-items: center;
        justify-content: center;
        gap: 3px;
        width: var(--mlw-flap-w);
        height: 36px;
        padding: 0;
        border: 1px solid var(--lux-border);
        border-right: 0;
        border-radius: 8px 0 0 8px;
        background: var(--lux-surface);
        color: var(--lux-text-muted);
        cursor: pointer;
        transition: color var(--lux-transition);
    }
    .mlw__flap:hover {
        color: var(--lux-accent);
    }
    .mlw__flap:focus-visible {
        outline: 2px solid var(--lux-focus);
        outline-offset: 1px;
    }
    .mlw__flap[aria-expanded="true"] {
        color: var(--lux-accent-strong);
    }
    .mlw__chev {
        transition: transform var(--lux-transition);
    }
    .mlw__chev--in {
        transform: rotate(180deg);
    }

    /* THE WINDOW, left of the flap, in the same card style as the results section: as tall as its rows need,
     never lower than the zoom control in the map's bottom-right corner; the rows scroll past that. That
     control and the attribution line under it take the bottom 100px of the window, so 122px leaves 22px
     of air. */
    .mlw__window {
        position: fixed;
        top: var(--lux-header-offset);
        right: calc(var(--mlw-bar) + var(--mlw-flap-w) + var(--lux-space-2));
        z-index: 26;
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-2);
        width: 300px;
        max-width: calc(
            100vw - var(--mlw-bar) - var(--mlw-flap-w) - var(--lux-space-2) -
                var(--lux-space-3)
        );
        max-height: calc(100vh - var(--lux-header-offset) - 122px);
        padding: var(--lux-space-3);
        border: 1px solid var(--lux-border);
        /* corner-audit: exempt — plain, uniform rounded corners like the results section it folds out of and
       the scenario panels (the redesign's flat-corner direction), not the house-corner cut. */
        border-radius: 14px;
        background: var(--lux-surface);
    }
    @media (min-width: 1024px) {
        /* No wider than the map to the left of the flap. */
        .mlw__window {
            max-width: calc(
                100vw - var(--lux-dock-left-clear) - var(--mlw-bar) -
                    var(--mlw-flap-w) - var(--lux-space-2)
            );
        }
    }
    .mlw__title {
        font-family: var(--lux-font-heading);
        font-size: var(--lux-text-xs);
        font-weight: 700;
        letter-spacing: 0.08em;
        color: var(--lux-text-faint);
    }
    .mlw__body {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-3);
        min-height: 0;
        overflow-y: auto;
    }
</style>
