<script lang="ts">
    import { tick, untrack } from "svelte"
    import "./app.css"
    import { initTheme } from "./theme.svelte.js"
    import { initLang } from "./i18n/lang.svelte"
    import ControlPanel from "./components/input/ControlPanel.svelte"
    import ResultsPanel from "./components/output/ResultsPanel.svelte"
    import CalculateBar from "./components/calcbar/CalculateBar.svelte"
    import CompanyPanel from "./components/output/CompanyPanel.svelte"
    import MapView from "./components/map/MapView.svelte"
    import GcPicker from "./components/map/GcPicker.svelte"
    import MapLayersControl from "./components/map/MapLayersControl.svelte"
    import MapFilterButton from "./components/map/MapFilterButton.svelte"
    import MapDrawer from "./components/map/MapDrawer.svelte"
    import FilterPanel from "./components/input/FilterPanel.svelte"
    import EHubCard from "./components/input/EHubCard.svelte"
    import EHubSelectionBanner from "./components/input/EHubSelectionBanner.svelte"
    import EHubActiveBanner from "./components/input/EHubActiveBanner.svelte"
    import CapacitySharingModal from "./components/input/CapacitySharingModal.svelte"
    import CustomGcBanner from "./components/input/CustomGcBanner.svelte"
    import FloatingStack from "./components/common/FloatingStack.svelte"
    import Skeleton from "./components/common/Skeleton.svelte"
    import Onboarding from "./components/common/Onboarding.svelte"
    import AppHeader from "./components/header/AppHeader.svelte"
    import { resolveChartSelection, withEnergyHubCharts } from "./results"
    import { sunClock, setTimeStep } from "./map/sunClock.svelte.js"
    import { fmtMWh, fmt1 } from "./format.js"
    import {
        createValuesRequest,
        type AssetDataResponse,
        type CapacitySharingPostResponse,
        type CatalogResponse,
        type CustomGcResponse,
        type Dataset,
        type GeoConnection,
        type GeoGridNode,
        type GeoResponse,
        type GridConnectionSummary,
        type GridNodeSummary,
        type ResultsData,
        type ValuesAppliedResponse,
    } from "lux-shared"
    import { client } from "./client.js"
    import { themeState } from "./theme.svelte.js"
    import { setFavicon } from "./favicon.js"
    import { setProjectLabelTable, t, tf, type LabelKey } from "./i18n/labels"
    import { langState } from "./i18n/lang.svelte"
    import {
        type MapOverlay,
        bucketsFor,
        bucketOf,
        overlayDef,
        loadedOverlays,
        resolveBuildingOverlays,
        ordinalOf,
        isCategorical,
        ENERGY_LABEL_ORDER,
        parkingOrdinalOfBuilding,
    } from "./overlays"
    import type { MapLayerId } from "./mapLayers"
    import { setLuxContext, type LuxScope } from "./luxContext"
    import {
        resolveOption,
        type LuxRenderOptions,
        type OptionContext,
    } from "./render-options"
    import { buildingTypeOf } from "./map/buildingTypes"
    import { assetConnectionsOf } from "./map/assetTypes"
    import {
        registerMapClickHandler,
        dispatchMapClick,
        uiModeState,
        setUiMode,
    } from "./uimode.svelte"
    import {
        type FilterId,
        activeKey,
        activeLabelKey,
        applyFilters,
        buildFacts,
        filterDef,
        canJoinEnergyHub,
        filterMenu,
        GC_TYPE_HOUSE,
        GC_TYPE_UTILITY,
        presenceOf,
    } from "./filters"
    import { isCompanyGc } from "./company"
    import {
        applyControls,
        contractRequest,
        ehubState,
        pickCapacitySharingGc,
        resetCapacitySharingSettings,
        validateContract,
    } from "./ehub.svelte"
    import {
        customGcState,
        startAdd as startAddCustomGc,
        startRemove as startRemoveCustomGc,
        stopDrawing,
        addVertex,
        finishPolygon,
        canFinishPolygon,
        previewRing,
        applyServerState,
        isSingleClick,
    } from "./customGc.svelte"

    let {
        logos = [],
        labels = undefined,
        chartSelection = undefined,
        buildingOverlays = undefined,
        mapLayers = undefined,
        inputTabs = undefined,
    }: LuxRenderOptions = $props()

    initTheme()
    initLang()
    // Read once: the table is project data, fixed for the life of the app, and the first render
    // already needs it.
    setProjectLabelTable(untrack(() => labels))
    setFavicon()

    // Dataset picker: icon-only (factory/home/region), no visible label and no tooltip. The name lives in a
    // screen-reader-only span; selection reads via fill/weight/aria-selected, never colour alone.
    const DATASET_ICONS: Record<string, string> = {
        Demo_Bedrijventerrein: "factory",
        Demo_Woonwijk: "home",
        Demo_Regio: "region",
    }
    let datasetList = $state<readonly Dataset[]>([])
    const datasets = $derived(
        datasetList.map((entry) => ({
            value: entry.id,
            label: entry.label,
            icon: DATASET_ICONS[entry.id],
            hideLabel: !!DATASET_ICONS[entry.id],
        })),
    )
    const dims = [
        { value: "2d", label: "2D" },
        { value: "3dplus", label: "3D" },
    ]
    // 'kaart' resolves to the theme's dark/light basemap (see resolvedBasemap); the aerial photo is a fixed
    // choice alongside it. PDOK grey ('grijs') is a valid, fully working basemap (tile source in MapView,
    // attribution in the label table) that simply has no button in the picker — reachable only by setting
    // the `lux-basemap` localStorage key directly. BASEMAP_VALUES is what the app accepts; `basemaps` below
    // is only what the picker shows, which is why the two lists differ on purpose.
    const BASEMAP_VALUES = ["kaart", "grijs", "luchtfoto"]
    const basemaps = $derived([
        { value: "kaart", label: t("app.basemap.map") },
        { value: "luchtfoto", label: t("app.basemap.aerial") },
    ])
    // Shareable URL: dataset + scenario live in the hash (#ds=..&sc=..). Read once at load (wins over
    // localStorage); the scenario is applied once after the first load.
    //
    // SLIDER VALUES ARE DELIBERATELY NOT IN HERE. What a slider reads depends on which connections it is
    // asked about, and since #155 that is either the whole area or one energy hub's members — so a link
    // captured inside a hub would replay its percentages across the whole dataset on reload. A scenario has
    // no such ambiguity: it is a named preset the engine resolves against its own catalogue.
    function parseHash() {
        try {
            const params = new URLSearchParams(location.hash.replace(/^#/, ""))
            return { dataset: params.get("ds"), scenario: params.get("sc") }
        } catch {
            return {}
        }
    }
    const hash0 = parseHash()
    // Remember the last chosen dataset across reloads (like the theme); the URL wins over localStorage.
    function initialDataset(list: readonly Dataset[]): string {
        if (hash0.dataset && list.some((entry) => entry.id === hash0.dataset)) {
            return hash0.dataset
        }
        try {
            const saved = localStorage.getItem("lux-dataset")
            if (saved !== null && list.some((entry) => entry.id === saved)) {
                return saved
            }
        } catch {
            /* ignore */
        }
        return list[0]?.id ?? ""
    }
    let dataset = $state("")
    client
        .fetchDatasets()
        .then((list) => {
            datasetList = list.datasetsArray
            dataset = initialDataset(list.datasetsArray)
            if (!dataset) {
                error = "geen datasets"
                loading = false
            }
        })
        .catch((err) => {
            error = errText(err)
            loading = false
        })
    let viewDim = $state<"2d" | "3dplus">("2d") // '3d' still exists in MapView but has no button — see `dims`
    /** What the picker holds: 'kaart' follows the theme, the other three are fixed. `grijs` is only
     *  reachable through the `lux-basemap` localStorage key. */
    type BasemapChoice = "kaart" | "grijs" | "luchtfoto"
    /** What the map accepts — 'kaart' resolved to the theme's own dark/light. */
    type ResolvedBasemap = "dark" | "light" | "grijs" | "luchtfoto"
    // Basemap: remembered across reloads, otherwise the theme default (dark/light).
    function initBasemap(): BasemapChoice {
        try {
            const saved = localStorage.getItem("lux-basemap")
            if (saved !== null && BASEMAP_VALUES.includes(saved)) {
                return saved as BasemapChoice
            }
        } catch {
            /* ignore */
        }
        return "kaart"
    }
    let basemap: BasemapChoice = $state(initBasemap())
    // What the map actually gets: 'kaart' resolves to dark/light by theme; PDOK grey and the aerial photo
    // are fixed choices (grey reachable only via the `lux-basemap` localStorage key — see BASEMAP_VALUES).
    const resolvedBasemap = $derived<ResolvedBasemap>(
        basemap === "kaart"
            ? themeState.current === "light"
                ? "light"
                : "dark"
            : basemap,
    )
    // The shared scenario from the URL, applied once after the first load.
    let pendingHashApply = hash0.scenario ? { scenario: hash0.scenario } : null
    let data = $state<ResultsData | null>(null) // the area's results payload (KPIs + series + per-GC/per-node summaries)
    // The results column's payload: reuses `data` at area scope and fetches from GET /results-data for narrower scopes.
    let results = $state<ResultsData | null>(null)
    let geo = $state<GeoResponse | null>(null) // grid topology for the map
    // What is installed on each building and connection (GET /asset-data) — see the $effect near
    // `assetConnections` below, which reads it again whenever the map data is read again.
    let assetData = $state<AssetDataResponse | null>(null)
    // (`buildings` used to live here: the static BAG footprints from `data/<ds>.buildings.geojson`. WP1
    // retired that layer — the map draws its buildings from `/geo.buildings[]`, and the build year for
    // CUSTOM comes from `/results.gridConnections[].buildYear`. The file is deleted, not just unhooked.)
    let chargers = $state<any>(null) // publieke laadpalen (Open Charge Map), statische laag
    let congestie = $state<any>(null) // grid congestion (national capacity map), feeder-area choropleth
    let congMode = $state<"afname" | "opwek">("afname") // offtake | feed-in
    let storingen = $state<any>(null) // grid outages (Liander iStoringen, PC4, rolling 12mo)
    let feeders = $state<any>(null) // feeder areas LV/MV/HV (derived bottom-up from building→transformer links)
    // Which map layers are switched on, by id. One record rather than a flag each, so the strip can toggle a
    // layer it only knows by id.
    let layerOn = $state<Record<MapLayerId, boolean>>({
        net: true,
        congestion: false,
        chargers: false,
        outages: false,
        feeders: false,
    })
    let feederLevel = $state<"LV" | "MS" | "HV">("LV") // which level to show
    let catalog = $state<CatalogResponse | null>(null) // slider catalog
    // Which dataset `catalog` was fetched for — `dataset` itself can already have moved on by the time a
    // switch's fetch resolves. Lets the template hold back a project's inputTabs override until the catalog
    // it reads sliders from actually matches (issue #258: applying it against the previous dataset's catalog
    // mid-switch logged false "not found" errors for ids that only exist on the new one).
    let catalogDataset = $state<string | null>(null)
    let sliderValues = $state<Record<string, number>>({}) // id -> current value (drives the controls)
    // The scenario the session is on: seeded from every catalog read and updated from the standings the
    // engine reports (null = Custom). Kept beside the catalog rather than written back into it: the DTO is
    // read-only.
    let scenarioUUID = $state<string | null>(null)
    // Model-derived slider bounds (`POST /values?recompute=false` ranges), by slider id. Cleared whenever a
    // fresh catalog arrives, since that carries the bounds the engine starts from.
    let sliderRanges = $state<Record<string, [number, number]>>({})
    let loading = $state(true)
    let busy = $state(false) // a recompute is in flight
    let loadingScenario = $state(false) // `busy` is replacing the model with a scenario, not running it
    let error = $state<string | null>(null)

    const MODEL_SCOPE: LuxScope = { kind: "model" }
    /**
     * The selection as the context publishes it, read from the request the column makes rather than from
     * the results, so it is right straight away.
     *
     * A request that cannot name what it reads answers with the model, because the model is the read the
     * column falls back to for it as well — see [fetchScopedResultsData].
     */
    function scopeOnScreen(): LuxScope {
        const request = resultsRequest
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
    }
    // What the app is showing, see lib/luxContext.ts. A function, so a reader sees the state of the moment
    // it reads.
    setLuxContext(() => ({
        dataset,
        scope: scopeOnScreen(),
        sliderValues,
        results,
    }))

    // The project's options, resolved against what is on screen — see `Provider` in render-options.ts.
    // Only the dataset and the scope, so dragging a slider does not rebuild a menu.
    const optionContext = $derived<OptionContext>({
        dataset,
        scope: scopeOnScreen(),
    })
    const resolvedChartSelection = $derived(
        resolveChartSelection(resolveOption(chartSelection, optionContext)),
    )
    // While an energy hub is open, the results column also offers the hub's own charts.
    const resultsChartSelection = $derived(
        ehubState.phase === "ACTIVE"
            ? withEnergyHubCharts(resolvedChartSelection)
            : resolvedChartSelection,
    )
    /** The layers the Kaartlagen strip offers, in the project's order. */
    const activeMapLayers = $derived(resolveOption(mapLayers, optionContext))

    // Splash screen: shown on every start.
    let showIntro = $state(true)
    function closeIntro() {
        showIntro = false
    }

    // Map selection: click on a connection -> table highlight (cross-link) + the per-scope detail panel
    // (GET /scope). scopeSel = {type:'gc'|'node', id} drives the detail panel; selectedGcId
    // is the older highlight/per-GC-cost chain, kept alongside it.
    let selectedGcId = $state<any>(null)
    /** The detail scope the results column reads: a connection, a transformer, or a coop. */
    type ScopeSel = {
        type: string
        id?: string | null
        ids?: string[]
        coopId?: string | null
        kind?: "selection" | "contract" | "hub"
    }
    let scopeSel = $state<ScopeSel | null>(null)
    const selectedGc = $derived(
        selectedGcId && data?.gridConnections
            ? data.gridConnections.find((conn) => conn.id === selectedGcId)
            : null,
    )
    /** Anything thrown in a catch clause is `unknown`; the messages the app shows are Error messages. */
    const errText = (err: unknown) =>
        err instanceof Error ? err.message : String(err)

    function onMapSelect(id: string) {
        selectedGcId = id
        // The results column follows a connection the last year run covered. One that came onto the map after
        // that run has no results yet: the column lets go of the previous selection and shows the "no results
        // yet" note instead (see `gcAwaitingResults`).
        scopeSel = data?.gridConnections.some((conn) => conn.id === id)
            ? { type: "gc", id }
            : null
    }
    function onMapSelectNode(id: string) {
        // The connection that was selected before is no longer the selection, so it loses its highlight.
        selectedGcId = null
        scopeSel = { type: "node", id }
    }

    // Company screen: for a company connection (GCUtility) the right panel offers a second view — the
    // per-company screen with its own controls. Additive: the existing scope chain is unchanged, this
    // only adds a choice, and only where the engine reports a company.
    let rightView = $state<"scope" | "company">("scope")
    const selectedGcType = $derived(
        scopeSel?.type === "gc"
            ? ((data?.gridConnections ?? []).find(
                  (conn) => conn.id === scopeSel?.id,
              )?.type ?? null)
            : null,
    )
    const companyAvailable = $derived(isCompanyGc(selectedGcType))
    // The company portal is a full screen over the map: while it's open the map's own controls have
    // nothing to operate on underneath it.
    const portalOpen = $derived(
        !!(scopeSel && companyAvailable && rightView === "company"),
    )
    // A different selection falls back to the scope view — the company screen belongs to one connection.
    $effect(() => {
        void scopeSel
        if (!companyAvailable && rightView === "company") {
            rightView = "scope"
        }
    })

    // The portal's changes reach the model at once, and several sliders on the main screen read over company
    // connections — so the rail and the map are read again when the portal closes, whatever closed it.
    let portalWasOpen = false
    $effect(() => {
        const open = portalOpen
        if (portalWasOpen && !open) {
            untrack(refreshAfterPortal)
        }
        portalWasOpen = open
    })

    async function refreshAfterPortal() {
        const datasetId = dataset
        const [freshGeo, freshCatalog] = await Promise.all([
            client.fetchGeo(datasetId).catch(() => null),
            client.fetchCatalog(datasetId, coopId).catch(() => null),
        ])
        if (datasetId !== dataset) {
            return
        }
        if (freshGeo) {
            geo = freshGeo
        }
        if (freshCatalog) {
            catalog = freshCatalog
            catalogDataset = datasetId
            scenarioUUID = freshCatalog.scenarioUUID ?? null
            sliderRanges = {}
            sliderValues = {
                ...initSliderValues(freshCatalog),
                ...stagedValues,
            }
        }
    }

    // Every map click goes through dispatchMapClick, a per-mode handler registry. DEFAULT is the base
    // mode; FILTER/EHUB(SELECTION)/CAPACITY_SHARING register their own handler once their screen is open.
    const gcIds = $derived(
        new Set<string>(
            (data?.gridConnections ?? []).map((conn) => String(conn.id)),
        ),
    )
    /** index 0 = the building total, k = connIds[k-1]. */
    type BuildingSel = {
        pandid: string
        connIds: string[]
        knownIds: string[]
        index: number
    }
    let buildingSel = $state<BuildingSel | null>(null)
    const showPicker = $derived(
        !!buildingSel && buildingSel.knownIds.length > 1,
    )
    /** The buttons of a building pop-up: one per connection that can be selected, by its name. */
    function connectionEntries(connIds: readonly string[]) {
        const entries = connIds
            .map((id, position) => ({
                id,
                index: position + 1,
                name: String(gcRows.get(id)?.name || id),
            }))
            .filter((entry) => gcIds.has(entry.id))
        // Two connections with the same name are told apart by their id.
        const nameCount = new Map<string, number>()
        for (const entry of entries) {
            nameCount.set(entry.name, (nameCount.get(entry.name) ?? 0) + 1)
        }
        return entries
            .map((entry) =>
                (nameCount.get(entry.name) ?? 0) > 1
                    ? { ...entry, name: `${entry.name} (${entry.id})` }
                    : entry,
            )
            .sort((entryA, entryB) =>
                entryA.name.localeCompare(entryB.name, "nl", { numeric: true }),
            )
    }
    const pickerEntries = $derived(
        connectionEntries(buildingSel?.connIds ?? []),
    )
    /** What a connection is called in a list: a house or a company by its name, any other kind by its id. */
    function connectionLabel(id: string): string {
        const row = gcRows.get(id)
        const named =
            row?.type === GC_TYPE_HOUSE || row?.type === GC_TYPE_UTILITY
        return (named && row?.name) || id
    }

    function applyBuildingIndex(index: number) {
        if (!buildingSel) {
            return
        }
        const next = { ...buildingSel, index }
        buildingSel = next
        if (index === 0) {
            // Building total: the engine builds a temporary co-op over it (GET/POST /coop) — real collective peaks.
            selectedGcId = null
            scopeSel =
                next.knownIds.length > 1
                    ? { type: "coop", id: next.pandid, ids: next.knownIds }
                    : null
            return
        }
        const id = next.connIds[index - 1]
        selectedGcId = id ?? null
        scopeSel = id && gcIds.has(id) ? { type: "gc", id } : null
    }

    function selectBuilding({
        pandid,
        connIds,
    }: {
        pandid: string
        connIds: string[]
    }) {
        const knownIds = connIds.filter((id) => gcIds.has(id))
        if (knownIds.length > 1) {
            buildingSel = { pandid, connIds, knownIds, index: 0 }
            applyBuildingIndex(0)
            return
        }
        const only = knownIds[0] ?? null
        buildingSel = {
            pandid,
            connIds,
            knownIds,
            index: only ? connIds.indexOf(only) + 1 : 0,
        }
        if (only) {
            onMapSelect(only)
        } else {
            selectedGcId = null
            scopeSel = null
        }
    }

    function clearMapSelection() {
        buildingSel = null
        selectedGcId = null
        // During a hub session the results scope stays put until finalize moves it.
        if (ehubState.phase === "IDLE") {
            scopeSel = null
        }
    }

    // DEFAULT mode: grid node wins over building (same order as f_selectGISRegion), then building, then a bare
    // connection. The building branch reads its connections through `clickedConnIds` — so from the ENGINE
    // (G3-U5), like the FILTER mode below, and not from the static BAG footprint. That difference is not
    // cosmetic: a building with a SURVEY COMPANY (`p_owner.p_detailedCompany`) no longer has an
    // `addressuid.…` connection in the model. The loader's Zorm branch takes that address from
    // `c_companyBuilding_data` (ZormCompanyBuilder f_getSurveyGCBuildingData) so GenericCompanyBuilder never
    // makes a GC for it, and gives the survey GC the survey's SEQUENCE NUMBER as its id
    // (`p_gridConnectionID = gridConnection.getSequence()`, so "1122"). Every static id of such a building
    // therefore points at a connection the engine doesn't know, `knownIds` stayed empty and the click did
    // nothing. Measured on the business park (225 GCs, 13 detailed): 9 of the 162 buildings were unclickable
    // and 3 mixed buildings were missing their survey company in the address picker.
    //
    // SINCE WP1 THERE IS NO STATIC LIST LEFT to diverge from — the map draws from `/geo` and carries the
    // engine ids on the feature too. The fault above can no longer come back along that route. What stands
    // here remains the reason `clickedConnIds` exists, not a still-live bug.
    registerMapClickHandler("DEFAULT", (click) => {
        if (click.nodeId) {
            buildingSel = null
            onMapSelectNode(click.nodeId)
            return
        }
        if (click.building) {
            selectBuilding({
                ...click.building,
                connIds: clickedConnIds(click),
            })
            return
        }
        if (click.gcId) {
            buildingSel = null
            onMapSelect(click.gcId)
            return
        }
        clearMapSelection()
    })
    const onMapBuilding = (building: any) =>
        dispatchMapClick({
            lngLat: building.lngLat,
            building: { pandid: building.pandid, connIds: building.connIds },
        })
    const onMapNode = (id: string) =>
        dispatchMapClick({ lngLat: { lng: 0, lat: 0 }, nodeId: id })
    const onMapConn = (id: string) =>
        dispatchMapClick({ lngLat: { lng: 0, lat: 0 }, gcId: id })
    // An empty click's behaviour depends on the active mode: DEFAULT clears the selection; FILTER and
    // EHUBSELECTION ignore it via their own `if (!ids.length) return`; EHUB registers no handler at all.
    const onMapBackground = (lngLat?: { lng: number; lat: number } | null) =>
        dispatchMapClick({ lngLat: lngLat ?? { lng: 0, lat: 0 } })

    // The drawer at the bottom of the map holds the layers and the legend. It starts folded in; its two
    // tabs fold one of them out and in.
    let mapDrawerOpen = $state<"layers" | "legend" | null>(null)

    // Map overlays (colour-coded layers)
    let mapOverlay = $state<string>("DEFAULT")
    // Which overlays this project offers, and so which get a button in the picker.
    const activeOverlayTypes = $derived(
        resolveBuildingOverlays(resolveOption(buildingOverlays, optionContext)),
    )
    /** offtake / feed-in / both — the same union MapLayersControl declares. */
    type CongestionDirection = "afname" | "teruglevering" | "beide"
    let congestionDirection = $state<CongestionDirection>("afname")
    let overlayBlocked = $state<string | null>(null) // the exact refusal message, after a blocked overlay pick
    const resultsReady = $derived(
        !!data && data.gridConnections.length > 0,
    )

    // The buttons the picker shows, in project order — one source for both the strip and the guard below.
    const overlaySlots = $derived(loadedOverlays(activeOverlayTypes))
    // Radio semantics (no deselect on re-click); refuses anything the project doesn't serve.
    function selectOverlay(id: MapOverlay) {
        if (id === mapOverlay) {
            return
        }
        const def = overlayDef(id)
        if (!def.served) {
            return
        }
        // Guards against picking an overlay this project doesn't serve even via a call that bypasses the
        // strip (shared state, a future shortcut) — there is no button for it either way.
        if (!overlaySlots.some((slot) => slot.def.id === id)) {
            return
        }
        if (def.requiresResults && !resultsReady) {
            overlayBlocked = t("map.overlay.needsYearRun")
            mapOverlay = "DEFAULT"
            return
        }
        overlayBlocked = null
        mapOverlay = id
    }
    // A dataset switch — or a catalog that arrives after the first paint with a different overlay list —
    // can make the active overlay invalid. Same fallback, no message.
    $effect(() => {
        const stillValid = overlaySlots.some(
            (slot) =>
                slot.def.id === mapOverlay
                && slot.enabled
                && (!slot.def.requiresResults || resultsReady),
        )
        if (mapOverlay !== "DEFAULT" && !stillValid) {
            mapOverlay = "DEFAULT"
        }
    })

    // Building-to-connection links come from the engine (`/geo.buildings[].gridConnectionIds`); two lookup
    // shapes of the same data, both fed only by `/geo`.
    const engineBuildingOf = $derived.by(() => {
        const connToBuilding = new Map<string, string>()
        for (const building of geo?.buildingsArray ?? []) {
            for (const id of building.gridConnectionIdsArray) {
                connToBuilding.set(String(id), String(building.id))
            }
        }
        return connToBuilding
    })
    const engineBuildingConns = $derived.by(() => {
        const buildingToConns = new Map<string, string[]>()
        for (const building of geo?.buildingsArray ?? []) {
            buildingToConns.set(
                String(building.id),
                building.gridConnectionIdsArray.map(String),
            )
        }
        return buildingToConns
    })
    // ── BUILDING -> ITS CONNECTIONS, FOR THE MAP LAYERS: THE ENGINE AND NOTHING ELSE ────────────────────
    // WP1 removed the second source. Until then the map drew the static BAG footprints from
    // `data/<ds>.buildings.geojson` and this link walked THAT list, with the geojson field `conn_ids` as a
    // fallback; now `/geo.buildings[]` delivers the footprints itself, and `engineBuildingConns` is no longer
    // a preferred source alongside another — it is the only one. This derivation is therefore a rename.
    //
    // WHAT THE FALLBACK DID, AND WHY IT CAN GO (measured 2026-08-28 against the running engine). The
    // `conn_ids` in the geojson are Vallum ids of the form `addressuid.05050100000…`; on the business park
    // 11 of the 219 point at a connection the engine doesn't know under that name (the engine gives those
    // buildings a NUMERIC id — `1122`, `1131`, …, the survey's sequence number). Exactly those 11 are the
    // ids that fail to resolve against `/results.gridConnections`; the 220 the engine supplies itself all
    // 220 resolve. So the fallback could only ever contribute INCORRECT ids.
    //
    // NAME DIFFERENCES ARE NOT GAPS. On the business park the geojson calls one building 0505100000039311
    // where the engine says 0505100000039313; in the residential area 9 buildings carry their survey label in
    // the engine (`school`, `1`…`8`) where the geojson resolved the BAG building id. Checked against the
    // centroids: these are the same buildings (0.5–2.1 m apart, equal outline). Now that the map draws from
    // `/geo` as well, the engine's name is the only name and there is nothing left to line up side by side.
    //
    // Connections WITHOUT a footprint (among them all standalone PV) are no longer drawn at all: the grey
    // fallback dot and its `connRanks` table were removed in #157, so a connection the engine doesn't place
    // in a building has no mark on the map.
    const pandConns = $derived(engineBuildingConns)
    const gcRows = $derived.by(() => {
        const rows = new Map<string, GridConnectionSummary>()
        for (const conn of data?.gridConnections ?? []) {
            rows.set(conn.id ?? "", conn)
        }
        return rows
    })
    /** A connection the last year run did not cover has a row without year numbers. */
    const hasNoYearNumbers = (row: GridConnectionSummary) =>
        row.import_MWh == null
        && row.export_MWh == null
        && row.consumed_MWh == null
        && row.produced_MWh == null
    // The connections the model holds right now. The map is read again after every change, so it knows a
    // connection before the year has been run for it; the results rows above only follow after a run.
    const mapConns = $derived.by(() => {
        const byId = new Map<string, GeoConnection>()
        for (const conn of geo?.connectionsArray ?? []) {
            byId.set(String(conn.id), conn)
        }
        return byId
    })
    const isCustomAsset = (gcId: string | null | undefined) =>
        !!gcId && mapConns.get(gcId)?.custom === true
    const hasCustomGcs = $derived(
        (geo?.connectionsArray ?? []).some((conn) => conn.custom),
    )
    const nodeById = $derived.by(() => {
        const byId = new Map<string, GeoGridNode>()
        for (const node of geo?.gridNodesArray ?? []) {
            byId.set(String(node.id), node)
        }
        return byId
    })
    const connParent = $derived.by(() => {
        const parentOf = new Map<string, string | null>()
        for (const conn of geo?.connectionsArray ?? []) {
            parentOf.set(String(conn.id), conn.parentId ?? null)
        }
        return parentOf
    })
    // A grid loop ('netlus') IS an MS ring — a SUBMV node, and nothing else. The GRID_NEIGHBOURS overlay
    // and the loop filter now agree on that. The filter used to walk up to the first
    // SUBMV/MVMV/HVMV node and, failing that, keep the last node it passed, so an ordinary transformer
    // could stand in for a ring and a model without a single ring still produced 'loops' the overlay
    // never painted. Returning nothing when there is no ring keeps a building or transformer that hangs
    // under none out of the filter, and out of the legend.
    const MV_RING_TYPE = "SUBMV"
    /** Every MS ring the model carries, in the grid-node structure's own order. */
    const ringNodeIds = $derived(
        (geo?.gridNodesArray ?? [])
            .filter((node) => node.type === MV_RING_TYPE)
            .map((node) => String(node.id)),
    )
    /** A grid node's MV ring: the node itself if it's SUBMV, otherwise its first SUBMV ancestor. */
    function ringOfNode(nodeId: string | null) {
        let id: string | null = nodeId ?? null
        const seen = new Set<string>()
        while (id && !seen.has(id)) {
            seen.add(id)
            const node = nodeById.get(id)
            if (!node) {
                return null
            }
            if (node.type === MV_RING_TYPE) {
                return id
            }
            id = node.parentId ?? null
        }
        return null
    }
    /** A connection's MV ring: that of the transformer it hangs from, null when it hangs under none. */
    function ringOfConn(gcId: string) {
        return ringOfNode(connParent.get(gcId) ?? null)
    }
    // A transformer's load ratio, per direction (offtake / feed-in / both).
    function nodeRatioOf(node: GridNodeSummary, dir: string) {
        const cap = node?.capacity_kW ?? 0
        if (!(cap > 0)) {
            return null
        }
        const offtake = Math.max(node.peakLoad_kW ?? 0, 0)
        const feedIn = Math.max(-(node.peakFeedin_kW ?? 0), 0)
        const ratio =
            dir === "afname"
                ? offtake
                : dir === "teruglevering"
                  ? feedIn
                  : Math.max(offtake, feedIn)
        return ratio / cap
    }

    /** The loose assets on the map: charging areas, solar farms, wind farms and batteries. */
    const assetConnections = $derived(assetConnectionsOf(geo))

    // What is installed changes with the same edits that change the map: a slider, a scenario, a placed
    // asset. So it is read again every time the map data is.
    $effect(() => {
        if (!geo) {
            assetData = null
            return
        }
        let cancelled = false
        client
            .fetchAssetData(untrack(() => dataset))
            .then((fresh) => {
                if (!cancelled) {
                    assetData = fresh
                }
            })
            .catch((err) => {
                if (!cancelled) {
                    console.error("[asset-data] read failed", err)
                }
            })
        return () => {
            cancelled = true
        }
    })
    /** Installed PV in kW, per building and per connection. */
    const installedPV = $derived.by(() => {
        const ofBuilding = new Map<string, number>()
        for (const building of assetData?.buildingsArray ?? []) {
            ofBuilding.set(String(building.id), building.installedPVPower_kW)
        }
        const ofConnection = new Map<string, number>()
        for (const connection of assetData?.gridConnectionsArray ?? []) {
            ofConnection.set(
                String(connection.id),
                connection.installedPVPower_kW,
            )
        }
        return { ofBuilding, ofConnection }
    })

    // What the map should paint: rank per building (+ per transformer node, + per loose asset under the
    // layers that apply to assets) and which ranks exist.
    // Thresholds come from lib/overlays.ts; colours are decided separately by the
    // style-guide table lib/map/overlayPalette.ts (read by both the map and the legend) — this block only
    // produces the list of ranks in use.
    const overlayPaint = $derived.by(() => {
        const id = mapOverlay
        // DEFAULT carries no value, so no ranks: it colours each building by the type of its connections.
        if (id === "DEFAULT") {
            const buildingTypes: Record<string, string> = {}
            for (const [pandid, ids] of pandConns) {
                const type = buildingTypeOf(
                    ids.map((gcId: string) => gcRows.get(gcId)),
                )
                if (type) {
                    buildingTypes[pandid] = type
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
        // ranks = per BAG building, nodeRanks = per transformer node, assetRanks = per loose asset. (Another
        // table, connRanks, used to colour a connection without a building as a dot — removed in #157.)
        const ranks: Record<string, number> = {},
            ranksInUse = new Set<number>(),
            nodeRanks: Record<string, number> = {},
            assetRanks: Record<string, number> = {}

        if (id === "GRID_NEIGHBOURS") {
            // One class per MS ring (SUBMV node); ranks are keyed to the ring's node id (sorted), not to
            // iteration order, so a ring keeps its rank as buildings come and go. Empty rings still get a
            // rank, since their node and transformers still colour on the map.
            const ringIds = [...ringNodeIds].sort((idA, idB) =>
                String(idA).localeCompare(String(idB), "en", { numeric: true }),
            )
            const rankByRing = new Map<string, number>(
                ringIds.map((rid, index) => [rid, index + 1]),
            )
            for (const rank of rankByRing.values()) {
                ranksInUse.add(rank)
            }
            // No ring found => no rank; the map paints it as unknown and the legend counts it there — a
            // transformer that isn't part of a ring isn't a class.
            for (const [pandid, ids] of pandConns) {
                const ring = ids
                    .map((gcId: string) => ringOfConn(gcId))
                    .find(Boolean)
                if (ring) {
                    ranks[pandid] = rankByRing.get(ring)!
                }
            }
            // A ring and every transformer under it share the ring's colour, so the whole chain is visible.
            for (const node of geo?.gridNodesArray ?? []) {
                const ring = ringOfNode(node.id ?? null)
                if (ring) {
                    nodeRanks[String(node.id)] = rankByRing.get(ring)!
                }
            }
            // A loose asset takes the colour of the ring its transformer is on.
            for (const asset of assetConnections) {
                const ring = ringOfNode(asset.parentId ?? null)
                if (ring) {
                    assetRanks[String(asset.id)] = rankByRing.get(ring)!
                }
            }
            // Which SUBMV node corresponds to each rank — the legend makes one row per ring from this, rather
            // than reverse-engineering the rings from nodeRanks (which also holds the ring's transformers).
            const ringByRank: Record<number, string> = {}
            for (const [rid, rank] of rankByRing) {
                ringByRank[rank] = rid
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

        const buckets = bucketsFor(id as MapOverlay)
        for (const bucket of buckets) {
            ranksInUse.add(bucket.rank)
        }

        if (id === "CONGESTION") {
            const ratioByNode = new Map<string, number | null>()
            for (const node of data?.gridNodes ?? []) {
                ratioByNode.set(
                    String(node.id),
                    nodeRatioOf(node, congestionDirection),
                )
            }
            for (const [nodeId, ratio] of ratioByNode) {
                const bucket = bucketOf(ratio, buckets)
                if (bucket) {
                    nodeRanks[nodeId] = bucket.rank
                }
            }
            for (const [pandid, ids] of pandConns) {
                let worst: number | null = null
                for (const gcId of ids) {
                    const ratio =
                        ratioByNode.get(connParent.get(gcId) ?? "") ?? null
                    if (ratio != null && (worst == null || ratio > worst)) {
                        worst = ratio
                    }
                }
                const bucket = bucketOf(worst, buckets)
                if (bucket) {
                    ranks[pandid] = bucket.rank
                }
            }
            // A loose asset takes the class of the transformer it hangs from.
            for (const asset of assetConnections) {
                const ratio = ratioByNode.get(asset.parentId ?? "") ?? null
                const bucket = bucketOf(ratio, buckets)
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

        // PV_PRODUCTION shows how much PV is installed. The engine adds that up per building and serves it
        // next to the map, so the layer follows the model as it is now and needs no year run.
        if (id === "PV_PRODUCTION") {
            for (const building of geo?.buildingsArray ?? []) {
                const buildingId = String(building.id)
                const bucket = bucketOf(
                    installedPV.ofBuilding.get(buildingId),
                    buckets,
                )
                if (bucket) {
                    ranks[buildingId] = bucket.rank
                }
            }
            for (const asset of assetConnections) {
                const assetId = String(asset.id)
                const bucket = bucketOf(
                    installedPV.ofConnection.get(assetId),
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

        // PARKING_TYPE colours both buildings and parking areas on the same scale (#129). MapView reads the
        // areas directly from /geo.parkingSpaces; a building gets its class here from the `eigenOprit` field
        // of the homes inside it (loaded from the project's Buildings sheet, column `private_parking`). The
        // rule itself (one home without a driveway makes the whole building public parking) lives in
        // lib/overlays.ts, not here — it is NOT the same "worst class wins" reduction the other categorical
        // layers use below, and that difference belongs in one place.
        if (id === "PARKING_TYPE") {
            for (const [pandid, ids] of pandConns) {
                const ordinal = parkingOrdinalOfBuilding(
                    ids.map((gcId: string) => gcRows.get(gcId)?.eigenOprit),
                )
                const bucket = bucketOf(ordinal, buckets)
                if (bucket) {
                    ranks[pandid] = bucket.rank
                }
            }
            return { id, ranks, rankList: [...ranksInUse], nodeRanks }
        }

        // G5-F2 — the remaining CATEGORICAL layers. Per building the source's rule applies: the WORST
        // (highest) class number of its connections wins, so a building with one G label doesn't colour as A.
        //
        // BOTH NOW READ AN ENGINE FIELD. CUSTOM used to have its own branch here, because the build year only
        // existed in the static geojson: a separate loop over a separate list, with a separate chance of
        // going wrong. `p_buildYear` has since moved from GCHouse to GridConnection and the two company
        // builders set it as well, so `/results.gridConnections[].buildYear` exists and CUSTOM has become
        // just one of the two — one loop, one rule, and a building with several connections gets the same
        // worst-wins treatment as it does for the labels (for a build year that is the OLDEST, which the
        // builders already fold together per connection).
        //
        // The DEMO DATA badge stays (lib/demoData.ts): it is not there because the number was fake, but
        // because the CHOICE of this field is ours and not the project's. That doesn't change here.
        if (isCategorical(id as MapOverlay)) {
            const valueOf = (row: GridConnectionSummary | undefined) =>
                id === "ENERGY_LABEL"
                    ? row?.energyLabel
                    : id === "CUSTOM"
                      ? row?.buildYear
                      : null
            const overlay = id as MapOverlay
            for (const [pandid, ids] of pandConns) {
                let worst: number | null = null
                for (const gcId of ids) {
                    const ordinal = ordinalOf(
                        overlay,
                        valueOf(gcRows.get(gcId)) ?? null,
                    )
                    if (ordinal != null && (worst == null || ordinal > worst)) {
                        worst = ordinal
                    }
                }
                const bucket = bucketOf(worst, buckets)
                if (bucket) {
                    ranks[pandid] = bucket.rank
                }
            }
            return { id, ranks, rankList: [...ranksInUse], nodeRanks }
        }

        // ELECTRICITY_CONSUMPTION: a building's value is the sum of its connections' yearly totals.
        // It is in MWh for every project type.
        for (const [pandid, ids] of pandConns) {
            let sum: number | null = null
            for (const gcId of ids) {
                const row = gcRows.get(gcId)
                if (!row) {
                    continue
                }
                sum = (sum ?? 0) + (row.consumed_MWh ?? 0)
            }
            if (sum == null) {
                continue
            }
            const bucket = bucketOf(sum, buckets)
            if (bucket) {
                ranks[pandid] = bucket.rank
            }
        }
        // A loose asset takes the class of its own yearly use. One without a year run yet has no class.
        for (const asset of assetConnections) {
            const assetId = String(asset.id)
            const bucket = bucketOf(gcRows.get(assetId)?.consumed_MWh, buckets)
            if (bucket) {
                assetRanks[assetId] = bucket.rank
            }
        }
        return { id, ranks, rankList: [...ranksInUse], nodeRanks, assetRanks }
    })

    // FILTER mode: the connection filter / group-selection screen. All the rules live in lib/filters.ts;
    // the state kept here is just what's active — filter panel open + mode, selected filter options,
    // manual-selection mode, and the two manual picker collections.
    let filterOpen = $state(false)
    let activeFilters = $state<any[]>([]) // active filter rows (with arg/threshold per row)
    let manualMode = $state(false) // manual-selection mode on/off
    let filterLoops = $state<string[]>([]) // selected grid loops
    let filterRegions = $state<string[]>([]) // selected neighbourhoods (user's area picks)
    let manualSelected = $state<string[]>([]) // manually selected connections
    let manualDeselected = $state<string[]>([]) // manually deselected connections
    /** Both manual collections as they stood when manual mode was entered; null while the mode is off. */
    let manualPicksAtStart = $state<{
        selected: string[]
        deselected: string[]
    } | null>(null)
    /** A building with several connections, while the pop-up asks which of them to select. */
    let manualPick = $state<{
        pandid: string
        ids: string[]
        /** the connections that are switched on in the pop-up */
        picked: string[]
    } | null>(null)
    // The pop-up belongs to the manual selection, so it is only there while that is being made.
    const shownManualPick = $derived(
        manualMode && filterOpen ? manualPick : null,
    )
    const manualPickEntries = $derived(
        connectionEntries(shownManualPick?.ids ?? []),
    )
    let filterError = $state<string | null>(null) // the exact "filter returns nothing" message

    // The filter uses the same engine linkage as the map layers; `engineBuildingOf` and
    // `engineBuildingConns` are defined above, next to `pandConns`.
    const geoIds = $derived(
        new Set<string>(
            (geo?.connectionsArray ?? []).map((conn) => String(conn.id)),
        ),
    )
    // Connection -> neighbourhood, from `/geo.connections[].regionId`; the boundaries themselves are in
    // `/geo.regions[]` and are assigned server-side by the connection's coordinate.
    const regionOf = $derived.by(() => {
        const byConn = new Map<string, string>()
        for (const conn of geo?.connectionsArray ?? []) {
            if (conn.regionId) {
                byConn.set(String(conn.id), String(conn.regionId))
            }
        }
        return byConn
    })
    const regions = $derived(geo?.regionsArray ?? [])
    const regionIds = $derived(
        new Set<string>(regions.map((region) => region.id)),
    )
    const gcFacts = $derived(
        buildFacts({
            rows: data?.gridConnections ?? [],
            buildingOf: engineBuildingOf,
            loopOf: ringOfConn,
            geoIds,
            regionOf,
            installedPVOf: installedPV.ofConnection,
        }),
    )
    const gridLoopIds = $derived(new Set<string>(ringNodeIds.map(String)))
    const presence = $derived(presenceOf(gcFacts, gridLoopIds, regionIds))
    /** True while the user is choosing the buildings for a hub (`OL_UIMode.EHUBSELECTION`). */
    const hubSelectionMode = $derived(ehubState.phase === "SELECTING")
    const filterMenuRows = $derived(filterMenu(presence, hubSelectionMode))
    /** The connections a hub may hold, by id — used to narrow whatever the filter selects. */
    const hubEligibleIds = $derived(
        new Set<string>(
            gcFacts.filter(canJoinEnergyHub).map((fact: any) => fact.id),
        ),
    )
    /** Companies by id. A hub needs at least one of them, on top of needing two connections. */
    const companyIds = $derived(
        new Set(
            gcFacts
                .filter((fact) => fact.type === GC_TYPE_UTILITY)
                .map((fact) => fact.id),
        ),
    )
    const pickers = $derived({
        loops: filterLoops,
        manualSelected,
        manualDeselected,
        regions: filterRegions,
    })
    const filterResult = $derived(applyFilters(gcFacts, activeFilters, pickers))
    /**
     * Who the filter currently selects.
     *
     * While a hub is being put together this is narrowed to the connections a hub may hold. The narrowing is
     * silent on purpose: the filters themselves still work as they always do, so a user can pick a
     * neighbourhood or a grid loop and simply gets the part of it that can join a hub.
     */
    const selectionIds = $derived(
        hubSelectionMode
            ? filterResult.ids.filter((id) => hubEligibleIds.has(id))
            : filterResult.ids,
    )
    /** Does the current selection hold a company? The server refuses a hub without one. */
    const selectionHasCompany = $derived(
        selectionIds.some((id) => companyIds.has(id)),
    )
    const filterPrompt = $derived(
        filterResult.promptKey ? t(filterResult.promptKey) : null,
    )
    /** The loop filter is on and its pick is still outstanding — the panel locks down until it lands. */
    const awaitingGridLoop = $derived(
        activeFilters.some(
            (filter) => filter.id === "GRIDTOPOLOGY_SELECTEDLOOP",
        ) && filterLoops.length === 0,
    )
    const sameIds = (idsA: string[], idsB: string[]) =>
        idsA.length === idsB.length && idsA.every((id) => idsB.includes(id))
    /** "Wis handmatige selectie" takes back the clicks of the manual session that is still open, so it only
     *  has something to do between "Handmatige selectie" and "Selectie voltooien", after a click. */
    const canClearManual = $derived(
        manualMode
            && manualPicksAtStart !== null
            && !(
                sameIds(manualSelected, manualPicksAtStart.selected)
                && sameIds(manualDeselected, manualPicksAtStart.deselected)
            ),
    )
    /** What the group results are named after: the active filters, in the order they were turned on. */
    const filterSummary = $derived(
        activeFilters.map((filter) => t(activeLabelKey(filter))).join(" + "),
    )

    /**
     * A filter that isn't allowed to return zero and does is NOT applied — the user gets the exact error
     * instead of an empty screen. `allowZero` is the one exception: while dragging a threshold, every
     * keystroke would otherwise revert, so the zero stands and only the message shows.
     */
    function commitFilters(next: any[], allowZero = false) {
        const res = applyFilters(gcFacts, next, {
            loops: filterLoops,
            manualSelected,
            manualDeselected,
            regions: filterRegions,
        })
        if (res.revertedKey && !allowZero) {
            filterError = t("filter.error.noResults")
            return false
        }
        filterError =
            res.ids.length === 0 && res.revertedKey
                ? t("filter.error.noResults")
                : null
        activeFilters = next
        return true
    }
    // Picking any non-manual filter first clears the manual selection.
    function pickFilter(id: FilterId, arg?: string) {
        const key = arg ? `${id}:${arg}` : id
        if (activeFilters.some((filter) => activeKey(filter) === key)) {
            return
        }
        const def = filterDef(id)
        const base =
            id === "MANUAL_SELECTION"
                ? [...activeFilters]
                : activeFilters.filter(
                      (filter) => filter.id !== "MANUAL_SELECTION",
                  )
        commitFilters([...base, { id, arg, threshold: def.threshold?.initial }])
    }
    // Drop one filter, re-apply the rest from scratch (applyFilters always starts over).
    function removeFilter(key: string) {
        if (key === "GRIDTOPOLOGY_SELECTEDLOOP") {
            cancelGridLoopFilter()
            return
        }
        const next = activeFilters.filter((filter) => activeKey(filter) !== key)
        if (next.length === 0) {
            clearAllFilters()
            return
        }
        commitFilters(next, true)
    }
    function cancelGridLoopFilter() {
        filterLoops = []
        filterError = null
        const next = activeFilters.filter(
            (filter) => filter.id !== "GRIDTOPOLOGY_SELECTEDLOOP",
        )
        if (next.length === 0) {
            clearAllFilters()
        } else {
            commitFilters(next, true)
        }
    }
    const GRID_LOOP_OVERLAY = "GRID_NEIGHBOURS"
    let overlayBeforeLoopPick = $state<string | null>(null)
    $effect(() => {
        const awaiting = awaitingGridLoop
        // untrack: this both reads and writes `mapOverlay`, which as a reactive read would retrigger the
        // effect it just changed. `awaiting` above is the one dependency it should have.
        untrack(() => {
            if (awaiting) {
                if (mapOverlay === GRID_LOOP_OVERLAY) {
                    return
                }
                if (
                    !overlaySlots.some(
                        (slot) =>
                            slot.def.id === GRID_LOOP_OVERLAY && slot.enabled,
                    )
                ) {
                    return
                }
                overlayBeforeLoopPick = mapOverlay
                selectOverlay(GRID_LOOP_OVERLAY)
            } else if (overlayBeforeLoopPick !== null) {
                const previous = overlayBeforeLoopPick
                overlayBeforeLoopPick = null
                if (mapOverlay === GRID_LOOP_OVERLAY) {
                    selectOverlay(previous as MapOverlay)
                }
            }
        })
    })
    // Clears grid-loop/manual collections and turns off manual-selection mode.
    function clearAllFilters() {
        activeFilters = []
        filterLoops = []
        filterRegions = []
        manualSelected = []
        manualDeselected = []
        manualMode = false
        manualPicksAtStart = null
        manualPick = null
        filterError = null
        // Same freeze as clearMapSelection. From exitEnergyHub the phase is already IDLE, so the
        // column does return to the area there.
        if (scopeSel?.kind === "selection" && ehubState.phase === "IDLE") {
            scopeSel = null
            selectedGcId = null
        }
        dropFilterCoop()
    }
    function setThreshold(key: string, value: number) {
        commitFilters(
            activeFilters.map((filter) =>
                activeKey(filter) === key
                    ? { ...filter, threshold: value }
                    : filter,
            ),
            true,
        )
    }
    // Toggles manual mode. It adds no filter by itself: the MANUAL_SELECTION chip appears with the first
    // building actually clicked (toggleManualIds), so an active filter always stands for a real pick.
    // Entering the mode records the picks it starts from, for clearManualSelection to go back to.
    function toggleManualMode() {
        manualMode = !manualMode
        manualPick = null
        manualPicksAtStart = manualMode
            ? {
                  selected: [...manualSelected],
                  deselected: [...manualDeselected],
              }
            : null
    }
    // Takes back the clicks of the open manual session only — picks from an earlier, finished session stay —
    // and keeps the mode on, so the user can pick again. The chip goes when no manual pick is left.
    function clearManualSelection() {
        if (!manualPicksAtStart) {
            return
        }
        manualSelected = [...manualPicksAtStart.selected]
        manualDeselected = [...manualPicksAtStart.deselected]
        manualPick = null
        filterError = null
        const nothingPicked =
            manualSelected.length === 0 && manualDeselected.length === 0
        commitFilters(
            nothingPicked
                ? activeFilters.filter(
                      (filter) => filter.id !== "MANUAL_SELECTION",
                  )
                : [...activeFilters],
            true,
        )
    }

    /**
     * Which connections a click hit.
     *
     * Both branches are the engine now: `click.building.connIds` is what MapView put on the feature, and
     * since WP1 that comes from `/geo.buildings[].gridConnectionIds` — the same source as
     * `engineBuildingConns`. The lookup still goes first, because MapLibre hands composite properties back
     * as JSON text (see `connIdsOf` there) and this path is the unmangled one. Before WP1 the difference
     * was bigger: the feature then carried the static geojson's own `conn_ids`.
     */
    function clickedConnIds(click: any) {
        if (click.building) {
            const fromEngine = engineBuildingConns.get(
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
    // Puts connections into the manual selection, or takes them out. Taking out goes into manualDeselected,
    // which subtracts on top of the other filters.
    function setManualPicks(ids: string[], select: boolean) {
        if (ids.length === 0) {
            return
        }
        const selected = new Set(manualSelected),
            deselected = new Set(manualDeselected)
        for (const id of ids) {
            selected.delete(id)
            deselected.delete(id)
        }
        for (const id of ids) {
            ;(select ? selected : deselected).add(id)
        }
        manualSelected = [...selected]
        manualDeselected = [...deselected]
        if (!activeFilters.some((filter) => filter.id === "MANUAL_SELECTION")) {
            commitFilters([...activeFilters, { id: "MANUAL_SELECTION" }], true)
        }
    }
    // One click toggles ALL connections of the clicked object; already-selected means deselect.
    function toggleManualIds(ids: string[]) {
        const currentlySelected = new Set(selectionIds)
        setManualPicks(ids, !ids.some((id) => currentlySelected.has(id)))
    }

    // Opens the pop-up on a building with several connections. A building of which nothing is selected yet
    // opens with every connection switched on; any other building opens as it stands in the selection.
    function openManualPick(pandid: string, ids: string[]) {
        const selected = ids.filter((id) => selectionIds.includes(id))
        manualPick = {
            pandid,
            ids,
            picked: selected.length ? selected : [...ids],
        }
    }
    // A click on a button of the pop-up switches that connection on or off. The button for the whole
    // building switches them all on, or all off when they are all on.
    function toggleManualPick(index: number) {
        if (!manualPick) {
            return
        }
        const { ids, picked } = manualPick
        if (index === 0) {
            const allOn = ids.every((id) => picked.includes(id))
            manualPick = { ...manualPick, picked: allOn ? [] : [...ids] }
            return
        }
        const id = ids[index - 1]
        manualPick = {
            ...manualPick,
            picked: picked.includes(id)
                ? picked.filter((pickedId) => pickedId !== id)
                : [...picked, id],
        }
    }
    // "Bevestig": the selection takes over the pop-up. What was switched on comes in, what was switched off
    // goes out, and the rest of the selection stays as it is.
    function confirmManualPick() {
        if (!manualPick) {
            return
        }
        const { ids, picked } = manualPick
        manualPick = null
        const currentlySelected = new Set(selectionIds)
        setManualPicks(
            ids.filter(
                (id) => picked.includes(id) && !currentlySelected.has(id),
            ),
            true,
        )
        setManualPicks(
            ids.filter(
                (id) => !picked.includes(id) && currentlySelected.has(id),
            ),
            false,
        )
    }
    // Walk whatever was clicked to its MS ring and toggle that: a building or a connection through the
    // transformer it hangs from, a transformer node through its own ring. A click that resolves to no ring
    // picks nothing at all — an ordinary trafo is not a loop.
    function toggleLoopOfClick(click: any) {
        const loop =
            clickedConnIds(click)
                .map((id: string) => ringOfConn(id))
                .find(Boolean) ?? ringOfNode(click.nodeId ?? null)
        if (!loop) {
            return
        }
        const loops = new Set(filterLoops)
        if (loops.has(loop)) {
            loops.delete(loop)
        } else {
            loops.add(loop)
        }
        filterLoops = [...loops]
    }

    // Map click in FILTER mode: the manual picker first, then the loop picker; every other filter is
    // panel-only and a click does nothing.
    //
    // EHUBSELECTION gets the SAME function, because in the source the two share one case label
    // (`f_clickOnMap`: `case EHUBSELECTION: case FILTER:` fall through). Picking a hub's members IS the
    // filter's manual selection, which is why a click does nothing until "Handmatige selectie" is on.
    function onFilterMapClick(click: any) {
        if (manualMode) {
            // A connection that is switched off cannot be selected, so a click leaves it out.
            let ids = clickedConnIds(click).filter((id: string) =>
                gcIds.has(id),
            )
            // While a hub is being put together, clicking a house does nothing. The click is dropped here
            // rather than filtered later, so the building never lights up as selected.
            if (hubSelectionMode) {
                ids = ids.filter((id: string) => hubEligibleIds.has(id))
            }
            // A new click drops a pop-up that is still open, like "Annuleer".
            manualPick = null
            if (click.building && ids.length > 1) {
                openManualPick(String(click.building.pandid), ids)
            } else if (ids.length) {
                toggleManualIds(ids)
            }
            return
        }
        if (
            activeFilters.some(
                (filter) => filter.id === "GRIDTOPOLOGY_SELECTEDLOOP",
            )
        ) {
            toggleLoopOfClick(click)
        }
    }
    registerMapClickHandler("FILTER", onFilterMapClick)
    registerMapClickHandler("EHUBSELECTION", onFilterMapClick)

    /** Which mode the map is in when the filter panel is NOT the thing driving it. */
    function mapModeWithoutFilter() {
        if (ehubState.phase === "SELECTING") {
            return "EHUBSELECTION"
        }
        if (ehubState.phase === "ACTIVE") {
            return "EHUB"
        }
        return "DEFAULT"
    }

    // Opening shows the panel and switches to FILTER mode; closing clears filters and hands the map back
    // to whatever owns it — DEFAULT normally, but the hub's own mode when a hub is up, so that opening
    // and closing the filter does not throw a configured hub away.
    //
    // A CONFIGURED HUB KEEPS ITS SCOPE. `clearMapSelection` would drop `scopeSel`, and the hub IS `scopeSel`
    // — looking something up on the map while a hub stands must not silently swap the results column back
    // to the whole area (#155). The `$effect` below leaves it alone for the same reason.
    function toggleFilterPanel() {
        filterOpen = !filterOpen
        if (filterOpen) {
            if (ehubState.phase !== "ACTIVE") {
                clearMapSelection()
            }
            setUiMode("FILTER")
        } else {
            setUiMode(mapModeWithoutFilter())
            clearAllFilters()
        }
    }

    // The coop the SERVER is holding for the committed selection, and the membership it is over. Plain
    // variables, not $state: the effect below writes them on every selection change and reads them to decide
    // whether anything changed, which as reactive state would re-trigger that same effect.
    let filterCoopId: string | null = null
    let filterCoopIds: string[] = []

    /**
     * Make the selection stand on the server and point the results column at it.
     *
     * A coop that STANDS is one the engine keeps current across recomputes, so the column refreshes by
     * naming one id instead of resending the membership. A failed commit is not fatal: the ad-hoc read
     * takes the same membership and needs no server state, so the column still draws.
     */
    async function commitFilterCoop(ids: string[], label: string) {
        if (sameIds(filterCoopIds, ids)) {
            // Same selection, different label (a threshold moved without changing who is in): the coop
            // standing on the server is still the right one, so only the heading is re-pointed.
            scopeSel = {
                type: "coop",
                id: label,
                coopId: filterCoopId,
                ids,
                kind: "selection",
            }
            return
        }
        filterCoopIds = [...ids]
        try {
            const committed = await client.configureFilterCoop(dataset, ids)
            // A newer selection may have overtaken this one while the request was in flight; that one owns
            // the column now, and its own commit will set the scope.
            if (!sameIds(filterCoopIds, ids)) {
                return
            }
            filterCoopId = committed?.coopId ?? null
            scopeSel = {
                type: "coop",
                id: label,
                coopId: filterCoopId,
                ids,
                kind: "selection",
            }
        } catch (err) {
            console.error("[filter-coop] commit failed", err)
            filterCoopId = null
            scopeSel = { type: "coop", id: label, ids, kind: "selection" }
        }
    }

    /** Selection dropped: the coop goes with it, so a session does not accumulate held coops. */
    async function dropFilterCoop() {
        if (filterCoopId === null && filterCoopIds.length === 0) {
            return
        }
        filterCoopId = null
        filterCoopIds = []
        try {
            await client.clearFilterCoop(dataset)
        } catch (err) {
            console.error("[filter-coop] clear failed", err)
        }
    }

    // >1 connection selected => an energy co-op over the selection that the server HOLDS (the engine's real
    // collective aggregation, not a sum of peaks); exactly 1 => that connection; 0 => the whole area.
    //
    // A filter scopes the RESULTS only. The rail keeps reading the whole area, because a filter is a way of
    // looking at the model rather than of editing part of it — unlike a hub, which narrows both.
    //
    // Skipped while a hub is not IDLE. ACTIVE: the results column belongs to the hub (#155). SELECTING: the
    // filter is the member picker, and the results stay frozen until finalize, not updated per pick.
    $effect(() => {
        if (!filterOpen || ehubState.phase !== "IDLE") {
            return
        }
        const ids = selectionIds
        const label = filterSummary
        if (ids.length > 1) {
            selectedGcId = null
            commitFilterCoop([...ids], label)
        } else if (ids.length === 1) {
            selectedGcId = ids[0]
            scopeSel = { type: "gc", id: ids[0] }
            dropFilterCoop()
        } else if (scopeSel?.kind === "selection") {
            selectedGcId = null
            scopeSel = null
            dropFilterCoop()
        }
    })

    // The energy-hub configurator has three modes: EHUBSELECTION (pick buildings for the hub — shares
    // FILTER's click case), EHUB (the dashboard; the map click case is deliberately empty), and
    // CAPACITY_SHARING_SELECTION (pick two connections for a contract). State lives in lib/ehub.svelte.ts;
    // this file only wires it to the map, the engine and the results panel.
    const gcOptions = $derived(
        (data?.gridConnections ?? []).map((conn) => ({
            id: String(conn.id),
            type: conn.type ?? undefined,
        })),
    )

    // ── Which connections the sliders address ─────────────────────────────────────────────────────────────
    // There is ONE set of sliders (#155). While a hub stands, the same rail addresses its members instead of
    // every connection in the dataset — which is what `UI_EnergyHub` does in the source by handing its
    // dashboard the hub's coop where the main screen hands it the model. So this is not a second catalogue
    // and not a second value buffer: it is a flag on the three calls that read and write them.
    //
    // It tracks the DOCUMENT the rail is holding rather than the hub's phase, because the two can differ for
    // as long as one read is in flight — reconfiguring an active hub goes back to SELECTING while its tabs
    // are still on screen, and a value written then is still the hub's.
    let coopId = $state<string | null>(null)

    /**
     * Re-read the rail for a scope, and drop whatever was staged for the previous one.
     *
     * Crossing between the area and a hub is the one moment the SAME slider id means a different set of
     * connections, so an edit that has not reached the model yet cannot be carried across: it was aimed at
     * the connections that were on screen when it was made. [coop] is the hub's coop id, or null for the
     * whole area.
     */
    async function readCatalogForScope(coop: string | null) {
        const fresh = await client.fetchCatalog(dataset, coop)
        catalog = fresh
        catalogDataset = dataset
        scenarioUUID = fresh.scenarioUUID ?? null
        sliderRanges = {}
        coopId = coop
        sliderValues = initSliderValues(fresh)
        stagedValues = {}
    }

    /** Fetches the capacity-sharing controls (with their source ranges) and the contracts already in place. */
    async function refreshCapacitySharing(seedControls = false) {
        try {
            const sharing = await client.fetchCapacitySharing(dataset)
            if (seedControls || ehubState.controls.length === 0) {
                applyControls(sharing.controlsArray)
            }
            ehubState.contracts = sharing.contractsArray
            ehubState.flows = sharing.flowsArray
            ehubState.hasContracts = !!sharing.hasContracts
        } catch {
            ehubState.error = { key: "ehub.error.offline" }
        }
    }

    // `ehubState.open` means the energy-hub type is the SELECTED TAB (the hub content is a context card
    // under the type buttons, not a floating panel). It says nothing about whether a hub exists — that is
    // `ehubState.phase`. Leaving the tab therefore leaves a configured hub standing, with its members
    // coloured on the map and its results in the right-hand column (#155); only the card's own "Terug naar
    // hoofdscherm" and a dataset switch take a hub down.
    function setEHubOpen(on: boolean) {
        if (ehubState.open === !!on) {
            return
        }
        ehubState.open = !!on
        if (ehubState.open) {
            // A self-drawn asset survives the trip: its settings page is the reason it is selected, and picking
            // the hub type should not throw that away. Any other selection still goes, as before — but not
            // while a hub is up, whose members ARE the selection.
            if (ehubState.phase === "IDLE" && !isCustomAsset(selectedGcId)) {
                clearMapSelection()
            }
            refreshCapacitySharing(true)
        }
    }

    /**
     * Begins building selection for the hub — the port of `f_startEnergyHubConfiguration`, which sets
     * EHUBSELECTION and then OPENS THE FILTER PANEL (`gr_filterInterface.setVisible(true)`) right under the
     * prompt box. The filter is the picker: members are its selection, so this starts from a clean slate.
     */
    function startEnergyHubConfiguration() {
        ehubState.members = []
        ehubState.phase = "SELECTING"
        ehubState.error = null
        clearAllFilters()
        if (!filterOpen) {
            filterOpen = true
            clearMapSelection()
        }
        setUiMode("EHUBSELECTION") // after opening: toggleFilterPanel would have said FILTER
    }
    /**
     * Moves from selection to the active hub dashboard. The members are whatever the filter selects, which
     * is the source's `v_customEnergyCoop = f_addEnergyCoop(c_selectedGridConnections, …)` handed to the
     * dashboard by `f_finalizeEnergyHubConfiguration`.
     */
    async function finalizeEnergyHubConfiguration() {
        if (selectionIds.length < 2) {
            ehubState.error = { key: "ehub.selection.needTwo" }
            return
        }
        if (!selectionHasCompany) {
            ehubState.error = { key: "ehub.selection.needCompany" }
            return
        }
        const members = [...selectionIds]
        // Ask the server FIRST. It has rules the interface cannot check on its own, and it is the one that
        // decides. Opening the hub before it answers would leave the user on a dashboard for a hub that was
        // refused.
        let hub = null
        try {
            hub = await client.configureEnergyHub(dataset, members)
        } catch (err) {
            ehubState.error = {
                key: "ehub.error.request",
                detail: errText(err),
            }
            return
        }
        ehubState.members = members
        ehubState.phase = "ACTIVE"
        // The filter panel closes but its state is kept for as long as the hub stands, so reconfiguring the
        // hub reopens on the filters that built it. They are cleared when the hub is closed, in
        // `exitEnergyHub`.
        //
        // Clearing them here would also take the hub's coop down. There is one custom coop at a time, and
        // clearing the filters posts a clear that removes whichever one the model carries -- which, by this
        // point, is the hub's.
        filterOpen = false
        setUiMode("EHUB")
        selectedGcId = null
        // The results column is pointed at the COOP, not at the selection. The engine then aggregates the
        // hub's real membership, which also holds the collective connections the map does not draw. Setting
        // it here means it is right from the first read, so there is nothing to widen afterwards.
        scopeSel = hub
            ? {
                  type: "coop",
                  id: "ehub",
                  coopId: hub.coopId,
                  kind: "hub",
              }
            : null
        if (hub) {
            await readCatalogForScope(hub.coopId ?? null)
        }
    }
    // Back to selection, with the current members put back into the filter as a manual selection so the
    // screen reopens on what the hub already holds instead of on nothing.
    function reconfigureEnergyHub() {
        const members = [...ehubState.members]
        startEnergyHubConfiguration()
        if (members.length === 0) {
            return
        }
        manualSelected = members
        manualMode = true
        manualPicksAtStart = { selected: [...members], deselected: [] }
        commitFilters([{ id: "MANUAL_SELECTION" }], true)
    }
    // Takes the hub down and hands the screen back — the port of `f_cancelEnergyHubConfiguration`, which
    // clears the filters on the way out (`button_clearFilters.onClick`).
    function exitEnergyHub() {
        ehubState.phase = "IDLE"
        ehubState.members = []
        ehubState.tab = "HUB"
        // Back to the area: the same rail, asked about every connection again.
        client.clearEnergyHub(dataset).catch(() => {})
        readCatalogForScope(null).catch(() => {})
        resetCapacitySharingSettings()
        filterOpen = false
        clearAllFilters()
        setUiMode("DEFAULT")
        if (scopeSel?.kind === "hub") {
            scopeSel = null
            selectedGcId = null
        }
    }

    // Opens the capacity-sharing modal, pre-filling the receiving connection from an already-selected
    // building, if any.
    function openNfatoSettings() {
        ehubState.tab = "NFATO"
        ehubState.error = null
        if (!ehubState.recievingGC && selectedGcId) {
            ehubState.recievingGC = selectedGcId
        }
        setUiMode("CAPACITY_SHARING_SELECTION")
    }
    // Cancels the modal and resets capacity-sharing state.
    function cancelNfato() {
        resetCapacitySharingSettings()
        setUiMode(ehubState.phase === "ACTIVE" ? "EHUB" : "DEFAULT")
    }

    /** Maps an engine refusal to a table row; the literal message travels along as detail. */
    function ehubErrorFor(
        refusal: Pick<CapacitySharingPostResponse, "kind" | "error">,
    ): { key: LabelKey; detail?: string } {
        const key: LabelKey =
            refusal.kind === "capacity"
                ? "ehub.error.capacity"
                : refusal.kind === "guard"
                  ? "ehub.error.needTwo"
                  : "ehub.error.request"
        return { key, detail: refusal.error ?? undefined }
    }

    // Runs the three validation guards first (see validateContract), then a single POST that both commits
    // the contract and recomputes.
    async function confirmCapacitySharing() {
        const bad = validateContract()
        if (bad) {
            ehubState.error = bad
            return
        }
        const pair = {
            receiving: ehubState.recievingGC,
            sending: ehubState.sendingGC,
        }
        ehubState.busy = true
        busy = true
        try {
            const response = await client.createCapacitySharingContract(
                dataset,
                contractRequest(),
            )
            if (!response.ok) {
                ehubState.error = ehubErrorFor(response)
                return
            }
            ehubState.contracts = response.state?.contractsArray ?? []
            ehubState.flows = response.state?.flowsArray ?? []
            ehubState.hasContracts = !!response.state?.hasContracts
            if (response.results) {
                data = response.results
                applyScenarioState(response.results)
            }
            resetCapacitySharingSettings()
            setUiMode(ehubState.phase === "ACTIVE" ? "EHUB" : "DEFAULT")
            viewContractPair(pair.receiving ?? "", pair.sending ?? "") // show the new flows immediately
        } catch (err) {
            ehubState.error = {
                key: "ehub.error.request",
                detail: errText(err),
            }
        } finally {
            ehubState.busy = false
            busy = false
        }
    }

    // Clears every active capacity-sharing contract.
    async function removeAllCapacitySharing() {
        ehubState.busy = true
        busy = true
        try {
            const response = await client.clearCapacitySharingContracts(dataset)
            if (!response.ok) {
                ehubState.error = ehubErrorFor(response)
                return
            }
            ehubState.contracts = response.state?.contractsArray ?? []
            ehubState.flows = response.state?.flowsArray ?? []
            ehubState.hasContracts = !!response.state?.hasContracts
            if (response.results) {
                data = response.results
                applyScenarioState(response.results)
            }
            if (scopeSel?.kind === "contract") {
                scopeSel = null
                selectedGcId = null
            }
        } catch (err) {
            ehubState.error = {
                key: "ehub.error.request",
                detail: errText(err),
            }
        } finally {
            ehubState.busy = false
            busy = false
        }
    }

    /** Shows both parties of a contract as one group — the engine sums them collectively (POST /coop). */
    function viewContractPair(receivingId: string, sendingId: string) {
        if (!receivingId || !sendingId || receivingId === sendingId) {
            return
        }
        selectedGcId = null
        scopeSel = {
            type: "coop",
            id: `${sendingId} → ${receivingId}`,
            ids: [receivingId, sendingId],
            kind: "contract",
        }
    }

    // (EHUBSELECTION's map click is registered next to FILTER's — one function, one behaviour, as the
    // source's shared case label has it.)

    // First click picks the receiver, second the sender; picking the sender returns the mode to DEFAULT.
    registerMapClickHandler("CAPACITY_SHARING_SELECTION", (click) => {
        const ids = clickedConnIds(click)
        const id = ids.find((gcId: string) => gcIds.has(gcId)) ?? null
        if (pickCapacitySharingGc(id) === "sending") {
            setUiMode("DEFAULT")
        }
    })

    //
    const customGcDrawing = $derived(
        customGcState.mode
            ? {
                  mode: customGcState.mode,
                  kind: customGcState.kind,
                  phase: customGcState.phase,
                  vertices: customGcState.vertices,
                  preview: previewRing(),
              }
            : null,
    )

    const customGcModeActive = $derived(customGcState.mode !== null)

    const customGcSettings = $derived(
        isCustomAsset(selectedGcId)
            && customGcState.settings?.id === selectedGcId
            ? customGcState.settings
            : null,
    )

    // A connection that no year run has covered yet: a new custom one, or one a scenario or a slider switched
    // on. Right after the change it is on the map but not in the results yet; after a reload it has a row in
    // the results, without year numbers.
    const gcAwaitingResults = $derived.by(() => {
        if (!selectedGcId) {
            return false
        }
        const row = (data?.gridConnections ?? []).find(
            (g) => g.id === selectedGcId,
        )
        if (!row) {
            return mapConns.has(selectedGcId)
        }
        return hasNoYearNumbers(row)
    })
    const awaitingGcName = $derived(
        customGcSettings?.name
            ?? tf("rc.scope.connection", {
                name:
                    gcRows.get(selectedGcId ?? "")?.name
                    || mapConns.get(selectedGcId ?? "")?.name
                    || selectedGcId
                    || "",
            }),
    )

    // Once the year has been run, the connection that was waiting for it gets its own results.
    $effect(() => {
        const id = selectedGcId
        if (!id) {
            return
        }
        if (
            (data?.gridConnections ?? []).some((g) => g.id === id)
            && scopeSel?.id !== id
        ) {
            scopeSel = { type: "gc", id }
        }
    })

    async function afterCustomGcChange(
        response: CustomGcResponse,
        unrunId: string,
    ) {
        // The settings of a newly drawn asset wait until that asset is selected (`selectNewCustomGc`). Put in
        // place here, while another drawn asset is still selected, they make that other asset's page go
        // away and come back for a moment.
        if (!response.settings || response.settings.id === selectedGcId) {
            applyServerState(response)
        }
        applyScenarioState(response)
        markUnrun(unrunId)
        const [freshGeo, freshCatalog] = await Promise.all([
            client.fetchGeo(dataset).catch(() => null),
            client.fetchCatalog(dataset, coopId).catch(() => null),
        ])
        if (freshGeo) {
            geo = freshGeo
        }
        if (freshCatalog) {
            catalog = freshCatalog
            catalogDataset = dataset
            scenarioUUID = freshCatalog.scenarioUUID ?? null
            sliderRanges = {}
            sliderValues = initSliderValues(freshCatalog)
        }
    }

    async function runCustomGc(
        work: () => Promise<CustomGcResponse>,
        unrunId: string,
    ) {
        if (customGcState.busy) {
            return null
        }
        customGcState.busy = true
        customGcState.error = null
        try {
            const response = await work()
            await afterCustomGcChange(response, unrunId)
            return response
        } catch (e) {
            customGcState.error = tf("customgc.err.failed", {
                message: errText(e),
            })
            return null
        } finally {
            customGcState.busy = false
        }
    }

    function selectNewCustomGc(response: CustomGcResponse | null) {
        const id = response?.settings?.id
        if (!id) {
            return
        }
        applyServerState(response)
        buildingSel = null
        onMapSelect(id)
    }

    registerMapClickHandler("ADD_CUSTOMGC", (p: any) => {
        if (customGcState.phase === "polygon") {
            addVertex(p.lngLat.lat, p.lngLat.lng)
            return
        }
        if (!p.nodeId) {
            return
        }
        const kind = customGcState.kind
        const first = customGcState.vertices[0]
        const where = isSingleClick(kind)
            ? {
                  lat: first?.lat ?? p.lngLat.lat,
                  lon: first?.lng ?? p.lngLat.lng,
              }
            : {
                  polygon: customGcState.vertices.flatMap((v: any) => [
                      v.lat,
                      v.lng,
                  ]),
              }
        const gridNodeId = p.nodeId
        runCustomGc(async () => {
            const response = await client.addCustomGc(
                dataset,
                kind ?? "",
                gridNodeId,
                where.polygon ?? [],
                where.lat ?? null,
                where.lon ?? null,
            )
            stopDrawing()
            return response
        }, "(custom-gc:add)").then(selectNewCustomGc)
    })

    registerMapClickHandler("REMOVE_CUSTOMGC", (p: any) => {
        const id =
            [p.gcId, ...clickedConnIds(p)].find((x: string) => isCustomAsset(x))
            ?? null
        if (!id) {
            stopDrawing()
            return
        }
        runCustomGc(async () => {
            const response = await client.removeCustomGc(dataset, id)
            stopDrawing()
            clearMapSelection()
            return response
        }, "(custom-gc:remove)")
    })

    async function finishCustomGcPolygon() {
        if (!canFinishPolygon() || customGcState.busy) {
            return
        }
        customGcState.busy = true
        try {
            const response = await client.checkCustomGcShape(
                dataset,
                customGcState.vertices.flatMap((v) => [v.lat, v.lng]),
            )
            finishPolygon(response.shapeProblem ?? null)
        } catch (e) {
            customGcState.error = tf("customgc.err.failed", {
                message: errText(e),
            })
        } finally {
            customGcState.busy = false
        }
    }

    function removeAllCustomGc() {
        runCustomGc(async () => {
            const response = await client.removeAllCustomGcs(dataset)
            stopDrawing()
            clearMapSelection()
            return response
        }, "(custom-gc:remove-all)")
    }

    function commitCustomGcValue(controlId: string, value: number) {
        const id = customGcState.settings?.id
        if (!id) {
            return
        }
        runCustomGc(
            () => client.applyCustomGcValues(dataset, id, [controlId], [value]),
            `(custom-gc:${controlId})`,
        )
    }

    async function loadCustomGcs(id: string) {
        try {
            applyServerState(await client.fetchCustomGcs(dataset, id))
        } catch {}
    }

    /** A scenario replaces the model, and the new model may hold the selected drawn asset with other settings. */
    function rereadCustomGcSettings() {
        if (selectedGcId && isCustomAsset(selectedGcId)) {
            loadCustomGcs(selectedGcId)
        }
    }

    $effect(() => {
        const id = selectedGcId
        if (id && isCustomAsset(id)) {
            if (customGcState.settings?.id !== id) {
                loadCustomGcs(id)
            }
        } else if (customGcState.settings) {
            customGcState.settings = null
        }
    })

    /** Buildings the hub members belong to — the map outlines all of them during EHUBSELECTION. */
    const ehubPandIds = $derived.by(() => {
        if (ehubState.members.length === 0) {
            return []
        }
        const pandIds = new Set<string>()
        for (const id of ehubState.members) {
            const buildingId = engineBuildingOf.get(id)
            if (buildingId) {
                pandIds.add(buildingId)
            }
        }
        return [...pandIds]
    })

    /** The buildings the current filter selection covers — the map outlines all of them, not just one. */
    const selectedPandIds = $derived.by(() => {
        if (!filterOpen) {
            return []
        }
        const pandIds = new Set()
        for (const id of selectionIds) {
            const buildingId = engineBuildingOf.get(id)
            if (buildingId) {
                pandIds.add(buildingId)
            }
        }
        // The building whose connections are being picked is outlined too, so it is clear which building
        // the pop-up is about.
        if (shownManualPick) {
            pandIds.add(shownManualPick.pandid)
        }
        return [...pandIds]
    })

    /** The two connections of an in-progress capacity-sharing pick (receiver + sender). */
    const nfatoIds = $derived<string[]>(
        [ehubState.recievingGC, ehubState.sendingGC].filter(
            (id): id is string => !!id,
        ),
    )
    const nfatoPandIds = $derived.by(() => {
        const pandIds = new Set<string>()
        for (const id of nfatoIds) {
            const buildingId = engineBuildingOf.get(id)
            if (buildingId) {
                pandIds.add(buildingId)
            }
        }
        return [...pandIds]
    })

    /**
     * The selected transformer node, for the map. `scopeSel` is the only place this is tracked, so it's
     * also the source.
     */
    const selectedNodeId = $derived(
        scopeSel?.type === "node" ? scopeSel.id : null,
    )
    // A standing hub's members, for MapView's cut: only these stay on the map, even during the NFATO pick.
    const mapHub = $derived(
        ehubState.phase === "ACTIVE"
            ? { pandids: ehubPandIds, gcIds: ehubState.members }
            : null,
    )
    // The hub branches read `phase`, not `open`: a configured hub keeps its members coloured while the
    // rail shows another type's sliders (#155 — "the selection coloring should not disappear").
    // kind: 'hub' paints the members in the hub teal and labels the legend row "Energiehub". The NFATO
    // pick above stays an ordinary selection, like a filter pick.
    const mapSelectionScope = $derived(
        ehubState.open && nfatoIds.length
            ? {
                  pandid: null,
                  pandids: nfatoPandIds,
                  gcIds: nfatoIds,
                  activeGcId: ehubState.sendingGC ?? ehubState.recievingGC,
              }
            : ehubState.phase !== "IDLE" && ehubState.members.length
              ? {
                    pandid: null,
                    pandids: ehubPandIds,
                    gcIds: ehubState.members,
                    activeGcId: null,
                    // Only a standing hub; while picking members they are an ordinary selection.
                    kind: ehubState.phase === "ACTIVE" ? "hub" : undefined,
                }
              : filterOpen && (selectionIds.length || shownManualPick)
                ? {
                      pandid: null,
                      pandids: selectedPandIds,
                      gcIds: selectionIds,
                      activeGcId: null,
                  }
                : buildingSel
                  ? {
                        pandid: buildingSel.pandid,
                        pandids: [String(buildingSel.pandid)],
                        gcIds: buildingSel.knownIds,
                        activeGcId:
                            buildingSel.index > 0
                                ? (buildingSel.connIds[buildingSel.index - 1]
                                  ?? null)
                                : null,
                    }
                  : { pandid: null, pandids: [], gcIds: [], activeGcId: null },
    )
    // `gcIds` above is only filled by a building/filter/hub selection. A bare click on a connection only
    // sets `selectedGcId`, which never reached the map — so a clicked solar/wind/battery/charger asset
    // wouldn't light up even though a building would. It rides along separately here so the existing
    // layers (rings, building fill) keep their own source and only the asset dots read it.
    const mapSelection = $derived({
        ...mapSelectionScope,
        nodeId: selectedNodeId,
        gcId: selectedGcId,
    })

    // One re-read point instead of five. `data` gets a NEW object on every recompute (load, slider,
    // scenario, company change, capacity sharing), so that object IS the "the engine has computed" signal
    // every write path funnels through. The API server and every write route share the same in-process
    // engine, so what POST /values just returned is already available here.
    //
    // The column keeps showing its previous numbers until this read lands, even though `busy` already
    // clears when POST /values finishes — so the "computing" indicator stays up until the column has its
    // own numbers (see the `busy` prop below).
    let resultsPending = $state(false)
    // Whether the results on screen were read while an energy hub was being put together. It is noted per
    // read and kept with those results, so the heading still fits them while the next read is under way.
    let resultsOfHubInMaking = $state(false)
    // Which read to make for the column. A single connection and a building total are the same charts over a
    // different rapid-run — the column doesn't change, only what it describes. A TRANSFORMER joined them in
    // issue #149: it has no rapid-run object, so what comes back is the two blocks its own metering answers
    // plus a long `notApplicable`, and the same column draws that.
    //
    // A request, not a scope: `coopId` and `ids` pick between two calls for the same coop scope.
    type ScopeRequest = {
        kind: "gc" | "coop" | "node"
        id?: string | null
        ids?: string[]
        coopId?: string | null
    } | null
    const resultsRequest = $derived.by((): ScopeRequest => {
        const sel = scopeSel
        if (!sel) {
            return null
        }
        if (sel.type === "gc") {
            return { kind: "gc", id: sel.id }
        }
        if (sel.type === "coop" && sel.coopId) {
            return { kind: "coop", id: sel.id, coopId: sel.coopId }
        }
        if (sel.type === "coop" && (sel.ids?.length ?? 0) >= 2) {
            return { kind: "coop", id: sel.id, ids: sel.ids }
        }
        if (sel.type === "node") {
            return { kind: "node", id: sel.id }
        }
        return null
    })
    /** The results column's read: the four scopes are one call shape with a different query. */
    function fetchScopedResultsData(scope: ScopeRequest): Promise<ResultsData> {
        if (scope?.kind === "gc" && scope.id) {
            return client.fetchConnectionResultsData(dataset, scope.id)
        }
        if (scope?.kind === "coop" && scope.coopId) {
            return client.fetchHeldCoopResultsData(dataset, scope.coopId)
        }
        if (scope?.kind === "coop" && (scope.ids?.length ?? 0) >= 2) {
            return client.fetchCoopResultsData(dataset, scope.id ?? null, [
                ...(scope.ids ?? []),
            ])
        }
        if (scope?.kind === "node" && scope.id) {
            return client.fetchNodeResultsData(dataset, scope.id)
        }
        return client.fetchResultsData(dataset)
    }

    $effect(() => {
        const payload = data
        const scope = resultsRequest
        if (!payload) {
            results = null
            resultsPending = false
            return
        }
        const hubInMaking = untrack(() => hubSelectionMode)
        if (!scope) {
            results = payload
            resultsOfHubInMaking = hubInMaking
            resultsPending = false
            return
        }
        let cancelled = false
        resultsPending = true
        fetchScopedResultsData(scope)
            .then((result) => {
                if (!cancelled) {
                    results = result
                    resultsOfHubInMaking = hubInMaking
                }
            })
            .catch((err) => {
                if (!cancelled) {
                    console.error("[results-data] read failed", err)
                }
            })
            // Only the still-valid read may clear the busy flag — an overtaken read finishing later would
            // otherwise report "done" while its successor is still in flight.
            .finally(() => {
                if (!cancelled) {
                    resultsPending = false
                }
            })
        return () => {
            cancelled = true
        }
    })

    // Writes dataset + scenario to the URL hash so the current view is shareable. Reads state, writes only
    // history (not state) — so no effect loop. See `parseHash` for why the slider standings stay out of it.
    $effect(() => {
        const datasetId = dataset
        const scenario = scenarioNameOf(scenarioUUID)
        if (!datasetId) {
            return
        }
        const params = new URLSearchParams()
        params.set("ds", datasetId)
        if (scenario) {
            params.set("sc", scenario)
        }
        const newHash = "#" + params.toString()
        if (location.hash !== newHash) {
            history.replaceState(null, "", newHash)
        }
    })

    function initSliderValues(catalogData: CatalogResponse) {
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

    // Load a dataset from the engine (catalog + results).
    async function loadDataset(datasetId: string, cancelled: () => boolean) {
        loading = true
        error = null
        // The selected building belongs to the previous project, so it goes with the rest of the selection.
        buildingSel = null
        selectedGcId = null
        scopeSel = null
        // A dataset switch is a full model reload, so every filter collection resets with it — otherwise
        // loop ids and manual picks from the previous project would match nothing and the next filter would
        // be rejected by the zero-result guard.
        activeFilters = []
        filterLoops = []
        filterRegions = []
        manualSelected = []
        manualDeselected = []
        manualMode = false
        manualPicksAtStart = null
        manualPick = null
        filterError = null
        // Same for the energy hub: members and any in-progress contract pick belong to the previous project.
        // Contracts themselves belong to that project's session (the server keeps one per dataset), so
        // they're re-fetched after the load rather than discarded.
        ehubState.phase = "IDLE"
        ehubState.members = []
        ehubState.tab = "HUB"
        // The server keeps one session per dataset, so a hub can outlive this page. The screen has none, so the
        // session may not either: a hub the interface cannot see is one whose sliders it cannot take back.
        client.clearEnergyHub(datasetId).catch(() => {})
        ehubState.recievingGC = null
        ehubState.sendingGC = null
        ehubState.contracts = []
        ehubState.flows = []
        ehubState.hasContracts = false
        ehubState.error = null
        geo = null
        chargers = null
        congestie = null
        storingen = null
        feeders = null
        // Public EV chargers (Open Charge Map): static layer.
        fetch(`data/${datasetId}.chargers.geojson`, { cache: "no-store" })
            .then((response) => (response.ok ? response.json() : null))
            .then((json) => {
                if (!cancelled() && json) {
                    chargers = json
                }
            })
            .catch(() => {})
        // Grid congestion (national capacity map): feeder-area choropleth, static layer.
        fetch(`data/${datasetId}.congestie.geojson`, { cache: "no-store" })
            .then((response) => (response.ok ? response.json() : null))
            .then((json) => {
                if (!cancelled() && json) {
                    congestie = json
                }
            })
            .catch(() => {})
        // Grid outages (Liander iStoringen, PC4, rolling 12mo): static layer.
        fetch(`data/${datasetId}.storingen.geojson`, { cache: "no-store" })
            .then((response) => (response.ok ? response.json() : null))
            .then((json) => {
                if (!cancelled() && json) {
                    storingen = json
                }
            })
            .catch(() => {})
        // Feeder areas (bottom-up from the building→transformer linkage): static layer, refreshable.
        fetch(`data/${datasetId}.feeders.geojson`, { cache: "no-store" })
            .then((response) => (response.ok ? response.json() : null))
            .then((json) => {
                if (!cancelled() && json) {
                    feeders = json
                }
            })
            .catch(() => {})
        try {
            const [catalogData, initialResults] = await Promise.all([
                client.fetchCatalog(datasetId),
                client.fetchResultsData(datasetId),
            ])
            if (cancelled()) {
                return
            }
            catalog = catalogData
            catalogDataset = datasetId
            scenarioUUID = catalogData.scenarioUUID ?? null
            sliderRanges = {}
            coopId = null // a dataset load takes the session's hub down with it
            // ...and its filter coop, which belongs to the session that just went away. Forgotten rather
            // than cleared: there is no coop left on the new model to clear.
            filterCoopId = null
            filterCoopIds = []
            sliderValues = initSliderValues(catalogData)
            data = initialResults
            // Grid topology for the map — optional, non-blocking (a geo failure must not break the app).
            client
                .fetchGeo(datasetId)
                .then((geoData) => {
                    if (!cancelled()) {
                        geo = geoData
                    }
                })
                .catch(() => {})
            client
                .fetchCustomGcs(datasetId)
                .then((response) => {
                    if (!cancelled()) {
                        applyServerState(response)
                    }
                })
                .catch(() => {})
            // This project's capacity-sharing state (controls + contracts) — also non-blocking.
            client
                .fetchCapacitySharing(datasetId)
                .then((sharing) => {
                    if (cancelled()) {
                        return
                    }
                    applyControls(sharing.controlsArray)
                    ehubState.contracts = sharing.contractsArray
                    ehubState.flows = sharing.flowsArray
                    ehubState.hasContracts = !!sharing.hasContracts
                })
                .catch(() => {})
            // Apply the shared scenario once, and only when it differs from the one the engine already holds:
            // the $effect further down continuously writes the current scenario to the hash, so after an
            // ordinary reload the hash already matches the engine — applying it again would replace the model
            // for nothing, which drops the session's capacity-sharing contracts and baselines. A real share
            // link from someone else still differs and is applied like any scenario pick; only refreshing your
            // own session is a no-op.
            const hashState = pendingHashApply
            pendingHashApply = null
            if (
                hashState?.scenario
                && hashState.scenario
                    !== scenarioNameOf(
                        catalogData.scenarioUUID ?? null,
                        catalogData,
                    )
            ) {
                // The hash carries the readable NAME; the engine is addressed by UUID, which is assigned per load,
                // so it is resolved against the catalog that was just read rather than stored in the link.
                const picked = catalogData.scenariosArray.find(
                    (m) =>
                        m.scenarioNameDutch === hashState.scenario
                        || m.scenarioNameEnglish === hashState.scenario,
                )
                if (picked) {
                    onScenarioPick(picked.scenarioUUID)
                }
            }
        } catch (err) {
            if (!cancelled()) {
                error = errText(err)
                data = null
                catalog = null
                catalogDataset = null
            }
        } finally {
            if (!cancelled()) {
                loading = false
            }
        }
    }

    $effect(() => {
        const datasetId = dataset
        if (!datasetId) {
            return
        }
        try {
            localStorage.setItem("lux-dataset", datasetId)
        } catch {
            /* ignore */
        }
        let cancelled = false
        loadDataset(datasetId, () => cancelled)
        return () => {
            cancelled = true
        }
    })

    // Remember the basemap choice across reloads; 'kaart' already follows the theme (see resolvedBasemap).
    $effect(() => {
        const value = basemap
        try {
            localStorage.setItem("lux-basemap", value)
        } catch {
            /* ignore */
        }
    })

    // The year's clock steps in the run's own time step, so every moment it shows is a row the engine computed.
    // untrack: setTimeStep reads the clock itself, which must not make this effect re-run on every tick.
    $effect(() => {
        const stepH =
            results?.timeParameters?.timeStep_h
            ?? data?.timeParameters?.timeStep_h
        untrack(() => setTimeStep(stepH))
    })

    // The header can wrap to two rows on a narrow window, which changes every fixed size below it. This
    // effect only reads the <header> element's own height and writes it (+13px) to --lux-header-gap on
    // <html>; --lux-header-offset derives from that. Without the observer the flat fallback in
    // lux-tokens.css is used. The same observer also decides which logos fit — see the drop-order comment
    // near HEADER_FIT_MARGIN below — so one measurement drives both the height token and the logo decision.
    $effect(() => {
        if (typeof ResizeObserver === "undefined") {
            // No observer, no measurement: fall back to the old behaviour (two rows are allowed) rather than
            // letting a nowrap row run off the screen unmeasured.
            headerWrap = true
            return
        }
        const header = document.querySelector("header")
        if (!header) {
            return
        }
        const apply = () => {
            const height = header.offsetHeight
            if (height > 0) {
                document.documentElement.style.setProperty(
                    "--lux-header-gap",
                    `${height + 13}px`,
                )
            }
            fitHeader(header)
        }
        untrack(() => apply())
        const observer = new ResizeObserver(apply)
        observer.observe(header)
        return () => {
            observer.disconnect()
            document.documentElement.style.removeProperty("--lux-header-gap")
        }
    })

    // The bar is always the full width of the window, so the observer above only ever fires on a RESIZE.
    // What it cannot see is the CONTENT of the row getting wider or narrower on its own: the NL->EN switch
    // makes labels longer, the clock's speed changes its words, and the dataset picker fills in once
    // /datasets answers. This sibling effect re-runs the same fit after any of those, one frame later —
    // by then the new widths are laid out and getBoundingClientRect tells the truth.
    $effect(() => {
        void datasets
        void sunClock.speed
        void langState.current
        if (typeof requestAnimationFrame === "undefined") {
            return
        }
        const frameId = requestAnimationFrame(() => {
            const header = document.querySelector("header")
            if (header) {
                fitHeader(header)
            }
        })
        return () => cancelAnimationFrame(frameId)
    })

    // --- INPUTS. A value reaches the model the moment it is final — a slider on release, a checkbox or dropdown
    // on change (`onSliderCommit`) — and the Calculate band only runs the year. `stagedValues` holds what has
    // not reached the model: a slider while it is dragged. A scenario pick is applied at once as well, and
    // throws away whatever is waiting here, see `onScenarioPick`.
    let stagedValues = $state<Record<string, number>>({}) // sliderId -> value, waiting for the Calculate band
    // The interface's Custom sentinel, or a scenario UUID while `onScenarioPick` applies it. A scenario
    // that could not be applied stays staged, so the Calculate band sends it along with the run.
    let stagedScenario = $state<string | null>(null)
    const staged = $derived(
        Object.keys(stagedValues).length + (stagedScenario ? 1 : 0),
    )

    // What the Calculate button counts, which is NOT `staged`. The button offers itself once something has
    // changed that the on-screen picture hasn't been through a year run with. `staged` can't answer that —
    // it counts edits that haven't reached the model yet, and a released slider reaches it at once
    // (`onSliderCommit` applies it through the cheap no-recompute route and un-stages it in the same
    // breath), so `staged` is back to 0 the instant you let go while the charts still show the old year.
    // This set is the honest one: every edit goes in, and only a completed run empties it. Ids rather than
    // a counter, so dragging the same slider four times still reads "1 change not simulated yet".
    let unrunIds = $state(new Set<string>())
    // After a reload that list starts empty, while the model may still hold a connection that was added or
    // switched on without a year run. The results say so themselves, and that counts as one change.
    const connectionAwaitsRun = $derived(
        (data?.gridConnections ?? []).some(hasNoYearNumbers),
    )
    const unrun = $derived(Math.max(unrunIds.size, connectionAwaitsRun ? 1 : 0))
    /** `id` is a slider id, or SCENARIO_EDIT for a scenario pick — one thing changed, one entry. */
    const SCENARIO_EDIT = "(scenario)"
    function markUnrun(id: string) {
        if (unrunIds.has(id)) {
            return
        }
        const next = new Set(unrunIds)
        next.add(id)
        unrunIds = next
    }

    // The Calculate band is its own module under the header (components/calcbar/), fed `unrun`, `busy` and
    // `runCalculation` directly rather than routed through ResultsPanel. The condition below picks the
    // screens it may appear on: the engine has answered, the first read has landed, and the right rail is
    // showing the results column — every scope of it, a transformer included since issue #149, but not the
    // company portal (which has its own calculate button). Whether it actually shows anything on those
    // screens is the module's own call, off `unrun` and its own states — a "done" state that outlives the
    // last unrun edit needs to survive past when this condition would otherwise take the module down.
    const showCalcBar = $derived(
        !!(
            !error
            && !loading
            && data
            && results
            && !(companyAvailable && rightView === "company")
        ),
    )

    // Track a slider locally while dragging; the engine is only called on release (oncommit), or a drag
    // would restate the model dozens of times.
    function onSliderInput(id: string, value: number) {
        stagedValues = { ...stagedValues, [id]: value }
        markUnrun(id)
    }

    // Every input kind ends here: a slider on release, a checkbox or dropdown on change. The engine applies the
    // value and reports back the resulting standings — nothing here predicts or normalises, the controls take
    // whatever the engine says. That matters for the vehicle mix specifically: moving the electric share
    // makes the source convert vehicles, and which fuel yields (and whether the requested percentage is even
    // reachable — a fleet counts whole vehicles) is the engine's call, not the UI's. The year itself is not
    // recomputed here — that stays behind "Calculate", and until that's pressed the results column keeps
    // showing its last computed picture.
    let commitSeq = 0
    async function onSliderCommit(id: string, value: number) {
        if (!catalog || busy) {
            return
        }
        // The value is about to reach the model, and leave the year behind: applyValues does not recompute.
        // So the button has to stay on offer after the value lands, which is the whole reason `unrunIds`
        // exists next to `stagedValues`. Marked here as well as on input: a checkbox or dropdown only comes
        // through here, and a slider can be moved by keyboard or by a click on the track without a drag.
        markUnrun(id)
        const mine = ++commitSeq
        try {
            const response = await client.applyValuesRequest(
                dataset,
                createValuesRequest({
                    scenarioUUID: null,
                    values: { [id]: value },
                    coopId,
                }),
            )
            if (mine !== commitSeq) {
                return
            } // a later commit already landed; it wins
            showStandings(response)
            // The value is already applied in the model — resending it with the recompute would apply it
            // again, and asking a fleet already at 80.4% for 80% moves it again.
            const rest: Record<string, number> = { ...stagedValues }
            delete rest[id]
            stagedValues = rest
            // A slider can switch connections on/off, and the engine drops a switched-off one from the grid
            // topology — public EV chargers are the visible case (0% shows none, 100% shows all twenty).
            // Re-read the map layer after every edit; /geo is a cheap static read (~16ms), so this is fine
            // per slider.
            client
                .fetchGeo(dataset)
                .then((geoData) => {
                    if (geoData) {
                        geo = geoData
                    }
                })
                .catch(() => {})
        } catch (err) {
            error = errText(err)
        }
    }

    /** Show the engine's own slider standings (`POST /values?recompute=false`) on the rail: the values it
      holds, the ranges that move with the model, and the scenario the session is on. */
    function showStandings(response: ValuesAppliedResponse) {
        sliderValues = {
            ...sliderValues,
            ...Object.fromEntries(response.values.asJsReadonlyMapView()),
        }
        // Ranges derived from model state move with whatever just happened: every business switched to a
        // heat pump is one less candidate for the other heat sliders, so their upper bound drops. Without
        // this the slider could move past what the engine can actually reach.
        const next: Record<string, [number, number]> = {}
        for (const [id, range] of response.ranges.asJsReadonlyMapView()) {
            const bounds = range.asJsReadonlyArrayView()
            next[id] = [bounds[0], bounds[1]]
        }
        sliderRanges = next
        applyScenarioState(response)
    }

    async function runCalculation() {
        if (!catalog || busy) {
            return
        }
        const body: { scenarioUUID?: string; values?: Record<string, number> } =
            {}
        if (stagedScenario && isServedScenario(stagedScenario)) {
            body.scenarioUUID = stagedScenario
        }
        if (Object.keys(stagedValues).length > 0) {
            body.values = stagedValues
        }
        busy = true
        try {
            // An empty body is a deliberate re-run: the values handler recomputes whatever the model holds.
            await runYear(body)
        } catch (err) {
            error = errText(err)
        } finally {
            busy = false
        }
    }

    /** The one POST /values that runs the year, and the reads that follow it. The caller holds `busy`. */
    async function runYear(body: {
        scenarioUUID?: string
        values?: Record<string, number>
    }) {
        const response = await client.postValuesRequest(
            dataset,
            createValuesRequest({
                scenarioUUID: body.scenarioUUID ?? null,
                values: body.values ?? {},
                coopId,
            }),
        )
        data = response
        // Both paths re-read the catalog, not just the scenario path: a manual edit can convert vehicles
        // too (moving the electric slider of a class shifts that class's hydrogen/fossil sliders along
        // with it), and the engine may not hit a requested percentage exactly (a fleet counts whole
        // vehicles). Reading the standings back is the only way to show what the engine actually holds,
        // rather than where the slider was released. The result carries its own `scenario` (e.g. "Custom"
        // after a manual edit), so no separate assignment is needed here.
        const catalogData = await client.fetchCatalog(dataset, coopId)
        catalog = catalogData
        catalogDataset = dataset
        scenarioUUID = catalogData.scenarioUUID ?? null
        sliderRanges = {}
        sliderValues = initSliderValues(catalogData)
        const freshGeo = await client.fetchGeo(dataset).catch(() => null) // scenario presets can turn chargers on/off
        if (freshGeo) {
            geo = freshGeo
        }
        if (body.scenarioUUID) {
            rereadCustomGcSettings()
        }
        stagedValues = {}
        stagedScenario = null
        // The picture on screen has now been through a year run with every edit made so far, so the button
        // has nothing left to offer and takes itself off the screen. Only a COMPLETED run clears this: when the
        // run throws, the caller's catch leaves it standing, which is right — a failed run has simulated nothing.
        unrunIds = new Set()
    }

    // Header height derives from LOGO_H, not fixed padding: the header uses py-0 so the tallest child
    // sets the height, giving 56px of logo + 1px border = 57px (vs 81px with 12px of padding above and
    // below). A header button is 32px and stays centred, keeping (56-32)/2 = 12px of air — so the logo
    // reads flush with the row edge while the buttons keep visible padding. No other measurement in the
    // app depends on this; the ResizeObserver above measures the real header height directly. The Zenmo
    // logo sits beside it under the same rule: equal height, so equal air.
    const LOGO_H = 56

    // LUX is fixed and always shown (left end of the row, not part of `logos`, not part of this drop
    // logic). `logos` (a project's own additional mark(s), default none) and Zenmo share the right end:
    //   1. more than 2 project logos -> Zenmo goes unconditionally, to make room for them;
    //   2. otherwise, the row no longer fits on one line -> Zenmo goes;
    //   3. it still does not fit               -> the project logos go one at a time, LAST index first (so
    //      index 0 is the last thing to go);
    //   4. with a logo gone the buttons CENTRE themselves: there is a growing spacer on EACH side of the
    //      button block, so the free space is always split in two equal halves and nothing keeps pushing
    //      the buttons to one edge;
    //   5. and only if it STILL does not fit with every logo gone may the bar break into two rows —
    //      the old flex-wrap behaviour, kept as the last resort.
    //
    // HOW THE FIT IS MEASURED. Not by "is it overflowing right now": the two spacers always stretch the
    // row to exactly the bar's width, so scrollWidth would never exceed clientWidth and a dropped logo
    // could never come back. Instead every child is measured at its NATURAL width (they are all
    // flex: 0 0 auto, see the style block at the bottom, so they are never squeezed and never grow; the
    // spacers are the one exception and count as zero width, only for their gap) and are added up with
    // the real column gap and padding read off the element. That sum is what one line would cost;
    // comparing it with clientWidth answers the question for a configuration that is NOT on screen —
    // which is exactly what deciding to bring a logo back requires. A hidden logo keeps its last measured
    // width in logoWidths/zenmoW.
    //
    // WHY THE 24 px MARGIN (anti-flap). A logo is dropped as soon as the row overflows, but it is only
    // brought back when there is its own width PLUS 24 px of slack. Without that dead band the two
    // decisions would sit on the same pixel: hiding Zenmo frees exactly Zenmo's width, the row then fits,
    // "it fits, so show it again" puts it back, the row overflows again — and the logo blinks at every
    // sub-pixel wobble of a drag-resize (a re-flowed image, an appearing scrollbar, an integer-rounded
    // width). 24 px turns that knife edge into a band you have to cross deliberately.
    const HEADER_FIT_MARGIN = 24
    // Zenmo's own aspect ratio (public/zenmo-logo.svg is 686.116 x 359.152, ~107px wide at LOGO_H=56) seeds
    // its cost until the first real measurement replaces it. A project logo's aspect ratio isn't known ahead
    // of time (unlike Zenmo's fixed artwork), so its seed is simply LOGO_H — a square guess, also replaced
    // by the first real measurement.
    let zenmoW = 0
    // svelte-ignore state_referenced_locally -- `logos` is a static prop, seeded once
    let logoWidths = logos.map(() => 0)
    // svelte-ignore state_referenced_locally -- `logos` is a static prop, seeded once
    let showLogos = $state<boolean[]>(logos.map(() => true))
    let showZenmo = $state(true)
    let headerWrap = $state(false)

    function fitHeader(el: HTMLElement) {
        if (!el || !el.isConnected) {
            return
        }
        const style = getComputedStyle(el)
        const gap = parseFloat(style.columnGap) || 0
        const padX =
            (parseFloat(style.paddingLeft) || 0)
            + (parseFloat(style.paddingRight) || 0)

        // Everything that is never dropped: the buttons. The
        // two spacers are counted as items (they cost a gap each) but never as width — their width IS the
        // free space, so counting it would make every row look exactly full. They stay in the DOM in the
        // two-row fallback too, collapsed to zero width, so that this sum does not change between the two
        // modes; a sum that jumps by two gaps at the wrap threshold would flip the bar back and forth.
        let fixedW = 0
        let items = 0
        for (const child of el.children) {
            const element = child as HTMLElement
            const role = element.dataset ? element.dataset.headbar : ""
            if (role === "zenmo" || (role && role.startsWith("logo-"))) {
                continue
            }
            if (role !== "spacer") {
                fixedW += element.offsetWidth
            }
            items++
        }
        const logoCosts = logos.map((_logo, i) => {
            const logoElement = el.querySelector(`[data-headbar="logo-${i}"]`)
            const width = (logoElement as HTMLElement | null)?.offsetWidth ?? 0
            // A hidden logo can't cost 0, or the anti-flap check below would always think it fits and show it
            // right back. So: reuse its last known width, or guess LOGO_H (a square) before any real one exists.
            // Reads under 10px are ignored — that's mid-layout noise, not a real width.
            if (width > 10) {
                logoWidths[i] = width
            }
            return (logoWidths[i] || LOGO_H) + gap
        })
        const zenmoEl = el.querySelector('[data-headbar="zenmo"]')
        const zenmoWidth = zenmoEl ? (zenmoEl as HTMLElement).offsetWidth : 0
        if (zenmoWidth > 10) {
            zenmoW = zenmoWidth
        }
        const zenmoCost = (zenmoW || LOGO_H * (686.116 / 359.152)) + gap

        const avail = el.clientWidth
        if (avail <= 0) {
            return
        }
        const bare = padX + fixedW + gap * Math.max(0, items - 1)

        // Priority highest-to-lowest: logos[0..N-1], then Zenmo — each shown only if every higher-priority
        // item is too (mirrors the original "Zenmo shows only once LUX does").
        let need = bare
        let higherShown = true
        const nextLogos = showLogos.slice()
        for (let i = 0; i < logos.length; i++) {
            const cost = need + logoCosts[i]
            const fits = showLogos[i]
                ? cost <= avail
                : cost + HEADER_FIT_MARGIN <= avail
            const shown: boolean = higherShown && fits
            nextLogos[i] = shown
            if (shown) {
                need = cost
            }
            higherShown = shown
        }
        const zenmoNeed = need + zenmoCost
        const zenmoFits = showZenmo
            ? zenmoNeed <= avail
            : zenmoNeed + HEADER_FIT_MARGIN <= avail
        const nextZenmo = higherShown && zenmoFits && logos.length <= 2

        const nextWrap = headerWrap
            ? bare + HEADER_FIT_MARGIN > avail
            : bare > avail

        if (showZenmo !== nextZenmo) {
            showZenmo = nextZenmo
        }
        if (nextLogos.some((v, i) => v !== showLogos[i])) {
            showLogos = nextLogos
        }
        if (headerWrap !== nextWrap) {
            headerWrap = nextWrap
        }
    }

    /** Does the engine actually serve this pick? "Custom" does not come from the catalog and has nothing to
      apply — it only means "the sliders as you left them", which a manual edit already puts the session in. */
    /** The Dutch/English display name of a scenario UUID, from the metadata the catalog serves. */
    function scenarioNameOf(
        scenarioUUID: string | null,
        from: CatalogResponse | null = catalog,
    ) {
        if (!scenarioUUID) {
            return null
        }
        const meta = from?.scenariosArray.find(
            (m) => m.scenarioUUID === scenarioUUID,
        )
        if (!meta) {
            return null
        }
        return langState.current === "en"
            ? meta.scenarioNameEnglish
            : meta.scenarioNameDutch
    }

    function applyScenarioState(source: { scenarioUUID?: string | null }) {
        scenarioUUID = source.scenarioUUID ?? null
    }

    function isServedScenario(scenarioUUID: string | null) {
        return !!catalog?.scenariosArray.some(
            (m) => m.scenarioUUID === scenarioUUID,
        )
    }

    async function onScenarioPick(scenarioUUID: string | null) {
        if (!catalog || busy) {
            return
        }
        // Custom: nothing reaches the engine, and the staged edits it stands for are deliberately KEPT.
        if (!isServedScenario(scenarioUUID)) {
            stagedScenario = scenarioUUID
            return
        }
        // A scenario replaces the model, so edits still waiting for the run belong to the model that is thrown
        // away; they go with it.
        stagedValues = {}
        stagedScenario = scenarioUUID
        markUnrun(SCENARIO_EDIT)
        // The scenario reaches the model and the sliders move to its presets. The year is NOT run: that stays
        // behind the Calculate band, as for every other change. `busy` is held while the model is replaced.
        const datasetId = dataset
        busy = true
        loadingScenario = true
        try {
            // 1. Apply WITHOUT running the year; the answer is where the presets left every slider.
            const standings = await client.applyValuesRequest(
                datasetId,
                createValuesRequest({
                    scenarioUUID: scenarioUUID as string,
                    values: {},
                    coopId: null,
                }),
            )
            if (datasetId !== dataset) {
                // The user switched projects meanwhile. That project's load owns the screen now, and this
                // pick is not one of its scenarios, so nothing of it is shown.
                stagedScenario = null
                return
            }
            showStandings(standings)
            // The scenario is in the model now. Left staged, the next run would apply it a second time.
            stagedScenario = null
            // A scenario switches assets on/off (e.g. a neighbourhood battery), so the map is read again.
            client
                .fetchGeo(datasetId)
                .then((geoData) => {
                    if (geoData && datasetId === dataset) {
                        geo = geoData
                        rereadCustomGcSettings()
                    }
                })
                .catch(() => {})
        } catch (err) {
            error = errText(err)
        } finally {
            busy = false
            loadingScenario = false
        }
    }

    let savingScenario = $state(false)
    let saveScenarioError = $state<LabelKey | null>(null)

    async function onSaveScenario(
        name: string,
        overwrite = false,
    ): Promise<"saved" | "exists" | "failed"> {
        if (!catalog || busy || savingScenario) {
            return "failed"
        }
        const datasetId = dataset
        busy = true
        savingScenario = true
        saveScenarioError = null
        try {
            const response = await client.saveScenario(
                datasetId,
                name,
                overwrite,
            )
            if (datasetId !== dataset || !catalog) {
                return "failed"
            }
            if (!response.saved) {
                if (response.exists) {
                    return "exists"
                }
                saveScenarioError =
                    response.reason === "noUser"
                        ? "controls.saveScenario.noUser"
                        : "controls.saveScenario.failed"
                return "failed"
            }
            // The saved scenario is a new row in the catalogue's scenario list; re-read the catalogue
            // rather than writing the response's list back into the DTO. Slider values, ranges and staged
            // edits are left as they are — saving does not move the model. A failed refresh only leaves the
            // list stale: the save itself succeeded, so it must not be reported as a failure.
            try {
                const freshCatalog = await client.fetchCatalog(
                    datasetId,
                    coopId,
                )
                if (datasetId === dataset) {
                    catalog = freshCatalog
                    catalogDataset = datasetId
                    scenarioUUID = freshCatalog.scenarioUUID ?? null
                }
            } catch {
                // The list stays as it was; the engine did save the scenario.
            }
            stagedScenario = null
            return "saved"
        } catch {
            saveScenarioError = "controls.saveScenario.failed"
            return "failed"
        } finally {
            busy = false
            savingScenario = false
        }
    }
</script>

{#if geo}
    <div
        class="fixed inset-0 z-0"
        data-testid="map-host"
        data-uimode={uiModeState.current}
        data-overlay={mapOverlay}
    >
        <MapView
            {geo}
            {chargers}
            {congestie}
            {storingen}
            {feeders}
            showNet={layerOn.net}
            showChargers={layerOn.chargers}
            showCongestie={layerOn.congestion}
            {congMode}
            showStoringen={layerOn.outages}
            showFeeders={layerOn.feeders}
            {feederLevel}
            {viewDim}
            basemap={resolvedBasemap}
            {dataset}
            onselect={onMapConn}
            onselectnode={onMapNode}
            onbuilding={onMapBuilding}
            onbackground={onMapBackground}
            {overlayPaint}
            selection={mapSelection}
            hub={mapHub}
            drawing={customGcDrawing}
        />
    </div>
{/if}

<AppHeader
    logoHeight={LOGO_H}
    {logos}
    {showLogos}
    {showZenmo}
    {headerWrap}
    {datasets}
    {dims}
    {basemaps}
    bind:dataset
    bind:viewDim
    bind:basemap
    blocked={customGcModeActive}
/>

<!-- The map's own controls, on the map: the building selection top-left beside the scenario rail, and the
     drawer with the layers and the legend at the bottom centre. None has anything to act on without a map,
     or under the portal. -->
{#if geo && !portalOpen}
    <MapDrawer bind:open={mapDrawerOpen}>
        {#snippet layers()}
            <MapLayersControl
                overlay={mapOverlay as MapOverlay}
                {resultsReady}
                {activeOverlayTypes}
                mapLayers={activeMapLayers}
                {layerOn}
                ontoggle={(id: MapLayerId) => (layerOn[id] = !layerOn[id])}
                bind:congMode
                {congestionDirection}
                onselect={selectOverlay}
                ondirection={(d) => (congestionDirection = d)}
            />
        {/snippet}
    </MapDrawer>
    <!-- Only shown when there is no energy hub. While a hub is being put together, the filter panel is the
       member picker, and this button must not close it. Once the hub stands, the map belongs to the hub.
       The button comes back when the hub is closed. -->
    {#if ehubState.phase === "IDLE"}
        <MapFilterButton
            open={filterOpen}
            count={selectionIds.length}
            blocked={customGcModeActive}
            onclick={toggleFilterPanel}
        />
    {/if}
{/if}

<!-- THE CALCULATE-YEAR MODULE (issue #160): the one control that runs the engine, top centre of the
     screen, directly under the menu bar. It is a sibling of the <header> and not a child of <main> on
     purpose - below lg both are in normal flow, so this lands under the bar without any positioning at
     all, and from lg up (where the header is `fixed` and <main> pads itself clear of it) the module
     fixes itself to the same gap. -->
{#if showCalcBar}
    <CalculateBar
        {busy}
        busyNote={loadingScenario ? t("rc.calc.loadingScenario") : undefined}
        staged={unrun}
        blocked={customGcModeActive}
        onrun={runCalculation}
    />
{/if}

<Onboarding open={showIntro} onclose={closeIntro} />

<!-- Exact refusal message from the engine; the map falls back to Default. -->
{#if overlayBlocked}
    <div
        class="pointer-events-auto fixed left-1/2 top-[var(--lux-header-offset)] z-40 w-[min(460px,92vw)] -translate-x-1/2 lux-panel p-3 text-xs"
        role="alert"
        data-testid="overlay-blocked"
    >
        <div class="flex items-start justify-between gap-2">
            <span class="text-text">{overlayBlocked}</span>
            <button
                type="button"
                onclick={() => (overlayBlocked = null)}
                aria-label={t("map.building.close")}
                class="-mr-1 -mt-1 grid h-5 w-5 shrink-0 place-items-center rounded text-faint hover:text-text"
            >
                ✕
            </button>
        </div>
    </div>
{/if}

<!-- No FILTERMODUS banner over the map: the panel's own header already says what mode this is, and the
     banner sat in the middle of the map, over the buildings the mode asks you to click. -->
{#snippet filterPanel(floating: boolean, closable: boolean)}
    <FilterPanel
        menu={filterMenuRows}
        active={activeFilters}
        {pickers}
        {manualMode}
        {selectionIds}
        labelOf={connectionLabel}
        {regions}
        ontoggleregion={(id) => {
            filterRegions = filterRegions.includes(id)
                ? filterRegions.filter((regionId) => regionId !== id)
                : [...filterRegions, id]
            commitFilters([...activeFilters], true)
        }}
        typeCensus={presence.types}
        total={presence.total}
        errorText={filterError}
        promptText={filterPrompt}
        awaitingLoop={awaitingGridLoop}
        {canClearManual}
        {floating}
        {closable}
        onpick={pickFilter}
        onremove={removeFilter}
        onclearall={clearAllFilters}
        ontogglemanual={toggleManualMode}
        onclearmanual={clearManualSelection}
        onthreshold={setThreshold}
        onclose={toggleFilterPanel}
        oncancelloop={cancelGridLoopFilter}
        onpickgc={(id) => {
            selectedGcId = id
            scopeSel = { type: "gc", id }
        }}
    />
{/snippet}

<!-- Putting a hub together is ONE screen: the prompt box with the filter panel that picks its members
     directly underneath, both starting below the top strip (#155). That is the source's own layout —
     `f_startEnergyHubConfiguration` opens `gr_filterInterface` and moves it under the prompt box. The
     picker carries no ✕ there, and the header's filter button is hidden for the same reason: the way out
     is "Energiehub voltooien" or "Annuleer configuratie" on the box above it. -->
{#if ehubState.phase === "SELECTING" && data}
    <FloatingStack testid="ehub-selection-stack">
        <EHubSelectionBanner
            count={selectionIds.length}
            floating={false}
            hasCompany={selectionHasCompany}
            onfinalize={finalizeEnergyHubConfiguration}
            oncancelselection={exitEnergyHub}
            ondismisserror={() => (ehubState.error = null)}
        />
        {#if filterOpen}{@render filterPanel(false, false)}{/if}
    </FloatingStack>
{:else if filterOpen && data}
    {@render filterPanel(true, true)}
{/if}

<!-- The standing hub's signpost: the same corner the selection banner left, now saying the mode is on.
     Passive (pointer-events: none), so it never takes a click off the map — the NFATO pick needs them
     all. Stays up on every type tab, because the hub stands regardless of which sliders are showing. -->
{#if ehubState.phase === "ACTIVE" && data}
    <EHubActiveBanner count={ehubState.members.length} />
{/if}

<!-- The capacity-sharing modal, which only the hub card can open. -->
{#if ehubState.open && data && ehubState.tab === "NFATO"}
    <CapacitySharingModal
        {gcOptions}
        onconfirm={confirmCapacitySharing}
        oncancel={cancelNfato}
    />
{/if}

{#if customGcState.mode}
    <CustomGcBanner onfinish={finishCustomGcPolygon} oncancel={stopDrawing} />
{/if}

<!-- The hub card's body lives here in App so every binding/handler stays in one place; ControlPanel
     receives it as a snippet and knows nothing about the hub itself. -->
{#snippet ehubCard()}
    <!-- "Terug naar hoofdscherm" is the ONE way a finished hub comes down: it takes the hub apart and hands
       the rail back to whatever type's sliders were last shown. Picking another type merely leaves the
       tab — the hub stays up, with its members coloured and its results in the right-hand column (#155).
       "Annuleer configuratie" on the selection box does the same thing from a half-built hub. -->
    <EHubCard
        labelOf={connectionLabel}
        onstart={startEnergyHubConfiguration}
        onreconfigure={reconfigureEnergyHub}
        onexit={() => {
            exitEnergyHub()
            setEHubOpen(false)
        }}
        onfinalize={finalizeEnergyHubConfiguration}
        onaddnfato={openNfatoSettings}
        onremoveall={removeAllCapacitySharing}
        onviewpair={viewContractPair}
        ondismisserror={() => (ehubState.error = null)}
    />
{/snippet}

<!-- Multi-connection building click: address picker (index 0 = building total). -->
{#if buildingSel && showPicker}
    <div
        class="pointer-events-auto fixed left-1/2 top-[var(--lux-header-offset)] z-30 w-[min(340px,92vw)] -translate-x-1/2"
    >
        <GcPicker
            entries={pickerEntries}
            index={buildingSel.index}
            heading={t("map.building.heading")}
            onpick={applyBuildingIndex}
            onclose={clearMapSelection}
        />
    </div>
{/if}

<!-- Manual selection, building with several connections: pick which of them to select. -->
{#if shownManualPick}
    <div class="manual-pick" data-testid="manual-pick">
        <GcPicker
            entries={manualPickEntries}
            picked={shownManualPick.picked}
            heading={t(
                hubSelectionMode
                    ? "ehub.selection.pickHeading"
                    : "map.building.heading",
            )}
            onpick={toggleManualPick}
            onconfirm={confirmManualPick}
            onclose={() => (manualPick = null)}
        />
    </div>
{/if}

<!-- Connection detail (mini card): shown on click when there's no detail panel (panel closed). Otherwise
     the per-scope detail panel on the right is used instead. -->
{#if selectedGc && !scopeSel && !showPicker}
    <div
        class="pointer-events-auto fixed left-1/2 top-[var(--lux-header-offset)] z-30 w-[min(360px,92vw)] -translate-x-1/2 lux-panel p-4"
    >
        <div class="flex items-start justify-between gap-2">
            <div class="min-w-0">
                <div class="text-xs text-faint">{t("common.connection")}</div>
                <div class="break-all font-heading text-sm font-semibold">
                    {selectedGc.name || selectedGc.id}
                </div>
            </div>
            <button
                type="button"
                onclick={() => (selectedGcId = null)}
                aria-label={t("common.close")}
                class="-mr-1 -mt-1 grid h-6 w-6 shrink-0 place-items-center rounded text-faint hover:text-text"
            >
                <svg
                    viewBox="0 0 24 24"
                    width="14"
                    height="14"
                    fill="none"
                    stroke="currentColor"
                    stroke-width="2"
                    stroke-linecap="round"
                    aria-hidden="true"
                >
                    <path d="M6 6l12 12M18 6L6 18" />
                </svg>
            </button>
        </div>
        <div class="mt-3 grid grid-cols-2 gap-x-4 gap-y-3 text-sm">
            <div>
                <div class="text-xs text-faint">{t("common.production")}</div>
                <div class="tabular-nums">
                    {fmtMWh(selectedGc.produced_MWh)}
                    <span class="text-xs text-muted">MWh</span>
                </div>
            </div>
            <div>
                <div class="text-xs text-faint">{t("common.consumption")}</div>
                <div class="tabular-nums">
                    {fmtMWh(selectedGc.consumed_MWh)}
                    <span class="text-xs text-muted">MWh</span>
                </div>
            </div>
            <div>
                <div class="text-xs text-faint">{t("common.import")}</div>
                <div class="tabular-nums">
                    {fmtMWh(selectedGc.import_MWh)}
                    <span class="text-xs text-muted">MWh</span>
                </div>
            </div>
            <div>
                <div class="text-xs text-faint">{t("common.export")}</div>
                <div class="tabular-nums">
                    {fmtMWh(selectedGc.export_MWh)}
                    <span class="text-xs text-muted">MWh</span>
                </div>
            </div>
            <div>
                <div class="text-xs text-faint">{t("common.peakOfftake")}</div>
                <div class="tabular-nums">
                    {fmt1(selectedGc.peakDelivery_kW)}
                    <span class="text-xs text-muted">kW</span>
                </div>
            </div>
            <div>
                <div class="text-xs text-faint">
                    {t("app.readout.peakFeedinShort")}
                </div>
                <div class="tabular-nums">
                    {fmt1(selectedGc.peakFeedin_kW)}
                    <span class="text-xs text-muted">kW</span>
                </div>
            </div>
        </div>
    </div>
{/if}

<!-- Indeterminate progress bar during the first load and any recompute (~10s) -->
{#if loading || busy}
    <div
        class="fixed inset-x-0 top-0 z-40 h-[2px] overflow-hidden bg-accent/15"
        aria-hidden="true"
    >
        <div class="progress-bar h-full bg-accent"></div>
    </div>
{/if}

<!-- Three zones: left rail / map / right rail. Grid layout is in the <style> block below. -->
<!-- `zone-grid--over` while the Bedrijfsportaal is open: <main> is a stacking context (z-20), so the
     portal's own z-index cannot reach past the header (z-30) from inside it however high it is set. The
     portal is a SCREEN and covers the whole window, header included, so the context it lives in has to
     rise with it. -->
<main
    aria-busy={loading || busy}
    class="zone-grid pointer-events-auto relative z-20 space-y-3 px-3 pb-6 lg:pointer-events-none lg:fixed lg:inset-0 lg:space-y-0 lg:p-0"
    class:zone-grid--over={portalOpen}
>
    {#if error}
        <div
            class="pointer-events-auto mx-auto mt-4 w-fit max-w-[92vw] lux-panel p-4 text-center text-danger-fg lg:absolute lg:left-1/2 lg:top-[var(--lux-header-offset)] lg:mt-0 lg:-translate-x-1/2"
        >
            {t("app.error.engine")}
        </div>
    {:else if loading}
        <!-- Skeleton of the real layout, so the dataset looks like it's materializing rather than a blank "Loading…" -->
        <div class="panel-dock panel-left pointer-events-auto w-full">
            <section class="lux-panel p-4">
                <Skeleton h="1.25rem" w="55%" />
                <div class="mt-6 space-y-6">
                    {#each Array(4) as _, i (i)}
                        <div class="space-y-2">
                            <Skeleton h="0.7rem" w="45%" />
                            <Skeleton
                                h="0.5rem"
                                w="100%"
                                rounded="rounded-full"
                            />
                        </div>
                    {/each}
                </div>
            </section>
        </div>
        <div class="panel-dock panel-right pointer-events-auto w-full">
            <div class="space-y-3">
                <section class="lux-panel p-4">
                    <Skeleton h="1.4rem" w="60%" />
                    <div class="mt-3 flex gap-1.5">
                        {#each Array(4) as _, i (i)}<Skeleton
                                h="1.75rem"
                                w="4.5rem"
                            />{/each}
                    </div>
                </section>
                <section class="lux-panel p-4">
                    <div
                        class="grid grid-cols-[repeat(auto-fit,minmax(130px,1fr))] gap-3"
                    >
                        {#each Array(6) as _, i (i)}<Skeleton
                                h="3.75rem"
                                w="100%"
                            />{/each}
                    </div>
                </section>
                <section class="lux-panel p-4">
                    <Skeleton h="11rem" w="100%" />
                </section>
            </div>
        </div>
        <div
            class="pointer-events-none absolute left-1/2 top-[var(--lux-header-offset)] z-10 -translate-x-1/2 rounded-full border border-border bg-surface/90 px-3 py-1 text-xs text-muted backdrop-blur"
        >
            Laden…
            <span class="text-faint">de engine rekent de dataset door</span>
        </div>
    {:else if data}
        <!-- Left panel: interactive controls (floats over the map from lg up, stacks on narrow screens) -->
        <div class="panel-dock panel-left pointer-events-auto relative w-full">
            <!-- In FILTER mode (and EHUBSELECTION, which shares this screen) a blocker intercepts clicks over
           the slider area, with an explanation.
           The blocker sits in THIS wrapper, not in .panel-dock: an absolutely positioned child of a
           scrolling box is laid out against the box's visible area, so `inset: 0` there covered one
           screen height and scrolled away from the rest of the rail (#155). The wrapper is the rail's
           full CONTENT, so `inset: 0` now spans everything there is to cover; the sentence is sticky so
           it stays in view while the content behind it scrolls. -->
            <div class="rail-content" class:lux-blocked={customGcModeActive}>
                {#if filterOpen || ehubState.phase === "SELECTING"}
                    <div
                        class="filter-blocker"
                        data-testid="filter-blocker"
                        aria-hidden="true"
                    >
                        <p>{t("filter.overlay.blockExplanation")}</p>
                    </div>
                {/if}
                {#if catalog}
                    <!-- One rail, whatever it is addressing. While a hub stands `catalog` IS the hub's document: the
             same sliders read over its members (#155), via the hub's `coopId`. `inputTabs` is a
             project's override of the AREA's Electricity page and names ids by hand, so it does not apply
             to a hub whose document may not serve them. -->
                    <ControlPanel
                        {catalog}
                        {scenarioUUID}
                        {sliderRanges}
                        inputTabs={!coopId && catalogDataset === dataset
                            ? inputTabs?.[dataset]
                            : undefined}
                        bind:sliderValues
                        oninput={onSliderInput}
                        oncommit={onSliderCommit}
                        onscenario={onScenarioPick}
                        onsavescenario={onSaveScenario}
                        {savingScenario}
                        {saveScenarioError}
                        ondismisssaveerror={() => (saveScenarioError = null)}
                        {busy}
                        {stagedScenario}
                        onehub={setEHubOpen}
                        ehubOpen={ehubState.open}
                        ehubConfigured={ehubState.phase !== "IDLE"}
                        ehubActive={ehubState.phase === "ACTIVE"}
                        ehubSliderScope={coopId && ehubState.phase === "ACTIVE"
                            ? { members: ehubState.members.length }
                            : null}
                        {ehubCard}
                        ehubTitle={ehubState.phase === "ACTIVE"
                            ? t("ehub.dashboard.title")
                            : t("ehub.panel.title")}
                        onaddcustomgc={startAddCustomGc}
                        onremovecustomgc={startRemoveCustomGc}
                        onremoveallcustomgc={removeAllCustomGc}
                        {hasCustomGcs}
                        {customGcSettings}
                        {customGcDrawing}
                        oncustomgccommit={commitCustomGcValue}
                    />
                {/if}
            </div>
        </div>

        <!-- Right panel: results column. Since the scope migration it draws the area, one connection, one
         building total and — since issue #149 — one transformer, all itself (see `resultsRequest`). The old
         per-scope detail panel went with that last one: it was the only thing still reaching it, and its
         two other branches had been unreachable since the connection and building scopes moved. -->
        <div class="panel-dock panel-right pointer-events-auto w-full">
            <div class="results-content" class:lux-blocked={customGcModeActive}>
                <!-- NO VIEW PICKER. A company connection used to put a two-segment switch (Aansluiting /
               Bedrijfsscherm) above this column, which is a control that says what you are looking at in a
               column whose own scope band already says it. The portal is reached from that band instead —
               "Ga naar het bedrijfsportaal", one line down, on the connection it names. -->
                {#if companyAvailable && rightView === "company"}
                    <!-- `results` is this connection's own ResultsData: `resultsRequest` is already `{kind:'gc', id}`
                 whenever the portal can be open, so its chart board reads what this column would have drawn
                 and nothing is fetched twice. -->
                    <!-- The portal applies each change to the model as it is made and runs the year through
                 `runCalculation`, like the main screen. `unrun` is the one count both screens share, and
                 `onedit` adds the portal's changes to it.

                 LEAVING THE PORTAL KEEPS THE CONNECTION. `onback` used to drop `scopeSel` as well, which
                 threw away the selection on the way out: the results column fell back to the whole area, and
                 the scope band — the connection's name and the way back into its portal — went with it. The
                 way out of the portal is a way back to the connection you were looking at, not a way to
                 deselect it; clicking the map away from it is what deselects. -->
                    <CompanyPanel
                        {dataset}
                        chartSelection={resolvedChartSelection}
                        gcId={scopeSel?.id ?? ""}
                        payload={data}
                        {results}
                        {busy}
                        staged={unrun}
                        onback={() => (rightView = "scope")}
                        onpick={(id) => {
                            selectedGcId = id
                            scopeSel = { type: "gc", id }
                        }}
                        onedit={markUnrun}
                        onrun={runCalculation}
                    />
                {:else if gcAwaitingResults}
                    <section
                        class="lux-panel p-4"
                        data-testid="customgc-no-results"
                    >
                        <div class="font-heading text-sm font-semibold">
                            {t("customgc.results.title")}
                        </div>
                        <p class="mt-2 text-sm text-muted">
                            {tf("customgc.results.body", {
                                name: awaitingGcName,
                                action: t("rc.calc.run"),
                            })}
                        </p>
                    </section>
                {:else if results}
                    <!-- `data` is deliberately NOT the source here: the column reads the typesafe API (see the
                 `results` $effect), which carries its own scope. `staged`/`oncalculate` aren't passed here
                 any more: the Calculate button belongs to what the engine still needs to compute, not to
                 what this column is currently showing, so it's its own module under the header, fed
                 `unrun` and `runCalculation` directly from App — see `showCalcBar` above. `unrun` DOES come
                 here, for a second reason: #213 says on the charts themselves that they are older than the
                 settings on the left, and both statements have to count the same edits. -->
                    <ResultsPanel
                        data={results}
                        busy={busy || resultsPending}
                        chartSelection={resultsChartSelection}
                        {dataset}
                        highlightId={selectedGcId}
                        {unrun}
                        hubCoopId={coopId}
                        hubSelecting={resultsOfHubInMaking}
                        scenarioName={scenarioNameOf(scenarioUUID)}
                        onportal={companyAvailable
                            ? () => (rightView = "company")
                            : undefined}
                    />
                {:else}
                    <!-- The first read is still in flight, or it failed (the reason is in the console). -->
                    <section class="lux-panel p-4">
                        <Skeleton h="11rem" w="100%" />
                    </section>
                {/if}
            </div>
        </div>
    {/if}
</main>

<style>
    /* Indeterminate progress bar (repeats across the full width). */
    .progress-bar {
        width: 35%;
        will-change: transform;
        animation: lux-progress 1.15s ease-in-out infinite;
    }
    @keyframes lux-progress {
        0% {
            transform: translateX(-110%);
        }
        100% {
            transform: translateX(400%);
        }
    }
    @media (prefers-reduced-motion: reduce) {
        .progress-bar {
            animation-duration: 0.01ms;
            width: 100%;
            opacity: 0.6;
        }
    }

    /* Three zones, roughly matching the original's layout: left rail (scenario/types/card), map, right
     rail (results tabs). Things that float OVER the map (notices, panels, the building picker) start at
     --lux-header-offset, which is the rails' own padding-top — plus the Calculate bar's height while that
     bar is on screen; the token lives in lux-tokens.css.

     The map is intentionally NOT a grid column: it's full-bleed behind the whole grid, with both rails
     floating over it — the grid only decides the rails' width via the --lux-rail-* tokens, which
     components that need to clear a rail read as --lux-dock-left-clear / --lux-dock-right-clear. Below
     `lg` everything stacks in document order instead. */
    /* Above the header, but only while the portal is up — see the note on <main>. */
    .zone-grid--over {
        z-index: var(--lux-z-drawer);
    }

    @media (min-width: 1024px) {
        .zone-grid {
            display: grid;
            grid-template-columns: var(--lux-rail-left-w) minmax(0, 1fr) var(
                    --lux-rail-right-w
                );
            grid-template-rows: minmax(0, 1fr);
            grid-template-areas: "rail-left map rail-right";
            column-gap: var(--lux-zone-gap);
            padding: var(--lux-header-gap) var(--lux-zone-gap)
                var(--lux-zone-gap);
        }
        .panel-dock {
            /* relative, not static: the filter blocker inside the left rail positions against this box. */
            position: relative;
            min-height: 0;
            overflow-y: auto;
        }
        .panel-dock.panel-left {
            grid-area: rail-left;
            padding-right: var(--lux-space-1);
        }
        .panel-dock.panel-right {
            grid-area: rail-right;
            padding-left: var(--lux-space-1);
        }
    }
    /* Wide screens give the results rail more width, for a roomier chart canvas, matching the original's
     ~30% right column. */
    @media (min-width: 1700px) {
        .zone-grid {
            grid-template-columns: var(--lux-rail-left-w) minmax(0, 1fr) var(
                    --lux-rail-right-w-wide
                );
        }
    }

    /* Rails scroll without a visible scrollbar — wheel/trackpad/keyboard/drag-select all still work.
     Popovers keep their scrollbar since it's the only hint a list continues. */
    .panel-dock {
        scrollbar-width: none;
    }
    .panel-dock::-webkit-scrollbar {
        display: none;
    }

    /* The rail's own content box — the positioning context the blocker below measures itself against.
     It has to be this and not .panel-dock, which scrolls: see the note at its markup. `min-height` keeps
     the blocker covering the whole rail even when the content is shorter than the window. */
    .rail-content {
        position: relative;
        min-height: 100%;
    }
    @media (min-width: 1024px) {
        .rail-content {
            height: 100%;
        }
    }
    /* The results column scrolls, so its blocked layer needs a box that grows with the content. */
    .results-content {
        position: relative;
        min-height: 100%;
    }

    /* Click-blocker over the scenario/slider area during FILTER mode. `inset: 0` covers the whole rail
     CONTENT (not just the window), so scrolling down stays blocked and blurred. */
    .filter-blocker {
        position: absolute;
        inset: 0;
        z-index: 5;
        display: grid;
        place-items: start center;
        padding: var(--lux-space-4);
        border-radius: var(--lux-radius-md);
        background: color-mix(in srgb, var(--lux-surface) 78%, transparent);
        backdrop-filter: blur(2px);
    }
    /* Sticky, so the explanation stays on screen however far down the rail is scrolled. A sticky inset in
     percent resolves against the SCROLLPORT, so 40% keeps it near the middle of the visible rail — where
     the old `place-items: center` put it on a rail that fitted the window. */
    .filter-blocker p {
        position: sticky;
        top: 40%;
        max-width: 15rem;
        text-align: center;
        font-size: var(--lux-text-xs);
        font-weight: 600;
        line-height: 1.4;
        color: var(--lux-text-muted);
    }

    /* The pop-up that picks connections of one building for the manual selection. On a stacked screen, and
     in a browser that cannot place one box against another, it stands at the top centre like the pop-up for
     looking at a building. */
    .manual-pick {
        position: fixed;
        left: 50%;
        top: var(--lux-header-offset);
        z-index: 30;
        width: min(340px, 92vw);
        transform: translateX(-50%);
        pointer-events: auto;
    }
    /* Beside the rails it stands right of the filter panel, level with its top, and follows that panel when
     it moves. It takes the width the map has left, within limits, so on a small window it lies partly over
     the results. This box is as tall as the filter panel and stays inside the window. The pop-up in it is
     never taller than that: a long list scrolls inside it. Only the pop-up takes clicks. */
    @supports (anchor-name: --lux-filter-panel) {
        @media (min-width: 1024px) {
            .manual-pick {
                position-anchor: --lux-filter-panel;
                left: calc(anchor(right) + var(--lux-space-2));
                right: var(--lux-map-edge-right);
                top: max(anchor(top), var(--lux-map-controls-top));
                bottom: max(anchor(bottom), var(--lux-zone-gap));
                width: auto;
                transform: none;
                pointer-events: none;
            }
            .manual-pick > :global(.gc-picker) {
                min-width: 240px;
                max-width: 340px;
                pointer-events: auto;
            }
        }
    }
</style>
