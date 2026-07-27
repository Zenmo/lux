<script>
  // ── DE ZONKLOK — het bedieningspaneeltje IN de kaart (A-34, letter B) ─────────────────────────────
  // Auke's vraag was of de zon in 3D+ echt op en onder kan gaan terwijl het jaar speelt. Dit is de
  // bediening daarvan: een speelknop, het gesimuleerde moment in cijfers, en een schuif over het hele
  // jaar. De vorm van de UITLEZING is die van het origineel, dat boven zijn kaart twee regels zet —
  // "08:15 hr" met daaronder "04 Jan 2025" (screenshots-anylogic\chrome_qj2sOwbncI.png, linksboven in
  // de kaart). Zelfde twee regels, zelfde Engelse maandafkorting.
  //
  // DIT PANEEL REKENT NIETS. MapView levert `sun` (het moment plus de zonnestand uit lib/map/solar.js);
  // de klok zelf staat in lib/map/sunClock.svelte.js. Eén klok, twee lezers — precies het patroon van
  // de thema-toggle.
  //
  // KLEUR DRAAGT HIER NERGENS DE BETEKENIS (staande regel):
  //   · spelen/pauze = de VORM van het icoon (driehoek vs. twee balken) + aria-pressed;
  //   · welk deel van de dag = een WOORD (nacht / schemer / gouden uur / dag);
  //   · waar de zon staat = een WOORD (windstreek) plus het aantal GRADEN;
  //   · de instrumentregel (hieronder) = een hele regel tekst, geen tint.
  //
  // DE INSTRUMENTREGEL, in één zin: staat er een kaartlaag aan, dan kleuren de gebouwen naar
  // DATAWAARDE, en dan mag een op- of ondergaande zon die kleuren niet onbetrouwbaar maken. Het licht
  // valt in dat geval automatisch terug op het neutrale licht dat de app altijd al had, en deze
  // bediening zegt dat met zoveel woorden: "laag actief - licht neutraal". De klok blijft wél lopen en
  // de zon blijft wél draaien — alleen kleur en donker gaan eruit.
  import { sunClock, togglePlay, setStep, SPEED_LABEL, HOURS_PER_SECOND } from './sunClock.svelte.js'
  import { formatMoment, compassOf, HOURS_IN_YEAR, HOUR_STEP } from './solar.js'
  import { t, tf } from '../i18n/labels'

  // `sun` = de uitkomst van sunAtHour(): het moment (hour/step/kalender) plus elevation/azimuth.
  // `phase` = het woord uit sunLight.js, zodat paneel en licht dezelfde grens gebruiken.
  // `shadow` = de schaduwsterkte 0…1 uit diezelfde ramp (A-34 letter C). Hij staat hier ALLEEN als
  //   `data-shadow` op de wortel, niet in woorden, en dat is een bewuste beperking: de Nederlandse
  //   kolom van de tekstentabel is BEVROREN (tools/i18n/nl-freeze.json, bewaakt door CI), en die
  //   ontdooien vraagt Auke's akkoord. De zichtbare zin blijft dus "laag actief - licht neutraal",
  //   wat waar blijft — bij neutraal licht is de schaduwsterkte 0, dus er ís geen schaduw. Wat de zin
  //   nog mist is het WOORD schaduw; dat is één tekstregel werk zodra de bevriezing open mag.
  let { sun = null, phase = '', shadow = 0 } = $props()

  const STEPS = HOURS_IN_YEAR / HOUR_STEP - 1           // 35039 — de laatste rij die de engine levert
  const read = $derived(sun ? formatMoment(sun) : { time: '--:-- hr', date: '' })
  const step = $derived(sun ? sun.step : 0)
  const pct = $derived(`${(step / STEPS) * 100}%`)
  const elevation = $derived(sun ? Math.round(sun.elevation) : 0)
  const compass = $derived(sun ? compassOf(sun.azimuth) : '')
  const dayNumber = $derived(sun ? sun.dayOfYear : 0)
  // Onder de horizon is "-3° hoog" onzin; dan is het aantal graden ONDER de horizon het getal.
  const sunLine = $derived(
    sun == null ? ''
      : sun.elevation > 0
        ? tf('sun.high', { deg: elevation, compass })
        : tf('sun.below', { deg: Math.abs(elevation) }),
  )
</script>

