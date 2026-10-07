// mapChrome.svelte.js — WHAT THE MAP KNOWS AND THE CONTROLS AROUND IT HAVE TO SHOW.
//
// Two things are computed inside MapView — it is the only component that knows how many buildings are
// drawn, which classes are on the map and where the sun stands for THIS area — but shown elsewhere: the
// LEGENDA rows, in the legend window at the map's top-right edge (MapLegendWindow.svelte,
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

import type { sunAtHour } from "./solar.js"

/** One LEGENDA row: the shape/colour cues plus the words. Absent fields are simply not drawn. */
export type MapLegendRow = {
    label: string
    /** 'square' (default) | 'dot' | 'ring' | 'line' | 'triangle' | 'diamond' — the shape cue, never colour alone */
    shape?: "square" | "dot" | "ring" | "line" | "triangle" | "diamond"
    /** How much of its swatch the shape fills, from 0 to 1. Absent = all of it. It tells rows apart that
     *  have the same shape and colour and differ only in size on the map. */
    size?: number
    color?: string
    /** The colour of the outline the map draws around this shape, when that is not its fill colour. It also
     *  keeps a white swatch visible on a white panel. */
    outline?: string
    count?: number
    /** The class number drawn on the building. Null marks the "no value" row: a dash where a class shows its number. */
    rank?: number | null
    /** Outline width in px — the non-colour cue that grows with the rank. Null/absent = no width bar on this row. */
    lineWidth?: number | null
    dashed?: boolean
    opacity?: number
    note?: string
}

/** One LEGENDA group as MapView computes it — the same array the floating panel used to render. */
export type LegendGroup = {
    title: string
    note?: string
    demoId?: string
    rows: ReadonlyArray<MapLegendRow>
}

/** sunAtHour()'s result: the moment (hour/step/calendar) plus elevation/azimuth. */
export type SunInfo = ReturnType<typeof sunAtHour>

export const mapChrome = $state({
    /** The legend groups MapView computes — same array the floating panel used to render. */
    legendGroups: [] as LegendGroup[],
    /** sunAtHour() for the loaded area: the moment plus elevation/azimuth. Null until the map is up. */
    sun: null as SunInfo | null,
    /** The phase row name from sunLight.js (`sun.phase.night` … `sun.phase.day`). */
    phase: "",
})

export function publishLegend(groups?: LegendGroup[] | null) {
    mapChrome.legendGroups = groups ?? []
}

export function publishSun(sun?: SunInfo | null, phase?: string) {
    mapChrome.sun = sun ?? null
    mapChrome.phase = phase ?? ""
}
