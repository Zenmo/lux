<script lang="ts">
  // ── THE CHART BOARD ───────────────────────────────────────────────────────────────────────────────────────
  // The Bedrijfsportaal's right-hand side: as many charts as you want to look at, where you want them.
  // The AnyLogic original had exactly two result panels, always both on screen, always the same shape; this
  // is that, with the ceiling taken off — two cards side by side ARE those two panels.
  //
  // THE BAR IS THE MAIN DASHBOARD'S BAR (issue #197: "a duplicate in UI and UX, so copy the menu option
  // combinations"), and it is aimed at the FOCUSED card: pick a chart, a carrier, a period, and that card
  // changes, hover-preview and all, exactly as the results column does. `+ Grafiek toevoegen` drops another
  // card carrying whatever the bar is standing on and focuses it — so "add a chart" and "change a chart" are
  // the same act with the same control, and a second card of the same chart on a different period (which is
  // what the original's two panels were for) takes one click and one period.
  //
  // WHAT A CARD KEEPS TO ITSELF: its own selection, its own width, its place in the row. What it does NOT
  // keep is a second copy of the chart code — every card is `ChartView`, the same component the results
  // column draws, so the pictures cannot drift apart.
  import ResultsBar from './ResultsBar.svelte'
  import ChartCard from './ChartCard.svelte'
  import SegmentedControl from '../common/SegmentedControl.svelte'
  import { t, tf } from '../../i18n/labels'
  import { icon } from '../../resultsIcons'
  import { chartsNotApplicable, reachableCharts } from '../../results'
  import { DEFAULT_SEL, ensure, sameSel, type Sel, type DimCtx } from '../../resultsBar'
  import type { ResultsMode } from '../../results'
  import { ctxOf, type UiData, type KpiRows } from '../../resultsUi'

  let { data, busy = false, baseline = null, opening = ['profielen', 'netbelasting'] }: {
    data: UiData
    busy?: boolean
    baseline?: KpiRows | null
    /** Which charts the board opens on. Default = the two the original's two panels showed. */
    opening?: readonly string[]
  } = $props()

  interface BoardCard { uid: string; sel: Sel; span: number }

  const ctx = $derived<DimCtx>(ctxOf(data))
  /**
   * NOTHING IS SWITCHED OFF HERE. The area screen strikes Financieel and Duurzaamheid through (feedback
   * batch 1, `MODE_OFF`); this screen has drawn this connection's four cost charts since G4 and the AnyLogic
   * original offered both modes, so taking them away to match the area screen would be losing a feature to
   * gain a resemblance. Same bar, same cells, same option lists — one screen just has more that works.
   */
  const modesOff: ReadonlySet<ResultsMode> = new Set()
  const scopeDead = $derived<ReadonlySet<string>>(chartsNotApplicable(data.scope?.notApplicable ?? []))
  const totalCharts = $derived(reachableCharts('energy').length + reachableCharts('economic').length
    + reachableCharts('sustainability').length)

  let seq = 0
  const uid = (): string => `c${++seq}`
  // svelte-ignore state_referenced_locally -- what the board OPENS on, once. From here the reader owns it:
  // re-seeding the board because the payload changed would throw away the arrangement they just made.
  let cards = $state<BoardCard[]>(opening.map((chart) => ({ uid: uid(), sel: { ...DEFAULT_SEL, chart }, span: 1 })))
  // svelte-ignore state_referenced_locally -- the first card, at mount; `activeUid` is the reader's after that.
  let activeUid = $state<string>(cards[0]?.uid ?? '')
  let columns = $state(2)

  /**
   * WHAT THE BAR IS SHOWING, which is not always what the focused card has committed.
   *
   * `previewSel` is the hovered option: it is drawn on the focused card and thrown away the moment the
   * pointer leaves the list. Same preview-then-commit as the results column, and for the same reason — you
   * can see what an option does to a picture before you land on it.
   */
  let previewSel = $state<Sel | null>(null)
  const activeCard = $derived(cards.find((c) => c.uid === activeUid) ?? cards[0])
  const barCommitted = $derived<Sel>(activeCard ? activeCard.sel : { ...DEFAULT_SEL })
  const barSel = $derived<Sel>(previewSel ?? barCommitted)
  /** The series on the focused card, so the bar's search can offer them as rows. */
  let legendRows = $state<ReadonlyArray<{ label: string; colorVar?: string; cls?: string }>>([])

  // A payload that can no longer answer a card's selection must not leave the card drawing a chart that is
  // not there. `ensure` is what the results column runs over its own selection; every card runs it over its.
  $effect(() => {
    const c = ctx
    let moved = false
    const next = cards.map((card) => {
      const s = ensure(card.sel, c)
      if (sameSel(s, card.sel)) return card
      moved = true
      return { ...card, sel: s }
    })
    if (moved) cards = next
  })

  function setActiveSel(next: Sel): void {
    previewSel = null
    if (!activeCard) return
    const at = cards.findIndex((c) => c.uid === activeCard.uid)
    if (at < 0) return
    cards = cards.map((c, i) => (i === at ? { ...c, sel: next } : c))
  }

  function addCard(): void {
    const card: BoardCard = { uid: uid(), sel: { ...barSel }, span: 1 }
    const at = cards.findIndex((c) => c.uid === activeUid)
    cards = at < 0 ? [...cards, card] : [...cards.slice(0, at + 1), card, ...cards.slice(at + 1)]
    activeUid = card.uid
    previewSel = null
  }

  function removeCard(uidOf: string): void {
    const at = cards.findIndex((c) => c.uid === uidOf)
    if (at < 0) return
    cards = cards.filter((c) => c.uid !== uidOf)
    if (activeUid === uidOf) activeUid = (cards[at] ?? cards[at - 1] ?? cards[0])?.uid ?? ''
  }

  /** Move one card one place along the row. The board is a single ordered list; the grid does the wrapping. */
  function moveCard(uidOf: string, delta: number): void {
    const at = cards.findIndex((c) => c.uid === uidOf)
    const to = at + delta
    if (at < 0 || to < 0 || to >= cards.length) return
    const next = [...cards]
    next.splice(to, 0, next.splice(at, 1)[0])
    cards = next
  }

  /** Drop `dragUid` where `onUid` stands. Same reordering as the two buttons, over a longer distance. */
  let dragUid = $state<string | null>(null)
  function dropOn(onUid: string): void {
    const from = cards.findIndex((c) => c.uid === dragUid)
    const to = cards.findIndex((c) => c.uid === onUid)
    dragUid = null
    if (from < 0 || to < 0 || from === to) return
    const next = [...cards]
    next.splice(to, 0, next.splice(from, 1)[0])
    cards = next
  }

  function setSpan(uidOf: string, span: number): void {
    cards = cards.map((c) => (c.uid === uidOf ? { ...c, span } : c))
  }

  const COLUMN_OPTS = $derived([1, 2, 3].map((n) => ({
    value: n, label: t(n === 1 ? 'board.columns.1' : n === 2 ? 'board.columns.2' : 'board.columns.3'),
  })))
