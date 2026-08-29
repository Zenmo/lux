<script lang="ts">
  // ONTWERP `panel` — de as GEWICHT. Zelfde regels en zelfde volgorde; alleen krijgt het blok een
  // eigen vlak, een rand en een accentstreep voor de kop. Het is nu een OBJECT in plaats van tekst die in de
  // grafiek doorloopt, en dat is precies de klacht uit issue #150: niet dat de getallen ontbreken, maar dat
  // je ze moet zoeken.
  //
  // Het minst ingrijpende voorstel van de vier: wie dit kiest verandert geen enkele leesgewoonte en geen
  // enkele maat — alleen de omlijsting. Vandaar ook de kleinste sprong in opvallendheid.
  //
  // HUISHOEK: `--lux-radius-md` in een KALE border-radius-shorthand. Niet in een longhand en niet genest in
  // een ander shorthand — dat is de val die in lux-tokens.css staat uitgeschreven (de vier-waarden-token
  // klapt dan uit tot tien waarden en de browser gooit de hele declaratie weg).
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
  <div class="kf" data-testid="rc-kf" data-kf-design="panel" data-kf-place={place}>
    <h3 class="kf__h">{title}{#if windowWord}&nbsp;<span>{windowWord}</span>{/if}</h3>
    <div class="kf__rows">
      {#each rows as r (r.label)}
        <div class="kf__row">
          <span class="kf__label">{r.label}</span>
          <span class="kf__val">{r.value}{#if r.unit}<span class="kf__unit">{r.unit}</span>{/if}</span>
          {#if r.delta}<span class="kf__delta">{r.delta}</span>{/if}
        </div>
      {/each}
    </div>
  </div>
{/if}

<style>
  .kf {
    background: var(--lux-surface-2);
    border: 1px solid var(--lux-border);
    border-radius: var(--lux-radius-md);
    padding: var(--lux-space-3);
  }
  /* De kop draagt een accentstreep. Die streep is DECORATIE, geen betekenisdrager: de kop staat er in
     woorden naast, dus wie de kleur niet ziet mist niets (staande regel — kleur nooit als enige drager). */
  .kf__h {
    display: flex;
    align-items: center;
    gap: 8px;
    margin: 0 0 var(--lux-space-2);
    padding-left: var(--lux-space-2);
    border-left: 3px solid var(--lux-accent);
    font: 700 var(--lux-text-xs)/1.3 var(--lux-font-body);
    letter-spacing: 0.08em;
    text-transform: uppercase;
    color: var(--lux-text);
  }
  .kf__h span { font-weight: 400; letter-spacing: 0; text-transform: none; color: var(--lux-text-faint); }

  .kf__rows { display: grid; grid-template-columns: 1fr 1fr; column-gap: var(--lux-space-4); }
  .kf__row {
    display: flex;
    justify-content: space-between;
    align-items: baseline;
    gap: 10px;
    padding: var(--lux-space-1) 0;
    border-bottom: 1px solid var(--lux-border);
    font-size: var(--lux-text-sm);
  }
  .kf__row:nth-last-of-type(-n + 2) { border-bottom: 0; padding-bottom: 0; }
  .kf__label { color: var(--lux-text-muted); min-width: 0; }
  .kf__val { font-weight: 800; font-variant-numeric: tabular-nums; white-space: nowrap; color: var(--lux-text); }
  .kf__unit { margin-left: 4px; font-weight: 400; font-size: var(--lux-text-xs); color: var(--lux-text-muted); }
  .kf__delta { font-size: var(--lux-text-xs); color: var(--lux-accent); font-variant-numeric: tabular-nums; white-space: nowrap; }
</style>
