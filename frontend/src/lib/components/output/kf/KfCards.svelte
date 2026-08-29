<script lang="ts">
  // ONTWERP `cards` — de as VORM. Elk kengetal wordt een eigen kaartje met een groot cijfer, in een grid dat
  // zich naar de railbreedte voegt. De sprong in opvallendheid is hier het grootst — en de prijs in hoogte
  // ook: op een kengetal-rijke grafiek is dit het duurste van de vier.
  //
  // WAAROM DIT ONTWERP ER TOCH BIJ HOORT (issue #150: "still make them fit in with the results section"):
  // dit is niet nieuw. `ScopePanel` en `CompanyPanel` tonen hun kengetallen al zo, via `KpiCard` — label
  // boven, waarde groot, eenheid klein ernaast. Deze variant trekt het grafiekblok naar diezelfde vormtaal,
  // dus hij maakt de app CONSISTENTER in plaats van bonter. Wel dichter opgezet dan KpiCard zelf: die staat
  // in een paneel van 8 kaarten, dit blok hangt bij een grafiek in een rail van 440px.
  //
  // Bewust GEEN aparte kleur per kaart: de kaarten dragen betekenis met hun label en hun getal, en de app
  // heeft een staande regel dat kleur nooit de enige drager is. Uniforme kaarten lezen hier ook rustiger.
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
  <div class="kf" data-testid="rc-kf" data-kf-design="cards" data-kf-place={place}>
    <h3 class="kf__h">{title}{#if windowWord}&nbsp;<span>{windowWord}</span>{/if}</h3>
    <div class="kf__grid">
      {#each rows as r (r.label)}
        <div class="kf__card">
          <span class="kf__label">{r.label}</span>
          <span class="kf__val">{r.value}{#if r.unit}<span class="kf__unit">{r.unit}</span>{/if}</span>
          {#if r.delta}<span class="kf__delta">{r.delta}</span>{/if}
        </div>
      {/each}
    </div>
  </div>
{/if}

<style>
  .kf { display: flex; flex-direction: column; gap: var(--lux-space-2); }
  .kf__h {
    display: flex;
    gap: 8px;
    margin: 0;
    font: 700 var(--lux-text-xs)/1.3 var(--lux-font-body);
    letter-spacing: 0.08em;
    text-transform: uppercase;
    color: var(--lux-text-faint);
  }
  .kf__h span { font-weight: 400; letter-spacing: 0; text-transform: none; }

  /* auto-fit met een ondergrens van 112px: in de rail van 440px worden dat er drie naast elkaar, in de
     brede rail (600px vanaf 1600px vensterbreedte) vier. Zelfde techniek als het KpiCard-grid in ScopePanel,
     daar met 130px omdat die kaarten meer padding krijgen. */
  .kf__grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(112px, 1fr)); gap: var(--lux-space-2); }
  .kf__card {
    display: flex;
    flex-direction: column;
    min-width: 0;
    background: var(--lux-surface-2);
    border: 1px solid var(--lux-border);
    border-radius: var(--lux-radius-sm);
    padding: var(--lux-space-2);
  }
  .kf__label {
    font-size: var(--lux-text-xs);
    font-weight: 600;
    line-height: 1.25;
    color: var(--lux-text-muted);
    /* Labels als "Piek teruglevering (winterweek)" mogen afbreken; het kaartje groeit mee met de hoogste. */
    overflow-wrap: anywhere;
  }
  .kf__val {
    margin-top: var(--lux-space-1);
    font: 700 var(--lux-text-lg)/1.15 var(--lux-font-heading);
    font-variant-numeric: tabular-nums;
    color: var(--lux-text);
  }
  .kf__unit { margin-left: 4px; font: 400 var(--lux-text-xs)/1 var(--lux-font-body); color: var(--lux-text-muted); }
  .kf__delta { margin-top: 2px; font-size: var(--lux-text-xs); color: var(--lux-accent); font-variant-numeric: tabular-nums; }
</style>
