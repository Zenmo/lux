// What the app is showing: the open dataset, the scope the results describe, that scope's slider values and
// the results themselves.
//
// The counterpart of controlContext.ts, which carries what a control needs to draw itself. A project's own
// chart cannot be written without the payload, and a control that proposes a value from the last run needs
// it too (issue #336, §6.2 of the design doc).

import { getContext, setContext } from "svelte"
import type { ResultsView, ScopeView } from "./resultsUi"

const LUX_CONTEXT_KEY = Symbol("lux-context")

export interface LuxContext {
    /** The open dataset's id. */
    readonly dataset: string
    /**
     * What the results on screen describe, as the server sent it — the same four scopes the backend
     * serialises, not a second set of names for them. Null until the first read answers, so "nothing read
     * yet" and "the whole model" stay different things.
     */
    readonly scope: ScopeView | null
    /** Every slider's current value, by id. Read-only here: a control writes through the rail's context. */
    readonly values: Readonly<Record<string, number>>
    /** The results on screen, null until the first run answers. */
    readonly results: ResultsView | null
}

/** [readContext] is called on every read rather than stored, so a reader always sees the current state. */
export function setLuxContext(readContext: () => LuxContext): void {
    setContext(LUX_CONTEXT_KEY, readContext)
}

/** Throws rather than returning nothing: a component outside the app is a wiring mistake, and answering
 *  with an empty context would hide it. */
export function getLuxContext(): LuxContext {
    const readContext = getContext<() => LuxContext>(LUX_CONTEXT_KEY)
    if (!readContext) {
        throw new Error(
            "No LUX context. A component that reads it has to be rendered inside App.",
        )
    }
    return readContext()
}
