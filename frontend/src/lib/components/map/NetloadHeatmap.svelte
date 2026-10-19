<script lang="ts">
    /**
     * NETLOAD HEATMAP — 12 months × 24 hours, behind Energy > Grid load > Heatmap.
     *
     * The cells and the scales a selection is offered come from the server; the colour ramp lives in
     * `../netloadHeatmap.ts`. This component lays out the 100 % line, the grid and the colour legend. How to
     * read it is in the chart's info bubble.
     *
     * Colourblind rule: magnitude lives in lightness (white = nothing, saturated = full), which isn't a
     * colour channel, so that half is safe on its own. Sign is carried by a '+' (offtake) / '-' (feed-in)
     * glyph in every cell, spelled out in the tooltip, and on every band of the legend — never by hue
     * alone.
     */
    import ChartPanel from "../output/ChartPanel.svelte"
    import {
        heatGridOf,
        heatScaleRef,
        heatBandsPresent,
        netloadHeatmapOption,
        fmtCompact,
        type HeatScaleId,
        type HeatNetLoad,
        type ServedHeatmap,
    } from "../../netloadHeatmap.js"
    import { t } from "../../i18n/labels.js"

    let {
        /** The results' `netLoadHeatmap`: per month and hour of the day, the strongest net quarter hour. */
        heatmap = null,
        /** The results' `netLoad`, for the grid capacity. */
        netLoad = null,
        /** The chosen scale. The results column draws the buttons, from the scales the server offers. */
        scale = "LARGEST_PEAK",
        height = 340,
    }: {
        heatmap?: ServedHeatmap | null
        netLoad?: HeatNetLoad | null
        scale?: HeatScaleId
        height?: number
    } = $props()

    /** Panel width, to know whether the sign still fits in a cell. */
    let wrapEl = $state<HTMLDivElement | undefined>(undefined)
    let widthPx = $state(560)
    $effect(() => {
        const el = wrapEl
        if (!el) {
            return
        }
        const read = () => {
            widthPx = el.clientWidth || 560
        }
        read()
        let ro: ResizeObserver | undefined
        try {
            ro = new ResizeObserver(read)
            ro.observe(el)
        } catch {
            /* no ResizeObserver: initial measurement stands */
        }
        window.addEventListener("resize", read)
        return () => {
            ro?.disconnect()
            window.removeEventListener("resize", read)
        }
    })

    const grid = $derived(heatGridOf(heatmap))
    const ref = $derived(heatScaleRef(scale, heatmap, netLoad))
    const bands = $derived(heatBandsPresent(grid, ref.ref_kW))
</script>

<div class="hm" bind:this={wrapEl} data-testid="netload-heatmap">
    {#if grid == null}
        <!-- Never a fabricated number: without a series there's no grid, only this notice. -->
        <p class="hm__blocked" data-testid="netload-heatmap-nodata">
            {t("heat.blockedTitle")}
        </p>
    {:else if ref.blocked || ref.ref_kW == null}
        <p class="hm__blocked" data-testid="netload-heatmap-noscale">
            {ref.blocked}
        </p>
    {:else}
        <p class="hm__ref">
            {ref.label}:
            <b>{fmtCompact(ref.ref_kW)}</b>
            = 100 %
            {#if !ref.known}<span class="hm__est">
                    {t("common.estimated")}
                </span>{/if}
        </p>

        <ChartPanel
            build={() => netloadHeatmapOption({ grid, ref, widthPx })}
            {height}
            label={`${t("results.chartTitle.netbelasting")} heatmap ${ref.label}`}
        />

        <!-- Each band with its sign and kW range, only for bands present in this grid: a legend showing
         colours that aren't there would be dishonest. -->
        <ul class="hm__bands">
            {#each bands as b (b.sign + b.fromPct)}
                <li
                    class="hm__band"
                    aria-label={`${t(b.sign === "feedin" ? "common.feedin" : "common.offtake")} ${b.range}`}
                >
                    <span
                        class="hm__swatch"
                        style="background:{b.color}"
                        aria-hidden="true"
                    ></span>
                    <span class="hm__band-sign" aria-hidden="true">
                        {b.sign === "feedin" ? "-" : "+"}
                    </span>
                    <span class="hm__band-range" aria-hidden="true">
                        {b.range}
                    </span>
                </li>
            {/each}
        </ul>
    {/if}
</div>

<style>
    .hm {
        width: 100%;
    }

    .hm__ref {
        margin: 0 0 0.25rem;
        font-size: var(--lux-text-xs);
        color: var(--lux-text);
    }
    /* "estimated" is a word, not a tint — so the uncertainty reads without colour. */
    .hm__est {
        /* Square top-right corner: a real bordered box, so it follows the house corner rule. */
        margin-left: 0.3rem;
        padding: 0 0.3rem;
        border: 1px dashed var(--lux-border-strong);
        border-radius: 0.25rem 0 0.25rem 0.25rem;
        font-size: var(--lux-text-xs);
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

    .hm__bands {
        margin: 0.5rem 0 0;
        padding: 0;
        list-style: none;
        display: flex;
        flex-wrap: wrap;
        gap: 0.25rem 0.875rem;
    }
    .hm__band {
        display: inline-flex;
        align-items: center;
        gap: 0.25rem;
        font-size: var(--lux-text-xs);
        color: var(--lux-text);
    }
    /* corner-audit: exempt — band legend swatch, 14x14px. Too small for the house corner notch to read
     as anything but a rendering fault; bands must look identical to each other so the +/- sign and
     range stay the carriers. */
    .hm__swatch {
        width: 0.875rem;
        height: 0.875rem;
        border-radius: 0.1875rem;
        border: 1px solid var(--lux-border-strong);
    }
    .hm__band-sign {
        font-weight: 700;
    }
    .hm__band-range {
        color: var(--lux-text-faint);
        font-variant-numeric: tabular-nums;
    }
</style>
