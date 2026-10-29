// sunLight.js — FROM A SUN HEIGHT TO A LOOK. Pure arithmetic: no three.js, no MapLibre, no DOM, so
// the ramp can be read, checked and printed on its own.
//
// solar.js says where the sun is. This file says what that should look like on the three surfaces we
// can actually light, and it is the file to edit when the dusk is too orange or the night too bright.
//
// THE THREE SURFACES, and why they behave differently (all measured in the 3D+ research note):
//   1. THE 3D+ ROOFS — three.js, drawn by us inside MapLibre's own canvas. We own the ambient light
//      here, so this is the ONLY surface that can go properly dark.
//   2. PLAIN 3D — MapLibre's fill-extrusion. Its whole lighting model is one line,
//      `clamp(dot(normal, lightpos), 0, 1)`, per corner, with ambient HARDCODED at 0.03 and shaded
//      faces tinted with the light's OPPOSITE colour. Consequence, and it is not a bug we can fix: a
//      warm sun pushes shadowed faces blue, and the blocks never go properly dark. Plain 3D can show
//      the sun's DIRECTION honestly and its night only as blue twilight.
//   3. THE GROUND — a raster tile layer, so time of day is three paint properties
//      (brightness-max, saturation, hue-rotate) and nothing has to be redrawn.
//
// THE INSTRUMENT RULE (`neutral: true`). When a data layer (kaartlaag) is active the buildings are
// coloured BY VALUE, and a sun that dims and tints them makes that value unreadable — the one risk
// the research called "the sun can break the instrument". So with a layer on, this file returns the
// app's own shipped lighting: pure white, full ambient, and every ground property back at its
// MapLibre default. The sun's DIRECTION still follows the clock (white light on a coloured surface
// scales brightness, it cannot shift the hue), so the demo keeps moving while the data keeps its
// colours. The control says so in words — see SunClock.svelte.
//
// EVERY NUMBER AT el >= 20° EQUALS WHAT THE APP SHIPPED BEFORE THIS UNIT (ambient #ffffff at 1.7,
// sun 1.3, and the three ground properties at their defaults 1 / 0 / 0). That is deliberate: at
// midday the view is the view Auke already signed off on, and only the sun's direction is new.

// THE MASTER SWITCH (Auke, 27 July). The sun is off by default now, and "off" is defined right here:
// `sunLook()` hands back the NEUTRAL row — the exact lighting the app shipped before the sun unit —
// so while the shadows are not showing not a single light, colour or ground property is ever written
// to a moving value. That is a one-line definition on purpose: there is then no second code path that
// could half-light the map. `off` stays an ordinary argument, so the ramp is still testable without a
// clock. WHEN the shadows show is sunClock.svelte.js' call (`shadowsVisible`), not this file's.
import { shadowsVisible } from "./sunClock.svelte.js"
import { HORIZON_DEG } from "./solar.js"

/** Ramp break points, in degrees of sun height. Named so the read-out and this table cannot drift. */
export const PHASE_BREAKS = { night: -6, horizon: HORIZON_DEG, golden: 6 }

/** The phase in one Dutch word — the colour-free carrier of "what time of day is this". */
export function phaseOf(elevation: number) {
    // A-16 sweep: the phase is now the string-table ROW NAME, so the caller reads it with `t()` and the word
    // follows the NL/EN switch. The four rows are `sun.phase.night|twilight|golden|day`.
    if (elevation < PHASE_BREAKS.night) {
        return "sun.phase.night"
    }
    if (elevation < PHASE_BREAKS.horizon) {
        return "sun.phase.twilight"
    }
    if (elevation < PHASE_BREAKS.golden) {
        return "sun.phase.golden"
    }
    return "sun.phase.day"
}

// ── The ramp table. One row per anchor height; everything between rows is interpolated. ──────────
// el      = sun height in degrees
// amb/ambI = three.js AmbientLight colour + intensity   (3D+ roofs)
// sun/sunI = three.js DirectionalLight colour + intensity (3D+ roofs)
// ml/mlI   = MapLibre light colour + intensity            (plain 3D extrusion)
// bri/sat/hue = raster-brightness-max / raster-saturation / raster-hue-rotate (the ground)
const RAMP = [
    {
        el: -90,
        amb: "#4a5f80",
        ambI: 0.3,
        sun: "#ff8a3d",
        sunI: 0.0,
        ml: "#93a7c4",
        mlI: 0.1,
        bri: 0.34,
        sat: -0.45,
        hue: -14,
    },
    {
        el: -6,
        amb: "#55688c",
        ambI: 0.42,
        sun: "#ff8a3d",
        sunI: 0.0,
        ml: "#9db0cb",
        mlI: 0.14,
        bri: 0.46,
        sat: -0.3,
        hue: -10,
    },
    {
        el: -0.833,
        amb: "#8497b3",
        ambI: 0.75,
        sun: "#ff8a3d",
        sunI: 0.55,
        ml: "#ffc38a",
        mlI: 0.28,
        bri: 0.72,
        sat: 0.1,
        hue: 8,
    },
    {
        el: 6,
        amb: "#cfd8e6",
        ambI: 1.25,
        sun: "#ffb46b",
        sunI: 0.95,
        ml: "#ffe0bd",
        mlI: 0.4,
        bri: 0.92,
        sat: 0.06,
        hue: 4,
    },
    {
        el: 20,
        amb: "#ffffff",
        ambI: 1.7,
        sun: "#fff0d9",
        sunI: 1.25,
        ml: "#ffffff",
        mlI: 0.5,
        bri: 1.0,
        sat: 0.0,
        hue: 0,
    },
    {
        el: 90,
        amb: "#ffffff",
        ambI: 1.7,
        sun: "#fff6ea",
        sunI: 1.3,
        ml: "#ffffff",
        mlI: 0.5,
        bri: 1.0,
        sat: 0.0,
        hue: 0,
    },
]

