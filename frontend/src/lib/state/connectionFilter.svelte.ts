import type { GeoResponse, ResultsData } from "lux-shared"
import { client } from "../client.js"
import {
    activeKey,
    activeLabelKey,
    applyFilters,
    buildFacts,
    canJoinEnergyHub,
    filterDef,
    filterMenu,
    GC_TYPE_UTILITY,
    presenceOf,
    VALUE_FILTERS,
    type ActiveFilter,
    type FilterId,
} from "../filters.js"
import { t } from "../i18n/labels.js"
import type { MapOverlay } from "../overlays.js"
import {
    setUiMode,
    type MapClickPayload,
    type UiMode,
} from "../uimode.svelte.js"

const GRID_LOOP_OVERLAY: MapOverlay = "GRID_NEIGHBOURS"

function sameIds(idsA: readonly string[], idsB: readonly string[]): boolean {
    return idsA.length === idsB.length && idsA.every((id) => idsB.includes(id))
}

export interface ManualBuildingPick {
    readonly pandid: string
    readonly ids: readonly string[]
    readonly picked: readonly string[]
}

export interface ConnectionFilterCallbacks {
    getDataset: () => string
    getAreaData: () => ResultsData | null
    getKnownGcIds: () => ReadonlySet<string>
    getGeo: () => GeoResponse | null
    getEngineBuildingOf: () => ReadonlyMap<string, string>
    getRingNodeIds: () => readonly string[]
    ringOfConn: (connectionId: string) => string | null
    ringOfNode: (nodeId: string | null) => string | null
    getInstalledPVOfConnection: () => ReadonlyMap<string, number>
    getEHubPhase: () => "IDLE" | "SELECTING" | "ACTIVE"
    clickedConnIds: (click: MapClickPayload) => string[]
    clearMapSelection: () => void
    selectFilterCoop: (
        label: string,
        connectionIds: readonly string[],
        coopId: string | null,
    ) => void
    selectKnownConnection: (connectionId: string) => void
    clearScopeIfSelection: () => void
    getMapOverlay: () => MapOverlay
    canSelectGridNeighboursOverlay: () => boolean
    selectOverlay: (overlay: MapOverlay) => void
}

/**
 * Manage the map connection filter and group-selection panel, including manual building picks,
 * grid-loop and neighborhood pickers, and synchronization of filtered connection groups with the backend.
 */
export class ConnectionFilterState {
    open = $state(false)
    activeFilters = $state<ActiveFilter[]>([])
    manualMode = $state(false)
    loops = $state<string[]>([])
    regions = $state<string[]>([])
    manualSelected = $state<string[]>([])
    manualDeselected = $state<string[]>([])
    /** Record the manual collections as they stood when manual mode was entered, or null while the manual mode is off. */
    manualPicksAtStart = $state<{
        selected: string[]
        deselected: string[]
    } | null>(null)
    /** Hold the open multi-connection building popup during manual selection, if any. */
    manualPick = $state<ManualBuildingPick | null>(null)
    error = $state<string | null>(null)

    private readonly callbacks!: ConnectionFilterCallbacks
    private overlayBeforeLoopPick: MapOverlay | null = null
    private filterCoopId: string | null = null
    private filterCoopIds: string[] = []
    private thresholdSequence = 0

    shownManualPick = $derived<ManualBuildingPick | null>(
        this.manualMode && this.open ? this.manualPick : null,
    )

    geoIds = $derived<Set<string>>(
        new Set<string>(
            (this.callbacks.getGeo()?.connectionsArray ?? []).map(
                (connection) => String(connection.id),
            ),
        ),
    )

    regionOf = $derived.by((): Map<string, string> => {
        const byConnection = new Map<string, string>()
        for (const connection of this.callbacks.getGeo()?.connectionsArray
            ?? []) {
            if (connection.regionId) {
                byConnection.set(
                    String(connection.id),
                    String(connection.regionId),
                )
            }
        }
        return byConnection
    })

    availableRegions = $derived(this.callbacks.getGeo()?.regionsArray ?? [])

    regionIds = $derived<Set<string>>(
        new Set<string>(this.availableRegions.map((region) => region.id)),
    )

    gcFacts = $derived(
        buildFacts({
            rows: this.callbacks.getAreaData()?.gridConnections ?? [],
            buildingOf: this.callbacks.getEngineBuildingOf(),
            loopOf: this.callbacks.ringOfConn,
            geoIds: this.geoIds,
            regionOf: this.regionOf,
            installedPVOf: this.callbacks.getInstalledPVOfConnection(),
        }),
    )

