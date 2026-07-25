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
  import { t, tf } from '../i18n/labels'
  import { DIRECTION, WEEKEND_DISTINCTION, ehubState } from '../ehub.svelte'
  import type { CapacitySharingControl, EHubControlDef } from '../ehub.svelte'
  import { EHUB_CONTROLS } from '../ehub.svelte'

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
    <fieldset class="cs__radio" data-testid="ehub-direction" data-value={num(DIRECTION, 2)}>
      <legend>{t('ehub.nfato.direction')}</legend>
      {#each direction.options ?? [] as opt, i (opt)}
        <label>
          <input type="radio" value={i} checked={num(DIRECTION, 2) === i}
                 onchange={() => (ehubState.values[DIRECTION] = i)} />
          {t(DIRECTION_KEYS[i] ?? 'ehub.nfato.direction')}
        </label>
      {/each}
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
  .cs {
    position: fixed;
    right: 12px;
    top: 76px;
    z-index: 27;
    width: min(360px, 92vw);
    max-height: calc(100vh - 100px);
    overflow-y: auto;
    display: flex;
    flex-direction: column;
    gap: 6px;
    padding: var(--lux-space-3);
    border: 1px solid var(--lux-accent-border);
    border-radius: var(--lux-radius-md);
    background: color-mix(in srgb, var(--lux-surface) 97%, transparent);
    backdrop-filter: blur(8px);
  }
  /* Clear of the docked right panel (440 px + gutter). */
  @media (min-width: 1024px) { .cs { right: 464px; } }
  @media (min-width: 1600px) { .cs { right: 584px; } }

  .cs__head { display: flex; align-items: center; gap: var(--lux-space-2); }
  .cs__title {
    flex: 1; font-family: var(--lux-font-heading); font-size: 12px; font-weight: 800;
    letter-spacing: 0.05em; color: var(--lux-text);
  }
  .cs__status { font-size: 11px; font-weight: 700; color: var(--lux-accent-strong); min-height: 1em; }
  .cs__hint { font-size: 10px; line-height: 1.35; color: var(--lux-text-faint); }

  .cs__field { display: flex; flex-direction: column; gap: 2px; font-size: 10px; color: var(--lux-text-faint); }
  .cs__field select {
    width: 100%; padding: 4px 6px;
    border: 1px solid var(--lux-border); border-radius: var(--lux-radius-sm);
    background: var(--lux-surface-2); color: var(--lux-text); font-size: 11px;
  }
  .cs__field select:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 1px; }

  .cs__radio {
    display: flex; flex-wrap: wrap; gap: 8px; align-items: center;
    border: 0; margin: 0; padding: 0; font-size: 11px; color: var(--lux-text);
  }
  .cs__radio legend {
    font-family: var(--lux-font-heading); font-size: 10px; font-weight: 700;
    letter-spacing: 0.05em; color: var(--lux-text-faint);
  }
  .cs__radio label { display: inline-flex; align-items: center; gap: 3px; cursor: pointer; }
  .cs__check { display: flex; align-items: center; gap: 5px; font-size: 11px; color: var(--lux-text); cursor: pointer; }

  .cs__cols { display: grid; grid-template-columns: 1fr; gap: 8px; }
  .cs__cols[data-weekend='true'] { grid-template-columns: 1fr 1fr; }
  .cs__col { display: flex; flex-direction: column; gap: 5px; min-width: 0; }
  .cs__colhead {
    font-family: var(--lux-font-heading); font-size: 10px; font-weight: 700;
    letter-spacing: 0.05em; color: var(--lux-text-faint);
  }
  .cs__slider { display: flex; flex-direction: column; gap: 2px; font-size: 10px; color: var(--lux-text-muted); }
  .cs__slider b { font-variant-numeric: tabular-nums; color: var(--lux-text); }
  .cs__slider small { color: var(--lux-text-faint); }
  .cs__slider input { width: 100%; accent-color: var(--lux-accent-fill); }

  .cs__row { display: flex; gap: 4px; margin-top: 4px; }
  .cs__btn {
    flex: 1; padding: 6px 8px;
    border: 1px solid var(--lux-border); border-radius: var(--lux-radius-sm);
    background: var(--lux-surface-2); color: var(--lux-text-muted);
    font-size: 11px; font-weight: 600; cursor: pointer;
  }
  .cs__btn:hover:not(:disabled) { border-color: var(--lux-accent-border); color: var(--lux-accent-strong); }
  .cs__btn:disabled { opacity: 0.45; cursor: not-allowed; }
  .cs__btn:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 2px; }
  .cs__btn--on { background: var(--lux-accent-fill); border-color: var(--lux-accent-fill); color: #fff; font-weight: 800; }
</style>
