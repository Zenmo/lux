<script lang="ts">
  // VARIANT `strip` — de as POSITIE. Dezelfde getallen, maar als band BOVEN de grafiek in plaats van als
  // tekst eronder. De andere drie voorstellen maken het blok zwaarder zodat je het vindt; deze legt het op de
  // route die je toch al aflegt, zodat je er niet naar hoeft te zoeken. Dat is de meest directe lezing van
  // issue #150 ("I need to search for them"), en tegelijk de enige variant die de LEESVOLGORDE verandert —
  // vandaar dat hij apart in de vergelijking hoort en niet als een detail van de andere drie.
  //
  // DIT IS DE ENIGE VARIANT MET place 'above'. ResultsPanel rendert het kengetallen-blok op beide plekken en
  // geeft de plek mee; alle andere varianten blijven in 'above' leeg, deze in 'below'. Zo kost de verhuizing
  // geen enkele wijziging in ResultsPanel — ook niet nadat deze variant is uitgedraaid naar zijn eigen branch.
  //
  // DE KOP STAAT BOVEN DE GETALLEN, niet ernaast. Eerst stond hij als eerste item ín de band, met een
  // scheiding erachter; op de rail van 410 px kostte dat 100 px — een kwart van de breedte voor één woord —
  // en dan paste het vierde kengetal niet meer naast de andere drie. Het viel als wees op een tweede regel
  // met de rest van die regel leeg. Een caption van één regel kost minder hoogte dan die weesregel, en de
  // getallen delen de volle breedte. De band blijft daarmee de laagste van de vier voorstellen.
  import type { KfRow, KfPlace } from '../keyFigures'

  const MY_PLACE: KfPlace = 'above'

  let { rows, windowWord = '', place, title }: {
    rows: readonly KfRow[]
    windowWord?: string
    place: KfPlace
    title: string
  } = $props()
</script>

{#if place === MY_PLACE && rows.length > 0}
  <div class="kf" data-testid="rc-kf" data-kf-variant="strip">
    <h3 class="kf__h">{title}{#if windowWord}&nbsp;<span>{windowWord}</span>{/if}</h3>
    <div class="kf__items">
      {#each rows as r (r.label)}
        <div class="kf__item" title={r.label}>
          <span class="kf__label">{r.label}</span>
          <span class="kf__val">{r.value}{#if r.unit}<span class="kf__unit">{r.unit}</span>{/if}{#if r.delta}<span class="kf__delta">{r.delta}</span>{/if}</span>
        </div>
      {/each}
    </div>
  </div>
{/if}

<style>
  .kf {
    display: flex;
    flex-direction: column;
    gap: var(--lux-space-1);
    background: var(--lux-surface-2);
    border: 1px solid var(--lux-border);
    border-radius: var(--lux-radius-md);
    padding: var(--lux-space-2) var(--lux-space-3);
  }
  .kf__h {
    margin: 0;
    padding-bottom: var(--lux-space-1);
    border-bottom: 1px solid var(--lux-border);
    font: 700 var(--lux-text-xs)/1.3 var(--lux-font-body);
    letter-spacing: 0.08em;
    text-transform: uppercase;
    color: var(--lux-text);
  }
  .kf__h span { font-weight: 400; letter-spacing: 0; text-transform: none; color: var(--lux-text-faint); }

  /* auto-fit met een ondergrens van 84 px: de vier kengetallen van een profielgrafiek staan daarmee op de
     rail van 440 px naast elkaar op één regel. Komen er meer (de duurkromme levert er tot tien), dan valt
     de band netjes naar een tweede regel in plaats van één wees achter te laten. */
  .kf__items { display: grid; grid-template-columns: repeat(auto-fit, minmax(84px, 1fr)); gap: var(--lux-space-1) var(--lux-space-3); }
  .kf__item { display: flex; flex-direction: column; min-width: 0; }
  .kf__label {
    font-size: var(--lux-text-xs);
    line-height: 1.25;
    color: var(--lux-text-muted);
    /* HET LABEL BREEKT AF, het kapt niet af. Eerst stond hier `nowrap` + ellips, wat op de profielgrafiek
       (vier korte namen) prima oogde maar op de duurkromme zeven van de acht labels halveerde:
       "Terugleverlimiet (ge…" naast een getal is geen kengetal meer. Twee regels is de grens — de
       grid-rij groeit mee en alle items in die rij houden dezelfde hoogte — en het volledige label hangt
       nog steeds in de `title` voor het zeldzame geval dat ook twee regels niet genoeg zijn.
       Dat dit de band op zo'n grafiek ~130 px hoog maakt is geen bug maar de uitkomst die telt: deze
       variant is op zijn best bij een handvol korte namen. Zie kf/READ-ME-FIRST.md. */
    display: -webkit-box;
    -webkit-box-orient: vertical;
    /* Beide spellingen: `line-clamp` is de gestandaardiseerde naam, de -webkit- vorm is wat de meeste
       browsers vandaag nog lezen. Zonder de eerste klaagt svelte-check, zonder de tweede klapt de
       begrenzing er in de praktijk uit. */
    -webkit-line-clamp: 2;
    line-clamp: 2;
    overflow: hidden;
    overflow-wrap: anywhere;
  }
  .kf__val {
    font: 700 var(--lux-text-base)/1.2 var(--lux-font-body);
    font-variant-numeric: tabular-nums;
    white-space: nowrap;
    color: var(--lux-text);
  }
  .kf__unit { margin-left: 3px; font-weight: 400; font-size: var(--lux-text-xs); color: var(--lux-text-muted); }
  .kf__delta { margin-left: var(--lux-space-2); font-weight: 600; font-size: var(--lux-text-xs); color: var(--lux-accent); }
</style>
