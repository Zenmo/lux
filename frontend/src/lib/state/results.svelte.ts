import type { GridConnectionSummary, ResultsData } from "lux-shared"
import { client } from "../client.js"
import {
    DEFAULT_SEL,
    ensure,
    sameSel,
    type DimCtx,
    type Sel,
} from "../resultsBar.js"
import type { ScopeRequest } from "./scope.svelte.js"

/** Check whether a connection summary row has no computed annual energy numbers yet. */
export function hasNoYearNumbers(row: GridConnectionSummary): boolean {
    return (
        row.import_MWh == null
        && row.export_MWh == null
        && row.consumed_MWh == null
        && row.produced_MWh == null
    )
}

/**
 * Manage the area-wide results payload, scoped result column payload, pending fetch status,
 * and active ResultsBar chart/view/carrier/period selection.
 */
export class ResultsState {
    /** Hold the area-wide simulation results payload. */
    areaData = $state<ResultsData | null>(null)
    /** Hold the result column's payload (reuses `areaData` at model scope, or fetched for narrower scopes). */
    scopedResults = $state<ResultsData | null>(null)
    /** Indicate that a scoped results read is currently in flight. */
    resultsPending = $state<boolean>(false)
    /** Track whether `scopedResults` was read while an energy hub was being assembled. */
    resultsOfHubInMaking = $state<boolean>(false)

    /** Hold the currently displayed ResultsBar selection (updates on hover preview). */
    barSelection = $state<Sel>({ ...DEFAULT_SEL, period: "liveWeek" })
    /** Hold the committed ResultsBar selection chosen by clicking an option. */
    barCommitted = $state<Sel>({ ...DEFAULT_SEL, period: "liveWeek" })

    private hasOpenedFirstDataset = false

    resultsReady = $derived<boolean>(
        !!this.areaData && this.areaData.gridConnections.length > 0,
    )

    connectionAwaitsRun = $derived<boolean>(
        (this.areaData?.gridConnections ?? []).some(hasNoYearNumbers),
    )

    gcIds = $derived<Set<string>>(
        new Set<string>(
            (this.areaData?.gridConnections ?? []).map((connection) =>
                String(connection.id),
            ),
        ),
    )

    gcRows = $derived.by((): Map<string, GridConnectionSummary> => {
        const rows = new Map<string, GridConnectionSummary>()
        for (const connection of this.areaData?.gridConnections ?? []) {
            rows.set(connection.id ?? "", connection)
        }
        return rows
    })

    gcOptions = $derived(
        (this.areaData?.gridConnections ?? []).map((connection) => ({
            id: String(connection.id),
            type: connection.type ?? undefined,
        })),
    )

    barPreviewing = $derived<boolean>(
        !sameSel(this.barSelection, this.barCommitted),
    )

    /** Update the area-wide simulation results payload. */
    setAreaData = (freshResults: ResultsData | null): void => {
        this.areaData = freshResults
    }

    /**
     * Store the initial area results for a newly loaded dataset.
     * Opens on Live for the very first dataset load, and defaults to the year view on later dataset switches.
     */
    applyDatasetResults = (freshResults: ResultsData): void => {
        if (!this.hasOpenedFirstDataset) {
            this.hasOpenedFirstDataset = true
        } else {
            this.barSelection = { ...DEFAULT_SEL }
            this.barCommitted = { ...DEFAULT_SEL }
        }
        this.areaData = freshResults
    }

    /** Clear all results payloads when a dataset load fails. */
    clearResults = (): void => {
        this.areaData = null
        this.scopedResults = null
        this.resultsPending = false
    }

    /** Preview a ResultsBar option on hover without committing it. */
    previewBarSelection = (nextSelection: Sel): void => {
        this.barSelection = nextSelection
    }

    /** Commit a ResultsBar option on click. */
    commitBarSelection = (nextSelection: Sel): void => {
        this.barSelection = nextSelection
        this.barCommitted = { ...nextSelection }
    }

    /** Restore the active ResultsBar selection back to the last committed choice. */
    restoreBarSelection = (): void => {
        this.barSelection = { ...this.barCommitted }
    }

    /** Keep both previewed and committed ResultsBar selections valid for the given dimension context. */
    ensureValidBarSelection = (context: DimCtx): void => {
        const validSelection = ensure(this.barSelection, context)
        if (!sameSel(validSelection, this.barSelection)) {
            this.barSelection = validSelection
        }
        const validCommitted = ensure(this.barCommitted, context)
        if (!sameSel(validCommitted, this.barCommitted)) {
            this.barCommitted = validCommitted
        }
    }

    /** Fetch results data for a specific scope request from the backend. */
    fetchScopedResultsData = (
        datasetId: string,
        scope: ScopeRequest,
    ): Promise<ResultsData> => {
        if (scope?.kind === "gc" && scope.id) {
            return client.fetchConnectionResultsData(datasetId, scope.id)
        }
        if (scope?.kind === "coop" && scope.coopId) {
            return client.fetchHeldCoopResultsData(datasetId, scope.coopId)
        }
        if (scope?.kind === "coop" && (scope.ids?.length ?? 0) >= 2) {
            return client.fetchCoopResultsData(datasetId, scope.id ?? null, [
                ...(scope.ids ?? []),
            ])
        }
        if (scope?.kind === "node" && scope.id) {
            return client.fetchNodeResultsData(datasetId, scope.id)
        }
        return client.fetchResultsData(datasetId)
    }

    /**
     * Synchronize `scopedResults` with `areaData` and the active `ScopeRequest`.
     * Returns a cleanup function that cancels any in-flight request when superseded.
     */
    syncScopedResults = (
        datasetId: string,
        scope: ScopeRequest,
        hubInMaking: boolean,
    ): (() => void) | void => {
        const payload = this.areaData
        if (!payload) {
            this.scopedResults = null
            this.resultsPending = false
            return
        }
        if (!scope) {
            this.scopedResults = payload
            this.resultsOfHubInMaking = hubInMaking
            this.resultsPending = false
            return
        }
        let cancelled = false
        this.resultsPending = true
        this.fetchScopedResultsData(datasetId, scope)
            .then((result) => {
                if (!cancelled) {
                    this.scopedResults = result
                    this.resultsOfHubInMaking = hubInMaking
                }
            })
            .catch((error) => {
                if (!cancelled) {
                    console.error("[results-data] read failed", error)
                }
            })
            .finally(() => {
                if (!cancelled) {
                    this.resultsPending = false
                }
            })
        return () => {
            cancelled = true
        }
    }
}