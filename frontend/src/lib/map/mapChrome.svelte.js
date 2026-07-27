// mapChrome.svelte.js — WHAT THE MAP KNOWS AND THE TOP BAR HAS TO SHOW.
//
// Two things that used to float OVER the map moved INTO the top bar on 27 July (Auke): the LEGENDA
// panel and the play/pause + clock read-out of the sun panel. Both are computed inside MapView — it
// is the only component that knows how many buildings are drawn, which classes are on the map and
// where the sun stands for THIS area — while the bar lives in App.svelte, a level above it.
//
// So the map PUBLISHES and the bar READS. One shared `$state` object, exactly the pattern of
// lib/theme.svelte.js and lib/map/sunClock.svelte.js: written in one place, read in another, no prop
// chain through components that do not care.
//
// HOW IT IS WIRED TODAY, and the follow-up. MapView still renders `<MapLegend groups={…} />` and
// `<SunClock sun={…} phase={…} />` in its own markup; those two components no longer DRAW anything
// over the map — they publish their props here and render nothing. That keeps this change inside the
// files this session owns (MapView.svelte belongs to another unit). The tidier end state is for
// MapView to call `publishLegend(legendGroups)` / `publishSun(sunNow, phase)` directly and drop both
// mounts; whoever owns MapView next can do that in three lines without touching anything here.

/** @typedef {{ title: string, note?: string, demoId?: string, rows: ReadonlyArray<object> }} LegendGroup */

export const mapChrome = $state({
  /** The legend groups MapView computes — same array the floating panel used to render. */
  legendGroups: [],
  /** sunAtHour() for the loaded area: the moment plus elevation/azimuth. Null until the map is up. */
  sun: null,
  /** The phase row name from sunLight.js (`sun.phase.night` … `sun.phase.day`). */
  phase: '',
  /** Cast-shadow strength 0…1 from the same ramp row, so the bar can show it as `data-shadow`. */
  shadow: 0,
})

export function publishLegend(groups) {
  mapChrome.legendGroups = groups ?? []
}

export function publishSun(sun, phase, shadow = 0) {
  mapChrome.sun = sun ?? null
  mapChrome.phase = phase ?? ''
  mapChrome.shadow = shadow ?? 0
}
