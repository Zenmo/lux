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
  // up to three cards, and dropping a card on the left or right half of another puts it in that row while
  // dropping it on the seam between two rows starts a new one. So the number of columns is the number of
  // cards you dropped beside each other — which is what "change the columns by dragging" means. The two
  // keyboard buttons on every card do the same two moves, because a board only a mouse can arrange is a
  // board a keyboard cannot arrange at all.
  import ResultsBar from './ResultsBar.svelte'
  import ChartCard from './ChartCard.svelte'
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
    /** Which charts the board opens on, one per row. Default = the two the original's two panels showed. */
    opening?: readonly string[]
  } = $props()

  interface BoardCard { uid: string; sel: Sel }

  /** A row is up to MAX_PER_ROW cards; the row's own length is what decides how wide each of them is. */
  const MAX_PER_ROW = 3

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
  let rows = $state<BoardCard[][]>(opening.map((chart) => [{ uid: uid(), sel: { ...DEFAULT_SEL, chart } }]))
  const cardCount = $derived(rows.reduce((n, r) => n + r.length, 0))

  /** What the bar is composing. It belongs to the BAR, not to any card: this bar only adds. */
  let pending = $state<Sel>({ ...DEFAULT_SEL })
  let barOpen = $state(false)

  // A payload that can no longer answer a card's selection must not leave it drawing a chart that is not
  // there. `ensure` is what the results column runs over its own selection; every card runs it over its.
  $effect(() => {
    const c = ctx
    let moved = false
    const next = rows.map((row) => row.map((card) => {
      const s2 = ensure(card.sel, c)
      if (sameSel(s2, card.sel)) return card
      moved = true
      return { ...card, sel: s2 }
    }))
    if (moved) rows = next
    const p = ensure(pending, c)
    if (!sameSel(p, pending)) pending = p
  })

  /** Put the composed chart on the board, in a row of its own, and fold the bar back into its button. */
  function addPending(sel: Sel): void {
    rows = [...rows, [{ uid: uid(), sel: { ...sel } }]]
    pending = { ...sel }
    barOpen = false
  }

  function removeCard(uidOf: string): void {
    rows = rows.map((r) => r.filter((c) => c.uid !== uidOf)).filter((r) => r.length > 0)
  }

  const at = (uidOf: string): [number, number] => {
    for (let r = 0; r < rows.length; r++) {
      const i = rows[r].findIndex((c) => c.uid === uidOf)
      if (i >= 0) return [r, i]
    }
    return [-1, -1]
  }
  const pull = (grid: BoardCard[][], r: number, i: number): BoardCard => grid[r].splice(i, 1)[0]
  const tidy = (grid: BoardCard[][]): BoardCard[][] => grid.filter((r) => r.length > 0)
  const copy = (): BoardCard[][] => rows.map((r) => [...r])

  /**
   * ONE STEP ALONG THE BOARD, reading it as one long line: past the end of a row is the start of the next,
   * and a card alone in its row that steps into the row beside it joins that row (if there is room).
   */
  function moveCard(uidOf: string, delta: number): void {
    const [r, i] = at(uidOf)
    if (r < 0) return
    const g = copy()
    const to = i + delta
    if (to >= 0 && to < g[r].length) {                       // within its own row
      const card = pull(g, r, i)
      g[r].splice(to, 0, card)
    } else {
      const nr = r + delta                                   // into the row before or after
      if (nr < 0 || nr >= g.length || g[nr].length >= MAX_PER_ROW) return
      const card = pull(g, r, i)
      g[nr].splice(delta > 0 ? 0 : g[nr].length, 0, card)
    }
    rows = tidy(g)
  }

  /** A row of its own, or back beside its neighbour — the keyboard's half of "drag it next to that one". */
  function toggleOwnRow(uidOf: string): void {
    const [r, i] = at(uidOf)
    if (r < 0) return
    const g = copy()
    if (g[r].length > 1) {                                   // sharing -> its own row, right below
      const card = pull(g, r, i)
      g.splice(r + 1, 0, [card])
    } else {                                                 // alone -> join the row above, else the one below
      const target = r > 0 && g[r - 1].length < MAX_PER_ROW ? r - 1
        : r + 1 < g.length && g[r + 1].length < MAX_PER_ROW ? r + 1 : -1
      if (target < 0) return
      const card = pull(g, r, 0)
      if (target < r) g[target].push(card)
      else g[target].unshift(card)
    }
    rows = tidy(g)
  }

  // ---- drag and drop ---------------------------------------------------------------------------------------
  // Two kinds of target, and they are the two things you can mean: the left or right half of a card ("beside
  // this one"), and the seam between two rows ("on a line of its own"). `dragUid` is what is in the hand.
  let dragUid = $state<string | null>(null)
  /** Which seam the pointer is over, so the gap can show that it is a target. */
  let overSeam = $state<number | null>(null)

  function dropBeside(onUid: string, side: 'left' | 'right'): void {
    const [tr, ti] = at(onUid)
    const [sr, si] = at(dragUid ?? '')
    dragUid = null
    if (tr < 0 || sr < 0 || onUid === '') return
    if (sr === tr && si === ti) return
    const g = copy()
    if (sr !== tr && g[tr].length >= MAX_PER_ROW) return      // a row holds three, and no more
    const card = pull(g, sr, si)
    const [r2, i2] = (() => {
      const rr = sr === tr ? tr : tr - (sr < tr && g[sr].length === 0 ? 1 : 0)
      const ii = g[rr].findIndex((c) => c.uid === onUid)
      return [rr, ii < 0 ? 0 : ii]
    })()
    g[r2].splice(side === 'left' ? i2 : i2 + 1, 0, card)
    rows = tidy(g)
  }

  /** Drop on the seam above row `r`: a new row there, which is how a card gets a line to itself. */
  function dropOnSeam(r: number): void {
    const [sr, si] = at(dragUid ?? '')
    dragUid = null
    overSeam = null
    if (sr < 0) return
    if (rows[sr].length === 1 && (sr === r || sr === r - 1)) return   // already exactly there
    const g = copy()
    const card = pull(g, sr, si)
    g.splice(g[sr].length === 0 && sr < r ? r - 1 : r, 0, [card])
    rows = tidy(g)
  }
