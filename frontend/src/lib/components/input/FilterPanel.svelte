<script lang="ts">
  // The remake's `gr_filterInterface` (REMAKE_SPEC - Zero_Interface shell.md §6): the panel that BUILDS a
  // selection of grid connections — by option, by grid loop picked on the map, or by clicking buildings on and
  // off — and hands that selection to the results panel as one group.
  //
  // Structure and every string are the source's: header `MAAK EEN SELECTIE VAN GEBOUWEN`, sub `Filteropties`,
  // the `-` placeholder combo that snaps back after each pick (`cb_filterOptions`), the `Active filters` list
  // (`t_activeFilters`), the loop status line (`t_selectedGridLoop` TextCode, three verbatim branches),
  // `Verwijder alle filters` (`button_clearFilters`), `Handmatige selectie` ↔ `Selectie voltooien`
  // (`button_manualFilterSelection`'s runtime LabelCode) and `Wis handmatige selectie`
  // (`button_removeManualSelection`).
  //
  // WHAT IS DATA AND WHAT IS MARKUP: the option list comes from lib/filters.ts (`filterMenu`, the port of
  // `f_setFilterComboBoxOptions`' add-order + presence gates). This component renders whatever it is given and
  // knows no filter id — issue #5's registry-driven constraint. Blocked rows are shown DISABLED with their
  // reason instead of being hidden, the same honesty deviation MapOverlayStrip makes.
  import SegmentedControl from '../common/SegmentedControl.svelte'
  import { t, tf } from '../../i18n/labels'
  import type { ActiveFilter, FilterId, FilterMenuRow, PickerState } from '../../filters'
  import { activeKey, filterDef } from '../../filters'

  let { menu = [] as readonly FilterMenuRow[], active = [] as readonly ActiveFilter[],
    pickers, manualMode = false, selectionIds = [] as readonly string[], regions = [] as readonly any[],
    ontoggleregion = undefined as ((id: string) => void) | undefined,
    typeCensus = [] as readonly (readonly [string, number])[], total = 0,
    errorText = null as string | null, promptText = null as string | null,
    closable = true,
    onpick, onremove, onclearall, ontogglemanual, onclearmanual, onthreshold, onclose, onpickgc }: {
    menu?: readonly FilterMenuRow[]
    /** `c_selectedFilterOptions`, in the order they were switched on */
    active?: readonly ActiveFilter[]
    /** `c_filterSelectedGridLoops` + the two manual collections */
    pickers: PickerState
    /** G5-F3: `/geo.regions[]` — de buurtgrenzen uit het projectbestand */
    regions?: readonly any[]
    ontoggleregion?: (id: string) => void
    /** `b_inManualFilterSelectionMode` */
    manualMode?: boolean
    /** `c_selectedGridConnections` */
    selectionIds?: readonly string[]
    /** every GC class the engine reports for this dataset, with its count — measured, not assumed */
    typeCensus?: readonly (readonly [string, number])[]
    /** how many connections the engine serves in total */
    total?: number
    /** the verbatim "filter gives no results" error, after a revert */
    errorText?: string | null
    /** the verbatim forced-click prompt of an interactive filter with an empty picker set */
    promptText?: string | null
    /**
     * #155 — mag dit paneel weg? Tijdens het SAMENSTELLEN van een energiehub niet: het paneel IS daar het
     * selectiegereedschap, en het wegklikken zou de selectie wissen en de kaartmodus terugzetten naar DEFAULT
     * terwijl de band erboven nog om gebouwen vraagt. Afsluiten doe je daar met Annuleer configuratie.
     */
    closable?: boolean
    onpick?: (id: FilterId, arg?: string) => void
    onremove?: (key: string) => void
    onclearall?: () => void
    ontogglemanual?: () => void
    onclearmanual?: () => void
    onthreshold?: (key: string, value: number) => void
    onclose?: () => void
    onpickgc?: (id: string) => void
  } = $props()

  const activeKeys = $derived(new Set(active.map(activeKey)))
  const keyOfRow = (r: FilterMenuRow): string => (r.arg ? `${r.def.id}:${r.arg}` : r.def.id)
  /** Menu entries carry the class name for the expanded GC_TYPE rows; everything else is just the label. */
  const rowLabel = (r: FilterMenuRow): string => (r.arg ? `${r.arg} (${r.count ?? 0})` : t(r.def.labelKey))
  const chipLabel = (a: ActiveFilter): string =>
    a.arg ? `${t(filterDef(a.id).labelKey)}: ${a.arg}` : t(filterDef(a.id).labelKey)

  /** cb_filterOptions is a plain select whose value is always reset to the placeholder (`setValueIndex(0,false)`). */
  let comboValue = $state('')
  function onCombo(e: Event) {
    const el = e.currentTarget as HTMLSelectElement
    const raw = el.value
    el.value = '' // snap back to `-`, exactly like the source
    comboValue = ''
    if (!raw) return
    const i = raw.indexOf(':')
    if (i < 0) onpick?.(raw as FilterId)
    else onpick?.(raw.slice(0, i) as FilterId, raw.slice(i + 1))
  }

  const remakeRows = $derived(menu.filter((r) => r.def.origin === 'remake'))
  const luxRows = $derived(menu.filter((r) => r.def.origin === 'lux2'))
  const blockedRows = $derived(menu.filter((r) => r.disabledReason === 'blocked'))

  /** t_selectedGridLoop's TextCode, all three branches. */
  const loopStatus = $derived(
    pickers.loops.length === 1 ? tf('filter.status.loopOne', { id: pickers.loops[0] })
      : pickers.loops.length > 1 ? t('filter.status.loopMany')
        : t('filter.status.loopNone'),
  )
  const SHOWN_CHIPS = 12
