<script>
  /**
   * Zone Z6 — the original's TOP STRIP, the band that runs over the full width above everything else
   * (screenshot C:\dev\lux2\screenshots-anylogic\chrome_qj2sOwbncI.png, top edge). In the original it
   * carries, left to right: the LUX logo, the simulation clock ("08:15 hr" / "04 Jan 2025"), a
   * "Buiten temperatuur" read-out with a mini sparkline, a "Zonneinstraling" read-out with a mini
   * sparkline, "Windsnelheid: Midden", and on the far right the Zenmo and TU/e logos.
   *
   * WHAT THIS APP ACTUALLY HAS. Checked before building: src/lib/api.js has no weather call at all, and
   * the only time keys in the results payload are timeParameters.{timeStep_h, runStartTime_h,
   * runEndTime_h, steps} — measured on frontend/public/data/businesspark.json: 0.25 / 0 / 8760 / 35040.
   * There is no clock either, because this app computes a whole year in one go instead of running a
   * simulation forward. So the clock's place gets the honest equivalent — WHICH PERIOD the numbers on
   * screen cover — and the three weather read-outs plus the two partner logos get option-B placeholders
   * (see NotBuiltYet.svelte).
   *
   * THE LUX LOGO IS DELIBERATELY NOT REPEATED HERE: it already sits directly above, in the app header,
   * and the header is owned by PR #42 tonight.
   *
   * The strip does not take mouse clicks (pointer-events: none): it is a read-out, and letting clicks
   * fall through means the map underneath stays fully usable — the web version winning where it can.
   */
  import NotBuiltYet from './NotBuiltYet.svelte'

  let {
    /** results payload `timeParameters` — {timeStep_h, runStartTime_h, runEndTime_h, steps} or null. */
    timeParameters = null,
  } = $props()

  const nl = new Intl.NumberFormat('nl-NL', { maximumFractionDigits: 0 })
  const hours = $derived(
    timeParameters?.runEndTime_h != null
      ? nl.format(timeParameters.runEndTime_h - (timeParameters.runStartTime_h ?? 0))
      : null,
  )
  const steps = $derived(timeParameters?.steps != null ? nl.format(timeParameters.steps) : null)
  const stepMin = $derived(timeParameters?.timeStep_h != null ? nl.format(timeParameters.timeStep_h * 60) : null)
</script>

<div class="z6" data-testid="top-strip" data-zone="Z6">
  <!-- The clock's place in the original: what period the numbers on screen describe. -->
  <div class="z6__time">
    <span class="z6__time-main">{hours ? `${hours} uur doorgerekend` : '— uur doorgerekend'}</span>
    <span class="z6__time-sub">
      {steps && stepMin ? `${steps} stappen van ${stepMin} min` : 'nog geen doorrekening geladen'}
    </span>
  </div>

  <!-- The three weather read-outs of the original — no data source in this app (option B). One cell for
       the three, because they are one gap (item 3 of the gap list) and three separate sentences do not
       fit the band at a 1280 px window without scrolling it sideways. -->
  <NotBuiltYet name="het weer: buitentemperatuur, zonneinstraling en windsnelheid" />

  <div class="z6__spacer"></div>

  <!-- Far right in the original: the Zenmo and TU/e logos. frontend/public holds only LUX-logo.svg and
       LUX-logo-dark.svg, so there is nothing to draw here yet (option B). -->
  <NotBuiltYet name="het logoblok van Zenmo en TU/e" />
</div>

<style>
  .z6 {
    display: flex;
    align-items: center;
    gap: var(--lux-space-2);
    min-height: var(--lux-strip-h);
    padding: var(--lux-space-1) var(--lux-space-2);
    border: 1px solid var(--lux-border);
    border-radius: var(--lux-radius-md);
    background: color-mix(in srgb, var(--lux-surface) 92%, transparent);
    backdrop-filter: blur(8px);
    /* Read-out only: clicks fall through to the map underneath. */
    pointer-events: none;
    /* Narrow window: wrap into a taller band rather than clip. */
    flex-wrap: wrap;
  }
  .z6__spacer { flex: 1 1 auto; }

  .z6__time {
    display: flex;
    flex-direction: column;
    justify-content: center;
    gap: 2px;
    flex: none;
    padding-right: var(--lux-space-2);
  }
  .z6__time-main {
    font-family: var(--lux-font-heading);
    font-size: var(--lux-text-sm);
    font-weight: 700;
    line-height: 1.2;
    color: var(--lux-text);
    white-space: nowrap;
  }
  .z6__time-sub {
    font-size: var(--lux-text-xs);
    line-height: 1.2;
    color: var(--lux-text-muted);
    white-space: nowrap;
  }

  /* From lg up the strip is one row inside the zone grid; there it scrolls sideways in the rare
     window that is too narrow for the row, instead of growing and pushing the rails down. */
  @media (min-width: 1024px) {
    .z6 {
      flex-wrap: nowrap;
      height: var(--lux-strip-h);
      overflow-x: auto;
      overflow-y: hidden;
      scrollbar-width: none;
    }
    /* The row is ~1250 px wide at 12 px type. Below roughly a 1290 px window it scrolls sideways
       rather than growing, so the rails underneath never move. */
  }
</style>
