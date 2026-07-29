<script>
  // ── DE BEDIENING VAN HET AFSPELEN ────────────────────────────────────────────────────────────────
  // Speel/pauze · terug naar het begin · snelheid · welk venster de grafiek toont · een schuif over het
  // hele jaar · de datum-en-tijduitlezing · en één regel die zegt wat hier eigenlijk gebeurt.
  //
  // Deze component heeft geen props: hij leest en schrijft de gedeelde klok (lib/map/sunClock.svelte.js),
  // dezelfde klok die de zon op de kaart aanstuurt. Sleep je de schuif, dan verspringt de zon mee — dat
  // is geen koppelcode maar hetzelfde getal.
  //
  // KLEUR DRAAGT HIER NERGENS DE BETEKENIS (staande regel). Spelen of pauze lees je aan de VORM van het
  // icoon (driehoek tegen twee balken), aan `aria-pressed` en aan de tooltip in woorden; de gekozen
  // snelheid en het gekozen venster lezen uit SegmentedControl, dat zijn keuze met vier tegelijk
  // aangeeft (vlak, lichtheidssprong, vetter, en een kaartje dat uit de strip omhoog komt).
  //
  // DE TEKSTEN STAAN HIER, NIET IN labels.ts. De woordenlijst wordt deze ronde door een andere sessie
  // herschreven en dit bestand mag daar niet doorheen fietsen — hetzelfde wat SunToggle.svelte op
  // 27 juli deed en om dezelfde reden. Ze horen op termijn in de tabel; dat staat in de terugmelding.
  import SegmentedControl from './SegmentedControl.svelte'
  import SunToggle from './SunToggle.svelte'
  import { sunClock, togglePlay, setHour, setSpeed, setWindow, SPEED_STEPS } from '../map/sunClock.svelte.js'
  import { HOURS_IN_YEAR, momentOf, formatMoment } from '../map/solar.js'
  import { getLang } from '../i18n/labels'

  const en = $derived(getLang() === 'en')

  // De tweetalige teksten van dit paneel. Eén plek, zodat de vertaalronde ze in één keer kan oogsten.
  const TEXT = {
    caption: {
      nl: 'Het doorgerekende jaar wordt afgespeeld — het model rekent niet mee, het jaar is al berekend.',
      en: 'Playing back the computed year — the model is not running, the year has already been calculated.',
    },
    play: { nl: 'Afspelen', en: 'Play' },
    pause: { nl: 'Pauzeren', en: 'Pause' },
    // "Terug naar het begin" betekent hier het begin van HET JAAR (uur 0), niet het openingsmoment van
    // de app (21 juni 13:00, waar `resetHour()` heen springt). Voor een grafiek die door het jaar
    // groeit is dat het enige begin dat iets betekent: hij begint dan leeg. De knoptekst zegt het erbij.
    reset: { nl: 'Terug naar 1 januari', en: 'Back to 1 January' },
    speed: { nl: 'Snelheid', en: 'Speed' },
    windowGroup: { nl: 'Welk stuk van het jaar', en: 'Which part of the year' },
    scrub: { nl: 'Moment in het jaar', en: 'Moment in the year' },
    grow: { nl: 'Jaar', en: 'Year' },
    day: { nl: 'Dag', en: 'Day' },
    week: { nl: 'Week', en: 'Week' },
    month: { nl: 'Maand', en: 'Month' },
  }
  const say = (key) => (en ? TEXT[key].en : TEXT[key].nl)

  // De uitlezing komt uit dezelfde twee functies als de zonklok in de kopbalk (solar.js): één
  // datumopmaker in de app, dus "08:15 hr / 12 Jun 2025" staat hier letterlijk gelijk aan wat daar staat.
  const read = $derived(formatMoment(momentOf(sunClock.hour)))

  const speedOptions = $derived(SPEED_STEPS.map((s) => ({
    value: s,
    label: `${String(s).replace('.', en ? '.' : ',')}x`,
    title: `${say('speed')} ${s}x`,
  })))
  const windowOptions = $derived([
    { value: 'grow', label: say('grow') },
    { value: 'day', label: say('day') },
    { value: 'week', label: say('week') },
    { value: 'month', label: say('month') },
  ])

  const playTitle = $derived(sunClock.playing ? say('pause') : say('play'))
</script>

