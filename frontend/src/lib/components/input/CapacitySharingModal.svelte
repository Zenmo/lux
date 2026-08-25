<script lang="ts">
  // The remake's `gr_nfatoSettings` — state 2 of the configurator (`f_setTab(NFATO)`), the capacity-sharing
  // (non-firm ATO) modal. Source: `REMAKE_SPEC - tabMobility + tabEHub.md` §gr_nfatoSettings, the ten-row table.
  //
  // WHAT IS DATA: the eight live controls are NOT written out here. They come from the engine
  // (`GET /capacity-sharing` → `CapacitySharingCatalog.controls()`), each with the source's own min/max/step/
  // default, and this component renders whatever it is handed, split over the Week and Weekend columns by the
  // control's own `column` field. Only the label KEYS are local, because every visible word must come from
  // labels.ts.
  //
  // NO ActionCode, faithfully: the G2 pass measured that these six sliders have no per-change callback in the
  // source — they are READ at confirm time by `f_constructCapacitySharingArrays`. So moving a slider here posts
  // nothing; the whole panel is one batched submit, exactly like the original.
  //
  // The two status texts are the source's, including its own inconsistency: the initial receiving prompt reads
  // "Klik het bedrijf …" while `f_resetCapacitySharingSettings` writes back "Klik op een gebouw …". Both strings
  // are in labels.ts; this panel shows the initial one and the reset wording is kept for the record.
  import SegmentedControl from '../common/SegmentedControl.svelte'
  import { t, tf } from '../../i18n/labels'
  import { DIRECTION, WEEKEND_DISTINCTION, ehubState } from '../../ehub.svelte'
  import type { CapacitySharingControl, EHubControlDef } from '../../ehub.svelte'
  import { EHUB_CONTROLS } from '../../ehub.svelte'

  let { gcOptions = [] as readonly { id: string; type?: string }[], onconfirm, oncancel }: {
    /** Every connection the engine serves — the dropdown fallback for the map click. */
    gcOptions?: readonly { id: string; type?: string }[]
    onconfirm?: () => void
    oncancel?: () => void
  } = $props()

  const defOf = (id: string): EHubControlDef | undefined => EHUB_CONTROLS.find((c) => c.id === id)
  const labelOf = (c: CapacitySharingControl): string => {
    const d = defOf(c.id)
    return d ? t(d.labelKey) : c.sourceLabel
  }

  const weekendOn = $derived(ehubState.values[WEEKEND_DISTINCTION] === true)
  const weekCols = $derived(ehubState.controls.filter((c) => c.column === 'week'))
  const weekendCols = $derived(ehubState.controls.filter((c) => c.column === 'weekend'))
  const direction = $derived(ehubState.controls.find((c) => c.id === DIRECTION))
  const weekendCb = $derived(ehubState.controls.find((c) => c.id === WEEKEND_DISTINCTION))

  /** The three radio options in the source's index order (0 = Afname, 1 = Teruglevering, 2 = Beide). */
  const DIRECTION_KEYS = ['ehub.nfato.direction.afname', 'ehub.nfato.direction.teruglevering', 'ehub.nfato.direction.beide'] as const

  const num = (id: string, fb: number): number => {
    const v = ehubState.values[id]
    return typeof v === 'number' ? v : fb
  }
  /** The source shares AT NIGHT when start > end — worth saying, since the sliders make it easy to hit. */
  const nightWrap = $derived(num('sl_capacitySharingWeekStartTime', 8) > num('sl_capacitySharingWeekEndTime', 20))
</script>

