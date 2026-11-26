import type { GridConnectionSummary } from "lux-shared"
import { untrack } from "svelte"
import { isCompanyGc } from "../company.js"
import type { LuxScope } from "../luxContext.js"

const MODEL_SCOPE: LuxScope = { kind: "model" }

/**
 * Whether the server holds a coop for a building's connections, the way it holds one for a committed filter: asked
 * for and not answered yet (`ask` tells this ask apart from any later one), held (by its id), or none.
 */
export type BuildingCoop =
    | { readonly state: "asked"; readonly ask: number }
    | { readonly state: "held"; readonly coopId: string }
    | { readonly state: "none" }

const NO_COOP: BuildingCoop = { state: "none" }

/** Represent a clicked building on the map and its active connection index (0 = building total, k = connIds[k - 1]). */
export interface BuildingSelection {
    readonly pandid: string
    readonly connIds: readonly string[]
    readonly knownIds: readonly string[]
    readonly index: number
    /** The coop the server holds for the building's connections while it is selected. */
    readonly coop: BuildingCoop
}

/**
 * Single discriminated union representing the active map/result selection and view mode.
 * Only one selection variant can be active at any time, and the company portal view (`view: "company"`)
 * only exists on variants that address a single grid connection.
 *
 * A building is either its total (`building`, several connections) or one of its addresses
 * (`buildingAddress`, a single connection), so only the latter can open the company view.
 *
 * `highlighted: false` keeps a connection or building as the result scope while the map no longer marks it,
 * which is how a hub session freezes the column.
 */
export type ActiveSelection =
    | { readonly kind: "model" }
    | {
          readonly kind: "gc"
          readonly gcId: string
          readonly view: "scope" | "company"
          readonly highlighted: boolean
      }
    | (BuildingSelection & {
          readonly kind: "building"
          readonly index: 0
          readonly highlighted: boolean
      })
    | (BuildingSelection & {
          readonly kind: "buildingAddress"
          readonly view: "scope" | "company"
          readonly highlighted: boolean
      })
    | {
          readonly kind: "node"
          readonly nodeId: string
          readonly stationId: string
          readonly highlighted: boolean
      }
    | {
          readonly kind: "coop"
          readonly source: "selection" | "contract" | "hub" | "project"
          readonly label: string
          readonly coopId: string | null
          readonly gridConnectionIds: readonly string[]
          readonly ask?: number
      }

type CoopSelection = Extract<ActiveSelection, { kind: "coop" }>

type ConnectionSelection = Extract<ActiveSelection, { view: unknown }>

/** A connection, or one address in a building: the only selections the company portal can open on. */
function addressesConnection(
    selection: ActiveSelection,
): selection is ConnectionSelection {
    return selection.kind === "gc" || selection.kind === "buildingAddress"
}

type BuildingKindSelection = Extract<
    ActiveSelection,
    { kind: "building" | "buildingAddress" }
>

function isBuilding(
    selection: ActiveSelection,
): selection is BuildingKindSelection {
    return selection.kind === "building" || selection.kind === "buildingAddress"
}

function sameConnections(
    first: readonly string[],
    second: readonly string[],
): boolean {
    return first.length === second.length && first.every((id, position) => id === second[position])
}

export interface ScopeStateDependencies {
    getGcRows: () => ReadonlyMap<string, GridConnectionSummary>
    onPortalClosed: () => void
}

/** Read-only view of the scope state exposed to components. */
export type ScopeView = Readonly<
    Pick<
        ScopeState,
        | "selectedGcId"
        | "selectedGc"
        | "selectedNodeId"
        | "selectedStationId"
        | "buildingSelection"
        | "companyAvailable"
        | "portalOpen"
        | "showPicker"
        | "luxScope"
        | "selectMapConnection"
        | "selectKnownConnection"
        | "selectMapNode"
        | "showNodeOfStation"
        | "applyBuildingIndex"
        | "selectBuilding"
        | "settleBuildingCoop"
        | "forgetBuildingCoop"
        | "contractPair"
        | "settleContractCoop"
        | "customCoopScope"
        | "selectCoop"
        | "clearMapSelection"
        | "selectWholeArea"
        | "clearSelectedGc"
        | "selectFilterCoop"
        | "selectHubCoop"
        | "viewContractPair"
        | "clearScopeIfKind"
        | "openCompanyPortal"
        | "closeCompanyPortal"
        | "resetForDataset"
    >
