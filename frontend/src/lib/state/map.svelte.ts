import type {
    AssetDataResponse,
    BuildingAssetData,
    BuildingSummary,
    GeoConnection,
    GeoResponse,
    GridConnectionSummary,
    GridNodeSummary,
    ResultsData,
} from "lux-shared"
import { client } from "../client.js"
import { t } from "../i18n/labels.js"
import { assetConnectionsOf } from "../map/assetTypes.js"
import type { MapLayerId } from "../mapLayers.js"
import {
    bucketOf,
    bucketsFor,
    isCategorical,
    ordinalOf,
    overlayDef,
    type MapOverlay,
    type OverlaySlot,
} from "../overlays.js"
import { themeState } from "../theme.svelte.js"
import type { MapClickPayload } from "../uimode.svelte.js"

export const BASEMAP_VALUES = ["kaart", "grijs", "luchtfoto"] as const

/** Represent the basemap picker choice ('kaart' follows the active theme). */
export type BasemapChoice = "kaart" | "grijs" | "luchtfoto"

/** Represent the concrete basemap tile style passed to MapView. */
export type ResolvedBasemap = "dark" | "light" | "grijs" | "luchtfoto"

/** Represent the congestion direction filter (offtake, feed-in, or both). */
export type CongestionDirection = "afname" | "teruglevering" | "beide"

const MV_RING_TYPE = "SUBMV"

function initBasemap(): BasemapChoice {
    try {
        const saved = localStorage.getItem("lux-basemap")
        if (
            saved !== null
            && (BASEMAP_VALUES as readonly string[]).includes(saved)
        ) {
            return saved as BasemapChoice
        }
    } catch {
        // Ignore storage read errors in restricted environments.
    }
    return "kaart"
}

function loadOf(
    row: GridNodeSummary | BuildingSummary,
    direction: CongestionDirection,
): number | null | undefined {
    return direction === "afname"
        ? row.offtakeLoad_fr
        : direction === "teruglevering"
          ? row.feedinLoad_fr
          : row.load_fr
}

export interface MapStateCallbacks {
    getAreaData: () => ResultsData | null
    getResultsReady: () => boolean
    getGcRows: () => ReadonlyMap<string, GridConnectionSummary>
    getOverlaySlots: () => readonly OverlaySlot[]
}

/**
 * Manage map topology, installed asset data, static GeoJSON layers, layer visibility,
 * basemap/dimension choices, active building overlay selection, and overlay rank calculations.
 */
export class MapState {
    viewDim = $state<"2d" | "3dplus">("2d")
    basemap = $state<BasemapChoice>(initBasemap())
    drawerOpen = $state<"layers" | "legend" | null>(null)

    geo = $state<GeoResponse | null>(null)
    assetData = $state<AssetDataResponse | null>(null)
    chargers = $state<any>(null)
    congestie = $state<any>(null)
    congMode = $state<"afname" | "opwek">("afname")
    storingen = $state<any>(null)
    feeders = $state<any>(null)

    layerOn = $state<Record<MapLayerId, boolean>>({
        net: true,
        congestion: false,
        chargers: false,
        outages: false,
        feeders: false,
    })
    feederLevel = $state<"LV" | "MS" | "HV">("LV")

    mapOverlay = $state<MapOverlay>("DEFAULT")
    congestionDirection = $state<CongestionDirection>("afname")
    overlayBlocked = $state<string | null>(null)

    private readonly callbacks!: MapStateCallbacks

    resolvedBasemap = $derived<ResolvedBasemap>(
        this.basemap === "kaart"
            ? themeState.current === "light"
                ? "light"
                : "dark"
            : this.basemap,
    )

    engineBuildingOf = $derived.by((): Map<string, string> => {
        const connToBuilding = new Map<string, string>()
        for (const building of this.geo?.buildingsArray ?? []) {
            for (const id of building.gridConnectionIdsArray) {
                connToBuilding.set(String(id), String(building.id))
            }
        }
        return connToBuilding
    })

    engineBuildingConns = $derived.by((): Map<string, string[]> => {
        const buildingToConns = new Map<string, string[]>()
        for (const building of this.geo?.buildingsArray ?? []) {
            buildingToConns.set(
                String(building.id),
                building.gridConnectionIdsArray.map(String),
            )
        }
        return buildingToConns
    })

