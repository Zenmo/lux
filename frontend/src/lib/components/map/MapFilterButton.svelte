<script lang="ts">
    // THE BUILDING SELECTION, as a button of its own on the map: top-left, right beside the scenario rail, with
    // the filter panel it opens hanging directly below it. What it opens is a way of picking buildings ON the
    // map, so it sits on the map. A square in the panels' own style (the head teal, their hairline, shadow and
    // corners), carrying only the funnel; its name is in its hover text and for screen readers.
    //
    // Open is never colour alone: `aria-pressed`, the inverted fill, and — once something is picked — the count
    // badge on the corner.
    import { t, tf } from "../../i18n/labels"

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

<button
    type="button"
    class="mfb"
    class:lux-blocked={blocked}
    disabled={blocked}
    {onclick}
    aria-pressed={open}
    data-testid="filter-button"
    aria-label={open && count
        ? `${t("filter.panel.open")} (${count})`
        : t("filter.panel.open")}
    title={blocked
        ? tf("common.unavailable", { name: t("filter.panel.open") })
        : t("filter.panel.open")}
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
    {#if open && count}
        <span class="mfb__count" aria-hidden="true">{count}</span>
    {/if}
</button>

<style>
    /* Top-left of the MAP: one gutter right of the scenario rail, in the map's top row of controls
     (--lux-map-controls-top, level with the rails). Below lg the app stacks and it falls back to the window's
     own corner. */
    .mfb {
        position: fixed;
        top: var(--lux-map-controls-top);
        left: var(--lux-space-3);
        z-index: 26;
        display: grid;
        place-items: center;
        width: var(--lux-map-control);
        height: var(--lux-map-control);
        padding: 0;
        border-radius: var(--lux-radius-md);
        background: var(--lux-tabrow-bg);
        background-clip: padding-box;
        box-shadow: var(--lux-elevation-overlay);
        color: var(--lux-tabrow-fg);
        cursor: pointer;
        transition:
            background var(--lux-transition),
            box-shadow var(--lux-transition),
            transform var(--lux-transition);
    }
    @container lux-window (min-width: 1024px) {
        .mfb {
            left: var(--lux-dock-left-clear);
        }
    }
    .mfb:hover:not(:disabled) {
        background-color: var(--lux-accent-fill-hover);
        box-shadow: var(--lux-shadow-3);
        transform: translateY(-1px);
    }
    .mfb:focus-visible {
        outline: 2px solid var(--lux-focus);
        outline-offset: 2px;
    }
    /* Open: the fill inverts to the surface, so the state reads in greyscale too. */
    .mfb[aria-pressed="true"] {
        background-color: var(--lux-surface);
        color: var(--lux-accent-strong);
    }
    .mfb__count {
        position: absolute;
        top: -8px;
        right: -8px;
        display: grid;
        place-items: center;
        min-width: 18px;
        height: 18px;
        padding: 0 5px;
        border-radius: var(--lux-radius-full);
        background: var(--lux-accent-fill);
        color: var(--lux-on-accent);
        font-size: var(--lux-text-xs);
        font-weight: 700;
        line-height: 1;
    }
</style>