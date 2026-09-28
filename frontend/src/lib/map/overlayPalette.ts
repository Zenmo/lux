// ── WHICH STYLE-GUIDE TOKEN PAINTS WHICH CLASS OF WHICH KAARTLAAG ───────────────────────────────────
// One table for the 8 map layers (`OL_MapOverlayTypes`). It holds TOKEN NAMES, never hex values: the
// values live in lux/dataviz-tokens.css, which redesign unit E1 measured against the Vienot 1999
// dichromat simulation and then froze. Two readers come here and neither reads a hex any more —
// MapView.svelte paints the map and its legend with it, MapLayersControl.svelte draws the layer pictures with it.
//
// WHY THIS FILE EXISTS. lib/overlays.ts USED TO declare its bucket colours as raw hex literals (VIRIDIS_5,
// VIRIDIS_3, VIRIDIS_7, OKABE_ITO, CONGESTION_COLORS, OVERLAY_UNKNOWN_COLOR — 28 literals). Measured
// against dataviz-tokens.css on 26 Jul: 24 of those 28 were still character-for-character equal to their
// token counterpart (case aside), so for six of the eight layers this file changed nothing on screen and
// only removed the second copy. The remaining 4 were the whole point:
//
//   overlays.ts (deleted 26 Jul)  CONGESTION_COLORS = ['#22c55e', '#eab308', '#f59e0b', '#dc2626']
//
// was the PRE-E1 load ramp — the exact four values dataviz-tokens.css palette 4 records as REPLACED
// ("was #22c55e" / "was #eab308" / "the congestion copy had #f97316" / "was #dc2626"). E1's header claimed
// it had consolidated five copies of that ramp including "overlays.ts CONGESTION_COLORS"; it had not — the
// congestion kaartlaag kept painting the old set until the map-layer unit repointed it here.
//
// SINCE 26 JUL THERE IS NO SECOND COPY LEFT: all 28 literals, the buckets' `color` field and `loopColor()`
// are gone from overlays.ts, so this table is the only place a kaartlaag colour is decided. That file now
// owns the thresholds, the ranks, the outline widths and the legend text — and no colour at all.
//
// What that costs, in E1's own measurement: #eab308 (60-80 %) against #f59e0b (80-100 %) sits at 11.6
// deuteranopia distance — one colour, two classes, for a red-green colourblind viewer. The new pair
// #fee08b / #e08214 measures 168.2, and is a pale yellow against a dark orange, so the two classes also
// separate on LIGHTNESS alone. To be precise about the defect: colour was never the ONLY carrier here
// (overlays.ts gives every bucket a rank number and a growing outline width, and both still ship), so this
// is a palette that drifted back, not a colour-alone violation.
//
// COLOUR IS NEVER THE ONLY CARRIER anyway (standing rule — Auke is colourblind). Every layer below keeps
// the two non-colour cues it already had: the rank number drawn on the building and the outline width that
// grows with the rank. The map legend adds the third: the class name in words plus its count.
//
// NEVER REINTRODUCE, the two pairs lux-tokens.css marks HUE-CLASH: --lux-map-detailed #000080 against
// --lux-map-standard #008080, and --lux-cost-contract #ff0000 against --lux-cost-peak #008000. Neither is
// reachable from this table, and no layer here may be re-pointed at them.

import type { MapOverlay } from "../overlays"

/** A CSS custom-property name from lux/dataviz-tokens.css. Never a hex. */
export type DvToken = `--dv-${string}`

/**
 * rank (1-based, as `bucketsFor()` numbers them) -> token, per layer.
 *
 *  • ELECTRICITY_CONSUMPTION — SEQUENTIAL. viridis in 8 steps, light = low, dark = high; monotone in
 *    lightness, so the ordering survives complete colour loss.
 *  • PV_PRODUCTION — SEQUENTIAL. The six colours of the AnyLogic legend: white for no generation, then
 *    yellow to red. The lightness also drops step by step, so this ordering survives colour loss too.
 *    The white class has a light grey outline (OVERLAY_LINE_TOKENS below).
 *  • GRID_NEIGHBOURS — CATEGORICAL, and the only layer whose class count is data-driven (one class per
 *    netlus), so it cycles QUAL_CYCLE instead of listing ranks. Okabe-Ito, the set dataviz-tokens.css
 *    palette 7 names for exactly this overlay.
 *  • CONGESTION — SEVERITY. The app's one load ramp (palette 4), shared with the transportschaarste
 *    layer and the read-out dots. This is the layer whose four values change.
 *  • ENERGY_LABEL — sequential viridis over A..G, best = light.
 *  • PARKING_TYPE — CATEGORICAL (unordered classes), the five `OL_ParkingSpaceType` classes of the parking
 *    polygons: public, private, electric, disabled, kiss-and-ride. It briefly carried a second, separate row
 *    (`PARKING_SPACE`) while the overlay painted BOTH these polygons and the buildings' eigenOprit classes;
 *    the building half is gone (issue #129, second pass), so there is one class set again and one row.
 *  • CUSTOM — sequential viridis REVERSED (oldest building = dark), as it already shipped.
 *  • DEFAULT — absent on purpose: it has no value coding, and colours by building type instead
 *    (lib/map/buildingTypes.ts).
 */
