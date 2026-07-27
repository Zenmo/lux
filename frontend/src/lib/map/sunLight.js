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
// app's own shipped lighting: pure white, full ambient, every ground property back at its MapLibre
// default, AND the cast shadow at strength 0 (27 Jul — a shadow across a data-coloured roof darkens
// the value just as surely as a tinted light does). The sun's DIRECTION still follows the clock
// (white light on a coloured surface scales brightness, it cannot shift the hue), so the demo keeps
// moving while the data keeps its colours. The control says so in words — see SunClock.svelte.
//
// EVERY NUMBER AT el >= 20° EQUALS WHAT THE APP SHIPPED BEFORE THIS UNIT (ambient #ffffff at 1.7,
// sun 1.3, and the three ground properties at their defaults 1 / 0 / 0). That is deliberate: at
// midday the view is the view Auke already signed off on, and only the sun's direction is new.

// THE MASTER SWITCH (Auke, 27 July). The sun is off by default now, and "off" is defined right here:
// `sunLook()` hands back the NEUTRAL row — the exact lighting the app shipped before the sun unit —
// so with the switch off not a single light, colour or ground property is ever written to a moving
// value. That is a one-line definition on purpose: there is then no second code path that could
// half-light the map. `off` stays an ordinary argument, so the ramp is still testable without a clock.
import { sunClock } from './sunClock.svelte.js'
import { HORIZON_DEG } from './solar.js'

/** Ramp break points, in degrees of sun height. Named so the read-out and this table cannot drift. */
export const PHASE_BREAKS = { night: -6, horizon: HORIZON_DEG, golden: 6 }

/** The phase in one Dutch word — the colour-free carrier of "what time of day is this". */
export function phaseOf(elevation) {
  // A-16 sweep: the phase is now the string-table ROW NAME, so the caller reads it with `t()` and the word
  // follows the NL/EN switch. The four rows are `sun.phase.night|twilight|golden|day`.
  if (elevation < PHASE_BREAKS.night) return 'sun.phase.night'
  if (elevation < PHASE_BREAKS.horizon) return 'sun.phase.twilight'
  if (elevation < PHASE_BREAKS.golden) return 'sun.phase.golden'
  return 'sun.phase.day'
}

// ── The ramp table. One row per anchor height; everything between rows is interpolated. ──────────
// el      = sun height in degrees
// amb/ambI = three.js AmbientLight colour + intensity   (3D+ roofs)
// sun/sunI = three.js DirectionalLight colour + intensity (3D+ roofs)
// ml/mlI   = MapLibre light colour + intensity            (plain 3D extrusion)
// bri/sat/hue = raster-brightness-max / raster-saturation / raster-hue-rotate (the ground)
// shad     = strength of the CAST SHADOW in 3D+, 0…1                        (three.js only)
//
// THE SHADOW COLUMN (27 Jul, A-34 letter C) is the only one that is not a look but a switch as well:
// it goes into `light.shadow.intensity`, and at 0 nothing anywhere is shaded. It is 0 below the
// visual horizon for two reasons at once — there is no sun to cast one, and a sun ON the horizon
// throws a kilometre-long shadow that would run straight out of the shadow camera and be cut off
// mid-street. It ramps in over the golden hour and settles at 0.34 in full day, which is the ratio
// between our directional light (1.3) and the ambient it has to fight (1.7): a shadow you can read
// without the roof under it going black.
const RAMP = [
  { el: -90,    amb: '#4a5f80', ambI: 0.30, sun: '#ff8a3d', sunI: 0.00, ml: '#93a7c4', mlI: 0.10, bri: 0.34, sat: -0.45, hue: -14, shad: 0.00 },
  { el: -6,     amb: '#55688c', ambI: 0.42, sun: '#ff8a3d', sunI: 0.00, ml: '#9db0cb', mlI: 0.14, bri: 0.46, sat: -0.30, hue: -10, shad: 0.00 },
  { el: -0.833, amb: '#8497b3', ambI: 0.75, sun: '#ff8a3d', sunI: 0.55, ml: '#ffc38a', mlI: 0.28, bri: 0.72, sat: 0.10, hue: 8, shad: 0.00 },
  { el: 6,      amb: '#cfd8e6', ambI: 1.25, sun: '#ffb46b', sunI: 0.95, ml: '#ffe0bd', mlI: 0.40, bri: 0.92, sat: 0.06, hue: 4, shad: 0.22 },
  { el: 20,     amb: '#ffffff', ambI: 1.70, sun: '#fff0d9', sunI: 1.25, ml: '#ffffff', mlI: 0.50, bri: 1.00, sat: 0.00, hue: 0, shad: 0.32 },
  { el: 90,     amb: '#ffffff', ambI: 1.70, sun: '#fff6ea', sunI: 1.30, ml: '#ffffff', mlI: 0.50, bri: 1.00, sat: 0.00, hue: 0, shad: 0.34 },
]

