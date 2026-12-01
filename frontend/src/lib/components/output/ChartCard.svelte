<script lang="ts">
    // ── ONE CARD ON THE BOARD ─────────────────────────────────────────────────────────────────────────────────
    // A picture and four verbs: one place back along the board, one place forward, wider or smaller, and off
    // the board.
    //
    // WIDTH IS A SETTING NOW, and it is this card's own: `wide` is two columns instead of one, and the board's
    // packer gives a wide card the row to itself and pulls the next card up into the place it left (see `pack`
    // in ChartBoard). It used to be a consequence of the arrangement — "one card in a row is full width" — so
    // widening meant rearranging, and a card could end up alone in a row without being wide at all.
    //
    // The two step buttons walk the WHOLE board, not the row: past the end of a row is the start of the next.
    // One model, two ways in: the grip for the mouse, the buttons for the keyboard. A board only a mouse can
    // arrange is one a keyboard cannot arrange at all.
    //
    // The picture itself is `ChartView`, the same component the results column draws — the issue's "exact same
    // chart/view UI/UX", including the reading tools and the Kengetallen, by construction rather than by care.
    import ChartView from "./ChartView.svelte"
    import { t, tf } from "../../i18n/labels"
    import { icon } from "../../resultsIcons"
    import { chartById } from "../../results"
    import type { Sel, DimCtx } from "../../resultsBar"
    import type { ResultsView } from "../../resultsUi"

    let {
        card,
        data,
        ctx,
        busy = false,
        index,
        count,
        ondragpick,
        ondropbeside,
        onmove,
        onwide,
        onremove,
    }: {
        card: { uid: string; sel: Sel; wide: boolean }
        data: ResultsView
        ctx: DimCtx
        busy?: boolean
        /** Where this card sits on the WHOLE board, and how many are on it. */
        index: number
        count: number
        ondragpick: (uid: string) => void
        ondropbeside: (onUid: string, side: "left" | "right") => void
        onmove: (delta: number) => void
        onwide: () => void
        onremove: () => void
    } = $props()

    const title = $derived.by(() => {
        const d = chartById(card.sel.chart)
        return d ? t(d.labelKey) : card.sel.chart
    })
    const canLeft = $derived(index > 0)
    const canRight = $derived(index < count - 1)

    // Native drag-and-drop, armed by the grip. `draggable` has to be true BEFORE `dragstart`, and putting it
    // on the card unconditionally would take text selection inside the card with it — so the grip's
    // pointerdown arms it and the drag's end disarms it again.
    let armed = $state(false)
    /** Which half of this card the pointer is over: what "beside this one" means, left or right. */
    let side = $state<"left" | "right" | null>(null)

    function overHalf(e: DragEvent): void {
        e.preventDefault()
        const r = (e.currentTarget as HTMLElement).getBoundingClientRect()
        side = e.clientX < r.left + r.width / 2 ? "left" : "right"
    }
</script>

<article
    class="cbc"
    data-testid="board-card"
    data-chart={card.sel.chart}
    data-uid={card.uid}
    data-side={side}
    aria-label={tf("board.cardAria", { title, i: index + 1, n: count })}
    draggable={armed}
    ondragstart={() => ondragpick(card.uid)}
    ondragend={() => {
        armed = false
        side = null
    }}
    ondragover={overHalf}
    ondragleave={() => (side = null)}
    ondrop={(e) => {
        e.preventDefault()
        const s = side ?? "right"
        side = null
        ondropbeside(card.uid, s)
    }}
