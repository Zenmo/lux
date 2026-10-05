// sunClock.svelte.js — THE PLAYBACK CLOCK the sun reads. One shared state object, the same pattern
// as lib/theme.svelte.js: written by the controls, read by the map and the header.
//
// WHAT IT IS NOT. There is no simulation running behind this. The engine computes the whole year in
// one shot (35 040 quarter-hours, one payload) and ships no clock, no progress feed and no
// timestamps. So this is a CURSOR over a year that has already been computed — "while the year plays
// back", not "while the simulation runs". Whoever wires the charts' marker later reads the same
// `hour` and the two instruments will stand at the same moment by construction.
//
// WHY `hour` AND NOT `step`. The engine's own contract is in hours: `runStartTime_h: 0`,
// `runEndTime_h: 8760`, `timeStep_h: 0.25`. The cursor stays in exactly that unit, but it only ever
// stands ON the engine's time step (`stepH`, fed from `timeParameters.timeStep_h`): every write snaps
// to it and playback moves in whole steps, so the time the header shows is always a row the engine
// actually computed. No second time base is invented.
//
// SPEED. Counted in SIMULATED MINUTES PER REAL SECOND, from a slow 3.75 up to a day a second; 15 (one
// quarter-hour step a second) is where it opens. The timer never ticks more than 10 times a second —
// a faster speed moves more whole steps per tick instead. That matters: roofs.js deliberately does not
// ask for continuous repainting, because a 60-per-second loop gave a subtle flicker under the
// half-transparent panels and drained the battery.
//
// THE SHADOWS (the sun lighting on the map) are a separate switch on top of the clock, and they only
// follow it under three conditions at once: the switch is on, Profielen stands on Periode Live
// (`liveView`, written by the results column), and the year plays at SHADOW_MAX_SPEED or slower.
// `shadowHour` is the moment they were last drawn at. Pausing keeps it, so the map holds the last
// shadow it showed; playing faster than the limit clears it, and so does switching the shadows off.
// Leaving Live only hides them — come back, and they are as you left them.
//
// WHEN NOTHING IS PLAYING, NOTHING RUNS. `pause()` clears the timer; there is no idle interval and
// no repaint request. Hiding the tab pauses too (a hidden tab must not burn a phone battery
// animating a sun nobody is looking at); it does not auto-resume, so coming back you are exactly
// where you left, with the play button plainly showing "paused".

import { HOURS_IN_YEAR, HOUR_STEP } from "./solar.js"
import { tf } from "../i18n/labels"

/** 21 Jun 2025, 13:00 — day 172, hour 4117, engine step 16468. */
export const SUN_DEFAULT_HOUR = 171 * 24 + 13
// WHY THE LONGEST DAY AND NOT HOUR 0. Hour 0 is 1 January 00:00: pitch dark, deep winter. Opening
// there would mean the app's own front page changes into a night scene, for everybody, before anyone
// asked for a sun. At 21 Jun 13:00 the sun stands 58° up, which puts every ground property at its
// MapLibre default and the roof lighting at the values the app already shipped — so the map at load
// looks like the map that was signed off. The light's direction rests at this moment whenever the
// shadows are not showing (see MapView's `sunNow`).

/** Playback speeds in simulated minutes per real second, slowest first. */
export const SPEEDS = [3.75, 7.5, 15, 30, 60, 180, 360, 1440]
/** Where the clock opens: one quarter-hour step per second. */
export const DEFAULT_SPEED = 15
/** The fastest speed at which the shadows still show and follow the clock. */
export const SHADOW_MAX_SPEED = 15
/** The timer never ticks faster than this; a faster speed moves more whole steps per tick. */
const MAX_TICKS_PER_SECOND = 10

export const sunClock = $state({
    /** 0…8760, always a whole number of `stepH`, in the engine's own hour base. */
    hour: SUN_DEFAULT_HOUR,
    playing: false,
    /** Simulated minutes per real second — one of SPEEDS. */
    speed: DEFAULT_SPEED,
    /** The engine's time step in hours (`timeParameters.timeStep_h`); the clock only stands on it. */
    stepH: HOUR_STEP,
    /** Written by MapView: a data layer is active, so the light is held neutral (the instrument rule). */
    neutral: false,
    /**
     * THE SHADOW SWITCH — off by default, and offered only on Profielen with Periode Live.
     *
     * DELIBERATELY NOT REMEMBERED across reloads, unlike the theme and the basemap. Remembering it would
     * mean a reload can bring back unwanted lighting behaviour without anyone asking for it; "default
     * off" then only holds on the very first visit, which is not what off means.
     */
    enabled: false,
    /** Profielen stands on Periode Live in the results column. Written by ChartView. */
    liveView: false,
    /** The hour the shadows were last drawn at; null = none drawn. Pausing keeps it. */
    shadowHour: null as number | null,
})

let timer: number | null = null
let visibilityHooked = false

const wrap = (h: number) =>
    ((h % HOURS_IN_YEAR) + HOURS_IN_YEAR) % HOURS_IN_YEAR

/** Move the cursor, snapped to the engine's time step. Pausing is the caller's choice, not a side effect. */
export function setHour(h: number) {
    const step = sunClock.stepH
    sunClock.hour = wrap(Math.round((Number(h) || 0) / step) * step)
}

/** Jump to an engine step index directly. */
export function setStep(step: number) {
    setHour(Math.round(Number(step) || 0) * sunClock.stepH)
}

