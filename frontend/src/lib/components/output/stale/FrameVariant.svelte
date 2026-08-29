<script lang="ts">
  // ONTWERP 5 — KADER. Een streepjeskader om het resultaat met een vlaggetje linksboven. Van de vijf leunt dit
  // het minst op kleur: een ONDERBROKEN lijn is ook in grijstinten, op een beamer en voor een kleurenblinde
  // gebruiker meteen iets anders dan de doorgetrokken lijn van een vers beeld (WCAG 1.4.1) — dezelfde redenering
  // waarmee de kaartlagenstrook zijn uitgezette knoppen een `border-style: dashed` geeft.
  //
  // HET KADER LIGT BINNEN DE KAART, en wel met `outline` + een NEGATIEVE `outline-offset`. Twee redenen, allebei
  // dwingend: een `border` verbreden zou de doos groter maken en de grafiek laten verspringen op het moment dat
  // het beeld veroudert, en een outline die naar BUITEN steekt wordt afgeknipt door de rail — `.panel-dock` heeft
  // `overflow-y: auto`, en dat maakt van de horizontale as volgens de spec ook `auto`.
  import { t, tf } from '../../../i18n/labels'
  import type { StaleChromeProps } from '../../../staleVariants.svelte'

  let { count = 0 }: StaleChromeProps = $props()
</script>

<span class="fv-flag" title={count > 0 ? tf('stale.whyCount', { n: count }) : t('stale.why')}>
  <span class="fv-flag__pin" aria-hidden="true"></span>
  {t('stale.title')}
</span>

<style>
  .fv-flag {
    position: absolute;
    top: -10px;
    left: 14px;
    z-index: 3;
    display: inline-flex;
    align-items: center;
    gap: var(--lux-space-1_5);
    padding: 2px var(--lux-space-2);
    border: 1px solid var(--lux-warning-fg);
    border-radius: var(--lux-radius-sm);
    background: var(--lux-surface);
    color: var(--lux-warning-fg);
    font: 700 var(--lux-text-xs)/1.4 var(--lux-font-heading);
    letter-spacing: 0.02em;
    white-space: nowrap;
    pointer-events: none;
  }
  /* Vier streepjes: hetzelfde ritme als het kader, zodat het vlaggetje er een stukje van lijkt. */
  .fv-flag__pin {
    width: 14px;
    height: 0;
    border-top: 2px dashed currentColor;
  }

  /* Het kader: 3 px NAAR BINNEN, zodat het niets breder maakt en niets buiten de rail steekt. De rand van de
     kaart zelf kleurt mee, anders staan er twee lijnen van verschillende families om hetzelfde ding. */
  :global(.stale-host[data-stale-variant='frame'][data-stale='yes'] .rc-result) {
    outline: 2px dashed var(--lux-warning-fg);
    outline-offset: -5px;
    border-color: var(--lux-warning-fg);
  }
</style>
