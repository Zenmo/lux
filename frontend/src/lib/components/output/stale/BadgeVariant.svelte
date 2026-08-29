<script lang="ts">
  // ONTWERP 1 — LABEL. Het rustigste van de vijf: één amber label op de rand van de resultaatkaart, plus een
  // amber randlijn om diezelfde kaart. Verder verandert er niets aan de grafiek — geen demping, geen laag
  // eroverheen, geen extra rij die de kolom langer maakt.
  //
  // WAAROM OP DE RAND EN NIET IN DE KAART: rechtsboven in de kaart zitten de aflees-/zoom-/verschuifknoppen
  // (`.rc-tools`), en een label dat daar landt, ligt ofwel over die knoppen ofwel duwt het de kop omlaag. Op de
  // rand geplakt hoort het bij de kaart als geheel — precies wat het zegt — en raakt het niets aan.
  //
  // KLEUR IS NOOIT HET ENIGE SIGNAAL (WCAG 1.4.1): het label draagt tekst, een driehoekje en een streepjesrand.
  import { t } from '../../../i18n/labels'
  import type { StaleChromeProps } from '../../../staleVariants.svelte'

  let { count = 0 }: StaleChromeProps = $props()
</script>

<span class="bv-badge" title={count > 0 ? undefined : t('stale.why')}>
  <svg viewBox="0 0 24 24" width="13" height="13" aria-hidden="true" focusable="false">
    <path d="M12 3.6 22 20.4H2L12 3.6Z" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" />
    <path d="M12 9.6v4.4" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" />
    <circle cx="12" cy="17" r="1.05" fill="currentColor" />
  </svg>
  {t('stale.badge')}
</span>

<style>
  .bv-badge {
    position: absolute;
    top: -11px;
    right: 14px;
    z-index: 3;
    display: inline-flex;
    align-items: center;
    gap: var(--lux-space-1_5);
    padding: 3px var(--lux-space-2);
    border: 1px dashed currentColor;
    border-radius: var(--lux-radius-sm);
    /* Eigen ondergrond, geen doorzichtige: dit label plakt half over de rekenbalk, en die is accent-gevuld. */
    background: var(--lux-surface);
    box-shadow: var(--lux-shadow-1);
    color: var(--lux-warning-fg);
    font: 700 var(--lux-text-xs)/1 var(--lux-font-heading);
    letter-spacing: 0.02em;
    white-space: nowrap;
    pointer-events: none;   /* het is een mededeling, geen knop — het mag niets afvangen */
  }

  /* De kaart zelf krijgt dezelfde amber lijn, zodat het label ergens BIJ hoort in plaats van los te zweven.
     Alleen de kleur van de bestaande rand verandert; breedte en radius blijven, dus niets verspringt. */
  :global(.stale-host[data-stale-variant='badge'][data-stale='yes'] .rc-result) {
    border-color: var(--lux-warning-fg);
  }
</style>
