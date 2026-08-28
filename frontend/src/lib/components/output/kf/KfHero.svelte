<script lang="ts">
  // VARIANT `hero` — de as HIËRARCHIE. Het EERSTE kengetal wordt groot uitgelicht, de rest blijft compact
  // ernaast staan. Eén getal trekt de blik, en dat getal sleept de andere mee: je ziet het blok omdat er iets
  // groots in staat, en leest de rest omdat je er dan toch al kijkt.
  //
  // WAAROM DE EERSTE RIJ. `kfRows` in ResultsPanel is met de hand geordend, per grafiek, en zet steeds het
  // getal vooraan dat bij die grafiek de kop van het verhaal is (bij Import/export: Geïmporteerd; bij de
  // duurkromme: Piek afname). Deze variant leest die bestaande volgorde als een rangorde in plaats van er een
  // nieuwe te verzinnen — dus geen enkele grafiek hoeft iets aan te leveren om mee te doen.
  //
  // Bij één enkele rij vervalt de compacte kolom vanzelf en blijft alleen het uitgelichte getal over; dat is
  // dan geen half ontwerp maar precies wat er te tonen valt.
  import type { KfRow, KfPlace } from '../keyFigures'

  const MY_PLACE: KfPlace = 'below'

  let { rows, windowWord = '', place, title }: {
    rows: readonly KfRow[]
    windowWord?: string
    place: KfPlace
    title: string
  } = $props()

  const lead = $derived(rows[0])
  const rest = $derived(rows.slice(1))
</script>

{#if place === MY_PLACE && rows.length > 0 && lead}
  <div class="kf" data-testid="rc-kf" data-kf-variant="hero">
    <h3 class="kf__h">{title}{#if windowWord}&nbsp;<span>{windowWord}</span>{/if}</h3>
    <div class="kf__body" class:kf__body--solo={rest.length === 0}>
      <div class="kf__lead">
        <span class="kf__lead-label">{lead.label}</span>
        <span class="kf__lead-val">{lead.value}{#if lead.unit}<span class="kf__lead-unit">{lead.unit}</span>{/if}</span>
        {#if lead.delta}<span class="kf__delta">{lead.delta}</span>{/if}
      </div>
      {#if rest.length > 0}
        <div class="kf__rest">
          {#each rest as r (r.label)}
            <div class="kf__row">
              <span class="kf__label">{r.label}</span>
              <span class="kf__val">{r.value}{#if r.unit}<span class="kf__unit">{r.unit}</span>{/if}</span>
              {#if r.delta}<span class="kf__delta">{r.delta}</span>{/if}
            </div>
          {/each}
        </div>
      {/if}
    </div>
  </div>
{/if}

<style>
  /* `container-type: inline-size` maakt DIT blok de meetlat voor de @container-regel hieronder: de
     tweekolomsopzet valt om zodra het blok zelf te smal wordt, ongeacht hoe breed het venster is.
     Een media-query zou hier het verkeerde meten — de rail is 440px of 600px, niet het venster. */
  .kf { display: flex; flex-direction: column; gap: var(--lux-space-2); container-type: inline-size; }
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

  /* Het uitgelichte getal krijgt een vaste minimumbreedte en de rest de ruimte die overblijft. Onder de
     440px-rail past dat naast elkaar; wordt het krapper, dan valt de kolom onder het grote getal. */
  .kf__body { display: grid; grid-template-columns: minmax(132px, auto) 1fr; gap: var(--lux-space-3); align-items: start; }
  .kf__body--solo { grid-template-columns: 1fr; }
  @container (max-width: 340px) { .kf__body { grid-template-columns: 1fr; } }

  .kf__lead {
    display: flex;
    flex-direction: column;
    min-width: 0;
    background: var(--lux-surface-2);
    border: 1px solid var(--lux-border);
    border-radius: var(--lux-radius-md);
    padding: var(--lux-space-3);
  }
  .kf__lead-label {
    font-size: var(--lux-text-xs);
    font-weight: 600;
    line-height: 1.25;
    color: var(--lux-text-muted);
    overflow-wrap: anywhere;
  }
  .kf__lead-val {
    margin-top: var(--lux-space-1);
    /* --lux-text-xl is de paginakop-maat, hier voor het enige getal dat groot mag. Groter (2xl/3xl) is
       HolonBLOCK-gebied en dat is een display-letter voor titels van 3-5 woorden, geen cijfermaat. */
    font: 700 var(--lux-text-xl)/1.05 var(--lux-font-heading);
    font-variant-numeric: tabular-nums;
    color: var(--lux-text);
  }
  .kf__lead-unit { margin-left: var(--lux-space-1); font: 400 var(--lux-text-sm)/1 var(--lux-font-body); color: var(--lux-text-muted); }

  .kf__rest { display: flex; flex-direction: column; }
  .kf__row {
    display: flex;
    justify-content: space-between;
    align-items: baseline;
    gap: 10px;
    padding: var(--lux-space-1) 0;
    border-bottom: 1px solid var(--lux-border);
    font-size: var(--lux-text-sm);
  }
  /* Eén kolom hier, dus alleen de laatste rij verliest zijn streep. */
  .kf__row:last-of-type { border-bottom: 0; }
  .kf__label { color: var(--lux-text-muted); min-width: 0; }
  .kf__val { font-weight: 800; font-variant-numeric: tabular-nums; white-space: nowrap; color: var(--lux-text); }
  .kf__unit { margin-left: 4px; font-weight: 400; font-size: var(--lux-text-xs); color: var(--lux-text-muted); }
  .kf__delta { font-size: var(--lux-text-xs); color: var(--lux-accent); font-variant-numeric: tabular-nums; white-space: nowrap; }
</style>
