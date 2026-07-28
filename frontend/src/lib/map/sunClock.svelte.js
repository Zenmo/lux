// sunClock.svelte.js — THE PLAYBACK CLOCK. One shared state object, the same pattern as
// lib/theme.svelte.js: written by the controls, read by everything that has to stand at a moment.
//
// WHAT READS IT, both of them:
//   1. THE MAP'S LIGHT — MapView turns `hour` into a sun position (solar.js) and a look (sunLight.js).
//   2. THE LIVE CHART — LiveSimChart draws the computed year up to `hour` and puts its "now" marker
//      there; LiveSimControls is its play/pause, speed, scrubber and read-out.
// Both read the SAME number, so the sun on the map and the marker in the chart stand at the same
// moment by construction — no second cursor, no syncing code.
//
// WHAT IT IS NOT. There is no simulation running behind this. The engine computes the whole year in
// one shot (35 040 quarter-hours, one payload) and ships no clock, no progress feed and no
// timestamps. So this is a CURSOR over a year that has already been computed — "while the year plays
// back", not "while the simulation runs". The chart's caption says exactly that, in both languages.
//
// WHY `hour` AND NOT `step`. The engine's own contract is in hours: `runStartTime_h: 0`,
// `runEndTime_h: 8760`, `timeStep_h: 0.25`. A sun moves continuously, so the cursor is a float in
// exactly that unit, and `momentOf(hour).step` hands back the engine's 0…35039 index for anyone who
// needs the data row. No second time base is invented.
//
// SPEED. One simulated day per 20 real seconds at 1x — the figure the research note used to describe
// the demo — driven by a 10 Hz timer, NOT a 60 Hz animation loop. That matters: roofs.js deliberately
// does not ask for continuous repainting, because a 60-per-second loop gave a subtle flicker under
// the half-transparent panels and drained the battery. Ten frames a second is plenty for a sun.
// `speed` is a MULTIPLIER on the step, never on the timer: the period stays 100 ms at every speed, so
// 12x costs exactly as many ticks per second as 0.5x and only the distance per tick changes.
//
// WHY THERE IS NO LONGER A "SUN MUST BE ON" GUARD. `play()` used to refuse while the map's sun
// lighting was switched off, and switching the lighting off used to pause. That was right while the
// clock drove nothing but the light. It is wrong now: the chart has to play whether or not the map is
// lit, and with the guard in place the play button did nothing at all out of the box (the sun ships
// OFF). The work the guard was protecting against is instead removed at the reader: MapView's sun
// derived returns before it reads `hour` while `enabled` is false, so a clock running for the chart
// costs the map nothing — no sun position computed, no light written, no repaint asked for.
//
// WHEN NOTHING IS PLAYING, NOTHING RUNS. `pause()` clears the timer; there is no idle interval and
// no repaint request. Hiding the tab pauses too (a hidden tab must not burn a phone battery
// animating a year nobody is looking at); it does not auto-resume, so coming back you are exactly
// where you left, with the play button plainly showing "paused".

import { HOURS_IN_YEAR, HOUR_STEP } from './solar.js'

/** 21 Jun 2025, 13:00 — day 172, hour 4117, engine step 16468. */
export const SUN_DEFAULT_HOUR = 171 * 24 + 13
// WHY THE LONGEST DAY AND NOT HOUR 0. Hour 0 is 1 January 00:00: pitch dark, deep winter. Opening
// there would mean the app's own front page changes into a night scene, for everybody, before anyone
// asked for a sun. At 21 Jun 13:00 the sun stands 58° up, which puts every ground property at its
// MapLibre default and the roof lighting at the values the app already shipped — so the map at load
// looks like the map that was signed off, and the demo is one click away instead of in your face.

/** Timer period in ms — 10 ticks per second. */
export const TICK_MS = 100
/** Simulated hours per real second, and per tick: one simulated day per 20 real seconds. */
export const HOURS_PER_SECOND = 24 / 20
export const HOURS_PER_TICK = (HOURS_PER_SECOND * TICK_MS) / 1000
export const SPEED_LABEL = '1 dag / 20 s'
/**
 * The four playback speeds, as multipliers of the 1x above (1x = 1.2 simulated hours per real second,
 * so these are 0.6 / 1.2 / 4.8 / 14.4 h per second). The timer period never changes — see the header.
 */
export const SPEED_STEPS = [0.5, 1, 4, 12]
/** The four chart windows the cursor can be read in. `grow` = the whole year, drawn up to the cursor. */
export const WINDOW_MODES = ['grow', 'day', 'week', 'month']

