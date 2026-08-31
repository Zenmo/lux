<script lang="ts">
  // The company portal's result-panel header: a teal Energie/Financieel/Duurzaamheid band with a sub-pill
  // row underneath. Its own component because the portal renders it TWICE side by side (the compare view).
  // Not a copy of the results registry: the three mode buttons read from the shared `lib/results.ts`
  // MODES registry and every visible word is a label key — only the sub-pill list per mode is portal-
  // specific, since it differs from the area screen's six chart slots.
  //
  // Colour is never the only carrier of the selected state (colourblind rule): the open tab also merges
  // its fill with the row beneath it, lifts off the band, and its weight goes from 600 to 800 — remove
  // all colour and the selection still reads.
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
        <!-- Solid lightning bolt (same path as the left rail's electricity button), euro in a thin ring,
             solid leaf with a knocked-out midrib and short stem. Same marks as ResultsPanel's band, one
             size smaller; ink is currentColor so it adapts to both the teal band and the active tab. -->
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

  <!-- The sub-pill row uses the app's standard choice-list shape. The band above it keeps its original
       Energie/Financieel/Duurzaamheid look and is deliberately not restyled to match. -->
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
  /* Band and pill-row colours come from --lux-tabbar-* / --lux-tabrow-bg (lux-tokens.css), matching the
     original app's palette. These tokens are currently the same in both themes. */
  .rt {
    /* Top-right corner stays square; the others follow --lux-radius-md (10px), written out because a
       4-value token can't nest inside this shorthand. Only the two top corners are free to shape — the
       band's bottom edge butts the panel below, so the bottom-right stays square as it always was. */
    border-radius: 10px 0 0 0;
    overflow: hidden;
    flex: none;
  }

  /* Inactive tabs stay teal with white ink; the active tab drops the white card and takes --lux-tabrow-bg
     (the pill row's own fill), so it merges into one surface with the row below.
     WCAG contrast (light | dark): inactive #ffffff on #008080 = 4.77:1 both themes (AA);
     active #1d1d1b on #efefef = 14.68:1 light, #f4f3f0 on #0b3436 = 12.14:1 dark.
     Non-colour cues: the merge with the row below, the upward lift, and font-weight 800 vs 600. */
  .rt__bar { display: flex; background: var(--lux-tabbar-bg); padding: 3px 3px 0; gap: 2px; }
  .rt__tab {
    flex: 1 1 0;
    min-width: 0;
    /* --lux-radius-sm (6px), written out because it can't nest in this shorthand. The band's 3px
       padding keeps the last tab's square corner inside the band's own square corner. */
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
    /* Lifts up only — a ring or bottom edge would draw a line across the join this tab merges into. */
    box-shadow: 0 -2px 4px rgb(0 0 0 / 0.22);
  }
  .rt__tab:disabled { cursor: not-allowed; }

  .rt__pills {
    display: flex;
    flex-wrap: wrap;
    gap: var(--lux-space-1_5);
    padding: var(--lux-space-1_5) var(--lux-space-2);
    background: var(--lux-tabrow-bg);
    /* No border here: the active tab carries this row's fill and must run straight into it. */
  }

  /* Compare header: greyed out and inert (the panel body's own words say so — never grey alone).
     Ink must move with the band: white on --lux-border-strong is unreadable (1.86:1); --lux-text
     gives 9.07:1 light, 6.76:1 dark. The active tab keeps its own colour via a more specific selector. */
  .rt--off .rt__bar { background: var(--lux-border-strong); }
  .rt--off .rt__pills { background: var(--lux-surface-2); }
  .rt--off .rt__tab { opacity: 0.75; color: var(--lux-text); }
</style>
