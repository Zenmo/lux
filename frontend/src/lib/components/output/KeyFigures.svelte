<script lang="ts">
    // -- THE KENGETALLEN OF ONE CHART ---------------------------------------------------------------------
    // Issue #218: the numbers were there but had to be searched for. They now stand at the top of the chart
    // view, directly under its title, in two registers:
    //
    //   CARDS  the figures that ARE the chart — a card each, label above, number large.
    //   LIST   everything else, in the thin two-column rows this block has always used, folded shut until
    //          "Zie meer" is clicked. Reading the rest is a choice; missing the headline was not.
    //
    // NO HEADING OVER IT (Auke). It carried one — KENGETALLEN, small caps, plus the window word — and a
    // heading is what a block needs when it has to be FOUND. These cards are the first thing under the chart
    // title and they are plainly numbers with labels on them, so the word named what the reader could already
    // see, one line above the only picture on the screen.
    //
    // WHICH ROWS ARE CARDS IS NOT DECIDED HERE. `ChartView` marks them (`featured` on the row), because only
    // the branch that builds a chart's rows knows which of them is its headline.
    //
    // Cards are not a new shape for this app: `CompanyPanel` already prints its figures this way — label
    // above, value large, unit small beside it. This pulls the chart block into that same
    // language, denser, because it hangs in a 440px rail rather than an eight-card panel. Deliberately NO
    // colour per card: the app has a standing rule that colour is never the only carrier, and uniform cards
    // read more quietly behind a graph.
    import type { KeyFigureRow } from "./keyFigures"
    import type { InfoText } from "../../chartInfo.js"
    import InfoPopover from "../common/InfoPopover.svelte"
    import { t } from "../../i18n/labels"

    const infoOf = (info: string | InfoText): InfoText =>
        typeof info === "string" ? { what: info } : info

    let {
        rows,
        onlayout = undefined,
    }: {
        rows: readonly KeyFigureRow[]
        /** Folding the list changes the column's height, and the graphs are fitted around this block. */
        onlayout?: (() => void) | undefined
    } = $props()

    // Several of these share a screen on the Bedrijfsportaal's board, and two cards may hold the same chart,
    // so the fold's aria wiring cannot key off anything about the chart itself.
    const listId = $props.id()

    const cards = $derived(rows.filter((r) => r.featured))
    const listRows = $derived(rows.filter((r) => !r.featured))

    // Deliberately NOT reset when the chart changes: whoever opened the list once is reading the numbers, and
    // re-folding it under them on every view switch would take that back. It starts shut, which is what the
    // issue asks for.
    let listOpen = $state(false)

    function toggleList(): void {
        listOpen = !listOpen
        onlayout?.()
    }
</script>

