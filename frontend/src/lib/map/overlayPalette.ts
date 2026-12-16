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
// owns the thresholds, the ranks and the legend text — and no colour at all.
//
// What that costs, in E1's own measurement: #eab308 (60-80 %) against #f59e0b (80-100 %) sits at 11.6
// deuteranopia distance — one colour, two classes, for a red-green colourblind viewer. The new pair
// #fee08b / #e08214 measures 168.2, and is a pale yellow against a dark orange, so the two classes also
// separate on LIGHTNESS alone.
//
// NEVER REINTRODUCE, the two pairs lux-tokens.css marks HUE-CLASH: --lux-map-detailed #000080 against
// --lux-map-standard #008080, and --lux-cost-contract #ff0000 against --lux-cost-peak #008000. Neither is
// reachable from this table, and no layer here may be re-pointed at them.

import type { MapOverlay } from "../overlays"

/** A CSS custom-property name from lux/dataviz-tokens.css. Never a hex. */
export type DvToken = `--dv-${string}`

/** White, then yellow to red, in six steps. The two layers that count an amount per building share it. */
const AMOUNT_RAMP: readonly DvToken[] = [
    "--dv-pv-overlay-1",
    "--dv-pv-overlay-2",
    "--dv-pv-overlay-3",
    "--dv-pv-overlay-4",
    "--dv-pv-overlay-5",
    "--dv-pv-overlay-6",
]

/**
 * rank (1-based, as `bucketsFor()` numbers them) -> token, per layer.
 *
 *  • ELECTRICITY_CONSUMPTION and PV_PRODUCTION — SEQUENTIAL, and the same six colours for both
 *    (AMOUNT_RAMP): the colours of the AnyLogic PV legend, white for the lowest class, then yellow to red.
 *  • GRID_NEIGHBOURS — CATEGORICAL, and the only layer whose class count is data-driven (one class per
 *    netlus), so it cycles QUAL_CYCLE instead of listing ranks. Okabe-Ito, the set dataviz-tokens.css
 *    palette 7 names for exactly this overlay, with violet for its grey: grey is for "unknown" only.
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
    ELECTRICITY_CONSUMPTION: AMOUNT_RAMP,
    PV_PRODUCTION: AMOUNT_RAMP,
    SELF_CONSUMPTION: [
        "--dv-pv-overlay-1",
        "--dv-selfcons-1",
        "--dv-selfcons-2",
        "--dv-selfcons-3",
        "--dv-selfcons-4",
    ],
    GRID_IMPACT: [
        "--dv-gridimpact-down-4",
        "--dv-gridimpact-down-3",
        "--dv-gridimpact-down-2",
        "--dv-gridimpact-down-1",
        "--dv-gridimpact-none",
        "--dv-gridimpact-up-1",
        "--dv-gridimpact-up-2",
        "--dv-gridimpact-up-3",
        "--dv-gridimpact-up-4",
    ],
    HEAT_STRATEGY: [
        "--dv-heatstrategy-gas-grid",
        "--dv-heatstrategy-dh-short-term",
        "--dv-heatstrategy-dh-long-term",
        "--dv-heatstrategy-all-electric-2040",
        "--dv-heatstrategy-all-electric-2050",
        "--dv-heatstrategy-savings",
        "--dv-heatstrategy-new-construction",
        "--dv-heatstrategy-business-park",
        "--dv-heatstrategy-excluded",
    ],
    HEATING_TYPE: [
        "--dv-heating-gas-burner",
        "--dv-heating-gas-chp",
        "--dv-heating-hybrid-heatpump",
        "--dv-heating-electric-heatpump",
        "--dv-heating-district-heat",
        "--dv-heating-lt-district-heat",
        "--dv-heating-hydrogen-burner",
        "--dv-heating-iron-powder-burner",
        "--dv-heating-ates",
        "--dv-heating-mixed",
        "--dv-heating-custom",
        "--dv-pv-overlay-1",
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
 * Okabe-Ito, fixed order (dataviz-tokens.css palette 7), with violet in place of its grey --dv-qual-8
 * (dataviz-tokens.css says why violet and not black). Cycled for every
 * layer whose classes are data-driven: GRID_NEIGHBOURS (one class per MS-lus), SUPPLY_AREAS, HEAT_GRID and
 * custom building layers. A colour handed out by this cycle is never grey, not even every 8th one: on a map
 * layer grey there means only "unknown" (OVERLAY_UNKNOWN_TOKEN). Colours picked for a named class in
 * OVERLAY_TOKENS above (such as HEATING_TYPE's gas burner) are a deliberate choice and may be grey.
 */
const QUAL_CYCLE: readonly DvToken[] = [
    "--dv-qual-1",
    "--dv-qual-2",
    "--dv-qual-3",
    "--dv-qual-4",
    "--dv-qual-5",
    "--dv-qual-6",
    "--dv-qual-7",
    "--dv-qual-violet",
]

/** How many colours the data-driven layers cycle through before a colour repeats. */
export const CATEGORICAL_COLOUR_COUNT = QUAL_CYCLE.length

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

/**
 * Classes whose outline has a colour of its own. Every other class is outlined in its fill colour. The
 * white first class of AMOUNT_RAMP needs this: a white outline around a white fill disappears on a light
 * map.
 */
const AMOUNT_RAMP_LINES: Readonly<Record<number, DvToken>> = {
    1: "--dv-pv-overlay-1-line",
}
const OVERLAY_LINE_TOKENS: Readonly<
    Partial<Record<MapOverlay, Readonly<Record<number, DvToken>>>>
> = {
    ELECTRICITY_CONSUMPTION: AMOUNT_RAMP_LINES,
    PV_PRODUCTION: AMOUNT_RAMP_LINES,
    SELF_CONSUMPTION: AMOUNT_RAMP_LINES,
    HEAT_STRATEGY: { 9: "--dv-pv-overlay-1-line" },
    HEATING_TYPE: { 10: "--dv-pv-overlay-1-line", 12: "--dv-pv-overlay-1-line" },
}

/** The token for the outline of one class of one layer: its own line colour, or else its fill colour. */
export function overlayLineToken(
    id: MapOverlay | string | null | undefined,
    rank: number,
): DvToken {
    const own = id ? OVERLAY_LINE_TOKENS[id as MapOverlay]?.[rank] : undefined
    return own ?? overlayToken(id, rank)
}

/** The outline colour as a CSS value, but only for a class that has one of its own. */
export function overlayOwnLineVar(
    id: MapOverlay | string | null | undefined,
    rank: number,
): string | undefined {
    const own = id ? OVERLAY_LINE_TOKENS[id as MapOverlay]?.[rank] : undefined
    return own ? `var(${own})` : undefined
}

/** How many classes this layer's token list declares; 0 = data-driven (GRID_NEIGHBOURS). */
export function overlayClassCount(
    id: MapOverlay | string | null | undefined,
): number {
    return (id ? OVERLAY_TOKENS[id as MapOverlay]?.length : 0) ?? 0
}