    mapConns = $derived.by((): Map<string, GeoConnection> => {
        const byId = new Map<string, GeoConnection>()
        for (const connection of this.geo?.connectionsArray ?? []) {
            byId.set(String(connection.id), connection)
        }
        return byId
    })

    hasCustomGcs = $derived<boolean>(
        (this.geo?.connectionsArray ?? []).some(
            (connection) => connection.custom,
        ),
    )

    ringNodeIds = $derived<string[]>(
        (this.geo?.gridNodesArray ?? [])
            .filter((node) => node.type === MV_RING_TYPE)
            .map((node) => String(node.id)),
    )

    gridLoops = $derived.by(() => {
        const ofConnection = new Map<string, string>()
        for (const connection of this.assetData?.gridConnectionsArray ?? []) {
            if (connection.gridLoopId) {
                ofConnection.set(String(connection.id), connection.gridLoopId)
            }
        }
        const ofNode = new Map<string, string>()
        for (const node of this.assetData?.gridNodesArray ?? []) {
            if (node.gridLoopId) {
                ofNode.set(String(node.id), node.gridLoopId)
            }
        }
        return { ofConnection, ofNode }
    })

    assetConnections = $derived(assetConnectionsOf(this.geo))

    installedPV = $derived.by(() => {
        const ofBuilding = new Map<string, number>()
        for (const building of this.assetData?.buildingsArray ?? []) {
            ofBuilding.set(String(building.id), building.installedPVPower_kW)
        }
        const ofConnection = new Map<string, number>()
        for (const connection of this.assetData?.gridConnectionsArray ?? []) {
            ofConnection.set(
                String(connection.id),
                connection.installedPVPower_kW,
            )
        }
        return { ofBuilding, ofConnection }
    })

