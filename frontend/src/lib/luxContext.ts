// What the app is showing, for a project's own chart or control to draw from. The counterpart of
// controlContext.ts, which carries what a control needs to draw itself (issue #336).

import { getContext, setContext } from "svelte"
import type { ResultsView } from "./resultsUi"

const LUX_CONTEXT_KEY = Symbol("lux-context")

/** The scope on screen. The app knows its own selection, so this is already right before results are in. */
export interface LuxScope {
    /** The whole model, one grid connection (`gc`), a building total over several (`coop`), or one
        transformer (`node`). The four the server names too, so both ends switch on the same word. */
    readonly kind: "model" | "gc" | "coop" | "node"
    /** Null at model scope. */
    readonly id: string | null
}

export interface LuxContext {
    readonly dataset: string
    readonly scope: LuxScope
    /** Keyed by slider id. To set one, a control goes through the rail's context. */
    readonly values: Readonly<Record<string, number>>
    /**
     * Null until the first read answers, and a scope behind while the next one is under way. Read
     * `results.scope` for what the numbers describe, with the name, node type and carrier.
     */
    readonly results: ResultsView | null
}

/** [readContext] runs on every read, so a reader sees the current state rather than a snapshot. */
export function setLuxContext(readContext: () => LuxContext): void {
    setContext(LUX_CONTEXT_KEY, readContext)
}

export function getLuxContext(): LuxContext {
    const readContext = getContext<() => LuxContext>(LUX_CONTEXT_KEY)
    if (!readContext) {
        throw new Error(
            "No LUX context. A component that reads it has to be rendered inside App.",
        )
    }
    return readContext()
}
