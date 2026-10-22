// sunClock.svelte.ts — Shared state for the simulation clock, playback controls, and map shadows.
// Driven by the backend's live simulation (`/live/*` and the SSE stream), read by the map and the header.
//
// Speed is counted in simulated minutes per real second, from 15 (one time step) up to a day per second; 360
// (six simulated hours per second, the backend's default) is where it opens.
//
// The shadows (the sun lighting on the map) are a separate switch on top of the clock, and they only
// follow it under three conditions at once: the switch is on, Profielen stands on Periode Live
// (`liveView`, written by the results column), and the year plays at SHADOW_MAX_SPEED or slower.
// `shadowHour` is the moment they were last drawn at. Pausing keeps it, so the map holds the last
// shadow it showed; playing faster than the limit clears it, and so does switching the shadows off.
// Leaving Live only hides them — come back, and they are as you left them.
//
// Hiding the browser tab pauses the live simulation so a background tab does not keep the engine ticking
// for an animation nobody is looking at. It does not auto-resume.

import {
    createLiveDataRequest,
    createLiveSpeedRequest,
    Direction,
    EnergyCarrier,
    LiveDataScope,
    liveEventTimeStamp,
    liveEventTimeStep,
    liveStateSimulationTimePerSecond,
    liveStateTimeStamp,
    liveStateTimeStep,
    SplitOrSum,
    streamLiveData,
    type LiveDataEvent,
    type LiveState,
} from "lux-shared"
import { client } from "../client.js"
import { HOURS_IN_YEAR, HOUR_STEP, SIM_YEAR } from "./solar.js"
import { tf } from "../i18n/labels"

export const SIM_TIMEZONE = "Europe/Amsterdam"

/** 21 Jun 2025, 13:00 — day 172, hour 4117, engine step 16468. */
export const SUN_DEFAULT_HOUR = 171 * 24 + 13
// Hour 0 is 1 January 00:00 (night in winter). At 21 Jun 13:00 the sun stands 58° up, which puts
// every ground property at its MapLibre default and the roof lighting at the default daytime values.
// The light's direction rests at this moment whenever the shadows are not showing (see MapView's `sunNow`).

/** Playback speeds in simulated minutes per real second, slowest first: one time step a second at the least. */
export const SPEEDS = [15, 30, 60, 180, 240, 360, 1440]
/** Where the clock opens: 6 simulated hours per real second (matches backend default). */
export const DEFAULT_SPEED = 360
/** The fastest speed at which the shadows still show and follow the clock. */
export const SHADOW_MAX_SPEED = 15

export const sunClock = $state({
    /** 0…8760, always a whole number of `stepH`, in the engine's own hour base. */
    hour: 0,
    /** Current simulated instant from the backend, or null before the first state arrives. */
    timeStamp: null as Temporal.Instant | null,
    /** Simulation start year, read from the backend's timestamp. */
    year: SIM_YEAR,
    playing: false,
    /** Simulated minutes per real second — one of SPEEDS. */
    speed: DEFAULT_SPEED,
    /** The engine's time step in hours (`timeParameters.timeStep_h`); the clock only stands on it. */
    stepH: HOUR_STEP,
    /** Written by MapView: a data layer is active, so the light is held neutral (the instrument rule). */
    neutral: false,
    /**
     * The shadow switch — off by default, and offered only on Profielen with Periode Live.
     * Deliberately not remembered across reloads, unlike the theme and the basemap.
     */
    enabled: false,
    /** Profielen stands on Periode Live in the results column. Written by ChartView. */
    liveView: false,
    /** The hour the shadows were last drawn at; null = none drawn. Pausing keeps it. */
    shadowHour: null as number | null,
})

let activeDataset = ""
let requestSequence = 0
let streamToken = 0
let visibilityHooked = false

const wrap = (hour: number) =>
    ((hour % HOURS_IN_YEAR) + HOURS_IN_YEAR) % HOURS_IN_YEAR