<div class="sunclk" data-testid="sun-clock" data-playing={sunClock.playing} data-phase={phase}
     data-neutral={sunClock.neutral ? 'true' : 'false'} data-shadow={shadow.toFixed(2)}>
  <button type="button" class="sunclk__play" onclick={togglePlay}
          aria-pressed={sunClock.playing} data-testid="sun-clock-play"
          title={sunClock.playing ? tf('sun.pause', { speed: t('sun.speedLabel') }) : tf('sun.play', { speed: t('sun.speedLabel'), hours: HOURS_PER_SECOND })}
          aria-label={t(sunClock.playing ? 'sun.pauseAria' : 'sun.playAria')}>
    {#if sunClock.playing}
      <!-- twee balken = pauze; de VORM zegt het, niet de kleur -->
      <svg viewBox="0 0 24 24" width="15" height="15" fill="currentColor" aria-hidden="true"><rect x="6" y="5" width="4" height="14" rx="1"/><rect x="14" y="5" width="4" height="14" rx="1"/></svg>
    {:else}
      <svg viewBox="0 0 24 24" width="15" height="15" fill="currentColor" aria-hidden="true"><path d="M8 5.5v13l11-6.5z"/></svg>
    {/if}
  </button>

  <div class="sunclk__read" title={tf('sun.moment', { day: dayNumber, step })}>
    <span class="sunclk__time" data-testid="sun-clock-time">{read.time}</span>
    <span class="sunclk__date">{read.date}</span>
  </div>

  <div class="sunclk__col">
    <input class="sunclk__scrub" type="range" min="0" max={STEPS} step="1" value={step}
           style={`--pct:${pct}`} data-testid="sun-clock-scrub"
           aria-label={t('sun.scrubAria')}
           aria-valuetext={`${read.date} ${read.time}`}
           oninput={(e) => setStep(e.currentTarget.value)} />
    <p class="sunclk__note" data-testid="sun-clock-note">
      <span class="sunclk__phase">{t(phase)}</span>{#if sunLine}<span class="sunclk__sun">· {sunLine}</span>{/if}
    </p>
    {#if sunClock.neutral}
      <!-- DE INSTRUMENTREGEL IN WOORDEN. Verdwijnt zodra de kaartlaag uit gaat. -->
      <p class="sunclk__neutral" data-testid="sun-clock-neutral"
         title={t('sun.neutralTitle')}>{t('sun.neutral')}</p>
    {/if}
  </div>
</div>

<style>
  /* PLAATS. Linksonder in de KAART, niet in het venster: vanaf lg zweven de rails over de kaart, dus
     de bediening begint waar de linkerrail eindigt (--lux-dock-left-clear, hetzelfde getal dat de
     legenda linksboven gebruikt). Het origineel zet in deze hoek zijn "Lagen"-knop; die staat bij ons
     in de rail, dus de hoek is vrij. Daaronder stapelt de app en valt de hoek terug op de vensterrand.
     z-index blijft binnen de kaart-host (z-0), onder de legenda (15), boven de kaart zelf. */
  .sunclk {
    position: absolute;
    bottom: var(--lux-space-3);
    left: var(--lux-space-3);
    z-index: 14;
    display: flex;
    align-items: center;
    gap: var(--lux-space-2);
    max-width: calc(100vw - 2 * var(--lux-space-3));
    padding: var(--lux-space-1_5) var(--lux-space-2);
    border: 1px solid var(--lux-border);
    border-radius: var(--lux-radius-md);
    background: color-mix(in srgb, var(--lux-surface) 92%, transparent);
    backdrop-filter: blur(8px);
    color: var(--lux-text);
  }
  @media (min-width: 1024px) { .sunclk { left: var(--lux-dock-left-clear); } }

  /* De speelknop in de vormtaal van het origineel: donkerteal rondje met een wit teken erin — zoals
     zijn "Lagen"-knop en zijn zoompil. --lux-brand-teal is thema-onafhankelijk, dus dit blijft in
     beide thema's hetzelfde; wit op #007e84 meet 4.87:1 en dat is AA. */
  .sunclk__play {
    flex: none;
    display: grid; place-items: center;
    width: 30px; height: 30px;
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
    font-size: var(--lux-text-sm);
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

  .sunclk__col { display: flex; flex-direction: column; gap: 2px; min-width: 0; }

  /* Schuif over het hele jaar, in de engine-eigen kwartierstappen. Zelfde token-taal als
     components/Slider.svelte, alleen slanker: dit is een kaartbediening, geen invoerveld. */
  .sunclk__scrub {
    -webkit-appearance: none; appearance: none;
    width: 148px; height: 14px; margin: 0;
    background: transparent; cursor: pointer;
  }
  .sunclk__scrub::-webkit-slider-runnable-track {
    height: 4px; border-radius: var(--lux-radius-full);
    background: linear-gradient(to right,
      var(--lux-accent-fill) 0%, var(--lux-accent-fill) var(--pct),
      var(--lux-surface-2) var(--pct), var(--lux-surface-2) 100%);
    border: 1px solid var(--lux-border);
  }
  .sunclk__scrub::-webkit-slider-thumb {
    -webkit-appearance: none; appearance: none;
    margin-top: -5px; width: 14px; height: 14px;
    border-radius: var(--lux-radius-full);
    background: var(--lux-surface); border: 2px solid var(--lux-accent-fill);
  }
  .sunclk__scrub::-moz-range-track {
    height: 4px; border-radius: var(--lux-radius-full);
    background: var(--lux-surface-2); border: 1px solid var(--lux-border);
  }
  .sunclk__scrub::-moz-range-progress { height: 4px; border-radius: var(--lux-radius-full); background: var(--lux-accent-fill); }
  .sunclk__scrub::-moz-range-thumb {
    width: 14px; height: 14px; border-radius: var(--lux-radius-full);
    background: var(--lux-surface); border: 2px solid var(--lux-accent-fill);
  }
  .sunclk__scrub:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 2px; }

  .sunclk__note { font-size: var(--lux-text-xs); line-height: 1.25; color: var(--lux-text-muted); white-space: nowrap; }
  .sunclk__phase { font-weight: 700; color: var(--lux-text); }
  /* De marge staat hier en niet als spatie in de tekst: Svelte knipt een losse spatie tussen twee
     elementen weg, en dan leest het als "dag· zon 60° hoog". */
  .sunclk__sun { margin-left: 0.3em; font-variant-numeric: tabular-nums; }
  /* De instrumentregel valt op door VORM (eigen regel, vet, een streep erboven), niet door kleur. */
  .sunclk__neutral {
    margin-top: 2px; padding-top: 2px;
    border-top: 1px solid var(--lux-border);
    font-size: var(--lux-text-xs); font-weight: 700; line-height: 1.2;
    color: var(--lux-text); white-space: nowrap;
  }
</style>
