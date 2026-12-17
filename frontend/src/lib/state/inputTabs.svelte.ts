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

/** The ids of the controls a catalog response serves greyed out. */
export function initDisabledIds(catalogData: CatalogResponse): string[] {
    const ids: string[] = []
    for (const tab of catalogData.tabsArray) {
        for (const group of tab.groupsArray) {
            for (const slider of group.slidersArray) {
                if (slider.disabled) {
                    ids.push(slider.id)
                }
            }
        }
    }
    return ids
}

/** Whether each control in a catalog response is shown, keyed by slider ID. */
export function initShownById(
    catalogData: CatalogResponse,
): Record<string, boolean> {
    const shownById: Record<string, boolean> = {}
    for (const tab of catalogData.tabsArray) {
        for (const group of tab.groupsArray) {
            for (const slider of group.slidersArray) {
                shownById[slider.id] = slider.shown
            }
        }
    }
    return shownById
}

/** Read-only view of the input control rail state exposed to components. */
export type InputTabView = Readonly<
    Pick<
        InputTabState,
        | "catalog"
        | "catalogDataset"
        | "coopId"
        | "sliderValues"
        | "sliderRanges"
        | "disabledIds"
        | "shownById"
        | "stagedValues"
    >
>

/**
 * Hold the state of the input control rail: the loaded catalog, the scope it addresses,
 * current slider values, dynamic bounds, the controls greyed out and shown now, and in-drag staged values.
 */
export class InputTabState {
    #catalog = $state<CatalogResponse | null>(null)
    /** Track which dataset `catalog` belongs to, so the dataset-specific tab overrides wait for the matching catalog. */
    #catalogDataset = $state<string | null>(null)
    /** Identify the energy hub cooperative the sliders address, or null when addressing the whole area. */
    #coopId = $state<string | null>(null)

    #sliderValues = $state<Record<string, number>>({})
    /** Store model-derived [min, max] bounds returned after slider commits, keyed by slider ID. */
    #sliderRanges = $state<Record<string, [number, number]>>({})
    /** The controls greyed out right now: what the catalog served, then what each committed change reports. */
    #disabledIds = $state<readonly string[]>([])
    /** Whether each control is shown right now, kept up to date the same way. */
    #shownById = $state<Readonly<Record<string, boolean>>>({})
    /** Hold slider values that have been modified locally and have not been committed to the backend yet. */
    #stagedValues = $state<Record<string, number>>({})

    constructor(
        catalog: CatalogResponse | null = null,
        catalogDataset: string | null = null,
        coopId: string | null = null,
        preservedStagedValues?: Readonly<Record<string, number>>,
    ) {
        this.#catalog = catalog
        this.#catalogDataset = catalogDataset
        this.#coopId = coopId
        if (catalog) {
            this.#disabledIds = initDisabledIds(catalog)
            this.#shownById = initShownById(catalog)
            const baseValues = initSliderValues(catalog)
            if (preservedStagedValues) {
                this.#sliderValues = {
                    ...baseValues,
                    ...preservedStagedValues,
                }
                this.#stagedValues = { ...preservedStagedValues }
            } else {
                this.#sliderValues = baseValues
            }
        }
    }

    get catalog(): CatalogResponse | null {
        return this.#catalog
    }

    get catalogDataset(): string | null {
        return this.#catalogDataset
    }

    get coopId(): string | null {
        return this.#coopId
    }

    get sliderValues(): Readonly<Record<string, number>> {
        return this.#sliderValues
    }

    get sliderRanges(): Readonly<Record<string, readonly [number, number]>> {
        return this.#sliderRanges
    }

    get disabledIds(): readonly string[] {
        return this.#disabledIds
    }

    get shownById(): Readonly<Record<string, boolean>> {
        return this.#shownById
    }

    get stagedValues(): Readonly<Record<string, number>> {
        return this.#stagedValues
    }

    /** Update the catalog metadata (such as the saved scenario list) without resetting slider values or bounds. */
    refreshCatalogMetadata = (
        freshCatalog: CatalogResponse,
        datasetId: string,
    ): void => {
        this.#catalog = freshCatalog
        this.#catalogDataset = datasetId
    }

    /** Apply the slider values, dynamic bounds and greyed-out and shown controls the engine returns after a
      non-recomputing value update. */
    applyStandings = (response: ValuesAppliedResponse): void => {
        this.#sliderValues = {
            ...this.#sliderValues,
            ...Object.fromEntries(response.values.asJsReadonlyMapView()),
            ...this.#stagedValues,
        }
        const nextRanges: Record<string, [number, number]> = {}
        for (const [sliderId, range] of response.ranges.asJsReadonlyMapView()) {
            const bounds = range.asJsReadonlyArrayView()
            nextRanges[sliderId] = [bounds[0], bounds[1]]
        }
        this.#sliderRanges = nextRanges
        this.#disabledIds = [...response.disabledArray]
        this.#shownById = {
            ...this.#shownById,
            ...Object.fromEntries(response.shown.asJsReadonlyMapView()),
        }
    }

    /** Update a control's displayed value and stage it for the next commit. */
    setSliderValue = (sliderId: string, value: number): void => {
        this.#sliderValues = { ...this.#sliderValues, [sliderId]: value }
        this.#stagedValues = { ...this.#stagedValues, [sliderId]: value }
    }

    /** Remove committed slider entries from the staged map once the backend has applied them. */
    unstageSliderValues = (
        committedValues: Readonly<Record<string, number>>,
    ): void => {
        const remaining: Record<string, number> = { ...this.#stagedValues }
        for (const [sliderId, committedValue] of Object.entries(
            committedValues,
        )) {
            if (remaining[sliderId] === committedValue) {
                delete remaining[sliderId]
            }
        }
        this.#stagedValues = remaining
    }

    clearStagedValues = (): void => {
        this.#stagedValues = {}
    }

    clearCatalog = (): void => {
        this.#catalog = null
        this.#catalogDataset = null
    }
}
