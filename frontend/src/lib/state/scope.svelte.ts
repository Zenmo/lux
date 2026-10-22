import type { GridConnectionSummary, ResultsData } from "lux-shared"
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

/** Represent the detail scope that the results column reads: a connection, a grid node, or a cooperative group. */
export type ScopeSelection =
    | {
          readonly type: "gc"
          readonly id: string
      }
    | {
          readonly type: "node"
          readonly id: string
      }
    | {
          readonly type: "coop"
          readonly id?: string | null
          readonly ids?: readonly string[]
          readonly coopId?: string | null
          readonly kind?: "selection" | "contract" | "hub"
      }

/** Describe the scoped results query to execute for the current selection, or null for the whole area. */
export type ScopeRequest =
    | {
          readonly kind: "gc"
          readonly id?: string | null
      }
    | {
          readonly kind: "coop"
          readonly id?: string | null
          readonly ids?: readonly string[]
          readonly coopId?: string | null
      }
    | {
          readonly kind: "node"
          readonly id?: string | null
      }
    | null

export interface ScopeStateCallbacks {
    getAreaData: () => ResultsData | null
    onPortalClosed: () => void
}

/**
 * Manage the active map selection, result column scope, multi-connection building picker,
 * and company portal view state. Enforces invariants so invalid combinations cannot occur.
 */
export class ScopeState {
    selectedGcId = $state<string | null>(null)
    scopeSel = $state<ScopeSelection | null>(null)
    buildingSel = $state<BuildingSelection | null>(null)
    rightView = $state<"scope" | "company">("scope")

    private readonly callbacks!: ScopeStateCallbacks

    selectedGc = $derived.by((): GridConnectionSummary | null => {
        const areaData = this.callbacks.getAreaData()
        if (!this.selectedGcId || !areaData?.gridConnections) {
            return null
        }
        return (
            areaData.gridConnections.find(
                (connection) => connection.id === this.selectedGcId,
            ) ?? null
        )
    })

    selectedGcType = $derived.by((): string | null => {
        if (this.scopeSel?.type !== "gc") {
            return null
        }
        const areaData = this.callbacks.getAreaData()
        return (
            (areaData?.gridConnections ?? []).find(
                (connection) => connection.id === this.scopeSel?.id,
            )?.type ?? null
        )
    })

    companyAvailable = $derived<boolean>(isCompanyGc(this.selectedGcType))

    portalOpen = $derived<boolean>(
        !!(
            this.scopeSel
            && this.companyAvailable
            && this.rightView === "company"
        ),
    )

    selectedNodeId = $derived<string | null>(
        this.scopeSel?.type === "node" ? this.scopeSel.id : null,
    )

    showPicker = $derived<boolean>(
        !!this.buildingSel && this.buildingSel.knownIds.length > 1,
    )

    resultsRequest = $derived.by((): ScopeRequest => {
        const selection = this.scopeSel
        if (!selection) {
            return null
        }
        if (selection.type === "gc") {
            return { kind: "gc", id: selection.id }
        }
        if (selection.type === "coop" && selection.coopId) {
            return {
                kind: "coop",
                id: selection.id,
                coopId: selection.coopId,
            }
        }
        if (selection.type === "coop" && (selection.ids?.length ?? 0) >= 2) {
            return { kind: "coop", id: selection.id, ids: selection.ids }
        }
        if (selection.type === "node") {
            return { kind: "node", id: selection.id }
        }
        return null
    })

    luxScope = $derived.by((): LuxScope => {
        const request = this.resultsRequest
        switch (request?.kind) {
            case "gc":
                return request.id
                    ? { kind: "gc", gridConnectionId: request.id }
                    : MODEL_SCOPE
            case "coop": {
                const gridConnectionIds = request.ids ?? []
                if (request.coopId) {
                    return {
                        kind: "coop",
                        coopId: request.coopId,
                        gridConnectionIds,
                    }
                }
                return gridConnectionIds.length >= 2
                    ? { kind: "coop", coopId: null, gridConnectionIds }
                    : MODEL_SCOPE
            }
            case "node":
                return request.id
                    ? { kind: "node", gridNodeId: request.id }
                    : MODEL_SCOPE
            default:
                return MODEL_SCOPE
        }
    })

    constructor(callbacks: ScopeStateCallbacks) {
        this.callbacks = callbacks
    }

    private hasConnectionInAreaData(connectionId: string): boolean {
        const areaData = this.callbacks.getAreaData()
        return (
            areaData?.gridConnections.some(
                (connection) => connection.id === connectionId,
            ) ?? false
        )
    }

    private runTransition(mutate: () => void): void {
        const wasPortalOpen = this.portalOpen
        mutate()
        if (!this.companyAvailable && this.rightView === "company") {
            this.rightView = "scope"
        }
        if (wasPortalOpen && !this.portalOpen) {
            this.callbacks.onPortalClosed()
        }
    }

    /** Select a single connection on the map, clearing any open building picker. */
    onMapSelect = (connectionId: string): void => {
        this.runTransition(() => {
            this.buildingSel = null
            this.selectedGcId = connectionId
            this.scopeSel = this.hasConnectionInAreaData(connectionId)
                ? { type: "gc", id: connectionId }
                : null
        })
    }

    /** Select a known connection directly (such as from the filter list or company connection selector). */
    selectKnownConnection = (connectionId: string): void => {
        this.runTransition(() => {
            this.selectedGcId = connectionId
            this.scopeSel = { type: "gc", id: connectionId }
        })
    }

