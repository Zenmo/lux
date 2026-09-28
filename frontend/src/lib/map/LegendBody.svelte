<script>
    // Renders legend rows for whichever `groups` MapView hands it — the legend window on the map
    // (components/map/MapLegendWindow.svelte) renders this component, so there's one definition of a legend
    // row rather than two colour tables that could drift apart. This component is DOM-only: it knows
    // nothing about MapLibre. Every colour arrives as `var(--dv-…)` or `var(--lux-…)` from the caller,
    // never as a hex literal here, with an `opacity` when the map paints that colour translucent, and an
    // `edge` when the map draws the outline in another colour than the fill.
    //
    // COLOURBLIND RULE: colour never carries meaning alone. Each row carries three cues: (1) a swatch
    // whose SHAPE mirrors the shape drawn on the map — fill, dot, ring or line, (2) the label in words,
    // and (3) the count in digits where known. A map-layer class adds two more: its `rank`, the number
    // drawn on the building, and a bar as thick as that building's outline (`lineWidth`).
    //
    // A group may carry a `demoId`; if that id is registered (lib/demoData.ts), the group shows the same
    // DEMO DATA badge as the layers panel. DemoBadge itself refuses to draw for an unregistered id, so
    // this can't stay on by accident, and it may never be removed while the id is still registered.
    import DemoBadge from "../components/map/DemoBadge.svelte"
    import { t } from "../i18n/labels"

    let { groups = [] } = $props()

    const shown = $derived(
        (groups ?? []).filter(
            (group) => group && group.rows && group.rows.length,
        ),
    )
</script>

{#each shown as group (group.title)}
    <div class="mlg__group">
        <p class="mlg__gtitle">
            {group.title}{#if group.note}<span class="mlg__gnote">
                    {group.note}
                </span>{/if}
        </p>
        {#if group.demoId}<p class="mlg__gdemo">
                <DemoBadge id={group.demoId} compact />
            </p>{/if}
        {#each group.rows as row (row.label)}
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
                <!-- class:-directives instead of a composed class string, so the compiler sees all four
             shape classes and doesn't prune them as "unused CSS". -->
                <span
                    class="mlg__sw"
                    class:mlg__sw--square={(row.shape || "square") === "square"}
                    class:mlg__sw--dot={row.shape === "dot"}
                    class:mlg__sw--ring={row.shape === "ring"}
                    class:mlg__sw--line={row.shape === "line"}
                    class:mlg__sw--dashed={row.dashed}
                    style="--sw:{row.color || 'var(--lux-text-muted)'}"
                    style:--sw-edge={row.edge}
                    style:opacity={row.opacity}
                ></span>
                {#if row.lineWidth !== undefined}
                    <!-- The outline on the map has the edge colour when the row has one, so this bar has it too. -->
                    <span
                        class="mlg__width"
                        class:mlg__width--none={row.lineWidth == null}
                        style={row.lineWidth == null
                            ? undefined
                            : `height:${row.lineWidth}px;background:${row.edge || row.color}`}
                    ></span>
                {/if}
                <span class="mlg__label">{row.label}</span>
                {#if row.count != null}<span class="mlg__n">
                        {row.count}
                    </span>{/if}
            </span>
            {#if row.note}<span class="mlg__rownote">{row.note}</span>{/if}
        {/each}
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
    .mlg__gtitle {
        font-family: var(--lux-font-heading);
        font-size: var(--lux-text-xs);
        font-weight: 700;
        letter-spacing: 0.08em;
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
    .mlg__gdemo {
        margin-top: 2px;
    }

    .mlg__row {
        display: flex;
        align-items: center;
        gap: var(--lux-space-1_5);
        font-size: var(--lux-text-xs);
        color: var(--lux-text-muted);
    }
    .mlg__label {
        min-width: 0;
    }
    .mlg__n {
        margin-left: auto;
        font-variant-numeric: tabular-nums;
        font-weight: 700;
        color: var(--lux-text);
    }
    .mlg__rownote {
        font-size: var(--lux-text-xs);
        line-height: 1.35;
        color: var(--lux-text-faint);
    }

    /* The four swatch shapes mirror what the map draws: a fill (building/area), a dot
     (connection/transformer/charger), a ring (the selection outline — the map draws a thick border,
     not a fill) and a line (the grid). Shape alone already tells rows apart; colour is on top of that. */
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
        /* A thin edge, like the grey outline of the AnyLogic legend squares. It keeps a white class visible on
         a white legend. A row with its own `edge` shows that colour instead, the same outline the map draws:
         PV's white "geen opwek" class has a light grey one. */
        box-shadow: inset 0 0 0 1px var(--sw-edge, var(--lux-border-strong));
    }
    .mlg__sw--dot {
        width: 10px;
        height: 10px;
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
    .mlg__sw--dashed {
        background: repeating-linear-gradient(
            90deg,
            var(--sw) 0 4px,
            transparent 4px 7px
        );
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
    /* corner-audit: exempt — legend outline-width mark, 14px wide; same family as .mlg__sw--line. */
    .mlg__width {
        display: inline-block;
        width: 14px;
        border-radius: 1px;
        flex: none;
    }
    .mlg__width--none {
        height: 1px;
        background: var(--lux-border-strong);
    }
</style>