function closestSpeed(minutesPerSecond: number): number {
    let best = SPEEDS[0]
    let bestDifference = Math.abs(minutesPerSecond - best)
    for (const candidate of SPEEDS) {
        const difference = Math.abs(minutesPerSecond - candidate)
        if (difference < bestDifference) {
            best = candidate
            bestDifference = difference
        }
    }
    return best
}

/**
 * Convert a `Temporal.Instant` into hours since Jan 1st 00:00 in Europe/Amsterdam,
 * matching `J_TimeParameters.startOfYear()`.
 */
export function hourOfYearFromInstant(instant: Temporal.Instant): {
    hour: number
    year: number
} {
    const zonedDateTime = instant.toZonedDateTimeISO(SIM_TIMEZONE)
    const startOfYear = Temporal.ZonedDateTime.from({
        timeZone: SIM_TIMEZONE,
        year: zonedDateTime.year,
        month: 1,
        day: 1,
        hour: 0,
        minute: 0,
        second: 0,
        millisecond: 0,
        microsecond: 0,
        nanosecond: 0,
    }).toInstant()
    const elapsedHours = instant.since(startOfYear).total({ unit: "hours" })
    return { hour: elapsedHours, year: zonedDateTime.year }
}

/** Update the clock's timestamp and hour from a backend `Temporal.Instant`. */
export function applyInstant(instant: Temporal.Instant) {
    sunClock.timeStamp = instant
    const { hour, year } = hourOfYearFromInstant(instant)
    sunClock.year = year
    setHour(hour)
    followShadows()
}

function applyLiveState(state: LiveState) {
    const stepHours = liveStateTimeStep(state).total({ unit: "hours" })
    if (stepHours > 0) {
        sunClock.stepH = stepHours
    }
    const speedMinutes = liveStateSimulationTimePerSecond(state).total({
        unit: "minutes",
    })
    if (speedMinutes > 0) {
        sunClock.speed = closestSpeed(speedMinutes)
    }
    sunClock.playing = state.running
    applyInstant(liveStateTimeStamp(state))
}

/**
 * Compute the simulated time of the next tick after all points in `event` have completed.
 *
 * `event.timeStamp` is the timestamp of the first point (`t_0`); after `count` points of `timeStep`,
 * the next tick stands at `t_0 + count * timeStep`, matching `LiveState.timeStamp`.
 */
function nextTickInstantOfEvent(event: LiveDataEvent): Temporal.Instant {
    const start = liveEventTimeStamp(event)
    const step = liveEventTimeStep(event)
    const series = event.timeSeriesArray
    const count = series.length > 0 ? series[0].valuesKwArray.length : 0
    if (count <= 0) {
        return start
    }
    const stepNanoseconds = step.total({ unit: "nanoseconds" })
    const offsetNanoseconds = Math.round(count * stepNanoseconds)
    return start.add(
        Temporal.Duration.from({ nanoseconds: offsetNanoseconds }),
    )
}

async function runClockStream(dataset: string, token: number) {
    const request = createLiveDataRequest({
        scope: new LiveDataScope.Model(),
        directions: [Direction.NET_LOAD],
        energyCarriers: [EnergyCarrier.ELECTRICITY],
        splitOrSum: SplitOrSum.SPLIT,
        lookBackDuration: Temporal.Duration.from({ seconds: 0 }),
    })
    try {
        for await (const event of streamLiveData(
            client.liveClient,
            dataset,
            request,
        )) {
            if (token !== streamToken || dataset !== activeDataset) {
                break
            }
            applyInstant(nextTickInstantOfEvent(event))
        }
    } catch (error) {
        if (token === streamToken && dataset === activeDataset) {
            console.error("[live-clock] stream error", error)
        }
    }
}

/** Move the cursor, snapped to the engine's time step. Pausing is the caller's choice, not a side effect. */
export function setHour(hour: number) {
    const step = sunClock.stepH
    sunClock.hour = wrap(Math.round((Number(hour) || 0) / step) * step)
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
}

