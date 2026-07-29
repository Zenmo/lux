<script>
  // ── DE ZONKLOK — AFGESLANKT NAAR DE KOPBALK (Auke, 27 juli) ───────────────────────────────────────
  // Het zwevende zon-/simulatiepaneeltje linksonder in de kaart is weg. Wat overblijft is de LINKERKANT
  // ervan — de speel/pauze-knop met de tijd- en datumuitlezing — als compact element in de kopbalk,
  // naast de zon-schakelaar, en alleen zichtbaar zolang die schakelaar aan staat.
  //
  // WAT ER MET DE REST GEBEURDE, zodat niemand hoeft te zoeken:
  //   · de jaarschuif (`sunclk__scrub`) is vervallen — met alleen spelen/pauzeren is het jaar nog
  //     bereikbaar, maar niet meer aan te wijzen. Dat is een echt verlies en het staat in de
  //     terugmelding van deze sessie, niet verstopt hier;
  //   · de regel met de dagfase en de zonnestand ("dag · zon 60° hoog · zuid") is vervallen;
  //   · de instrumentregel "laag actief - licht neutraal" is vervallen ALS REGEL, maar niet als
  //     mededeling: hij staat nu in de tooltip van de speelknop, zodat de app nog steeds zegt wanneer
  //     zij het licht neutraal houdt. De REGEL zelf (sunLight.js) is ongewijzigd.
  //
  // TWEE VERSCHIJNINGSVORMEN, één component:
  //   · `variant="map"` (standaard) is wat MapView nog rendert. Die TEKENT NIETS meer; hij publiceert
  //     alleen het moment en de dagfase in de gedeelde kaart-chrome-state, zodat de kopbalk — die geen
  //     kaart kent — kan uitlezen waar de zon staat. MapView.svelte hoort bij een andere unit en is
  //     deze sessie niet aangeraakt; de opruiming staat in mapChrome.svelte.js beschreven.
  //   · `variant="bar"` was het element in de kopbalk. NIEMAND RENDERT HET NOG (Auke, 29 juli): de
  //     zon-schakelaar is verhuisd naar vóór de speelknop van LiveSimControls, en de tijduitlezing
  //     staat daar al. De code blijft staan omdat hij niets kost en de vorm bewaart; wie hem wil
  //     terugzetten, zet `<SunClock variant="bar" />` terug in de kopbalk van App.svelte.
  //
  // KLEUR DRAAGT HIER NERGENS DE BETEKENIS (staande regel): spelen/pauze leest als de VORM van het
  // icoon (driehoek vs. twee balken) plus `aria-pressed`, nooit als tint.
  import { sunClock, togglePlay, HOURS_PER_SECOND } from './sunClock.svelte.js'
  import { publishSun, mapChrome } from './mapChrome.svelte.js'
  import { formatMoment } from './solar.js'
  import { t, tf } from '../i18n/labels'

  // `sun` = de uitkomst van sunAtHour(): het moment (hour/step/kalender) plus elevation/azimuth.
  // `phase` = het woord uit sunLight.js, zodat paneel en licht dezelfde grens gebruiken.
  // `shadow` = de schaduwsterkte 0…1 uit diezelfde ramp (A-34 letter C). Hij staat ALLEEN als
  //   `data-shadow` op de wortel, niet in woorden, en dat is een bewuste beperking: de Nederlandse
  //   kolom van de tekstentabel is BEVROREN (tools/i18n/nl-freeze.json, bewaakt door CI), en die
  //   ontdooien vraagt Auke's akkoord. De zichtbare zin blijft dus "laag actief - licht neutraal",
  //   wat waar blijft — bij neutraal licht is de schaduwsterkte 0, dus er ís geen schaduw. Wat de zin
  //   nog mist is het WOORD schaduw; dat is één tekstregel werk zodra de bevriezing open mag.
  // Alle drie worden alleen gevuld door de kaart (variant="map").
  let { sun = null, phase = '', shadow = 0, variant = 'map' } = $props()

  // variant="map": doorgeefluik naar de gedeelde state, en verder niets. `shadow` reist mee langs
  // dezelfde weg als `phase`, anders zou de kopbalk — die de kaart niet kent — hem nooit zien.
  $effect(() => {
    if (variant === 'map') publishSun(sun, phase, shadow)
  })

  const now = $derived(variant === 'map' ? sun : mapChrome.sun)
  const read = $derived(now ? formatMoment(now) : { time: '--:-- hr', date: '' })
  const step = $derived(now ? now.step : 0)
  const dayNumber = $derived(now ? now.dayOfYear : 0)

  // De instrumentmededeling reist mee in de tooltip: staat er een kaartlaag aan, dan houdt sunLight.js
  // het licht neutraal, en dat mag de app niet verzwijgen omdat de regel uit beeld is.
  const playTitle = $derived(
    (sunClock.playing
      ? tf('sun.pause', { speed: t('sun.speedLabel') })
      : tf('sun.play', { speed: t('sun.speedLabel'), hours: HOURS_PER_SECOND }))
    + (sunClock.neutral ? ` — ${t('sun.neutral')}` : ''),
  )
