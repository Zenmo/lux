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
  // things at once: it takes the fill of the row beneath it and MERGES with it into one surface (A-40,
  // 27 Jul), it lifts off the band, and the weight goes 600 -> 800. Remove all colour and the selection
  // still reads — the open tab is the one with no edge between it and the row below.
  import { rovingTabs } from '../../tablist.js'
  import SegmentedControl from '../common/SegmentedControl.svelte'
  import { t, type LabelKey } from '../../i18n/labels'
  import { MODES, type ResultsMode } from '../../results'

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
        <!-- A-40 (Auke, 27 Jul): the ORIGINAL's three marks — solid lightning bolt (the same path the left
             rail's Elektriciteit button draws, as the original uses one bolt in both places), euro in a
             thin ring, solid leaf with a knocked-out midrib and a short stem. Identical to ResultsPanel's
             band, one size smaller; ink is currentColor, so white on the teal band and --lux-text on the
             active tab's grey. -->
        {#if m.icon === 'energy'}
          <svg viewBox="0 0 24 24" width="14" height="14" fill="currentColor" aria-hidden="true"><path d="M13.4 2 4.8 13.1h5.4L9.3 22l8.9-11.4h-5.5L13.4 2Z"/></svg>
        {:else if m.icon === 'euro'}
          <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-linecap="round" aria-hidden="true"><circle cx="12" cy="12" r="9.2" stroke-width="1.3"/><path d="M16 8.4a4.6 4.6 0 1 0 0 7.2" stroke-width="1.7"/><path d="M6.9 11.1h6.4M6.9 13.4h6.4" stroke-width="1.4"/></svg>
        {:else}
          <svg viewBox="0 0 24 24" width="14" height="14" aria-hidden="true"><path fill="currentColor" fill-rule="evenodd" d="M3.6 3.6c7.6.4 13.4 6.2 13.8 13.8C9.8 17 4 11.2 3.6 3.6Zm2 2q4 6.3 10.3 10.3Q11.9 9.6 5.6 5.6Z"/><path d="M16.6 16.6 20.3 20.3" fill="none" stroke="currentColor" stroke-width="1.4" stroke-linecap="round"/></svg>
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

  /* A-40, Auke's LIVE correction of 27 Jul — the portal's two tab sets get exactly what the main screen
     gets, because he said "everywhere the band appears". The BAND stays teal and the INACTIVE tabs stay
     teal with white ink; only the ACTIVE tab drops the white card and takes --lux-tabrow-bg, the fill of
     the pill row right under it, so the open tab and that row read as one surface.
     MEASURED (WCAG 2.x, exact token hexes; light | dark):
       inactive --lux-tabbar-fg on --lux-tabbar-bg   #ffffff on #008080 =  4.77:1 | 4.77:1  (AA)
       active   --lux-text on --lux-tabrow-bg        #1d1d1b on #efefef = 14.68:1 | #f4f3f0 on #0b3436 = 12.14:1
       active card against the band (luminance)                          4.15:1 | 2.82:1
     Non-colour cues, unchanged in kind: the merge with the row below, the upward lift, weight 800/600. */
  .rt__bar { display: flex; background: var(--lux-tabbar-bg); padding: 3px 3px 0; gap: 2px; }
  .rt__tab {
    flex: 1 1 0;
    min-width: 0;
    /* House corner shape (A-35), written out — a 4-value token cannot nest in a shorthand. 6px =
       --lux-radius-sm. Same treatment the main screen's tabs already had; the band's 3px padding keeps
       the last tab's square top-right corner inside the band. */
    border-radius: 6px 0 0 0;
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
  .rt__tab:hover:not([aria-selected='true']):not(:disabled) { background: rgb(255 255 255 / 0.18); }
  .rt__tab[aria-selected='true'] {
    background: var(--lux-tabrow-bg);
    color: var(--lux-text);
    font-weight: 800;
    /* Lift UP only — a ring or a bottom edge would draw a line across the join with the row below,
       which is the very thing the active tab is supposed to merge into. */
    box-shadow: 0 -2px 4px rgb(0 0 0 / 0.22);
  }
  .rt__tab:disabled { cursor: not-allowed; }

  .rt__pills {
    display: flex;
    flex-wrap: wrap;
    gap: var(--lux-space-1_5);
    padding: var(--lux-space-1_5) var(--lux-space-2);
    background: var(--lux-tabrow-bg);
    /* A-40 correction: NO rule here. The active tab carries this row's fill and must run straight into
       it; a hairline would cut the two apart again. */
  }

  /* The compare header: greyed out AND inert. The words in the panel body say what it is — never grey alone.
     The INK has to move with the band: white on --lux-border-strong measures 1.86:1 in the light theme
     (#ffffff on #a5c4c3) — unreadable. --lux-text instead: 9.07:1 light (#1d1d1b on #a5c4c3), 6.76:1 dark
     (#f4f3f0 on #55554f). The active tab keeps its own colour — its selector is more specific. */
  .rt--off .rt__bar { background: var(--lux-border-strong); }
  .rt--off .rt__pills { background: var(--lux-surface-2); }
  .rt--off .rt__tab { opacity: 0.75; color: var(--lux-text); }
</style>