    /** Select a transformer grid node on the map, clearing any connection or building selection. */
    onMapSelectNode = (nodeId: string): void => {
        this.runTransition(() => {
            this.buildingSel = null
            this.selectedGcId = null
            this.scopeSel = { type: "node", id: nodeId }
        })
    }

    /** Switch between the building cooperative total (index 0) and an individual connection within a building. */
    applyBuildingIndex = (
        index: number,
        knownConnectionIds: ReadonlySet<string>,
    ): void => {
        if (!this.buildingSel) {
            return
        }
        this.runTransition(() => {
            if (!this.buildingSel) {
                return
            }
            const nextBuilding: BuildingSelection = {
                ...this.buildingSel,
                index,
            }
            this.buildingSel = nextBuilding
            if (index === 0) {
                this.selectedGcId = null
                this.scopeSel =
                    nextBuilding.knownIds.length > 1
                        ? {
                              type: "coop",
                              id: nextBuilding.pandid,
                              ids: nextBuilding.knownIds,
                          }
                        : null
                return
            }
            const connectionId = nextBuilding.connIds[index - 1]
            this.selectedGcId = connectionId ?? null
            this.scopeSel =
                connectionId && knownConnectionIds.has(connectionId)
                    ? { type: "gc", id: connectionId }
                    : null
        })
    }

    /** Select a building on the map, opening the address picker when it contains multiple known connections. */
    selectBuilding = (
        building: { pandid: string; connIds: string[] },
        knownConnectionIds: ReadonlySet<string>,
    ): void => {
        const knownIds = building.connIds.filter((connectionId) =>
            knownConnectionIds.has(connectionId),
        )
        if (knownIds.length > 1) {
            this.buildingSel = {
                pandid: building.pandid,
                connIds: building.connIds,
                knownIds,
                index: 0,
            }
            this.applyBuildingIndex(0, knownConnectionIds)
            return
        }
        this.runTransition(() => {
            const singleId = knownIds[0] ?? null
            this.buildingSel = {
                pandid: building.pandid,
                connIds: building.connIds,
                knownIds,
                index: singleId ? building.connIds.indexOf(singleId) + 1 : 0,
            }
            if (singleId) {
                this.selectedGcId = singleId
                this.scopeSel = this.hasConnectionInAreaData(singleId)
                    ? { type: "gc", id: singleId }
                    : null
            } else {
                this.selectedGcId = null
                this.scopeSel = null
            }
        })
    }

    /** Clear the active map selection while keeping the result scope intact if an energy hub session is active. */
    clearMapSelection = (isHubIdle: boolean): void => {
        this.runTransition(() => {
            this.buildingSel = null
            this.selectedGcId = null
            if (isHubIdle) {
                this.scopeSel = null
            }
        })
    }

    /** Clear only the highlighted connection ID (such as when closing the mini connection card). */
    clearSelectedGc = (): void => {
        this.runTransition(() => {
            this.selectedGcId = null
        })
    }

    /** Point the result scope at a filter selection cooperative. */
    selectFilterCoop = (
        label: string,
        connectionIds: readonly string[],
        coopId: string | null = null,
    ): void => {
        this.runTransition(() => {
            this.selectedGcId = null
            this.scopeSel = {
                type: "coop",
                id: label,
                coopId,
                ids: connectionIds,
                kind: "selection",
            }
        })
    }

    /** Point the result scope at a configured energy hub cooperative. */
    selectHubCoop = (coopId: string | null | undefined): void => {
        this.runTransition(() => {
            this.selectedGcId = null
            this.scopeSel = coopId
                ? {
                      type: "coop",
                      id: "ehub",
                      coopId,
                      kind: "hub",
                  }
                : null
        })
    }

    /** Point the result scope at a capacity-sharing contract pair. */
    viewContractPair = (receivingId: string, sendingId: string): void => {
        if (!receivingId || !sendingId || receivingId === sendingId) {
            return
        }
        this.runTransition(() => {
            this.selectedGcId = null
            this.scopeSel = {
                type: "coop",
                id: `${sendingId} → ${receivingId}`,
                ids: [receivingId, sendingId],
                kind: "contract",
            }
        })
    }

    /** Clear the result scope if it currently matches the given cooperative kind. */
    clearScopeIfKind = (kind: "selection" | "contract" | "hub"): void => {
        if (this.scopeSel?.type === "coop" && this.scopeSel.kind === kind) {
            this.runTransition(() => {
                this.scopeSel = null
                this.selectedGcId = null
            })
        }
    }

    /** Open the company portal for the currently selected company connection. */
    openCompanyPortal = (): void => {
        if (this.companyAvailable) {
            this.rightView = "company"
        }
    }

    /** Close the company portal and return to the connection scope results view. */
    closeCompanyPortal = (): void => {
        this.runTransition(() => {
            this.rightView = "scope"
        })
    }

    /** Promote a waiting connection to a full connection scope once a simulation run covers it. */
    syncWithAreaResults = (areaData: ResultsData | null): void => {
        this.runTransition(() => {
            const connectionId = this.selectedGcId
            if (!connectionId) {
                return
            }
            const coveredByRun = (areaData?.gridConnections ?? []).some(
                (connection) => connection.id === connectionId,
            )
            if (
                coveredByRun
                && (this.scopeSel?.type !== "gc"
                    || this.scopeSel.id !== connectionId)
            ) {
                this.scopeSel = { type: "gc", id: connectionId }
            }
        })
    }

    /** Reset all selection and scope state when switching datasets. */
    resetForDataset = (): void => {
        this.buildingSel = null
        this.selectedGcId = null
        this.scopeSel = null
        this.rightView = "scope"
    }
}