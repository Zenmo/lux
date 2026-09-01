<script lang="ts">
  // ── ONE CARD ON THE BOARD ─────────────────────────────────────────────────────────────────────────────────
  // A picture, and the five things you can do to it: move it left, move it right, make it wider or narrower,
  // and take it off the board. Plus a grip, because the issue asks to "drag around graphs" — but the two move
  // buttons are not a fallback for a mouse that cannot drag, they are the real control: a board you can only
  // rearrange by dragging is a board a keyboard cannot rearrange at all.
  //
  // The picture itself is `ChartView`, the same component the results column draws — the issue's "exact same
  // chart/view UI/UX", including the reading tools and the Kengetallen, by construction rather than by care.
  //
  // WHICH CARD THE BAR IS AIMED AT: the focused one, and this card says so in three ways at once — an accent
  // edge, `aria-current`, and the sentence in its header. Clicking anywhere on a card takes the focus, so
  // "change this one" is one click and then the bar.
  import ChartView from './ChartView.svelte'
  import { t, tf } from '../../i18n/labels'
  import { icon } from '../../resultsIcons'
  import { chartById } from '../../results'
  import type { Sel, DimCtx } from '../../resultsBar'
  import type { UiData, KpiRows } from '../../resultsUi'

  let { card, data, ctx, busy = false, baseline = null, active = false, previewing = false,
        index, count, columns, ondragpick, ondropon, onfocus, onmove, onspan, onremove }: {
    card: { uid: string; sel: Sel; span: number }
    data: UiData
    ctx: DimCtx
    busy?: boolean
    baseline?: KpiRows | null
    /** Is the bar aimed at this card? */
    active?: boolean
    /** Is what this card is drawing a hover preview rather than its own committed selection? */
    previewing?: boolean
    index: number
    count: number
    columns: number
    ondragpick: (uid: string) => void
    ondropon: (uid: string) => void
    onfocus: () => void
    onmove: (delta: number) => void
    onspan: (span: number) => void
    onremove: () => void
  } = $props()

  const title = $derived.by(() => { const d = chartById(card.sel.chart); return d ? t(d.labelKey) : card.sel.chart })
  /** A card can never be wider than the board is: at one column there is no "wider". */
  const canWiden = $derived(card.span < columns)
  const wider = $derived(Math.min(columns, card.span + 1))

  // Native drag-and-drop, armed by the grip. `draggable` has to be true BEFORE `dragstart`, and putting it
  // on the card unconditionally would take text selection inside the card with it — so the grip's
  // pointerdown arms it and the drag's end disarms it again.
  let armed = $state(false)
  let over = $state(false)
</script>

<article
  class="cbc"
  class:is-active={active}
  class:is-over={over}
  style={`--span:${Math.min(card.span, columns)}`}
  data-testid="board-card"
  data-chart={card.sel.chart}
  data-uid={card.uid}
  aria-current={active ? 'true' : undefined}
  aria-label={tf('board.cardAria', { title, i: index + 1, n: count })}
  draggable={armed}
  onfocusin={onfocus}
  onpointerdown={onfocus}
  ondragstart={() => ondragpick(card.uid)}
  ondragend={() => { armed = false; over = false }}
  ondragover={(e) => { e.preventDefault(); over = true }}
  ondragleave={() => (over = false)}
  ondrop={(e) => { e.preventDefault(); over = false; ondropon(card.uid) }}>

  <header class="cbc__bar">
    <button type="button" class="cbc__grip" data-testid="board-grip"
            title={t('board.drag')} aria-label={tf('board.dragAria', { title })}
            onpointerdown={() => (armed = true)} onpointerup={() => (armed = false)}
            onblur={() => (armed = false)}>{@html icon('grip', 14)}</button>

    <span class="cbc__what">
      {#if active}<span class="cbc__aim" data-testid="board-active-note">{t('board.active')}</span>{/if}
    </span>

    <div class="cbc__tools">
      <button type="button" class="cbc__tool" data-testid="board-move-left" disabled={index === 0}
              title={t('board.moveLeft')} aria-label={tf('board.moveLeftAria', { title })}
              onclick={() => onmove(-1)}>{@html icon('move-left', 14)}</button>
      <button type="button" class="cbc__tool" data-testid="board-move-right" disabled={index === count - 1}
              title={t('board.moveRight')} aria-label={tf('board.moveRightAria', { title })}
              onclick={() => onmove(1)}>{@html icon('move-right', 14)}</button>
      <button type="button" class="cbc__tool" data-testid="board-span"
              title={canWiden ? t('board.wider') : t('board.narrower')}
              aria-label={tf(canWiden ? 'board.widerAria' : 'board.narrowerAria', { title })}
              onclick={() => onspan(canWiden ? wider : 1)}>{@html icon(canWiden ? 'wide' : 'narrow', 14)}</button>
      <button type="button" class="cbc__tool cbc__tool--drop" data-testid="board-remove"
              title={t('board.remove')} aria-label={tf('board.removeAria', { title })}
              onclick={onremove}>{@html icon('close', 14)}</button>
    </div>
  </header>

  <ChartView {data} sel={card.sel} {ctx} {busy} {baseline} {previewing} fit="width" />
</article>

<style>
  .cbc {
    display: flex;
    flex-direction: column;
    grid-column: span var(--span);
    min-width: 0;
    border: 1px solid var(--lux-border);
    border-radius: var(--lux-radius-md);
    background: var(--lux-surface);
    box-shadow: var(--lux-shadow-1);
    /* DELIBERATELY NOT `overflow: hidden`. A grid item that clips its overflow has an automatic minimum
       size of 0, and the board's grid has a definite height (the portal is a fixed layer) — so the row
       shrinks below the card and the cards draw over each other. The header rounds its own top corners
       instead, which is all the clipping was ever for. */
  }
  /* THE FOCUSED CARD, in three cues that are not each other: a heavier edge on the left, the word in the
     header saying what the bar will do, and `aria-current`. None of them is colour on its own. */
  .cbc.is-active { border-color: var(--lux-accent-border); box-shadow: inset 3px 0 0 var(--lux-accent); }
  .cbc.is-over { outline: 2px dashed var(--lux-accent); outline-offset: -2px; }

  .cbc__bar {
    display: flex;
    align-items: center;
    gap: var(--lux-space-2);
    padding: 3px 6px;
    background: var(--lux-surface-2);
    border-bottom: 1px solid var(--lux-border);
    border-radius: calc(var(--lux-radius-md) - 1px) calc(var(--lux-radius-md) - 1px) 0 0;
  }
  .cbc__what { flex: 1 1 auto; min-width: 0; }
  .cbc__aim {
    font-size: var(--lux-text-xs);
    font-weight: 700;
    color: var(--lux-accent);
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
    display: block;
  }
  .cbc__tools { display: flex; gap: 2px; flex: none; }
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
  .cbc button:hover:not(:disabled) { background: var(--lux-surface); color: var(--lux-accent); }
  .cbc button:disabled { opacity: 0.35; cursor: not-allowed; }
  .cbc button:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: -2px; }
  .cbc__grip { cursor: grab; }
  .cbc__grip:active { cursor: grabbing; }
  .cbc__tool--drop:hover { color: var(--lux-danger-fg); }
</style>