</script>

<aside class="fp pointer-events-auto" data-testid="filter-panel"
       data-active-filters={active.map(activeKey).join(',')}
       data-selection-count={selectionIds.length}
       data-manual-mode={manualMode}>
  <div class="fp__head">
    <h2 class="fp__title">{t('filter.panel.title')}</h2>
    {#if closable}
      <button type="button" class="fp__x" aria-label={t('filter.panel.close')} title={t('filter.panel.close')}
              data-testid="filter-close" onclick={() => onclose?.()}>✕</button>
    {/if}
  </div>

  <!-- The census the options are built from: the engine's own GC classes, counted. Data, not assumption. -->
  {#if typeCensus.length}
    <p class="fp__hint" data-testid="filter-type-census">
      {tf('filter.panel.census', { n: total })} · {typeCensus.map(([k, n]) => `${n}× ${k}`).join(' · ')}
    </p>
  {/if}

  <!-- cb_filterOptions: placeholder `-` at index 0, dynamic items, snap-back after every pick. -->
  <p class="fp__sub">{t('filter.panel.optionsHeader')}</p>
  <select class="fp__combo" data-testid="filter-combo" bind:value={comboValue} onchange={onCombo}
          aria-label={t('filter.panel.optionsHeader')}>
    <option value="">{t('filter.panel.placeholder')}</option>
    {#each remakeRows as r (keyOfRow(r))}
      <option value={keyOfRow(r)} disabled={!r.enabled || activeKeys.has(keyOfRow(r))}
              data-source={r.def.dataSource}>{rowLabel(r)}{r.enabled ? '' : ' — ✕'}</option>
    {/each}
    {#if luxRows.length}
      <optgroup label={t('filter.panel.extraHeader')}>
        {#each luxRows as r (keyOfRow(r))}
          <option value={keyOfRow(r)} disabled={!r.enabled || activeKeys.has(keyOfRow(r))}
                  data-source={r.def.dataSource}>{rowLabel(r)}</option>
        {/each}
      </optgroup>
    {/if}
  </select>

  <!-- G5-F3: de buurtkiezer. SELECTED_NEIGHBORHOOD is een INTERACTIEVE filter: zonder keuze filtert hij niet,
       hij vraagt om een klik (f_applyFilter r.1003-1043). De grenzen komen uit het projectbestand zelf
       (/geo.regions[]); welke aansluiting in welke buurt valt wordt op coördinaat bepaald — dat staat er ook bij,
       want AnyLogic gebruikt daar zijn eigen GIS-runtime voor die headless niet bestaat. -->
  {#if regions.length && active.some((a) => a.id === 'SELECTED_NEIGHBORHOOD')}
    <p class="fp__sub">{t('filter.neighbourhood.pick')}</p>
    <!-- A2 (Auke, 26 Jul): same choice-list shape as everywhere else, but as="multi" — several
         neighbourhoods may be on at once, so these stay aria-pressed toggles in a role=group, not radios.
         Handler, ids and counts are untouched. -->
    <div data-testid="filter-region-picker">
      <SegmentedControl
        as="multi"
        layout="wrap"
        size="sm"
        ariaLabel={t('filter.neighbourhood.pick')}
        value={pickers.regions ?? []}
        onselect={(v) => ontoggleregion?.(v)}
        options={regions.map((r) => ({
          value: String(r.id),
          label: `${r.name || r.id} (${r.connectionCount})`,
          testid: 'filter-region',
        }))} />
    </div>
    <p class="fp__hint">{t('filter.neighbourhood.membership')}</p>
  {/if}

  <!-- button_manualFilterSelection + button_removeManualSelection (§2.1 rows 14-15). -->
  <div class="fp__row">
    <button type="button" class="fp__btn" class:fp__btn--on={manualMode} data-testid="filter-manual-toggle"
            aria-pressed={manualMode} onclick={() => ontogglemanual?.()}>
      {manualMode ? t('filter.button.manualDone') : t('filter.button.manual')}
    </button>
    <button type="button" class="fp__btn fp__btn--ghost" data-testid="filter-manual-clear"
            disabled={pickers.manualSelected.length === 0 && pickers.manualDeselected.length === 0}
            onclick={() => onclearmanual?.()}>{t('filter.button.clearManual')}</button>
  </div>
  {#if manualMode}
    <p class="fp__prompt" data-testid="filter-manual-hint">{t('filter.prompt.manual')}</p>
  {/if}
  {#if pickers.manualSelected.length || pickers.manualDeselected.length}
    <p class="fp__hint" data-testid="filter-manual-counts">
      {tf('filter.status.manualCount', { sel: pickers.manualSelected.length, des: pickers.manualDeselected.length })}
    </p>
  {/if}

  <!-- t_activeFilters: one row per active filter, each removable (f_removeFilter re-applies the rest). -->
  <p class="fp__sub">{active.length ? t('filter.panel.activeHeader') : t('filter.panel.noneActive')}</p>
  {#if active.length}
    <ul class="fp__chips" data-testid="filter-active-list">
      {#each active as a (activeKey(a))}
        {@const def = filterDef(a.id)}
        <li class="fp__chip" data-filter-key={activeKey(a)} data-source={def.dataSource}>
          <span class="fp__chip-label" title={t(def.noteKey)}>{chipLabel(a)}</span>
          {#if def.threshold}
            <input class="fp__num" type="number" data-testid="filter-threshold" data-filter-key={activeKey(a)}
                   min={def.threshold.min} step={def.threshold.step} value={a.threshold ?? def.threshold.initial}
                   aria-label={`${t(def.labelKey)} (${def.threshold.unit})`}
                   oninput={(e) => onthreshold?.(activeKey(a), Number((e.currentTarget as HTMLInputElement).value))} />
            <span class="fp__unit">{def.threshold.unit}</span>
          {/if}
          {#if def.dataSource === 'derived'}<span class="fp__tag" title={t(def.noteKey)}>afgeleid</span>{/if}
          <button type="button" class="fp__chip-x" data-testid="filter-remove" data-filter-key={activeKey(a)}
                  aria-label={`${chipLabel(a)} — ${t('map.building.close')}`}
                  onclick={() => onremove?.(activeKey(a))}>✕</button>
        </li>
      {/each}
    </ul>
  {/if}

  <!-- t_selectedGridLoop: only visible while the loop filter is active, three verbatim branches. -->
  {#if activeKeys.has('GRIDTOPOLOGY_SELECTEDLOOP')}
    <p class="fp__hint" data-testid="filter-loop-status">{loopStatus}</p>
  {/if}
  {#if promptText}
    <p class="fp__prompt" data-testid="filter-prompt">{promptText}</p>
  {/if}
  {#if errorText}
    <p class="fp__error" role="alert" data-testid="filter-error">{errorText}</p>
  {/if}

  <!-- button_clearFilters -->
  <button type="button" class="fp__btn fp__btn--wide" data-testid="filter-clear-all"
          disabled={active.length === 0} onclick={() => onclearall?.()}>{t('filter.button.clearAll')}</button>

  <!-- The resulting selection, as chips. >1 connection means the results panel shows the engine's coop. -->
  <div class="fp__sel">
    <p class="fp__sub">
      {t('filter.selection.header')}
      <span class="fp__count" data-testid="filter-selection-count">{selectionIds.length}</span>
    </p>
    {#if selectionIds.length === 0}
      <p class="fp__hint">{t('filter.selection.empty')}</p>
    {:else}
      <p class="fp__hint">{tf('filter.panel.matchCount', { n: selectionIds.length })}</p>
      {#if selectionIds.length === 1}<p class="fp__hint">{t('filter.selection.single')}</p>{/if}
      <ul class="fp__chips" data-testid="filter-selection-chips">
        {#each selectionIds.slice(0, SHOWN_CHIPS) as id (id)}
          <li class="fp__chip fp__chip--gc" data-gc-id={id}>
            <button type="button" class="fp__chip-label fp__chip-btn" onclick={() => onpickgc?.(id)}>{id}</button>
          </li>
        {/each}
        {#if selectionIds.length > SHOWN_CHIPS}
          <li class="fp__chip fp__chip--more">{tf('filter.selection.more', { n: selectionIds.length - SHOWN_CHIPS })}</li>
        {/if}
      </ul>
    {/if}
  </div>

  <!-- Blocked-honest: every option the engine cannot serve yet, named, with the missing field. -->
  {#if blockedRows.length}
    <details class="fp__blocked" data-testid="filter-blocked">
      <summary>{t('filter.panel.blockedHeader')} ({blockedRows.length})</summary>
      {#each blockedRows as r (keyOfRow(r))}
        <p class="fp__blocked-row" data-filter-id={r.def.id}>
          <b>{t(r.def.labelKey)}</b> — <span data-testid="filter-blocked-note">{t(r.def.noteKey)}</span>
        </p>
      {/each}
    </details>
  {/if}
</aside>

<style>
  /* E4 restyle. Three things happened here and nothing else — no markup, no string, no behaviour moved.
     1. Every literal is a token now: the two hardcoded whites on the accent fill became --lux-on-accent
        (E1's new token) and the two --lux-danger-fg uses lost their hardcoded red fallback, which could
        never fire because the token is defined unconditionally in both themes.
     2. Type floor. The panel wrote 9, 10 and 11 px in 14 places; lux-tokens.css:42 says "NOOIT kleiner
        dan 12px" and the E0 audit measured 10 px --lux-text-faint on a 95 %-opaque panel over a moving
        map as the worst contrast combination in the app. All of them are --lux-text-xs (12 px) now.
     3. The panel-header pattern, identical in FilterPanel / EHubSelectionBanner / CapacitySharingModal: a head row
        with a bottom border, the title in the shared .lux-panel-title recipe (--lux-font-heading, 600,
        0.01em, --lux-text) one step down the scale at --lux-text-base, and a 22 px square close button.
        The audit found five title sizes, three weights and four letter-spacings over the five screens;
        the two docked panels take the same recipe from Panel.svelte / .lux-panel-title verbatim. */
  /* ISSUE #155 — THE PANEL NO LONGER POSITIONS ITSELF. It used to be `position: fixed` at
     --lux-header-offset, left --lux-dock-left-clear; the e-hub selection band was fixed at the SAME left with
     a hand-tuned +44 px top, and the two were kept apart by never being on screen together (opening the hub
     closed the filter). #155 asks for the opposite: the hub is BUILT with the filter, so the band and this
     panel are stacked, band first. Two independently-fixed panels cannot be stacked without hardcoding one
     panel's height into the other's `top`, so the anchoring moved into ONE owner — `.left-overlay-stack` in
     App.svelte, which carries the old left/top/z-index/max-height/overflow verbatim and lays its children out
     with a flex gap. This panel is a plain block in that column now; the width is the column's.
     Everything below this rule is untouched. */
  .fp {
    display: flex;
    flex-direction: column;
    gap: var(--lux-space-1_5);
    padding: var(--lux-space-3);
    border: 1px solid var(--lux-border);
    border-radius: var(--lux-radius-md);
    background: color-mix(in srgb, var(--lux-surface) 95%, transparent);
    backdrop-filter: blur(8px);
  }

  .fp__head {
    display: flex; align-items: center; justify-content: space-between; gap: var(--lux-space-3);
    padding-bottom: var(--lux-space-2); border-bottom: 1px solid var(--lux-border);
  }
  /* Z1 (plan "Svelte UI in the AnyLogic order"): the left side of the original writes its block headings —
     SCENARIO, TYPES, and this panel's own "MAAK EEN SELECTIE VAN GEBOUWEN" — in the blocky display face.
     The string was already the source's caps text; only the face, tracking and line-height move, so the
     three left-hand headings now read as one family. Colour follows the panel titles, not the accent,
     because this heading sits on a floating panel over the map. */
  .fp__title {
    flex: 1; min-width: 0;
    font: 400 var(--lux-text-base)/1.15 var(--lux-font-display);
    letter-spacing: 0.03em; color: var(--lux-text);
  }
  .fp__x {
    flex: none; display: grid; place-items: center; width: 22px; height: 22px;
    border: 0; border-radius: var(--lux-radius-sm); background: transparent;
    color: var(--lux-text-faint); font-size: var(--lux-text-xs); line-height: 1; cursor: pointer;
  }
  .fp__x:hover { color: var(--lux-text); background: var(--lux-surface-2); }

  .fp__sub {
    display: flex; align-items: center; gap: var(--lux-space-1_5);
    margin-top: var(--lux-space-1);
    font: 700 var(--lux-text-xs)/1.2 var(--lux-font-heading);
    letter-spacing: 0.06em; color: var(--lux-text-muted);
  }
  .fp__count {
    display: inline-grid; place-items: center; min-width: 20px; height: 18px; padding: 0 var(--lux-space-1);
    border-radius: var(--lux-radius-full); background: var(--lux-accent-fill); color: var(--lux-on-accent);
    font-size: var(--lux-text-xs); font-weight: 800;
  }

  .fp__combo {
    width: 100%; padding: var(--lux-space-1_5) var(--lux-space-2);
    border: 1px solid var(--lux-border); border-radius: var(--lux-radius-sm);
    background: var(--lux-surface-2); color: var(--lux-text); font-size: var(--lux-text-xs);
  }

  .fp__row { display: flex; gap: var(--lux-space-1); }
  .fp__btn {
    flex: 1; padding: var(--lux-space-1_5) var(--lux-space-2);
    border: 1px solid var(--lux-border); border-radius: var(--lux-radius-sm);
    background: var(--lux-surface-2); color: var(--lux-text-muted);
    font-size: var(--lux-text-xs); font-weight: 600; cursor: pointer;
  }
  .fp__btn:hover:not(:disabled) { border-color: var(--lux-accent-border); color: var(--lux-accent-strong); }
  .fp__btn:disabled { opacity: 0.45; cursor: not-allowed; }
  /* On-state: fill + border + weight 600->800, three cues, so it reads without colour (DESIGN.md §0.3). */
  .fp__btn--on { background: var(--lux-accent-fill); border-color: var(--lux-accent-fill); color: var(--lux-on-accent); font-weight: 800; }
  .fp__btn--ghost { background: transparent; }
  .fp__btn--wide { width: 100%; }

  .fp__chips { display: flex; flex-wrap: wrap; gap: var(--lux-space-1); list-style: none; margin: 0; padding: 0; }
  .fp__chip {
    display: inline-flex; align-items: center; gap: var(--lux-space-1);
    padding: var(--lux-space-1) var(--lux-space-1) var(--lux-space-1) var(--lux-space-2);
    border: 1px solid var(--lux-accent-border); border-radius: var(--lux-radius-full);
    background: color-mix(in srgb, var(--lux-accent-fill) 12%, transparent);
    font-size: var(--lux-text-xs); color: var(--lux-text);
  }
  .fp__chip--gc { border-color: var(--lux-border); background: var(--lux-surface-2); padding: var(--lux-space-1) var(--lux-space-2); }
  .fp__chip--more { border-style: dashed; color: var(--lux-text-faint); padding: var(--lux-space-1) var(--lux-space-2); }
  .fp__chip-label { max-width: 150px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .fp__chip-btn { border: 0; background: transparent; color: inherit; font: inherit; cursor: pointer; padding: 0; }
  .fp__chip-btn:hover { color: var(--lux-accent-strong); text-decoration: underline; }
  .fp__chip-x {
    border: 0; background: transparent; color: var(--lux-text-faint); cursor: pointer;
    font-size: var(--lux-text-xs); line-height: 1; padding: var(--lux-space-1);
  }
  .fp__chip-x:hover { color: var(--lux-danger-fg); }
  .fp__tag {
    padding: 0 var(--lux-space-1); border-radius: var(--lux-radius-sm); background: var(--lux-surface-2);
    font-size: var(--lux-text-xs); font-weight: 700; letter-spacing: 0.03em; color: var(--lux-text-faint);
  }
  .fp__num {
    width: 62px; padding: var(--lux-space-1); border: 1px solid var(--lux-border); border-radius: var(--lux-radius-sm);
    background: var(--lux-surface); color: var(--lux-text); font-size: var(--lux-text-xs); font-variant-numeric: tabular-nums;
  }
  .fp__unit { font-size: var(--lux-text-xs); color: var(--lux-text-faint); }

  .fp__hint { font-size: var(--lux-text-xs); line-height: 1.35; color: var(--lux-text-faint); }
  .fp__prompt { font-size: var(--lux-text-xs); font-weight: 700; color: var(--lux-accent-strong); }
  .fp__error { font-size: var(--lux-text-xs); line-height: 1.35; color: var(--lux-danger-fg); }

  .fp__sel { border-top: 1px solid var(--lux-border); padding-top: var(--lux-space-1_5); }

  .fp__blocked {
    border-top: 1px solid var(--lux-border); padding-top: var(--lux-space-1_5);
    font-size: var(--lux-text-xs); color: var(--lux-text-faint);
  }
  .fp__blocked > summary { cursor: pointer; font-weight: 700; color: var(--lux-text-muted); }
  .fp__blocked-row { margin-top: var(--lux-space-1); line-height: 1.35; }
</style>