</script>

<div class="cb">
  <ResultsBar sel={barSel} committed={barCommitted} {ctx} {data} {scopeDead} {legendRows} {modesOff}
              onpreview={(next) => (previewSel = next)}
              oncommit={setActiveSel}
              onrestore={() => (previewSel = null)}>
    {#snippet extra()}
      <button type="button" class="cb__add" data-testid="board-add" onclick={addCard}
              title={t('board.add')} aria-label={t('board.add')}>
        <span class="cb__add-ic">{@html icon('plus', 18)}</span>
        <span class="cb__add-word">{t('board.add')}</span>
      </button>
    {/snippet}
  </ResultsBar>

  <!-- HOW MANY SIDE BY SIDE. The issue's "the user can then decide how many graphs … horizontally or
       vertically": the column count is how many fit across, and a card can take more than one of them. -->
  <div class="cb__tools">
    <span class="cb__count" data-testid="board-count">{tf('board.count', { n: cards.length, total: totalCharts })}</span>
    <SegmentedControl size="sm" ariaLabel={t('board.columns')} testid="board-columns"
                      value={columns} onselect={(v) => (columns = v as number)} options={COLUMN_OPTS} />
  </div>

  {#if cards.length === 0}
    <p class="cb__empty" data-testid="board-empty">{t('board.empty')}</p>
  {:else}
    <div class="cb__grid" style={`--cols:${columns}`} role="list" aria-label={t('board.region')}>
      {#each cards as card, i (card.uid)}
        <ChartCard
          {card} {data} {ctx} {busy} {baseline} {columns} index={i} count={cards.length}
          active={card.uid === activeUid}
          previewing={card.uid === activeUid && previewSel != null}
          ondragpick={(u) => (dragUid = u)}
          ondropon={dropOn}
          onfocus={() => (activeUid = card.uid)}
          onmove={(d) => moveCard(card.uid, d)}
          onspan={(s) => setSpan(card.uid, s)}
          onremove={() => removeCard(card.uid)} />
      {/each}
    </div>
  {/if}
</div>

<style>
  .cb { display: flex; flex-direction: column; gap: var(--lux-space-2); min-height: 0; min-width: 0; }

  /* The `+` sits INSIDE the bar, as its own cell after the four dimensions and the search — it is the fifth
     thing you do with the bar, and putting it anywhere else would make the bar and the board two controls
     instead of one. It carries the accent so it reads as the act, not as a fifth dimension. */
  .cb__add {
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 2px;
    min-height: 48px;
    min-width: 0;
    padding: 5px 8px;
    border: 0;
    /* No border-left: the search cell to its left already draws that seam (`.rc-cell:not(:last-child)`),
       and it stopped being the last cell the moment this one appeared. */
    border-bottom: 4px solid transparent;
    background: var(--lux-accent-subtle);
    color: var(--lux-accent);
    font: inherit;
    cursor: pointer;
  }
  .cb__add:hover { background: var(--lux-accent-fill); color: var(--lux-on-accent); }
  .cb__add:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: -3px; }
  .cb__add-ic { display: inline-flex; }
  .cb__add-word {
    font-size: var(--lux-text-xs);
    font-weight: 800;
    line-height: 1.15;
    max-width: 100%;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .cb__tools {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: space-between;
    gap: var(--lux-space-2);
  }
  .cb__count { font-size: var(--lux-text-xs); color: var(--lux-text-muted); }

  .cb__grid {
    display: grid;
    grid-template-columns: repeat(var(--cols), minmax(0, 1fr));
    gap: var(--lux-space-3);
    align-items: start;
    /* `align-content: start` is load-bearing. This grid is a flex item with a definite height (the portal is
       a fixed layer), and every card carries `overflow: hidden`, which takes its automatic minimum size to
       zero — so with the default `align-content: stretch` the browser sized the rows to fit the box and the
       cards spilled over each other. Content-sized rows, and the board scrolls. */
    align-content: start;
    min-height: 0;
    overflow-y: auto;
    padding-bottom: var(--lux-space-2);
  }
  /* Under `lg` the portal stops being a fixed layer and everything stacks, so the board does too. */
  @media (max-width: 1023px) {
    .cb__grid { grid-template-columns: minmax(0, 1fr); }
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
