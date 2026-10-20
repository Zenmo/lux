<script lang="ts">
    /**
     * NETLOAD HEATMAP — 12 months × 24 hours, behind Energy > Grid load > Heatmap.
     *
     * The cells and the scales a selection is offered come from the server; the colours live in
     * `../netloadHeatmap.ts`. This component lays out the scale buttons, the grid, and one scale bar under it.
     * How to read it is in the chart's info bubble.
     *
     * Colourblind rule: magnitude lives in how full the colour is (near zero it fades into the panel), and
     * sign in the hue: blue for offtake, gold for feed-in, the pair colour-blind readers keep apart best. Red
     * is only for cells above the scale. The scale bar names all three, and the tooltip spells it out per cell.
     */
    import ChartPanel from "../output/ChartPanel.svelte"
    import {
        HEAT_SCALE_LABEL,
        heatGridOf,
        heatScaleRef,
        heatScaleSteps,
        heatHasOverScale,
        netloadHeatmapOption,
        fmtCompact,
        type HeatScaleId,
        type HeatNetLoad,
        type ServedHeatmap,
    } from "../../netloadHeatmap.js"
    import { t, tf } from "../../i18n/labels.js"
    import { themeState } from "../../theme.svelte.js"

    let {
        /** The results' `netLoadHeatmap`: per month and hour of the day, the strongest net quarter hour. */
        heatmap = null,
        /** The results' `netLoad`, for the grid capacity. */
        netLoad = null,
        /** The scales the server offers this selection, in its order. */
        scales = [],
        /** The chosen scale. */
        scale = "LARGEST_PEAK",
        /** Called with the scale picked from the buttons. */
        onscale = undefined,
        height = 340,
    }: {
        heatmap?: ServedHeatmap | null
        netLoad?: HeatNetLoad | null
        scales?: readonly HeatScaleId[]
        scale?: HeatScaleId
        onscale?: (scale: HeatScaleId) => void
        height?: number
    } = $props()

    const grid = $derived(heatGridOf(heatmap))
    const ref = $derived(heatScaleRef(scale, heatmap, netLoad))
    const overScale = $derived(heatHasOverScale(grid, ref.ref_kW))
    // The steps read the theme's colours, so they are worked out again when the theme switches.
    const feedinSteps = $derived(
        themeState.current && [...heatScaleSteps("feedin")].reverse(),
    )
    const offtakeSteps = $derived(
        themeState.current && heatScaleSteps("offtake"),
    )
</script>

