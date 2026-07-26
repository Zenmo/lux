<script lang="ts">
  // Z4 — the bedrijvenportaal's result-panel header: the original's teal Energie / Financieel / Duurzaamheid
  // band with the light sub-pill row under it. Measured off `C:\dev\lux2\screenshots-anylogic\
  // chrome_Elv7YV692v.png` (both result panels) and `...\chrome_uKhijmnJBX.png` (Financieel open).
  //
  // WHY THIS FILE EXISTS. The portal shows this header TWICE, side by side (the compare view), so it has to be
  // one component. It is deliberately NOT a copy of the results registry: the three mode buttons come from
  // `lib/results.ts` MODES — the same shared registry the area results panel reads — and every visible word is
  // a label key. Only the sub-pill list per mode is passed in, because the portal's list is the original's
  // portal list, not the area screen's six chart slots.
  //
  // IF Z2 LANDS A SHARED TAB-BAR COMPONENT, this file should be deleted and replaced by it: nothing here is
  // portal-specific except the fact that it is rendered twice. See the Z4 integration note.
  //
  // COLOUR IS NEVER THE ONLY CARRIER (standing rule — Auke is colourblind). The selected tab changes THREE
  // things at once: the fill inverts (teal band -> white card), the weight goes 600 -> 800, and the card is a
  // different shape from the band it is cut out of. The pills add a border on top of that. Remove all colour
  // and the selection still reads.
  import { rovingTabs } from '../tablist.js'
  import SegmentedControl from './SegmentedControl.svelte'
  import { t, type LabelKey } from '../i18n/labels'
  import { MODES, type ResultsMode } from '../results'

  let { mode, sub, subs, disabled = false, prefix, panelId, onmode, onsub }: {
    /** which of the three modes is open */
    mode: ResultsMode
    /** which sub-pill is open */
    sub: string
    /** the sub-pills of the OPEN mode, in the original's own order */
    subs: readonly { id: string; labelKey: LabelKey }[]
    /** the compare panel is rendered greyed and inert until it is built */
    disabled?: boolean
    /** unique id stem, so the two headers on screen do not share element ids */
    prefix: string
    /** id of the tabpanel these tabs control */
    panelId: string
    onmode: (m: ResultsMode) => void
    onsub: (s: string) => void
  } = $props()
</script>

<div class="rt" class:rt--off={disabled} data-testid="company-result-tabs" data-prefix={prefix}>
  <div class="rt__bar" role="tablist" aria-label={t('company.tabs.modeAria')} use:rovingTabs>
    {#each MODES as m (m.id)}
      <button type="button" role="tab" class="rt__tab"
              id={`${prefix}-mode-${m.id}`} aria-controls={panelId}
              aria-selected={mode === m.id} {disabled}
              data-testid="company-mode-tab" data-mode={m.id}
              onclick={() => onmode(m.id)}>
        {#if m.icon === 'energy'}
          <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round" aria-hidden="true"><path d="M13 2 3 14h7l-1 8 10-12h-7z"/></svg>
        {:else if m.icon === 'euro'}
          <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M18 5a7 7 0 1 0 0 14"/><path d="M4 10h9M4 14h9"/></svg>
        {:else}
          <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M11 20A7 7 0 0 1 20 4c0 9-6 12-9 12"/><path d="M5 21c0-6 3-9 7-11"/></svg>
        {/if}
        <span>{t(m.labelKey)}</span>
      </button>
    {/each}
  </div>

  <!-- A2 (Auke, 26 Jul): the sub-pill row is the app's one choice-list shape now. The BAND above it is
       deliberately untouched — that is the original's Energie/Financieel/Duurzaamheid tab band, which
       Auke kept out of this sweep. -->
  <div class="rt__pills">
    <SegmentedControl
      layout="wrap"
      size="sm"
      ariaLabel={t('company.tabs.subAria')}
      controls={panelId}
      idPrefix={`${prefix}-sub-`}
      {disabled}
      value={sub}
      onselect={(v) => onsub(v)}
      options={subs.map((s) => ({ value: s.id, label: t(s.labelKey), testid: 'company-sub-pill' }))} />
  </div>
</div>

<style>
  /* The band and the pill row are the MEASURED colours of the original (lux-tokens.css, "the original app's
     own palette": --lux-tabbar-* / --lux-tabrow-bg, sampled from chrome_qj2sOwbncI.png). Those tokens do not
     flip with the theme yet — the plan runs the light theme first — so this header looks the same in dark
     mode until the dark pass gives them per-theme values. */
  .rt {
    /* House corner shape (A-35, top-right square). Numbers written out, NOT
       `var(--lux-radius-md) var(--lux-radius-md) 0 0` — the token is a 4-value shorthand and nesting
       it inside another shorthand is invalid CSS (see lux-tokens.css). 10px = --lux-radius-md.
       This band is an attachment: its bottom edge butts the panel below, so only the two top corners
       were ever rounded. The top-right one is the free corner and it goes square; the joined bottom
       edge stays square as it was, so the tab look is untouched. */
    border-radius: 10px 0 0 0;
    overflow: hidden;
    flex: none;
  }

  .rt__bar { display: flex; background: var(--lux-tabbar-bg); }
  .rt__tab {
    flex: 1 1 0;
    min-width: 0;
    display: inline-flex;
    align-items: center;
    justify-content: center;
    gap: var(--lux-space-1_5);
    padding: var(--lux-space-2) var(--lux-space-2);
    border: 0;
    background: transparent;
    color: var(--lux-tabbar-fg);
    font-family: var(--lux-font-heading);
    font-size: var(--lux-text-sm);
    font-weight: 600;
    line-height: 1.2;
    cursor: pointer;
  }
  .rt__tab span { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .rt__tab[aria-selected='true'] {
    background: var(--lux-tabbar-active-bg);
    color: var(--lux-tabbar-active-fg);
    font-weight: 800;
  }
  .rt__tab:disabled { cursor: not-allowed; }

  .rt__pills {
    display: flex;
    flex-wrap: wrap;
    gap: var(--lux-space-1_5);
    padding: var(--lux-space-1_5) var(--lux-space-2);
    background: var(--lux-tabrow-bg);
  }

  /* The compare header: greyed out AND inert. The words in the panel body say what it is — never grey alone. */
  .rt--off .rt__bar { background: var(--lux-border-strong); }
  .rt--off .rt__pills { background: var(--lux-surface-2); }
  .rt--off .rt__tab { opacity: 0.75; }
</style>
