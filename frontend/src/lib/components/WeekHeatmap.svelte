<script lang="ts">
  /**
   * WEEK-HEATMAP — 7 dagen x 24 uur, de plaat per AANSLUITING achter Energie > Netbelasting > Bekijk heatmap.
   *
   * De jaarplaat (`NetloadHeatmap.svelte`, 12 maanden x 24 uur) vraagt een chronologische reeks over het hele
   * jaar, en die serveert de engine alleen voor het hele gebied. Per aansluiting levert `/scope` twee
   * weekslices — `summerWeek` en `winterWeek` — van elk 672 kwartieren in TIJDSVOLGORDE, maandag eerst
   * (RapidRunSerializer r.572-579). 672 = 7 x 24 x 4, dus dag en uur van elk kwartier zijn af te lezen: deze
   * plaat is dezelfde meting, anders ingedeeld, en niet een schatting.
   *
   * Alle rekenkunde, de kleurramp en de legenda-banden komen uit `../netloadHeatmap.ts` — dezelfde functies
   * die de jaarplaat gebruikt, zodat de twee platen kleur voor kleur één familie zijn.
   *
   * KLEURENBLIND (staande regel). De GROOTTE zit in de lichtheid — wit is niets, verzadigd is vol — en
   * lichtheid is geen kleurkanaal. Het TEKEN zit in het origineel alleen in de kleurfamilie (groen/blauw tegen
   * geel/rood), en dat is precies de rood-groenverwarring. Daarom draagt elk vakje een '+' (afname) of '-'
   * (teruglevering) zodra het breed genoeg is, staat het teken in woorden in de tooltip, en noemt de legenda
   * per band haar woorden én haar kW-bereik.
   */
  import ChartPanel from './ChartPanel.svelte'
  import {
    weekHourPeakGrid, weekHeatmapOption, heatScaleRef, heatBandsPresent, heatWeekDays,
    fmtCompact, heatCellTextFits, HEAT_WEEK_GRID_LEFT,
    type HeatScaleId, type HeatNetLoad, type HeatCellText,
  } from '../netloadHeatmap.js'
  import { t, tf } from '../i18n/labels.js'
  import { langState } from '../i18n/lang.svelte'

  let {
    /** `/scope.summerWeek.consumption_kW` (of winterWeek) — 672 kwartieren, maandag eerst. */
    consumption_kW = null,
    /** `/scope.summerWeek.production_kW` (of winterWeek) — dezelfde 672 kwartieren. */
    production_kW = null,
    /** `/results.timeParameters.timeStep_h`; 0,25 als hij ontbreekt. */
    timeStep_h = 0.25,
    /** `/scope.netLoad` van DEZE aansluiting — levert de schaalgrenzen voor "Max waarde" en "Netcapaciteit". */
    netLoad = null,
    /** Welke van de drie schalen aan staat. De ouder bezit die keuze, zodat beide weken dezelfde schaal delen. */
    scale = 'max',
    /** Wat er in de kop staat: welke week en van welke aansluiting deze plaat is. */
    scopeLabel = '',
    height = 260,
  }: {
    consumption_kW?: number[] | null
    production_kW?: number[] | null
    timeStep_h?: number
    netLoad?: HeatNetLoad | null
    scale?: HeatScaleId
    scopeLabel?: string
    height?: number
  } = $props()

  // --- Local bilingual strings, pending promotion into lib/i18n/labels.ts --------------------------------------
  // These belong in the shared string table like every other text; they live here because that table is edited
  // by a separate step. `tl()` mirrors `t()` exactly: nl / en columns, and the `key` switch position returns the
  // row name, so a key-mode screenshot still announces which row a caption is.
  const LOCAL_TEXT = {
    'heatWeek.noSeries': {
      nl: 'Deze week heeft geen kwartierreeks in de payload, en zonder die reeks is er geen raster te vullen. Er wordt geen getal verzonnen.',
      en: 'This week has no quarter-hour series in the payload, and without that series there is no grid to fill. No number is invented.',
    },
    // The English of `methodNote` says IMPORT where the Dutch says AFNAME, in step with `common.offtake`
    // in labels.ts: the team read "offtake" on screen and did not recognise the word, so every English
    // cell whose Dutch is "afname" moved to "import" — Dutch untouched, key names untouched. This is the
    // CONNECTION-level quantity (what one grid connection draws off the grid, the counterpart of
    // teruglevering/feed-in), NOT the area-boundary KPI that is also called Import. Two different numbers
    // sharing one English word on purpose; never merge or deduplicate them.
    'heatWeek.methodNote': {
      nl: 'Een vakje is het sterkste kwartier in dat dag-uur-vak ({field}). Netto = verbruik min productie, dus {plus} is afname van het net en {minus} teruglevering. De week komt in tijdsvolgorde uit de engine, maandag eerst — dag en uur zijn afgelezen, niet geschat.',
      en: 'A cell is the strongest quarter-hour in that day-hour box ({field}). Net = consumption minus production, so {plus} is import from the grid and {minus} is feed-in. The week arrives from the engine in time order, Monday first — day and hour are read off, not estimated.',
    },
  } as const
  type LocalKey = keyof typeof LOCAL_TEXT
  function tl(key: LocalKey, vars: Readonly<Record<string, string | number>> = {}): string {
    const lang = langState.current
    if (lang === 'key') return key
    const row = LOCAL_TEXT[key]
    const text = lang === 'en' ? row.en : row.nl
    return text.replace(/\{(\w+)\}/g, (whole, name: string) =>
      Object.prototype.hasOwnProperty.call(vars, name) ? String(vars[name]) : whole)
  }

  /** Teken of hele waarde in de vakjes. Standaard het teken: 168 getallen tegelijk leest niemand. */
  let cellText = $state<HeatCellText>('sign')

  /** Breedte van het paneel, om te weten of er nog tekst in een vakje past. */
  let wrapEl = $state<HTMLDivElement | undefined>(undefined)
  let widthPx = $state(360)
  $effect(() => {
    const el = wrapEl
    if (!el) return
    const read = () => { widthPx = el.clientWidth || 360 }
    read()
    let ro: ResizeObserver | undefined
    try { ro = new ResizeObserver(read); ro.observe(el) } catch { /* geen RO: de beginmeting staat */ }
    window.addEventListener('resize', read)
    return () => { ro?.disconnect(); window.removeEventListener('resize', read) }
  })

  const hasSeries = $derived(
    (Array.isArray(consumption_kW) && consumption_kW.length > 0)
    || (Array.isArray(production_kW) && production_kW.length > 0))
  const grid = $derived(hasSeries ? weekHourPeakGrid(consumption_kW, production_kW, timeStep_h) : null)
  const ref = $derived(heatScaleRef(scale, netLoad, grid))
  const bands = $derived(heatBandsPresent(grid, ref.ref_kW))
  const canDraw = $derived(grid != null && ref.ref_kW != null)
  /** Past de waarde nog in een vakje bij deze breedte? Zelfde regel als de optiebouwer gebruikt. */
  const valuesFit = $derived(heatCellTextFits(widthPx, 'value', HEAT_WEEK_GRID_LEFT))

  const coverage = $derived(grid
    ? tf('heat.samples', {
      used: grid.samplesUsed.toLocaleString('nl-NL'),
      expected: grid.samplesExpected.toLocaleString('nl-NL'),
    })
    : '')

  function cellWhere(c: { month: number; hour: number } | null): string {
    return c ? tf('heat.tooltipWhen', { month: heatWeekDays()[c.month], from: c.hour, to: (c.hour + 1) % 24 }) : '—'
  }
