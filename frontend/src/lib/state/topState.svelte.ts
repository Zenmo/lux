import {
    createValuesRequest,
    type CatalogResponse,
    type GeoResponse,
    type ResultsData,
    type ValuesAppliedResponse,
} from "lux-shared"
import { client } from "../client.js"
import type { MapOverlay } from "../overlays.js"
import type { MapClickPayload } from "../uimode.svelte.js"
import { ConnectionFilterState } from "./connectionFilter.svelte.js"
import { InputTabState } from "./inputTabs.svelte.js"
import { ResultsState } from "./results.svelte.js"
import { ScenarioState, SCENARIO_EDIT } from "./scenario.svelte.js"
import { ScopeState } from "./scope.svelte.js"

export interface TopStateCallbacks {
    getDataset: () => string
    getGeo: () => GeoResponse | null
    onGeoUpdated: (geo: GeoResponse) => void
    getEngineBuildingOf: () => ReadonlyMap<string, string>
    getRingNodeIds: () => readonly string[]
    ringOfConn: (connectionId: string) => string | null
    ringOfNode: (nodeId: string | null) => string | null
    getInstalledPVOfConnection: () => ReadonlyMap<string, number>
    getEHubPhase: () => "IDLE" | "SELECTING" | "ACTIVE"
    clickedConnIds: (click: MapClickPayload) => string[]
    getMapOverlay: () => MapOverlay
    canSelectGridNeighboursOverlay: () => boolean
    selectOverlay: (overlay: MapOverlay) => void
    onRereadCustomGcSettings: () => void
    onError: (message: string) => void
}

function formatError(error: unknown): string {
    return error instanceof Error ? error.message : String(error)
}

/**
 * Coordinate application state across scope selection, results data, connection filtering,
 * input controls, scenario selection, and full-year simulation runs.
 */
export class TopState {
    readonly results = new ResultsState()
    readonly scope: ScopeState
    readonly connectionFilter: ConnectionFilterState
    readonly inputTabs = new InputTabState()
    readonly scenario = new ScenarioState()

    /** Indicate that a simulation or model replacement request is currently in flight. */
    busy = $state(false)
    /** Track the IDs of edits applied to the model that have not been simulated in a full-year run yet. */
    unrunIds = $state(new Set<string>())

    private readonly callbacks!: TopStateCallbacks
    private commitSequence = 0

    /** Count edits awaiting a full-year simulation run, including connections added without year figures. */
    unrun = $derived(
        Math.max(this.unrunIds.size, this.results.connectionAwaitsRun ? 1 : 0),
    )

    /** Indicate whether the displayed simulation results are older than the current model settings. */
    areResultsOutOfSync = $derived(this.unrun > 0)

    constructor(callbacks: TopStateCallbacks) {
        this.callbacks = callbacks
        this.scope = new ScopeState({
            getAreaData: () => this.results.areaData,
            onPortalClosed: () => {
                void this.refreshAfterPortal()
            },
        })
        this.connectionFilter = new ConnectionFilterState({
            getDataset: () => this.callbacks.getDataset(),
            getAreaData: () => this.results.areaData,
            getKnownGcIds: () => this.results.gcIds,
            getGeo: () => this.callbacks.getGeo(),
            getEngineBuildingOf: () => this.callbacks.getEngineBuildingOf(),
            getRingNodeIds: () => this.callbacks.getRingNodeIds(),
            ringOfConn: (connectionId) =>
                this.callbacks.ringOfConn(connectionId),
            ringOfNode: (nodeId) => this.callbacks.ringOfNode(nodeId),
            getInstalledPVOfConnection: () =>
                this.callbacks.getInstalledPVOfConnection(),
            getEHubPhase: () => this.callbacks.getEHubPhase(),
            clickedConnIds: (click) => this.callbacks.clickedConnIds(click),
            clearMapSelection: () =>
                this.scope.clearMapSelection(
                    this.callbacks.getEHubPhase() === "IDLE",
                ),
            selectFilterCoop: (label, connectionIds, coopId) =>
                this.scope.selectFilterCoop(label, connectionIds, coopId),
            selectKnownConnection: (connectionId) =>
                this.scope.selectKnownConnection(connectionId),
            clearScopeIfSelection: () =>
                this.scope.clearScopeIfKind("selection"),
            getMapOverlay: () => this.callbacks.getMapOverlay(),
            canSelectGridNeighboursOverlay: () =>
                this.callbacks.canSelectGridNeighboursOverlay(),
            selectOverlay: (overlay) => this.callbacks.selectOverlay(overlay),
        })
    }

    /** Record an edit ID that leaves the displayed simulation results out of sync with the model. */
    markUnrun = (editId: string): void => {
        if (this.unrunIds.has(editId)) {
            return
        }
        const nextIds = new Set(this.unrunIds)
        nextIds.add(editId)
        this.unrunIds = nextIds
    }