{#snippet comparison(r: KeyFigureRow)}
    <!-- The difference is never colour alone: it carries its sign. -->
    {#if r.reference}
        <span class="kengetallen__reference">
            {t("rc.kf.current")}
            {r.reference}
            {#if r.delta}<span
                    class="kengetallen__delta"
                    data-tone={r.deltaTone}
                >
                    {r.delta}
                </span>{/if}
        </span>
    {:else if r.delta}
        <span class="kengetallen__delta" data-tone={r.deltaTone}>
            {r.delta}
        </span>
    {/if}
{/snippet}

{#if rows.length > 0}
    <div class="kengetallen" data-testid="rc-kf">
        {#if cards.length > 0}
            <div class="kengetallen__cards" data-count={cards.length}>
                {#each cards as r (r.label)}
                    <div
                        class="kengetallen__card"
                        data-wide={r.wide || undefined}
                        data-compact={r.compact || undefined}
                        data-centred={r.centred || undefined}
                    >
                        <span class="kengetallen__head">
                            <span class="kengetallen__label">{r.label}</span>
                            {#if r.info}<InfoPopover
                                    title={r.label}
                                    info={infoOf(r.info)}
                                />{/if}
                        </span>
                        <span class="kengetallen__value">
                            <span class="kengetallen__number">{r.value}</span>
                            {#if r.unit}<span class="kengetallen__unit">
                                    {r.unit}
                                </span>{/if}
                        </span>
                        {@render comparison(r)}
                    </div>
                {/each}
            </div>
        {/if}

        {#if listRows.length > 0}
            <!-- Open/shut is never colour alone: the caret turns, the word changes, and `aria-expanded` says so. -->
            <button
                type="button"
                class="kengetallen__more"
                data-testid="rc-kf-more"
                aria-expanded={listOpen}
                aria-controls={listId}
                onclick={toggleList}
            >
                <span class="kengetallen__caret" aria-hidden="true">
                    <svg
                        viewBox="0 0 24 24"
                        width="11"
                        height="11"
                        fill="none"
                        stroke="currentColor"
                        stroke-width="2.5"
                        stroke-linecap="round"
                        stroke-linejoin="round"
                    >
                        <path d="m6 9 6 6 6-6" />
                    </svg>
                </span>
                {listOpen ? t("rc.kf.less") : t("rc.kf.more")}
            </button>
            {#if listOpen}
                <div
                    class="kengetallen__list"
                    id={listId}
                    data-testid="rc-kf-list"
                >
                    {#each listRows as r (r.label)}
                        <div class="kengetallen__row">
                            <span class="kengetallen__rowlabel">
                                {r.label}
                                {#if r.info}<InfoPopover
                                        title={r.label}
                                        info={infoOf(r.info)}
                                    />{/if}
                            </span>
                            <span class="kengetallen__rowvalue">
                                {r.value}{#if r.unit}<span
                                        class="kengetallen__unit"
                                    >
                                        {r.unit}
                                    </span>{/if}
                            </span>
                            {@render comparison(r)}
                        </div>
                    {/each}
                </div>
            {/if}
        {/if}
    </div>
{/if}

<style>
    /* A CONTAINER, NOT A MEDIA QUERY. This block is drawn in two places of very different width — the 440px
     results rail (600px from 1600px up) and a card on the Bedrijfsportaal's board — and in both it is as
     wide as whatever holds it. The window says nothing useful about either, so the card grid asks the
     block's own width instead. */
    .kengetallen {
        container-type: inline-size;
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-2);
    }

    /* ---- the cards: the full width of the results surface, split evenly ----------------------------------------- */
    /* Two per row is the floor, and it is what four cards get in the 440px rail: four across there would leave
     ~96px per card, which a label like "Piek teruglevering" cannot live in. The rules below widen that only
     where the block itself is wide enough to carry it. */
    .kengetallen__cards {
        display: grid;
        gap: var(--lux-space-2);
        grid-template-columns: repeat(2, minmax(0, 1fr));
    }
    .kengetallen__cards[data-count="1"] {
        grid-template-columns: minmax(0, 1fr);
    }
    @container (min-width: 380px) {
        .kengetallen__cards[data-count="3"],
        .kengetallen__cards[data-count="6"] {
            grid-template-columns: repeat(3, minmax(0, 1fr));
        }
    }
    @container (min-width: 520px) {
        .kengetallen__cards[data-count="4"] {
            grid-template-columns: repeat(4, minmax(0, 1fr));
        }
    }
    .kengetallen__cards:has(> [data-compact]:nth-child(3) + [data-wide]) {
        grid-template-columns: repeat(3, minmax(0, 1fr));
    }
    .kengetallen__card[data-wide] {
        grid-column: 1 / -1;
    }
    .kengetallen__card[data-centred] {
        align-items: center;
        text-align: center;
    }
    .kengetallen__card[data-centred] .kengetallen__head,
    .kengetallen__card[data-centred] .kengetallen__value,
    .kengetallen__card[data-centred] .kengetallen__reference {
        justify-content: center;
    }
    .kengetallen__card[data-compact] {
        padding: var(--lux-space-1) var(--lux-space-2);
    }
    .kengetallen__card[data-compact] .kengetallen__number {
        font-size: var(--lux-text-base);
    }
    .kengetallen__card[data-compact] .kengetallen__value {
        margin-top: 2px;
    }
    .kengetallen__card {
        display: flex;
        flex-direction: column;
        min-width: 0;
        background: var(--lux-surface-2);
        border: 1px solid var(--lux-border);
        border-radius: var(--lux-radius-sm);
        padding: var(--lux-space-2);
    }
    /* The label, with the info icon in the corner of the card when the figure has one. */
    .kengetallen__head {
        display: flex;
        justify-content: space-between;
        align-items: flex-start;
        gap: 4px;
    }
    .kengetallen__head :global(button) {
        margin: -4px -4px -4px 0;
    }
    .kengetallen__label {
        font-size: var(--lux-text-xs);
        font-weight: 600;
        line-height: 1.25;
        color: var(--lux-text-muted);
        /* Labels like "Piek teruglevering (winterweek)" may break; the row grows to its tallest card. */
        overflow-wrap: anywhere;
    }
    /* The unit is a flex item of its own, so that "€ 1.234.567 /jaar" drops it to a second line in a narrow
     card instead of pushing the number out of the card. */
    .kengetallen__value {
        display: flex;
        flex-wrap: wrap;
        align-items: baseline;
        gap: 4px;
        margin-top: var(--lux-space-1);
    }
    .kengetallen__number {
        font: 700 var(--lux-text-lg)/1.15 var(--lux-font-heading);
        font-variant-numeric: tabular-nums;
        color: var(--lux-text);
    }
    .kengetallen__unit {
        font: 400 var(--lux-text-xs)/1 var(--lux-font-body);
        color: var(--lux-text-muted);
    }
    .kengetallen__delta {
        margin-top: 2px;
        font-size: var(--lux-text-xs);
        color: var(--lux-accent);
        font-variant-numeric: tabular-nums;
    }
    /* The same figure of the current situation, with the difference behind it. */
    .kengetallen__reference {
        display: flex;
        flex-wrap: wrap;
        align-items: baseline;
        gap: 2px 6px;
        margin-top: 2px;
        font-size: var(--lux-text-xs);
        color: var(--lux-text-muted);
        font-variant-numeric: tabular-nums;
    }
    .kengetallen__reference .kengetallen__delta {
        margin-top: 0;
        color: var(--lux-text-muted);
    }
    .kengetallen__delta[data-tone] {
        padding: 0 6px;
        border-radius: var(--lux-radius-sm);
    }
    .kengetallen__delta[data-tone="good"] {
        color: var(--lux-success-fg);
        background: var(--lux-success-bg);
    }
    .kengetallen__delta[data-tone="bad"] {
        color: var(--lux-danger-fg);
        background: var(--lux-danger-bg);
    }

    /* ---- the fold, and the thin rows behind it ------------------------------------------------------------------ */
    .kengetallen__more {
        align-self: flex-start;
        display: inline-flex;
        align-items: center;
        gap: var(--lux-space-1);
        padding: 2px 4px;
        margin: -2px -4px;
        border-radius: var(--lux-radius-sm);
        color: var(--lux-accent);
        font-family: inherit;
        font-size: var(--lux-text-xs);
        cursor: pointer;
    }
    .kengetallen__more:hover {
        color: var(--lux-accent-strong);
        text-decoration: underline;
        text-underline-offset: 2px;
    }
    .kengetallen__more:focus-visible {
        outline: 2px solid var(--lux-focus);
        outline-offset: 2px;
    }
    .kengetallen__caret {
        display: inline-flex;
        transition: transform var(--lux-transition);
    }
    .kengetallen__more[aria-expanded="true"] {
        font-weight: 700;
    }
    .kengetallen__more[aria-expanded="true"] .kengetallen__caret {
        transform: rotate(180deg);
    }

    /* Unchanged from the block this replaces: thin rows, two columns, filled row by row. */
    .kengetallen__list {
        display: grid;
        grid-template-columns: 1fr 1fr;
        column-gap: 14px;
    }
    .kengetallen__row {
        display: flex;
        justify-content: space-between;
        align-items: baseline;
        gap: 10px;
        padding: 3px 0;
        border-bottom: 1px solid var(--lux-border);
        font-size: var(--lux-text-sm);
    }
    /* The bottom ROW of each column keeps no rule. The grid fills row by row, so that is the last two cells. */
    .kengetallen__row:nth-last-of-type(-n + 2) {
        border-bottom: 0;
    }
    /* The label gives way before the value does: a long label breaks, the value stays on the first line. */
    .kengetallen__rowlabel {
        flex: 1 1 0;
        display: inline-flex;
        align-items: center;
        gap: 2px;
        color: var(--lux-text-muted);
        min-width: 0;
    }
    .kengetallen__rowlabel :global(button) {
        margin: -4px 0;
    }
    .kengetallen__rowvalue {
        font-weight: 800;
        font-variant-numeric: tabular-nums;
        white-space: nowrap;
        color: var(--lux-text);
    }
    .kengetallen__rowvalue .kengetallen__unit {
        margin-left: 4px;
    }
    /* In a thin row the current situation takes a line of its own, under the value. */
    .kengetallen__row:has(.kengetallen__reference) {
        flex-wrap: wrap;
    }
    .kengetallen__row .kengetallen__reference {
        flex-basis: 100%;
        justify-content: flex-end;
        margin-top: 0;
    }
</style>
