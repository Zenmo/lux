<script lang="ts">
    // Renders legend rows for whichever `groups` MapView hands it — the legend on the map
    // (components/map/MapDrawer.svelte) renders this component, so there's one definition of a legend
    // row rather than two colour tables that could drift apart. This component is DOM-only: it knows
    // nothing about MapLibre. Every colour arrives as `var(--dv-…)` or `var(--lux-…)` from the caller,
    // never as a hex literal here, with an `opacity` when the map paints that colour translucent.
    //
    // COLOURBLIND RULE: colour never carries meaning alone. Each row carries three cues: (1) a swatch
    // whose SHAPE mirrors the shape drawn on the map — fill, dot, ring, line, triangle or diamond, (2) the label in words,
    // and (3) the count in digits where known. A map-layer class adds one more: its `rank`, the class
    // number. A row may also give a `size`: the shape is then drawn smaller inside its swatch, and the
    // labels still start on one line.
    import { t } from "../i18n/labels"
    import type { LegendGroup } from "./mapChrome.svelte.js"

    let { groups = [] }: { groups?: LegendGroup[] } = $props()

    const shown = $derived(
        (groups ?? []).filter(
            (group) => group && group.rows && group.rows.length,
        ),
    )
    // A long group continues in a next column, so the legend stays low.
    const ROWS_PER_COLUMN = 5
</script>

{#each shown as group (group.title)}
    <div class="mlg__group">
        <p class="mlg__gtitle">
            {group.title}{#if group.note}<span class="mlg__gnote">
                    {group.note}
                </span>{/if}
        </p>
        <div
            class="mlg__rows"
            style:grid-template-rows="repeat({Math.min(
                group.rows.length,
                ROWS_PER_COLUMN,
            )}, auto)"
        >
            {#each group.rows as row (row.label)}
                <div class="mlg__item">
                    <span
                        class="mlg__row"
                        data-testid="map-legend-row"
                        data-shape={row.shape || "square"}
                    >
                        <!-- `rank: null` marks the "no value" row: a dash where a class shows its number, so it never
             reads as class 1. -->
                        {#if row.rank !== undefined}
                            <span
                                class="mlg__rank"
                                class:mlg__rank--none={row.rank == null}
                            >
                                {row.rank ?? "-"}
                            </span>
                        {/if}
                        <!-- class:-directives instead of a composed class string, so the compiler sees all the
             shape classes and doesn't prune them as "unused CSS". -->
                        <span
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
                            style="--sw:{row.color || 'var(--lux-text-muted)'}"
                            style:--sw-outline={row.outline}
                            style:opacity={row.opacity}
                            style:scale={row.size}
                        ></span>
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
    /* The rows run down a column and then start the next one. */
    .mlg__rows {
        display: grid;
        grid-auto-flow: column;
        gap: var(--lux-space-1) var(--lux-space-4);
    }
    .mlg__item {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-1);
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
    /* Where the window has the room, the legend is wider: more space before the numbers and between the
     columns of a group. */
    @media (min-width: 1440px) {
        .mlg__n {
            padding-left: var(--lux-space-5);
        }
        .mlg__rows {
            column-gap: var(--lux-space-5);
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

    .mlg__rank {
        display: inline-grid;
        place-items: center;
        flex: none;
        width: 18px;
        height: 18px;
        border-radius: var(--lux-radius-sm);
        border: 1px solid var(--lux-border);
        background: var(--lux-surface-2);
        font-weight: 700;
        color: var(--lux-text);
    }
    .mlg__rank--none {
        color: var(--lux-text-faint);
    }
</style>
