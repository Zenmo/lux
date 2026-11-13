// What the app is showing, for a project's own chart or control to read.

import { getContext, setContext } from "svelte"
import type { ResultsView } from "./resultsUi"

const LUX_CONTEXT_KEY = Symbol("lux-context")

interface ModelScope {
    readonly kind: "model"
}

interface GridConnectionScope {
    readonly kind: "gc"
    readonly gridConnectionId: string
}

/** Several connections added up, such as one building. */
interface CoopScope {
    readonly kind: "coop"
    readonly coopId: string | null
    readonly gridConnectionIds: readonly string[]
}

interface GridNodeScope {
    readonly kind: "node"
    readonly gridNodeId: string
}

export type LuxScope =
    ModelScope | GridConnectionScope | CoopScope | GridNodeScope

export interface LuxContext {
    readonly dataset: string
    readonly scope: LuxScope
    /** Keyed by slider id. */
    readonly sliderValues: Readonly<Record<string, number>>
    /** Null until the first results arrive. */
    readonly results: ResultsView | null
}

/** [readContext] runs on every read, so a reader sees the current state rather than a snapshot. */
export function setLuxContext(readContext: () => LuxContext): void {
    setContext(LUX_CONTEXT_KEY, readContext)
}

export function getLuxContextReader(): () => LuxContext {
    const readContext = getContext<() => LuxContext>(LUX_CONTEXT_KEY)
    if (!readContext) {
        throw new Error(
            "No LUX context. A component that reads it has to be rendered inside App.",
        )
    }
    return readContext
}

let coopSelector: ((coopId: string) => void) | null = null

export function setCoopSelector(select: (coopId: string) => void): void {
    coopSelector = select
}

export function selectCoop(coopId: string): void {
    if (!coopSelector) {
        throw new Error("No LUX app. selectCoop works once App is rendered.")
    }
    coopSelector(coopId)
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