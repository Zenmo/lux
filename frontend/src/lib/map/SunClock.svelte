<script>
  // SunClock — the play/pause control plus time/date readout for the playback clock, shown in the
  // header while the sun switch is on.
  //
  // TWO RENDERINGS, ONE COMPONENT:
  //   · `variant="map"` (default): renders nothing. It only publishes the current moment and day phase
  //     into the shared map-chrome state, so the header (which knows nothing about the map) can read
  //     where the sun stands.
  //   · `variant="bar"`: the header element. It computes nothing itself — it reads the same moment
  //     from that shared state.
  //
  // Colour never carries meaning here: play/pause reads as the ICON SHAPE (triangle vs. two bars) plus
  // `aria-pressed`, never as tint.
  import { sunClock, togglePlay, HOURS_PER_SECOND } from './sunClock.svelte.js'
  import { publishSun, mapChrome } from './mapChrome.svelte.js'
  import { formatMoment } from './solar.js'
  import { t, tf } from '../i18n/labels'

  // `sun` is sunAtHour()'s result: the moment (hour/step/calendar) plus elevation/azimuth.
  // `phase` is sunLight.js's phase word. Both are only set by the map (variant="map").
  let { sun = null, phase = '', variant = 'map' } = $props()

  // variant="map": pass-through into the shared state, nothing else.
  $effect(() => {
    if (variant === 'map') publishSun(sun, phase)
  })

  const now = $derived(variant === 'map' ? sun : mapChrome.sun)
  const read = $derived(now ? formatMoment(now) : { time: '--:-- hr', date: '' })
  const step = $derived(now ? now.step : 0)
  const dayNumber = $derived(now ? now.dayOfYear : 0)

  // The instrument notice travels in the tooltip: when a map layer is active, sunLight.js holds the
  // light neutral, and the app must still say so even with the on-screen line gone.
  const playTitle = $derived(
    (sunClock.playing
      ? tf('sun.pause', { speed: t('sun.speedLabel') })
      : tf('sun.play', { speed: t('sun.speedLabel'), hours: HOURS_PER_SECOND }))
    + (sunClock.neutral ? ` — ${t('sun.neutral')}` : ''),
  )
</script>

{#if variant === 'bar'}
  <div class="sunclk" data-testid="sun-clock" data-playing={sunClock.playing} data-phase={mapChrome.phase}
       data-neutral={sunClock.neutral ? 'true' : 'false'}>
    <button type="button" class="sunclk__play" onclick={togglePlay}
            aria-pressed={sunClock.playing} data-testid="sun-clock-play"
            title={playTitle}
            aria-label={t(sunClock.playing ? 'sun.pauseAria' : 'sun.playAria')}>
      {#if sunClock.playing}
        <!-- two bars = pause; the SHAPE says it, not colour -->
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
  /* Sits in the header's flex row, so no position/background/blur of its own — stays compact: one
     button plus two lines of text, the height of a header button. */
  .sunclk {
    display: flex;
    align-items: center;
    gap: var(--lux-space-1_5);
    padding-left: var(--lux-space-1);
    color: var(--lux-text);
  }

  /* Dark teal circle with a white glyph, matching the Lagen button and the zoom pill.
      */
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

  /* Time large, date small beneath it. */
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