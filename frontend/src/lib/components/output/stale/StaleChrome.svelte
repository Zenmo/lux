<script lang="ts">
  // ============================================================================================
  // THE OUTDATED-RESULTS MODULE (issue #140) — het enige raakvlak tussen de resultatenkolom en de
  // ontwerpen die zeggen dat haar grafieken verouderd zijn.
  //
  // WAT HET WEET, EN WAT HET NIET WEET. Het weet DAT het beeld verouderd is, en dat weet het niet
  // zelf: `unrun` komt van App.svelte, waar #160 hem heeft neergezet — de verzameling bewerkingen
  // waar het beeld op het scherm nog geen jaarrun mee heeft gehad, geleegd door een VOLTOOIDE run.
  // Diezelfde teller voedt de rekenbalk bovenaan, en dat is precies de bedoeling: de twee modules
  // zeggen twee dingen over één feit en kunnen daarover nooit van mening verschillen.
  //
  //   de rekenbalk (#160)  →  over de INVOER:  "er valt iets te simuleren"      (boven, bij de knop)
  //   deze module  (#140)  →  over het BEELD:  "wat je leest is van daarvóór"   (op de grafieken)
  //
  // ResultsPanel wikkelt zijn `.rc-result` hierin en weet verder van niets. Wie één face oogst
  // (tools/stalechrome-pick.mjs) laat dit bestand staan — het lost dan altijd hetzelfde face op.
  //
  // WAT HIER GEDEELD IS EN NIET PER FACE: de SCHERMLEZER-MELDING. Sluier, watermerk en kader dragen
  // hun signaal in vorm en kleur, en die drie zeggen een schermlezer niets. Eén `role="status"` hier
  // zorgt dat elk ontwerp dezelfde mededeling doet; de nulmeting krijgt hem niet, want die voegt per
  // definitie niets toe aan wat de rekenbalk al meldt.
  // ============================================================================================
  import type { Snippet } from 'svelte'
  import { staleFaceState, staleFaceDef } from './variants.svelte'
  import { t } from '../../../i18n/labels'

  let { count = 0, busy = false, onrun = undefined, children }:
    { /** App's `unrun`: bewerkingen waar dit beeld nog geen jaarrun mee heeft gehad. */ count?: number
      /** De motor draait. Tijdens een run wordt er niets gemeld — het beeld wordt juist vervangen. */ busy?: boolean
      /** App's `runCalculation`, alleen voor het ene face dat een eigen knop aanbiedt. */ onrun?: (() => void) | undefined
      children?: Snippet } = $props()

  const def = $derived(staleFaceDef(staleFaceState.current))
  // Svelte 5 tekent een component uit een variabele met een hoofdletter; `null` (de nulmeting) tekent niets.
  const Face = $derived(def.component)
  const stale = $derived(count > 0 && !busy)
  const on = $derived(stale && Face !== null)
</script>

<!-- `data-stale-face` staat er ook in de nulmeting: het is het haakje waar de faces hun :global()-regels
     aan hangen, en in een schermafdruk of een test is meteen duidelijk welk ontwerp aan het woord is. -->
<div class="stale-host" data-stale-face={def.id} data-stale={stale ? 'yes' : 'no'}>
  {#if on && Face}
    <p class="stale-sr" role="status" aria-live="polite">{t('stale.status')}</p>
    <!-- Vóór de kinderen, zodat de balk-face zonder extra regels bóven de grafiek uitkomt; de andere
         vier liggen absoluut en trekken zich van de volgorde niets aan. -->
    <Face {count} {onrun} />
  {/if}
  {@render children?.()}
</div>

<style>
  /* De wikkel mag de kolom niet verzetten: `.rc` is een flex-kolom en `.rc-result` was daar het kind van.
     Zelfde richting, geen eigen ruimte, wél `position: relative` — daar hangen de opleggers van vier van de
     vijf ontwerpen aan. */
  .stale-host {
    position: relative;
    display: flex;
    flex-direction: column;
    min-width: 0;
  }

  /* Alleen voor schermlezers: geen `display: none` en geen `visibility: hidden`, want die halen de melding
     uit de toegankelijkheidsboom en dan leest niemand hem voor. */
  .stale-sr {
    position: absolute;
    width: 1px;
    height: 1px;
    margin: -1px;
    padding: 0;
    overflow: hidden;
    clip-path: inset(50%);
    white-space: nowrap;
    border: 0;
  }
</style>
