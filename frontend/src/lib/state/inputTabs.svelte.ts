import type { CatalogResponse, ValuesAppliedResponse } from "lux-shared"

/** Extract initial slider values keyed by slider ID from a catalog response. */
export function initSliderValues(
    catalogData: CatalogResponse,
): Record<string, number> {
    const values: Record<string, number> = {}
    for (const tab of catalogData.tabsArray) {
        for (const group of tab.groupsArray) {
            for (const slider of group.slidersArray) {
                values[slider.id] = slider.value
            }
        }
    }
    return values
}

/**
 * Hold the state of the input control rail: the loaded catalog, the scope it addresses,
 * active tab selection, current slider values, dynamic bounds, and in-drag staged values.
 */
export class InputTabState {
    catalog = $state<CatalogResponse | null>(null)
    /** Track which dataset `catalog` belongs to, so the dataset-specific tab overrides wait for the matching catalog. */
    catalogDataset = $state<string | null>(null)
    /** Identify the energy hub cooperative the sliders address, or null when addressing the whole area. */
    coopId = $state<string | null>(null)
    activeTab = $state<string>("")

    sliderValues = $state<Record<string, number>>({})
    /** Store model-derived [min, max] bounds returned after slider commits, keyed by slider ID. */
    sliderRanges = $state<Record<string, [number, number]>>({})
    /** Hold slider values that are currently being dragged and have not been committed to the backend yet. */
    stagedValues = $state<Record<string, number>>({})

    /**
     * Replace the active catalog and synchronize slider values, bounds, and tab selection.
     * Pass `preserveStaged: true` when refreshing the catalog without discarding in-progress slider edits.
     */
    applyCatalog = (
        freshCatalog: CatalogResponse,
        datasetId: string,
        coopId: string | null,
        options?: { preserveStaged?: boolean },
    ): void => {
        this.catalog = freshCatalog
        this.catalogDataset = datasetId
        this.coopId = coopId
        this.sliderRanges = {}

        const baseValues = initSliderValues(freshCatalog)
        if (options?.preserveStaged) {
            this.sliderValues = {
                ...baseValues,
                ...this.stagedValues,
            }
        } else {
            this.sliderValues = baseValues
            this.stagedValues = {}
        }

        const tabs = freshCatalog.tabsArray
        if (!tabs.some((tab) => tab.id === this.activeTab)) {
            this.activeTab = tabs[0]?.id ?? ""
        }
    }

    /** Update the catalog metadata (such as the saved scenario list) without resetting slider values or bounds. */
    refreshCatalogMetadata = (
        freshCatalog: CatalogResponse,
        datasetId: string,
    ): void => {
        this.catalog = freshCatalog
        this.catalogDataset = datasetId
    }

    /** Apply the slider values and dynamic bounds returned by the engine after a non-recomputing value update. */
    applyStandings = (response: ValuesAppliedResponse): void => {
        this.sliderValues = {
            ...this.sliderValues,
            ...Object.fromEntries(response.values.asJsReadonlyMapView()),
        }
        const nextRanges: Record<string, [number, number]> = {}
        for (const [sliderId, range] of response.ranges.asJsReadonlyMapView()) {
            const bounds = range.asJsReadonlyArrayView()
            nextRanges[sliderId] = [bounds[0], bounds[1]]
        }
        this.sliderRanges = nextRanges
    }

    /** Record a slider's value locally while it is being dragged. */
    stageSliderInput = (sliderId: string, value: number): void => {
        this.stagedValues = { ...this.stagedValues, [sliderId]: value }
    }

    /** Remove a slider from the staged map once the backend has applied its committed value. */
    unstageSliderValue = (sliderId: string): void => {
        const remaining: Record<string, number> = { ...this.stagedValues }
        delete remaining[sliderId]
        this.stagedValues = remaining
    }

    /** Discard all staged slider values. */
    clearStagedValues = (): void => {
        this.stagedValues = {}
    }

    /** Clear the loaded catalog when a dataset load fails. */
    clearCatalog = (): void => {
        this.catalog = null
        this.catalogDataset = null
    }
}