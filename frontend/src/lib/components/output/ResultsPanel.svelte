<script lang="ts">
  // -- THE RESULTS COLUMN -----------------------------------------------------------------------------------
  // The right-hand column of the main dashboard: a menu bar that decides WHAT you are looking at, the two
  // bands that say what the column is about and what it is waiting for, and one picture.
  //
  // Since issue #197 the picture is `ChartView.svelte` and nothing about drawing it lives here any more.
  // That was not tidying: the Bedrijfsportaal's chart board shows several of the same pictures side by side
  // and has to be the same UI, down to the reading tools and the Kengetallen. One component, two screens.
  //
  // WHAT STAYED: the selection. `sel` is what is being previewed, `committed` is what was chosen, and the
  // difference between them IS the hover preview -- hover an option and the picture behind changes, leave
  // the list and it changes back. Everything about which options exist lives in `resultsBar.ts`; what they
  // are CALLED lives in `resultsCells.ts`; this component is the affordance in between.
  import { tick } from 'svelte'
  import ChartView from './ChartView.svelte'
  import { servedAssetKeys } from '../../capexAssets'
  import { t, tf, type LabelKey } from '../../i18n/labels'
  import { chartById, chartsNotApplicable, reachableCharts } from '../../results'
  import { icon } from '../../resultsIcons'
  import { cellAria, cellHow, cellIcon, cellValue, optLabel } from '../../resultsCells'
  import { DIM_ORDER, DIM_WORD, DIM_PANEL, DEFAULT_SEL, type Dim, type Sel, type DimCtx, type Opt,
    stateOf, optionsOf, currentOpt, ensure, pick, pickPage, pickViewPage, sameSel, modeOptions,
    chartOptions, optDead, viewsFor, viewOptionsFor, viewOptId } from '../../resultsBar'
  import { ctxOf, type UiData, type KpiRows } from '../../resultsUi'

  let { data, busy = false, highlightId = null, baseline = null, dataset = '', live = false,
    onback = undefined }:
    { data: UiData; busy?: boolean; highlightId?: string | null; baseline?: KpiRows | null;
      dataset?: string; live?: boolean
      onback?: (() => void) | undefined } = $props()

  // ---- the scope this column is describing ---------------------------------------------------------------
  const scopeKind = $derived<string>(data.scope?.kind ?? 'model')
  const isAreaScope = $derived(scopeKind === 'model')
  const scopeId = $derived<string>(data.scope?.id ?? '')
  const scopeMembers = $derived<number>(data.scope?.memberIds?.length ?? 0)
  /** Charts this scope structurally cannot answer -- struck through, exactly like a chart with no data yet. */
  const scopeDead = $derived<ReadonlySet<string>>(chartsNotApplicable(data.scope?.notApplicable ?? []))
  const scopeTitle = $derived<string>(
    scopeKind === 'gc' ? tf('rc.scope.connection', { id: scopeId })
      : scopeKind === 'coop' ? tf('rc.scope.building', { count: String(scopeMembers) })
        : '',
  )

  const isFullYear = $derived((data.timeParameters?.steps ?? 0) * (data.timeParameters?.timeStep_h ?? 0) >= 8760)
  const ecCarriers = $derived<string[]>((data.costs?.energy?.carriers ?? []).map((c) => c.carrier ?? ''))
  const co2Carriers = $derived<string[]>((data.co2?.carriers ?? []).map((c) => c.carrier ?? ''))
  const ctx = $derived<DimCtx>(ctxOf(data))
  // The three payload reads the SEARCH index needs to know whether a key figure exists to jump to. They are
  // one-liners off `data` rather than a second copy of the picture's own state: what the search offers must
  // not depend on which chart happens to be on screen.
  const capDel = $derived(data.netLoad?.contractedDeliveryCapacity_kW ?? null)
  const capFeed = $derived(data.netLoad?.contractedFeedinCapacity_kW ?? null)
  const capexServed = $derived<string[]>(servedAssetKeys(data.costs?.capexOpex?.assets))
  /** The series on screen, handed up by ChartView, so the search can offer them as rows. */
  let legendRows = $state<ReadonlyArray<{ label: string; colorVar?: string; cls?: string }>>([])

  /**
   * WHAT CHANGED HEIGHT ABOVE THE PICTURE. Opening or closing the option panel makes this column's header
   * taller or shorter, which is exactly the kind of change the graphs have to be re-fitted to -- and the
   * one kind no `resize` event fires for. The counter is the signal; `ChartView` re-runs its fit on it.
   */
  let reflow = $state(0)
  let rootEl = $state<HTMLDivElement | undefined>(undefined)

  // ---- selection: preview-then-commit ----------------------------------------------------------------
  let sel = $state<Sel>({ ...DEFAULT_SEL })
  let committed = $state<Sel>({ ...DEFAULT_SEL })
  let openDim = $state<Dim | 'search' | null>(null)
  const previewing = $derived(!sameSel(sel, committed))
  const chartDef = $derived(chartById(sel.chart))

  $effect(() => {
    const c = ctx
    const s2 = ensure(sel, c)
    if (!sameSel(s2, sel)) sel = s2
    const c2 = ensure(committed, c)
    if (!sameSel(c2, committed)) committed = c2
  })

  // Clicking a building while looking at GTO would otherwise leave the column parked on a chart this scope
  // cannot answer. Step to the mode's first live chart instead — the selection follows the scope, and the
  // struck-through button stays visible so it is clear WHY it moved.
  $effect(() => {
    const dead = scopeDead
    if (!dead.has(sel.chart) && !dead.has(committed.chart)) return
    const alive = chartOptions(sel.mode, dead).find((c) => !c.dead)
    if (!alive) return
    if (dead.has(sel.chart)) sel = pick('chart', alive.id, sel, ctx)
    if (dead.has(committed.chart)) committed = pick('chart', alive.id, committed, ctx)
  })

  function preview(dim: Dim, id: string): void {
    const next = pick(dim, id, sel, ctx)
    if (!sameSel(next, sel)) sel = next
  }
  function restore(): void {
    if (!sameSel(sel, committed)) sel = { ...committed }
  }
  function commitOption(dim: Dim, id: string): void {
    sel = pick(dim, id, sel, ctx)
    committed = { ...sel }
    closePanel()
  }
  /**
   * A CHART IS PICKED IN TWO BREATHS NOW, OR ONE (issue #154).
   *
   * Weergave lost its cell on the bar, so the views of the chart you just picked are the second section of
   * this same panel. Which means the chart click cannot close the panel the way every other option does: it
   * commits the chart — the picture behind changes at once, on the view `ensure` resolves for it — and then
   * either hands the reader the view row, or, when the chart has no views to offer, gets out of the way.
   */
  function commitChart(id: string): void {
    sel = pick('chart', id, sel, ctx)
    committed = { ...sel }
    if (viewsFor(sel, ctx).length === 0) closePanel()
    else reflow++
  }
  /**
   * A Weergave row names a view and, where the view has pages, the page inside it — so hovering and clicking
   * one moves both halves at once. Otherwise the same preview-then-commit as every other option.
   */
  function previewViewPage(view: string, page: string | null): void {
    const next = pickViewPage(view, page, sel, ctx)
    if (!sameSel(next, sel)) sel = next
  }
  function commitViewPage(view: string, page: string | null): void {
    sel = pickViewPage(view, page, sel, ctx)
    committed = { ...sel }
    closePanel()
  }
  function openPanel(dim: Dim | 'search'): void {
    restore()
    openDim = dim
    if (dim === 'search') { searchQ = ''; searchHi = 0 }
    reflow++
  }
  function closePanel(): void {
    openDim = null
    reflow++
  }
  function onCellClick(dim: Dim | 'search'): void {
    if (dim !== 'search' && stateOf(dim, sel, ctx) !== 'free') return
    if (openDim === dim) { restore(); closePanel(); return }
    openPanel(dim)
  }


  // ---- the panels ----------------------------------------------------------------------------------------
  const paneOpts = $derived.by<Array<{ id: string; label: string; iconName: string; on: boolean; dead: boolean; overflow: boolean }>>(() => {
    if (openDim === null || openDim === 'search') return []
    if (openDim === 'mode') return modeOptions().map((m) => ({ id: m.id, label: t(m.labelKey), iconName: m.icon, on: committed.mode === m.id, dead: m.dead, overflow: false }))
    if (openDim === 'chart') return chartOptions(sel.mode, scopeDead).map((c) => ({ id: c.id, label: t(c.labelKey), iconName: c.icon, on: committed.chart === c.id, dead: c.dead, overflow: c.overflow }))
    const cur = openDim === 'view' ? committed.view : openDim === 'carrier' ? committed.carrier : committed.period
    const dim = openDim
    return optionsOf(dim, sel, ctx).map((o) => ({ id: o.id, label: optLabel(o), iconName: o.icon, on: cur === o.id, dead: optDead(dim, o.id), overflow: false }))
  })
  const paneHeading = $derived.by<string>(() => {
    if (openDim === null || openDim === 'search') return ''
    let h = t(DIM_PANEL[openDim])
    if (openDim === 'chart') h += ' — ' + t(sel.mode === 'energy' ? 'results.mode.energy' : sel.mode === 'economic' ? 'results.mode.economic' : 'results.mode.sustainability')
    if (openDim === 'view' && chartDef) h += ' — ' + t(chartDef.labelKey)
    return h
  })
  const paneOverflowAt = $derived(paneOpts.findIndex((o) => o.overflow))
  /**
   * THE SECOND SECTION OF THE CHART PANEL — the views of the chart the reader is standing on.
   *
   * Built from `sel`, not from `committed`, and that is the point: hovering a chart above previews it, and
   * this row follows, so you can see what a chart offers to read it AS before choosing it. Both sections
   * share one hover fence in the markup (`.rc-secs`), so walking down from a hovered chart into its views
   * does not snap the preview back — click a view there and chart plus view commit together.
   *
   * Empty for every chart that offers no view at all; the markup then renders nothing, and `commitChart`
   * has already closed the panel.
   *
   * ONE BUTTON PER THING YOU CAN BE LOOKING AT. Profielen's two readings — the consumption/production pair
   * and the net import/export line — used to be a segmented strip inside the picture; they are named here
   * instead, beside the view they sit in, so the four rows read "Jaarsimulatie - Consumptie/Productie",
   * "Jaarsimulatie - Import/Export", "Live - Consumptie/Productie", "Live - Import/Export". The two halves
   * are separate rows of the string table and joined here, the way `paneHeading` joins its two.
   */
  const viewOpts = $derived.by<Array<{ id: string; view: string; page: string | null; label: string; iconName: string; on: boolean; dead: boolean }>>(() => {
    if (openDim !== 'chart') return []
    const here = viewOptId(sel)
    return viewOptionsFor(sel, ctx).map((o) => ({
      id: o.id, view: o.view, page: o.page,
      label: t(o.viewKey) + (o.pageKey ? ' - ' + t(o.pageKey) : ''),
      iconName: o.icon, on: here === o.id, dead: o.dead,
    }))
  })
  const viewHeading = $derived(t(DIM_PANEL.view) + (chartDef ? ' — ' + t(chartDef.labelKey) : ''))

  // ---- search ------------------------------------------------------------------------------------------------
  let searchQ = $state('')
  let searchHi = $state(0)
  interface SearchItem { label: string; type: string; iconName?: string; colorVar?: string; cls?: string; on: boolean; act: (() => void) | null }
  interface KfHome { labelKey: LabelKey; chart: string; view: string | null; page?: string; whereKey: LabelKey; when: () => boolean }
  const kfHomes = $derived.by<KfHome[]>(() => {
    const capsOk = (capDel != null && capDel > 0) || (capFeed != null && capFeed > 0)
    return [
      { labelKey: 'results.kpi.consumption', chart: 'profielen', view: 'fullsim', page: 'consprod', whereKey: 'rc.view.consprod', when: () => true },
      { labelKey: 'results.kpi.production', chart: 'profielen', view: 'fullsim', page: 'consprod', whereKey: 'rc.view.consprod', when: () => true },
      { labelKey: 'results.kpi.selfConsumption', chart: 'profielen', view: 'fullsim', page: 'consprod', whereKey: 'rc.view.consprod', when: () => true },
      { labelKey: 'results.kpi.selfSufficiency', chart: 'profielen', view: 'fullsim', page: 'consprod', whereKey: 'rc.view.consprod', when: () => true },
      { labelKey: 'rc.kf.imported', chart: 'profielen', view: 'fullsim', page: 'imexp', whereKey: 'rc.view.imexp', when: () => true },
      { labelKey: 'rc.kf.exported', chart: 'profielen', view: 'fullsim', page: 'imexp', whereKey: 'rc.view.imexp', when: () => true },
      { labelKey: 'common.peakOfftake', chart: 'profielen', view: 'fullsim', page: 'imexp', whereKey: 'rc.view.imexp', when: () => true },
      { labelKey: 'common.peakFeedin', chart: 'profielen', view: 'fullsim', page: 'imexp', whereKey: 'rc.view.imexp', when: () => true },
      { labelKey: 'rc.grid.importLimit', chart: 'netbelasting', view: 'duurkromme', whereKey: 'results.chart.netbelasting', when: () => capDel != null && capDel > 0 },
      { labelKey: 'rc.grid.exportLimit', chart: 'netbelasting', view: 'duurkromme', whereKey: 'results.chart.netbelasting', when: () => capFeed != null && capFeed > 0 },
      { labelKey: 'rc.grid.importLimitUsed', chart: 'netbelasting', view: 'duurkromme', whereKey: 'results.chart.netbelasting', when: () => capDel != null && capDel > 0 },
      { labelKey: 'rc.grid.exportLimitUsed', chart: 'netbelasting', view: 'duurkromme', whereKey: 'results.chart.netbelasting', when: () => capFeed != null && capFeed > 0 },
      { labelKey: 'rc.grid.timeOverImport', chart: 'netbelasting', view: 'duurkromme', whereKey: 'results.chart.netbelasting', when: () => capDel != null && capDel > 0 },
      { labelKey: 'rc.grid.timeOverExport', chart: 'netbelasting', view: 'duurkromme', whereKey: 'results.chart.netbelasting', when: () => capFeed != null && capFeed > 0 },
      { labelKey: 'results.bat.capacity', chart: 'batteries', view: null, whereKey: 'results.chart.batteries', when: () => (data.batteries?.capacity_MWh ?? 0) > 0 },
      { labelKey: 'results.bat.cycles', chart: 'batteries', view: null, whereKey: 'results.chart.batteries', when: () => (data.batteries?.capacity_MWh ?? 0) > 0 },
      { labelKey: 'common.lifetime', chart: 'batteries', view: null, whereKey: 'results.chart.batteries', when: () => (data.batteries?.capacity_MWh ?? 0) > 0 },
      { labelKey: 'results.gto.delivery', chart: 'gto', view: null, whereKey: 'results.chart.gto', when: () => !!data.gto },
      { labelKey: 'results.gto.saving', chart: 'gto', view: null, whereKey: 'results.chart.gto', when: () => !!data.gto },
      { labelKey: 'results.costs.importCosts', chart: 'energyCosts', view: null, whereKey: 'results.chart.energyCosts', when: () => ecCarriers.length > 0 },
      { labelKey: 'results.costs.exportRevenue', chart: 'energyCosts', view: null, whereKey: 'results.chart.energyCosts', when: () => ecCarriers.length > 0 },
      { labelKey: 'results.costs.netEnergy', chart: 'energyCosts', view: null, whereKey: 'results.chart.energyCosts', when: () => ecCarriers.length > 0 },
      { labelKey: 'results.capex.lifetime', chart: 'capexOpex', view: null, whereKey: 'results.chart.capexOpex', when: () => capexServed.length > 0 },
      { labelKey: 'results.co2.kpiLabel', chart: 'co2', view: null, whereKey: 'results.chart.co2', when: () => co2Carriers.length > 0 },
    ]
  })
  /**
   * The View rows of Profiles, as places the search can send you — all four combinations, named the way
   * the buttons name them. Built from the same `viewOptionsFor` the panel draws, so a row can never
   * appear here that is not on that list, and the dead ones (Live) are left out: the search sends you
   * somewhere, and there is no sending you to a view that is inert.
   */
  const viewHomes = $derived(
    viewOptionsFor({ ...committed, chart: 'profielen' }, ctx)
      .filter((o) => !o.dead)
      .map((o) => ({ chart: 'profielen', view: o.view, page: o.page ?? undefined,
                     label: t(o.viewKey) + (o.pageKey ? ' - ' + t(o.pageKey) : ''), icon: o.icon })),
  )
  /** Land on chart + view + page in one committed step, from wherever the column is standing. */
  function goTo(chart: string, view: string | null, page: string | undefined): void {
    let next = pick('chart', chart, committed, ctx)
    if (view) next = pick('view', view, next, ctx)
    if (page) next = pickPage(page, next, ctx)
    sel = next
    committed = { ...next }
    closePanel()
  }
  function reachableAvailable(chartId: string): boolean {
    const def = chartById(chartId)
    if (!def || !def.available || !def.mode) return false
    // The scope's own veto belongs HERE, at the one place the search row is built — a scope veto that the
    // selector honours but the search does not would let search reach a chart the scope can't answer.
    if (scopeDead.has(chartId)) return false
    return reachableCharts(def.mode).some((c) => c.id === chartId)
  }
  const searchItems = $derived.by<SearchItem[]>(() => {
    const items: SearchItem[] = []
    for (const c of chartOptions(sel.mode, scopeDead)) {
      if (c.dead) continue
      items.push({ label: t(c.labelKey), type: t('rc.search.typeChart'), iconName: c.icon, on: committed.chart === c.id, act: () => commitOption('chart', c.id) })
    }
    for (const h of viewHomes) {
      if (!reachableAvailable(h.chart)) continue
      items.push({
        label: h.label, type: t(DIM_WORD.view), iconName: h.icon,
        on: committed.chart === h.chart && committed.view === h.view && committed.page === (h.page ?? null),
        act: () => goTo(h.chart, h.view, h.page),
      })
    }
    for (const h of kfHomes) {
      if (!h.when() || !reachableAvailable(h.chart)) continue
      items.push({
        label: t(h.labelKey), type: tf('rc.search.typeKf', { where: t(h.whereKey) }),
        iconName: chartOptions(chartById(h.chart)?.mode ?? sel.mode, scopeDead).find((c) => c.id === h.chart)?.icon,
        on: committed.chart === h.chart && (!h.view || committed.view === h.view) && (!h.page || committed.page === h.page),
        act: () => goTo(h.chart, h.view, h.page),
      })
    }
    for (const r of legendRows) {
      items.push({ label: r.label, type: t('rc.search.typeSeries'), colorVar: r.colorVar, cls: r.cls, on: true, act: null })
    }
    const q = searchQ.trim().toLowerCase()
    if (!q) return items
    return items.filter((it) => it.label.toLowerCase().includes(q))
  })
  const searchShown = $derived(searchItems)
  function commitSearch(i: number): void {
    const it = searchShown[i]
    if (!it) return
    if (it.act) it.act()
    else closePanel()
  }

  // ---- global listeners: outside click closes, Ctrl+K opens search ------------------------------------------
  $effect(() => {
    const onDown = (e: PointerEvent): void => {
      if (!openDim) return
      const top = rootEl?.querySelector('.rc-top')
      if (top && e.target instanceof Node && top.contains(e.target)) return
      restore(); closePanel()
    }
    const onKey = (e: KeyboardEvent): void => {
      if ((e.ctrlKey || e.metaKey) && !e.altKey && (e.key === 'k' || e.key === 'K')) {
        e.preventDefault()
        if (openDim === 'search') (rootEl?.querySelector('.rc-input') as HTMLInputElement | null)?.focus()
        else { openPanel('search'); tick().then(() => (rootEl?.querySelector('.rc-input') as HTMLInputElement | null)?.focus()) }
      }
    }
    document.addEventListener('pointerdown', onDown)
    document.addEventListener('keydown', onKey)
    return () => { document.removeEventListener('pointerdown', onDown); document.removeEventListener('keydown', onKey) }
  })
  function onTopKeydown(e: KeyboardEvent): void {
    if (e.key === 'Escape' && openDim) { e.preventDefault(); restore(); closePanel(); return }
    const cell = (e.target as HTMLElement).closest?.('.rc-cell')
    if (cell && rootEl) {
      const cells = Array.from(rootEl.querySelectorAll<HTMLButtonElement>('.rc-cell'))
      const i = cells.indexOf(cell as HTMLButtonElement)
      let n: HTMLButtonElement | undefined
      if (e.key === 'ArrowRight') n = cells[(i + 1) % cells.length]
      else if (e.key === 'ArrowLeft') n = cells[(i + cells.length - 1) % cells.length]
      else if (e.key === 'Home') n = cells[0]
      else if (e.key === 'End') n = cells[cells.length - 1]
      if (n) { e.preventDefault(); cells.forEach((c) => (c.tabIndex = c === n ? 0 : -1)); n.focus() }
      return
    }
    if (openDim === 'search' && (e.target as HTMLElement).classList?.contains('rc-input')) {
      if (e.key === 'ArrowDown') { e.preventDefault(); searchHi = (searchHi + 1) % Math.max(1, searchShown.length) }
      else if (e.key === 'ArrowUp') { e.preventDefault(); searchHi = (searchHi - 1 + Math.max(1, searchShown.length)) % Math.max(1, searchShown.length) }
      else if (e.key === 'Enter') { e.preventDefault(); commitSearch(searchHi) }
      return
    }
    if (openDim && openDim !== 'search') {
      const opt = (e.target as HTMLElement).closest?.('[data-opt]')
      if (opt && rootEl) {
        const list = Array.from(rootEl.querySelectorAll<HTMLButtonElement>('[data-opt]'))
        const j = list.indexOf(opt as HTMLButtonElement)
        let nx: HTMLButtonElement | undefined
        if (e.key === 'ArrowRight' || e.key === 'ArrowDown') nx = list[(j + 1) % list.length]
        else if (e.key === 'ArrowLeft' || e.key === 'ArrowUp') nx = list[(j + list.length - 1) % list.length]
        else if (e.key === 'Home') nx = list[0]
        else if (e.key === 'End') nx = list[list.length - 1]
        if (nx) { e.preventDefault(); list.forEach((f) => (f.tabIndex = -1)); nx.tabIndex = 0; nx.focus() }
      }
    }
  }
  function onOptsLeave(): void { restore() }
  function onOptsFocusOut(e: FocusEvent): void {
    const to = e.relatedTarget as HTMLElement | null
    if (!to || !to.closest?.('[data-opt]')) restore()
  }