export const sunClock = $state({
  /** 0…8760, float, in the engine's own hour base. */
  hour: SUN_DEFAULT_HOUR,
  playing: false,
  /** Written by MapView: a data layer is active, so the light is held neutral (the instrument rule). */
  neutral: false,
  /**
   * IS THE SUN LIGHTING SWITCHED ON AT ALL? — off by default (Auke, 27 July).
   *
   * Auke's report was "the sun is flickering". Whatever the cause turns out to be, a demo feature may
   * not sit in the way of the app that ships, so the sun is now a control you switch ON: out of the box
   * the map is lit exactly as it was before the sun unit existed (sunLight.js returns its NEUTRAL row
   * whenever this is false), and nothing about the light can move, because nothing about the light is
   * being written.
   *
   * DELIBERATELY NOT REMEMBERED across reloads, unlike the theme and the basemap. Remembering it would
   * mean a reload can bring the flicker back without anyone asking for it; "default off" then only holds
   * on the very first visit, which is not what off means.
   *
   * IT NO LONGER STOPS THE CLOCK. The clock also drives the live chart now, so "the map is not lit" and
   * "nothing is playing" are two different statements and this flag only makes the first one.
   */
  enabled: false,
  /** Playback speed as a multiplier of 1x; one of SPEED_STEPS. */
  speed: 1,
  /** Which slice of the year the live chart shows: 'grow' | 'day' | 'week' | 'month'. */
  window: 'grow',
})

/**
 * Switch the sun lighting on or off. It does NOT pause: playback belongs to the chart as much as to the
 * map, and the map costs nothing while this is false — MapView's sun derived returns before it reads
 * `hour`, so no position is computed and no light is written.
 */
export function setSunEnabled(on) {
  const next = !!on
  if (sunClock.enabled === next) return
  sunClock.enabled = next
}

/** Pick a playback speed. An unknown value falls back to 1x rather than inventing a speed. */
export function setSpeed(mult) {
  const m = Number(mult)
  sunClock.speed = SPEED_STEPS.includes(m) ? m : 1
}

/** Pick the chart window. An unknown value is ignored, so a typo cannot blank the chart. */
export function setWindow(w) {
  if (WINDOW_MODES.includes(w)) sunClock.window = w
}

export function toggleSun() {
  setSunEnabled(!sunClock.enabled)
}

let timer = null
let visibilityHooked = false

const wrap = (h) => ((h % HOURS_IN_YEAR) + HOURS_IN_YEAR) % HOURS_IN_YEAR

/** Move the cursor (scrubbing, or a jump). Pausing is the caller's choice, not a side effect. */
export function setHour(h) {
  sunClock.hour = wrap(Number(h) || 0)
}

/** Snap to the engine's own 15-minute grid — used by the scrubber, so a dragged moment is a real row. */
export function setStep(step) {
  setHour(Math.round(Number(step) || 0) * HOUR_STEP)
}

const hidden = () => typeof document !== 'undefined' && document.hidden

export function play() {
  if (sunClock.playing) return
  sunClock.playing = true
  if (!visibilityHooked && typeof document !== 'undefined') {
    // A hidden tab pauses. No auto-resume: you come back to the moment you left.
    document.addEventListener('visibilitychange', () => { if (document.hidden) pause() })
    visibilityHooked = true
  }
  timer = setInterval(() => {
    // ALSO check per tick, not only on the visibilitychange event. Measured 26 Jul: a tab that was
    // ALREADY hidden when play() ran fires no event, so the event alone left the clock running — and
    // a hidden tab is exactly where the browser throttles a 100 ms timer to 1 000 ms, which is a
    // battery cost for an animation nobody is looking at.
    if (hidden()) { pause(); return }
    // The speed is read HERE, per tick, not captured when play() ran — so changing speed mid-playback
    // takes effect on the next tick without restarting the timer.
    sunClock.hour = wrap(sunClock.hour + HOURS_PER_TICK * sunClock.speed)
  }, TICK_MS)
}

export function pause() {
  if (timer) { clearInterval(timer); timer = null }
  sunClock.playing = false
}

export function togglePlay() {
  if (sunClock.playing) pause(); else play()
}

/** Jump back to the moment the app opens at. */
export function resetHour() {
  setHour(SUN_DEFAULT_HOUR)
}

// DEBUG-HANDLE, naast window.__zeroMap / __zeroOverlay / __zeroSun (dezelfde afspraak: de kaart is
// WebGL, dus een screenshot bevriest en de enige eerlijke meting is een uitleesbare handle).
// Hij is er sinds 27 juli om één concrete reden: de jaarschuif is met het zwevende zonpaneel verdwenen,
// dus een willekeurig moment — zonsopgang, schemer, middernacht — is vanuit de app niet meer aan te
// wijzen. `window.__zeroSunClock.setHour(4117)` doet dat wel, en daarmee blijft de licht-ramp meetbaar.
if (typeof window !== 'undefined') {
  window.__zeroSunClock = {
    clock: sunClock, setHour, setStep, play, pause, togglePlay, setSunEnabled, toggleSun,
    // Sinds 28 juli ook de twee nieuwe knoppen: `setSpeed(4); play()` en een uur later opnieuw
    // `clock.hour` uitlezen is de meting waarmee de snelheid controleerbaar is zonder screenshot.
    setSpeed, setWindow,
  }
}