const OVERLAY_TOKENS: Readonly<
    Partial<Record<MapOverlay, readonly DvToken[]>>
> = {
    ELECTRICITY_CONSUMPTION: [
        "--dv-viridis8-1",
        "--dv-viridis8-2",
        "--dv-viridis8-3",
        "--dv-viridis8-4",
        "--dv-viridis8-5",
        "--dv-viridis8-6",
        "--dv-viridis8-7",
        "--dv-viridis8-8",
    ],
    PV_PRODUCTION: [
        "--dv-pv-overlay-1",
        "--dv-pv-overlay-2",
        "--dv-pv-overlay-3",
        "--dv-pv-overlay-4",
        "--dv-pv-overlay-5",
        "--dv-pv-overlay-6",
    ],
    CONGESTION: [
        "--dv-load-low",
        "--dv-load-mid",
        "--dv-load-high",
        "--dv-load-over",
    ],
    ENERGY_LABEL: [
        "--dv-viridis7-1",
        "--dv-viridis7-2",
        "--dv-viridis7-3",
        "--dv-viridis7-4",
        "--dv-viridis7-5",
        "--dv-viridis7-6",
        "--dv-viridis7-7",
    ],
    // PUBLIC, PRIVATE, ELECTRIC, DISABLED, KISS_AND_RIDE — the order of lib/overlays.ts PARKING_SPACE_TYPES.
    PARKING_TYPE: [
        "--dv-qual-2",
        "--dv-qual-1",
        "--dv-qual-4",
        "--dv-qual-7",
        "--dv-qual-6",
    ],
    CUSTOM: [
        "--dv-viridis5-5",
        "--dv-viridis5-4",
        "--dv-viridis5-3",
        "--dv-viridis5-2",
        "--dv-viridis5-1",
    ],
}

/**
 * Outlines that differ from the fill, per layer and rank. Every class that is not listed here draws its outline
 * in its own fill colour. PV's "geen opwek" class is white, so it gets a light grey outline.
 */
const OVERLAY_LINE_TOKENS: Readonly<
    Partial<Record<MapOverlay, Readonly<Record<number, DvToken>>>>
> = {
    PV_PRODUCTION: { 1: "--dv-pv-overlay-1-line" },
}

/** Okabe-Ito, fixed order, do not skip (dataviz-tokens.css palette 7). Cycled for GRID_NEIGHBOURS. */
const QUAL_CYCLE: readonly DvToken[] = [
    "--dv-qual-1",
    "--dv-qual-2",
    "--dv-qual-3",
    "--dv-qual-4",
    "--dv-qual-5",
    "--dv-qual-6",
    "--dv-qual-7",
    "--dv-qual-8",
]

/** "no value for this object" — its own legend row in every layer, never a class (palette 8). */
export const OVERLAY_UNKNOWN_TOKEN: DvToken = "--dv-unknown"

/**
 * The token for one class of one layer. Always returns a token, so no call site can fall back to a hex:
 * a rank past the end of a listed layer, or a layer with no list (GRID_NEIGHBOURS and anything a later
 * project adds), cycles the categorical set.
 */
export function overlayToken(
    id: MapOverlay | string | null | undefined,
    rank: number,
): DvToken {
    const table = id ? OVERLAY_TOKENS[id as MapOverlay] : undefined
    if (table && rank >= 1 && rank <= table.length) {
        return table[rank - 1]
    }
    return QUAL_CYCLE[(Math.max(1, Math.trunc(rank)) - 1) % QUAL_CYCLE.length]
}

/** The same token as a CSS value, for a DOM swatch: `var(--dv-…)`. */
export function overlayVar(
    id: MapOverlay | string | null | undefined,
    rank: number,
): string {
    return `var(${overlayToken(id, rank)})`
}

/** The outline token of one class. It is the class's own fill token, unless the layer lists another outline. */
export function overlayLineToken(
    id: MapOverlay | string | null | undefined,
    rank: number,
): DvToken {
    return ownLineToken(id, rank) ?? overlayToken(id, rank)
}

/** The outline as a CSS value, for a legend swatch. Null when the outline is just the fill colour. */
export function overlayEdgeVar(
    id: MapOverlay | string | null | undefined,
    rank: number,
): string | null {
    const own = ownLineToken(id, rank)
    return own ? `var(${own})` : null
}

function ownLineToken(
    id: MapOverlay | string | null | undefined,
    rank: number,
): DvToken | undefined {
    return id ? OVERLAY_LINE_TOKENS[id as MapOverlay]?.[rank] : undefined
}

/** How many classes this layer's token list declares; 0 = data-driven (GRID_NEIGHBOURS). */
export function overlayClassCount(
    id: MapOverlay | string | null | undefined,
): number {
    return (id ? OVERLAY_TOKENS[id as MapOverlay]?.length : 0) ?? 0
}
