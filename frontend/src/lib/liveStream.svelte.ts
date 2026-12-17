// THE OPEN LIVE STREAM of the chart on screen. The points it brings are kept in a plain object, out of
// Svelte's reach: a tick adds hundreds of numbers, and the picture only needs to know when to draw them
// again. `drawn` moves on the screen's own frames, at most REDRAWS_PER_SECOND times a second, and the panels
// rebuild from it and from `view`.
//
// THE PICTURE GLIDES. Points come in bursts: one tick, then three, as the simulation and the connection allow.
// Drawing each burst as it lands made the picture jump by a burst at a time. The right edge of the picture
// therefore moves toward the newest point a little on every frame, and the bursts are taken up in an even
// movement. It runs a fraction of a second behind the newest point, and stands on it once the simulation pauses.

import { untrack } from "svelte"
import {
    streamLiveData,
    type LiveDataEvent,
    type LiveDataRequest,
} from "lux-shared"
import type { YRange } from "./charts"
import { client } from "./client"
import {
    WINDOW,
    addLiveEvent,
    extentIn,
    liveFrameOf,
    newestOf,
    noLivePoints,
    steadyRange,
    timesOf,
    type LiveFrame,
    type LivePoints,
    type LiveWindow,
} from "./liveProfiles"

/**
 * Often enough that the picture moves smoothly. Drawing a week of quarter hours costs a few milliseconds per
 * panel, so drawing on every frame would leave little time for the rest of the page.
 */
const REDRAWS_PER_SECOND = 24
/** How fast the right edge closes in on the newest point: most of the way in this many seconds. */
const GLIDE_S = 0.25

/**
 * What the panels draw: the stretch of time on screen and a steady y-axis per picture. Consumption and
 * production have one y-axis together and one each; the chart shows the one the reader chose.
 */
export interface LiveView {
    frame: LiveFrame
    /** One y-axis for both stacks, so their heights can be compared. */
    stacks: YRange | null
    consumption: YRange | null
    production: YRange | null
    net: YRange | null
}

const noView = (): LiveView => ({
    frame: {
        min: Temporal.Instant.fromEpochMilliseconds(0),
        max: Temporal.Instant.fromEpochMilliseconds(0),
    },
    stacks: null,
    consumption: null,
    production: null,
    net: null,
})

export class LiveStream {
    readonly points: LivePoints = noLivePoints()
    view: LiveView = noView()
    /** Moves when the picture should be drawn again. */
    drawn = $state(0)
    /** An event came in, also one without any series: the simulation has run. */
    heard = $state(false)
    #reading: AsyncIterator<LiveDataEvent> | null = null
    #window: LiveWindow = "week"
    #edge: Temporal.Instant | null = null
    #frame = 0
    #lastDraw = 0

    /**
     * Reads [request] of [dataset] from the start; the first event brings the last week back. Called from an
     * effect, so it only writes the two signals: reading them would make that effect open the stream again.
     */
    open(dataset: string, request: LiveDataRequest): void {
        this.close()
        Object.assign(this.points, noLivePoints())
        this.view = noView()
        this.#edge = null
        this.heard = false
        untrack(() => this.drawn++)
        const reading = streamLiveData(client.liveClient, dataset, request)[
            Symbol.asyncIterator
        ]()
        this.#reading = reading
        void this.#read(reading)
    }

    /**
     * Closes the stream at once. The iterator is kept for this rather than a `for await` loop, which would
     * only notice it should stop at the next event, and a paused simulation sends none.
     */
    close(): void {
        void this.#reading?.return?.()
        this.#reading = null
        cancelAnimationFrame(this.#frame)
        this.#frame = 0
    }

    /** Takes in the events of one stream until it ends or another stream replaces it. */
    async #read(reading: AsyncIterator<LiveDataEvent>): Promise<void> {
        try {
            for (;;) {
                const next = await reading.next()
                if (next.done || reading !== this.#reading) {
                    return
                }
                addLiveEvent(this.points, next.value)
                this.#drawSoon()
            }
        } catch (error) {
            if (reading === this.#reading) {
                console.error("[live] stream ended", ...causeChain(error))
            }
        }
    }

    /** The last week or the last day. Another window starts the y-axes over. */
    setWindow(window: LiveWindow): void {
        if (window === this.#window) {
            return
        }
        this.#window = window
        this.view = {
            ...this.view,
            stacks: null,
            consumption: null,
            production: null,
            net: null,
        }
        this.#drawSoon()
    }

    /** Asks for a redraw on a coming frame; points that arrive before it are drawn with it. */
    #drawSoon(): void {
        if (!this.#frame) {
            this.#frame = requestAnimationFrame(this.#onFrame)
        }
    }

    /**
     * One redraw, and the next one while the edge has not reached the newest point. `heard` changes on the
     * redraw too, so the empty chart never says there is nothing while the points are on their way.
     */
    #onFrame = (now: number): void => {
        if (now - this.#lastDraw < 1000 / REDRAWS_PER_SECOND) {
            this.#frame = requestAnimationFrame(this.#onFrame)
            return
        }
        const seconds = Math.min(0.25, (now - this.#lastDraw) / 1000)
        this.#lastDraw = now
        const settled = this.#glide(seconds)
        this.#frame = settled ? 0 : requestAnimationFrame(this.#onFrame)
        this.heard = true
        this.drawn++
    }

    /** Moves the right edge toward the newest point and fits the y-axes; true once the edge stands on it. */
    #glide(seconds: number): boolean {
        const points = this.points
        if (points.length === 0) {
            return true
        }
        const newest = newestOf(points)
        const edge = this.#edge
        const behind = edge == null ? null : newest.since(edge)
        if (behind != null && behind.sign < 0) {
            this.view = noView()
        }
        // The first picture, the model starting over, or an edge left far behind: no glide, the edge jumps.
        let next =
            edge == null
            || behind == null
            || behind.sign < 0
            || Temporal.Duration.compare(
                behind,
                timesOf(WINDOW[this.#window], 0.5),
            ) > 0
                ? newest
                : edge.add(
                      timesOf(behind, 1 - Math.exp(-seconds / GLIDE_S)),
                  )
        if (
            Temporal.Duration.compare(
                newest.since(next),
                timesOf(points.step, 0.25),
            ) < 0
        ) {
            next = newest
        }
        this.#edge = next
        const frame = liveFrameOf(next, this.#window)
        const consumption = extentIn(points, frame, "consumption")
        const production = extentIn(points, frame, "production")
        // Both kinds of y-axis are kept steady as the picture moves, so the reader can switch at any moment.
        this.view = {
            frame,
            stacks: steadyRange(this.view.stacks, {
                min: Math.min(consumption.min, production.min),
                max: Math.max(consumption.max, production.max),
            }),
            consumption: steadyRange(this.view.consumption, consumption),
            production: steadyRange(this.view.production, production),
            net: steadyRange(this.view.net, extentIn(points, frame, "net")),
        }
        return next.equals(newest)
    }
}

/** The error and each of its causes, so the console shows what Ktor wrapped. */
function causeChain(error: unknown): unknown[] {
    const chain: unknown[] = []
    for (
        let current = error;
        current != null && chain.length < 10;
        current = (current as { cause?: unknown }).cause
    ) {
        chain.push(
            current instanceof Error
                ? `${current.name}: ${current.message}\n${current.stack}`
                : current,
        )
    }
    return chain
}