</script>

<div class="wh" bind:this={wrapEl} data-testid="week-heatmap">
  {#if scopeLabel}
    <p class="wh__scope">{t('heat.viewing')} <b>{scopeLabel}</b></p>
  {/if}

  {#if !hasSeries}
    <!-- Huisregel: nooit een verzonnen getal. Zonder reeks geen raster, maar deze regel. -->
    <p class="wh__blocked" data-testid="week-heatmap-nodata">{tl('heatWeek.noSeries')}</p>
  {:else if ref.blocked}
    <p class="wh__blocked" data-testid="week-heatmap-noscale">{ref.blocked}</p>
  {:else if canDraw && grid}
    <div class="wh__toolbar">
      <p class="wh__ref">
        {ref.label}: <b>{ref.ref_kW != null ? fmtCompact(ref.ref_kW) : '—'}</b> = 100 %
        {#if !ref.known}<span class="wh__est">{t('common.estimated')}</span>{/if}
      </p>
      <!-- Nooit een dode knop: past de waarde niet in een vakje, dan staat dat er, en blijft het teken staan. -->
      <label class="wh__toggle">
        <input type="checkbox" checked={cellText === 'value'}
               onchange={(e) => (cellText = (e.currentTarget as HTMLInputElement).checked ? 'value' : 'sign')} />
        {t('heat.numbersInCells')}
        {#if cellText === 'value' && !valuesFit}
          <span class="wh__est">{t('heat.tooNarrow')}</span>
        {/if}
      </label>
    </div>

    <ChartPanel
      build={() => weekHeatmapOption({ grid, ref, cellText, widthPx })}
      {height}
      label={`${t('results.chartTitle.netbelasting')} heatmap ${scopeLabel} ${ref.label}`} />

    <!-- LEGENDA: elke band met haar woorden EN haar kW-bereik, en alleen de banden die in dit raster
         daadwerkelijk voorkomen — een legenda die kleuren toont die er niet zijn, liegt. -->
    <div class="wh__legend">
      <p class="wh__legend-head">{t('heat.whatCellsMean')}</p>
      <ul class="wh__bands">
        {#each bands as b (b.sign + b.fromPct)}
          <li class="wh__band">
            <span class="wh__swatch" style="background:{b.color}" aria-hidden="true"></span>
            <span class="wh__band-sign" aria-hidden="true">{b.sign === 'feedin' ? '-' : '+'}</span>
            <span class="wh__band-words">{b.words}</span>
            <span class="wh__band-range">{b.range}</span>
          </li>
        {/each}
      </ul>
      <p class="wh__legend-foot">
        {tf('heat.signNote', { plus: '+', minus: '-' })}
        {tf('heat.colourNote', { toggle: t('heat.numbersInCells') })}
      </p>
    </div>

    <div class="wh__facts">
      <p>
        {t('heat.strongestFeedin')} <b>{grid.peakFeedin ? fmtCompact(Math.abs(grid.peakFeedin.value_kW)) : '—'}</b>
        ({cellWhere(grid.peakFeedin)}) · {t('heat.strongestOfftake')}
        <b>{grid.peakDelivery ? fmtCompact(grid.peakDelivery.value_kW) : '—'}</b>
        ({cellWhere(grid.peakDelivery)}).
      </p>
      <p>{ref.provenance}</p>
      <p>{tl('heatWeek.methodNote', { field: coverage, plus: '+', minus: '-' })}</p>
    </div>
  {/if}
</div>

<style>
  .wh { width: 100%; min-width: 0; }
  .wh__scope { margin: 0 0 .5rem; font-size: var(--lux-text-sm); color: var(--lux-text); text-align: center; }

  .wh__toolbar {
    display: flex; flex-wrap: wrap; align-items: baseline; justify-content: space-between; gap: .5rem;
    margin-bottom: .25rem;
  }
  .wh__ref { margin: 0; font-size: var(--lux-text-xs); color: var(--lux-text); }
  /* "geschat" is een woord, niet een tint — zo blijft de onzekerheid leesbaar zonder kleur. */
  .wh__est {
    margin-left: .3rem; padding: 0 .3rem; border: 1px dashed var(--lux-border-strong);
    border-radius: .25rem;
    font-size: var(--lux-text-xs);
  }
  .wh__toggle {
    display: inline-flex; align-items: center; gap: .3rem;
    font-size: var(--lux-text-xs); color: var(--lux-text-faint); cursor: pointer;
  }

  .wh__blocked {
    margin: 0; padding: .75rem; border: 1px dashed var(--lux-border-strong);
    border-radius: .375rem;
    font-size: var(--lux-text-sm); color: var(--lux-text);
  }

  .wh__legend { margin-top: .5rem; }
  .wh__legend-head {
    margin: 0 0 .25rem; font-size: var(--lux-text-xs); font-weight: 700; color: var(--lux-text);
  }
  .wh__bands { margin: 0; padding: 0; list-style: none; display: grid; gap: .125rem .75rem; }
  .wh__band {
    display: grid; grid-template-columns: .875rem .75rem 1fr auto; align-items: center; gap: .375rem;
    font-size: var(--lux-text-xs); color: var(--lux-text);
  }
  /* Band legend swatch, 14x14px. All bands must look identical to each other, so the +/- sign and
     the words stay the carriers of the meaning. */
  .wh__swatch {
    width: .875rem; height: .875rem; border-radius: .1875rem; border: 1px solid var(--lux-border-strong);
  }
  .wh__band-sign { font-weight: 700; text-align: center; }
  .wh__band-words { color: var(--lux-text); }
  .wh__band-range { color: var(--lux-text-faint); font-variant-numeric: tabular-nums; }
  .wh__legend-foot { margin: .375rem 0 0; font-size: var(--lux-text-xs); color: var(--lux-text-faint); }

  .wh__facts { margin-top: .5rem; display: grid; gap: .25rem; }
  .wh__facts p { margin: 0; font-size: var(--lux-text-xs); color: var(--lux-text-faint); }
</style>
