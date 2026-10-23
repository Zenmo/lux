import {
    createValuesRequest,
    type CatalogResponse,
    type GeoResponse,
    type ResultsData,
    type ValuesAppliedResponse,
} from "lux-shared"
import { SvelteSet } from "svelte/reactivity"
import { client } from "../client.js"
import { langState } from "../i18n/lang.svelte.js"
import { refreshLiveState } from "../map/sunClock.svelte.js"
import type { ResolvedChartSelection } from "../results.js"
import {
    ConnectionFilterState,
    type ConnectionFilterAppCallbacks,
} from "./connectionFilter.svelte.js"
import { InputTabState, type InputTabView } from "./inputTabs.svelte.js"
import { ResultsState, type ResultsViewState } from "./results.svelte.js"
import { ScenarioState, type ScenarioView } from "./scenario.svelte.js"
import { ScopeState, type ScopeView } from "./scope.svelte.js"

/** Sentinel entry used in the unrun edit set when a scenario preset is picked. */
const SCENARIO_EDIT = "(scenario)"

/**
 * Temporary bridge hooks to state and actions that still live in App.svelte during this slice.
 * Removed as MapState and dataset/customGc state move into TopState.
 */
export interface TopStateCallbacks extends ConnectionFilterAppCallbacks {
    getChartSelection: () => ResolvedChartSelection
    onGeoUpdated: (geo: GeoResponse) => void
    onRereadCustomGcSettings: () => void
}

function formatError(error: unknown): string {
    return error instanceof Error ? error.message : String(error)
}

/**
 * Coordinate application state across scope selection, results data, connection filtering,
 * input controls, scenario selection, and full-year simulation runs.
 */
export class TopState {
    readonly #results: ResultsState
    readonly #scope: ScopeState
    readonly #connectionFilter: ConnectionFilterState
    #inputTabs = $state(new InputTabState())
    #scenario = $state(new ScenarioState())

    /** Indicate that a simulation or model replacement request is currently in flight. */
    #busy = $state(false)
    /** Store the latest fatal engine or dataset error message, or null when healthy. */
    #error = $state<string | null>(null)
    /** Track the IDs of edits applied to the model that have not been simulated in a full-year run yet. */
    #unrunIds = new SvelteSet<string>()

    readonly #callbacks: TopStateCallbacks
    #commitSequence = 0
    /** The slider commit talking to the engine now. A second waits for it rather than resend its values. */
    #commitInFlight: Promise<void> | null = null
    /** Values were staged while busy or mid-commit, so commit them once that ends. */
    #commitPending = false

