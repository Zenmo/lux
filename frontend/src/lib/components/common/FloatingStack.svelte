<script lang="ts">
    // LAYOUT ONLY — the fixed left-hand column that floating panels stack in, one under the other.
    //
    // It exists for the energy-hub selection screen, where the "Energiehub samenstellen" prompt box and
    // the filter panel that picks the hub's members have to read as one unit: prompt on top, picker
    // directly underneath, both starting right below the top strip. That is the original's layout —
    // `f_startEnergyHubConfiguration` opens `gr_filterInterface` and moves it under the prompt box with
    // `gr_filterInterface.setPos(170, 580)`.
    //
    // The geometry is the one the panels used to carry themselves: `--lux-header-offset` down from the
    // top, and clear of the docked left rail via `--lux-dock-left-clear` from `lg` up. Panels rendered
    // in here are passed `floating={false}` so they drop their own positioning and let this column place
    // them; the column, not the panel, owns the scrolling when the stack outgrows the window.
    import type { Snippet } from "svelte"

    let {
        children,
        testid = undefined,
    }: {
        children: Snippet
        testid?: string
    } = $props()
</script>

<div class="fs" data-testid={testid}>
    {@render children()}
</div>

<style>
    /* Starts where the map's own top-left control starts, because during a hub selection this column IS what
     stands there: the filter button is hidden and the panel it would open is inside this stack instead. Stops
     short of the two layer buttons in the bottom-left corner, on the same arithmetic the filter panel uses on
     its own, so a long picker scrolls rather than covering them. */
    .fs {
        position: fixed;
        left: var(--lux-space-3);
        right: var(--lux-space-3);
        top: var(--lux-map-controls-top);
        z-index: 26;
        max-height: calc(
            100vh - var(--lux-map-controls-top) - 2 * var(--lux-map-layer-btn) -
                var(--lux-space-2) - 2 * var(--lux-zone-gap)
        );
        overflow-y: auto;
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-1_5);
    }
    /* Clear of the docked rails, exactly as the panels themselves do from `lg` up. Narrower than the
     560px the prompt box used on its own: a column two panels deep reads better at one card width,
     and the box's own body wraps to a single column at this size. */
    @media (min-width: 1024px) {
        .fs {
            left: var(--lux-dock-left-clear);
            right: auto;
            width: min(
                380px,
                calc(
                    100vw - var(--lux-dock-left-clear) -
                        var(--lux-dock-right-clear) - 2 * var(--lux-zone-gap)
                )
            );
        }
    }

    /* The column scrolls without a visible scrollbar, like the rails either side of it. */
    .fs {
        scrollbar-width: none;
    }
    .fs::-webkit-scrollbar {
        display: none;
    }
</style>
