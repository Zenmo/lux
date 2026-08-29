<script lang="ts">
  // ONTWERP 2 — SLUIER. Het verouderde beeld wordt ONTKLEURD en licht gedempt, en wordt weer volledig scherp
  // zodra de muis erover gaat of er iets in focus komt. Dat is het hele idee: van een afstand ziet de kolom er
  // duidelijk anders uit dan een vers doorgerekend beeld, maar wie ernaar KIJKT krijgt hem gewoon terug —
  // er wordt niets afgeschermd, niets uitgezet en niets weggehaald.
  //
  // ONTKLEUREN EN NIET ALLEEN DEMPEN: verzadiging is het signaal, dekking maakt het alleen zichtbaar van
  // verder weg. Alleen dempen zou de grafiek slechter leesbaar maken zonder te zeggen waaróm.
  //
  // DE HINT VERDWIJNT BIJ AANWIJZEN: zodra het beeld scherp is, is de pil in de weg — dan heeft de gebruiker
  // het al begrepen. Hij blijft wél in de boom staan, zodat de tekst niet uit de toegankelijkheidsboom valt.
  import { t, tf } from '../../../i18n/labels'
  import type { StaleChromeProps } from '../../../staleVariants.svelte'

  let { count = 0 }: StaleChromeProps = $props()
</script>

<div class="vv-pill" aria-hidden="true">
  <strong class="vv-pill__what">{t('stale.title')}</strong>
  <span class="vv-pill__why">{count > 0 ? tf('stale.whyCount', { n: count }) : t('stale.why')}</span>
  <span class="vv-pill__hint">{t('stale.veilHint')}</span>
</div>

<style>
  /* De sluier zelf. `filter` en niet `opacity`: opacity alleen zou de grafiek even vaal maken als de tekst
     eromheen, terwijl juist de KLEUREN van de reeksen het onderscheid moeten dragen. */
  :global(.stale-host[data-stale-variant='veil'][data-stale='yes'] .rc-result) {
    filter: grayscale(0.62) opacity(0.66);
    transition: filter 220ms ease;
  }
  /* Aanwijzen of ergens binnenin focus krijgen zet hem uit. `:focus-within` is niet optioneel: wie met het
     toetsenbord door de grafiekknoppen loopt, heeft geen muis om de sluier mee weg te halen. */
  :global(.stale-host[data-stale-variant='veil'][data-stale='yes']:hover .rc-result),
  :global(.stale-host[data-stale-variant='veil'][data-stale='yes']:focus-within .rc-result) {
    filter: none;
  }

  .vv-pill {
    position: absolute;
    top: var(--lux-space-4);
    left: 50%;
    transform: translateX(-50%);
    z-index: 3;
    max-width: min(92%, 380px);
    display: flex;
    flex-direction: column;
    gap: 2px;
    padding: var(--lux-space-2) var(--lux-space-3);
    border: 1px solid var(--lux-warning-fg);
    border-radius: var(--lux-radius-sm);
    background: var(--lux-surface);
    box-shadow: var(--lux-shadow-2);
    color: var(--lux-text);
    text-align: center;
    pointer-events: none;
    transition: opacity 180ms ease;
  }
  .vv-pill__what {
    font: 800 var(--lux-text-sm)/1.2 var(--lux-font-heading);
    color: var(--lux-warning-fg);
    letter-spacing: 0.02em;
  }
  .vv-pill__why { font-size: var(--lux-text-xs); line-height: 1.35; color: var(--lux-text-muted); }
  .vv-pill__hint { font-size: var(--lux-text-xs); line-height: 1.3; color: var(--lux-text-faint); font-style: italic; }

  /* Weg zodra het beeld scherp is — zie de kop van dit bestand. */
  :global(.stale-host[data-stale-variant='veil'][data-stale='yes']:hover) .vv-pill,
  :global(.stale-host[data-stale-variant='veil'][data-stale='yes']:focus-within) .vv-pill {
    opacity: 0;
  }

  /* Wie beweging heeft uitgezet, krijgt de sluier zonder overgang: het EINDBEELD is het signaal, de fade was
     alleen de aankleding. De sluier zelf blijft dus staan — hem hier weghalen zou het signaal weghalen. */
  @media (prefers-reduced-motion: reduce) {
    :global(.stale-host[data-stale-variant='veil'][data-stale='yes'] .rc-result) { transition: none; }
    .vv-pill { transition: none; }
  }
</style>