    gridLoopIds = $derived<Set<string>>(
        new Set<string>(this.callbacks.getRingNodeIds().map(String)),
    )

    presence = $derived(
        presenceOf(this.gcFacts, this.gridLoopIds, this.regionIds),
    )

    hubSelectionMode = $derived<boolean>(
        this.callbacks.getEHubPhase() === "SELECTING",
    )

    menuRows = $derived(filterMenu(this.presence, this.hubSelectionMode))

    hubEligibleIds = $derived<Set<string>>(
        new Set<string>(
            this.gcFacts.filter(canJoinEnergyHub).map((fact) => fact.id),
        ),
    )

    companyIds = $derived<Set<string>>(
        new Set<string>(
            this.gcFacts
                .filter((fact) => fact.type === GC_TYPE_UTILITY)
                .map((fact) => fact.id),
        ),
    )

    pickers = $derived({
        loops: this.loops,
        manualSelected: this.manualSelected,
        manualDeselected: this.manualDeselected,
        regions: this.regions,
    })

    filterResult = $derived(
        applyFilters(this.gcFacts, this.activeFilters, this.pickers),
    )

    selectionIds = $derived<readonly string[]>(
        this.hubSelectionMode
            ? this.filterResult.ids.filter((id) => this.hubEligibleIds.has(id))
            : this.filterResult.ids,
    )

    selectionHasCompany = $derived<boolean>(
        this.selectionIds.some((id) => this.companyIds.has(id)),
    )

    promptText = $derived<string | null>(
        this.filterResult.promptKey ? t(this.filterResult.promptKey) : null,
    )

    awaitingGridLoop = $derived<boolean>(
        this.activeFilters.some(
            (filter) => filter.id === "GRIDTOPOLOGY_SELECTEDLOOP",
        ) && this.loops.length === 0,
    )

    canClearManual = $derived<boolean>(
        this.manualMode
            && this.manualPicksAtStart !== null
            && !(
                sameIds(this.manualSelected, this.manualPicksAtStart.selected)
                && sameIds(
                    this.manualDeselected,
                    this.manualPicksAtStart.deselected,
                )
            ),
    )

    summary = $derived<string>(
        this.activeFilters
            .map((filter) => t(activeLabelKey(filter)))
            .join(" + "),
    )

    selectedPandIds = $derived.by((): string[] => {
        if (!this.open) {
            return []
        }
        const buildingOf = this.callbacks.getEngineBuildingOf()
        const pandIds = new Set<string>()
        for (const connectionId of this.selectionIds) {
            const buildingId = buildingOf.get(connectionId)
            if (buildingId) {
                pandIds.add(buildingId)
            }
        }
        if (this.shownManualPick) {
            pandIds.add(this.shownManualPick.pandid)
        }
        return [...pandIds]
    })

    constructor(callbacks: ConnectionFilterCallbacks) {
        this.callbacks = callbacks
    }

    /** Apply a candidate filter list, rejecting non-threshold changes that would produce zero results. */
    commitFilters = (
        nextFilters: ActiveFilter[],
        allowZero = false,
    ): boolean => {
        const result = applyFilters(this.gcFacts, nextFilters, {
            loops: this.loops,
            manualSelected: this.manualSelected,
            manualDeselected: this.manualDeselected,
            regions: this.regions,
        })
        if (result.revertedKey && !allowZero) {
            this.error = t("filter.error.noResults")
            return false
        }
        this.error =
            result.ids.length === 0 && result.revertedKey
                ? t("filter.error.noResults")
                : null
        this.activeFilters = nextFilters
        return true
    }

    private withServerMatches = async (
        filter: ActiveFilter,
    ): Promise<ActiveFilter> => {
        const valueFilter = VALUE_FILTERS[filter.id]
        if (!valueFilter) {
            return filter
        }
        const answer = await client.fetchFilterMatches(
            this.callbacks.getDataset(),
            valueFilter,
            filter.threshold ?? 0,
        )
        return { ...filter, matchIds: answer.gridConnectionIdsArray }
    }

    /** Re-query server matches for active annual-value filters after simulation results update. */
    refreshServerMatches = async (): Promise<void> => {
        const currentRows = this.activeFilters
        if (
            !currentRows.some((filter) => VALUE_FILTERS[filter.id as FilterId])
        ) {
            return
        }
        const nextRows = await Promise.all(
            currentRows.map(this.withServerMatches),
        )
        if (this.activeFilters === currentRows) {
            this.commitFilters(nextRows, true)
        }
    }

