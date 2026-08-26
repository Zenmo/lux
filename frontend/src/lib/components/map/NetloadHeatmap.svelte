<script lang="ts">
  /**
   * NETBELASTING HEATMAP — 12 maanden x 24 uur, de plaat achter Energie > Netbelasting > Heatmap
   * (origineel: chrome_7bw5vvwDC5.png "Max waarde", chrome_qmJXWmlNVE.png "Netcapaciteit",
   * chrome_VgpVcDE14k.png "5 kW huis").
   *
   * Alle rekenkunde en de kleurramp zitten in `../netloadHeatmap.ts` — dat is een exacte port van
   * `f_makeHeatmapTrafo` / `f_heatmapColorTrafo` uit de AnyLogic-bron, met de vindplaatsen erboven. Deze
   * component doet alleen de opmaak, de drie eerlijkheidsregels eronder en de legenda.
   *
   * WAT ER GEMETEN IS (26 jul, engine `zero-headless-phase2`, verificatie in de returntekst van unit R4):
   *   • de kleurport geeft #00007f / #0000ff / #00d32b op exact de t-waarden waar de drie screenshots die
   *     kleuren laten zien — pixels en broncode bevestigen elkaar;
   *   • de 12x24-opbouw verbruikt 35.040 van de 35.040 kwartieren, vult 288/288 vakjes en haar uitersten
   *     zijn tot zes decimalen gelijk aan `netLoad.peakDelivery_kW` / `peakFeedin_kW`.
   *
   * KLEURENBLIND (staande regel, Auke). De GROOTTE zit in de lichtheid — wit is niets, verzadigd is vol — en
   * lichtheid is geen kleurkanaal, dus die helft is veilig. Het TEKEN zat in het origineel alleen in de
   * kleurfamilie (groen/blauw tegen geel/rood), en dat is precies de rood-groenverwarring. Daarom draagt elk
   * vakje hier een '+' (afname) of '-' (teruglevering), staat het teken in woorden in de tooltip, en noemt de
   * legenda per band haar woorden én haar kW-bereik. Op de gemeten payload zijn 12 van de 288 vakjes afname
   * tegen 276 teruglevering, dus dat teken is echt onderscheidend en geen versiering.
   *
   * Nederlandse teksten staan hier hardcoded, net als in NotBuiltYet en de rest van deze ronde: de
   * locale-tabellen zijn vannacht van de openstaande vertaal-PR's (#42 / #50 / #53) en blijven ongemoeid.
   */
  import ChartPanel from '../output/ChartPanel.svelte'
  import {
    HEAT_SCALES, heatMonths, monthHourPeakGrid, heatScaleRef, heatBandsPresent, netloadHeatmapOption,
    fmtCompact, heatCellTextFits, type HeatScaleId, type HeatNetLoad, type HeatCellText,
  } from '../../netloadHeatmap.js'
  import { t, tf } from '../../i18n/labels.js'

  let {
    /** De chronologische kwartierreeks over het jaar, kW. `/results.yearBalance_kW` voor het hele gebied. */
    series_kW = null,
    /** `/results.timeParameters.timeStep_h`; 0,25 als hij ontbreekt. */
    timeStep_h = 0.25,
    /** `/results.netLoad` — levert de schaalgrenzen voor "Max waarde" en "Netcapaciteit". */
    netLoad = null,
    /** Welke van de drie pillen aan staat. De ResultsPanel bezit die knoppen al, vandaar een prop. */
    scale = 'max',
    /** true = deze component tekent de drie pillen zelf (voor plekken zonder eigen keuzebalk). */
    pills = false,
    /** Wat er in de kop staat waar het origineel "Je bekijkt nu naar resultaten van: …" zet. */
    scopeLabel = '',
    height = 340,
  }: {
    series_kW?: number[] | null
    timeStep_h?: number
    netLoad?: HeatNetLoad | null
    scale?: HeatScaleId
    pills?: boolean
    scopeLabel?: string
    height?: number
  } = $props()

  /** Alleen relevant als `pills` waar is; anders stuurt de ouder via `scale`. */
  let ownScale = $state<HeatScaleId>('max')
  const activeScale = $derived<HeatScaleId>(pills ? ownScale : scale)

  /** Teken of hele waarde in de vakjes. Standaard het teken: 288 getallen tegelijk leest niemand. */
  let cellText = $state<HeatCellText>('sign')

  /** Breedte van het paneel, om te weten of er nog tekst in een vakje past. */
  let wrapEl = $state<HTMLDivElement | undefined>(undefined)
  let widthPx = $state(560)
  $effect(() => {
    const el = wrapEl
    if (!el) return
    const read = () => { widthPx = el.clientWidth || 560 }
    read()
    let ro: ResizeObserver | undefined
    try { ro = new ResizeObserver(read); ro.observe(el) } catch { /* geen RO: de beginmeting staat */ }
    window.addEventListener('resize', read)
    return () => { ro?.disconnect(); window.removeEventListener('resize', read) }
  })

  const hasSeries = $derived(Array.isArray(series_kW) && series_kW.length > 0)
  const grid = $derived(hasSeries ? monthHourPeakGrid(series_kW, timeStep_h) : null)
  const ref = $derived(heatScaleRef(activeScale, netLoad, grid))
  const bands = $derived(heatBandsPresent(grid, ref.ref_kW))
  const canDraw = $derived(grid != null && ref.ref_kW != null)
  /** Past de waarde nog in een vakje bij deze breedte? Zelfde regel als de optiebouwer gebruikt. */
  const valuesFit = $derived(heatCellTextFits(widthPx, 'value'))

  const coverage = $derived(grid
    ? tf('heat.samples', { used: grid.samplesUsed.toLocaleString('nl-NL'), expected: grid.samplesExpected.toLocaleString('nl-NL') })
    : '')

  function cellWhere(c: { month: number; hour: number } | null): string {
    return c ? tf('heat.tooltipWhen', { month: heatMonths()[c.month].toLowerCase(), from: c.hour, to: (c.hour + 1) % 24 }) : '—'
  }
