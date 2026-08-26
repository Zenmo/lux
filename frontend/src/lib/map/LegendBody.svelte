<script>
  // ── DE INHOUD VAN DE LEGENDA ─────────────────────────────────────────────────────────────────────
  // Dit was tot 27 juli de binnenkant van MapLegend.svelte, het paneeltje dat boven-links over de
  // kaart hing. De legenda is die dag een knop IN DE KOPBALK geworden, naast Lagen (Auke), en de
  // rijen zijn hier uit dat paneel gelicht — ONGEWIJZIGD, tot en met de vier swatch-vormen en de
  // aantallen — zodat er precies één definitie van een legenda-rij in de app staat.
  //
  // Dit paneel is DOM: het weet niets van MapLibre. MapView levert `groups`, en elke rij daarin
  // beschrijft precies wat de kaart ook echt TEKENT — één definitie, twee lezers. Dat is de les van
  // redesign-unit E3b (branch `e3b/overlays-legend`, commit 639448d): de legenda hield 21 eigen
  // hex-kopieën en dreef daardoor uiteen met de kaart. Hier komt elke kleur binnen als `var(--dv-…)`
  // of `var(--lux-…)` uit de hand van de aanroeper, nooit als een hex in dit bestand.
  //
  // KLEURENBLIND-REGEL (staande regel, Auke): kleur draagt hier nooit alleen de betekenis. Elke rij
  // heeft drie dragers: (1) een swatch waarvan de VORM de vorm op de kaart spiegelt — vlak, stip, ring
  // of lijn, (2) het label in woorden, precies zoals het origineel bij elke stip de klassenaam zet, en
  // (3) waar bekend het AANTAL in cijfers.
  //
  // EERLIJKHEIDSMARKERING. Een groep mag een `demoId` meesturen; staat die id in het register
  // (lib/demoData.ts), dan draagt de groep hier hetzelfde DEMO DATA-badge als in het lagen-paneel.
  // DemoBadge weigert zelf te tekenen voor een id die niet in het register staat, dus dit kan niet
  // per ongeluk aan blijven staan — en het mag nooit weg zolang de id er wél in staat.
  import DemoBadge from '../components/map/DemoBadge.svelte'
  import { t } from '../i18n/labels'

  let { groups = [] } = $props()

  const shown = $derived((groups ?? []).filter((g) => g && g.rows && g.rows.length))
</script>

{#each shown as g (g.title)}
  <div class="mlg__group">
    <p class="mlg__gtitle">
      {g.title}{#if g.note}<span class="mlg__gnote"> {g.note}</span>{/if}
    </p>
    {#if g.demoId}<p class="mlg__gdemo"><DemoBadge id={g.demoId} compact /></p>{/if}
    {#each g.rows as r (r.label)}
      <span class="mlg__row" data-testid="map-legend-row" data-shape={r.shape || 'square'}>
        <!-- class:-directives i.p.v. een samengestelde class-string: zo ziet de compiler alle vier
             de vormklassen staan en snoeit hij ze niet als "ongebruikte CSS" weg. -->
        <span class="mlg__sw"
              class:mlg__sw--square={(r.shape || 'square') === 'square'}
              class:mlg__sw--dot={r.shape === 'dot'}
              class:mlg__sw--ring={r.shape === 'ring'}
              class:mlg__sw--line={r.shape === 'line'}
              class:mlg__sw--dashed={r.dashed}
              style="--sw:{r.color || 'var(--lux-text-muted)'}"></span>
        <span class="mlg__label">{r.label}</span>
        {#if r.count != null}<span class="mlg__n">{r.count}</span>{/if}
      </span>
      {#if r.note}<span class="mlg__rownote">{r.note}</span>{/if}
    {/each}
  </div>
{/each}
{#if !shown.length}
  <p class="mlg__rownote">{t('mapLegend.empty')}</p>
{/if}

<style>
  .mlg__group { display: flex; flex-direction: column; gap: var(--lux-space-1); }
  .mlg__gtitle {
    font-family: var(--lux-font-heading); font-size: var(--lux-text-xs); font-weight: 700;
    letter-spacing: 0.08em; color: var(--lux-text-faint);
  }
  /* block: the note is a sentence about the group, not a continuation of its title — measured on the
     screenshot run, the two ran together as "GEBOUWEN & AANSLUITINGEN(het origineel splitst …)". */
  .mlg__gnote { display: block; margin-top: 2px; font-weight: 400; letter-spacing: 0; color: var(--lux-text-faint); }
  .mlg__gdemo { margin-top: 2px; }

  .mlg__row { display: flex; align-items: center; gap: var(--lux-space-1_5); font-size: var(--lux-text-xs); color: var(--lux-text-muted); }
  .mlg__label { min-width: 0; }
  /* Het aantal in cijfers — het origineel doet dit ook ("Standaard bedrijf: 208") en het is meteen
     de derde, kleurloze drager van de rij. */
  .mlg__n { margin-left: auto; font-variant-numeric: tabular-nums; font-weight: 700; color: var(--lux-text); }
  .mlg__rownote { font-size: var(--lux-text-xs); line-height: 1.35; color: var(--lux-text-faint); }

  /* DE VIER SWATCH-VORMEN spiegelen de vier vormen die de kaart tekent: een vlak (pand/gebied), een
     stip (aansluiting/trafo/laadpaal), een ring (de selectie-omtrek — de kaart vult niets, die tekent
     een dikke lijn óm het pand) en een lijn (het net). De vorm alleen is al genoeg om de rijen uit
     elkaar te houden; de kleur komt er bovenop. */
  .mlg__sw { display: inline-block; flex: none; background: var(--sw); }
  /* corner-audit: exempt — legend swatch, 13x10px. Its shape IS the cue (square vs dot vs ring vs
     line), so it must not take the house corner (A-35) and drift away from the other three. */
  .mlg__sw--square { width: 13px; height: 10px; border-radius: 2px; }
  .mlg__sw--dot { width: 10px; height: 10px; border-radius: var(--lux-radius-full); }
  .mlg__sw--ring { width: 12px; height: 12px; border-radius: var(--lux-radius-full); background: transparent; border: 2.5px solid var(--sw); }
  /* corner-audit: exempt — legend line swatch, 16x3px. Same family as .mlg__sw--square. */
  .mlg__sw--line { width: 16px; height: 3px; border-radius: 1px; }
  .mlg__sw--dashed { background: repeating-linear-gradient(90deg, var(--sw) 0 4px, transparent 4px 7px); }
</style>
