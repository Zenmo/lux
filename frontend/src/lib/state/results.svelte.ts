import type { GridConnectionSummary, ResultsData } from "lux-shared"
import { untrack } from "svelte"
import { client } from "../client.js"
import type { LuxScope } from "../luxContext.js"
import type { ResolvedChartSelection } from "../results.js"
import {
    DEFAULT_SEL,
    ensure,
    sameSel,
    type DimCtx,
    type Sel,
} from "../resultsBar.js"
import { ctxOf } from "../resultsUi.js"

/** Check whether a connection summary row has no computed annual energy numbers yet. */
export function hasNoYearNumbers(row: GridConnectionSummary): boolean {
    return (
        row.import_MWh == null
        && row.export_MWh == null
        && row.consumed_MWh == null
        && row.produced_MWh == null
    )
}

export interface ResultsStateDependencies {
    getDatasetId: () => string
    getScope: () => LuxScope
    /** The heading id an ad-hoc coop read sends, so the result carries it as its scope id. */
    getScopeLabel: () => string | null
    /** True while the scope waits for its own coop on the server: the results wait too, so the group is read once. */
    isScopeSettling: () => boolean
    /** A coop the server no longer holds: the group it belonged to is read without it from now on. */
    onCoopLost: (coopId: string) => void
    getChartSelection: () => ResolvedChartSelection
}

/** Read-only view of the results state exposed to components. */
export type ResultsViewState = Readonly<
    Pick<
        ResultsState,
        | "areaData"
        | "scopedResults"
        | "resultsPending"
        | "resultsReady"
        | "gcIds"
        | "gcRows"
        | "gcOptions"
        | "barSelection"
        | "barCommitted"
        | "barPreviewing"
        | "barContext"
        | "previewBarSelection"
        | "commitBarSelection"
        | "restoreBarSelection"
    >
>

/**
 * Manage the area-wide results payload, scoped result column payload, pending fetch status,
 * and active ResultsBar chart/view/carrier/period selection.
 */
export class ResultsState {
    #areaData = $state<ResultsData | null>(null)
    /** Hold the result column's payload (reuses `areaData` at model scope, or fetched for narrower scopes). */
    #scopedResults = $state<ResultsData | null>(null)
    #resultsPending = $state<boolean>(false)

    /** Hold the currently displayed ResultsBar selection (updates on hover preview). */
    #barSelection = $state<Sel>({ ...DEFAULT_SEL, period: "liveWeek" })
    /** Hold the committed ResultsBar selection chosen by clicking an option. */
    #barCommitted = $state<Sel>({ ...DEFAULT_SEL, period: "liveWeek" })

    readonly #dependencies: ResultsStateDependencies
    #hasOpenedFirstDataset = false

