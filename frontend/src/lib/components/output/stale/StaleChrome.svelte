<script lang="ts">
  // HET ENIGE RAAKVLAK tussen de resultatenkolom en de "verouderd"-ontwerpen (#140).
  //
  // ResultsPanel wikkelt zijn `.rc-result` hierin en weet verder van niets: welk ontwerp aanstaat, hoe dat
  // eruitziet en of er überhaupt iets te kiezen valt, staat allemaal in `staleVariants.svelte.ts` en in de
  // vijf componenten hiernaast. Wie één variant oogst (tools/pick-stale-variant.mjs) laat dit bestand staan —
  // het lost dan simpelweg altijd hetzelfde component op.
  //
  // WAT HIER GEDEELD IS EN NIET PER VARIANT: de SCHERMLEZER-MELDING. Sluier, watermerk en kader dragen hun
  // signaal in vorm en kleur, en die drie zeggen een schermlezer niets. Eén `role="status"` hier zorgt dat
  // elk ontwerp dezelfde mededeling doet; de nulmeting krijgt hem niet, want die voegt per definitie niets toe.
  import type { Snippet } from 'svelte'
  import { staleVariantState, staleVariantDef } from '../../../staleVariants.svelte'
  import { t } from '../../../i18n/labels'

  let { stale = false, count = 0, oncalculate = undefined, children }:
    { stale?: boolean; count?: number; oncalculate?: (() => void) | undefined; children?: Snippet } = $props()

  const def = $derived(staleVariantDef(staleVariantState.current))
  // Svelte 5 tekent een component uit een variabele met een hoofdletter; `null` (de nulmeting) tekent niets.
  const Chrome = $derived(def.component)
  const on = $derived(stale && Chrome !== null)
</script>

<!-- `data-stale-variant` staat er ook in de nulmeting: het is het haakje waar de varianten hun :global()-regels
     aan hangen, en in een schermafdruk of een test is het meteen duidelijk welk ontwerp aan het woord is. -->
<div class="stale-host" data-stale-variant={def.id} data-stale={stale ? 'yes' : 'no'}>
  {#if on && Chrome}
    <p class="stale-sr" role="status" aria-live="polite">{t('stale.status')}</p>
    <!-- Vóór de kinderen, zodat de balk-variant zonder extra regels bóven de grafiek uitkomt; de andere vier
         liggen absoluut en trekken zich van de volgorde niets aan. -->
    <Chrome {count} {oncalculate} />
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

  /* Alleen voor schermlezers: geen `display: none` en geen `visibility: hidden`, want die halen de melding uit
     de toegankelijkheidsboom en dan leest niemand hem voor. */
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