>

/**
 * Manage the active map selection, result column scope, multi-connection building picker,
 * and company portal view state through a single selection state machine.
 */
export class ScopeState {
    #selection = $state.raw<ActiveSelection>({ kind: "model" })
    readonly #dependencies: ScopeStateDependencies
    #portalWasOpen = false
    /** How many times a building has asked for a coop, so an answer can tell whether it is still the one wanted. */
    #asks = 0

    selectedGcId = $derived.by((): string | null => {
        const current = this.#selection
        if (current.kind === "gc" && current.highlighted) {
            return current.gcId
        }
        if (current.kind === "buildingAddress" && current.highlighted) {
            return current.connIds[current.index - 1] ?? null
        }
        return null
    })

    buildingSelection = $derived<BuildingSelection | null>(
        isBuilding(this.#selection) && this.#selection.highlighted
            ? this.#selection
            : null,
    )

    selectedNodeId = $derived<string | null>(
        this.#selection.kind === "node" && this.#selection.highlighted
            ? this.#selection.nodeId
            : null,
    )

    selectedStationId = $derived<string | null>(
        this.#selection.kind === "node" && this.#selection.highlighted
            ? this.#selection.stationId
            : null,
    )

    selectedGc = $derived.by((): GridConnectionSummary | null =>
        this.selectedGcId
            ? (this.#dependencies.getGcRows().get(this.selectedGcId) ?? null)
            : null,
    )

    companyAvailable = $derived<boolean>(isCompanyGc(this.selectedGc?.type))

    portalOpen = $derived<boolean>(
        addressesConnection(this.#selection)
            && this.#selection.view === "company"
            && this.companyAvailable,
    )

    showPicker = $derived<boolean>(
        (this.buildingSelection?.knownIds.length ?? 0) > 1,
    )

    luxScope = $derived.by((): LuxScope => {
        const current = this.#selection
        switch (current.kind) {
            case "gc":
                return this.#hasRow(current.gcId)
                    ? { kind: "gc", gridConnectionId: current.gcId }
                    : MODEL_SCOPE
            case "building":
                return current.knownIds.length > 1
                    ? {
                          kind: "coop",
                          coopId: current.coop.state === "held" ? current.coop.coopId : null,
                          gridConnectionIds: current.knownIds,
                      }
                    : MODEL_SCOPE
            case "buildingAddress": {
                const connectionId = current.connIds[current.index - 1]
                return connectionId && this.#hasRow(connectionId)
                    ? { kind: "gc", gridConnectionId: connectionId }
                    : MODEL_SCOPE
            }
            case "node":
                return { kind: "node", gridNodeId: current.nodeId }
            case "coop":
                if (current.coopId) {
                    return {
                        kind: "coop",
                        coopId: current.coopId,
                        gridConnectionIds: current.gridConnectionIds,
                    }
                }
                return current.gridConnectionIds.length >= 2
                    ? {
                          kind: "coop",
                          coopId: null,
                          gridConnectionIds: current.gridConnectionIds,
                      }
                    : MODEL_SCOPE
            case "model":
                return MODEL_SCOPE
        }
    })

    /** A building total whose own coop is on its way: its results wait for it, so the building is read once. */
    scopeSettling = $derived<boolean>(
        (this.#selection.kind === "building" && this.#selection.coop.state === "asked")
            || (this.#selection.kind === "coop" && this.#selection.ask !== undefined),
    )

    contractPair = $derived<CoopSelection | null>(
        this.#selection.kind === "coop" && this.#selection.source === "contract"
            ? this.#selection
            : null,
    )

    customCoopScope = $derived<boolean>(
        (this.luxScope.kind === "coop" || (isBuilding(this.#selection) && this.#selection.coop.state !== "none"))
            && !(this.#selection.kind === "coop" && this.#selection.source === "project"),
    )

    constructor(dependencies: ScopeStateDependencies) {
        this.#dependencies = dependencies

        // The portal closes on any change, not only a selection: the connection can also drop out of the
        // results. Then the company view goes too, so the portal doesn't reopen when the connection returns.
        $effect(() => {
            const open = this.portalOpen
            if (this.#portalWasOpen && !open) {
                untrack(() => {
                    this.#leaveCompanyView()
                    this.#dependencies.onPortalClosed()
                })
            }
            this.#portalWasOpen = open
        })
    }

    #hasRow(connectionId: string): boolean {
        return this.#dependencies.getGcRows().has(connectionId)
    }

    #leaveCompanyView(): void {
        const current = this.#selection
        if (addressesConnection(current) && current.view === "company") {
            this.#selection = { ...current, view: "scope" }
        }
    }

    /** Select a single connection on the map, clearing any open building picker. */
    selectMapConnection = (connectionId: string): void => {
        this.#selection = {
            kind: "gc",
            gcId: connectionId,
            view: "scope",
            highlighted: true,
        }
    }

    /** Select a known connection directly (such as from the filter list or company connection selector). */
    selectKnownConnection = (connectionId: string): void => {
        const current = this.#selection
        const view =
            addressesConnection(current) && current.view === "company"
                ? "company"
                : "scope"
        if (current.kind === "gc" && current.highlighted && current.gcId === connectionId) {
            return
        }
        if (current.kind === "buildingAddress" && current.highlighted && current.connIds[current.index - 1] === connectionId) {
            return
        }
        if (isBuilding(current) && current.connIds.includes(connectionId)) {
            this.#selection = {
                ...current,
                kind: "buildingAddress",
                index: current.connIds.indexOf(connectionId) + 1,
                view,
                highlighted: true,
            }
            return
        }
        this.#selection = {
            kind: "gc",
            gcId: connectionId,
            view,
            highlighted: true,
        }
    }

    selectMapNode = (nodeId: string): void => {
        this.#selection = {
            kind: "node",
            nodeId,
            stationId: nodeId,
            highlighted: true,
        }
    }

    showNodeOfStation = (nodeId: string | null): void => {
        const current = this.#selection
        if (current.kind === "node") {
            this.#selection = {
                ...current,
                nodeId: nodeId ?? current.stationId,
            }
        }
    }

    /** Switch between the building cooperative total (index 0) and an individual connection within a building. */
    applyBuildingIndex = (index: number): void => {
        const current = this.#selection
        if (!isBuilding(current)) {
            return
        }
        const building = {
            pandid: current.pandid,
            connIds: current.connIds,
            knownIds: current.knownIds,
            highlighted: current.highlighted,
            coop: current.coop,
        }
        this.#selection =
            index === 0
                ? { ...building, kind: "building", index: 0 }
                : {
                      ...building,
                      kind: "buildingAddress",
                      index,
                      view:
                          current.kind === "buildingAddress"
                              ? current.view
                              : "scope",
                  }
    }

    /** Select a building on the map, opening the address picker when it contains multiple known connections. */
    selectBuilding = (
        building: { pandid: string; connIds: string[] },
        knownConnectionIds: ReadonlySet<string>,
    ): void => {
        const knownIds = building.connIds.filter((connectionId) =>
            knownConnectionIds.has(connectionId),
        )
        const singleId = knownIds.length === 1 ? knownIds[0] : null
        const base = {
            pandid: building.pandid,
            connIds: building.connIds,
            knownIds,
            highlighted: true,
            coop: this.#coopOnSelect(building.pandid, knownIds),
        }
        this.#selection = singleId
            ? {
                  ...base,
                  kind: "buildingAddress",
                  index: building.connIds.indexOf(singleId) + 1,
                  view: "scope",
              }
            : { ...base, kind: "building", index: 0 }
    }

    /**
     * The coop of a building being selected. The same building selected again keeps the coop it has or has asked
     * for. Any other building with several connections asks for one, and so does one whose coop could not be made
     * before, which gives it another try.
     */
    #coopOnSelect(pandid: string, knownIds: readonly string[]): BuildingCoop {
        const current = this.#selection
        if (
            isBuilding(current)
            && current.pandid === pandid
            && sameConnections(current.knownIds, knownIds)
            && current.coop.state !== "none"
        ) {
            return current.coop
        }
        return knownIds.length > 1 ? { state: "asked", ask: ++this.#asks } : NO_COOP
    }

    /**
     * The server's answer to a building's ask: its coop's id, or null when it holds none for it. Only that ask is
     * answered; a building selected since, or asked again, is left alone.
     */
    settleBuildingCoop = (ask: number, coopId: string | null): void => {
        const current = this.#selection
        if (!isBuilding(current) || current.coop.state !== "asked" || current.coop.ask !== ask) {
            return
        }
        this.#selection = {
            ...current,
            coop: coopId ? { state: "held", coopId } : NO_COOP,
        }
    }

    forgetBuildingCoop = (): void => {
        const current = this.#selection
        if (isBuilding(current) && current.coop.state !== "none") {
            this.#selection = { ...current, coop: NO_COOP }
        }
    }

    forgetCoop = (coopId: string): void => {
        const current = this.#selection
        if (isBuilding(current) && current.coop.state === "held" && current.coop.coopId === coopId) {
            this.#selection = { ...current, coop: NO_COOP }
        } else if (current.kind === "coop" && current.source !== "hub" && current.coopId === coopId) {
            this.#selection = { ...current, coopId: null }
        }
    }

    selectWholeArea = (): void => {
        this.#selection = { kind: "model" }
    }

    /** Clear the map selection. During a hub session the result scope stays put; only the highlight goes. */
    clearMapSelection = (isHubIdle: boolean): void => {
        if (isHubIdle) {
            this.#selection = { kind: "model" }
            return
        }
        this.clearSelectedGc()
    }

    /** Drop the map highlight, keeping the selection as the result scope. */
    clearSelectedGc = (): void => {
        const current = this.#selection
        if (
            current.kind === "gc"
            || current.kind === "node"
            || isBuilding(current)
        ) {
            this.#selection = { ...current, highlighted: false }
        }
    }

    selectFilterCoop = (
        label: string,
        connectionIds: readonly string[],
        coopId: string | null = null,
    ): void => {
        this.#selection = {
            kind: "coop",
            source: "selection",
            label,
            coopId,
            gridConnectionIds: connectionIds,
        }
    }