    resultsReady = $derived<boolean>(
        Boolean(this.#areaData && this.#areaData.gridConnections.length > 0),
    )

    gcIds = $derived<ReadonlySet<string>>(
        new Set<string>(
            (this.#areaData?.gridConnections ?? []).map((connection) =>
                String(connection.id),
            ),
        ),
    )

    gcRows = $derived.by((): ReadonlyMap<string, GridConnectionSummary> => {
        const rows = new Map<string, GridConnectionSummary>()
        for (const connection of this.#areaData?.gridConnections ?? []) {
            rows.set(connection.id ?? "", connection)
        }
        return rows
    })

    gcOptions = $derived(
        (this.#areaData?.gridConnections ?? []).map((connection) => ({
            id: String(connection.id),
            type: connection.type ?? undefined,
        })),
    )

    barPreviewing = $derived<boolean>(
        !sameSel(this.#barSelection, this.#barCommitted),
    )

    barContext = $derived.by((): DimCtx | null =>
        this.#scopedResults
            ? ctxOf(this.#scopedResults, this.#dependencies.getChartSelection())
            : null,
    )

    constructor(dependencies: ResultsStateDependencies) {
        this.#dependencies = dependencies

        $effect(() => {
            return this.#syncScopedResults()
        })

        $effect(() => {
            const context = this.barContext
            if (!context) {
                return
            }
            this.#ensureValidBarSelection(context)
        })
    }

    get areaData(): ResultsData | null {
        return this.#areaData
    }

    get scopedResults(): ResultsData | null {
        return this.#scopedResults
    }

    get resultsPending(): boolean {
        return this.#resultsPending
    }

    get barSelection(): Sel {
        return this.#barSelection
    }

    get barCommitted(): Sel {
        return this.#barCommitted
    }

    setAreaData = (freshResults: ResultsData | null): void => {
        this.#areaData = freshResults
    }

    /**
     * Store the initial area results for a newly loaded dataset.
     * Opens on Live for the very first dataset load, and defaults to the year view on later dataset switches.
     */
    applyDatasetResults = (freshResults: ResultsData): void => {
        if (!this.#hasOpenedFirstDataset) {
            this.#hasOpenedFirstDataset = true
        } else {
            this.#barSelection = { ...DEFAULT_SEL }
            this.#barCommitted = { ...DEFAULT_SEL }
        }
        this.#areaData = freshResults
    }

    clearResults = (): void => {
        this.#areaData = null
        this.#scopedResults = null
        this.#resultsPending = false
    }

    previewBarSelection = (nextSelection: Sel): void => {
        this.#barSelection = nextSelection
    }

    commitBarSelection = (nextSelection: Sel): void => {
        this.#barSelection = nextSelection
        this.#barCommitted = { ...nextSelection }
    }

    restoreBarSelection = (): void => {
        this.#barSelection = { ...this.#barCommitted }
    }

    #ensureValidBarSelection(context: DimCtx): void {
        const validSelection = ensure(this.#barSelection, context)
        if (!sameSel(validSelection, this.#barSelection)) {
            this.#barSelection = validSelection
        }
        const validCommitted = ensure(this.#barCommitted, context)
        if (!sameSel(validCommitted, this.#barCommitted)) {
            this.#barCommitted = validCommitted
        }
    }

    #fetchScopedResultsData(
        datasetId: string,
        scope: LuxScope,
        label: string | null,
    ): Promise<ResultsData> {
        switch (scope.kind) {
            case "gc":
                return client.fetchConnectionResultsData(
                    datasetId,
                    scope.gridConnectionId,
                )
            case "coop":
                if (scope.coopId) {
                    return client.fetchHeldCoopResultsData(
                        datasetId,
                        scope.coopId,
                    )
                }
                return client.fetchCoopResultsData(datasetId, label, [
                    ...scope.gridConnectionIds,
                ])
            case "node":
                return client.fetchNodeResultsData(datasetId, scope.gridNodeId)
            case "model":
                return client.fetchResultsData(datasetId)
        }
    }

    #syncScopedResults(): (() => void) | void {
        const payload = this.#areaData
        const scope = this.#dependencies.getScope()
        const label = this.#dependencies.getScopeLabel()
        if (!payload) {
            this.#scopedResults = null
            this.#resultsPending = false
            return
        }
        if (scope.kind === "model") {
            this.#scopedResults = payload
            this.#resultsPending = false
            return
        }
        if (this.#dependencies.isScopeSettling()) {
            // The previous results stay until the group's own coop is there to read.
            this.#resultsPending = true
            return
        }
        const datasetId = untrack(() => this.#dependencies.getDatasetId())
        let cancelled = false
        this.#resultsPending = true
        this.#fetchScopedResultsData(datasetId, scope, label)
            .then((result) => {
                if (!cancelled) {
                    this.#scopedResults = result
                }
            })
            .catch((error) => {
                if (cancelled) {
                    return
                }
                if (scope.kind === "coop" && scope.coopId && scope.gridConnectionIds.length >= 2) {
                    // The group's own coop is gone: its connections are read without it instead.
                    console.warn("[results-data] the group's coop could not be read; reading its connections", error)
                    this.#dependencies.onCoopLost(scope.coopId)
                    return
                }
                console.error("[results-data] read failed", error)
            })
            .finally(() => {
                if (!cancelled) {
                    this.#resultsPending = false
                }
            })
        return () => {
            cancelled = true
        }
    }
}