<div class="cs" role="dialog" aria-modal="false" aria-label={t('ehub.nfato.title')} data-testid="ehub-nfato">
  <div class="cs__head">
    <h2 class="cs__title">{t('ehub.nfato.title')}</h2>
  </div>

  <!-- t_capacitySharingRecievingGC / t_capacitySharingSendingGC: prompt before the pick, "… zal ontvangen" /
       "… zal leveren" after it. Verbatim, typo'd field names and all. -->
  <p class="cs__status" data-testid="ehub-status-receiving">
    {ehubState.recievingGC
      ? tf('ehub.nfato.receivingChosen', { id: ehubState.recievingGC })
      : t('ehub.nfato.pickReceiving')}
  </p>
  <p class="cs__status" data-testid="ehub-status-sending">
    {ehubState.sendingGC
      ? tf('ehub.nfato.sendingChosen', { id: ehubState.sendingGC })
      : ehubState.recievingGC ? t('ehub.nfato.pickSending') : ''}
  </p>

  <!-- Dropdown fallback next to the map click (the owner-approved deviation: the frontend supplies
       p_gridConnectionID directly, so a connection without a clickable footprint is still selectable). -->
  <p class="cs__hint">{t('ehub.nfato.pickOnMap')}</p>
  <label class="cs__field">
    <span>{t('ehub.nfato.receivingLabel')}</span>
    <select bind:value={ehubState.recievingGC} data-testid="ehub-pick-receiving">
      <option value={null}>{t('ehub.nfato.dropdownPlaceholder')}</option>
      {#each gcOptions as g (g.id)}<option value={g.id}>{g.id}{g.type ? ` · ${g.type}` : ''}</option>{/each}
    </select>
  </label>
  <label class="cs__field">
    <span>{t('ehub.nfato.sendingLabel')}</span>
    <select bind:value={ehubState.sendingGC} data-testid="ehub-pick-sending">
      <option value={null}>{t('ehub.nfato.dropdownPlaceholder')}</option>
      {#each gcOptions as g (g.id)}<option value={g.id}>{g.id}{g.type ? ` · ${g.type}` : ''}</option>{/each}
    </select>
  </label>

  <!-- rb_capacitySharingDeliveryOrFeedin: three options, default 2 (= Beide), indices unchanged from the source. -->
  {#if direction}
    <!-- A2 (Auke, 26 Jul): the last real <input type="radio"> in the app. Same three options, same indices,
         same handler — drawn as the connected square choice-list every other pick-one now uses. -->
    <fieldset class="cs__radio" data-testid="ehub-direction" data-value={num(DIRECTION, 2)}>
      <legend>{t('ehub.nfato.direction')}</legend>
      <SegmentedControl
        as="radio"
        layout="wrap"
        size="sm"
        ariaLabel={t('ehub.nfato.direction')}
        value={num(DIRECTION, 2)}
        onselect={(v) => (ehubState.values[DIRECTION] = v)}
        options={(direction.options ?? []).map((_opt, i) => ({
          value: i, label: t(DIRECTION_KEYS[i] ?? 'ehub.nfato.direction'),
        }))} />
    </fieldset>
  {/if}

  <!-- cb_capacitySharingWeekendDistinction: toggles the Weekend column (the source's 12-line show/hide block). -->
  {#if weekendCb}
    <label class="cs__check" data-testid="ehub-weekend-distinction">
      <input type="checkbox" checked={weekendOn}
             onchange={(e) => (ehubState.values[WEEKEND_DISTINCTION] = (e.currentTarget as HTMLInputElement).checked)} />
      {t('ehub.nfato.weekendDistinction')}
    </label>
  {/if}

  <div class="cs__cols" data-weekend={weekendOn}>
    <div class="cs__col" data-testid="ehub-col-week">
      <p class="cs__colhead">{t('ehub.nfato.columnWeek')}</p>
      {#each weekCols as c (c.id)}
        <label class="cs__slider" data-control-id={c.id}>
          <span>{labelOf(c)} <b>{num(c.id, Number(c.default))}</b> <small>{c.unit}</small></span>
          <input type="range" min={c.min} max={c.max} step={c.step} value={num(c.id, Number(c.default))}
                 oninput={(e) => (ehubState.values[c.id] = Number((e.currentTarget as HTMLInputElement).value))} />
        </label>
      {/each}
    </div>
    {#if weekendOn}
      <div class="cs__col" data-testid="ehub-col-weekend">
        <p class="cs__colhead">{t('ehub.nfato.columnWeekend')}</p>
        {#each weekendCols as c (c.id)}
          <label class="cs__slider" data-control-id={c.id}>
            <span>{labelOf(c)} <b>{num(c.id, Number(c.default))}</b> <small>{c.unit}</small></span>
            <input type="range" min={c.min} max={c.max} step={c.step} value={num(c.id, Number(c.default))}
                   oninput={(e) => (ehubState.values[c.id] = Number((e.currentTarget as HTMLInputElement).value))} />
          </label>
        {/each}
      </div>
    {/if}
  </div>

  <p class="cs__hint" data-testid="ehub-window">
    {tf('ehub.nfato.window', {
      start: num('sl_capacitySharingWeekStartTime', 8),
      end: num('sl_capacitySharingWeekEndTime', 20),
      cap: num('sl_capacitySharingWeekCapacity', 100),
    })}
  </p>
  {#if nightWrap}<p class="cs__hint" data-testid="ehub-nightwrap">{t('ehub.nfato.nightWrap')}</p>{/if}

  <div class="cs__row">
    <button type="button" class="cs__btn cs__btn--on" data-testid="ehub-confirm"
            disabled={ehubState.busy} onclick={() => onconfirm?.()}>{t('ehub.nfato.confirm')}</button>
    <button type="button" class="cs__btn" data-testid="ehub-cancel"
            onclick={() => oncancel?.()}>{t('ehub.nfato.cancel')}</button>
  </div>
</div>

<style>
  /* E4 restyle — same three moves as the other two floating panels, nothing else changed: the one
     hardcoded white on the accent fill became --lux-on-accent, 11 raw font sizes of 10-11 px went up to the
     12 px floor (lux-tokens.css:42), and the head adopts the shared panel-header pattern. The two component
     focus rules are gone (one of them had a 1 px offset instead of 2 px): lux-tokens.css:229 is the single
     focus contract. Panel opacity moved 97 % -> 95 %, so all three floating panels now sit on one value —
     the E0 audit counted four (90/92/95/97 %) across the five screens. The sliders here are the source's
     own ungrouped <input type=range>, not Slider.svelte, so the 360 px cap lives on .cs__slider input. */
  .cs {
    position: fixed;
    right: var(--lux-space-3);
    top: var(--lux-header-offset);
    z-index: 27;
    width: min(360px, 92vw);
    max-height: calc(100vh - var(--lux-header-offset) - var(--lux-space-5));
    overflow-y: auto;
    display: flex;
    flex-direction: column;
    gap: var(--lux-space-1_5);
    padding: var(--lux-space-3);
    border: 1px solid var(--lux-accent-border);
    border-radius: var(--lux-radius-md);
    background: color-mix(in srgb, var(--lux-surface) 95%, transparent);
    backdrop-filter: blur(8px);
  }
  /* Clear of the docked right panel. Was two hardcoded numbers (464 / 584 px at 1024 / 1600 px); the zone
     skeleton of 26 Jul named the first one --lux-dock-right-clear (= gap + rail 440 + gap = 464) and MOVED
     the wide step: the results rail is --lux-rail-right-w-wide (600 px) from 1700 px up, not 560 px from
     1600 px. The old 584 px was therefore wrong in both directions — 120 px of air between 1600 and 1700 px,
     and a 16 px OVERLAP of the results rail above 1700 px. Both numbers now come from the tokens, so the
     next rail-width change moves this panel with it. MapView and App.svelte already sit on 1700 px. */
  @media (min-width: 1024px) { .cs { right: var(--lux-dock-right-clear); } }
  @media (min-width: 1700px) { .cs { right: calc(var(--lux-rail-right-w-wide) + 2 * var(--lux-zone-gap)); } }

  .cs__head {
    display: flex; align-items: center; justify-content: space-between; gap: var(--lux-space-3);
    padding-bottom: var(--lux-space-2); border-bottom: 1px solid var(--lux-border);
  }
  .cs__title {
    flex: 1; min-width: 0;
    font: 600 var(--lux-text-base)/1.2 var(--lux-font-heading);
    letter-spacing: 0.01em; color: var(--lux-text);
  }
  .cs__status { font-size: var(--lux-text-xs); font-weight: 700; color: var(--lux-accent-strong); min-height: 1em; }
  .cs__hint { font-size: var(--lux-text-xs); line-height: 1.35; color: var(--lux-text-faint); }

  .cs__field { display: flex; flex-direction: column; gap: var(--lux-space-1); font-size: var(--lux-text-xs); color: var(--lux-text-faint); }
  .cs__field select {
    width: 100%; padding: var(--lux-space-1) var(--lux-space-1_5);
    border: 1px solid var(--lux-border); border-radius: var(--lux-radius-sm);
    background: var(--lux-surface-2); color: var(--lux-text); font-size: var(--lux-text-xs);
  }

  .cs__radio {
    display: flex; flex-wrap: wrap; gap: var(--lux-space-2); align-items: center;
    border: 0; margin: 0; padding: 0; font-size: var(--lux-text-xs); color: var(--lux-text);
  }
  /* Same section-label recipe as .cs__colhead / .fp__sub / .eh__sub — one sub-heading style app-wide. */
  .cs__radio legend {
    font: 700 var(--lux-text-xs)/1.2 var(--lux-font-heading);
    letter-spacing: 0.06em; color: var(--lux-text-muted);
  }
  .cs__check { display: flex; align-items: center; gap: var(--lux-space-1_5); font-size: var(--lux-text-xs); color: var(--lux-text); cursor: pointer; }

  .cs__cols { display: grid; grid-template-columns: 1fr; gap: var(--lux-space-2); }
  .cs__cols[data-weekend='true'] { grid-template-columns: 1fr 1fr; }
  .cs__col { display: flex; flex-direction: column; gap: var(--lux-space-1_5); min-width: 0; }
  .cs__colhead {
    font: 700 var(--lux-text-xs)/1.2 var(--lux-font-heading);
    letter-spacing: 0.06em; color: var(--lux-text-muted);
  }
  .cs__slider { display: flex; flex-direction: column; gap: var(--lux-space-1); font-size: var(--lux-text-xs); color: var(--lux-text-muted); }
  .cs__slider b { font-variant-numeric: tabular-nums; color: var(--lux-text); }
  .cs__slider small { color: var(--lux-text-faint); }
  /* 360 px = the remake's slider width, 30 px its native-control height (measured in the remake clone's
     Levels XML). In the one-column layout the cap bites; with the weekend column on, the grid is narrower
     and the sliders simply stay 100 %. */
  .cs__slider input { width: 100%; max-width: 360px; height: 30px; accent-color: var(--lux-accent-fill); }

  .cs__row { display: flex; gap: var(--lux-space-1); margin-top: var(--lux-space-1); }
  .cs__btn {
    flex: 1; padding: var(--lux-space-1_5) var(--lux-space-2);
    border: 1px solid var(--lux-border); border-radius: var(--lux-radius-sm);
    background: var(--lux-surface-2); color: var(--lux-text-muted);
    font-size: var(--lux-text-xs); font-weight: 600; cursor: pointer;
  }
  .cs__btn:hover:not(:disabled) { border-color: var(--lux-accent-border); color: var(--lux-accent-strong); }
  .cs__btn:disabled { opacity: 0.45; cursor: not-allowed; }
  /* On-state: fill + border + weight 600->800, three cues, so it reads without colour (DESIGN.md §0.3). */
  .cs__btn--on { background: var(--lux-accent-fill); border-color: var(--lux-accent-fill); color: var(--lux-on-accent); font-weight: 800; }
</style>
