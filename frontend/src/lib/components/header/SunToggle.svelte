<script>
  // One button that switches the map's sun lighting fully on or off, off by default: a demo feature
  // must not sit in the way of the app that ships. Off means sunLight.js returns its NEUTRAL row —
  // exactly the light the app had before the sun unit existed — so nothing about the light is written
  // that could move.
  //
  // Colour carries nothing (colourblind-safe): on/off reads from
  //   1. the icon's SHAPE — the sun alone, or with a line through it;
  //   2. `aria-pressed`, so a screen reader says it out loud;
  //   3. the tooltip in words.
  // The teal fill the on-state gets is a fourth cue, never the only one.
  import { sunClock, toggleSun } from '../../map/sunClock.svelte.js'

  const on = $derived(sunClock.enabled)
  const hint = $derived(on
    ? 'Zonverlichting uit / turn the sun lighting off'
    : 'Zonverlichting aan — dag en nacht over de kaart / turn the sun lighting on')
</script>

<button
  type="button"
  onclick={toggleSun}
  aria-pressed={on}
  data-testid="sun-toggle"
  title={hint}
  aria-label={hint}
  class="grid h-8 w-8 place-items-center cursor-pointer transition hover:bg-border/40 rounded-sm focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent/50 {on ? 'border-accent bg-accent/10 text-accent' : 'border-border text-muted hover:border-accent hover:text-accent'}">
  <!-- Sun above a horizon: deliberately NOT the theme toggle's dot-with-rays, which sits next to it
       and does something entirely different. Off = the same drawing with a line through it. -->
  <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2"
       stroke-linecap="round" aria-hidden="true">
    <path d="M12 4v2M5.6 8.6l1.4 1.4M18.4 8.6 17 10M3 18h18M6.5 18a5.5 5.5 0 0 1 11 0" />
    {#if !on}<path d="M4 4l16 16" />{/if}
  </svg>
</button>