>
    <header class="cbc__bar">
        <button
            type="button"
            class="cbc__grip"
            data-testid="board-grip"
            title={t("board.drag")}
            aria-label={tf("board.dragAria", { title })}
            onpointerdown={() => (armed = true)}
            onpointerup={() => (armed = false)}
            onblur={() => (armed = false)}
        >
            {@html icon("grip", 14)}
        </button>

        <span class="cbc__what"></span>

        <div class="cbc__tools">
            <button
                type="button"
                class="cbc__tool"
                data-testid="board-move-left"
                disabled={!canLeft}
                title={canLeft
                    ? t("board.moveLeft")
                    : tf("common.unavailable", { name: t("board.moveLeft") })}
                aria-label={tf("board.moveLeftAria", { title })}
                onclick={() => onmove(-1)}
            >
                {@html icon("move-left", 14)}
            </button>
            <button
                type="button"
                class="cbc__tool"
                data-testid="board-move-right"
                disabled={!canRight}
                title={canRight
                    ? t("board.moveRight")
                    : tf("common.unavailable", { name: t("board.moveRight") })}
                aria-label={tf("board.moveRightAria", { title })}
                onclick={() => onmove(1)}
            >
                {@html icon("move-right", 14)}
            </button>
            <button
                type="button"
                class="cbc__tool"
                data-testid="board-own-row"
                title={card.wide ? t("board.narrow") : t("board.widen")}
                aria-label={tf(
                    card.wide ? "board.narrowAria" : "board.widenAria",
                    { title },
                )}
                onclick={onwide}
            >
                {@html icon(card.wide ? "narrow" : "wide", 14)}
            </button>
            <button
                type="button"
                class="cbc__tool cbc__tool--drop"
                data-testid="board-remove"
                title={t("board.remove")}
                aria-label={tf("board.removeAria", { title })}
                onclick={onremove}
            >
                {@html icon("close", 14)}
            </button>
        </div>
    </header>

    <ChartView {data} sel={card.sel} {ctx} {busy} fit="width" />
</article>

<style>
    .cbc {
        display: flex;
        flex-direction: column;
        min-width: 0;
        border: 1px solid var(--lux-border);
        border-radius: var(--lux-radius-md);
        background: var(--lux-surface);
        box-shadow: var(--lux-shadow-1);
        /* DELIBERATELY NOT `overflow: hidden`. A grid item that clips its overflow has an automatic minimum
       size of 0, and a row's height is definite (the portal is a fixed layer) — so the row shrinks below
       the card and the cards draw over each other. The header rounds its own top corners instead, which is
       all the clipping was ever for. */
    }
    /* WHERE IT WOULD LAND: the edge the card would be dropped against lights up, so "beside this one, on
     that side" is visible before you let go — never the whole card, which would say the wrong thing. */
    .cbc[data-side="left"] {
        box-shadow:
            var(--lux-shadow-1),
            inset 3px 0 0 var(--lux-accent);
    }
    .cbc[data-side="right"] {
        box-shadow:
            var(--lux-shadow-1),
            inset -3px 0 0 var(--lux-accent);
    }

    .cbc__bar {
        display: flex;
        align-items: center;
        gap: var(--lux-space-2);
        padding: 3px 6px;
        background: var(--lux-surface-2);
        border-bottom: 1px solid var(--lux-border);
        border-radius: calc(var(--lux-radius-md) - 1px)
            calc(var(--lux-radius-md) - 1px) 0 0;
    }
    .cbc__what {
        flex: 1 1 auto;
        min-width: 0;
    }
    .cbc__tools {
        display: flex;
        gap: 2px;
        flex: none;
    }
    .cbc button {
        display: inline-grid;
        place-items: center;
        width: 24px;
        height: 24px;
        padding: 0;
        background: none;
        border: 0;
        border-radius: var(--lux-radius-sm);
        color: var(--lux-text-muted);
        cursor: pointer;
    }
    .cbc button:hover:not(:disabled) {
        background: var(--lux-surface);
        color: var(--lux-accent);
    }
    .cbc button:disabled {
        opacity: 0.35;
        cursor: not-allowed;
    }
    .cbc button:focus-visible {
        outline: 2px solid var(--lux-focus);
        outline-offset: -2px;
    }
    .cbc__grip {
        cursor: grab;
    }
    .cbc__grip:active {
        cursor: grabbing;
    }
    .cbc__tool--drop:hover {
        color: var(--lux-danger-fg);
    }
</style>
