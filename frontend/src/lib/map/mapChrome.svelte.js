// mapChrome.svelte.js — WHAT THE MAP KNOWS AND THE CONTROLS AROUND IT HAVE TO SHOW.
//
// Two things are computed inside MapView — it is the only component that knows how many buildings are
// drawn, which classes are on the map and where the sun stands for THIS area — but shown elsewhere: the
// LEGENDA rows, in the legend window folded against the map's top-right edge (MapLegendWindow.svelte,
// rendered by App.svelte, a level above MapView), and the sun's day phase, on the play button in the top
// bar. Both moved out of MapView's own markup on 27 July (Auke); the legend went from the top bar back
// onto the map as a window of its own later.
//
// So the map PUBLISHES and the controls READ. One shared `$state` object, exactly the pattern of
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
    phase: "",
})

export function publishLegend(groups) {
    mapChrome.legendGroups = groups ?? []
}

export function publishSun(sun, phase) {
    mapChrome.sun = sun ?? null
    mapChrome.phase = phase ?? ""
}
