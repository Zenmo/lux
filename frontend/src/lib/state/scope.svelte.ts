import type { GridConnectionSummary } from "lux-shared"
import { untrack } from "svelte"
import { isCompanyGc } from "../company.js"
import type { LuxScope } from "../luxContext.js"

const MODEL_SCOPE: LuxScope = { kind: "model" }

/** Represent a clicked building on the map and its active connection index (0 = building total, k = connIds[k - 1]). */
export interface BuildingSelection {
    readonly pandid: string
    readonly connIds: readonly string[]
    readonly knownIds: readonly string[]
    readonly index: number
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
      }
    | {
          readonly kind: "coop"
          readonly source: "selection" | "contract" | "hub"
          /** The column's heading, sent along with an ad-hoc read so the result carries it as its scope id. */
          readonly label: string
          readonly coopId: string | null
          readonly gridConnectionIds: readonly string[]
      }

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
        | "buildingSelection"
        | "companyAvailable"
        | "portalOpen"
        | "showPicker"
        | "luxScope"
        | "selectMapConnection"
        | "selectKnownConnection"
        | "selectMapNode"
        | "applyBuildingIndex"
        | "selectBuilding"
        | "clearMapSelection"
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
        this.#selection.kind === "node" ? this.#selection.nodeId : null,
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
                          coopId: null,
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

    /** The heading id an ad-hoc coop read sends: the building's pand id, or the coop selection's label. */
    scopeLabel = $derived.by((): string | null => {
        const current = this.#selection
        if (current.kind === "building") {
            return current.pandid
        }
        return current.kind === "coop" ? current.label : null
    })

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
        this.#selection = { kind: "node", nodeId }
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
        if (current.kind === "gc" || isBuilding(current)) {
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

    viewContractPair = (receivingId: string, sendingId: string): void => {
        if (!receivingId || !sendingId || receivingId === sendingId) {
            return
        }
        this.#selection = {
            kind: "coop",
            source: "contract",
            label: `${sendingId} → ${receivingId}`,
            coopId: null,
            gridConnectionIds: [receivingId, sendingId],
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