    /** Add a filter to the active list, clearing any manual selection when picking a non-manual filter. */
    pickFilter = async (id: FilterId, arg?: string): Promise<void> => {
        const key = arg ? `${id}:${arg}` : id
        if (this.activeFilters.some((filter) => activeKey(filter) === key)) {
            return
        }
        const definition = filterDef(id)
        const row = await this.withServerMatches({
            id,
            arg,
            threshold: definition.threshold?.initial,
        })
        const baseFilters =
            id === "MANUAL_SELECTION"
                ? [...this.activeFilters]
                : this.activeFilters.filter(
                      (filter) => filter.id !== "MANUAL_SELECTION",
                  )
        this.commitFilters([...baseFilters, row])
    }

    /** Remove a single filter by its active key and re-evaluate the remaining filters. */
    removeFilter = (key: string): void => {
        if (key === "GRIDTOPOLOGY_SELECTEDLOOP") {
            this.cancelGridLoopFilter()
            return
        }
        const nextFilters = this.activeFilters.filter(
            (filter) => activeKey(filter) !== key,
        )
        if (nextFilters.length === 0) {
            this.clearAll()
            return
        }
        this.commitFilters(nextFilters, true)
    }

    /** Cancel the grid-loop filter and clear selected loops. */
    cancelGridLoopFilter = (): void => {
        this.loops = []
        this.error = null
        const nextFilters = this.activeFilters.filter(
            (filter) => filter.id !== "GRIDTOPOLOGY_SELECTEDLOOP",
        )
        if (nextFilters.length === 0) {
            this.clearAll()
        } else {
            this.commitFilters(nextFilters, true)
        }
    }

    /** Automatically switch to the grid-neighbors map overlay while awaiting a grid-loop click, then restore. */
    syncGridLoopOverlay = (): void => {
        const currentOverlay = this.callbacks.getMapOverlay()
        if (this.awaitingGridLoop) {
            if (currentOverlay === GRID_LOOP_OVERLAY) {
                return
            }
            if (!this.callbacks.canSelectGridNeighboursOverlay()) {
                return
            }
            this.overlayBeforeLoopPick = currentOverlay
            this.callbacks.selectOverlay(GRID_LOOP_OVERLAY)
        } else if (this.overlayBeforeLoopPick !== null) {
            const previousOverlay = this.overlayBeforeLoopPick
            this.overlayBeforeLoopPick = null
            if (currentOverlay === GRID_LOOP_OVERLAY) {
                this.callbacks.selectOverlay(previousOverlay)
            }
        }
    }

    /** Clear all active filters, manual selections, loop/region picks, and held server filter cooperatives. */
    clearAll = (): void => {
        this.activeFilters = []
        this.loops = []
        this.regions = []
        this.manualSelected = []
        this.manualDeselected = []
        this.manualMode = false
        this.manualPicksAtStart = null
        this.manualPick = null
        this.error = null
        if (this.callbacks.getEHubPhase() === "IDLE") {
            this.callbacks.clearScopeIfSelection()
        }
        void this.dropFilterCoop()
    }

    /** Update the numeric threshold of an active filter and refresh its server matches. */
    setThreshold = async (key: string, value: number): Promise<void> => {
        const current = this.activeFilters.find(
            (filter) => activeKey(filter) === key,
        )
        if (!current) {
            return
        }
        const requestNumber = ++this.thresholdSequence
        const updatedRow = await this.withServerMatches({
            ...current,
            threshold: value,
        })
        if (requestNumber !== this.thresholdSequence) {
            return
        }
        this.commitFilters(
            this.activeFilters.map((filter) =>
                activeKey(filter) === key ? updatedRow : filter,
            ),
            true,
        )
    }

    /** Toggle a neighborhood region in the region filter picker. */
    toggleRegion = (regionId: string): void => {
        this.regions = this.regions.includes(regionId)
            ? this.regions.filter((existingId) => existingId !== regionId)
            : [...this.regions, regionId]
        this.commitFilters([...this.activeFilters], true)
    }

    /** Toggle manual map selection mode and snapshot current picks so the session can be undone. */
    toggleManualMode = (): void => {
        this.manualMode = !this.manualMode
        this.manualPick = null
        this.manualPicksAtStart = this.manualMode
            ? {
                  selected: [...this.manualSelected],
                  deselected: [...this.manualDeselected],
              }
            : null
    }