/** The run's time step, from `timeParameters.timeStep_h`. Anything unusable keeps the current one. */
export function setTimeStep(stepH: number | null | undefined) {
    const next = Number(stepH)
    if (!(next > 0) || next === sunClock.stepH) {
        return
    }
    sunClock.stepH = next
    setHour(sunClock.hour)
    if (sunClock.playing) {
        schedule()
    }
}

/** Are the shadows on the map right now? MapView lights the map from this and nothing else. */
export function shadowsVisible() {
    return sunClock.enabled && sunClock.liveView && sunClock.shadowHour != null
}

/**
 * Bring `shadowHour` in line with the clock after anything that could change it. Only while the shadows
 * are on AND Live is chosen: away from Live they keep the moment they were left at.
 */
function followShadows() {
    if (!sunClock.enabled || !sunClock.liveView || !sunClock.playing) {
        return
    }
    sunClock.shadowHour =
        sunClock.speed <= SHADOW_MAX_SPEED ? sunClock.hour : null
}

/** Switch the shadows on or off. Off forgets the last moment they were drawn at. */
export function setSunEnabled(on: boolean) {
    const next = !!on
    if (sunClock.enabled === next) {
        return
    }
    sunClock.enabled = next
    if (next) {
        followShadows()
    } else {
        sunClock.shadowHour = null
    }
}

export function toggleSun() {
    setSunEnabled(!sunClock.enabled)
}

/** Written by the results column: is Profielen standing on Periode Live? */
export function setLiveView(on: boolean) {
    const next = !!on
    if (sunClock.liveView === next) {
        return
    }
    sunClock.liveView = next
    followShadows()
}

const hidden = () => typeof document !== "undefined" && document.hidden

/** (Re)start the timer for the current speed and step: whole steps per tick, at most 10 ticks a second. */
function schedule() {
    if (timer) {
        clearInterval(timer)
    }
    const stepsPerSecond = sunClock.speed / (sunClock.stepH * 60)
    const stepsPerTick = Math.max(
        1,
        Math.ceil(stepsPerSecond / MAX_TICKS_PER_SECOND),
    )
    timer = setInterval(
        () => {
            // ALSO checked per tick, not only on the visibilitychange event: a tab already hidden when play()
            // ran fires no event, so the event alone would leave the clock running — and a hidden tab is
            // exactly where the browser throttles the timer, wasting battery on an animation nobody sees.
            if (hidden()) {
                pause()
                return
            }
            setHour(sunClock.hour + stepsPerTick * sunClock.stepH)
            followShadows()
        },
        (1000 * stepsPerTick) / stepsPerSecond,
    )
}

export function play() {
    if (sunClock.playing) {
        return
    }
    sunClock.playing = true
    if (!visibilityHooked && typeof document !== "undefined") {
        // A hidden tab pauses. No auto-resume: you come back to the moment you left.
        document.addEventListener("visibilitychange", () => {
            if (document.hidden) {
                pause()
            }
        })
        visibilityHooked = true
    }
    setHour(sunClock.hour)
    followShadows()
    schedule()
}

/** Stop the clock. The shadows stay where they were last drawn. */
export function pause() {
    if (timer) {
        clearInterval(timer)
        timer = null
    }
    sunClock.playing = false
}

export function togglePlay() {
    if (sunClock.playing) {
        pause()
    } else {
        play()
    }
}

/** Set the speed to one of SPEEDS; a running clock carries on at the new pace straight away. */
export function setSpeed(speed: number) {
    if (!SPEEDS.includes(speed) || speed === sunClock.speed) {
        return
    }
    sunClock.speed = speed
    if (sunClock.playing) {
        schedule()
        followShadows()
    }
}

export const canSlower = () => SPEEDS.indexOf(sunClock.speed) > 0
export const canFaster = () =>
    SPEEDS.indexOf(sunClock.speed) < SPEEDS.length - 1
export function slower() {
    if (canSlower()) {
        setSpeed(SPEEDS[SPEEDS.indexOf(sunClock.speed) - 1])
    }
}
export function faster() {
    if (canFaster()) {
        setSpeed(SPEEDS[SPEEDS.indexOf(sunClock.speed) + 1])
    }
}

const nlSpeed = new Intl.NumberFormat("nl-NL", { maximumFractionDigits: 2 })
/** A speed as simulated time per real second, in the largest whole unit: "3,75 min/s", "3 uur/s", "1 dag/s". */
export function formatSpeed(speed: number) {
    if (speed < 60) {
        return tf("sun.speed.min", { n: nlSpeed.format(speed) })
    }
    if (speed < 1440) {
        return tf("sun.speed.hour", { n: nlSpeed.format(speed / 60) })
    }
    return tf("sun.speed.day", { n: nlSpeed.format(speed / 1440) })
}

/** Jump back to the moment the app opens at. */
export function resetHour() {
    setHour(SUN_DEFAULT_HOUR)
}

// DEBUG HANDLE, alongside window.__zeroMap / __zeroOverlay / __zeroSun (same reasoning: the map is
// WebGL, so a screenshot freezes it, and a readable handle is the only honest way to check it). With
// no year scrubber in the UI, `window.__zeroSunClock.setHour(4117)` jumps straight to any given moment
// (sunrise, dusk, midnight), keeping the lighting ramp checkable.
if (typeof window !== "undefined") {
    window.__zeroSunClock = {
        clock: sunClock,
        setHour,
        setStep,
        setTimeStep,
        play,
        pause,
        togglePlay,
        setSpeed,
        slower,
        faster,
        setSunEnabled,
        toggleSun,
        setLiveView,
        shadowsVisible,
    }
}
