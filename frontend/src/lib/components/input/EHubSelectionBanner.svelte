<script lang="ts">
  // Z5 — EHUB SELECTIE, the forced-click state, as the TOP CARD OF THE COLUMN OVER THE MAP.
  //
  // This is the one part of the e-hub flow that the original does NOT put in the left column. Measured on the
  // capture the atlas lists as row 12, screenshots-anylogic\chrome_O9iu5k57BT.png: the ENERGY HUB card stays
  // standing in the left rail (dimmed), and a teal band takes over the top of the map with "EHUB SELECTIE"
  // and the prompt on the left and START ENERGIEHUB big on the right with Annuleren under it. The rest of the
  // e-hub content lives in EHubCard.svelte, in ControlPanel's context-card slot.
  //
  // WHERE IT SITS SINCE #155: at the very top of the working canvas, directly under the menu bar, with the
  // FILTER PANEL docked immediately beneath it — "deze box kan helemaal naar de bovenkant van de webpagina,
  // onder de menubalk (…) dit filterkader moet er direct onder". Both live in App.svelte's
  // `.left-overlay-stack`, which is what does the anchoring now; this component only draws its own card.
  //
  // Clicks on the map share FILTER's case (spec §7.1) — since #155 literally so: App registers ONE handler for
  // both modes, the filter builds the selection, and `ehubState.members` mirrors it while the phase is
  // SELECTING. That is why nothing else of the panel is shown here: the panel itself is right below.
  // The dimming of the left rail is App.svelte's filter blocker, which already fires on phase === 'SELECTING'.
  //
  // The refusal (atlas row 13, chrome_chQK4LaEcr.png) belongs HERE and not on the card, because the button
  // that refuses — START ENERGIEHUB — is on this band. Same pink dialog, same words, same dismiss.
  // WHAT IS DELIBERATELY NOT COPIED (ground rule 4): the original's refusal is a centred modal that dims the
  // whole screen. Here it is the same dialog but INLINE, next to the button that refused — no backdrop and no
  // click-blocker to build.
  import { t, tf } from '../../i18n/labels'
  import { ehubState } from '../../ehub.svelte'

  let { onfinalize, oncancelselection, ondismisserror }: {
    onfinalize?: () => void
    oncancelselection?: () => void
    ondismisserror?: () => void
  } = $props()
</script>

