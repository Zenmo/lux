<script>
  // ── DE LIVE-GRAFIEK: HET DOORGEREKENDE JAAR, AFGESPEELD ──────────────────────────────────────────
  // Het origineel (AnyLogic) laat een grafiek meelopen terwijl de simulatie draait. Die simulatie is
  // hier al gelopen: de engine rekent het hele jaar in één keer door (35.040 kwartieren, één payload)
  // en levert geen klok, geen voortgang en geen tijdstempels. Wat hier meeloopt is dus een CURSOR over
  // een jaar dat al berekend is — afspelen, niet rekenen. LiveSimControls zegt dat in woorden, in
  // beide talen, onder de bediening.
  //
  // DEZELFDE KLOK ALS DE ZON. De cursor is `sunClock.hour` uit lib/map/sunClock.svelte.js — precies het
  // getal waar de kaart haar licht op zet. Er is geen tweede cursor en geen synchronisatiecode: de
  // markering in deze grafiek en de zon op de kaart staan per constructie op hetzelfde moment.
  //
  // WAAROM DIT NIET MAG WERKEN ZOALS ChartPanel. ChartPanel doet `setOption(build(), true)` — een VOLLE
  // vervanging. Dat is goed voor een grafiek die op een klik verandert en fout bij tien keer per
  // seconde. Op 27 juli liet precies zo'n klok-effect de kaart elf keer per seconde haar ondergrond
  // herbouwen; dat is de flikker die Auke meldde. Daarom hier:
  //   · ECharts wordt ÉÉN keer geïnitialiseerd (onMount, met dezelfde uitgestelde-breedte-lus als
  //     ChartPanel: setTimeout, niet requestAnimationFrame — die vuurt niet in een tabblad op de
  //     achtergrond, setTimeout wel);
  //   · elke tik is een MERGE: `setOption(patch, { lazyUpdate: true, silent: true })`, nooit notMerge;
  //   · `animation: false`, anders animeert ECharts elke tik ook nog eens;
  //   · de VOLLE optie (kleuren, assen, teksten) wordt alleen herbouwd als het thema of de taal wisselt.
  //
  // DE HELPERS ZIJN HIER GEDUPLICEERD, met opzet. axisBase() / tooltipBase() / chartTextStyle() staan
  // in lib/charts.ts en zijn daar niet geëxporteerd; charts.ts is deze ronde van een andere sessie, dus
  // dit bestand kopieert de drie kleine helpers in plaats van dat bestand open te breken. Ze zijn
  // regel-voor-regel gelijk aan het origineel; wijkt er ooit iets af, dan is charts.ts de baas.
  import * as echarts from 'echarts'
  import { onMount, untrack } from 'svelte'
  import { themeState } from '../theme.svelte.js'
  import { cssVar } from '../format.js'
  import { t, getLang } from '../i18n/labels'
  import { monthsShort } from '../charts'
  import { sunClock } from '../map/sunClock.svelte.js'
  import { HOURS_IN_YEAR, momentOf, formatMoment } from '../map/solar.js'

  /**
   * @type {{
   *   yearBalance_kW?: number[] | null,
   *   timeStep_h?: number,
   *   summerWeek?: { production_kW?: number[] | null, consumption_kW?: number[] | null } | null,
   *   winterWeek?: { production_kW?: number[] | null, consumption_kW?: number[] | null } | null,
   *   height?: number,
   * }}
   *
   * De twee weekvormen laten `null` toe omdat de serializer dat ook doet (WeekSlice in charts.ts:
   * `number[] | null | undefined`); zonder dat zou het aanroepende paneel niet type-checken. Alle
   * lezers hieronder gaan door `|| []`, dus null en ontbreken zijn hetzelfde geval.
   */
  let {
    yearBalance_kW = undefined,
    timeStep_h = 0.25,
    summerWeek = null,
    winterWeek = null,
    height = 300,
  } = $props()

  // ── De vier vensters ─────────────────────────────────────────────────────────────────────────────
  // `grow` = de as staat vast op het hele jaar en de lijn wordt alleen tot de cursor getekend, dus hij
  // groeit door het jaar heen. Dat is de stand die op het origineel lijkt, en de standaardstand.
  // De andere drie zijn een meeschuivend venster dat op de cursor eindigt.
  const SPAN_H = { grow: HOURS_IN_YEAR, day: 24, week: 168, month: 720 }
  // Emmergrootte per venster, in bronpunten. VAST per stand, nooit meebewegend met hoeveel er al
  // getekend is: een emmer die onderweg van maat verandert zou de al getekende lijn opnieuw
  // kwantiseren, en dat leest als flikker. Bij kwartierdata betekent dit: jaar 6 h (1.460 punten),
  // maand 0,5 h (1.440), week en dag onbewerkt (672 resp. 96).
  const BUCKET = { grow: 24, day: 1, week: 1, month: 2 }
  // As-verdeling per venster, in uren.
  const TICK_H = { grow: 730, day: 6, week: 24, month: 120 }

  const src = $derived(Array.isArray(yearBalance_kW) ? yearBalance_kW : [])
  const res = $derived(timeStep_h > 0 ? timeStep_h : 0.25)
  const hasData = $derived(src.length > 0)
  const cursor = $derived(Math.max(0, Math.min(HOURS_IN_YEAR, sunClock.hour)))
  const mode = $derived(SPAN_H[sunClock.window] ? sunClock.window : 'grow')

  // ── DE Y-AS STAAT VAST, OP HET HELE JAAR ─────────────────────────────────────────────────────────
  // Een as die per tik meeschaalt springt tien keer per seconde, en dan beweegt de grafiek terwijl de
  // data stilstaat. Dus: één schaal, uit het jaarminimum en -maximum, voor alle vier de vensters. De
  // prijs is eerlijk en staat hier: een rustige dag ziet er in het dag-venster vlak uit, want hij IS
  // vlak vergeleken met de jaarpiek.
  const yRange = $derived.by(() => {
    let lo = 0, hi = 0
    for (const v of src) {
      if (!isFinite(v)) continue
      if (v < lo) lo = v
      if (v > hi) hi = v
    }
    if (lo === 0 && hi === 0) return { min: -1, max: 1 }
    const pad = (hi - lo) * 0.06
    return { min: lo - pad, max: hi + pad }
  })

  // ── WAAR DE ZOMER- EN WINTERWEEK IN HET JAAR LIGGEN — GEMETEN, NIET AANGENOMEN ───────────────────
  // De payload levert de twee weken als kale reeksen van 672 punten, ZONDER beginuur. `timeParameters`
  // bevat alleen timeStep_h / runStartTime_h / runEndTime_h / steps, dus het beginuur staat er niet in,
  // en peakWeekStartIndex() uit charts.ts is de verkeerde sleutel: die zoekt de PIEKweek (rond het
  // jaarextreem, dat is wat het batterijblok gebruikt), terwijl deze twee reeksen uit de VASTE zomer-
  // en winterweek-accumulatoren van de engine komen (J_TimeVariables.isSummerWeek: een weeknummer uit
  // de projectconfiguratie).
  //
  // Wat wel kan: het beginuur uit de data zelf terugmeten. De jaarbalans is verbruik − productie, dus
  // de week past op precies één dag-uitgelijnde plek in het jaar. Deze zoeker legt de weekreeks op elke
  // dagpositie en houdt de plek met het kleinste maximumverschil over; alleen onder TOL telt hij als
  // gevonden. Gemeten op beide meegeleverde datasets: zomer begint op uur 3144, winter op uur 8352,
  // met een maximaal verschil van 2,4e-11 kW (bedrijventerrein) en 0,0 kW (woonwijk). Vindt hij niets
  // onder de drempel, dan worden de twee weekreeksen gewoon NIET getekend — nooit een gegokte plek.
  const TOL_KW = 1e-6

  function weekStartHour(bal, step, week) {
    const prod = week?.production_kW || []
    const cons = week?.consumption_kW || []
    const n = Math.min(prod.length, cons.length)
    const perDay = Math.round(24 / step)
    if (n < 8 || perDay < 1 || bal.length < n) return null
    const net = new Array(n)
    for (let i = 0; i < n; i++) net[i] = cons[i] - prod[i]
    let bestOff = -1, bestErr = Infinity
    for (let off = 0; off + n <= bal.length; off += perDay) {
      let err = 0
      for (let i = 0; i < n; i += 4) {
        const d = Math.abs(bal[off + i] - net[i])
        if (d > err) { err = d; if (err >= bestErr) break }
      }
      if (err < bestErr) { bestErr = err; bestOff = off }
    }
    if (bestOff < 0 || bestErr > TOL_KW) return null
    // De zoeker keek elk vierde punt; de kandidaat wordt hier op ALLE punten nagerekend.
    for (let i = 0; i < n; i++) {
      if (Math.abs(bal[bestOff + i] - net[i]) > TOL_KW) return null
    }
    return bestOff * step
  }

  const weekStarts = $derived.by(() => ({
    summer: weekStartHour(src, res, summerWeek),
    winter: weekStartHour(src, res, winterWeek),
  }))

  /** De week waar de cursor IN staat, of null. Buiten die twee weken tekent de grafiek alleen de balans. */
  const activeWeek = $derived.by(() => {
    const s = weekStarts.summer
    if (s != null && cursor >= s && cursor < s + 168) return { start: s, slice: summerWeek }
    const w = weekStarts.winter
    if (w != null && cursor >= w && cursor < w + 168) return { start: w, slice: winterWeek }
    return null
  })

  /** Het zichtbare venster: [lo, hi] op de x-as; getekend wordt er tot en met de cursor. */
  const view = $derived.by(() => {
    const span = SPAN_H[mode]
    if (mode === 'grow') return { lo: 0, hi: HOURS_IN_YEAR }
    const lo = Math.max(0, Math.min(cursor - span, HOURS_IN_YEAR - span))
    return { lo, hi: lo + span }
  })

  /** De rechterrand van wat getekend mag worden: nooit voorbij de cursor. */
  const drawTo = $derived(Math.min(view.hi, cursor))

  /**
   * De nettobalans over het zichtbare stuk, per emmer teruggebracht tot de waarde met de GROOTSTE
   * absolute waarde — zo overleeft het teken-extreem de verdunning, precies zoals yearBalanceOption
   * het in charts.ts doet (daar 3 h-emmers over het hele jaar).
   */
  const balancePairs = $derived.by(() => {
    if (!hasData) return []
    const from = Math.max(0, Math.floor(view.lo / res))
    const to = Math.min(src.length, Math.floor(drawTo / res) + 1)
    const bucket = BUCKET[mode]
    const out = []
    for (let i = from; i < to; i += bucket) {
      let peak = 0, seen = false
      const end = Math.min(i + bucket, to)
      for (let j = i; j < end; j++) {
        const v = src[j]
        if (!isFinite(v)) continue
        if (!seen || Math.abs(v) > Math.abs(peak)) { peak = v; seen = true }
      }
      if (seen) out.push([i * res, peak])
    }
    return out
  })

  /** De waarde onder de cursor — het bolletje op de markeerlijn. */
  const cursorValue = $derived.by(() => {
    if (!hasData) return 0
    const i = Math.max(0, Math.min(src.length - 1, Math.floor(cursor / res)))
    return isFinite(src[i]) ? src[i] : 0
  })

  /** Eén weekreeks, geknipt op het zichtbare venster en op de cursor. */
  function weekPairs(arr) {
    const a = arr || []
    const w = activeWeek
    if (!w || !a.length) return []
    const wres = 168 / a.length
    const out = []
    for (let i = 0; i < a.length; i++) {
      const x = w.start + i * wres
      if (x < view.lo || x > drawTo) continue
      if (isFinite(a[i])) out.push([x, a[i]])
    }
    return out
  }
  const prodPairs = $derived(weekPairs(activeWeek?.slice?.production_kW))
  const consPairs = $derived(weekPairs(activeWeek?.slice?.consumption_kW))

  // ── De drie gekopieerde stijl-helpers uit charts.ts (zie de kop) ─────────────────────────────────
  const chartFontSize = () => parseFloat(cssVar('--lux-text-xs')) || 12
  const chartTextStyle = () => ({ fontFamily: cssVar('--lux-font-body'), fontSize: chartFontSize() })
  function axisBase() {
    const border = cssVar('--lux-border')
    const faint = cssVar('--lux-text-faint')
    return {
      axisLine: { lineStyle: { color: border } },
      axisTick: { show: false },
      axisLabel: { color: faint, fontSize: chartFontSize() },
      splitLine: { lineStyle: { color: border, opacity: 0.6 } },
    }
  }
  function tooltipBase() {
    return {
      trigger: 'axis',
      backgroundColor: cssVar('--lux-overlay'),
      borderColor: cssVar('--lux-border-strong'),
      textStyle: { color: cssVar('--lux-text'), fontSize: chartFontSize() },
      axisPointer: { type: 'line', lineStyle: { color: cssVar('--lux-border-strong') } },
    }
  }

  const pad2 = (n) => String(n).padStart(2, '0')

  /** De x-as-tekst voor deze stand: maanden in het jaar, datums in week/maand, kloktijd in de dag. */
  function labelFor(m, months) {
    return (h) => {
      if (m === 'grow') return (months[Math.round(h / 730) % 12] || '').toLowerCase()
      const mo = momentOf(h)
      if (m === 'day') return `${pad2(mo.hours)}:${pad2(mo.minutes)}`
      return `${mo.date} ${(months[mo.month] || '').toLowerCase()}`
    }
  }

  // ── De optie ─────────────────────────────────────────────────────────────────────────────────────
  // Vijf reeksen, ALTIJD alle vijf, ook als er niets in staat. Dat is geen sier maar de voorwaarde voor
  // het samenvoegen: ECharts koppelt reeksen op `id`, dus zolang de vijf ids bestaan is elke tik een
  // merge en hoeft er nooit een volle vervanging (met alle kleuren erin) overheen.
  const S_FEEDIN = 'live-feedin', S_OFFTAKE = 'live-offtake', S_NOW = 'live-now'
  const S_PROD = 'live-prod', S_CONS = 'live-cons'

  function seriesPatch() {
    return [
      { id: S_FEEDIN, data: balancePairs.map(([x, y]) => [x, Math.min(y, 0)]) },
      { id: S_OFFTAKE, data: balancePairs.map(([x, y]) => [x, Math.max(y, 0)]) },
      {
        id: S_NOW,
        data: hasData ? [[cursor, cursorValue]] : [],
        markLine: { data: [{ xAxis: cursor }] },
      },
      { id: S_PROD, data: prodPairs },
      { id: S_CONS, data: consPairs },
    ]
  }

  /** Wat er per tik verandert: de vijf reeksen plus de x-as (die schuift in drie van de vier standen). */
  const tickPatch = $derived.by(() => {
    const months = monthsShort()
    return {
      xAxis: {
        min: view.lo,
        max: view.hi,
        interval: TICK_H[mode],
        axisLabel: { formatter: labelFor(mode, months) },
      },
      series: seriesPatch(),
    }
  })

  function fullOption() {
    const green = cssVar('--dv-batt')   // onder nul = teruglevering, zoals yearBalanceOption
    const red = cssVar('--dv-cap')      // boven nul = afname
    const net = cssVar('--dv-net')      // de markeerlijn "nu"
    const prodColor = cssVar('--dv-cat-1')
    const consColor = cssVar('--dv-cat-4')
    const faint = cssVar('--lux-text-faint')
    const months = monthsShort()
    const nowName = getLang() === 'en' ? 'now' : 'nu'
    return {
      animation: false,
      textStyle: chartTextStyle(),
      grid: { left: 60, right: 16, top: 12, bottom: 28 },
      tooltip: {
        ...tooltipBase(),
        formatter: (ps) => {
          if (!ps || !ps.length) return ''
          const mo = momentOf(ps[0].value[0])
          const r = formatMoment(mo)
          let bal = 0
          const extra = []
          for (const p of ps) {
            const v = p.value && p.value[1]
            if (!isFinite(v)) continue
            if (p.seriesId === S_FEEDIN || p.seriesId === S_OFFTAKE) {
              if (Math.abs(v) > Math.abs(bal)) bal = v
            } else if (p.seriesId === S_PROD || p.seriesId === S_CONS) {
              extra.push(`${p.seriesName}: ${Math.round(v)} kW`)
            }
          }
          const dir = t(bal < 0 ? 'common.feedin' : 'common.offtake')
          return [`${r.date} ${r.time}`, `${Math.round(bal)} kW ${dir}`, ...extra].join('<br/>')
        },
      },
      xAxis: {
        type: 'value',
        min: view.lo,
        max: view.hi,
        interval: TICK_H[mode],
        ...axisBase(),
        axisLabel: { color: faint, fontSize: chartFontSize(), formatter: labelFor(mode, months) },
      },
      yAxis: {
        type: 'value', name: 'kW', min: yRange.min, max: yRange.max,
        nameTextStyle: { color: faint }, ...axisBase(),
      },
      series: [
        // Twee geklemde vlakreeksen in plaats van een visualMap (die crasht op een lijn): onder nul
        // groen, boven nul rood. De betekenis zit in de POSITIE (boven/onder nul) en in de tooltiptekst,
        // niet in de kleur alleen — dezelfde regel als in charts.ts.
        {
          id: S_FEEDIN, name: t('common.feedin'), type: 'line', showSymbol: false,
          data: balancePairs.map(([x, y]) => [x, Math.min(y, 0)]),
          lineStyle: { width: 0.6, color: green }, areaStyle: { color: green, opacity: 0.55 },
          markLine: {
            symbol: 'none', silent: true, animation: false,
            lineStyle: { color: cssVar('--lux-border-strong'), width: 1 },
            label: { show: false }, data: [{ yAxis: 0 }],
          },
        },
        {
          id: S_OFFTAKE, name: t('common.offtake'), type: 'line', showSymbol: false,
          data: balancePairs.map(([x, y]) => [x, Math.max(y, 0)]),
          lineStyle: { width: 0.6, color: red }, areaStyle: { color: red, opacity: 0.5 },
        },
        // De markering "nu": een verticale lijn op de cursor plus het bolletje met de waarde eronder.
        {
          id: S_NOW, name: nowName, type: 'line',
          data: hasData ? [[cursor, cursorValue]] : [],
          showSymbol: true, symbolSize: 7, symbol: 'circle',
          itemStyle: { color: net }, lineStyle: { width: 0 }, z: 5,
          markLine: {
            symbol: 'none', silent: true, animation: false,
            lineStyle: { color: net, width: 1.2 },
            label: { show: false }, data: [{ xAxis: cursor }],
          },
        },
        // De zomer- of winterweek, maar alleen zolang de cursor daarin staat. Productie doorgetrokken,
        // verbruik gestreept — de VORM scheidt ze, dezelfde afspraak als weekOption in charts.ts.
        {
          id: S_PROD, name: t('chart.series.production'), type: 'line', showSymbol: false,
          data: prodPairs, lineStyle: { width: 1.8, color: prodColor },
        },
        {
          id: S_CONS, name: t('chart.series.consumption'), type: 'line', showSymbol: false,
          data: consPairs, lineStyle: { width: 1.8, color: consColor, type: 'dashed' },
        },
      ],
    }
  }

  let el
  let chart
  let ready = $state(false)

  // DEBUG-HANDLE, naast window.__zeroMap / __zeroOverlay / __zeroSun / __zeroSunClock, en om dezelfde
  // reden als daar: dit is een CANVAS, dus een screenshot bewijst niets over wat er getekend staat.
  // Hier staat wat er getekend is — welk venster, waar de cursor staat, hoeveel punten er in de lijn
  // zitten, en de twee TERUGGEMETEN weekbegin-uren, zodat "de zomerweek verschijnt zodra de cursor
  // erin staat" een meting is en geen bewering. Het is ÉÉN vooraf gemaakt object waarvan de velden per
  // tik overschreven worden — geen nieuw object per tik (dat is precies de verspilling die window.
  // __zeroSun in MapView wél heeft).
  const dbg = typeof window === 'undefined' ? null : (window.__zeroLiveChart = {
    chart: null, mode: '', cursor: 0, lo: 0, hi: 0, points: 0,
    summerWeekStart_h: null, winterWeekStart_h: null, weekDrawn: null, prodPoints: 0, consPoints: 0,
  })

  onMount(() => {
    let killed = false
    let tries = 0
    // Dezelfde uitgestelde-breedte-lus als ChartPanel, en om dezelfde reden: setTimeout vuurt ook in
    // een tabblad op de achtergrond, requestAnimationFrame en ResizeObserver niet.
    const tryInit = () => {
      if (killed || chart) return
      if (el && el.clientWidth > 100 && el.clientHeight > 40) {
        chart = echarts.init(el, null, { renderer: 'canvas' })
        try { chart.setOption(fullOption(), true) } catch (e) { console.error('[LiveSimChart] setOption failed:', e) }
        ready = true
      } else if (tries++ < 200) {
        setTimeout(tryInit, 50)
      }
    }
    tryInit()
    const onResize = () => chart?.resize()
    window.addEventListener('resize', onResize)
    let ro
    try { ro = new ResizeObserver(() => chart?.resize()); if (el) ro.observe(el) } catch { /* geen RO */ }
    return () => {
      killed = true
      ready = false
      window.removeEventListener('resize', onResize)
      ro?.disconnect()
      chart?.dispose()
      chart = undefined
    }
  })

  // DE TIK. Dit is het enige effect dat tien keer per seconde loopt, en het doet precies één ding:
  // de vijf reeksen en de x-as samenvoegen. Geen kleuren, geen assen-herbouw, geen notMerge.
  $effect(() => {
    const patch = tickPatch
    if (!ready || !chart) return
    chart.setOption(patch, { lazyUpdate: true, silent: true })
    if (dbg) {
      dbg.chart = chart
      dbg.mode = mode
      dbg.cursor = cursor
      dbg.lo = view.lo
      dbg.hi = view.hi
      dbg.points = balancePairs.length
      dbg.summerWeekStart_h = weekStarts.summer
      dbg.winterWeekStart_h = weekStarts.winter
      dbg.weekDrawn = activeWeek ? activeWeek.start : null
      dbg.prodPoints = prodPairs.length
      dbg.consPoints = consPairs.length
    }
  })

  // DE VOLLE HERBOUW. Alleen bij een thema- of taalwissel (kleuren komen uit de tokens en teksten uit
  // de woordenlijst; ECharts tekent op canvas en kan geen van beide zelf volgen). `untrack` houdt de
  // cursor buiten de afhankelijkheden — anders zou dít effect ook op elke tik draaien, en dan was de
  // hele merge-constructie voor niets.
  $effect(() => {
    themeState.current
    getLang()
    if (!ready || !chart) return
    untrack(() => {
      try { chart.setOption(fullOption(), true) } catch (e) { console.error('[LiveSimChart] rebuild failed:', e) }
    })
  })

  const emptyText = $derived(getLang() === 'en'
    ? 'No year series for this selection.'
    : 'Geen jaarreeks voor deze selectie.')
</script>

<div class="live" style="height:{height}px">
  <div bind:this={el} class="live__canvas"></div>
  {#if !hasData}
    <p class="live__empty">{emptyText}</p>
  {/if}
</div>

<style>
  .live { position: relative; width: 100%; }
  .live__canvas { width: 100%; height: 100%; }
  /* Geen data: de grafiek blijft staan (assen en al) en dit zegt in woorden waarom hij leeg is. */
  .live__empty {
    position: absolute;
    inset: 0;
    display: grid;
    place-items: center;
    margin: 0;
    font-size: var(--lux-text-sm);
    color: var(--lux-text-muted);
    pointer-events: none;
  }
</style>