    /** Clear all pending unrun edit IDs after a full-year simulation completes. */
    clearUnrun = (): void => {
        this.unrunIds = new Set()
    }

    /** Update the area-wide results payload and synchronize dependent scope and filter state. */
    updateAreaResults = (freshResults: ResultsData): void => {
        this.results.setAreaData(freshResults)
        this.scope.syncWithAreaResults(freshResults)
        void this.connectionFilter.refreshServerMatches()
    }

    /** Apply initial dataset results and synchronize dependent scope and filter state. */
    applyDatasetResults = (freshResults: ResultsData): void => {
        this.results.applyDatasetResults(freshResults)
        this.scope.syncWithAreaResults(freshResults)
        void this.connectionFilter.refreshServerMatches()
    }

    /** Re-read topology and catalog standings when closing the company portal. */
    refreshAfterPortal = async (): Promise<void> => {
        const datasetId = this.callbacks.getDataset()
        const [freshGeo, freshCatalog] = await Promise.all([
            client.fetchGeo(datasetId).catch(() => null),
            client
                .fetchCatalog(datasetId, this.inputTabs.coopId)
                .catch(() => null),
        ])
        if (datasetId !== this.callbacks.getDataset()) {
            return
        }
        if (freshGeo) {
            this.callbacks.onGeoUpdated(freshGeo)
        }
        if (freshCatalog) {
            this.applyCatalog(freshCatalog, datasetId, this.inputTabs.coopId, {
                preserveStaged: true,
            })
        }
    }

    /** Synchronize both input controls and scenario state from a newly fetched catalog. */
    applyCatalog = (
        freshCatalog: CatalogResponse,
        datasetId: string,
        coopId: string | null,
        options?: { preserveStaged?: boolean },
    ): void => {
        this.inputTabs.applyCatalog(freshCatalog, datasetId, coopId, options)
        this.scenario.applyScenarioState(freshCatalog)
    }

    /** Refresh catalog metadata and scenario UUID without resetting slider values or bounds. */
    refreshCatalogMetadata = (
        freshCatalog: CatalogResponse,
        datasetId: string,
    ): void => {
        this.inputTabs.refreshCatalogMetadata(freshCatalog, datasetId)
        this.scenario.applyScenarioState(freshCatalog)
    }

    /** Apply non-recomputing slider standings and scenario state returned by the backend. */
    applyStandings = (response: ValuesAppliedResponse): void => {
        this.inputTabs.applyStandings(response)
        this.scenario.applyScenarioState(response)
    }

    /** Resolve the localized display name of a scenario UUID against the loaded catalog. */
    scenarioNameOf = (
        scenarioUUID: string | null = this.scenario.scenarioUUID,
        fromCatalog: CatalogResponse | null = this.inputTabs.catalog,
    ): string | null => {
        return this.scenario.scenarioNameOf(scenarioUUID, fromCatalog)
    }

    /** Fetch the catalog for the given cooperative scope (or null for the whole area) and discard staged edits. */
    readCatalogForScope = async (coopId: string | null): Promise<void> => {
        const datasetId = this.callbacks.getDataset()
        const freshCatalog = await client.fetchCatalog(datasetId, coopId)
        this.applyCatalog(freshCatalog, datasetId, coopId)
    }

    /** Stage a slider value locally while dragging and mark results as out of sync. */
    onSliderInput = (sliderId: string, value: number): void => {
        this.inputTabs.stageSliderInput(sliderId, value)
        this.markUnrun(sliderId)
    }

    /** Commit a final control change to the backend without running the full year simulation. */
    onSliderCommit = async (sliderId: string, value: number): Promise<void> => {
        if (!this.inputTabs.catalog || this.busy) {
            return
        }
        const datasetId = this.callbacks.getDataset()
        this.markUnrun(sliderId)
        const commitNumber = ++this.commitSequence
        try {
            const response = await client.applyValuesRequest(
                datasetId,
                createValuesRequest({
                    scenarioUUID: null,
                    values: { [sliderId]: value },
                    coopId: this.inputTabs.coopId,
                }),
            )
            if (commitNumber !== this.commitSequence) {
                return
            }
            this.applyStandings(response)
            this.inputTabs.unstageSliderValue(sliderId)
            client
                .fetchGeo(datasetId)
                .then((geoData) => {
                    if (geoData) {
                        this.callbacks.onGeoUpdated(geoData)
                    }
                })
                .catch(() => {})
        } catch (error) {
            this.callbacks.onError(formatError(error))
        }
    }

