// mapChrome.svelte.js — WHAT THE MAP KNOWS AND THE CONTROLS AROUND IT HAVE TO SHOW.
//
// The legend is computed inside MapView — it is the only component that knows how many buildings are
// drawn and which classes are on the map — but shown elsewhere: the LEGENDA rows, in the legend at the
// bottom centre of the map (MapDrawer.svelte, rendered by App.svelte, a level above MapView).
//
// So the map PUBLISHES and the controls READ. One shared `$state` object, exactly the pattern of
// lib/theme.svelte.js and lib/map/liveClock.svelte.js: written in one place, read in another, no prop
// chain through components that do not care.
//
// HOW IT IS WIRED TODAY, and the follow-up. MapView still renders `<MapLegend groups={…} />` in its own
// markup; that component no longer DRAWS anything over the map — it publishes its props here and renders
// nothing. The tidier end state is for MapView to call `publishLegend(legendGroups)` directly and drop the
// mount.

import type { InfoText } from "../chartInfo"

/** One LEGENDA row: the shape/colour cues plus the words. Absent fields are simply not drawn. */
export type MapLegendRow = {
    label: string
    /** 'square' (default) | 'dot' | 'ring' | 'line' | 'triangle' | 'diamond' — the shape cue, never colour alone */
    shape?: "square" | "dot" | "ring" | "line" | "triangle" | "diamond"
    /** How much of its swatch the shape fills, from 0 to 1. Absent = all of it. It tells rows apart that
     *  have the same shape and colour and differ only in size on the map. */
    size?: number
    color?: string
    colors?: readonly string[]
    /** The colour of the outline the map draws around this shape, when that is not its fill colour. It also
     *  keeps a white swatch visible on a white panel. */
    outline?: string
    /** That outline is dashed, as the map draws it around a shape whose data is hidden. */
    outlineDashed?: boolean
    count?: number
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
    /** What the ⓘ next to the title explains: the name it is headed by, and the texts. Absent = no ⓘ. */
    info?: { readonly name: string; readonly text: InfoText }
    rows: ReadonlyArray<MapLegendRow>
}

export const mapChrome = $state({
    /** The legend groups MapView computes — same array the floating panel used to render. */
    legendGroups: [] as LegendGroup[],
})

export function publishLegend(groups?: LegendGroup[] | null) {
    mapChrome.legendGroups = groups ?? []
}