</script>

<div class="cb">
  <!-- THE BAR AT REST is one button. Opened, it is the main dashboard's bar and one more cell that says
       what it is for; picking a chart adds it and folds this back up. -->
  {#if barOpen}
    <ResultsBar sel={pending} committed={pending} {ctx} {data} {scopeDead} {modesOff}
                onpreview={(next) => (pending = next)}
                oncommit={addPending}
                onrestore={() => {}}>
      {#snippet extra()}
        <button type="button" class="cb__add cb__add--cell" data-testid="board-add-close" onclick={() => (barOpen = false)}
                title={t('board.addClose')} aria-label={t('board.addClose')}>
          <span class="cb__add-ic">{@html icon('close', 18)}</span>
          <span class="cb__add-word">{t('board.addClose')}</span>
        </button>
      {/snippet}
    </ResultsBar>
    <p class="cb__hint" data-testid="board-add-hint">{t('board.addHint')}</p>
  {:else}
    <button type="button" class="cb__add cb__add--rest" data-testid="board-add" onclick={() => (barOpen = true)}>
      <span class="cb__add-ic">{@html icon('plus', 18)}</span>
      <span class="cb__add-word">{t('board.add')}</span>
    </button>
  {/if}

  <div class="cb__tools">
    <span class="cb__count" data-testid="board-count">{tf('board.count', { n: cardCount, total: totalCharts })}</span>
  </div>

  {#if cardCount === 0}
    <p class="cb__empty" data-testid="board-empty">{t('board.empty')}</p>
  {:else}
    <div class="cb__rows" role="list" aria-label={t('board.region')}>
      {#each rows as row, r (row.map((c) => c.uid).join('|'))}
        <!-- The seam above every row, and one more after the last: dropping here gives the card its own line.
             It is `aria-hidden` and not reachable by keyboard on purpose — `toggleOwnRow` on the card is the
             same move, with a name and a button. -->
        <div class="cb__seam" data-testid="board-seam" data-row={r} aria-hidden="true"
             data-over={overSeam === r ? 'yes' : null}
             ondragover={(e) => { e.preventDefault(); overSeam = r }}
             ondragleave={() => (overSeam = null)}
             ondrop={(e) => { e.preventDefault(); overSeam = null; dropOnSeam(r) }}></div>
        <div class="cb__row" style={`--cols:${row.length}`} role="listitem">
          {#each row as card, i (card.uid)}
            <ChartCard
              {card} {data} {ctx} {busy} {baseline}
              index={i} count={row.length} rowIndex={r} rowCount={rows.length}
              ondragpick={(u) => (dragUid = u)}
              ondropbeside={dropBeside}
              onmove={(d) => moveCard(card.uid, d)}
              onownrow={() => toggleOwnRow(card.uid)}
              onremove={() => removeCard(card.uid)} />
          {/each}
        </div>
      {/each}
      <div class="cb__seam cb__seam--last" data-testid="board-seam" data-row={rows.length} aria-hidden="true"
           data-over={overSeam === rows.length ? 'yes' : null}
           ondragover={(e) => { e.preventDefault(); overSeam = rows.length }}
           ondragleave={() => (overSeam = null)}
           ondrop={(e) => { e.preventDefault(); overSeam = null; dropOnSeam(rows.length) }}></div>
    </div>
  {/if}
</div>

<style>
  .cb { display: flex; flex-direction: column; gap: var(--lux-space-2); min-height: 0; min-width: 0; }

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
  .cb__add:hover { background: var(--lux-accent-fill); color: var(--lux-on-accent); }
  .cb__add:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: -3px; }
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
  .cb__hint { margin: 0; font-size: var(--lux-text-xs); color: var(--lux-text-muted); }

  .cb__tools { display: flex; align-items: center; justify-content: flex-end; }
  .cb__count { font-size: var(--lux-text-xs); color: var(--lux-text-muted); }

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
  .cb__row {
    display: grid;
    grid-template-columns: repeat(var(--cols), minmax(0, 1fr));
    gap: var(--lux-space-3);
    align-items: start;
  }
  /* The seam between two rows: 12 px of nothing that becomes a target while something is in the hand. */
  .cb__seam { height: var(--lux-space-3); border-radius: var(--lux-radius-sm); }
  .cb__seam--last { height: var(--lux-space-5); }
  .cb__seam[data-over='yes'] { background: var(--lux-accent-subtle); box-shadow: inset 0 0 0 2px var(--lux-accent); }

  @media (max-width: 1023px) {
    .cb__row { grid-template-columns: minmax(0, 1fr); }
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
