<script lang="ts">
    // ONE SQUARE BUTTON ON THE MAP. The filter button and the legend button share this look: a square in the
    // same frame as the layer button — white border, same rounding, same shadow — carrying only an icon. The
    // words are in its tooltip and its name. Where it stands is up to whoever places it.
    //
    // Pressed is never colour alone: `aria-pressed`, the inverted fill with the accent ring, and — where the
    // caller passes one — the count badge on the corner.
    //
    // Blocked: the button cannot be used for now. It is disabled and lies under the app's grey blocked layer.
    import type { Snippet } from "svelte"

    let {
        pressed = false,
        label,
        title,
        testid = undefined,
        controls = undefined,
        count = 0,
        blocked = false,
        onclick,
        children,
    }: {
        pressed?: boolean
        /** the button's name for a screen reader */
        label: string
        /** the tooltip */
        title: string
        testid?: string
        /** the id of the window this button shows and hides, if it has one */
        controls?: string
        /** a number for the badge on the corner; 0 shows no badge */
        count?: number
        /** true while the button cannot be used */
        blocked?: boolean
        onclick?: () => void
        /** the icon */
        children: Snippet
    } = $props()
</script>

<button
    type="button"
    class="mcb"
    class:lux-blocked={blocked}
    disabled={blocked}
    {onclick}
    aria-pressed={pressed}
    aria-controls={controls}
    data-testid={testid}
    aria-label={label}
    {title}
>
    {@render children()}
    {#if count}
        <span class="mcb__count" aria-hidden="true">{count}</span>
    {/if}
</button>

<style>
    .mcb {
        position: relative;
        flex: none;
        display: grid;
        place-items: center;
        width: var(--lux-map-control);
        height: var(--lux-map-control);
        padding: 0;
        border: 2px solid #ffffff;
        border-radius: var(--lux-radius-md);
        background: var(--lux-brand-teal);
        box-shadow: var(--lux-shadow-2);
        color: #ffffff;
        cursor: pointer;
        transition:
            background var(--lux-transition),
            box-shadow var(--lux-transition),
            transform var(--lux-transition);
    }
    .mcb:hover:not(:disabled) {
        background: var(--lux-accent-fill-hover);
        box-shadow: var(--lux-shadow-3);
        transform: translateY(-1px);
    }
    .mcb:focus-visible {
        outline: 2px solid var(--lux-focus);
        outline-offset: 2px;
    }
    /* Pressed: the fill inverts to the surface and the frame takes the accent ring the layer button gets
     when open, so the state reads in greyscale too. */
    .mcb[aria-pressed="true"] {
        background: var(--lux-surface);
        color: var(--lux-accent-strong);
        border-color: var(--lux-accent-fill);
        box-shadow:
            0 0 0 2px var(--lux-accent-fill),
            var(--lux-shadow-2);
    }
    .mcb__count {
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
