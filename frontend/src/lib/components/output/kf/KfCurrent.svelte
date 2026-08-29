<script lang="ts">
  // ONTWERP `current` — het ontwerp zoals het vandaag in main staat. De CONTROLE van issue #150.
  //
  // Markup en CSS zijn ongewijzigd overgenomen uit ResultsPanel (het `.rc-kf`-blok en zijn stijlblok), tot en
  // met de 14px kolomruimte, die niet op de 4px-schaal ligt maar wel is wat er draait. Dat is expres: een
  // vergelijking waarin ook de controle "even opgeknapt" is, meet niets. Wie hier iets verbetert, verplaatst
  // die verbetering naar één van de vier voorstellen.
  import type { KfRow, KfPlace } from '../keyFigures'

  let { rows, windowWord = '', place, title, homePlace = 'below' }: {
    rows: readonly KfRow[]
    windowWord?: string
    /** Welke sleuf ResultsPanel op dit moment tekent. */
    place: KfPlace
    title: string
    /** Waar DIT ontwerp hoort. De schakelaar geeft hem mee; na promotie is de default hiernaast het antwoord. */
    homePlace?: KfPlace
  } = $props()
</script>

{#if place === homePlace && rows.length > 0}
  <div class="kf" data-testid="rc-kf" data-kf-design="current" data-kf-place={place}>
    <h3 class="kf__h">{title}{#if windowWord}&nbsp;<span>{windowWord}</span>{/if}</h3>
    {#each rows as r (r.label)}
      <div class="kf__row">
        <span class="kf__label">{r.label}</span>
        <span class="kf__val">{r.value}{#if r.unit}<span class="kf__unit">{r.unit}</span>{/if}</span>
        {#if r.delta}<span class="kf__delta">{r.delta}</span>{/if}
      </div>
    {/each}
  </div>
{/if}

<style>
  /* ---- key figures: thin rows, two-up --------------------------------------------------------------------------- */
  .kf { display: grid; grid-template-columns: 1fr 1fr; column-gap: 14px; }
  .kf__h {
    grid-column: 1 / -1;
    display: flex;
    gap: 8px;
    margin: 0 0 2px;
    font: 700 var(--lux-text-xs)/1.3 var(--lux-font-body);
    letter-spacing: 0.08em;
    text-transform: uppercase;
    color: var(--lux-text-faint);
  }
  .kf__h span { font-weight: 400; letter-spacing: 0; text-transform: none; }
  .kf__row {
    display: flex;
    justify-content: space-between;
    align-items: baseline;
    gap: 10px;
    padding: 3px 0;
    border-bottom: 1px solid var(--lux-border);
    font-size: var(--lux-text-sm);
  }
  /* De onderste RIJ van elke kolom krijgt geen streep. Het blok vult per rij, dus dat zijn de laatste twee. */
  .kf__row:nth-last-of-type(-n + 2) { border-bottom: 0; }
  .kf__label { color: var(--lux-text-muted); min-width: 0; }
  .kf__val { font-weight: 800; font-variant-numeric: tabular-nums; white-space: nowrap; color: var(--lux-text); }
  .kf__unit { margin-left: 4px; font-weight: 400; font-size: var(--lux-text-xs); color: var(--lux-text-muted); }
  .kf__delta { font-size: var(--lux-text-xs); color: var(--lux-accent); font-variant-numeric: tabular-nums; white-space: nowrap; }
</style>