<div class="lsc" data-testid="live-sim-controls" data-playing={sunClock.playing}>
  <div class="lsc__row">
    <!-- De zon-schakelaar staat VOOR de speelknop en niet meer in de kopbalk (Auke, 29 juli): de zon en
         het afspelen zijn dezelfde klok, dus ze horen in dezelfde rij. Hij zet alleen het licht op de
         kaart aan of uit; de tijduitlezing hiernaast staat er los van en verschijnt niet meer uit het
         niets zodra de zon aangaat. -->
    <SunToggle />

    <button type="button" class="lsc__btn lsc__btn--play" onclick={togglePlay}
            aria-pressed={sunClock.playing} title={playTitle} aria-label={playTitle}
            data-testid="live-sim-play">
      {#if sunClock.playing}
        <!-- twee balken = pauze; de VORM zegt het, niet de kleur (zelfde tekening als SunClock.svelte) -->
        <svg viewBox="0 0 24 24" width="14" height="14" fill="currentColor" aria-hidden="true"><rect x="6" y="5" width="4" height="14" rx="1"/><rect x="14" y="5" width="4" height="14" rx="1"/></svg>
      {:else}
        <svg viewBox="0 0 24 24" width="14" height="14" fill="currentColor" aria-hidden="true"><path d="M8 5.5v13l11-6.5z"/></svg>
      {/if}
    </button>

    <button type="button" class="lsc__btn" onclick={() => setHour(0)}
            title={say('reset')} aria-label={say('reset')} data-testid="live-sim-reset">
      <!-- Driehoek naar links tegen een balk: dezelfde tekentaal, 24x24, currentColor. -->
      <svg viewBox="0 0 24 24" width="14" height="14" fill="currentColor" aria-hidden="true"><rect x="5" y="5" width="2.5" height="14" rx="1"/><path d="M20 5.5v13L9.5 12z"/></svg>
    </button>

    <div class="lsc__read" data-testid="live-sim-read">
      <span class="lsc__time">{read.time}</span>
      <span class="lsc__date">{read.date}</span>
    </div>

    <SegmentedControl as="radio" size="sm" options={speedOptions} value={sunClock.speed}
                      onselect={setSpeed} ariaLabel={say('speed')} testid="live-sim-speed" />
    <SegmentedControl as="radio" size="sm" options={windowOptions} value={sunClock.window}
                      onselect={setWindow} ariaLabel={say('windowGroup')} testid="live-sim-window" />
  </div>

  <div class="lsc__row lsc__row--scrub">
    <label class="lsc__label" for="live-sim-scrub">{say('scrub')}</label>
    <!-- De schuif verplaatst alleen de cursor; hij START niets. Wie sleept wil kijken, niet afspelen.
         `aria-valuetext` zorgt dat een schermlezer de datum voorleest en niet "4117,25". -->
    <input class="lsc__scrub" id="live-sim-scrub" type="range" data-testid="live-sim-scrub"
           min="0" max={HOURS_IN_YEAR} step="0.25"
           value={sunClock.hour}
           aria-valuetext={`${read.time} ${read.date}`}
           oninput={(e) => setHour(Number(e.currentTarget.value))} />
  </div>

  <p class="lsc__caption">{say('caption')}</p>
</div>

<style>
  .lsc { display: flex; flex-direction: column; gap: var(--lux-space-1_5); width: 100%; }
  .lsc__row { display: flex; align-items: center; gap: var(--lux-space-2); flex-wrap: wrap; }
  .lsc__row--scrub { gap: var(--lux-space-1_5); flex-wrap: nowrap; }

  /* De knoppen in de vormtaal van de zonklok: donkerteal rondje met een wit teken erin.
     --lux-brand-teal is thema-onafhankelijk; wit op #007e84 meet 4,87:1 en dat is AA. */
  .lsc__btn {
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
  .lsc__btn:hover { background: var(--lux-accent-fill-hover); }
  .lsc__btn:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 2px; }

  /* De uitlezing: tijd groot, datum eronder klein — de vorm van het origineel. */
  .lsc__read { display: flex; flex-direction: column; line-height: 1.15; min-width: 92px; }
  .lsc__time {
    font-family: var(--lux-font-heading);
    font-size: var(--lux-text-xs);
    font-weight: 700;
    font-variant-numeric: tabular-nums;
    white-space: nowrap;
  }
  .lsc__date {
    font-size: var(--lux-text-xs);
    font-variant-numeric: tabular-nums;
    color: var(--lux-text-muted);
    white-space: nowrap;
  }

  .lsc__label {
    flex: none;
    font-size: var(--lux-text-xs);
    color: var(--lux-text-muted);
    white-space: nowrap;
  }
  .lsc__scrub { flex: 1 1 auto; min-width: 120px; accent-color: var(--lux-accent); cursor: pointer; }
  .lsc__scrub:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 2px; }

  .lsc__caption {
    margin: 0;
    font-size: var(--lux-text-xs);
    line-height: 1.35;
    color: var(--lux-text-muted);
  }
</style>
