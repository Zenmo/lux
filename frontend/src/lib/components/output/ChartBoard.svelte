<script lang="ts">
    // ── THE CHART BOARD ───────────────────────────────────────────────────────────────────────────────────────
    // The Bedrijfsportaal's right-hand side: as many charts as you want to look at, laid out where you put
    // them. The AnyLogic original had exactly two result panels, always both on screen, always the same shape;
    // this is that with the ceiling taken off — two cards in one row ARE those two panels.
    //
    // THE BAR ONLY ADDS. It rests as a single "Grafiek toevoegen" button and opens into the main dashboard's
    // own bar — Soort · Grafiek · Drager · Periode · Zoeken, the same cells with the same option combinations.
    // Set as many of them as you like; picking a GRAFIEK (or a search result) is the act that puts the card on
    // the board, and the bar folds back into its button. Nothing here edits a card that is already up: a card
    // is a picture you placed, and the way to change it is to take it off and add the one you meant.
    //
    // HOW MANY COLUMNS IS WHERE YOU DROP. There is no 1/2/3 control: the board is a list of ROWS, a row holds
    // up to two cards, and dropping a card on the left or right half of another puts it in that row while
    // dropping it on the seam between two rows starts a new one. So the number of columns is the number of
    // cards you dropped beside each other — which is what "change the columns by dragging" means. The two
    // keyboard buttons on every card do the same two moves, because a board only a mouse can arrange is a
    // board a keyboard cannot arrange at all.
    import ResultsBar from "./ResultsBar.svelte"
    import ChartCard from "./ChartCard.svelte"
    import { t } from "../../i18n/labels"
    import { icon } from "../../resultsIcons"
    import { chartsNotApplicable } from "../../results"
    import {
        DEFAULT_SEL,
        MODE_OFF,
        ensure,
        sameSel,
        type Sel,
        type DimCtx,
    } from "../../resultsBar"
    import type { ResultsMode } from "../../results"
    import { ctxOf, type UiData } from "../../resultsUi"

    /**
     * WHAT THE BOARD OPENS ON: four pictures in a 2x2, as rows of partial selections.
     *
     * Row one is the two readings of Profielen — the consumption/production pair and the net import/export
     * line — which is the pair the original's two result panels showed side by side. Row two is the two
     * charts you go to next: the load-duration curve of this connection's own net, and where its energy
     * comes from and goes. Everything not named here is filled in by `DEFAULT_SEL` and then normalised by
     * `ensure`, which is why Net needs no view: Duurkromme is the first of its two that can be landed on.
     */
    const OPENING_BOARD: readonly (readonly Partial<Sel>[])[] = [
        [
            { chart: "profielen", page: "consprod" },
            { chart: "profielen", page: "imexp" },
        ],
        [{ chart: "netbelasting" }, { chart: "sankey" }],
    ]

    let {
        data,
        busy = false,
        opening = OPENING_BOARD,
    }: {
        data: UiData
        busy?: boolean
        /** Which charts the board opens on: one array per ROW, one entry per card in it. */
        opening?: readonly (readonly Partial<Sel>[])[]
    } = $props()

    interface BoardCard {
        uid: string
        sel: Sel
        /** Two columns instead of one — a row to itself. "Verbreden" on the card sets it. */
        wide: boolean
    }

    /**
     * A row is up to MAX_PER_ROW cards; the row's own length is what decides how wide each of them is.
     * TWO, not three: a third card in a row leaves each of them about a third of the board, and these are
     * pictures with an axis and a legend — at that width they stop being readable, which is the whole reason
     * to have put them on a board.
     */
    const MAX_PER_ROW = 2

    const ctx = $derived<DimCtx>(ctxOf(data))
    /**
     * THE SAME THINGS ARE STRUCK THROUGH ON BOTH SCREENS.
     *
     * This board used to pass an empty set — Financieel and Duurzaamheid worked here while the area screen
     * struck them through, on the argument that the portal has drawn this connection's four cost charts since
     * G4 and losing them would be losing a feature to gain a resemblance. Asked for the other way round: one
     * menu, one set of answers, and a mode that is out of service is out of service on both screens. So this
     * is `MODE_OFF` itself now, and the cost charts of this connection are struck through with the area's.
     * The day MODE_OFF empties, both screens get them back in the same breath.
     */
    const modesOff: ReadonlySet<ResultsMode> = MODE_OFF
    const scopeDead = $derived<ReadonlySet<string>>(
        chartsNotApplicable(data.scope?.notApplicable ?? []),
    )

    let seq = 0
    const uid = (): string => `c${++seq}`

    // ── ONE LONG LIST ────────────────────────────────────────────────────────────────────────────────────────
    // The board is a LIST of cards, and the rows are how that list lands on a grid two columns wide — not the
    // other way round. It was a list of rows, and every move had to say which row it meant: a step right at the
    // end of a row had nowhere to go, "own row" was a different kind of move from "beside the neighbour", and
    // the two could disagree. Reading it as one line makes every one of those the same move: a step is a step
    // to the next place in the list, wherever the packer happens to draw it.
    //
    // There is no ceiling on how many. There never was one in the code; the "x of 9" line beside the board
    // suggested there was, and it is gone with the row model.
    // svelte-ignore state_referenced_locally -- what the board OPENS on, once. From here the reader owns it:
    // re-seeding the board because the payload changed would throw away the arrangement they just made.
    let cards = $state<BoardCard[]>(
        opening.flat().map((seed) => ({
            uid: uid(),
            sel: { ...DEFAULT_SEL, ...seed },
            wide: false,
        })),
    )
    const cardCount = $derived(cards.length)

    /**
     * THE PACKER — the list, laid into rows of two.
     *
     * A narrow card takes the next free column. A WIDE one takes a whole row, and the half-row in front of it
     * is filled from the cards behind it rather than left with a hole: widen the card on the right of a row
     * and the next card moves up into the place it left, which is the swap you see. Narrow it again and the
     * pair swaps back, because the list itself never moved — only how it is drawn.
     */
    function pack(list: readonly BoardCard[]): BoardCard[][] {
        const queue = [...list]
        const packed: BoardCard[][] = []
        let row: BoardCard[] = []
        while (queue.length) {
            const card = queue.shift() as BoardCard
            if (!card.wide) {
                row.push(card)
                if (row.length === MAX_PER_ROW) {
                    packed.push(row)
                    row = []
                }
                continue
            }
            while (row.length > 0 && row.length < MAX_PER_ROW) {
                const next = queue.findIndex((c) => !c.wide)
                if (next < 0) {
                    break
                }
                row.push(...queue.splice(next, 1))
            }
            if (row.length) {
                packed.push(row)
                row = []
            }
            packed.push([card])
        }
        if (row.length) {
            packed.push(row)
        }
        return packed
    }
    const rows = $derived<BoardCard[][]>(pack(cards))

    /**
     * WHAT THE BAR IS COMPOSING — and it is not on the board until you say so.
     *
     * Picking a chart used to BE the act of adding: the card appeared and the bar folded away, which meant
     * the carrier and the period could never be set for the card you were adding — they can only be chosen
     * once a chart is picked, and by then it was already up. The only way to a chart with a different
     * carrier was to add the wrong one and delete it. So the bar composes here, and "Toevoegen" is what
     * puts it on the board.
     *
     * Two of them, for the same reason the results column keeps two: `pending` is what has been CHOSEN and
     * `preview` is what is being looked at, so hovering an option shows it without silently becoming part
     * of what the confirm button will add.
     */
    let pending = $state<Sel>({ ...DEFAULT_SEL })
    let preview = $state<Sel>({ ...DEFAULT_SEL })
    let barOpen = $state(false)

    // A payload that can no longer answer a card's selection must not leave it drawing a chart that is not
    // there. `ensure` is what the results column runs over its own selection; every card runs it over its.
    $effect(() => {
        const c = ctx
        let moved = false
        const next = cards.map((card) => {
            const s2 = ensure(card.sel, c)
            if (sameSel(s2, card.sel)) {
                return card
            }
            moved = true
            return { ...card, sel: s2 }
        })
        if (moved) {
            cards = next
        }
        const p = ensure(pending, c)
        if (!sameSel(p, pending)) {
            pending = p
        }
        const pv = ensure(preview, c)
        if (!sameSel(pv, preview)) {
            preview = pv
        }
    })

    /**
     * Put the composed chart on the board and fold the bar back into its button.
     *
     * IN THE FIRST FREE SLOT, not in a row of its own. A card added to its own row was the full width of
     * the board — two columns — which is not what "add a chart" should decide for you; the board is a grid
     * two columns wide and a new card takes the next cell in it. Only when every row is full does it start
     * one, and there it is one column wide like every other card (see `.cb__row`).
     */
    function addPending(sel: Sel): void {
        cards = [...cards, { uid: uid(), sel: { ...sel }, wide: false }]
        barOpen = false
    }

    function removeCard(uidOf: string): void {
        cards = cards.filter((c) => c.uid !== uidOf)
    }

    const at = (uidOf: string): number =>
        cards.findIndex((c) => c.uid === uidOf)

    /** Take the card out of the list and put it back at `to` — the one move every rearrangement is made of. */
    function moveTo(uidOf: string, to: number): void {
        const from = at(uidOf)
        if (from < 0) {
            return
        }
        const next = [...cards]
        const [card] = next.splice(from, 1)
        next.splice(Math.max(0, Math.min(next.length, to)), 0, card)
        cards = next
    }

    /**
     * ONE STEP ALONG THE BOARD. The list is the line, so past the end of a row IS the start of the next one
     * and a step never runs out of anywhere to go until the list does.
     */
    function moveCard(uidOf: string, delta: number): void {
        const from = at(uidOf)
        if (from < 0) {
            return
        }
        const to = from + delta
        if (to < 0 || to >= cards.length) {
            return
        }
        moveTo(uidOf, to)
    }

    /** Verbreden / Minimaliseren: two columns instead of one. The packer does the rest — see `pack`. */
    function toggleWide(uidOf: string): void {
        cards = cards.map((c) =>
            c.uid === uidOf ? { ...c, wide: !c.wide } : c,
        )
    }

    // ---- drag and drop -------------------------------------------------------------------------------------
    // Two targets, and both are now the same kind of answer: a PLACE IN THE LIST. Dropping on a card's left or
    // right half puts the dragged one in front of or behind it; dropping on a seam puts it where that row
    // starts. Nothing here decides a width or a row — `pack` draws whatever the list says.
    let dragUid = $state<string | null>(null)
    let overSeam = $state<number | null>(null)

    /** Drop on a card: in front of it, or behind it. */
    function dropBeside(onUid: string, side: "left" | "right"): void {
        const dragged = dragUid
        dragUid = null
        if (!dragged || dragged === onUid) {
            return
        }
        const target = at(onUid)
        const from = at(dragged)
        if (target < 0 || from < 0) {
            return
        }
        // The index to insert AT, once the dragged card has been lifted out of the list in front of it.
        const to = target + (side === "right" ? 1 : 0) - (from < target ? 1 : 0)
        moveTo(dragged, to)
    }

    /** Drop on the seam above row `r`: the place in the list where that row starts. */
    function dropOnSeam(r: number): void {
        const dragged = dragUid
        dragUid = null
        overSeam = null
        if (!dragged) {
            return
        }
        const firstOfRow = rows[r]?.[0]
        const target = firstOfRow ? at(firstOfRow.uid) : cards.length
        const from = at(dragged)
        if (from < 0) {
            return
        }
        moveTo(dragged, target - (from < target ? 1 : 0))
    }

    // ── AUTO-SCROLL WHILE DRAGGING ─────────────────────────────────────────────────────────────────────────
    // The board is taller than its scroller as soon as there are a few cards, and during a native drag the
    // wheel does not scroll it — so a card could not be carried to a row that was off screen. Holding it near
    // the top or the bottom edge now scrolls that way, faster the nearer the edge.
    //
    // A `dragover` handler could not do this on its own: that event stops firing the moment the pointer stops
    // moving, and holding still at the edge is exactly the gesture. So dragover only records where the pointer
    // is, and the scrolling is a loop that runs for as long as something is in the hand.
    let rowsEl = $state<HTMLElement | undefined>(undefined)
    let dragY = 0
    let scrollTimer: ReturnType<typeof setInterval> | null = null
    /** How deep the pull-zone reaches in from each edge, the most it moves per tick, and how often it ticks. */
    const EDGE_PX = 72
    const STEP_PX = 6
    const TICK_MS = 16

    /**
     * A timer and not `requestAnimationFrame`, deliberately: rAF is tied to painting, and a drag can carry
     * the pointer somewhere the board is not being painted (another window over it, a tab in the background)
     * — where the loop would simply stop and the card would sit at the edge doing nothing. The step is per
     * tick rather than per frame for the same reason: what it scrolls does not depend on the frame rate.
     */
    function autoScrollTick(): void {
        const el = rowsEl
        if (!el || dragUid == null) {
            return
        }
        const box = el.getBoundingClientRect()
        const above = box.top + EDGE_PX - dragY
        const below = dragY - (box.bottom - EDGE_PX)
        if (above > 0) {
            el.scrollTop -= STEP_PX * Math.min(1, above / EDGE_PX)
        } else if (below > 0) {
            el.scrollTop += STEP_PX * Math.min(1, below / EDGE_PX)
        }
    }
    function startAutoScroll(): void {
        scrollTimer ??= setInterval(autoScrollTick, TICK_MS)
    }
    function stopAutoScroll(): void {
        if (scrollTimer) {
            clearInterval(scrollTimer)
        }
        scrollTimer = null
    }
    /** A drag that ends anywhere — dropped, or cancelled with Escape — puts the hand down and stops the loop. */
    function endDrag(): void {
        dragUid = null
        overSeam = null
        stopAutoScroll()
    }
    $effect(() => () => stopAutoScroll())
