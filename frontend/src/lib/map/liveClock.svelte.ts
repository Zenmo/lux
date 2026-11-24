// liveClock.svelte.ts — Shared state for the simulation clock and playback controls.
// Driven by the backend's live simulation (`/live/*` and the SSE stream), read by the map and the header.
//
// Speed is counted in simulated minutes per real second. The speeds on offer follow the model's time step, from
// one step up to 96 steps per second; 24 steps per second, the backend's default, is where it opens. For the
// usual step of a quarter of an hour that is 15 minutes up to a day per second, opening on six hours.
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
import { HOURS_IN_YEAR, HOUR_STEP, SIM_YEAR } from "./simCalendar.js"
import { tf } from "../i18n/labels"

export const SIM_TIMEZONE = "Europe/Amsterdam"

/** Playback speeds in time steps per real second, slowest first: one time step a second at the least. */
const SPEEDS_IN_STEPS = [1, 2, 4, 12, 16, 24, 96]
/** Where the clock opens, in time steps per real second (matches backend default). */
const DEFAULT_SPEED_IN_STEPS = 24

/**
 * The playback speeds of a model that steps at [stepH], in simulated minutes per real second.
 *
 * They are counted in steps because a speed only makes sense next to the step: six hours per second is a calm
 * pace for a year of quarter-hours and far too fast for a day of minutes, which would be over in four seconds.
 */
function speedsOf(stepH: number): number[] {
    // To the millionth of a minute: a step of 1/60 h times 60 is not exactly 1.
    const stepMinutes = Math.round(stepH * 60 * 1e6) / 1e6
    return SPEEDS_IN_STEPS.map((steps) => steps * stepMinutes)
}

export const liveClock = $state({
    /** 0…8760, always a whole number of `stepH`, in the engine's own hour base. */
    hour: 0,
    /** Current simulated instant from the backend, or null before the first state arrives. */
    timeStamp: null as Temporal.Instant | null,
    /** Simulation start year, read from the backend's timestamp. */
    year: SIM_YEAR,
    playing: false,
    /** Simulated minutes per real second: one of the speeds of the model's time step, see speedsOf. */
    speed: DEFAULT_SPEED_IN_STEPS * HOUR_STEP * 60,
    /** The engine's time step in hours (`timeParameters.timeStep_h`); the clock only stands on it. */
    stepH: HOUR_STEP,
    liveView: false,
})

let activeDataset = ""
let requestSequence = 0
let streamToken = 0
let visibilityHooked = false

const wrap = (hour: number) =>
    ((hour % HOURS_IN_YEAR) + HOURS_IN_YEAR) % HOURS_IN_YEAR

function closestSpeed(minutesPerSecond: number): number {
    const speeds = speedsOf(liveClock.stepH)
    let best = speeds[0]
    let bestDifference = Math.abs(minutesPerSecond - best)
    for (const candidate of speeds) {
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
    liveClock.timeStamp = instant
    const { hour, year } = hourOfYearFromInstant(instant)
    liveClock.year = year
    setHour(hour)
}

function applyLiveState(state: LiveState) {
    const stepHours = liveStateTimeStep(state).total({ unit: "hours" })
    if (stepHours > 0) {
        liveClock.stepH = stepHours
    }
    const speedMinutes = liveStateSimulationTimePerSecond(state).total({
        unit: "minutes",
    })
    if (speedMinutes > 0) {
        liveClock.speed = closestSpeed(speedMinutes)
    }
    liveClock.playing = state.running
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
    return start.add(Temporal.Duration.from({ nanoseconds: offsetNanoseconds }))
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
    const step = liveClock.stepH
    liveClock.hour = wrap(Math.round((Number(hour) || 0) / step) * step)
}

/** Jump to an engine step index directly. */
export function setStep(step: number) {
    setHour(Math.round(Number(step) || 0) * liveClock.stepH)
}

/** The run's time step, from `timeParameters.timeStep_h`. Anything unusable keeps the current one. */
export function setTimeStep(stepH: number | null | undefined) {
    const next = Number(stepH)
    if (!(next > 0) || next === liveClock.stepH) {
        return
    }
    liveClock.stepH = next
    setHour(liveClock.hour)
}

export function setLiveView(on: boolean) {
    const next = !!on
    if (liveClock.liveView === next) {
        return
    }
    liveClock.liveView = next
    if (!next && liveClock.playing) {
        pause()
    }
}

function ensureVisibilityHook() {
    if (!visibilityHooked && typeof document !== "undefined") {
        document.addEventListener("visibilitychange", () => {
            if (document.hidden && liveClock.playing) {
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
        liveClock.playing = false
        liveClock.timeStamp = null
        return
    }
    ensureVisibilityHook()
    refreshLiveState()
    void runClockStream(dataset, token)
}

export function play() {
    if (liveClock.playing || !activeDataset) {
        return
    }
    ensureVisibilityHook()
    const dataset = activeDataset
    const sequence = ++requestSequence
    liveClock.playing = true
    client.liveClient
        .start(dataset)
        .then((state) => {
            if (sequence === requestSequence && dataset === activeDataset) {
                applyLiveState(state)
            }
        })
        .catch((error) => {
            if (sequence === requestSequence && dataset === activeDataset) {
                liveClock.playing = false
                console.error("[live] start failed", error)
            }
        })
}

/** Stop the clock. */
export function pause() {
    if (!liveClock.playing && !activeDataset) {
        return
    }
    const dataset = activeDataset
    const sequence = ++requestSequence
    liveClock.playing = false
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
    if (liveClock.playing) {
        pause()
    } else {
        play()
    }
}

/** Set the speed to one of the model's speeds; a running clock carries on at the new pace straight away. */
export function setSpeed(speed: number) {
    if (
        !speedsOf(liveClock.stepH).includes(speed)
        || speed === liveClock.speed
    ) {
        return
    }
    liveClock.speed = speed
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

/** Where the current speed stands among the model's speeds. */
const speedIndex = () => speedsOf(liveClock.stepH).indexOf(liveClock.speed)
export const canSlower = () => speedIndex() > 0
export const canFaster = () => speedIndex() < SPEEDS_IN_STEPS.length - 1
export function slower() {
    if (canSlower()) {
        setSpeed(speedsOf(liveClock.stepH)[speedIndex() - 1])
    }
}
export function faster() {
    if (canFaster()) {
        setSpeed(speedsOf(liveClock.stepH)[speedIndex() + 1])
    }
}

const nlSpeed = new Intl.NumberFormat("nl-NL", { maximumFractionDigits: 2 })
/** A speed as simulated time per real second, in the largest whole unit: "3,75 min/s", "4 uur/s", "1 dag/s". */
export function formatSpeed(speed: number) {
    if (speed < 60) {
        return tf("live.speed.min", { n: nlSpeed.format(speed) })
    }
    if (speed < 1440) {
        return tf("live.speed.hour", { n: nlSpeed.format(speed / 60) })
    }
    return tf("live.speed.day", { n: nlSpeed.format(speed / 1440) })
}

// Debug handle alongside window.__zeroMap / __zeroOverlay.
if (typeof window !== "undefined") {
    window.__zeroLiveClock = {
        clock: liveClock,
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
        setLiveView,
    }
}
