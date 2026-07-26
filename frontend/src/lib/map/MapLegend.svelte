<script>
  // ── Z3 — DE LEGENDA VAN DE KAART ────────────────────────────────────────────────────────────────────
  // Plan "Svelte UI in de AnyLogic order", grondregel 3, Auke's woorden: de legenda hoort BOVENAAN de
  // kaart, ingeklapt, met een uitklapknop in dezelfde vorm als de lagen-knop — het flex-lab-patroon
  // (screenshots-anylogic\firefox_cQWn5NsLAv.png: een klein `☰ lagen`-pilletje dat over de kaart zweeft
  // en een paneel opent). Uitdrukkelijk NIET de doos ONDER de kaart die het origineel heeft
  // (screenshots-anylogic\chrome_qj2sOwbncI.png, links onder de kaart: "LEGENDA · Zie meer…" met
  // Selectie / Gedetailleerd bedrijf: 13 / Standaard bedrijf: 208 / Overige gebouwen).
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
  // Hardgecodeerde Nederlandse tekst: alleen de knop-tooltips hieronder ("Legenda tonen/verbergen") en
  // de lege-staat. De titel en alle rijen komen van de aanroeper. Staat in de i18n-batch-lijst van de
  // integratienotitie.
  // EERLIJKHEIDSMARKERING. Een groep mag een `demoId` meesturen; staat die id in het register
  // (lib/demoData.ts), dan draagt de groep hier hetzelfde DEMO DATA-badge als in het lagen-paneel.
  // DemoBadge weigert zelf te tekenen voor een id die niet in het register staat, dus dit kan niet
  // per ongeluk aan blijven staan — en het mag nooit weg zolang de id er wél in staat.
  import DemoBadge from '../components/DemoBadge.svelte'
  import { t } from '../i18n/labels'

  let { groups = [], title = undefined } = $props()
  const heading = $derived(title ?? t('mapLegend.title'))

  // Ingeklapt bij het openen van de app — grondregel 3 ("ingeklapt, met een uitklapknop").
  let isOpen = $state(false)

  const shown = $derived((groups ?? []).filter((g) => g && g.rows && g.rows.length))
  const rowCount = $derived(shown.reduce((n, g) => n + g.rows.length, 0))
</script>

<div class="mlg" data-testid="map-legend" data-open={isOpen}>
  <!-- Zelfde bouw als de lagen-knop van MapOverlayStrip (icoon · label · chevron), zodat de twee
       kaart-knoppen als broer en zus lezen — dat is wat "als de lagen-knop" betekent. -->
  <button type="button" class="mlg__toggle" aria-expanded={isOpen} data-testid="map-legend-toggle"
          title={t(isOpen ? 'mapLegend.hide' : 'mapLegend.show')}
          onclick={() => (isOpen = !isOpen)}>
    <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M8 6h13M8 12h13M8 18h13"/><path d="M3 6h.01M3 12h.01M3 18h.01"/></svg>
    <span class="mlg__title">{heading}</span>
    <!-- Het aantal rijen staat er in cijfers bij, zodat de ingeklapte knop al iets zegt. -->
    <span class="mlg__badge">{rowCount}</span>
    <svg class="mlg__chev" class:mlg__chev--open={isOpen} viewBox="0 0 24 24" width="12" height="12" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" aria-hidden="true"><path d="m6 9 6 6 6-6"/></svg>
  </button>

  {#if isOpen}
    <div class="mlg__body lux-scroll" data-testid="map-legend-body">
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
    </div>
  {/if}
</div>

<style>
  /* PLAATS. Boven-links van de KAART, niet van het venster: vanaf lg zweven de twee rails over de
     kaart, dus de legenda begint waar de linkerrail eindigt (--lux-dock-left-clear, het getal dat
     de skeleton-unit voor precies dit doel benoemde) en onder de kop + de tijdstrip
     (--lux-header-offset). Daaronder stapelt de app en staat de kaart vrijwel vol met panelen; daar
     valt de legenda terug op de vensterrand, net als de lagen-knop van MapOverlayStrip.
     z-index blijft binnen de kaart-host (die zelf z-0 is): de legenda dekt de kaart af, nooit een rail. */
  .mlg {
    position: absolute;
    top: var(--lux-header-offset);
    left: var(--lux-space-3);
    z-index: 15;
    width: 264px;
    max-width: calc(100vw - 2 * var(--lux-space-3));
    display: flex;
    flex-direction: column;
    gap: var(--lux-space-1);
  }
  @media (min-width: 1024px) { .mlg { left: var(--lux-dock-left-clear); } }

  /* De knop: het origineel schrijft LEGENDA in zijn blokletter-titelface, dus die nemen we over
     (grondregel 1 — fonts en kleuren overnemen). Verder exact de maatvoering van .ovl-toggle. */
  .mlg__toggle {
    display: flex; align-items: center; gap: var(--lux-space-2);
    width: 100%; padding: var(--lux-space-1_5) var(--lux-space-2);
    border: 1px solid var(--lux-border); border-radius: var(--lux-radius-sm);
    background: color-mix(in srgb, var(--lux-surface) 92%, transparent);
    backdrop-filter: blur(8px);
    color: var(--lux-text);
    cursor: pointer;
    text-align: left;
  }
  .mlg__toggle:hover { border-color: var(--lux-accent-border); color: var(--lux-accent-strong); }
  .mlg__toggle:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 2px; }
  .mlg__title { font-family: var(--lux-font-display); font-size: var(--lux-text-sm); letter-spacing: 0.04em; }
  .mlg__badge {
    display: inline-grid; place-items: center; min-width: 20px; height: 18px; padding: 0 var(--lux-space-1);
    border-radius: var(--lux-radius-full); background: var(--lux-surface-2); border: 1px solid var(--lux-border);
    font-size: var(--lux-text-xs); font-weight: 700; color: var(--lux-text-muted);
  }
  .mlg__chev { margin-left: auto; transition: transform var(--lux-transition); }
  .mlg__chev--open { transform: rotate(180deg); }

  .mlg__body {
    display: flex; flex-direction: column; gap: var(--lux-space-2);
    /* Begrensd zodat het uitgeklapte paneel niet tot onderaan doorloopt en de lagen-knop
       (MapOverlayStrip, linksonder) niet raakt op een normaal venster. */
    max-height: min(40vh, 340px); overflow-y: auto;
    padding: var(--lux-space-2);
    border: 1px solid var(--lux-border); border-radius: var(--lux-radius-md);
    background: color-mix(in srgb, var(--lux-surface) 92%, transparent);
    backdrop-filter: blur(8px);
  }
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