    selectHubCoop = (coopId: string | null | undefined): void => {
        this.#selection = coopId
            ? {
                  kind: "coop",
                  source: "hub",
                  label: "ehub",
                  coopId,
                  gridConnectionIds: [],
              }
            : { kind: "model" }
    }

    selectCoop = (coopId: string): void => {
        this.#selection = {
            kind: "coop",
            source: "project",
            label: coopId,
            coopId,
            gridConnectionIds: [],
        }
    }

    viewContractPair = (receivingId: string, sendingId: string): void => {
        if (!receivingId || !sendingId || receivingId === sendingId) {
            return
        }
        const gridConnectionIds = [receivingId, sendingId]
        const current = this.contractPair
        if (current && sameConnections(current.gridConnectionIds, gridConnectionIds) && (current.coopId !== null || current.ask !== undefined)) {
            return
        }
        this.#selection = {
            kind: "coop",
            source: "contract",
            label: `${sendingId} → ${receivingId}`,
            coopId: null,
            gridConnectionIds,
            ask: ++this.#asks,
        }
    }

    settleContractCoop = (ask: number, coopId: string | null): void => {
        const current = this.contractPair
        if (!current || current.ask !== ask) {
            return
        }
        this.#selection = {
            kind: "coop",
            source: "contract",
            label: current.label,
            coopId,
            gridConnectionIds: current.gridConnectionIds,
        }
    }

    clearScopeIfKind = (source: "selection" | "contract" | "hub"): void => {
        if (
            this.#selection.kind === "coop"
            && this.#selection.source === source
        ) {
            this.#selection = { kind: "model" }
        }
    }

    openCompanyPortal = (): void => {
        const current = this.#selection
        if (this.companyAvailable && addressesConnection(current)) {
            this.#selection = { ...current, view: "company" }
        }
    }

    closeCompanyPortal = (): void => {
        this.#leaveCompanyView()
    }

    resetForDataset = (): void => {
        this.#selection = { kind: "model" }
    }
}