</script>

<div class="rc" bind:this={rootEl}>
  <div class="rc-top" onkeydown={onTopKeydown} role="presentation">
    <div class="rc-bar" role="toolbar" aria-label={t('results.header.modeGroup')} data-testid="rc-bar">
      {#each DIM_ORDER as d (d)}
        {@const how = cellHow(d, sel, ctx)}
        <button
          type="button"
          class="rc-cell"
          class:is-open={openDim === d}
          data-dim={d}
          data-how={how}
          aria-haspopup={how === 'free' ? 'true' : undefined}
          aria-expanded={how === 'free' ? openDim === d : undefined}
          aria-disabled={how !== 'free' ? 'true' : undefined}
          aria-label={cellAria(d, sel, ctx)}
          title={cellAria(d, sel, ctx)}
          tabindex={d === 'mode' ? 0 : -1}
          onclick={() => onCellClick(d)}>
          <span class="rc-cell__ic">{#if how !== 'off'}{@html cellIcon(d, sel, ctx, scopeDead)}{/if}</span>
          <span class="rc-cell__word">{t(DIM_WORD[d])}</span>
        </button>
      {/each}
      <button
        type="button"
        class="rc-cell rc-cell--search"
        class:is-open={openDim === 'search'}
        data-dim="search"
        aria-haspopup="true"
        aria-expanded={openDim === 'search'}
        aria-label={t('rc.search.tip')}
        title={t('rc.search.tip')}
        tabindex="0"
        onclick={() => onCellClick('search')}>
        <span class="rc-cell__ic">{@html icon('search', 20)}</span>
        <span class="rc-cell__word">{t(DIM_WORD.search)}</span>
      </button>
    </div>

    {#if openDim && openDim !== 'search'}
      <div class="rc-panelbox">
        <div class="rc-pane">
          <h3 class="rc-pane__h">{paneHeading}</h3>
          <!-- ONE HOVER FENCE AROUND BOTH SECTIONS (issue #154). `restore()` on leaving is what undoes a
               hover preview, and the Chart panel now has a SECOND section under the first: fencing each
               section on its own would snap the preview back the moment the pointer crossed the gap between
               them, which is exactly the move "pick a chart, then pick how to read it" is made of. -->
          <div class="rc-secs" role="presentation" onmouseleave={onOptsLeave} onfocusout={onOptsFocusOut}>
            <div class="rc-opts" role="listbox" tabindex="-1" aria-label={paneHeading}>
              {#each paneOpts as o, i (o.id)}
                {#if i === paneOverflowAt && paneOverflowAt > 0}
                  <h4 class="rc-pane__sub rc-pane__sub--overflow">{t('results.overflow.title')}</h4>
                {/if}
                <button
                  type="button"
                  class="rc-opt"
                  class:rc-opt--wide={openDim === 'chart' || openDim === 'mode'}
                  role="option"
                  data-opt={o.id}
                  data-off={o.dead ? 'yes' : undefined}
                  aria-selected={o.on}
                  aria-disabled={o.dead ? 'true' : undefined}
                  aria-label={o.dead ? tf(openDim === 'mode' ? 'rc.mode.dead' : openDim === 'carrier' ? 'rc.opt.noData' : 'rc.opt.deadView', { label: o.label }) : o.label}
                  title={o.dead ? t('rc.opt.notAvailable') : o.label}
                  tabindex="-1"
                  onmouseenter={() => { if (!o.dead && openDim && openDim !== 'search') preview(openDim, o.id) }}
                  onfocus={() => { if (!o.dead && openDim && openDim !== 'search') preview(openDim, o.id) }}
                  onclick={() => { if (o.dead || !openDim || openDim === 'search') return
                                   if (openDim === 'chart') commitChart(o.id)
                                   else commitOption(openDim, o.id) }}>
                  <span class="rc-opt__ic">{@html icon(o.iconName, 20)}</span>
                  <span class="rc-opt__w">{o.label}{#if o.on}<span class="rc-opt__check">{@html icon('check', 12)}</span>{/if}</span>
                </button>
              {/each}
            </div>
            <!-- WEERGAVE, WHERE IT BELONGS: under the chart it belongs to. It was a cell of its own on the
                 bar, switched off on every chart that offers no view — which is most of them. The row is
                 drawn only when there is something in it, and a chart with nothing in it closes the panel
                 instead (commitChart). -->
            {#if openDim === 'chart' && viewOpts.length > 0}
              <h4 class="rc-pane__sub rc-pane__sub--views" data-testid="rc-view-section">{viewHeading}</h4>
              <div class="rc-opts" role="listbox" tabindex="-1" aria-label={viewHeading}>
                {#each viewOpts as o (o.id)}
                  <button
                    type="button"
                    class="rc-opt rc-opt--wide"
                    role="option"
                    data-opt={o.id}
                    data-off={o.dead ? 'yes' : undefined}
                    aria-selected={o.on}
                    aria-disabled={o.dead ? 'true' : undefined}
                    aria-label={o.dead ? tf('rc.opt.deadView', { label: o.label }) : o.label}
                    title={o.dead ? t('rc.opt.notAvailable') : o.label}
                    tabindex="-1"
                    onmouseenter={() => { if (!o.dead) previewViewPage(o.view, o.page) }}
                    onfocus={() => { if (!o.dead) previewViewPage(o.view, o.page) }}
                    onclick={() => { if (!o.dead) commitViewPage(o.view, o.page) }}>
                    <span class="rc-opt__ic">{@html icon(o.iconName, 20)}</span>
                    <span class="rc-opt__w">{o.label}{#if o.on}<span class="rc-opt__check">{@html icon('check', 12)}</span>{/if}</span>
                  </button>
                {/each}
              </div>
            {/if}
          </div>
        </div>
      </div>
    {:else if openDim === 'search'}
      <div class="rc-panelbox">
        <div class="rc-pane" data-kind="search">
          <h3 class="rc-pane__h">{t('rc.search.title')}</h3>
          <div class="rc-field">
            {@html icon('search', 16)}
            <input
              class="rc-input"
              type="text"
              role="combobox"
              aria-expanded="true"
              aria-autocomplete="list"
              aria-controls="rc-slist"
              aria-label={t('rc.search.aria')}
              placeholder={t('rc.search.placeholder')}
              autocomplete="off"
              spellcheck="false"
              bind:value={searchQ}
              oninput={() => (searchHi = 0)} />
          </div>
          <h4 class="rc-pane__sub">{t('rc.search.results')}</h4>
          <div class="rc-slist" id="rc-slist" role="listbox" aria-label={t('rc.search.results')}>
            {#if searchShown.length === 0}
              <p class="rc-snone">{t('rc.search.none')}</p>
            {:else}
              {#each searchShown as it, i (it.type + it.label)}
                <div
                  class="rc-srow"
                  role="option"
                  tabindex="-1"
                  data-hi={i === searchHi ? 'yes' : 'no'}
                  data-committed={it.on ? 'yes' : 'no'}
                  aria-selected={i === searchHi}
                  onmouseenter={() => (searchHi = i)}
                  onpointerdown={(e) => e.preventDefault()}
                  onclick={() => commitSearch(i)}
                  onkeydown={(e) => { if (e.key === 'Enter') commitSearch(i) }}>
                  <span class="rc-srow__ic">
                    {#if it.iconName}{@html icon(it.iconName, 16)}
                    {:else}<span class="rc-mark {it.cls ?? ''}" style={it.colorVar ? `background:var(${it.colorVar})` : ''} aria-hidden="true"></span>{/if}
                  </span>
                  <span class="rc-srow__name">{it.label}</span>
                  <span class="rc-srow__type">{it.type}</span>
                  <span class="rc-srow__check">{#if it.on}{@html icon('check', 13)}{/if}</span>
                </div>
              {/each}
            {/if}
          </div>
        </div>
      </div>
    {/if}
  </div>

  <!-- The scope band. Only when the column is describing something other than the whole area, because the
       area is the resting state and does not need announcing. It says WHAT these numbers are about and is
       the way back — the affordance the old detail panel had, kept. It sits ABOVE the Calculate band: what
       the column is about outranks what it is waiting for. -->
  {#if !isAreaScope}
    <div class="rc-band rc-band--scope">
      <span class="rc-band__mark" aria-hidden="true">{@html icon(scopeKind === 'coop' ? 'totals' : 'bolt', 18)}</span>
      <span class="rc-scope__what">{scopeTitle}</span>
      {#if onback}
        <button type="button" class="rc-scope__back" onclick={onback}
                title={t('rc.scope.backToArea')} aria-label={t('rc.scope.backToArea')}>
          {t('rc.scope.backToArea')}
        </button>
      {/if}
    </div>
  {/if}

  <!-- THE CALCULATE BAND HAS LEFT THIS COLUMN (issue #160, PR #164's variant 2). The one control that
       runs the engine now stands on its own, top centre of the screen under the header:
       components/calcbar/CalculateBar.svelte owns the button, its four states and the words for them.
       It is not a statement ABOUT these charts, it is what produces them. `staged` and `oncalculate`
       went with it, straight from App.svelte, so nothing about running a year passes through here.
       The two banners below stayed, and inherited the `live` guard the button used to give them by
       standing in front of them: without an engine there is no button, and these are then the only
       things that can say what the column is waiting for. -->
  {#if !live}
    {#if busy}
      <div class="rc-band rc-band--busy" role="status" aria-live="polite">
        <span class="rc-spinner" aria-hidden="true"></span>
        <span>{tf('results.banner.simulating', { status: t('results.header.recomputing') })}</span>
      </div>
    {:else if !isFullYear}
      <div class="rc-band">
        <span class="rc-band__mark" aria-hidden="true">{@html icon('play', 18)}</span>
        <span>{t('results.banner.clickToRun')} <span class="rc-band__note">{t('results.banner.clickToRunNote')}</span></span>
      </div>
    {/if}
  {/if}

  <!-- ONE PICTURE, drawn by the component the Bedrijfsportaal's board also draws its cards with. `outerEl`
       is this whole column: in `dock` mode the graphs are fitted to the rail, and everything above them --
       the bar, the open panel, the bands -- is what they have to fit around. -->
  <ChartView {data} {sel} {ctx} {busy} {previewing} {baseline} {reflow} fit="dock" outerEl={rootEl}
             onlegend={(rows) => (legendRows = rows)} />
</div>

<style>
  .rc {
    display: flex;
    flex-direction: column;
    font-family: var(--lux-font-body);
    color: var(--lux-text);
  }
  .rc button { font: inherit; cursor: pointer; background: none; border: 0; padding: 0; color: inherit; }

  /* ---- the header card: bar + panel + sentence, welded into the slab top --------------------------------- */
  .rc-top {
    background: var(--lux-surface);
    border: 1px solid var(--lux-border);
    border-radius: var(--lux-radius-md) var(--lux-radius-md) 0 0;
    overflow: hidden;
  }
  .rc-bar {
    display: grid;
    grid-auto-flow: column;
    grid-auto-columns: 1fr;
    border-bottom: 1px solid var(--lux-border);
  }
  .rc-cell {
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 2px;
    min-height: 48px;
    min-width: 0;
    padding: 5px 1px 3px;
    border-bottom: 4px solid transparent;
    color: var(--lux-text-muted);
    transition: background var(--lux-transition), color var(--lux-transition);
  }
  .rc-cell:not(:last-child) { border-right: 1px solid var(--lux-border); }
  .rc-cell:hover { background: var(--lux-surface-2); color: var(--lux-text); }
  .rc-cell.is-open { color: var(--lux-accent); border-bottom-color: var(--lux-accent); }
  .rc-cell.is-open .rc-cell__word { font-weight: 800; }
  .rc-cell--search.is-open { background: var(--lux-accent-subtle); }
  .rc-cell[data-how='locked'] {
    cursor: not-allowed;
    color: var(--lux-text-faint);
    border-bottom-style: dashed;
    border-bottom-color: var(--lux-border-strong);
  }
  .rc-cell[data-how='locked']:hover { background: none; color: var(--lux-text-faint); }
  .rc-cell[data-how='off'] { cursor: not-allowed; color: var(--lux-text-faint); opacity: 0.72; }
  .rc-cell[data-how='off']:hover { background: none; color: var(--lux-text-faint); }
  .rc-cell[data-how='off'] .rc-cell__ic { width: 20px; height: 20px; }
  .rc-cell__ic { display: inline-flex; }
  .rc-cell__word {
    font-size: var(--lux-text-xs);
    font-weight: 600;
    line-height: 1.15;
    max-width: 100%;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }
  .rc-cell:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: -3px; }

  /* ---- the option panel, opened in the flow --------------------------------------------------------------- */
  .rc-panelbox { padding: 10px; border-bottom: 1px solid var(--lux-border); }
  .rc-pane__h {
    margin: 0 0 8px;
    font: 700 var(--lux-text-xs)/1 var(--lux-font-body);
    letter-spacing: 0.08em;
    text-transform: uppercase;
    color: var(--lux-text-faint);
  }
  .rc-opts { display: flex; flex-wrap: wrap; gap: 4px; }
  .rc-opt {
    flex: 1 1 74px;
    min-width: 74px;
    max-width: 130px;
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 3px;
    padding: 7px 4px;
    border-radius: var(--lux-radius-sm);
    color: var(--lux-text-muted);
    transition: background var(--lux-transition), color var(--lux-transition);
  }
  .rc-opt--wide { flex: 1 1 92px; min-width: 92px; max-width: none; }
  .rc-opt:hover { background: var(--lux-surface-2); color: var(--lux-text); }
  .rc-opt[aria-selected='true'] { background: var(--lux-accent-subtle); color: var(--lux-accent); }
  .rc-opt[aria-selected='true'] .rc-opt__w { font-weight: 800; }
  .rc-opt:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 1px; }
  .rc-opt__ic { display: inline-flex; }
  .rc-opt__w {
    display: inline-flex;
    align-items: baseline;
    justify-content: center;
    flex-wrap: wrap;
    gap: 3px;
    font-size: var(--lux-text-xs);
    line-height: 1.2;
    max-width: 100%;
    text-align: center;
    white-space: normal;
    overflow-wrap: anywhere;
  }
  .rc-opt__check { display: inline-flex; flex: none; align-self: center; }
  .rc-opt[data-off='yes'] { opacity: 0.45; cursor: not-allowed; }
  .rc-opt[data-off='yes']:hover { background: var(--lux-surface-2); color: inherit; }
  .rc-opt[data-off='yes'] .rc-opt__w { text-decoration: line-through; }
  .rc-pane__sub {
    margin: 10px 0 4px;
    font: 700 var(--lux-text-xs)/1 var(--lux-font-body);
    letter-spacing: 0.08em;
    text-transform: uppercase;
    color: var(--lux-text-faint);
  }
  .rc-pane__sub--overflow { flex-basis: 100%; border-top: 1px dashed var(--lux-border-strong); padding-top: 6px; }
  /* The Weergave section of the Chart panel. A solid rule rather than the overflow row's dashed one: that
     one marks charts the six-slot rule pushed out, this one starts a second question. */
  .rc-pane__sub--views { border-top: 1px solid var(--lux-border); padding-top: 8px; }

  /* ---- the search pane -------------------------------------------------------------------------------------- */
  .rc-field {
    display: flex;
    align-items: center;
    gap: 7px;
    padding: 4px 0;
    color: var(--lux-text-faint);
  }
  .rc-field:focus-within { box-shadow: inset 0 -2px 0 var(--lux-accent); }
  .rc-input {
    flex: 1;
    min-width: 0;
    min-height: 24px;
    border: 0;
    background: none;
    color: var(--lux-text);
    font: 400 var(--lux-text-sm)/1.4 var(--lux-font-body);
  }
  .rc-input::placeholder { color: var(--lux-text-faint); }
  .rc-input:focus-visible { outline: none; }
  .rc-slist {
    max-height: 208px;
    overflow-y: auto;
    display: flex;
    flex-direction: column;
    gap: 1px;
    scrollbar-width: thin;
  }
  .rc-srow {
    display: grid;
    grid-template-columns: 18px 1fr auto 14px;
    align-items: center;
    gap: 8px;
    min-height: 30px;
    padding: 4px 8px;
    border-radius: var(--lux-radius-sm);
    font-size: var(--lux-text-sm);
    color: var(--lux-text);
    cursor: pointer;
    box-shadow: inset 3px 0 0 transparent;
  }
  .rc-srow[data-hi='yes'] { background: var(--lux-surface-2); box-shadow: inset 3px 0 0 var(--lux-accent); }
  .rc-srow[data-committed='yes'][data-hi='yes'] { background: var(--lux-accent-subtle); }
  .rc-srow__ic { display: inline-flex; justify-content: center; color: var(--lux-text-muted); }
  .rc-srow__name { min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .rc-srow__type { font-size: var(--lux-text-xs); color: var(--lux-text-faint); }
  .rc-srow__check { display: inline-flex; color: var(--lux-accent); }
  .rc-snone { margin: 4px 0; font-size: var(--lux-text-xs); color: var(--lux-text-faint); }

  /* ---- the sentence, which is the chart's sub-line: see `.rc-sub` in the result card ----------------------- */

  /* `.rc-calc` stood here — the full-width slab that ran the engine. It is the Pill under the header
     now; its styling went with it to components/calcbar/CalcBarPill.svelte. */

  /* ---- the banners, welded into the slab ---------------------------------------------------------------------- */
  .rc-band {
    display: flex;
    align-items: center;
    gap: var(--lux-space-3);
    min-height: 36px;
    padding: 8px 12px;
    background: var(--lux-cta-bg);
    border: 1px solid var(--lux-border);
    border-top: 0;
    color: var(--lux-brand-black);
    font-family: var(--lux-font-heading);
    font-size: var(--lux-text-sm);
    line-height: 1.35;
  }
  .rc-band__mark { flex: none; display: inline-flex; }
  .rc-band__note { display: block; margin-top: 2px; font-size: var(--lux-text-xs); opacity: 0.75; }
  .rc-band--busy { justify-content: center; }
  /* The scope band reads as a statement about the column, not a call to action, so it drops the CTA fill and
     sits on the panel's own surface. The way back is the only interactive thing in it. */
  .rc-band--scope {
    background: var(--lux-surface-2);
    color: var(--lux-text);
    gap: var(--lux-space-2);
  }
  .rc-scope__what { flex: 1 1 auto; min-width: 0; }
  .rc-scope__back {
    flex: none;
    background: none;
    border: 0;
    padding: 2px 4px;
    margin: -2px -4px;
    border-radius: var(--lux-radius-sm);
    color: var(--lux-accent);
    font: inherit;
    text-decoration: underline;
    text-underline-offset: 2px;
    cursor: pointer;
  }
  .rc-scope__back:hover { color: var(--lux-accent-strong); }
  .rc-scope__back:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 2px; }
  .rc-spinner {
    flex: none;
    width: 16px; height: 16px;
    border: 2px solid var(--lux-border-strong);
    border-top-color: var(--lux-accent-fill);
    border-radius: var(--lux-radius-full);
    animation: rc-spin 900ms linear infinite;
  }
  @keyframes rc-spin { to { transform: rotate(360deg); } }
  @media (prefers-reduced-motion: reduce) { .rc-spinner { animation-duration: 0.01ms; } }

</style>