</script>

<div class="cb">
    <!-- THE BAR AT REST is one button. Opened, it is the main dashboard's bar plus two cells of its own:
       the one that puts the composed chart on the board, and the one that closes without adding. -->
    {#if barOpen}
        <ResultsBar
            sel={preview}
            committed={pending}
            {ctx}
            {data}
            {scopeDead}
            {modesOff}
            onpreview={(next) => (preview = next)}
            oncommit={(next) => {
                pending = next
                preview = next
            }}
            onrestore={() => (preview = { ...pending })}
        >
            {#snippet extra()}
                <!-- THE CONFIRM. It is the last cell of the bar rather than a button under it, because it is the
             end of the row you have just read left to right: soort, grafiek, drager, periode — toevoegen. -->
                <button
                    type="button"
                    class="cb__add cb__add--cell cb__add--go"
                    data-testid="board-add-confirm"
                    onclick={() => addPending(pending)}
                    title={t("board.addConfirm")}
                    aria-label={t("board.addConfirm")}
                >
                    <span class="cb__add-ic">{@html icon("plus", 18)}</span>
                    <span class="cb__add-word">{t("board.addConfirm")}</span>
                </button>
                <button
                    type="button"
                    class="cb__add cb__add--cell"
                    data-testid="board-add-close"
                    onclick={() => (barOpen = false)}
                    title={t("board.addClose")}
                    aria-label={t("board.addClose")}
                >
                    <span class="cb__add-ic">{@html icon("close", 18)}</span>
                    <span class="cb__add-word">{t("board.addClose")}</span>
                </button>
            {/snippet}
        </ResultsBar>
        <p class="cb__hint" data-testid="board-add-hint">
            {t("board.addHint")}
        </p>
    {:else}
        <button
            type="button"
            class="cb__add cb__add--rest"
            data-testid="board-add"
            onclick={() => {
                preview = { ...pending }
                barOpen = true
            }}
        >
            <span class="cb__add-ic">{@html icon("plus", 18)}</span>
            <span class="cb__add-word">{t("board.add")}</span>
        </button>
    {/if}

    {#if cardCount === 0}
        <p class="cb__empty" data-testid="board-empty">{t("board.empty")}</p>
    {:else}
        <div
            class="cb__rows"
            role="list"
            aria-label={t("board.region")}
            bind:this={rowsEl}
            ondragover={(e) => (dragY = e.clientY)}
            ondragend={endDrag}
        >
            {#each rows as row, r (row.map((c) => c.uid).join("|"))}
                <!-- The seam above every row, and one more after the last: dropping here puts the card at the place
             in the list where that row starts. It is `aria-hidden` and not reachable by keyboard on purpose
             — the two step buttons on every card walk the same list, with names. -->
                <div
                    class="cb__seam"
                    data-testid="board-seam"
                    data-row={r}
                    aria-hidden="true"
                    data-over={overSeam === r ? "yes" : null}
                    ondragover={(e) => {
                        e.preventDefault()
                        overSeam = r
                    }}
                    ondragleave={() => (overSeam = null)}
                    ondrop={(e) => {
                        e.preventDefault()
                        overSeam = null
                        dropOnSeam(r)
                    }}
                ></div>
                <div
                    class="cb__row"
                    style={`--cols:${row.length === 1 && row[0].wide ? 1 : MAX_PER_ROW}`}
                    role="listitem"
                >
                    {#each row as card (card.uid)}
                        <ChartCard
                            {card}
                            {data}
                            {ctx}
                            {busy}
                            index={cards.indexOf(card)}
                            count={cardCount}
                            ondragpick={(u) => {
                                dragUid = u
                                startAutoScroll()
                            }}
                            ondropbeside={dropBeside}
                            onmove={(d) => moveCard(card.uid, d)}
                            onwide={() => toggleWide(card.uid)}
                            onremove={() => removeCard(card.uid)}
                        />
                    {/each}
                </div>
            {/each}
            <div
                class="cb__seam cb__seam--last"
                data-testid="board-seam"
                data-row={rows.length}
                aria-hidden="true"
                data-over={overSeam === rows.length ? "yes" : null}
                ondragover={(e) => {
                    e.preventDefault()
                    overSeam = rows.length
                }}
                ondragleave={() => (overSeam = null)}
                ondrop={(e) => {
                    e.preventDefault()
                    overSeam = null
                    dropOnSeam(rows.length)
                }}
            ></div>
        </div>
    {/if}
</div>

<style>
    .cb {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-2);
        min-height: 0;
        min-width: 0;
    }

    /* AT REST the bar is this one button, full width, in the accent: the only thing this menu does is add a
     chart, so at rest it says only that. Opened, the same recipe becomes the last cell of the bar. */
    .cb__add {
        display: flex;
        align-items: center;
        justify-content: center;
        gap: var(--lux-space-2);
        border: 0;
        background: var(--lux-accent-subtle);
        color: var(--lux-accent);
        font: inherit;
        cursor: pointer;
    }
    .cb__add:hover {
        background: var(--lux-accent-fill);
        color: var(--lux-on-accent);
    }
    .cb__add:focus-visible {
        outline: 2px solid var(--lux-focus);
        outline-offset: -3px;
    }
    .cb__add--rest {
        width: 100%;
        min-height: 44px;
        padding: var(--lux-space-2) var(--lux-space-3);
        border: 1px solid var(--lux-accent-border);
        border-radius: var(--lux-radius-md);
    }
    .cb__add--cell {
        flex-direction: column;
        gap: 2px;
        min-height: 48px;
        min-width: 0;
        padding: 5px 8px;
        /* No border-left: the search cell to its left already draws that seam. */
        border-bottom: 4px solid transparent;
    }
    /* The one cell that DOES something to the board carries the accent fill; the close cell beside it stays
     quiet. Same shape, same box — only the weight differs, so the row still reads as one bar. */
    .cb__add--go {
        background: var(--lux-accent-fill);
        color: var(--lux-on-accent);
    }
    .cb__add--go:hover {
        background: var(--lux-accent-fill-hover);
        color: var(--lux-on-accent);
    }
    .cb__add-ic {
        display: inline-flex;
    }
    .cb__add-word {
        font-size: var(--lux-text-xs);
        font-weight: 800;
        line-height: 1.15;
        max-width: 100%;
        overflow: hidden;
        text-overflow: ellipsis;
        white-space: nowrap;
    }
    .cb__hint {
        margin: 0;
        font-size: var(--lux-text-xs);
        color: var(--lux-text-muted);
    }

    /* ROWS, not a grid of columns: how many cards share a row IS how many columns that row has, and that is
     the thing dragging decides. `align-content` and the cards' own overflow are the reason the rows are a
     flex column here — see the note on ChartCard about a clipped item's automatic minimum size. */
    .cb__rows {
        display: flex;
        flex-direction: column;
        min-height: 0;
        overflow-y: auto;
        padding-bottom: var(--lux-space-2);
    }
    /* TWO COLUMNS, ALWAYS — a card is one of them, whether or not anything sits beside it. The row used to
     be as many columns as it had cards, so a card on a line of its own stretched across the whole board;
     that made "add a chart" a decision about width as well as about content. A row with one card now
     leaves the second column empty instead. */
    .cb__row {
        display: grid;
        grid-template-columns: repeat(var(--cols), minmax(0, 1fr));
        gap: var(--lux-space-3);
        align-items: start;
    }
    /* The seam between two rows: 12 px of nothing that becomes a target while something is in the hand. */
    .cb__seam {
        height: var(--lux-space-3);
        border-radius: var(--lux-radius-sm);
    }
    .cb__seam--last {
        height: var(--lux-space-5);
    }
    .cb__seam[data-over="yes"] {
        background: var(--lux-accent-subtle);
        box-shadow: inset 0 0 0 2px var(--lux-accent);
    }

    @media (max-width: 1023px) {
        .cb__row {
            grid-template-columns: minmax(0, 1fr);
        }
    }

    .cb__empty {
        margin: 0;
        padding: var(--lux-space-5);
        border: 1px dashed var(--lux-border-strong);
        border-radius: var(--lux-radius-md);
        text-align: center;
        font-size: var(--lux-text-sm);
        color: var(--lux-text-muted);
    }
</style>