    /** Apply a scenario preset to the model without running the full year simulation. */
    onScenarioPick = async (scenarioUUID: string | null): Promise<void> => {
        if (!this.inputTabs.catalog || this.busy) {
            return
        }
        if (
            !this.scenario.isServedScenario(
                scenarioUUID,
                this.inputTabs.catalog,
            )
        ) {
            this.scenario.stagedScenario = scenarioUUID
            return
        }
        this.inputTabs.clearStagedValues()
        this.scenario.stagedScenario = scenarioUUID
        this.markUnrun(SCENARIO_EDIT)
        const datasetId = this.callbacks.getDataset()
        this.busy = true
        this.scenario.loadingScenario = true
        try {
            const standings = await client.applyValuesRequest(
                datasetId,
                createValuesRequest({
                    scenarioUUID: scenarioUUID as string,
                    values: {},
                    coopId: null,
                }),
            )
            if (datasetId !== this.callbacks.getDataset()) {
                this.scenario.stagedScenario = null
                return
            }
            this.applyStandings(standings)
            this.scenario.stagedScenario = null
            client
                .fetchGeo(datasetId)
                .then((geoData) => {
                    if (geoData && datasetId === this.callbacks.getDataset()) {
                        this.callbacks.onGeoUpdated(geoData)
                        this.callbacks.onRereadCustomGcSettings()
                    }
                })
                .catch(() => {})
        } catch (error) {
            this.callbacks.onError(formatError(error))
        } finally {
            this.busy = false
            this.scenario.loadingScenario = false
        }
    }

    /** Save the current model state as a named scenario on the backend and refresh the catalog scenario list. */
    onSaveScenario = async (
        name: string,
        overwrite = false,
    ): Promise<"saved" | "exists" | "failed"> => {
        if (
            !this.inputTabs.catalog
            || this.busy
            || this.scenario.savingScenario
        ) {
            return "failed"
        }
        const datasetId = this.callbacks.getDataset()
        this.busy = true
        this.scenario.savingScenario = true
        this.scenario.saveScenarioError = null
        try {
            const response = await client.saveScenario(
                datasetId,
                name,
                overwrite,
            )
            if (
                datasetId !== this.callbacks.getDataset()
                || !this.inputTabs.catalog
            ) {
                return "failed"
            }
            if (!response.saved) {
                if (response.exists) {
                    return "exists"
                }
                this.scenario.saveScenarioError =
                    response.reason === "noUser"
                        ? "controls.saveScenario.noUser"
                        : "controls.saveScenario.failed"
                return "failed"
            }
            try {
                const freshCatalog = await client.fetchCatalog(
                    datasetId,
                    this.inputTabs.coopId,
                )
                if (datasetId === this.callbacks.getDataset()) {
                    this.refreshCatalogMetadata(freshCatalog, datasetId)
                }
            } catch {
                // Keep the existing scenario list when the follow-up catalog read fails.
            }
            this.scenario.stagedScenario = null
            return "saved"
        } catch {
            this.scenario.saveScenarioError = "controls.saveScenario.failed"
            return "failed"
        } finally {
            this.busy = false
            this.scenario.savingScenario = false
        }
    }

    /** Execute a full-year simulation run and synchronize results, catalog standings, and map topology. */
    triggerFullSimulation = async (): Promise<void> => {
        if (!this.inputTabs.catalog || this.busy) {
            return
        }
        const requestBody: {
            scenarioUUID?: string
            values?: Record<string, number>
        } = {}
        const stagedScenario = this.scenario.stagedScenario
        if (
            stagedScenario
            && this.scenario.isServedScenario(
                stagedScenario,
                this.inputTabs.catalog,
            )
        ) {
            requestBody.scenarioUUID = stagedScenario
        }
        if (Object.keys(this.inputTabs.stagedValues).length > 0) {
            requestBody.values = this.inputTabs.stagedValues
        }
        this.busy = true
        try {
            await this.runYear(requestBody)
        } catch (error) {
            this.callbacks.onError(formatError(error))
        } finally {
            this.busy = false
        }
    }

    private async runYear(requestBody: {
        scenarioUUID?: string
        values?: Record<string, number>
    }): Promise<void> {
        const datasetId = this.callbacks.getDataset()
        const coopId = this.inputTabs.coopId
        const response = await client.postValuesRequest(
            datasetId,
            createValuesRequest({
                scenarioUUID: requestBody.scenarioUUID ?? null,
                values: requestBody.values ?? {},
                coopId,
            }),
        )
        this.updateAreaResults(response)
        const catalogData = await client.fetchCatalog(datasetId, coopId)
        this.applyCatalog(catalogData, datasetId, coopId)
        const freshGeo = await client.fetchGeo(datasetId).catch(() => null)
        if (freshGeo) {
            this.callbacks.onGeoUpdated(freshGeo)
        }
        if (requestBody.scenarioUUID) {
            this.callbacks.onRereadCustomGcSettings()
        }
        this.scenario.stagedScenario = null
        this.clearUnrun()
    }
}