    /** Count edits awaiting a full-year simulation run. */
    unrun = $derived(this.#unrunIds.size)

    /** Indicate whether the displayed simulation results are older than the current model settings. */
    areResultsOutOfSync = $derived(this.unrun > 0)

    constructor(callbacks: TopStateCallbacks) {
        this.#callbacks = callbacks
        this.#scope = new ScopeState({
            getGcRows: () => this.#results.gcRows,
            onPortalClosed: () => {
                void this.refreshAfterPortal()
            },
        })
        this.#results = new ResultsState({
            getDatasetId: () => this.#callbacks.getDataset(),
            getScope: () => this.#scope.luxScope,
            getScopeLabel: () => this.#scope.scopeLabel,
            getChartSelection: () => this.#callbacks.getChartSelection(),
        })
        this.#connectionFilter = new ConnectionFilterState({
            ...callbacks,
            getAreaData: () => this.#results.areaData,
            getKnownGcIds: () => this.#results.gcIds,
            clearMapSelection: () => this.clearMapSelection(),
            selectFilterCoop: (label, connectionIds, coopId) =>
                this.#scope.selectFilterCoop(label, connectionIds, coopId),
            selectKnownConnection: (connectionId) =>
                this.#scope.selectKnownConnection(connectionId),
            clearScopeIfSelection: () =>
                this.#scope.clearScopeIfKind("selection"),
        })
    }

    get results(): ResultsViewState {
        return this.#results
    }

    get scope(): ScopeView {
        return this.#scope
    }

    get connectionFilter(): ConnectionFilterState {
        return this.#connectionFilter
    }

    get inputTabs(): InputTabView {
        return this.#inputTabs
    }

    get scenario(): ScenarioView {
        return this.#scenario
    }

    get busy(): boolean {
        return this.#busy
    }

    get error(): string | null {
        return this.#error
    }

    get unrunIds(): ReadonlySet<string> {
        return this.#unrunIds
    }

    /** Update the busy indicator for external operations that have not moved into TopState yet. */
    setBusy = (busy: boolean): void => {
        if (busy) {
            this.#busy = true
        } else {
            this.#endBusy()
        }
    }

    #endBusy(): void {
        this.#busy = false
        if (this.#commitPending) {
            this.#commitPending = false
            void this.commitAllSliders()
        }
    }

    setError = (error: string | null): void => {
        this.#error = error
    }

    clearSaveScenarioError = (): void => {
        this.#scenario.setSaveError(null)
    }

    /** Clear the map selection. During a hub session the result scope stays put; only the highlight goes. */
    clearMapSelection = (): void => {
        this.#scope.clearMapSelection(this.#callbacks.getEHubPhase() === "IDLE")
    }

    /** Record an edit ID that leaves the displayed simulation results out of sync with the model. */
    markUnrun = (editId: string): void => {
        this.#unrunIds.add(editId)
    }

    clearUnrun = (): void => {
        this.#unrunIds.clear()
    }

    updateAreaResults = (freshResults: ResultsData): void => {
        this.#results.setAreaData(freshResults)
        void this.#connectionFilter.refreshServerMatches()
    }

    applyDatasetResults = (freshResults: ResultsData): void => {
        this.#results.applyDatasetResults(freshResults)
        void this.#connectionFilter.refreshServerMatches()
    }

    clearResults = (): void => {
        this.#results.clearResults()
    }

    /** Re-read topology and catalog standings when closing the company portal. */
    refreshAfterPortal = async (): Promise<void> => {
        const datasetId = this.#callbacks.getDataset()
        const [freshGeo, freshCatalog] = await Promise.all([
            client.fetchGeo(datasetId).catch(() => null),
            client
                .fetchCatalog(datasetId, this.#inputTabs.coopId)
                .catch(() => null),
        ])
        if (datasetId !== this.#callbacks.getDataset()) {
            return
        }
        if (freshGeo) {
            this.#callbacks.onGeoUpdated(freshGeo)
        }
        if (freshCatalog) {
            this.applyCatalog(freshCatalog, datasetId, this.#inputTabs.coopId, {
                preserveStaged: true,
            })
        }
    }

    /** Re-instantiate both input and scenario state when switching datasets. */
    applyDatasetCatalog = (
        freshCatalog: CatalogResponse,
        datasetId: string,
    ): void => {
        this.#commitSequence++
        this.#scenario = new ScenarioState(freshCatalog.scenarioUUID ?? null)
        this.#inputTabs = new InputTabState(freshCatalog, datasetId, null)
        this.clearUnrun()
    }

    /** Re-instantiate the input control state and synchronize the scenario state from a newly fetched catalog. */
    applyCatalog = (
        freshCatalog: CatalogResponse,
        datasetId: string,
        coopId: string | null,
        options?: { preserveStaged?: boolean },
    ): void => {
        if (coopId !== this.#inputTabs.coopId) {
            // A commit's standings for the old scope must not land on the new one.
            this.#commitSequence++
        }
        this.#inputTabs = new InputTabState(
            freshCatalog,
            datasetId,
            coopId,
            options?.preserveStaged ? this.#inputTabs.stagedValues : undefined,
        )
        this.#scenario.applyScenarioState(freshCatalog)
    }

    clearCatalog = (): void => {
        this.#inputTabs.clearCatalog()
    }

    /** Refresh catalog metadata and scenario UUID without resetting slider values or bounds. */
    refreshCatalogMetadata = (
        freshCatalog: CatalogResponse,
        datasetId: string,
    ): void => {
        this.#inputTabs.refreshCatalogMetadata(freshCatalog, datasetId)
        this.#scenario.applyScenarioState(freshCatalog)
    }

    /** Synchronize the active scenario UUID from a backend response. */
    applyScenarioState = (source: { scenarioUUID?: string | null }): void => {
        this.#scenario.applyScenarioState(source)
    }

    /** Apply non-recomputing slider standings and scenario state returned by the backend. */
    applyStandings = (response: ValuesAppliedResponse): void => {
        this.#inputTabs.applyStandings(response)
        this.#scenario.applyScenarioState(response)
    }

    /** Resolve the localized display name of a scenario UUID against the loaded catalog. */
    scenarioNameOf = (
        scenarioUUID: string | null = this.#scenario.scenarioUUID,
        fromCatalog: CatalogResponse | null = this.#inputTabs.catalog,
    ): string | null => {
        return (
            fromCatalog?.scenarioNameOf(scenarioUUID, langState.current) ?? null
        )
    }

    /** Fetch the catalog for the given cooperative scope (or null for the whole area) and discard staged edits. */
    readCatalogForScope = async (coopId: string | null): Promise<void> => {
        const datasetId = this.#callbacks.getDataset()
        const freshCatalog = await client.fetchCatalog(datasetId, coopId)
        if (datasetId !== this.#callbacks.getDataset()) {
            return
        }
        this.applyCatalog(freshCatalog, datasetId, coopId)
    }

    /** Update a slider value locally and mark results as out of sync. */
    setSliderValue = (sliderId: string, value: number): void => {
        this.#inputTabs.setSliderValue(sliderId, value)
        this.markUnrun(sliderId)
    }

    /** Commit all staged control changes to the backend without running the full year simulation. */
    commitAllSliders = async (): Promise<void> => {
        if (!this.#inputTabs.catalog) {
            return
        }
        if (this.#busy || this.#commitInFlight) {
            this.#commitPending = true
            return
        }
        this.#commitInFlight = this.#commitStaged()
        try {
            await this.#commitInFlight
        } finally {
            this.#commitInFlight = null
        }
        if (this.#commitPending && !this.#busy) {
            this.#commitPending = false
            await this.commitAllSliders()
        }
    }

    async #commitStaged(): Promise<void> {
        const valuesToCommit = { ...this.#inputTabs.stagedValues }
        const sliderIds = Object.keys(valuesToCommit)
        if (sliderIds.length === 0) {
            return
        }
        for (const sliderId of sliderIds) {
            this.markUnrun(sliderId)
        }
        const datasetId = this.#callbacks.getDataset()
        const commitNumber = ++this.#commitSequence
        try {
            const response = await client.applyValuesRequest(
                datasetId,
                createValuesRequest({
                    scenarioUUID: null,
                    values: valuesToCommit,
                    coopId: this.#inputTabs.coopId,
                }),
            )
            if (commitNumber !== this.#commitSequence) {
                return
            }
            this.#inputTabs.unstageSliderValues(valuesToCommit)
            this.applyStandings(response)
            client
                .fetchGeo(datasetId)
                .then((geoData) => {
                    if (
                        geoData
                        && commitNumber === this.#commitSequence
                        && datasetId === this.#callbacks.getDataset()
                    ) {
                        this.#callbacks.onGeoUpdated(geoData)
                    }
                })
                .catch(() => {})
        } catch (error) {
            this.#error = formatError(error)
            // The engine never took these, so they must not keep overriding its standings or be resent.
            if (commitNumber === this.#commitSequence) {
                this.#inputTabs.unstageSliderValues(valuesToCommit)
            }
            this.#commitPending = false
        }
    }

    /** Apply a scenario preset to the model without running the full year simulation. */
    pickScenario = async (scenarioUUID: string | null): Promise<void> => {
        const catalog = this.#inputTabs.catalog
        if (!catalog || this.#busy) {
            // In-flight operations will be made abortable in a follow-up change.
            console.error(
                "Cannot pick a scenario while busy or before the catalog is loaded.",
            )
            return
        }
        if (!catalog.isServedScenario(scenarioUUID)) {
            this.#scenario.setStagedScenario(scenarioUUID)
            return
        }
        this.#commitSequence++
        const datasetId = this.#callbacks.getDataset()
        this.#inputTabs.clearStagedValues()
        this.#scenario.setStagedScenario(scenarioUUID)
        this.markUnrun(SCENARIO_EDIT)
        this.#busy = true
        this.#scenario.setLoadingScenario(true)
        try {
            const standings = await client.applyValuesRequest(
                datasetId,
                createValuesRequest({
                    scenarioUUID: scenarioUUID as string,
                    values: {},
                    coopId: null,
                }),
            )
            if (datasetId !== this.#callbacks.getDataset()) {
                this.#scenario.setStagedScenario(null)
                return
            }
            this.#inputTabs = new InputTabState(
                this.#inputTabs.catalog,
                this.#inputTabs.catalogDataset,
                this.#inputTabs.coopId,
            )
            this.applyStandings(standings)
            refreshLiveState()
            this.#scenario.setStagedScenario(null)
            client
                .fetchGeo(datasetId)
                .then((geoData) => {
                    if (geoData && datasetId === this.#callbacks.getDataset()) {
                        this.#callbacks.onGeoUpdated(geoData)
                        this.#callbacks.onRereadCustomGcSettings()
                    }
                })
                .catch(() => {})
        } catch (error) {
            this.#error = formatError(error)
        } finally {
            this.#endBusy()
            this.#scenario.setLoadingScenario(false)
        }
    }

    /** Save the current model state as a named scenario on the backend and refresh the catalog scenario list. */
    saveScenario = async (
        name: string,
        overwrite = false,
    ): Promise<"saved" | "exists" | "failed"> => {
        if (
            !this.#inputTabs.catalog
            || this.#busy
            || this.#scenario.savingScenario
        ) {
            console.error(
                "Cannot save a scenario while busy or before the catalog is loaded.",
            )
            return "failed"
        }
        const datasetId = this.#callbacks.getDataset()
        this.#busy = true
        this.#scenario.setSavingScenario(true)
        this.#scenario.setSaveError(null)
        try {
            const response = await client.saveScenario(
                datasetId,
                name,
                overwrite,
            )
            if (
                datasetId !== this.#callbacks.getDataset()
                || !this.#inputTabs.catalog
            ) {
                return "failed"
            }
            if (!response.saved) {
                if (response.exists) {
                    return "exists"
                }
                this.#scenario.setSaveError(
                    response.reason === "noUser"
                        ? "controls.saveScenario.noUser"
                        : "controls.saveScenario.failed",
                )
                return "failed"
            }
            try {
                const freshCatalog = await client.fetchCatalog(
                    datasetId,
                    this.#inputTabs.coopId,
                )
                if (datasetId === this.#callbacks.getDataset()) {
                    this.refreshCatalogMetadata(freshCatalog, datasetId)
                }
            } catch {
                // Keep the existing scenario list when the follow-up catalog read fails.
            }
            this.#scenario.setStagedScenario(null)
            return "saved"
        } catch {
            this.#scenario.setSaveError("controls.saveScenario.failed")
            return "failed"
        } finally {
            this.#endBusy()
            this.#scenario.setSavingScenario(false)
        }
    }

    /** Execute a full-year simulation run and synchronize results, catalog standings, and map topology. */
    triggerFullSimulation = async (): Promise<void> => {
        const catalog = this.#inputTabs.catalog
        if (!catalog || this.#busy) {
            console.error(
                "Cannot trigger simulation while busy or before the catalog is loaded.",
            )
            return
        }
        this.#busy = true
        try {
            // A slider commit still in flight would otherwise be applied a second time by the run.
            await this.#commitInFlight
            const requestBody: {
                scenarioUUID?: string
                values?: Record<string, number>
            } = {}
            const stagedScenario = this.#scenario.stagedScenario
            if (stagedScenario && catalog.isServedScenario(stagedScenario)) {
                requestBody.scenarioUUID = stagedScenario
            }
            if (Object.keys(this.#inputTabs.stagedValues).length > 0) {
                requestBody.values = { ...this.#inputTabs.stagedValues }
            }
            await this.#runYear(requestBody)
        } catch (error) {
            this.#error = formatError(error)
        } finally {
            this.#endBusy()
        }
    }

    async #runYear(requestBody: {
        scenarioUUID?: string
        values?: Record<string, number>
    }): Promise<void> {
        const datasetId = this.#callbacks.getDataset()
        const coopId = this.#inputTabs.coopId
        const response = await client.postValuesRequest(
            datasetId,
            createValuesRequest({
                scenarioUUID: requestBody.scenarioUUID ?? null,
                values: requestBody.values ?? {},
                coopId,
            }),
        )
        if (datasetId !== this.#callbacks.getDataset()) {
            return
        }
        this.updateAreaResults(response)
        const catalogData = await client.fetchCatalog(datasetId, coopId)
        if (datasetId !== this.#callbacks.getDataset()) {
            return
        }
        this.applyCatalog(catalogData, datasetId, coopId)
        const freshGeo = await client.fetchGeo(datasetId).catch(() => null)
        if (freshGeo && datasetId === this.#callbacks.getDataset()) {
            this.#callbacks.onGeoUpdated(freshGeo)
        }
        if (requestBody.scenarioUUID) {
            refreshLiveState()
            this.#callbacks.onRereadCustomGcSettings()
        }
        this.#scenario.setStagedScenario(null)
        this.clearUnrun()
    }
}