</script>

<div class="hm" bind:this={wrapEl} data-testid="netload-heatmap">
  {#if scopeLabel}
    <p class="hm__scope">{t('heat.viewing')} <b>{scopeLabel}</b></p>
  {/if}

  {#if pills}
    <!-- De drie pillen van het origineel. Alleen getekend waar de ouder geen eigen keuzebalk heeft; de
         actieve pil is een gevuld vlak MET een vinkje, zodat de keuze niet alleen in de kleur zit. -->
    <div class="hm__pills" role="group" aria-label={t('heat.scaleGroup')}>
      {#each HEAT_SCALES as s (s.id)}
        <button type="button" class="hm__pill" class:hm__pill--on={ownScale === s.id}
                aria-pressed={ownScale === s.id} onclick={() => (ownScale = s.id)}>
          {#if ownScale === s.id}
            <svg viewBox="0 0 24 24" width="12" height="12" fill="none" stroke="currentColor" stroke-width="3"
                 stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M20 6 9 17l-5-5" /></svg>
          {/if}
          {t(s.labelKey)}
        </button>
      {/each}
    </div>
  {/if}

  {#if !hasSeries}
    <!-- Huisregel: nooit een verzonnen getal. Zonder reeks geen raster, maar deze regel. -->
    <p class="hm__blocked" data-testid="netload-heatmap-nodata">
      {t('heat.blockedTitle')}
      {tf('heat.blockedNote', { field: '/results.yearBalance_kW' })}
    </p>
  {:else if ref.blocked}
    <p class="hm__blocked" data-testid="netload-heatmap-noscale">{ref.blocked}</p>
  {:else if canDraw && grid}
    <div class="hm__toolbar">
      <p class="hm__ref">
        {ref.label}: <b>{ref.ref_kW != null ? fmtCompact(ref.ref_kW) : '—'}</b> = 100 %
        {#if !ref.known}<span class="hm__est">{t('common.estimated')}</span>{/if}
      </p>
      <!-- Nooit een dode knop: past de waarde niet in een vakje, dan staat dat er, en blijft het teken staan. -->
      <label class="hm__toggle">
        <input type="checkbox" checked={cellText === 'value'}
               onchange={(e) => (cellText = (e.currentTarget as HTMLInputElement).checked ? 'value' : 'sign')} />
        {t('heat.numbersInCells')}
        {#if cellText === 'value' && !valuesFit}
          <span class="hm__est">{t('heat.tooNarrow')}</span>
        {/if}
      </label>
    </div>

    <ChartPanel
      build={() => netloadHeatmapOption({ grid, ref, cellText, widthPx })}
      {height}
      label={`${t('results.chartTitle.netbelasting')} heatmap ${ref.label}`} />

    <!-- LEGENDA: elke band met haar woorden EN haar kW-bereik, en alleen de banden die in dit raster
         daadwerkelijk voorkomen — een legenda die kleuren toont die er niet zijn, liegt. -->
    <div class="hm__legend">
      <p class="hm__legend-head">{t('heat.whatCellsMean')}</p>
      <ul class="hm__bands">
        {#each bands as b (b.sign + b.fromPct)}
          <li class="hm__band">
            <span class="hm__swatch" style="background:{b.color}" aria-hidden="true"></span>
            <span class="hm__band-sign" aria-hidden="true">{b.sign === 'feedin' ? '-' : '+'}</span>
            <span class="hm__band-words">{b.words}</span>
            <span class="hm__band-range">{b.range}</span>
          </li>
        {/each}
      </ul>
      <p class="hm__legend-foot">
        {tf('heat.signNote', { plus: '+', minus: '-' })}
        {tf('heat.colourNote', { toggle: t('heat.numbersInCells') })}
      </p>
    </div>

    <div class="hm__facts">
      <p>
        {t('heat.strongestFeedin')} <b>{grid.peakFeedin ? fmtCompact(Math.abs(grid.peakFeedin.value_kW)) : '—'}</b>
        ({cellWhere(grid.peakFeedin)}) · {t('heat.strongestOfftake')}
        <b>{grid.peakDelivery ? fmtCompact(grid.peakDelivery.value_kW) : '—'}</b>
        ({cellWhere(grid.peakDelivery)}).
      </p>
      <p>{ref.provenance}</p>
      <!-- De ene afwijking van het origineel, en ze staat op het scherm in plaats van in een commentaarregel. -->
      <p>
        {tf('heat.methodNote', { strongest: t('heat.strongestQuarter'), field: coverage, single: t('heat.single'), results: '/results' })}
      </p>
    </div>
  {/if}
</div>

<style>
  .hm { width: 100%; }
  .hm__scope { margin: 0 0 .5rem; font-size: var(--lux-text-sm); color: var(--lux-text); text-align: center; }

  .hm__pills { display: flex; flex-wrap: wrap; gap: .375rem; justify-content: center; margin-bottom: .5rem; }
  .hm__pill {
    display: inline-flex; align-items: center; gap: .3rem;
    padding: .25rem .625rem; border-radius: 999px;
    border: 1px solid var(--lux-border); background: var(--lux-surface);
    color: var(--lux-text); font-size: var(--lux-text-xs); line-height: 1.4; cursor: pointer;
  }
  .hm__pill:hover { border-color: var(--lux-border-strong); }
  /* De actieve pil is te herkennen aan het vinkje en het vette woord, niet aan de kleur alleen. */
  .hm__pill--on { background: var(--lux-surface-2); border-color: var(--lux-border-strong); font-weight: 700; }

  .hm__toolbar {
    display: flex; flex-wrap: wrap; align-items: baseline; justify-content: space-between; gap: .5rem;
    margin-bottom: .25rem;
  }
  .hm__ref { margin: 0; font-size: var(--lux-text-xs); color: var(--lux-text); }
  /* "geschat" is een woord, niet een tint — zo blijft de onzekerheid leesbaar zonder kleur. */
  .hm__est {
    /* House corner shape (A-35, top-right square) — a real bordered box, so it follows the rule. */
    margin-left: .3rem; padding: 0 .3rem; border: 1px dashed var(--lux-border-strong);
    border-radius: .25rem 0 .25rem .25rem;
    font-size: var(--lux-text-xs);
  }
  .hm__toggle {
    display: inline-flex; align-items: center; gap: .3rem;
    font-size: var(--lux-text-xs); color: var(--lux-text-faint); cursor: pointer;
  }

  .hm__blocked {
    /* House corner shape (A-35, top-right square) — a real bordered panel, so it follows the rule. */
    margin: 0; padding: .75rem; border: 1px dashed var(--lux-border-strong);
    border-radius: .375rem 0 .375rem .375rem;
    font-size: var(--lux-text-sm); color: var(--lux-text);
  }

  .hm__legend { margin-top: .5rem; }
  .hm__legend-head {
    margin: 0 0 .25rem; font-size: var(--lux-text-xs); font-weight: 700; color: var(--lux-text);
  }
  .hm__bands { margin: 0; padding: 0; list-style: none; display: grid; gap: .125rem .75rem; }
  @media (min-width: 30rem) { .hm__bands { grid-template-columns: 1fr 1fr; } }
  .hm__band {
    display: grid; grid-template-columns: .875rem .75rem 1fr auto; align-items: center; gap: .375rem;
    font-size: var(--lux-text-xs); color: var(--lux-text);
  }
  /* corner-audit: exempt — band legend swatch, 14x14px. Same family as the map legend swatches: at a
     3px radius the house notch (A-35) reads as a rendering fault, and the bands must look identical
     to each other so the +/- sign and the words stay the carriers. */
  .hm__swatch {
    width: .875rem; height: .875rem; border-radius: .1875rem; border: 1px solid var(--lux-border-strong);
  }
  .hm__band-sign { font-weight: 700; text-align: center; }
  .hm__band-words { color: var(--lux-text); }
  .hm__band-range { color: var(--lux-text-faint); font-variant-numeric: tabular-nums; }
  .hm__legend-foot { margin: .375rem 0 0; font-size: var(--lux-text-xs); color: var(--lux-text-faint); }

  .hm__facts { margin-top: .5rem; display: grid; gap: .25rem; }
  .hm__facts p { margin: 0; font-size: var(--lux-text-xs); color: var(--lux-text-faint); }
</style>