/** Are the shadows on the map right now? MapView lights the map from this and nothing else. */
export function shadowsVisible() {
    return sunClock.enabled && sunClock.liveView && sunClock.shadowHour != null
}

/**
 * Bring `shadowHour` in line with the clock after anything that could change it. Only while the shadows
 * are on and Live is chosen: away from Live they keep the moment they were left at.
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

function ensureVisibilityHook() {
    if (!visibilityHooked && typeof document !== "undefined") {
        document.addEventListener("visibilitychange", () => {
            if (document.hidden && sunClock.playing) {
                pause()
            }
        })
        visibilityHooked = true
    }
}

/** Fetch the current live state from the backend for the active dataset (e.g. on dataset or scenario change). */
export function refreshLiveState() {
    const dataset = activeDataset
    if (!dataset) {
        return
    }
    const sequence = ++requestSequence
    client.liveClient
        .fetchState(dataset)
        .then((state) => {
            if (sequence === requestSequence && dataset === activeDataset) {
                applyLiveState(state)
            }
        })
        .catch((error) => {
            if (sequence === requestSequence && dataset === activeDataset) {
                console.error("[live] fetchState failed", error)
            }
        })
}

/** Bind the clock controls and its live stream to the active dataset. */
export function setLiveDataset(dataset: string) {
    if (dataset === activeDataset) {
        return
    }
    activeDataset = dataset
    const token = ++streamToken
    if (!dataset) {
        requestSequence++
        sunClock.playing = false
        sunClock.timeStamp = null
        return
    }
    ensureVisibilityHook()
    refreshLiveState()
    void runClockStream(dataset, token)
}

export function play() {
    if (sunClock.playing || !activeDataset) {
        return
    }
    ensureVisibilityHook()
    const dataset = activeDataset
    const sequence = ++requestSequence
    sunClock.playing = true
    followShadows()
    client.liveClient
        .start(dataset)
        .then((state) => {
            if (sequence === requestSequence && dataset === activeDataset) {
                applyLiveState(state)
            }
        })
        .catch((error) => {
            if (sequence === requestSequence && dataset === activeDataset) {
                sunClock.playing = false
                console.error("[live] start failed", error)
            }
        })
}

/** Stop the clock. The shadows stay where they were last drawn. */
export function pause() {
    if (!sunClock.playing && !activeDataset) {
        return
    }
    const dataset = activeDataset
    const sequence = ++requestSequence
    sunClock.playing = false
    if (!dataset) {
        return
    }
    client.liveClient
        .pause(dataset)
        .then((state) => {
            if (sequence === requestSequence && dataset === activeDataset) {
                applyLiveState(state)
            }
        })
        .catch((error) => {
            if (sequence === requestSequence && dataset === activeDataset) {
                console.error("[live] pause failed", error)
            }
        })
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
    followShadows()
    if (!activeDataset) {
        return
    }
    const dataset = activeDataset
    const sequence = ++requestSequence
    const duration = Temporal.Duration.from({
        seconds: Math.round(speed * 60),
    })
    client.liveClient
        .setSpeed(dataset, createLiveSpeedRequest(duration))
        .then((state) => {
            if (sequence === requestSequence && dataset === activeDataset) {
                applyLiveState(state)
            }
        })
        .catch((error) => {
            if (sequence === requestSequence && dataset === activeDataset) {
                console.error("[live] setSpeed failed", error)
            }
        })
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
/** A speed as simulated time per real second, in the largest whole unit: "3,75 min/s", "4 uur/s", "1 dag/s". */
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

// Debug handle alongside window.__zeroMap / __zeroOverlay / __zeroSun.
if (typeof window !== "undefined") {
    window.__zeroSunClock = {
        clock: sunClock,
        setHour,
        setStep,
        setTimeStep,
        setLiveDataset,
        refreshLiveState,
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
