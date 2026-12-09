<script lang="ts">
    // Renders legend rows for whichever `groups` MapView hands it — the legend on the map
    // (components/map/MapDrawer.svelte) renders this component, so there's one definition of a legend
    // row rather than two colour tables that could drift apart. This component is DOM-only: it knows
    // nothing about MapLibre. Every colour arrives as `var(--dv-…)` or `var(--lux-…)` from the caller,
    // never as a hex literal here, with an `opacity` when the map paints that colour translucent.
    //
    // COLOURBLIND RULE: colour never carries meaning alone. Each row carries three cues: (1) a swatch
    // whose SHAPE mirrors the shape drawn on the map — fill, dot, ring, line, triangle or diamond, (2) the label in words,
    // and (3) the count in digits where known. A row may also give a `size`: the shape is then drawn
    // smaller inside its swatch, and the labels still start on one line.
    //
    // A group may carry an ⓘ right after its title that explains the layer: what it shows and how to read
    // it. It is the same ⓘ as in the input and results panels.
    import InfoPopover from "../components/common/InfoPopover.svelte"
    import { t } from "../i18n/labels"
    import type { LegendGroup } from "./mapChrome.svelte.js"

    let { groups = [] }: { groups?: LegendGroup[] } = $props()

    const shown = $derived(
        (groups ?? []).filter(
            (group) => group && group.rows && group.rows.length,
        ),
    )
</script>

