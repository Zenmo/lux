<script>
  /**
   * The empty-but-in-the-right-place placeholder — Auke's option B (26 Jul, card A-32).
   *
   * The original AnyLogic app has screens this app does not have yet (the netbelasting heatmap, the
   * CAPEX/OPEX asset dialog, the weather read-outs of the top strip, the portal's side-by-side compare —
   * the full list is the gap list in the vault note "Reference - AnyLogic screen atlas"). Rather than
   * skipping them, they get an EMPTY tab or panel at exactly the point in the click chain where the
   * original puts them, carrying this sentence. That way the rebuilt structure is complete and the
   * demo can show what is real and what is not, without pretending.
   *
   * The sentence comes from the shared label table (`notBuilt.prefix`), so it follows the language switch
   * like every other visible string. `tf` MUST be imported for that: this component renders inside the
   * company screen and the results screen, and a missing binding here does not fail locally — it throws
   * mid-render and Svelte abandons the whole update, leaving the calling panel frozen on its placeholders.
   *
   * Colour carries nothing here (standing rule — Auke is colourblind): the cue is the dashed outline
   * plus the words themselves.
   */
  import { tf } from '../i18n/labels'

  let {
    /** What belongs here, in Auke's words — completes "… hier komt {name}". */
    name,
    /** true = a full panel body (a tab that is empty); false = an inline cell in a row. */
    block = false,
    /** Optional second line: what the original shows there, so the gap reads without the atlas. */
    note = '',
  } = $props()
</script>

<div class="nb" class:nb--block={block} data-testid="not-built-yet" data-not-built={name}>
  {#if block}
    <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="1.8"
         stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" class="nb__mark">
      <rect x="3" y="7" width="18" height="13" rx="2" />
      <path d="M3 12h18" />
      <path d="M8 7V4h8v3" />
    </svg>
  {/if}
  <div>
    <p class="nb__text">{tf('notBuilt.prefix', { name })}</p>
    {#if note}<p class="nb__note">{note}</p>{/if}
  </div>
</div>

<style>
  .nb {
    /* flex: none so the inline form keeps its sentence on one line inside a row (the top strip);
       the block form below takes the width it is given. */
    flex: none;
    display: flex;
    align-items: center;
    justify-content: center;
    gap: var(--lux-space-2);
    padding: var(--lux-space-1_5) var(--lux-space-2);
    border: 1px dashed var(--lux-border-strong);
    border-radius: var(--lux-radius-sm);
    background: transparent;
  }
  .nb--block {
    flex: 1 1 auto;
    min-height: 140px;
    padding: var(--lux-space-5) var(--lux-space-4);
    border-radius: var(--lux-radius-md);
  }
  .nb__text {
    font-family: var(--lux-font-body);
    font-size: var(--lux-text-xs);
    line-height: 1.25;
    color: var(--lux-text-faint);
    text-align: center;
    text-wrap: balance;
  }
  .nb--block .nb__text { font-size: var(--lux-text-sm); }
  .nb__mark { flex: none; margin-top: 1px; color: var(--lux-text-faint); }
  .nb__note {
    margin-top: var(--lux-space-1);
    font-family: var(--lux-font-body);
    font-size: var(--lux-text-xs);
    line-height: 1.3;
    color: var(--lux-text-faint);
    text-align: center;
    text-wrap: balance;
  }
</style>