/** What the app shipped before this unit — also exactly what the instrument rule falls back to. */
const NEUTRAL = {
    amb: "#ffffff",
    ambI: 1.7,
    sun: "#ffffff",
    sunI: 1.3,
    ml: "#ffffff",
    mlI: 0.5,
    bri: 1,
    sat: 0,
    hue: 0,
}

const lerp = (start: number, end: number, ratio: number) =>
    start + (end - start) * ratio
const hex2rgb = (hex: string) => [
    parseInt(hex.slice(1, 3), 16),
    parseInt(hex.slice(3, 5), 16),
    parseInt(hex.slice(5, 7), 16),
]
const rgb2hex = (rgb: number[]) =>
    "#"
    + rgb
        .map((channel) =>
            Math.round(Math.min(255, Math.max(0, channel)))
                .toString(16)
                .padStart(2, "0"),
        )
        .join("")
const mixHex = (hexA: string, hexB: string, ratio: number) =>
    rgb2hex(
        hex2rgb(hexA).map((channel, index) =>
            lerp(channel, hex2rgb(hexB)[index], ratio),
        ),
    )

function rampAt(elevation: number) {
    const elevationDeg = Math.max(-90, Math.min(90, elevation))
    let index = 0
    while (index < RAMP.length - 2 && elevationDeg > RAMP[index + 1].el) {
        index++
    }
    const rowA = RAMP[index],
        rowB = RAMP[index + 1]
    const ratio =
        rowB.el === rowA.el ? 0 : (elevationDeg - rowA.el) / (rowB.el - rowA.el)
    return {
        amb: mixHex(rowA.amb, rowB.amb, ratio),
        ambI: lerp(rowA.ambI, rowB.ambI, ratio),
        sun: mixHex(rowA.sun, rowB.sun, ratio),
        sunI: lerp(rowA.sunI, rowB.sunI, ratio),
        ml: mixHex(rowA.ml, rowB.ml, ratio),
        mlI: lerp(rowA.mlI, rowB.mlI, ratio),
        bri: lerp(rowA.bri, rowB.bri, ratio),
        sat: lerp(rowA.sat, rowB.sat, ratio),
        hue: lerp(rowA.hue, rowB.hue, ratio),
    }
}

function withSolarIntensity(
    ramp: ReturnType<typeof rampAt>,
    solarIntensity_fr: number | null,
) {
    if (solarIntensity_fr == null) {
        return ramp
    }
    const fraction = Math.max(0, Math.min(1, solarIntensity_fr))
    return {
        ...ramp,
        sunI: lerp(RAMP[0].sunI, NEUTRAL.sunI, fraction),
        mlI: lerp(RAMP[0].mlI, NEUTRAL.mlI, fraction),
    }
}

/**
 * The whole look for one sun height.
 * @param elevation degrees above the horizon (negative = below)
 * @param opts neutral = a data layer is active, so hold the shipped lighting; off = the shadows are
 *        not showing (defaults to the shared clock's state)
 */
export function sunLook(
    elevation: number,
    {
        neutral = false,
        off = !shadowsVisible(),
        solarIntensity_fr = null,
    }: {
        neutral?: boolean
        off?: boolean
        solarIntensity_fr?: number | null
    } = {},
) {
    const ramp =
        neutral || off
            ? NEUTRAL
            : withSolarIntensity(rampAt(elevation), solarIntensity_fr)
    return {
        // The phase is the REAL one either way: the light may be held neutral, but the clock still tells
        // the truth about the hour it stands at.
        phase: phaseOf(elevation),
        // `neutral` stays what the READER needs to know — "this light is not following the sun" — so the
        // debug handle and any read-out keep telling the truth with the switch off.
        neutral: neutral || off,
        off,
        roof: {
            ambientHex: ramp.amb,
            ambientIntensity: ramp.ambI,
            sunHex: ramp.sun,
            sunIntensity: ramp.sunI,
        },
        mapLight: { color: ramp.ml, intensity: ramp.mlI },
        ground: {
            brightnessMax: ramp.bri,
            saturation: ramp.sat,
            hueRotate: ramp.hue,
        },
    }
}