    /** Undo manual clicks made during the current manual-selection session. */
    clearManualSelection = (): void => {
        if (!this.manualPicksAtStart) {
            return
        }
        this.manualSelected = [...this.manualPicksAtStart.selected]
        this.manualDeselected = [...this.manualPicksAtStart.deselected]
        this.manualPick = null
        this.error = null
        const nothingPicked =
            this.manualSelected.length === 0
            && this.manualDeselected.length === 0
        this.commitFilters(
            nothingPicked
                ? this.activeFilters.filter(
                      (filter) => filter.id !== "MANUAL_SELECTION",
                  )
                : [...this.activeFilters],
            true,
        )
    }

    /** Add or remove connection IDs in the manual selection sets. */
    setManualPicks = (ids: readonly string[], select: boolean): void => {
        if (ids.length === 0) {
            return
        }
        const selected = new Set(this.manualSelected)
        const deselected = new Set(this.manualDeselected)
        for (const id of ids) {
            selected.delete(id)
            deselected.delete(id)
        }
        for (const id of ids) {
            ;(select ? selected : deselected).add(id)
        }
        this.manualSelected = [...selected]
        this.manualDeselected = [...deselected]
        if (
            !this.activeFilters.some(
                (filter) => filter.id === "MANUAL_SELECTION",
            )
        ) {
            this.commitFilters(
                [...this.activeFilters, { id: "MANUAL_SELECTION" }],
                true,
            )
        }
    }

    private toggleManualIds = (ids: readonly string[]): void => {
        const currentlySelected = new Set(this.selectionIds)
        this.setManualPicks(ids, !ids.some((id) => currentlySelected.has(id)))
    }

    private openManualPick = (pandid: string, ids: readonly string[]): void => {
        const selected = ids.filter((id) => this.selectionIds.includes(id))
        this.manualPick = {
            pandid,
            ids: [...ids],
            picked: selected.length ? selected : [...ids],
        }
    }

    /** Close the multi-connection building popup without applying changes. */
    closeManualPick = (): void => {
        this.manualPick = null
    }

    /** Toggle an individual connection (or all connections when index === 0) inside the manual building popup. */
    toggleManualPick = (index: number): void => {
        if (!this.manualPick) {
            return
        }
        const { ids, picked } = this.manualPick
        if (index === 0) {
            const allOn = ids.every((id) => picked.includes(id))
            this.manualPick = {
                ...this.manualPick,
                picked: allOn ? [] : [...ids],
            }
            return
        }
        const id = ids[index - 1]
        this.manualPick = {
            ...this.manualPick,
            picked: picked.includes(id)
                ? picked.filter((pickedId) => pickedId !== id)
                : [...picked, id],
        }
    }

    /** Apply the toggled connections from the manual building popup to the manual selection. */
    confirmManualPick = (): void => {
        if (!this.manualPick) {
            return
        }
        const { ids, picked } = this.manualPick
        this.manualPick = null
        const currentlySelected = new Set(this.selectionIds)
        this.setManualPicks(
            ids.filter(
                (id) => picked.includes(id) && !currentlySelected.has(id),
            ),
            true,
        )
        this.setManualPicks(
            ids.filter(
                (id) => !picked.includes(id) && currentlySelected.has(id),
            ),
            false,
        )
    }

    private toggleLoopOfClick = (click: MapClickPayload): void => {
        const loop =
            this.callbacks
                .clickedConnIds(click)
                .map((id: string) => this.callbacks.ringOfConn(id))
                .find(Boolean)
            ?? this.callbacks.ringOfNode(click.nodeId ?? null)
        if (!loop) {
            return
        }
        const loops = new Set(this.loops)
        if (loops.has(loop)) {
            loops.delete(loop)
        } else {
            loops.add(loop)
        }
        this.loops = [...loops]
    }

    /** Handle map clicks in FILTER and EHUBSELECTION modes. */
    onMapClick = (click: MapClickPayload): void => {
        if (this.manualMode) {
            const knownGcIds = this.callbacks.getKnownGcIds()
            let ids = this.callbacks
                .clickedConnIds(click)
                .filter((id: string) => knownGcIds.has(id))
            if (this.hubSelectionMode) {
                ids = ids.filter((id: string) => this.hubEligibleIds.has(id))
            }
            this.manualPick = null
            if (click.building && ids.length > 1) {
                this.openManualPick(String(click.building.pandid), ids)
            } else if (ids.length) {
                this.toggleManualIds(ids)
            }
            return
        }
        if (
            this.activeFilters.some(
                (filter) => filter.id === "GRIDTOPOLOGY_SELECTEDLOOP",
            )
        ) {
            this.toggleLoopOfClick(click)
        }
    }