/** What the app shipped before this unit — also exactly what the instrument rule falls back to.
 *  `shad: 0` is what makes the rule true for shadows as well: a shadow lying across a roof that is
 *  coloured BY DATA VALUE darkens that value, which is the one misreading this rule exists to stop. */
const NEUTRAL = { amb: '#ffffff', ambI: 1.7, sun: '#ffffff', sunI: 1.3, ml: '#ffffff', mlI: 0.5, bri: 1, sat: 0, hue: 0, shad: 0 }

const lerp = (a, b, t) => a + (b - a) * t
const hex2rgb = (h) => [parseInt(h.slice(1, 3), 16), parseInt(h.slice(3, 5), 16), parseInt(h.slice(5, 7), 16)]
const rgb2hex = (c) => '#' + c.map((v) => Math.round(Math.min(255, Math.max(0, v))).toString(16).padStart(2, '0')).join('')
const mixHex = (a, b, t) => rgb2hex(hex2rgb(a).map((v, i) => lerp(v, hex2rgb(b)[i], t)))

function rampAt(elevation) {
  const el = Math.max(-90, Math.min(90, elevation))
  let i = 0
  while (i < RAMP.length - 2 && el > RAMP[i + 1].el) i++
  const a = RAMP[i], b = RAMP[i + 1]
  const t = b.el === a.el ? 0 : (el - a.el) / (b.el - a.el)
  return {
    amb: mixHex(a.amb, b.amb, t), ambI: lerp(a.ambI, b.ambI, t),
    sun: mixHex(a.sun, b.sun, t), sunI: lerp(a.sunI, b.sunI, t),
    ml: mixHex(a.ml, b.ml, t), mlI: lerp(a.mlI, b.mlI, t),
    bri: lerp(a.bri, b.bri, t), sat: lerp(a.sat, b.sat, t), hue: lerp(a.hue, b.hue, t),
    shad: lerp(a.shad, b.shad, t),
  }
}

/**
 * The whole look for one sun height.
 * @param {number} elevation degrees above the horizon (negative = below)
 * @param {{neutral?: boolean, off?: boolean}} opts neutral = a data layer is active, so hold the
 *        shipped lighting; off = the sun switch itself is off (defaults to the shared clock's state)
 * @returns {{phase:string, neutral:boolean, off:boolean,
 *            roof:{ambientHex:string, ambientIntensity:number, sunHex:string, sunIntensity:number, shadow:number},
 *            mapLight:{color:string, intensity:number},
 *            ground:{brightnessMax:number, saturation:number, hueRotate:number}}}
 */
export function sunLook(elevation, { neutral = false, off = !sunClock.enabled } = {}) {
  const r = neutral || off ? NEUTRAL : rampAt(elevation)
  return {
    // The phase is the REAL one either way: the light may be held neutral, but the clock still tells
    // the truth about the hour it stands at.
    phase: phaseOf(elevation),
    // `neutral` stays what the READER needs to know — "this light is not following the sun" — so the
    // debug handle and any read-out keep telling the truth with the switch off.
    neutral: neutral || off,
    off,
    // `shadow` rides along in `roof` because it belongs to the same surface and the same call:
    // MapView spreads this whole block into setRoofSun(), so the shadow follows the light with no
    // extra wiring and can never drift out of step with it. With the switch off the ramp is NEUTRAL,
    // whose shadow is 0 — no light following the sun, so nothing to cast.
    roof: { ambientHex: r.amb, ambientIntensity: r.ambI, sunHex: r.sun, sunIntensity: r.sunI, shadow: r.shad },
    mapLight: { color: r.ml, intensity: r.mlI },
    ground: { brightnessMax: r.bri, saturation: r.sat, hueRotate: r.hue },
  }
}