<div class="hm" data-testid="netload-heatmap">
    {#if grid == null}
        <!-- Never a fabricated number: without a series there's no grid, only this notice. -->
        <p class="hm__blocked" data-testid="netload-heatmap-nodata">
            {t("heat.blockedTitle")}
        </p>
    {:else}
        <!-- The scales share the full width, one equal button each. -->
        <div class="hm__scale" role="radiogroup" aria-label={t("common.scale")}>
            {#each scales as id (id)}
                <button
                    type="button"
                    class="hm__btn"
                    class:is-on={scale === id}
                    role="radio"
                    aria-checked={scale === id}
                    onclick={() => onscale?.(id)}
                >
                    {t(HEAT_SCALE_LABEL[id])}
                </button>
            {/each}
        </div>

        {#if ref.blocked || ref.ref_kW == null}
            <p class="hm__blocked" data-testid="netload-heatmap-noscale">
                {ref.blocked}
            </p>
        {:else}
            <ChartPanel
                build={() => netloadHeatmapOption({ grid, ref })}
                {height}
                label={`${t("heat.panelTitle")} ${ref.label}`}
            />

            <!-- One scale bar from the same colour rule as the cells: feed-in on the left, offtake on the right,
             each as full as its share of 100 %. -->
            <div class="hm__bar" aria-hidden="true">
                <span class="hm__end">{fmtCompact(ref.ref_kW)}</span>
                <span class="hm__steps">
                    {#each feedinSteps as colour, i (i)}
                        <i style="background:{colour}"></i>
                    {/each}
                    <b class="hm__zero"></b>
                    {#each offtakeSteps as colour, i (i)}
                        <i style="background:{colour}"></i>
                    {/each}
                </span>
                <span class="hm__end">{fmtCompact(ref.ref_kW)}</span>
            </div>
            <div class="hm__words">
                <span>{t("common.feedin")}</span>
                <span>0</span>
                <span>{t("common.offtake")}</span>
            </div>
            {#if overScale}
                <p class="hm__over">
                    <i aria-hidden="true"></i>
                    {tf("heat.overScale", { scale: ref.inText })}
                </p>
            {/if}
        {/if}
    {/if}
</div>

<style>
    .hm {
        width: 100%;
    }

    /* The look of the buttons that pick a level elsewhere in the app (the Zonne-ambitie choice): separate
     buttons of equal width, a thin edge, and the chosen one with the accent edge and a light accent fill. */
    .hm__scale {
        display: flex;
        gap: var(--lux-space-1);
        margin-bottom: 6px;
    }
    .hm__btn {
        flex: 1;
        min-width: 0;
        padding: var(--lux-space-1_5) var(--lux-space-2);
        border: 1px solid var(--lux-border-strong);
        border-radius: var(--lux-radius-sm);
        background: var(--lux-surface);
        font: 600 var(--lux-text-xs) / 1.2 var(--lux-font-body);
        color: var(--lux-text-muted);
        cursor: pointer;
    }
    .hm__btn:hover {
        border-color: var(--lux-accent);
        color: var(--lux-accent);
    }
    .hm__btn.is-on {
        border-color: var(--lux-accent);
        background: var(--lux-accent-subtle);
        color: var(--lux-text);
    }
    .hm__btn:focus-visible {
        outline: 2px solid var(--lux-accent);
        outline-offset: 2px;
    }

    .hm__blocked {
        /* Square top-right corner: a real bordered panel, so it follows the house corner rule. */
        margin: 0;
        padding: 0.75rem;
        border: 1px dashed var(--lux-border-strong);
        border-radius: 0.375rem 0 0.375rem 0.375rem;
        font-size: var(--lux-text-sm);
        color: var(--lux-text);
    }

    .hm__bar {
        display: flex;
        align-items: center;
        gap: 6px;
        margin-top: 2px;
    }
    .hm__end {
        font-size: var(--lux-text-xs);
        color: var(--lux-text-faint);
        font-variant-numeric: tabular-nums;
        white-space: nowrap;
    }
    .hm__steps {
        display: flex;
        align-items: center;
        gap: 1px;
        flex: 1;
    }
    /* corner-audit: exempt — 8px scale steps. Too small for the house corner notch to read as anything but
     a rendering fault; the steps must look identical so only their colour differs. */
    .hm__steps i {
        flex: 1;
        height: 8px;
        border-radius: 1px;
    }
    .hm__zero {
        width: 1px;
        height: 12px;
        margin: 0 2px;
        background: var(--lux-text-faint);
    }
    /* Three columns, so the 0 stands under the middle line of the bar whatever the length of the two words. */
    .hm__words {
        display: grid;
        grid-template-columns: 1fr auto 1fr;
        font-size: var(--lux-text-xs);
        color: var(--lux-text-faint);
    }
    .hm__words > :last-child {
        text-align: right;
    }

    .hm__over {
        display: flex;
        align-items: center;
        gap: 6px;
        margin: 4px 0 0;
        font-size: var(--lux-text-xs);
        color: var(--lux-text-faint);
    }
    /* corner-audit: exempt — 10px legend swatch, the red of a cell above the scale. */
    .hm__over i {
        width: 10px;
        height: 10px;
        border-radius: 2px;
        background: var(--dv-cap);
    }
</style>
