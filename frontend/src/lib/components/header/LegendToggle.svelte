<script lang="ts">
    // THE LEGEND BUTTON, in the top bar next to the language switch. It shows and hides the legend window,
    // which stands over the map's top-right corner. Icon only, like the theme toggle beside it: the words are
    // in its tooltip and its name.
    //
    // Showing is never colour alone: `aria-pressed`, the frame around the icon, and the window itself.
    import { t } from "../../i18n/labels"

    let {
        open = false,
        available = true,
        onclick,
    }: {
        /** does the user want the legend window on screen? */
        open?: boolean
        /** false while the legend cannot show */
        available?: boolean
        onclick?: () => void
    } = $props()

    const showing = $derived(open && available)
    const hint = $derived(t(showing ? "mapLegend.hide" : "mapLegend.show"))
</script>

<button
    type="button"
    class="nd-theme-toggle legend-toggle cursor-pointer transition hover:bg-border/40 rounded-sm border"
    class:legend-toggle--open={showing}
    disabled={!available}
    {onclick}
    aria-pressed={showing}
    aria-controls="map-legend-window"
    data-testid="map-legend-toggle"
    title={hint}
    aria-label={hint}
>
    <svg
        viewBox="0 0 24 24"
        fill="none"
        stroke="currentColor"
        stroke-width="2"
        stroke-linecap="round"
        aria-hidden="true"
    >
        <path d="M9 6h12M9 12h12M9 18h12" />
        <path d="M4 6h.01M4 12h.01M4 18h.01" stroke-width="3" />
    </svg>
</button>

<style>
    /* The same 29x29 box as the language switch and the theme toggle beside it. The frame is always there
     and only shows while the legend is open, so the bar does not shift when it is toggled. */
    .legend-toggle {
        width: 29px;
        height: 29px;
        padding: 0;
        justify-content: center;
        gap: 0;
        border-color: transparent;
    }
    .legend-toggle--open {
        border-color: var(--lux-accent-border);
        background: color-mix(in srgb, var(--lux-accent-fill) 12%, transparent);
        color: var(--lux-accent-strong);
    }
    .legend-toggle:disabled {
        opacity: 0.45;
        cursor: default;
    }
</style>