</script>

{#if variant === 'bar'}
  <div class="sunclk" data-testid="sun-clock" data-playing={sunClock.playing} data-phase={mapChrome.phase}
       data-neutral={sunClock.neutral ? 'true' : 'false'} data-shadow={mapChrome.shadow.toFixed(2)}>
    <button type="button" class="sunclk__play" onclick={togglePlay}
            aria-pressed={sunClock.playing} data-testid="sun-clock-play"
            title={playTitle}
            aria-label={t(sunClock.playing ? 'sun.pauseAria' : 'sun.playAria')}>
      {#if sunClock.playing}
        <!-- twee balken = pauze; de VORM zegt het, niet de kleur -->
        <svg viewBox="0 0 24 24" width="14" height="14" fill="currentColor" aria-hidden="true"><rect x="6" y="5" width="4" height="14" rx="1"/><rect x="14" y="5" width="4" height="14" rx="1"/></svg>
      {:else}
        <svg viewBox="0 0 24 24" width="14" height="14" fill="currentColor" aria-hidden="true"><path d="M8 5.5v13l11-6.5z"/></svg>
      {/if}
    </button>

    <div class="sunclk__read" title={tf('sun.moment', { day: dayNumber, step })}>
      <span class="sunclk__time" data-testid="sun-clock-time">{read.time}</span>
      <span class="sunclk__date">{read.date}</span>
    </div>
  </div>
{/if}

<style>
  /* PLAATS: geen. Dit element staat in de flexrij van de kopbalk en heeft daarom geen eigen positie,
     geen achtergrond en geen blur meer — die kwamen van het zwevende paneel dat het niet meer is.
     Het blijft compact: één knop plus twee regeltjes cijfers, samen zo hoog als een kopbalk-knop. */
  .sunclk {
    display: flex;
    align-items: center;
    gap: var(--lux-space-1_5);
    padding-left: var(--lux-space-1);
    color: var(--lux-text);
  }

  /* De speelknop in de vormtaal van het origineel: donkerteal rondje met een wit teken erin — zoals
     zijn "Lagen"-knop en zijn zoompil. --lux-brand-teal is thema-onafhankelijk, dus dit blijft in
     beide thema's hetzelfde; wit op #007e84 meet 4.87:1 en dat is AA. */
  .sunclk__play {
    flex: none;
    display: grid; place-items: center;
    width: 28px; height: 28px;
    border: 1px solid var(--lux-brand-teal);
    border-radius: var(--lux-radius-full);
    background: var(--lux-brand-teal);
    color: #ffffff;
    cursor: pointer;
    transition: background var(--lux-transition);
  }
  .sunclk__play:hover { background: var(--lux-accent-fill-hover); }
  .sunclk__play:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 2px; }

  /* De uitlezing: het origineel zet de tijd groot en de datum eronder klein. */
  .sunclk__read { display: flex; flex-direction: column; line-height: 1.15; }
  .sunclk__time {
    font-family: var(--lux-font-heading);
    font-size: var(--lux-text-xs);
    font-weight: 700;
    font-variant-numeric: tabular-nums;
    white-space: nowrap;
  }
  .sunclk__date {
    font-size: var(--lux-text-xs);
    font-variant-numeric: tabular-nums;
    color: var(--lux-text-muted);
    white-space: nowrap;
  }
</style>