    private mapModeWithoutFilter = (): UiMode => {
        const phase = this.callbacks.getEHubPhase()
        if (phase === "SELECTING") {
            return "EHUBSELECTION"
        }
        if (phase === "ACTIVE") {
            return "EHUB"
        }
        return "DEFAULT"
    }

    /** Open or close the filter panel on the map and update the active UI mode accordingly. */
    togglePanel = (): void => {
        this.open = !this.open
        if (this.open) {
            if (this.callbacks.getEHubPhase() !== "ACTIVE") {
                this.callbacks.clearMapSelection()
            }
            setUiMode("FILTER")
        } else {
            setUiMode(this.mapModeWithoutFilter())
            this.clearAll()
        }
    }

    /** Open the filter panel from a clean slate to select members for an energy hub. */
    openForEnergyHubSelection = (): void => {
        this.clearAll()
        if (!this.open) {
            this.open = true
            this.callbacks.clearMapSelection()
        }
        setUiMode("EHUBSELECTION")
    }

    /** Reopen energy hub member selection pre-populated with the hub's existing members. */
    reconfigureEnergyHubMembers = (members: readonly string[]): void => {
        this.openForEnergyHubSelection()
        if (members.length === 0) {
            return
        }
        this.manualSelected = [...members]
        this.manualMode = true
        this.manualPicksAtStart = {
            selected: [...members],
            deselected: [],
        }
        this.commitFilters([{ id: "MANUAL_SELECTION" }], true)
    }

    /** Hide the filter panel when an energy hub is finalized while keeping its filter state for reconfiguration. */
    closeOnEnergyHubFinalize = (): void => {
        this.open = false
    }

    /** Close the filter panel and clear all filters when exiting an energy hub. */
    exitEnergyHubSelection = (): void => {
        this.open = false
        this.clearAll()
    }

    private commitFilterCoop = async (
        ids: readonly string[],
        label: string,
    ): Promise<void> => {
        if (sameIds(this.filterCoopIds, ids)) {
            this.callbacks.selectFilterCoop(label, ids, this.filterCoopId)
            return
        }
        this.filterCoopIds = [...ids]
        try {
            const committed = await client.configureFilterCoop(
                this.callbacks.getDataset(),
                [...ids],
            )
            if (!sameIds(this.filterCoopIds, ids)) {
                return
            }
            this.filterCoopId = committed?.coopId ?? null
            this.callbacks.selectFilterCoop(label, ids, this.filterCoopId)
        } catch (error) {
            console.error("[filter-coop] commit failed", error)
            this.filterCoopId = null
            this.callbacks.selectFilterCoop(label, ids, null)
        }
    }

    /** Clear any held filter cooperative on the backend. */
    dropFilterCoop = async (): Promise<void> => {
        if (this.filterCoopId === null && this.filterCoopIds.length === 0) {
            return
        }
        this.filterCoopId = null
        this.filterCoopIds = []
        try {
            await client.clearFilterCoop(this.callbacks.getDataset())
        } catch (error) {
            console.error("[filter-coop] clear failed", error)
        }
    }

    /** Synchronize the result column scope with the current filter selection when the filter panel is open. */
    syncSelectionScope = (): void => {
        if (!this.open || this.callbacks.getEHubPhase() !== "IDLE") {
            return
        }
        const ids = this.selectionIds
        const label = this.summary
        if (ids.length > 1) {
            void this.commitFilterCoop([...ids], label)
        } else if (ids.length === 1) {
            this.callbacks.selectKnownConnection(ids[0])
            void this.dropFilterCoop()
        } else {
            this.callbacks.clearScopeIfSelection()
            void this.dropFilterCoop()
        }
    }

    /** Reset all filter state and forget held server filter cooperatives when switching datasets. */
    resetForDataset = (): void => {
        this.activeFilters = []
        this.loops = []
        this.regions = []
        this.manualSelected = []
        this.manualDeselected = []
        this.manualMode = false
        this.manualPicksAtStart = null
        this.manualPick = null
        this.error = null
        this.filterCoopId = null
        this.filterCoopIds = []
    }
}