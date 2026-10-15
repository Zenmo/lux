<script lang="ts">
    /**
     * NETLOAD HEATMAP — 12 months × 24 hours, behind Energy > Grid load > Heatmap.
     *
     * All the math and the colour ramp live in `../netloadHeatmap.ts`; this component only handles
     * layout, the honesty rules below, and the legend.
     *
     * Colourblind rule: magnitude lives in lightness (white = nothing, saturated = full), which isn't a
     * colour channel, so that half is safe on its own. Sign is carried by a '+' (offtake) / '-' (feed-in)
     * glyph in every cell, spelled out in the tooltip, and named per band in the legend — never by hue
     * alone.
     */
    import ChartPanel from "../output/ChartPanel.svelte"
    import {
        HEAT_SCALES,
        heatMonths,
        monthHourPeakGrid,
        heatScaleRef,
        heatBandsPresent,
        netloadHeatmapOption,
        fmtCompact,
        heatCellTextFits,
        type HeatScaleId,
        type HeatNetLoad,
        type HeatCellText,
    } from "../../netloadHeatmap.js"
    import { t, tf } from "../../i18n/labels.js"

    let {
        /** The chronological quarter-hour series over the year, kW: `/results.yearBalance_kW` for the whole area. */
        series_kW = null,
        /** `/results.timeParameters.timeStep_h`; defaults to 0.25 when absent. */
        timeStep_h = 0.25,
        /** `/results.netLoad` — scale bounds for "Max value" and "Grid capacity". */
        netLoad = null,
        /** Which of the three scale pills is active. ResultsPanel already owns those buttons, hence a prop. */
        scale = "max",
        /** true = this component draws its own three pills (for places without their own toolbar). */
        pills = false,
        /** Text shown in the header naming the scope being viewed. */
        scopeLabel = "",
        height = 340,
    }: {
        series_kW?: number[] | null
        timeStep_h?: number
        netLoad?: HeatNetLoad | null
        scale?: HeatScaleId
        pills?: boolean
        scopeLabel?: string
        height?: number
    } = $props()

    /** Only relevant when `pills` is true; otherwise the parent drives it via `scale`. */
    let ownScale = $state<HeatScaleId>("max")
    const activeScale = $derived<HeatScaleId>(pills ? ownScale : scale)

    /** Sign or full value in each cell. Defaults to sign: nobody reads 288 numbers at once. */
    let cellText = $state<HeatCellText>("sign")

    /** Panel width, to know whether a value still fits in a cell. */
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

    const hasSeries = $derived(Array.isArray(series_kW) && series_kW.length > 0)
    const grid = $derived(
        hasSeries ? monthHourPeakGrid(series_kW, timeStep_h) : null,
    )
    const ref = $derived(heatScaleRef(activeScale, netLoad, grid))
    const bands = $derived(heatBandsPresent(grid, ref.ref_kW))
    const canDraw = $derived(grid != null && ref.ref_kW != null)
    /** Does the value still fit in a cell at this width? Same rule the option builder uses. */
    const valuesFit = $derived(heatCellTextFits(widthPx, "value"))

    const coverage = $derived(
        grid
            ? tf("heat.samples", {
                  used: grid.samplesUsed.toLocaleString("nl-NL"),
                  expected: grid.samplesExpected.toLocaleString("nl-NL"),
              })
            : "",
    )

    function cellWhere(c: { month: number; hour: number } | null): string {
        return c
            ? tf("heat.tooltipWhen", {
                  month: heatMonths()[c.month].toLowerCase(),
                  from: c.hour,
                  to: (c.hour + 1) % 24,
              })
            : "—"
    }
</script>