{#each shown as group (group.title)}
    <div class="mlg__group">
        <div class="mlg__ghead">
            <p class="mlg__gtitle">
                {group.title}{#if group.note}<span class="mlg__gnote">
                        {group.note}
                    </span>{/if}
            </p>
            {#if group.info}<InfoPopover
                    title={group.info.name}
                    info={group.info.text}
                />{/if}
        </div>
        <div class="mlg__rows">
            {#each group.rows as row (row.label)}
                <div class="mlg__item">
                    <span
                        class="mlg__row"
                        data-testid="map-legend-row"
                        data-shape={row.shape || "square"}
                    >
                        <!-- class:-directives instead of a composed class string, so the compiler sees all the
             shape classes and doesn't prune them as "unused CSS". -->
                        {#if row.colors?.length}<span class="mlg__strip">
                                {#each row.colors as stripColor, index (index)}<span
                                        class="mlg__strip-cell"
                                        style:background={stripColor}
                                    ></span>{/each}
                            </span>{:else}<span
                            class="mlg__sw"
                            class:mlg__sw--square={(row.shape || "square")
                                === "square"}
                            class:mlg__sw--dot={row.shape === "dot"}
                            class:mlg__sw--ring={row.shape === "ring"}
                            class:mlg__sw--line={row.shape === "line"}
                            class:mlg__sw--triangle={row.shape === "triangle"}
                            class:mlg__sw--diamond={row.shape === "diamond"}
                            class:mlg__sw--dashed={row.dashed}
                            class:mlg__sw--outlined={!!row.outline}
                            class:mlg__sw--outline-dashed={!!row.outline
                                && row.outlineDashed}
                            style="--sw:{row.color || 'var(--lux-text-muted)'}"
                            style:--sw-outline={row.outline}
                            style:opacity={row.opacity}
                            style:scale={row.size}
                        ></span>{/if}
                        <span class="mlg__label">{row.label}</span>
                        {#if row.count != null}<span class="mlg__n">
                                {row.count}
                            </span>{/if}
                    </span>
                    {#if row.note}<span class="mlg__rownote">
                            {row.note}
                        </span>{/if}
                </div>
            {/each}
        </div>
    </div>
{/each}
{#if !shown.length}
    <p class="mlg__rownote">{t("mapLegend.empty")}</p>
{/if}

<style>
    .mlg__group {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-1);
    }
    /* A group is one column of rows, however many it has. */
    .mlg__rows {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-1);
    }
    .mlg__item {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-1);
    }
    /* The title with its ⓘ right after it. The ⓘ is taller than a line of the legend's text, so it reaches
     into the space around the line instead of making the line taller. */
    .mlg__ghead {
        display: flex;
        align-items: flex-start;
        gap: var(--lux-space-1);
    }
    .mlg__ghead > :global(button) {
        margin: -4px 0;
    }
    /* The lines of text sit close together, here and in the rows: the legend is kept small, and a
     heading or a label that runs onto a second line then still reads as one. */
    .mlg__gtitle {
        font-family: var(--lux-font-heading);
        font-size: var(--lux-text-xs);
        line-height: 1.35;
        font-weight: 700;
        letter-spacing: 0.03em;
        color: var(--lux-text-faint);
    }
    /* block: the note is a sentence about the group, not a continuation of its title. */
    .mlg__gnote {
        display: block;
        margin-top: 2px;
        font-weight: 400;
        letter-spacing: 0;
        color: var(--lux-text-faint);
    }

    .mlg__row {
        display: flex;
        align-items: center;
        gap: var(--lux-space-1_5);
        font-size: var(--lux-text-xs);
        line-height: 1.35;
        color: var(--lux-text-muted);
    }
    .mlg__label {
        min-width: 0;
    }
    /* The number stands clear of the words before it. */
    .mlg__n {
        margin-left: auto;
        padding-left: var(--lux-space-3);
        font-variant-numeric: tabular-nums;
        font-weight: 700;
        color: var(--lux-text);
    }
    /* Where the window has the room, the legend is wider: more space before the numbers. */
    @container lux-window (min-width: 1440px) {
        .mlg__n {
            padding-left: var(--lux-space-5);
        }
    }
    .mlg__rownote {
        font-size: var(--lux-text-xs);
        line-height: 1.35;
        color: var(--lux-text-faint);
    }

    /* The swatch shapes mirror what the map draws: a fill (building/area), a dot (connection/charger),
     a ring (the selection outline — the map draws a thick border, not a fill), a line (the grid), a
     triangle (the smaller grid nodes) and a diamond (the larger ones). Shape alone already tells rows
     apart; colour is on top of that. */
    .mlg__sw {
        display: inline-block;
        flex: none;
        background: var(--sw);
    }
    /* corner-audit: exempt — legend swatch, 13x10px; its shape IS the cue (square vs dot vs ring vs
     line), so it must not take the house corner and drift away from the other three. */
    .mlg__sw--square {
        width: 13px;
        height: 10px;
        border-radius: 2px;
    }
    /* As wide as the square swatch, so the labels of dot rows and square rows start on one line. */
    .mlg__sw--dot {
        width: 13px;
        height: 13px;
        border-radius: var(--lux-radius-full);
    }
    .mlg__sw--ring {
        width: 12px;
        height: 12px;
        border-radius: var(--lux-radius-full);
        background: transparent;
        border: 2.5px solid var(--sw);
    }
    /* corner-audit: exempt — legend line swatch, 16x3px; same family as .mlg__sw--square. */
    .mlg__sw--line {
        width: 16px;
        height: 3px;
        border-radius: 1px;
    }
    /* Both as wide as the square swatch too, so every label starts on one line. */
    .mlg__sw--triangle {
        width: 13px;
        height: 11px;
        clip-path: polygon(50% 0, 100% 100%, 0 100%);
    }
    .mlg__sw--diamond {
        width: 13px;
        height: 13px;
        clip-path: polygon(50% 0, 100% 50%, 50% 100%, 0 50%);
    }
    .mlg__strip {
        display: inline-flex;
        flex: none;
        height: 10px;
        border-radius: 2px;
        overflow: hidden;
    }
    .mlg__strip-cell {
        width: 5px;
        height: 100%;
    }
    .mlg__sw--dashed {
        background: repeating-linear-gradient(
            90deg,
            var(--sw) 0 4px,
            transparent 4px 7px
        );
    }
    /* The outline the map draws around the shape. It also keeps a white swatch visible on a white panel. */
    .mlg__sw--outlined {
        box-sizing: border-box;
        border: 1.5px solid var(--sw-outline);
    }
    .mlg__sw--outline-dashed {
        border-style: dashed;
    }
</style>
