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
    /* Starts in the map's top row of controls, right of the legend button. During a hub selection the filter
     button is hidden, so the legend button stands alone in the corner and this column takes the place next
     to it: the panel the filter button would open is inside this stack instead. Stops one gutter above the
     bottom of the window, level with the rails, so a long picker scrolls. */
    .fs {
        --fs-left: calc(
            var(--lux-space-3) + var(--lux-map-control) + var(--lux-space-2)
        );
        position: fixed;
        left: var(--fs-left);
        right: var(--lux-space-3);
        top: var(--lux-map-controls-top);
        z-index: 26;
        max-height: calc(
            100vh - var(--lux-map-controls-top) - var(--lux-zone-gap)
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
            --fs-left: calc(
                var(--lux-dock-left-clear) + var(--lux-map-control) +
                    var(--lux-zone-gap)
            );
            right: auto;
            width: min(
                380px,
                calc(
                    100vw - var(--fs-left) - var(--lux-dock-right-clear) - 2 *
                        var(--lux-zone-gap)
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
