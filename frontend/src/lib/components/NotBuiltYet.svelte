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
   * The Dutch sentence is hardcoded ON PURPOSE: the locale tables are owned by the open translation
   * PRs (#42 / #50 / #53) tonight and are off limits, so this goes into the i18n batch afterwards.
   *
   * Colour carries nothing here (standing rule — Auke is colourblind): the cue is the dashed outline
   * plus the words themselves.
   */
  let {
    /** What belongs here, in Auke's words — completes "… hier komt {name}". */
    name,
    /** true = a full panel body (a tab that is empty); false = an inline cell in a row. */
    block = false,
  } = $props()
</script>

<div class="nb" class:nb--block={block} data-testid="not-built-yet" data-not-built={name}>
  <span class="nb__text">Nog niet gebouwd — hier komt {name}</span>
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
</style>
