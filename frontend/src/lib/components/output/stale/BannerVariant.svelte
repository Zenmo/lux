<script lang="ts">
  // ONTWERP 3 — BALK. Het luidste van de vijf: een amber strook tussen de rekenbalk en de grafiek, die met
  // zoveel woorden zegt wat er aan de hand is en er zijn eigen "Jaar doorrekenen"-knop naast zet.
  //
  // WAAROM EEN TWEEDE KNOP NAAST DIE VAN DE REKENBALK: de balk is de plek waar de gebruiker het PROBLEEM
  // leest, en dan moet de oplossing daar ook staan. Beide knoppen roepen dezelfde `runCalculation` aan — dit
  // is geen tweede weg de motor in, alleen een tweede aangrijpingspunt op dezelfde.
  //
  // DIT IS DE PRIJS VAN DIT ONTWERP, en de enige van de vijf die er een heeft: sinds #160 is de rekenknop een
  // eigen module bovenaan het scherm, en dit face zet er een tweede naast. Wie dit kiest, kiest daar dus voor —
  // vandaar dat `onrun` optioneel is in het contract en de andere vier hem laten liggen.
  //
  // DE BALK STAAT IN DE STROOM, niet erover: hij duwt de grafiek omlaag in plaats van er een stuk van af te
  // dekken. Dat kost ruimte — de prijs van deze variant — maar er valt niets achter weg.
  import { t, tf } from '../../../i18n/labels'
  import type { StaleChromeViewProps } from './types'

  let { count = 0, onrun = undefined }: StaleChromeViewProps = $props()
</script>

<div class="bnv-band">
  <span class="bnv-band__mark" aria-hidden="true">
    <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="1.7"
         stroke-linecap="round" stroke-linejoin="round" focusable="false">
      <path d="M12 3.6 22 20.4H2L12 3.6Z" />
      <path d="M12 9.6v4.6" />
      <circle cx="12" cy="17.2" r="1.05" fill="currentColor" stroke="none" />
    </svg>
  </span>
  <span class="bnv-band__text">
    <strong class="bnv-band__what">{t('stale.title')}</strong>
    <span class="bnv-band__why">{count > 0 ? tf('stale.whyCount', { n: count }) : t('stale.why')}</span>
  </span>
  {#if onrun}
    <button type="button" class="bnv-band__go" onclick={() => onrun?.()}>{t('rc.calc.run')}</button>
  {/if}
</div>

<style>
  /* Dezelfde bouw als `.rc-band` in ResultsPanel — rand zonder bovenlijn, zodat de strook aan de rekenbalk
     erboven vast zit in plaats van als los blokje te zweven. Alleen de kleuren zijn die van een waarschuwing. */
  .bnv-band {
    display: flex;
    align-items: center;
    gap: var(--lux-space-3);
    min-height: 36px;
    padding: var(--lux-space-2) var(--lux-space-3);
    background: var(--lux-warning-bg);
    border: 1px solid var(--lux-warning-fg);
    border-top: 0;
    color: var(--lux-text);
  }
  .bnv-band__mark { flex: none; display: inline-flex; color: var(--lux-warning-fg); }
  .bnv-band__text { display: flex; flex-direction: column; gap: 1px; min-width: 0; flex: 1 1 auto; }
  .bnv-band__what {
    font: 800 var(--lux-text-sm)/1.2 var(--lux-font-heading);
    color: var(--lux-warning-fg);
    letter-spacing: 0.02em;
  }
  .bnv-band__why { font-size: var(--lux-text-xs); line-height: 1.35; color: var(--lux-text-muted); }
  .bnv-band__go {
    flex: none;
    padding: var(--lux-space-1) var(--lux-space-3);
    min-height: 28px;
    border: 1px solid var(--lux-warning-fg);
    border-radius: var(--lux-radius-sm);
    background: transparent;
    color: var(--lux-warning-fg);
    font: 700 var(--lux-text-xs)/1 var(--lux-font-heading);
    letter-spacing: 0.02em;
    white-space: nowrap;
    cursor: pointer;
  }
  .bnv-band__go:hover { background: var(--lux-warning-fg); color: var(--lux-surface); }
  .bnv-band__go:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 2px; }

  /* De grafiekkaart houdt dezelfde amber lijn, anders zou de strook op een kaart van een andere kleur staan. */
  :global(.stale-host[data-stale-face='banner'][data-stale='yes'] .rc-result) {
    border-color: var(--lux-warning-fg);
  }
</style>