<div class="hm" bind:this={wrapEl} data-testid="netload-heatmap">
    {#if scopeLabel}
        <p class="hm__scope">
            {t("heat.viewing")}
            <b>{scopeLabel}</b>
        </p>
    {/if}

    {#if pills}
        <!-- Drawn only where the parent has no toolbar of its own; the active pill is a filled shape WITH
         a check mark, so the choice isn't colour-only. -->
        <div class="hm__pills" role="group" aria-label={t("heat.scaleGroup")}>
            {#each HEAT_SCALES as s (s.id)}
                <button
                    type="button"
                    class="hm__pill"
                    class:hm__pill--on={ownScale === s.id}
                    aria-pressed={ownScale === s.id}
                    onclick={() => (ownScale = s.id)}
                >
                    {#if ownScale === s.id}
                        <svg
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
                            <path d="M20 6 9 17l-5-5" />
                        </svg>
                    {/if}
                    {t(s.labelKey)}
                </button>
            {/each}
        </div>
    {/if}

    {#if !hasSeries}
        <!-- Never a fabricated number: without a series there's no grid, only this notice. -->
        <p class="hm__blocked" data-testid="netload-heatmap-nodata">
            {t("heat.blockedTitle")}
            {tf("heat.blockedNote", { field: "/results.yearBalance_kW" })}
        </p>
    {:else if ref.blocked}
        <p class="hm__blocked" data-testid="netload-heatmap-noscale">
            {ref.blocked}
        </p>
    {:else if canDraw && grid}
        <div class="hm__toolbar">
            <p class="hm__ref">
                {ref.label}:
                <b>{ref.ref_kW != null ? fmtCompact(ref.ref_kW) : "—"}</b>
                = 100 %
                {#if !ref.known}<span class="hm__est">
                        {t("common.estimated")}
                    </span>{/if}
            </p>
            <!-- Never a dead toggle: if the value doesn't fit a cell, that's stated, and the sign stays shown. -->
            <label class="hm__toggle">
                <input
                    type="checkbox"
                    checked={cellText === "value"}
                    onchange={(e) =>
                        (cellText = (e.currentTarget as HTMLInputElement)
                            .checked
                            ? "value"
                            : "sign")}
                />
                {t("heat.numbersInCells")}
                {#if cellText === "value" && !valuesFit}
                    <span class="hm__est">{t("heat.tooNarrow")}</span>
                {/if}
            </label>
        </div>

        <ChartPanel
            build={() => netloadHeatmapOption({ grid, ref, cellText, widthPx })}
            {height}
            label={`${t("results.chartTitle.netbelasting")} heatmap ${ref.label}`}
        />

        <!-- Legend: each band with its words AND its kW range, only for bands actually present in this
         grid — a legend showing colours that aren't there would be dishonest. -->
        <div class="hm__legend">
            <p class="hm__legend-head">{t("heat.whatCellsMean")}</p>
            <ul class="hm__bands">
                {#each bands as b (b.sign + b.fromPct)}
                    <li class="hm__band">
                        <span
                            class="hm__swatch"
                            style="background:{b.color}"
                            aria-hidden="true"
                        ></span>
                        <span class="hm__band-sign" aria-hidden="true">
                            {b.sign === "feedin" ? "-" : "+"}
                        </span>
                        <span class="hm__band-words">{b.words}</span>
                        <span class="hm__band-range">{b.range}</span>
                    </li>
                {/each}
            </ul>
            <p class="hm__legend-foot">
                {tf("heat.signNote", { plus: "+", minus: "-" })}
                {tf("heat.colourNote", { toggle: t("heat.numbersInCells") })}
            </p>
        </div>

        <div class="hm__facts">
            <p>
                {t("heat.strongestFeedin")}
                <b>
                    {grid.peakFeedin
                        ? fmtCompact(Math.abs(grid.peakFeedin.value_kW))
                        : "—"}
                </b>
                ({cellWhere(grid.peakFeedin)}) · {t("heat.strongestOfftake")}
                <b>
                    {grid.peakDelivery
                        ? fmtCompact(grid.peakDelivery.value_kW)
                        : "—"}
                </b>
                ({cellWhere(grid.peakDelivery)}).
            </p>
            <p>{ref.provenance}</p>
            <!-- The one methodological caveat is shown on screen here, not just in a comment. -->
            <p>
                {tf("heat.methodNote", {
                    strongest: t("heat.strongestQuarter"),
                    field: coverage,
                    single: t("heat.single"),
                    results: "/results-data",
                })}
            </p>
        </div>
    {/if}
</div>

<style>
    .hm {
        width: 100%;
    }
    .hm__scope {
        margin: 0 0 0.5rem;
        font-size: var(--lux-text-sm);
        color: var(--lux-text);
        text-align: center;
    }

    .hm__pills {
        display: flex;
        flex-wrap: wrap;
        gap: 0.375rem;
        justify-content: center;
        margin-bottom: 0.5rem;
    }
    .hm__pill {
        display: inline-flex;
        align-items: center;
        gap: 0.3rem;
        padding: 0.25rem 0.625rem;
        border-radius: 999px;
        border: 1px solid var(--lux-border);
        background: var(--lux-surface);
        color: var(--lux-text);
        font-size: var(--lux-text-xs);
        line-height: 1.4;
        cursor: pointer;
    }
    .hm__pill:hover {
        border-color: var(--lux-border-strong);
    }
    /* The active pill is recognisable by its check mark and bold word, not by colour alone. */
    .hm__pill--on {
        background: var(--lux-surface-2);
        border-color: var(--lux-border-strong);
        font-weight: 700;
    }

    .hm__toolbar {
        display: flex;
        flex-wrap: wrap;
        align-items: baseline;
        justify-content: space-between;
        gap: 0.5rem;
        margin-bottom: 0.25rem;
    }
    .hm__ref {
        margin: 0;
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
    .hm__toggle {
        display: inline-flex;
        align-items: center;
        gap: 0.3rem;
        font-size: var(--lux-text-xs);
        color: var(--lux-text-faint);
        cursor: pointer;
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

    .hm__legend {
        margin-top: 0.5rem;
    }
    .hm__legend-head {
        margin: 0 0 0.25rem;
        font-size: var(--lux-text-xs);
        font-weight: 700;
        color: var(--lux-text);
    }
    .hm__bands {
        margin: 0;
        padding: 0;
        list-style: none;
        display: grid;
        gap: 0.125rem 0.75rem;
    }
    @media (min-width: 30rem) {
        .hm__bands {
            grid-template-columns: 1fr 1fr;
        }
    }
    .hm__band {
        display: grid;
        grid-template-columns: 0.875rem 0.75rem 1fr auto;
        align-items: center;
        gap: 0.375rem;
        font-size: var(--lux-text-xs);
        color: var(--lux-text);
    }
    /* corner-audit: exempt — band legend swatch, 14x14px. Too small for the house corner notch to read
     as anything but a rendering fault; bands must look identical to each other so the +/- sign and
     words stay the carriers. */
    .hm__swatch {
        width: 0.875rem;
        height: 0.875rem;
        border-radius: 0.1875rem;
        border: 1px solid var(--lux-border-strong);
    }
    .hm__band-sign {
        font-weight: 700;
        text-align: center;
    }
    .hm__band-words {
        color: var(--lux-text);
    }
    .hm__band-range {
        color: var(--lux-text-faint);
        font-variant-numeric: tabular-nums;
    }
    .hm__legend-foot {
        margin: 0.375rem 0 0;
        font-size: var(--lux-text-xs);
        color: var(--lux-text-faint);
    }

    .hm__facts {
        margin-top: 0.5rem;
        display: grid;
        gap: 0.25rem;
    }
    .hm__facts p {
        margin: 0;
        font-size: var(--lux-text-xs);
        color: var(--lux-text-faint);
    }
</style>