    overlayPaint = $derived.by(() => {
        const id = this.mapOverlay
        if (id === "DEFAULT") {
            const buildingTypes: Record<string, string> = {}
            for (const building of this.assetData?.buildingsArray ?? []) {
                if (building.buildingType) {
                    buildingTypes[String(building.id)] =
                        building.buildingType.name
                }
            }
            return {
                id,
                ranks: {},
                rankList: [],
                nodeRanks: {},
                buildingTypes,
            }
        }
        const ranks: Record<string, number> = {}
        const ranksInUse = new Set<number>()
        const nodeRanks: Record<string, number> = {}
        const assetRanks: Record<string, number> = {}

        if (id === "GRID_NEIGHBOURS") {
            const ringIds = [...this.ringNodeIds].sort((idA, idB) =>
                String(idA).localeCompare(String(idB), "en", { numeric: true }),
            )
            const rankByRing = new Map<string, number>(
                ringIds.map((ringId, index) => [ringId, index + 1]),
            )
            for (const rank of rankByRing.values()) {
                ranksInUse.add(rank)
            }
            const rankOfRing = (ring: string | null | undefined) =>
                ring ? rankByRing.get(ring) : undefined
            for (const building of this.assetData?.buildingsArray ?? []) {
                const rank = rankOfRing(building.gridLoopId)
                if (rank) {
                    ranks[String(building.id)] = rank
                }
            }
            for (const node of this.geo?.gridNodesArray ?? []) {
                const rank = rankOfRing(this.ringOfNode(node.id ?? null))
                if (rank) {
                    nodeRanks[String(node.id)] = rank
                }
            }
            for (const asset of this.assetConnections) {
                const rank = rankOfRing(this.ringOfConn(String(asset.id)))
                if (rank) {
                    assetRanks[String(asset.id)] = rank
                }
            }
            const ringByRank: Record<number, string> = {}
            for (const [ringId, rank] of rankByRing) {
                ringByRank[rank] = ringId
            }
            return {
                id,
                ranks,
                rankList: [...ranksInUse],
                nodeRanks,
                assetRanks,
                ringByRank,
            }
        }

        const buckets = bucketsFor(id)
        for (const bucket of buckets) {
            ranksInUse.add(bucket.rank)
        }

        const areaData = this.callbacks.getAreaData()

        if (id === "CONGESTION") {
            const loadByNode = new Map<string, number | null | undefined>()
            for (const node of areaData?.gridNodes ?? []) {
                loadByNode.set(
                    String(node.id),
                    loadOf(node, this.congestionDirection),
                )
            }
            for (const [nodeId, load] of loadByNode) {
                const bucket = bucketOf(load, buckets)
                if (bucket) {
                    nodeRanks[nodeId] = bucket.rank
                }
            }
            for (const building of areaData?.buildings ?? []) {
                const bucket = bucketOf(
                    loadOf(building, this.congestionDirection),
                    buckets,
                )
                if (bucket) {
                    ranks[String(building.id)] = bucket.rank
                }
            }
            for (const asset of this.assetConnections) {
                const bucket = bucketOf(
                    loadByNode.get(asset.parentId ?? ""),
                    buckets,
                )
                if (bucket) {
                    assetRanks[String(asset.id)] = bucket.rank
                }
            }
            return {
                id,
                ranks,
                rankList: [...ranksInUse],
                nodeRanks,
                assetRanks,
            }
        }

        if (id === "PV_PRODUCTION") {
            for (const building of this.geo?.buildingsArray ?? []) {
                const buildingId = String(building.id)
                const bucket = bucketOf(
                    this.installedPV.ofBuilding.get(buildingId),
                    buckets,
                )
                if (bucket) {
                    ranks[buildingId] = bucket.rank
                }
            }
            for (const asset of this.assetConnections) {
                const assetId = String(asset.id)
                const bucket = bucketOf(
                    this.installedPV.ofConnection.get(assetId),
                    buckets,
                )
                if (bucket) {
                    assetRanks[assetId] = bucket.rank
                }
            }
            return {
                id,
                ranks,
                rankList: [...ranksInUse],
                nodeRanks,
                assetRanks,
            }
        }

        if (isCategorical(id)) {
            const valueOf = (building: BuildingAssetData) =>
                id === "ENERGY_LABEL"
                    ? building.energyLabel?.name
                    : id === "PARKING_TYPE"
                      ? building.parkingSpaceType?.name
                      : building.buildYear
            for (const building of this.assetData?.buildingsArray ?? []) {
                const bucket = bucketOf(
                    ordinalOf(id, valueOf(building)),
                    buckets,
                )
                if (bucket) {
                    ranks[String(building.id)] = bucket.rank
                }
            }
            return { id, ranks, rankList: [...ranksInUse], nodeRanks }
        }

        const gcRows = this.callbacks.getGcRows()
        for (const building of areaData?.buildings ?? []) {
            const bucket = bucketOf(building.consumed_MWh, buckets)
            if (bucket) {
                ranks[String(building.id)] = bucket.rank
            }
        }
        for (const asset of this.assetConnections) {
            const assetId = String(asset.id)
            const bucket = bucketOf(gcRows.get(assetId)?.consumed_MWh, buckets)
            if (bucket) {
                assetRanks[assetId] = bucket.rank
            }
        }
        return { id, ranks, rankList: [...ranksInUse], nodeRanks, assetRanks }
    })

    constructor(callbacks: MapStateCallbacks) {
        this.callbacks = callbacks
    }

    /** Check whether a connection ID belongs to a user-drawn custom asset on the map. */
    isCustomAsset = (gcId: string | null | undefined): boolean => {
        return !!gcId && this.mapConns.get(gcId)?.custom === true
    }

    /** Look up the MV ring ID that a grid node belongs to. */
    ringOfNode = (nodeId: string | null): string | null => {
        return nodeId ? (this.gridLoops.ofNode.get(nodeId) ?? null) : null
    }

    /** Look up the MV ring ID that a grid connection hangs under. */
    ringOfConn = (gcId: string): string | null => {
        return this.gridLoops.ofConnection.get(gcId) ?? null
    }

    /** Resolve the connection IDs hit by a map click payload. */
    clickedConnIds = (click: MapClickPayload): string[] => {
        if (click.building) {
            const fromEngine = this.engineBuildingConns.get(
                String(click.building.pandid),
            )
            return fromEngine?.length
                ? fromEngine
                : (click.building.connIds ?? []).map(String)
        }
        if (click.gcId) {
            return [String(click.gcId)]
        }
        return []
    }

