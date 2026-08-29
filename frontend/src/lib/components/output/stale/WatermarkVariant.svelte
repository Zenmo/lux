<script lang="ts">
  // ONTWERP 4 — WATERMERK. Schuine "VEROUDERD"-tekst over het hele resultaat, op de dekking van een echt
  // watermerk. Overal aanwezig, nergens in de weg: de laag vangt geen klikken (`pointer-events: none`), dus
  // aflezen, zoomen, verschuiven en elke knop eronder werken precies zoals anders.
  //
  // WAAROM DIT NIET ÓNDER DE INHOUD KAN: `.rc-result` heeft een dekkende ondergrond (`--lux-surface`), dus een
  // laag erachter is onzichtbaar. Het watermerk ligt er dus BOVENOP, en de dekking (0,08) is wat het van een
  // afdekking onderscheidt — het is te lezen als patroon en te negeren als tekst.
  //
  // GEEN ANIMATIE EN GEEN OVERGANG: een bewegend watermerk over een grafiek die je aan het aflezen bent, is
  // hinder. Het is er of het is er niet.
  import { t } from '../../../i18n/labels'
  import type { StaleChromeProps } from '../../../staleVariants.svelte'

  // De props worden AANGENOMEN maar niet gebruikt: dit is het enige van de vijf dat noch de teller noch de
  // rekenknop nodig heeft — het zegt WAT er mis is, niet hoeveel of wat eraan te doen valt. Ze staan hier toch,
  // omdat `StaleVariantDef.component` alle vijf op één type vastlegt en een component zónder props daar niet
  // in past. Uitpakken en niets doen is goedkoper dan een cast in StaleChrome.
  let { count: _count, oncalculate: _oncalculate }: StaleChromeProps = $props()

  // Genoeg herhalingen om ook de langste kolom (Profielen met vier panelen onder elkaar) vol te maken.
  const ROWS = 9
  const PER_ROW = 3
</script>

<div class="wm" aria-hidden="true">
  <div class="wm__tile">
    {#each Array(ROWS) as _, r (r)}
      <div class="wm__row">
        {#each Array(PER_ROW) as _, c (c)}<span class="wm__word">{t('stale.watermark')}</span>{/each}
      </div>
    {/each}
  </div>
</div>

<style>
  .wm {
    position: absolute;
    inset: 0;
    z-index: 2;
    overflow: hidden;
    pointer-events: none;   /* de hele reden dat dit ontwerp niets afschermt */
  }
  /* Groter dan de kaart en om zijn eigen midden gedraaid, zodat er in geen enkele hoek een lege driehoek
     overblijft — een watermerk dat aan de randen ophoudt, ziet eruit als een fout. */
  .wm__tile {
    position: absolute;
    left: -25%;
    top: -25%;
    width: 150%;
    height: 150%;
    display: flex;
    flex-direction: column;
    justify-content: space-around;
    transform: rotate(-24deg);
  }
  .wm__row { display: flex; justify-content: space-around; }
  .wm__word {
    color: var(--lux-warning-fg);
    opacity: 0.08;
    font: 900 clamp(18px, 3.4vw, 34px)/1 var(--lux-font-heading);
    letter-spacing: 0.16em;
    white-space: nowrap;
    user-select: none;
  }

  /* Eén amber lijn om de kaart, zodat het watermerk niet het enige is dat het zegt: op een druk gekleurde
     grafiek (Sankey, heatmap) verdwijnt 8 % dekking bijna, en dan draagt de rand het signaal. */
  :global(.stale-host[data-stale-variant='watermark'][data-stale='yes'] .rc-result) {
    border-color: var(--lux-warning-fg);
  }
</style>