<aside class="ehb pointer-events-auto" data-testid="ehub-selection-banner"
       data-phase={ehubState.phase} data-members={ehubState.members.length}>
  <!-- txt_EHub: the source sets this title in the DISPLAY face (HolonBLOCK2 18) with im_configuration next to
       it, exactly like SCENARIO / TYPES / PROFIELEN on the other screens. Display family + uppercase + the
       0.06em tracking, because the face is caps-only. -->
  <div class="ehb__head">
    <span class="ehb__ico" aria-hidden="true">
      <!-- "pick the buildings on the map" — a pointer, not the filter funnel: the selection runs through the
           filter's click case, but this banner is not the filter panel. -->
      <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"
           stroke-linecap="round" stroke-linejoin="round"><path d="M5 3l6 17 2.2-6.8L20 11z"/></svg>
    </span>
    <h2 class="ehb__title">{t('ehub.title.selection')}</h2>
  </div>

  {#if ehubState.error}
    <div class="ehb__error" role="alert" data-testid="ehub-error" data-error-key={ehubState.error.key}>
      <p>{t(ehubState.error.key)}</p>
      {#if ehubState.error.detail}
        <p class="ehb__error-engine"><b>{t('ehub.error.engine')}</b>
          <span data-testid="ehub-error-engine">{ehubState.error.detail}</span></p>
      {/if}
      <div class="ehb__error-act">
        <button type="button" class="ehb__confirm" title={t('ehub.error.dismiss')}
                onclick={() => ondismisserror?.()}>Bevestig</button>
      </div>
    </div>
  {/if}

  <div class="ehb__body">
    <div class="ehb__say">
      <p class="ehb__prompt" data-testid="ehub-selection-prompt">{t('ehub.selection.prompt')}</p>
      <p class="ehb__hint" data-testid="ehub-selection-count">
        {tf('ehub.selection.count', { n: ehubState.members.length })}
      </p>
      {#if ehubState.members.length < 2}
        <p class="ehb__hint">{t('ehub.selection.needTwo')}</p>
      {/if}
    </div>
    <div class="ehb__act">
      <button type="button" class="ehb__btn ehb__btn--go" data-testid="ehub-finalize"
              disabled={ehubState.members.length < 2} onclick={() => onfinalize?.()}>
        {t('ehub.selection.finalize')}
      </button>
      <button type="button" class="ehb__btn" data-testid="ehub-cancel-selection"
              onclick={() => oncancelselection?.()}>{t('ehub.selection.cancel')}</button>
    </div>
  </div>
</aside>

<style>
  /* The original draws this as a solid teal band across the top of the map, title and prompt on the left, a
     WHITE "START ENERGIEHUB" button on the right with Annuleren under it. Here it is the same band with the
     same inversion, but it no longer positions ITSELF.
     Ink: --lux-on-accent on --lux-accent-fill is the pair lux-tokens.css measured at 4.86:1, and both tokens
     are the same hex in either theme, so this band reads identically in light and dark.

     ISSUE #155: "deze box kan helemaal naar de bovenkant van de webpagina, onder de menubalk", and the filter
     box has to sit DIRECTLY UNDERNEATH it. Two independently `fixed` panels can only be stacked by hand-tuned
     top offsets - which is exactly what the 44 px above was, a hardcoded clearance for the FILTERMODUS pill
     that this same issue deletes. So the positioning moved OUT of this component and out of FilterPanel, into
     the one `.left-overlay-stack` column App.svelte draws: it anchors at --lux-header-offset and lays its
     children out with a flex gap. This band is a plain block inside it. Nothing else here changed. */
  .ehb {
    display: flex;
    flex-direction: column;
    gap: var(--lux-space-1_5);
    padding: var(--lux-space-3);
    border: 1px solid var(--lux-accent-fill);
    border-radius: var(--lux-radius-md);
    background: color-mix(in srgb, var(--lux-accent-fill) 94%, transparent);
    backdrop-filter: blur(8px);
  }

  .ehb__head {
    display: flex; align-items: center; gap: var(--lux-space-2);
    padding-bottom: var(--lux-space-2);
    border-bottom: 1px solid color-mix(in srgb, var(--lux-on-accent) 35%, transparent);
  }
  .ehb__title {
    flex: 1; min-width: 0;
    font-family: var(--lux-font-display);
    font-size: var(--lux-text-lg);
    line-height: 1.2;
    text-transform: uppercase;
    letter-spacing: 0.06em;
    color: var(--lux-on-accent);
  }
  .ehb__ico { display: inline-flex; flex: none; align-items: center; color: var(--lux-on-accent); }

  /* The band's two halves: what to do on the left, the action on the right — the original's arrangement. */
  .ehb__body { display: flex; flex-wrap: wrap; align-items: flex-start; gap: var(--lux-space-3); }
  .ehb__say { flex: 1 1 220px; min-width: 0; display: flex; flex-direction: column; gap: var(--lux-space-1); }
  .ehb__act { flex: 0 0 auto; display: flex; flex-direction: column; gap: var(--lux-space-1); min-width: 170px; }

  .ehb__prompt { font-size: var(--lux-text-sm); font-weight: 700; color: var(--lux-on-accent); }
  .ehb__hint { font-size: var(--lux-text-xs); line-height: 1.35; color: var(--lux-on-accent); }

  /* Annuleren: the outline button of the original, white on the band. */
  .ehb__btn {
    padding: var(--lux-space-1_5) var(--lux-space-2);
    border: 1px solid color-mix(in srgb, var(--lux-on-accent) 60%, transparent);
    border-radius: var(--lux-radius-sm);
    background: transparent; color: var(--lux-on-accent);
    font-size: var(--lux-text-xs); font-weight: 600; cursor: pointer;
  }
  .ehb__btn:hover:not(:disabled) {
    background: color-mix(in srgb, var(--lux-on-accent) 16%, transparent);
    border-color: var(--lux-on-accent);
  }
  .ehb__btn:disabled { opacity: 0.45; cursor: not-allowed; }
  /* START ENERGIEHUB: white fill, teal ink — the inversion the original uses to make it the loudest thing on
     the screen, and the original's biggest button on that screen, so it gets the display face too.
     Must come after the .ehb__btn rules above (same specificity, source order wins). */
  .ehb__btn--go {
    padding: var(--lux-space-2) var(--lux-space-3);
    background: var(--lux-on-accent); border-color: var(--lux-on-accent); color: var(--lux-accent-fill);
    font-family: var(--lux-font-display); font-size: var(--lux-text-sm);
    text-transform: uppercase; letter-spacing: 0.06em;
  }
  .ehb__btn--go:hover:not(:disabled) {
    background: var(--lux-on-accent); border-color: var(--lux-on-accent); color: var(--lux-accent-fill-hover);
  }

  /* The refusal, in the original's own dialog colours (chrome_chQK4LaEcr.png). Both tokens are
     theme-independent, so this block is deliberately the same in light and dark. */
  .ehb__error {
    padding: var(--lux-space-2);
    border: 1px solid color-mix(in srgb, var(--lux-warning-dialog-fg) 25%, var(--lux-warning-dialog-bg));
    border-radius: var(--lux-radius-sm);
    background: var(--lux-warning-dialog-bg);
    font-size: var(--lux-text-xs); line-height: 1.35; color: var(--lux-warning-dialog-fg);
  }
  .ehb__error-engine {
    margin-top: var(--lux-space-1); font-size: var(--lux-text-xs);
    color: color-mix(in srgb, var(--lux-warning-dialog-fg) 78%, var(--lux-warning-dialog-bg));
  }
  .ehb__error-act { display: flex; justify-content: flex-end; margin-top: var(--lux-space-1_5); }
  .ehb__confirm {
    padding: var(--lux-space-1) var(--lux-space-3);
    border: 1px solid color-mix(in srgb, var(--lux-warning-dialog-fg) 45%, var(--lux-warning-dialog-bg));
    border-radius: var(--lux-radius-sm);
    background: transparent; color: var(--lux-warning-dialog-fg);
    font-size: var(--lux-text-xs); font-weight: 800; cursor: pointer;
  }
  .ehb__confirm:hover { background: color-mix(in srgb, var(--lux-warning-dialog-fg) 12%, var(--lux-warning-dialog-bg)); }
</style>
