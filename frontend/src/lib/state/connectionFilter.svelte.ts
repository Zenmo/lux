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
    if (idsA.length !== idsB.length) {
        return false
    }
    const setB = new Set(idsB)
    return idsA.every((id) => setB.has(id))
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

/** The callback App supplies itself; TopState fills in the rest from its own state. */
export type ConnectionFilterAppCallbacks = Omit<
    ConnectionFilterCallbacks,
    | "getAreaData"
    | "getKnownGcIds"
    | "clearMapSelection"
    | "selectFilterCoop"
    | "selectKnownConnection"
    | "clearScopeIfSelection"
>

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
    /** A configure for `filterCoopIds` is still out, so `filterCoopId` belongs to an older selection. */
    private filterCoopPending = false
    /** The heading for `filterCoopIds`, kept current while its configure is out. */
    private filterCoopLabel = ""
    /** Coop requests go out one at a time, so the server applies configure and clear in the order they were made. */
    private coopRequests: Promise<unknown> = Promise.resolve()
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

    /** True while the user is choosing the buildings for a hub (`OL_UIMode.EHUBSELECTION`). */
    hubSelectionMode = $derived<boolean>(
        this.callbacks.getEHubPhase() === "SELECTING",
    )

    menuRows = $derived(filterMenu(this.presence, this.hubSelectionMode))

    /** The connections a hub may hold, by id — used to narrow whatever the filter selects. */
    hubEligibleIds = $derived<Set<string>>(
        new Set<string>(
            this.gcFacts.filter(canJoinEnergyHub).map((fact) => fact.id),
        ),
    )

    /** Companies by id. A hub needs at least one of them, on top of needing two connections. */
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

    /**
     * Who the filter currently selects.
     *
     * While a hub is being put together, this is narrowed to the connections a hub may hold. The narrowing is
     * silent on purpose: the filters themselves still work as they always do, so a user can pick a
     * neighbourhood or a grid loop and simply get the part of it that can join a hub.
     */
    selectionIds = $derived<readonly string[]>(
        this.hubSelectionMode
            ? this.filterResult.ids.filter((id) => this.hubEligibleIds.has(id))
            : this.filterResult.ids,
    )

    /** Does the current selection hold a company? The server refuses a hub without one. */
    selectionHasCompany = $derived<boolean>(
        this.selectionIds.some((id) => this.companyIds.has(id)),
    )

    promptText = $derived<string | null>(
        this.filterResult.promptKey ? t(this.filterResult.promptKey) : null,
    )

    /** The loop filter is on, and its pick is still outstanding — the panel locks down until it lands. */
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
        // A second pick of the same filter may have landed while this one waited for the server.
        if (this.activeFilters.some((filter) => activeKey(filter) === key)) {
            return
        }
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
    syncGridLoopOverlay = (awaiting: boolean): void => {
        const currentOverlay = this.callbacks.getMapOverlay()
        if (awaiting) {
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

    /**
     * Map click in FILTER mode: the manual picker first, then the loop picker; every other filter is
     * panel-only and a click does nothing.
     *
     * EHUBSELECTION gets the SAME function, because in the source the two share one case label
     * (`f_clickOnMap`: `case EHUBSELECTION: case FILTER:` fall through). Picking a hub's members IS the
     * filter's manual selection, which is why a click does nothing until "Handmatige selectie" is on.
     */
    onMapClick = (click: MapClickPayload): void => {
        if (this.manualMode) {
            // A connection that is switched off cannot be selected, so a click leaves it out.
            const knownGcIds = this.callbacks.getKnownGcIds()
            let ids = this.callbacks
                .clickedConnIds(click)
                .filter((id: string) => knownGcIds.has(id))
            // While a hub is being put together, clicking a house does nothing. The click is dropped here
            // rather than filtered later, so the building never lights up as selected.
            if (this.hubSelectionMode) {
                ids = ids.filter((id: string) => this.hubEligibleIds.has(id))
            }
            // A new click drops a pop-up that is still open, like "Annuleer".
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

    /**
     * Opening shows the panel and switches to FILTER mode; closing clears filters and hands the map back
     * to whatever owns it — DEFAULT normally, but the hub's own mode when a hub is up, so that opening
     * and closing the filter does not throw a configured hub away.
     *
     * A CONFIGURED HUB KEEPS ITS SCOPE. Clearing the map selection would drop the hub's scope — looking
     * something up on the map while a hub stands must not silently swap the result column back to the
     * whole area (#155). `syncSelectionScope` leaves it alone for the same reason.
     */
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

    /**
     * Open the filter panel from a clean slate to select members for an energy hub. The port of
     * `f_startEnergyHubConfiguration` opening `gr_filterInterface`: the filter is the picker, and members
     * are its selection.
     */
    openForEnergyHubSelection = (): void => {
        this.clearAll()
        if (!this.open) {
            this.open = true
            this.callbacks.clearMapSelection()
        }
        setUiMode("EHUBSELECTION") // after opening: togglePanel would have said FILTER
    }

    /** Put a hub's members back as a manual selection, so reconfiguring reopens on what the hub holds. */
    preloadManualMembers = (members: readonly string[]): void => {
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

    /**
     * The filter panel closes, but its state is kept for as long as the hub stands, so reconfiguring the
     * hub reopens on the filters that built it. They are cleared when the hub is closed, in
     * `exitEnergyHubSelection`.
     *
     * Clearing them here would also take the hub's coop down. There is one custom coop at a time, and
     * clearing the filters posts a clear that removes whichever one the model carries -- which, by this
     * point, is the hub's.
     */
    closeOnEnergyHubFinalize = (): void => {
        this.open = false
    }

    /** Close the filter panel and clear all filters when exiting an energy hub. */
    exitEnergyHubSelection = (): void => {
        this.open = false
        this.clearAll()
    }

    private queueCoopRequest = <T>(request: () => Promise<T>): Promise<T> => {
        const next = this.coopRequests.then(request, request)
        this.coopRequests = next.catch(() => {})
        return next
    }

    private commitFilterCoop = async (
        ids: readonly string[],
        label: string,
    ): Promise<void> => {
        this.filterCoopLabel = label
        if (sameIds(this.filterCoopIds, ids)) {
            // Same members, new label (a threshold moved without changing who is in): only the heading changes.
            // While the configure for these members is still out, the coop id held here is an older one; that
            // configure picks the new label up when it lands.
            if (!this.filterCoopPending) {
                this.callbacks.selectFilterCoop(label, ids, this.filterCoopId)
            }
            return
        }
        this.filterCoopIds = [...ids]
        this.filterCoopPending = true
        const datasetId = this.callbacks.getDataset()
        try {
            const committed = await this.queueCoopRequest(() =>
                client.configureFilterCoop(datasetId, [...ids]),
            )
            // A newer selection may have overtaken this one while the request was in flight; that one owns
            // the column now, and its own commit will set the scope.
            if (!sameIds(this.filterCoopIds, ids)) {
                return
            }
            this.filterCoopId = committed?.coopId ?? null
        } catch (error) {
            if (!sameIds(this.filterCoopIds, ids)) {
                return
            }
            console.error("[filter-coop] commit failed", error)
            this.filterCoopId = null
        }
        this.filterCoopPending = false
        this.callbacks.selectFilterCoop(
            this.filterCoopLabel,
            ids,
            this.filterCoopId,
        )
    }

    /** Selection dropped: the coop goes with it, so a session does not accumulate held coops. */
    dropFilterCoop = async (): Promise<void> => {
        if (this.filterCoopId === null && this.filterCoopIds.length === 0) {
            return
        }
        this.filterCoopId = null
        this.filterCoopIds = []
        this.filterCoopPending = false
        const datasetId = this.callbacks.getDataset()
        try {
            // Queued behind any configure still out, so that configure cannot land after this clear and
            // leave the server holding a coop this side has already forgotten.
            await this.queueCoopRequest(() => client.clearFilterCoop(datasetId))
        } catch (error) {
            console.error("[filter-coop] clear failed", error)
        }
    }

    /**
     * Point the result column at the filter's selection: >1 connection => an energy co-op over the selection
     * that the server HOLDS (the engine's real collective aggregation, not a sum of peaks); exactly 1 => that
     * connection; 0 => the whole area.
     *
     * A filter scopes the RESULTS only. The rail keeps reading the whole area because a filter is a way of
     * looking at the model rather than of editing part of it — unlike a hub, which narrows both.
     *
     * Skipped while a hub is not IDLE. ACTIVE: the result column belongs to the hub (#155). SELECTING: the
     * filter is the member picker, and the results stay frozen until finalized, not updated per pick.
     */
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

    /**
     * A dataset switch is a full model reload, so every filter collection resets with it — otherwise loop ids
     * and manual picks from the previous project would match nothing and the next filter would be rejected
     * by the zero-result guard.
     */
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
    }

    /**
     * Forget the filter coop once the new dataset's catalog is in: it belongs to the session that just went
     * away. Forgotten rather than cleared, because there is no coop left on the new model to clear.
     */
    forgetFilterCoop = (): void => {
        this.filterCoopId = null
        this.filterCoopIds = []
        this.filterCoopPending = false
    }
}