    /** Toggle visibility of a map layer by ID. */
    toggleLayer = (layerId: MapLayerId): void => {
        this.layerOn[layerId] = !this.layerOn[layerId]
    }

    /** Set the congestion direction filter. */
    setCongestionDirection = (direction: CongestionDirection): void => {
        this.congestionDirection = direction
    }

    /** Dismiss the blocked-overlay alert banner. */
    clearOverlayBlocked = (): void => {
        this.overlayBlocked = null
    }

    /** Check whether the grid-neighbors overlay is available and enabled in the current project. */
    canSelectGridNeighboursOverlay = (): boolean => {
        return this.callbacks
            .getOverlaySlots()
            .some((slot) => slot.def.id === "GRID_NEIGHBOURS" && slot.enabled)
    }

    /** Select a building overlay, falling back to DEFAULT with a notice when year results are required but missing. */
    selectOverlay = (id: MapOverlay): void => {
        if (id === this.mapOverlay) {
            return
        }
        const definition = overlayDef(id)
        if (!definition.served) {
            return
        }
        const overlaySlots = this.callbacks.getOverlaySlots()
        if (!overlaySlots.some((slot) => slot.def.id === id)) {
            return
        }
        if (definition.requiresResults && !this.callbacks.getResultsReady()) {
            this.overlayBlocked = t("map.overlay.needsYearRun")
            this.mapOverlay = "DEFAULT"
            return
        }
        this.overlayBlocked = null
        this.mapOverlay = id
    }

    /** Fall back to the DEFAULT overlay when the active overlay is no longer valid for the current dataset or results. */
    ensureValidOverlay = (): void => {
        const overlaySlots = this.callbacks.getOverlaySlots()
        const resultsReady = this.callbacks.getResultsReady()
        const stillValid = overlaySlots.some(
            (slot) =>
                slot.def.id === this.mapOverlay
                && slot.enabled
                && (!slot.def.requiresResults || resultsReady),
        )
        if (this.mapOverlay !== "DEFAULT" && !stillValid) {
            this.mapOverlay = "DEFAULT"
        }
    }

    /** Update the grid topology payload. */
    setGeo = (freshGeo: GeoResponse | null): void => {
        this.geo = freshGeo
    }

    /** Re-read installed asset data whenever `geo` changes. */
    syncAssetData = (datasetId: string): (() => void) | void => {
        if (!this.geo) {
            this.assetData = null
            return
        }
        let cancelled = false
        client
            .fetchAssetData(datasetId)
            .then((fresh) => {
                if (!cancelled) {
                    this.assetData = fresh
                }
            })
            .catch((error) => {
                if (!cancelled) {
                    console.error("[asset-data] read failed", error)
                }
            })
        return () => {
            cancelled = true
        }
    }

    /** Reset topology and fetch static GeoJSON layers for a newly selected dataset. */
    loadDatasetLayers = (datasetId: string, cancelled: () => boolean): void => {
        this.geo = null
        this.chargers = null
        this.congestie = null
        this.storingen = null
        this.feeders = null

        fetch(`data/${datasetId}.chargers.geojson`, { cache: "no-store" })
            .then((response) => (response.ok ? response.json() : null))
            .then((json) => {
                if (!cancelled() && json) {
                    this.chargers = json
                }
            })
            .catch(() => {})

        fetch(`data/${datasetId}.congestie.geojson`, { cache: "no-store" })
            .then((response) => (response.ok ? response.json() : null))
            .then((json) => {
                if (!cancelled() && json) {
                    this.congestie = json
                }
            })
            .catch(() => {})

        fetch(`data/${datasetId}.storingen.geojson`, { cache: "no-store" })
            .then((response) => (response.ok ? response.json() : null))
            .then((json) => {
                if (!cancelled() && json) {
                    this.storingen = json
                }
            })
            .catch(() => {})

        fetch(`data/${datasetId}.feeders.geojson`, { cache: "no-store" })
            .then((response) => (response.ok ? response.json() : null))
            .then((json) => {
                if (!cancelled() && json) {
                    this.feeders = json
                }
            })
            .catch(() => {})
    }
}