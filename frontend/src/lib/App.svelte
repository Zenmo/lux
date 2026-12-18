<script lang="ts">
    import { uiRoot } from "./uiRoot"
    import { tick, untrack } from "svelte"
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
    import MessagePopup from "./components/common/MessagePopup.svelte"
    import AppHeader from "./components/header/AppHeader.svelte"
    import { resolveChartSelection, withEnergyHubCharts } from "./results"
    import {
        liveClock,
        setTimeStep,
        setLiveDataset,
        play,
    } from "./map/liveClock.svelte.js"
    import { fmtMWh, fmt1 } from "./format.js"
    import {
        supplyAreaColourSlots,
        type RankedPoint,
        type RankedRing,
    } from "./map/supplyAreaColours"
    import { hiddenDataOf } from "./map/hiddenData"
    import {
        type AssetDataResponse,
        type BuildingSummary,
        type CapacitySharingPostResponse,
        type CustomGcResponse,
        type Dataset,
        type GeoConnection,
        type GeoResponse,
        type GridNodeSummary,
        type HeatGridIds,
        type SupplyAreaIds,
        CapacitySharingRefusalReason as _CapacitySharingRefusalReason,
        HeatSliderIds as _HeatSliderIds,
        LoadWarnings as _LoadWarnings,
    } from "lux-shared"
    import { client, resolveAssetUrl } from "./client.js"
    import { messagePopup } from "./messagePopup.svelte"
    import { downloadEsdl } from "./esdlExport.js"
    import { CustomCoop } from "./customCoop.js"
    import { hasNoYearNumbers } from "./state/results.svelte.js"
    import { TopState } from "./state/topState.svelte.js"
    import { themeState } from "./theme.svelte.js"
    import { t, tf, type LabelKey } from "./i18n/labels"
    import { langState } from "./i18n/lang.svelte"
    import {
        type BuildingOverlayEntry,
        type MapOverlay,
        type OverlayBuilding,
        bucketsFor,
        bucketOf,
        loadedOverlays,
        ordinalOf,
        resolveBuildingOverlays,
        type SupplyAreaLevel,
        SUPPLY_AREA_LEVELS,
        gridImpactBucket,
        type GridImpactDirection,
        HEAT_GRID_LEVELS,
        type HeatGridLevel,
    } from "./overlays"
    import {
        libraryBuildingLayer,
        type BuildingLayer,
        type LegendItem,
    } from "./buildingLayers"
    import {
        isMapLayer,
        resolveMapLayers,
        type CapacityDirection,
        type CapacitySource,
    } from "./mapLayers"
    import { setCoopSelector, setLuxContext } from "./luxContext"
    import {
        resolveOption,
        type LuxRenderOptions,
        type OptionContext,
    } from "./render-options"
    import type { ResultsView } from "./resultsUi"
    import {
        registerMapClickHandler,
        dispatchMapClick,
        uiModeState,
        setUiMode,
    } from "./uimode.svelte"
    import {
        type ActiveFilter,
        type FilterId,
        VALUE_FILTERS,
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
        chartSelection = undefined,
        buildingOverlays = undefined,
        mapLayers = undefined,
        inputTabs = undefined,
        datasetIcons = {},
        esdlExport = false,
        onEndSession = undefined,
    }: LuxRenderOptions & {
        onEndSession?: () => void | Promise<void>
    } = $props()

    initTheme()
    initLang()

    // Dataset picker: a dataset the project gave a glyph is icon-only, with no visible label and no
    // tooltip — the name lives in a screen-reader-only span. One without keeps its name. Selection reads
    // via fill/weight/aria-selected, never colour alone.
    let datasetList = $state<readonly Dataset[]>([])
    const datasets = $derived(
        datasetList.map((entry) => ({
            value: entry.id,
            label: entry.label,
            icon: datasetIcons[entry.id],
            hideLabel: !!datasetIcons[entry.id],
        })),
    )
    const dims = [
        { value: "2d", label: "2D" },
        { value: "3dplus", label: "3D" },
    ]
    // 'kaart' resolves to the theme's dark/light basemap (see resolvedBasemap); the aerial photo is a fixed
    // choice alongside it.
    const BASEMAP_VALUES = ["kaart", "luchtfoto"]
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
                topState.setError("geen datasets")
                loading = false
            }
        })
        .catch((err) => {
            topState.setError(errText(err))
            loading = false
        })
    let viewDim = $state<"2d" | "3dplus">("2d") // '3d' still exists in MapView but has no button — see `dims`
    /** What the picker holds: 'kaart' follows the theme, the aerial photo is fixed. */
    type BasemapChoice = "kaart" | "luchtfoto"
    /** What the map accepts — 'kaart' resolved to the theme's own dark/light. */
    type ResolvedBasemap = "dark" | "light" | "luchtfoto"
    // Basemap: remembered across reloads, otherwise the theme default (dark/light). A saved value the picker
    // no longer offers falls back to it too.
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
    // What the map actually gets: 'kaart' resolves to dark/light by theme; the aerial photo is fixed.
    const resolvedBasemap = $derived<ResolvedBasemap>(
        basemap === "kaart"
            ? themeState.current === "light"
                ? "light"
                : "dark"
            : basemap,
    )
    // The shared scenario from the URL, applied once after the first load.
    let pendingHashApply = hash0.scenario ? { scenario: hash0.scenario } : null
    let geo = $state<GeoResponse | null>(null) // grid topology for the map
    let assetData = $state<AssetDataResponse | null>(null)
    // (`buildings` used to live here: the static BAG footprints from `data/<ds>.buildings.geojson`. WP1
    // retired that layer — the map draws its buildings from `/geo.buildings[]`, and the build year for
    // CUSTOM comes from `/asset-data`. The file is deleted, not just unhooked.)
    let chargers = $state<any>(null) // publieke laadpalen (Open Charge Map), statische laag
    let congestie = $state<any>(null) // grid congestion (national capacity map), feeder-area choropleth
    let congMode = $state<CapacityDirection>("afname") // offtake | feed-in
    let congSource = $state<CapacitySource>("totaal")
    let storingen = $state<any>(null) // grid outages (Liander iStoringen, PC4, rolling 12mo)
    let feeders = $state<any>(null) // feeder areas LV/MV/HV (derived bottom-up from building→transformer links)
    // Which map layers are switched on, by id. One record rather than a flag each, so the strip can toggle a
    // layer it only knows by id. Project layers start switched off.
    let layerOn = $state<Record<string, boolean>>({
        net: true,
        congestion: false,
        chargers: false,
        outages: false,
        feeders: false,
    })
    let feederLevel = $state<"LV" | "MS" | "HV">("LV") // which level to show
    let loading = $state(true)

    // The first time homes are put on a heat network with one of the two heat-network sliders for homes, a
    // pop-up warns that the model has no heat source for it, so its heat shows up as import. It shows once per
    // opened model; opening another model shows it again.
    const HeatSliderIds = _HeatSliderIds.getInstance()
    const HEAT_NETWORK_SLIDERS = [
        HeatSliderIds.HOUSEHOLD_HT_DISTRICT_HEATING,
        HeatSliderIds.HOUSEHOLD_LT_DISTRICT_HEATING,
    ]
    let heatNetworkNoticeShown = false
    function noticeHeatNetwork(values: Readonly<Record<string, number>>) {
        if (heatNetworkNoticeShown) {
            return
        }
        if (HEAT_NETWORK_SLIDERS.some((id) => (values[id] ?? 0) > 0)) {
            heatNetworkNoticeShown = true
            messagePopup.show({ key: "heat.network.noHeatSource" })
        }
    }

    // A problem the engine ran into while loading the model, which it loaded anyway, is told in a pop-up as
    // soon as the model is open.
    const LoadWarnings = _LoadWarnings.getInstance()
    const LOAD_WARNING_TEXT: Readonly<Record<string, LabelKey>> = {
        [LoadWarnings.BAG_API_OFFLINE]: "load.warning.bagOffline",
    }
    function noticeLoadWarnings(warnings: readonly string[]) {
        const key = warnings
            .map((warning) => LOAD_WARNING_TEXT[warning])
            .find((known) => known !== undefined)
        if (key) {
            messagePopup.show({ key })
        }
    }

    const topState: TopState = new TopState({
        getDataset: () => dataset,
        getChartSelection: () => resultsChartSelection,
        onGeoUpdated: (freshGeo) => {
            geo = freshGeo
        },
        onRereadCustomGcSettings: () => {
            rereadCustomGcSettings()
        },
        onValuesApplied: noticeHeatNetwork,
    })

    // What the app is showing, see lib/luxContext.ts. A function, so a reader sees the state of the moment
    // it reads.
    setCoopSelector(topState.scope.selectCoop)
    setLuxContext(() => ({
        dataset,
        scope: topState.scope.luxScope,
        sliderValues: topState.inputTabs.sliderValues,
        results: topState.results.scopedResults,
    }))

    // The project's options, resolved against what is on screen — see `Provider` in render-options.ts.
    // Only the dataset and the scope, so dragging a slider does not rebuild a menu.
    const optionContext = $derived<OptionContext>({
        dataset,
        scope: topState.scope.luxScope,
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
    const offeredMapLayers = $derived(
        resolveMapLayers(resolveOption(mapLayers, optionContext)),
    )
    /** The switched-on layers the map draws through the MapLayer interface. */
    const shownMapLayers = $derived(
        offeredMapLayers
            .filter(isMapLayer)
            .filter((layer) => layerOn[layer.id]),
    )
    /** The control tabs the project offers, for the dataset and selection on screen. */
    const activeInputTabs = $derived(resolveOption(inputTabs, optionContext))

    // Splash screen: shown on every start.
    let showIntro = $state(true)
    function closeIntro() {
        showIntro = false
    }

    /** Anything thrown in a catch clause is `unknown`; the messages the app shows are Error messages. */
    const errText = (err: unknown) =>
        err instanceof Error ? err.message : String(err)

    // The ESDL button on the bar: the model and the results of its simulated year as an ESDL file. Settings changed
    // since the year was last simulated are not in those results, so then a pop-up asks to simulate the year first
    // and nothing is downloaded.
    async function exportEsdl() {
        if (topState.busy) {
            return
        }
        if (topState.unrun > 0 || !topState.results.resultsReady) {
            messagePopup.show({ key: "app.esdlExport.outOfDate" })
            return
        }
        topState.setBusy(true)
        try {
            await downloadEsdl(dataset)
        } catch (err) {
            messagePopup.show({ key: "app.esdlExport.failed", vars: { error: errText(err) } })
        } finally {
            topState.setBusy(false)
        }
    }

    /** The buttons of a building pop-up: one per connection that can be selected, by its name. */
    function connectionEntries(connIds: readonly string[]) {
        const entries = connIds
            .map((id, position) => ({
                id,
                index: position + 1,
                name: String(
                    topState.results.gcRows.get(id)?.name
                        || mapConns.get(id)?.name
                        || id,
                ),
            }))
            // A company whose data is hidden counts in the building's total, but cannot be picked on its own.
            .filter(
                (entry) =>
                    selectableConnIds.has(entry.id)
                    && !hiddenData.connections.has(entry.id),
            )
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
        connectionEntries(topState.scope.buildingSelection?.connIds ?? []),
    )
    /** What a connection is called in a list: a house or a company by its name, any other kind by its id. */
    function connectionLabel(id: string): string {
        const row = topState.results.gcRows.get(id)
        const named =
            row?.type === GC_TYPE_HOUSE || row?.type === GC_TYPE_UTILITY
        return (named && row?.name) || id
    }

    function clearMapSelection() {
        topState.scope.clearMapSelection(ehubState.phase === "IDLE")
    }

    // A building, asset, station or connection whose figures may not be shown is never selected on its own: a
    // click on it selects the whole area, like a click on an empty spot.
    registerMapClickHandler("DEFAULT", (click) => {
        if (
            (click.nodeId && hiddenData.nodes.has(String(click.nodeId)))
            || (click.building && hiddenData.shapes.has(String(click.building.pandid)))
            || (click.gcId && hiddenData.connections.has(String(click.gcId)))
        ) {
            clearMapSelection()
            return
        }
        if (click.nodeId) {
            topState.scope.selectMapNode(click.nodeId)
            return
        }
        if (click.building) {
            topState.scope.selectBuilding(
                {
                    ...click.building,
                    connIds: clickedConnIds(click),
                },
                selectableConnIds,
            )
            return
        }
        if (click.gcId) {
            topState.scope.selectMapConnection(click.gcId)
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
    const presentNodeTypes = $derived(
        new Set((geo?.gridNodesArray ?? []).map((node) => String(node.type))),
    )
    const supplyAreaLevels = $derived(
        SUPPLY_AREA_LEVELS.filter((level) => presentNodeTypes.has(level)),
    )
    const heatGridAreas = $derived.by(() => {
        const all = [...(assetData?.buildingsArray ?? []).map((building) => building.heatGridIds), ...(assetData?.gridNodesArray ?? []).map((node) => node.heatGridIds)]
        const areas = new Map<HeatGridLevel, string[]>()
        for (const level of HEAT_GRID_LEVELS) {
            const key = level.toLowerCase() as Lowercase<HeatGridLevel>
            const ids = new Set<string>()
            for (const heatGridIds of all) {
                const areaId = heatGridIds?.[key]
                if (areaId) {
                    ids.add(areaId)
                }
            }
            areas.set(level, [...ids].sort((idA, idB) => idA.localeCompare(idB, "en", { numeric: true })))
        }
        return areas
    })
    const heatGridLevels = $derived(HEAT_GRID_LEVELS.filter((level) => (heatGridAreas.get(level) ?? []).length > 0))
    const overlayHasNodes = (entry: BuildingOverlayEntry) => {
        if (entry === "GRID_NEIGHBOURS") {
            return presentNodeTypes.has("SUBMV")
        }
        if (entry === "SUPPLY_AREAS") {
            return supplyAreaLevels.length > 0
        }
        if (entry === "HEAT_GRID") {
            return heatGridLevels.length > 0
        }
        return true
    }
    const activeOverlayTypes = $derived.by(() => {
        const asked = resolveBuildingOverlays(
            resolveOption(buildingOverlays, optionContext),
        )
        if (!geo || !asked) {
            return asked
        }
        return asked.filter(overlayHasNodes)
    })
    /** offtake / feed-in / both — the same union MapLayersControl declares. */
    type CongestionDirection = "afname" | "teruglevering" | "beide"
    let congestionDirection = $state<CongestionDirection>("afname")
    let supplyAreaLevel = $state<SupplyAreaLevel>("MVLV")
    let gridImpactDirection = $state<GridImpactDirection>("delivery")
    let heatGridLevel = $state<HeatGridLevel>("ROOT")
    $effect(() => {
        if (heatGridLevels.length > 0 && !heatGridLevels.includes(heatGridLevel)) {
            heatGridLevel = heatGridLevels[0]
        }
    })
    $effect(() => {
        if (
            supplyAreaLevels.length > 0
            && !supplyAreaLevels.includes(supplyAreaLevel)
        ) {
            supplyAreaLevel = supplyAreaLevels.includes("MVLV")
                ? "MVLV"
                : supplyAreaLevels[0]
        }
    })
    // The buttons the picker shows, in project order — one source for both the strip and the guard below.
    const overlaySlots = $derived(loadedOverlays(activeOverlayTypes))
    // Radio semantics (no deselect on re-click); refuses anything the project doesn't serve.
    function selectOverlay(id: string) {
        if (id === mapOverlay) {
            return
        }
        // Guards against picking an overlay this project doesn't serve even via a call that bypasses the
        // strip (shared state, a future shortcut) — there is no button for it either way.
        const slot = overlaySlots.find((offered) => offered.id === id)
        if (!slot || !slot.enabled) {
            return
        }
        // A colouring that needs a simulated year cannot be shown without one: a pop-up says so, and the
        // standard map is chosen instead.
        if (slot.requiresResults && !topState.results.resultsReady) {
            messagePopup.show({ key: "map.overlay.needsYearRun" })
            mapOverlay = "DEFAULT"
            return
        }
        mapOverlay = id
    }
    // A dataset switch — or a catalog that arrives after the first paint with a different overlay list —
    // can make the active overlay invalid. Same fallback, no message.
    $effect(() => {
        const stillValid = overlaySlots.some(
            (slot) =>
                slot.id === mapOverlay
                && slot.enabled
                && (!slot.requiresResults || topState.results.resultsReady),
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
        for (const gisObject of geo?.gisObjectsArray ?? []) {
            if (gisObject.id) {
                buildingToConns.set(
                    String(gisObject.id),
                    gisObject.gridConnectionIdsArray.map(String),
                )
            }
        }
        return buildingToConns
    })
    // The connections the model holds right now. The map is read again after every change, so it knows a
    // connection before the year has been run for it; the results rows above only follow after a run.
    const mapConns = $derived.by(() => {
        const byId = new Map<string, GeoConnection>()
        for (const conn of geo?.connectionsArray ?? []) {
            byId.set(String(conn.id), conn)
        }
        return byId
    })
    // The connections a map click may select: those in the results and those on the map. A scenario or
    // slider that switches a connection on (an electrolyser, say) only reads the map again, so without the
    // map's ids such a connection is drawn but a click on it selects nothing. The map only holds active
    // connections, so one that is switched off still cannot be selected.
    const selectableConnIds = $derived(
        new Set<string>([...topState.results.gcIds, ...mapConns.keys()]),
    )
    /** What the map marks as holding data that is hidden from the user: see lib/map/hiddenData.ts. */
    const hiddenData = $derived(hiddenDataOf(geo))
    const isCustomAsset = (gcId: string | null | undefined) =>
        !!gcId && mapConns.get(gcId)?.custom === true
    const hasCustomGcs = $derived(
        (geo?.connectionsArray ?? []).some((conn) => conn.custom),
    )
    // A grid loop ('netlus') IS an MS ring — a SUBMV node, and nothing else. The GRID_NEIGHBOURS overlay
    // and the loop filter agree on that.
    const MV_RING_TYPE = "SUBMV"
    /** Every MS ring the map draws, in the grid-node structure's own order (once, also with several locations). */
    const ringNodeIds = $derived([
        ...new Set(
            (geo?.gridNodesArray ?? [])
                .filter((node) => node.type === MV_RING_TYPE)
                .map((node) => String(node.id)),
        ),
    ])
    const nodePickerEntries = $derived.by(() => {
        const stationId = topState.scope.selectedStationId
        if (!stationId || uiModeState.current !== "DEFAULT") {
            return []
        }
        return (topState.results.areaData?.gridNodes ?? [])
            .filter(
                (node) =>
                    node.type === MV_RING_TYPE
                    && node.parentId === stationId
                    && !hiddenData.nodes.has(String(node.id)),
            )
            .map((node) => node.id)
            .sort((idA, idB) =>
                idA.localeCompare(idB, "nl", { numeric: true }),
            )
            .map((id, position) => ({ id, name: id, index: position + 1 }))
    })
    const nodePickerIndex = $derived(
        nodePickerEntries.find(
            (entry) => entry.id === topState.scope.selectedNodeId,
        )?.index ?? 0,
    )
    function pickNodeOfStation(index: number) {
        const picked = nodePickerEntries.find((entry) => entry.index === index)
        topState.scope.showNodeOfStation(picked?.id ?? null)
    }
    /** The ring each connection and grid node hangs under, as the server works it out. */
    const gridLoops = $derived.by(() => {
        const ofConnection = new Map<string, string>()
        for (const connection of assetData?.gridConnectionsArray ?? []) {
            if (connection.gridLoopId) {
                ofConnection.set(String(connection.id), connection.gridLoopId)
            }
        }
        const ofNode = new Map<string, string>()
        for (const node of assetData?.gridNodesArray ?? []) {
            if (node.gridLoopId) {
                ofNode.set(String(node.id), node.gridLoopId)
            }
        }
        return { ofConnection, ofNode }
    })
    /** A grid node's MV ring: the node itself if it's SUBMV, otherwise the first SUBMV above it. */
    function ringOfNode(nodeId: string | null) {
        return nodeId ? (gridLoops.ofNode.get(nodeId) ?? null) : null
    }
    /** A connection's MV ring: that of the transformer it hangs from, null when it hangs under none. */
    function ringOfConn(gcId: string) {
        return gridLoops.ofConnection.get(gcId) ?? null
    }
    // A load as a share of the capacity, in the chosen direction (offtake / feed-in / both), as the server
    // works it out for a transformer and for a building.
    function loadOf(
        row: GridNodeSummary | BuildingSummary,
        dir: CongestionDirection,
    ) {
        return dir === "afname"
            ? row.offtakeLoad_fr
            : dir === "teruglevering"
              ? row.feedinLoad_fr
              : row.load_fr
    }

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
    const installedPV = $derived.by(() => {
        const ofConnection = new Map<string, number>()
        for (const connection of assetData?.gridConnectionsArray ?? []) {
            ofConnection.set(
                String(connection.id),
                connection.installedPVPower_kW,
            )
        }
        return { ofConnection }
    })

    const areaColourSlots = (areaRanks: number[], ranks: Record<string, number>, nodeRanks: Record<string, number>) => {
        const rings: RankedRing[] = []
        const members: RankedPoint[] = []
        for (const building of geo?.buildingsArray ?? []) {
            const rank = ranks[String(building.id)]
            if (rank) {
                members.push({ rank, lat: building.lat, lon: building.lon })
            }
        }
        for (const node of geo?.gridNodesArray ?? []) {
            const rank = nodeRanks[String(node.id)]
            if (rank) {
                members.push({ rank, lat: node.lat, lon: node.lon })
            }
        }
        for (const gisObject of geo?.gisObjectsArray ?? []) {
            const rank = gisObject.id ? ranks[gisObject.id] : undefined
            if (!rank) {
                continue
            }
            const ring = gisObject.pointsArray
            if (ring && ring.length > 2) {
                rings.push({ rank, ring })
            } else {
                members.push({ rank, lat: gisObject.lat, lon: gisObject.lon })
            }
        }
        return supplyAreaColourSlots(areaRanks, rings, members)
    }

    // What the map should paint: rank per building (+ per transformer node, + per loose asset under the
    // layers that apply to assets) and which ranks exist. The figures come from the server: the year figures
    // with the results, the rest with what is installed. This block only puts each figure in its class; the
    // class boundaries come from lib/overlays.ts and the colours from lib/map/overlayPalette.ts.
    const overlayPaint = $derived.by(() => {
        // Paint DEFAULT while the chosen colouring is no longer offered, for example right after a dataset
        // switch, until the effect above resets the choice.
        const chosenSlot = overlaySlots.find((slot) => slot.id === mapOverlay)
        const id = chosenSlot ? mapOverlay : "DEFAULT"
        // DEFAULT carries no value, so no ranks: it colours each building by its type.
        if (id === "DEFAULT") {
            const buildingTypes: Record<string, string> = {}
            for (const building of assetData?.buildingsArray ?? []) {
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
        if (chosenSlot && "custom" in chosenSlot) {
            return paintBuildingLayer(chosenSlot.custom)
        }
        const buildingLayer = libraryBuildingLayer(id)
        if (buildingLayer) {
            return paintBuildingLayer(buildingLayer)
        }
        const ranks: Record<string, number> = {},
            ranksInUse = new Set<number>(),
            nodeRanks: Record<string, number> = {}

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
            // No ring => no rank; the map paints it as unknown and the legend counts it there.
            const rankOfRing = (ring: string | null | undefined) =>
                ring ? rankByRing.get(ring) : undefined
            for (const building of assetData?.buildingsArray ?? []) {
                const rank = rankOfRing(building.gridLoopId)
                if (rank) {
                    ranks[String(building.id)] = rank
                }
            }
            // A ring and every transformer under it share the ring's colour, so the whole chain is visible.
            for (const node of geo?.gridNodesArray ?? []) {
                const rank = rankOfRing(ringOfNode(node.id ?? null))
                if (rank) {
                    nodeRanks[String(node.id)] = rank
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
                ringByRank,
            }
        }

        if (id === "SUPPLY_AREAS") {
            const level = supplyAreaLevel
            const key = level.toLowerCase() as Lowercase<SupplyAreaLevel>
            // A grid node with several locations on the map is in /geo once per location, but is one area.
            const areaIds = [
                ...new Set(
                    (geo?.gridNodesArray ?? [])
                        .filter((node) => node.type === level)
                        .map((node) => String(node.id)),
                ),
            ].sort((idA, idB) =>
                idA.localeCompare(idB, "en", { numeric: true }),
            )
            const rankByArea = new Map<string, number>(
                areaIds.map((areaId, index) => [areaId, index + 1]),
            )
            for (const rank of rankByArea.values()) {
                ranksInUse.add(rank)
            }
            const rankOfArea = (ids: SupplyAreaIds | null | undefined) => {
                const areaId = ids?.[key]
                return areaId ? rankByArea.get(areaId) : undefined
            }
            for (const building of assetData?.buildingsArray ?? []) {
                const rank = rankOfArea(building.supplyAreaIds)
                if (rank) {
                    ranks[String(building.id)] = rank
                }
            }
            for (const node of assetData?.gridNodesArray ?? []) {
                const rank = rankOfArea(node.supplyAreaIds)
                if (rank) {
                    nodeRanks[String(node.id)] = rank
                }
            }
            const areaByRank: Record<number, string> = {}
            for (const [areaId, rank] of rankByArea) {
                areaByRank[rank] = areaId
            }
            const colourSlotByRank = areaColourSlots([...rankByArea.values()], ranks, nodeRanks)
            return {
                id,
                ranks,
                rankList: [...ranksInUse],
                nodeRanks,
                areaByRank,
                colourSlotByRank,
                supplyAreaLevel: level,
            }
        }

        const buckets = bucketsFor(id as MapOverlay)
        for (const bucket of buckets) {
            ranksInUse.add(bucket.rank)
        }

        if (id === "CONGESTION") {
            const loadByNode = new Map<string, number | null | undefined>()
            for (const node of topState.results.areaData?.gridNodes ?? []) {
                loadByNode.set(
                    String(node.id),
                    loadOf(node, congestionDirection),
                )
            }
            for (const [nodeId, load] of loadByNode) {
                const bucket = bucketOf(load, buckets)
                if (bucket) {
                    nodeRanks[nodeId] = bucket.rank
                }
            }
            for (const building of topState.results.areaData?.buildings ?? []) {
                const bucket = bucketOf(
                    loadOf(building, congestionDirection),
                    buckets,
                )
                if (bucket) {
                    ranks[String(building.id)] = bucket.rank
                }
            }
            return {
                id,
                ranks,
                rankList: [...ranksInUse],
                nodeRanks,
            }
        }

        // PV_PRODUCTION shows how much PV is installed. The engine adds that up per building and serves it
        // next to the map, so the layer follows the model as it is now and needs no year run.
        if (id === "PV_PRODUCTION") {
            for (const building of assetData?.buildingsArray ?? []) {
                const bucket = bucketOf(building.installedPVPower_kW, buckets)
                if (bucket) {
                    ranks[String(building.id)] = bucket.rank
                }
            }
            return {
                id,
                ranks,
                rankList: [...ranksInUse],
                nodeRanks,
            }
        }

        if (id === "GRID_IMPACT") {
            const delivery = gridImpactDirection === "delivery"
            for (const building of topState.results.areaData?.buildings ?? []) {
                const bucket = gridImpactBucket(delivery ? building.peakDelivery_kW : building.peakFeedin_kW, delivery ? building.originalPeakDelivery_kW : building.originalPeakFeedin_kW)
                if (bucket) {
                    ranks[String(building.id)] = bucket.rank
                }
            }
            return { id, ranks, rankList: [...ranksInUse], nodeRanks }
        }

        if (id === "HEAT_GRID") {
            const level = heatGridLevel
            const key = level.toLowerCase() as Lowercase<HeatGridLevel>
            const areaIds = heatGridAreas.get(level) ?? []
            const rankByArea = new Map<string, number>(areaIds.map((areaId, index) => [areaId, index + 1]))
            for (const rank of rankByArea.values()) {
                ranksInUse.add(rank)
            }
            const rankOfArea = (ids: HeatGridIds | null | undefined) => {
                const areaId = ids?.[key]
                return areaId ? rankByArea.get(areaId) : undefined
            }
            for (const building of assetData?.buildingsArray ?? []) {
                const rank = rankOfArea(building.heatGridIds)
                if (rank) {
                    ranks[String(building.id)] = rank
                }
            }
            for (const node of assetData?.gridNodesArray ?? []) {
                const rank = rankOfArea(node.heatGridIds)
                if (rank) {
                    nodeRanks[String(node.id)] = rank
                }
            }
            const areaByRank: Record<number, string> = {}
            for (const [areaId, rank] of rankByArea) {
                areaByRank[rank] = areaId
            }
            const colourSlotByRank = areaColourSlots([...rankByArea.values()], ranks, nodeRanks)
            return { id, ranks, rankList: [...ranksInUse], nodeRanks, areaByRank, colourSlotByRank, heatGridLevel: level }
        }

        if (id === "HEAT_STRATEGY") {
            for (const building of assetData?.buildingsArray ?? []) {
                const bucket = bucketOf(ordinalOf("HEAT_STRATEGY", building.heatStrategy?.name), buckets)
                if (bucket) {
                    ranks[String(building.id)] = bucket.rank
                }
            }
            return { id, ranks, rankList: [...ranksInUse], nodeRanks }
        }

        if (id === "HEATING_TYPE") {
            for (const building of assetData?.buildingsArray ?? []) {
                const bucket = bucketOf(ordinalOf("HEATING_TYPE", building.heatingType?.name), buckets)
                if (bucket) {
                    ranks[String(building.id)] = bucket.rank
                }
            }
            return { id, ranks, rankList: [...ranksInUse], nodeRanks }
        }

        if (id === "SELF_CONSUMPTION") {
            for (const building of topState.results.areaData?.buildings ?? []) {
                const share = building.selfConsumption_fr
                const bucket = share == null ? buckets[0] : bucketOf(share, buckets)
                if (bucket) {
                    ranks[String(building.id)] = bucket.rank
                }
            }
            return { id, ranks, rankList: [...ranksInUse], nodeRanks }
        }

        // ELECTRICITY_CONSUMPTION: a building's yearly use, in MWh for every project type.
        for (const building of topState.results.areaData?.buildings ?? []) {
            const bucket = bucketOf(building.consumed_MWh, buckets)
            if (bucket) {
                ranks[String(building.id)] = bucket.rank
            }
        }
        return { id, ranks, rankList: [...ranksInUse], nodeRanks }
    })

    /**
     * Ask a building layer what each building looks like. A building whose colour matches a legend row gets
     * that row's rank, as the other layers number their classes, so MapView gives it the row's hatch pattern
     * and counts it. Any other colour is passed on as it is, in `buildingColors`.
     */
    function paintBuildingLayer(layer: BuildingLayer) {
        const consumptionOf = new Map<string, number | null | undefined>()
        for (const building of topState.results.areaData?.buildings ?? []) {
            consumptionOf.set(String(building.id), building.consumed_MWh)
        }
        const buildings: OverlayBuilding[] = (
            assetData?.buildingsArray ?? []
        ).map((building) => ({
            id: String(building.id),
            buildingType: building.buildingType?.name ?? null,
            energyLabel: building.energyLabel?.name ?? null,
            buildYear: building.buildYear ?? null,
            parkingType: building.parkingSpaceType?.name ?? null,
            installedPvPower_kW: building.installedPVPower_kW,
            consumed_MWh: consumptionOf.get(String(building.id)) ?? null,
        }))
        // Compare colours without case or spaces, so "#009E73" in a row matches "#009e73" from visualize.
        const colorKey = (color: string) => color.trim().toLowerCase()
        let legendItems: readonly LegendItem[] = []
        let ranks: Record<string, number> = {}
        let buildingColors: Record<string, string> = {}
        try {
            legendItems = layer.legendItems(buildings)
            const rankByColor = new Map<string, number>()
            legendItems.forEach((item, index) => {
                if (!rankByColor.has(colorKey(item.color))) {
                    rankByColor.set(colorKey(item.color), index + 1)
                }
            })
            for (const building of buildings) {
                const visualization = layer.visualize(building)
                if (visualization?.type !== "color") {
                    continue
                }
                const rank = rankByColor.get(colorKey(visualization.color))
                if (rank) {
                    ranks[building.id] = rank
                } else {
                    buildingColors[building.id] = visualization.color
                }
            }
        } catch (error) {
            console.error(`buildingOverlays: "${layer.id}" failed`, error)
            // Show every building as unknown, so a broken layer can't show believable counts.
            ranks = {}
            buildingColors = {}
        }
        return {
            id: layer.id,
            ranks,
            rankList: legendItems.map((_item, index) => index + 1),
            nodeRanks: {},
            buildingColors,
            buildingLayer: layer,
            legendItems,
        }
    }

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
    // `engineBuildingConns` are defined above, next to `gcRows`.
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
            rows: topState.results.areaData?.gridConnections ?? [],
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
     * A filter that isn't allowed to return zero and does is NOT applied — a pop-up tells the user that it
     * finds nothing and was switched off again. `allowZero` is the one exception: while dragging a threshold,
     * every keystroke would otherwise revert, so the zero stands and the same sentence shows as a small line
     * in the filter panel instead.
     */
    function commitFilters(next: any[], allowZero = false) {
        const res = applyFilters(gcFacts, next, {
            loops: filterLoops,
            manualSelected,
            manualDeselected,
            regions: filterRegions,
        })
        if (res.revertedKey && !allowZero) {
            messagePopup.show({ key: "filter.error.noResults" })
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
    async function pickFilter(id: FilterId, arg?: string) {
        const key = arg ? `${id}:${arg}` : id
        if (activeFilters.some((filter) => activeKey(filter) === key)) {
            return
        }
        const def = filterDef(id)
        const row = await withServerMatches({
            id,
            arg,
            threshold: def.threshold?.initial,
        })
        const base =
            id === "MANUAL_SELECTION"
                ? [...activeFilters]
                : activeFilters.filter(
                      (filter) => filter.id !== "MANUAL_SELECTION",
                  )
        commitFilters([...base, row])
    }
    /**
     * A filter on a year figure asks the server which connections pass it, for its number. Every other
     * filter row comes back as it is.
     */
    async function withServerMatches(
        filter: ActiveFilter,
    ): Promise<ActiveFilter> {
        const valueFilter = VALUE_FILTERS[filter.id]
        if (!valueFilter) {
            return filter
        }
        const answer = await client.fetchFilterMatches(
            dataset,
            valueFilter,
            filter.threshold ?? 0,
        )
        return { ...filter, matchIds: answer.gridConnectionIdsArray }
    }
    // New year results can change who passes a filter on a year figure, so those rows ask again.
    $effect(() => {
        if (topState.results.areaData) {
            untrack(() => void refreshServerMatches())
        }
    })
    async function refreshServerMatches() {
        const rows = activeFilters
        if (!rows.some((filter) => VALUE_FILTERS[filter.id as FilterId])) {
            return
        }
        const next = await Promise.all(rows.map(withServerMatches))
        if (activeFilters === rows) {
            commitFilters(next, true)
        }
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
                        (slot) => slot.id === GRID_LOOP_OVERLAY && slot.enabled,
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
        if (ehubState.phase === "IDLE") {
            topState.scope.clearScopeIfKind("selection")
        }
        dropFilterCoop()
    }
    // The number of the last threshold change, so an older answer that arrives late is dropped.
    let thresholdAsk = 0
    async function setThreshold(key: string, value: number) {
        const current = activeFilters.find(
            (filter) => activeKey(filter) === key,
        )
        if (!current) {
            return
        }
        const ask = ++thresholdAsk
        const row = await withServerMatches({ ...current, threshold: value })
        if (ask !== thresholdAsk) {
            return
        }
        commitFilters(
            activeFilters.map((filter) =>
                activeKey(filter) === key ? row : filter,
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
                topState.results.gcIds.has(id),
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

    function toggleFilterPanel() {
        filterOpen = !filterOpen
        if (filterOpen) {
            clearMapSelection()
            setUiMode("FILTER")
        } else {
            setUiMode("DEFAULT")
            clearAllFilters()
        }
    }

    // The coop the SERVER is holding for the committed selection, and the membership it is over. Plain
    // variables, not $state: the effect below writes them on every selection change and reads them to decide
    // whether anything changed, which as reactive state would re-trigger that same effect.
    let filterCoopId: string | null = null
    let filterCoopIds: string[] = []
    let filterAsks = 0
    let filterGcId: string | null = null
    const customCoop = new CustomCoop(() => dataset)

    /**
     * Make the selection stand on the server and point the results column at it.
     *
     * A coop that STANDS is one the engine keeps current across recomputes, so the column refreshes by
     * naming one id instead of resending the membership.
     */
    function commitFilterCoop(ids: string[], label: string) {
        if (sameIds(filterCoopIds, ids)) {
            // Same members, new label (a threshold moved without changing who is in): only the heading changes.
            topState.scope.selectFilterCoop(label, ids, filterCoopId)
            return
        }
        filterCoopIds = [...ids]
        filterCoopId = null
        const ask = ++filterAsks
        customCoop.configureCustomCoop(ids).then(
            (coopId) => {
                if (ask !== filterAsks) {
                    return
                }
                filterCoopId = coopId
                topState.scope.selectFilterCoop(label, ids, coopId)
            },
            (err) => {
                if (ask !== filterAsks) {
                    return
                }
                console.error("[filter-coop] commit failed", err)
                topState.setError(errText(err))
            },
        )
    }

    /** Selection dropped: the coop goes with it, so a session does not accumulate held coops. */
    function dropFilterCoop() {
        filterCoopId = null
        filterCoopIds = []
        filterAsks++
        topState.scope.clearScopeIfKind("selection")
    }

    // >1 connection selected => an energy co-op over the selection that the server HOLDS (the engine's real
    // collective aggregation, not a sum of peaks); exactly 1 => that connection; 0 => the whole area.
    //
    // A filter scopes the RESULTS only. The rail keeps reading the whole area, because a filter is a way of
    // looking at the model rather than of editing part of it — unlike a hub, which narrows both.
    $effect(() => {
        if (!filterOpen) {
            return
        }
        const ids = selectionIds
        const label = filterSummary
        untrack(() => {
            if (ids.length > 1) {
                filterGcId = null
                commitFilterCoop([...ids], label)
            } else if (ids.length === 1) {
                filterGcId = ids[0]
                topState.scope.selectKnownConnection(ids[0])
                dropFilterCoop()
            } else {
                if (filterGcId !== null && topState.scope.selectedGcId === filterGcId) {
                    topState.scope.selectWholeArea()
                }
                filterGcId = null
                topState.scope.clearScopeIfKind("selection")
                dropFilterCoop()
            }
        })
    })

    // A building with several connections holds a coop of its own on the server while it is selected, as a
    // committed filter does, so its year results and live chart are that coop's. It is the same one coop the server
    // holds for a filter or a hub, so a building asks for it only while neither has it.
    let buildingAsk: number | null = null

    // Follows the highlighted building, so deselecting it and a hub session that freezes it both let the coop go.
    $effect(() => {
        const selected = topState.scope.buildingSelection
        const building = selected && selected.knownIds.length > 1 ? selected : null
        untrack(() => {
            if (!building) {
                topState.scope.forgetBuildingCoop()
                buildingAsk = null
                return
            }
            const coop = building.coop
            if (coop.state !== "asked" || buildingAsk === coop.ask) {
                return
            }
            const ask = coop.ask
            buildingAsk = ask
            if (ehubState.phase === "IDLE" && !filterOpen) {
                customCoop.configureCustomCoop(building.knownIds).then(
                    (coopId) => topState.scope.settleBuildingCoop(ask, coopId),
                    (err) => {
                        if (buildingAsk !== ask) {
                            return
                        }
                        console.error("[building-coop] commit failed", err)
                        topState.scope.settleBuildingCoop(ask, null)
                        topState.setError(errText(err))
                    },
                )
            } else {
                topState.scope.settleBuildingCoop(ask, null)
            }
        })
    })

    let contractAsk: number | null = null

    $effect(() => {
        const pair = topState.scope.contractPair
        untrack(() => {
            if (!pair) {
                contractAsk = null
                return
            }
            const ask = pair.ask
            if (ask === undefined || contractAsk === ask) {
                return
            }
            contractAsk = ask
            customCoop.configureCustomCoop(pair.gridConnectionIds).then(
                (coopId) => topState.scope.settleContractCoop(ask, coopId),
                (err) => {
                    if (contractAsk !== ask) {
                        return
                    }
                    console.error("[contract-coop] commit failed", err)
                    topState.scope.settleContractCoop(ask, null)
                    topState.setError(errText(err))
                },
            )
        })
    })

    $effect(() => {
        if (!topState.scope.customCoopScope && ehubState.phase !== "ACTIVE") {
            untrack(() => customCoop.removeCustomCoop())
        }
    })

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
            if (
                ehubState.phase === "IDLE"
                && !isCustomAsset(topState.scope.selectedGcId)
            ) {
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
        filterOpen = true
        topState.scope.selectWholeArea()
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
            hub = await customCoop.configureEnergyHub(members)
        } catch (err) {
            ehubState.error = {
                key: "ehub.error.request",
                detail: errText(err),
            }
            return
        }
        ehubState.members = members
        ehubState.phase = "ACTIVE"
        dropFilterCoop()
        // The filter panel closes but its state is kept for as long as the hub stands, so reconfiguring the
        // hub reopens on the filters that built it. They are cleared when the hub is closed, in
        // `exitEnergyHub`.
        filterOpen = false
        setUiMode("EHUB")
        topState.scope.selectHubCoop(hub?.coopId ?? null)
        if (hub) {
            await topState.readCatalogForScope(hub.coopId ?? null)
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
        customCoop.removeCustomCoop()
        topState.readCatalogForScope(null).catch(() => {})
        resetCapacitySharingSettings()
        filterOpen = false
        clearAllFilters()
        setUiMode("DEFAULT")
        topState.scope.selectWholeArea()
    }

    // Opens the capacity-sharing modal, pre-filling the receiving connection from an already-selected
    // building, if any.
    function openNfatoSettings() {
        ehubState.tab = "NFATO"
        ehubState.error = null
        if (!ehubState.recievingGC && topState.scope.selectedGcId) {
            ehubState.recievingGC = topState.scope.selectedGcId
        }
        setUiMode("CAPACITY_SHARING_SELECTION")
    }
    // Cancels the modal and resets capacity-sharing state.
    function cancelNfato() {
        resetCapacitySharingSettings()
        setUiMode(ehubState.phase === "ACTIVE" ? "EHUB" : "DEFAULT")
    }

    // The refusals the screen can write in the chosen language, by the engine's code for them.
    const RefusalReason = _CapacitySharingRefusalReason.getInstance()
    const REFUSAL_SENTENCES: Readonly<Record<string, LabelKey>> = {
        [RefusalReason.PICK_TWO]: "ehub.refusal.pickTwo",
        [RefusalReason.CAPACITY_SHARING_DELIVERY]:
            "ehub.refusal.capacitySharingDelivery",
        [RefusalReason.NON_FIRM_ATO_DELIVERY]:
            "ehub.refusal.nonFirmAtoDelivery",
        [RefusalReason.NON_FIRM_ATO_FEEDIN]: "ehub.refusal.nonFirmAtoFeedin",
    }

    /**
     * Maps an engine refusal to a table row. A refusal the screen knows comes with its sentence in the chosen
     * language; any other keeps the engine's literal message as detail.
     */
    function ehubErrorFor(
        refusal: Pick<
            CapacitySharingPostResponse,
            "kind" | "error" | "reason" | "sender" | "requested_kW"
        >,
    ): NonNullable<typeof ehubState.error> {
        const key: LabelKey =
            refusal.kind === "capacity"
                ? "ehub.error.capacity"
                : refusal.kind === "guard"
                  ? "ehub.error.needTwo"
                  : "ehub.error.request"
        const sentenceKey = refusal.reason
            ? REFUSAL_SENTENCES[refusal.reason]
            : undefined
        if (sentenceKey) {
            return {
                key,
                sentence: {
                    key: sentenceKey,
                    // A whole number without thousands separator reads the same in both languages.
                    vars: {
                        sender: refusal.sender ?? "",
                        kW: Math.round(refusal.requested_kW ?? 0),
                    },
                },
            }
        }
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
        topState.setBusy(true)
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
                topState.updateAreaResults(response.results)
                topState.applyScenarioState(response.results)
            }
            resetCapacitySharingSettings()
            setUiMode(ehubState.phase === "ACTIVE" ? "EHUB" : "DEFAULT")
            topState.scope.viewContractPair(
                pair.receiving ?? "",
                pair.sending ?? "",
            )
        } catch (err) {
            ehubState.error = {
                key: "ehub.error.request",
                detail: errText(err),
            }
        } finally {
            ehubState.busy = false
            topState.setBusy(false)
        }
    }

    // Clears every active capacity-sharing contract.
    async function removeAllCapacitySharing() {
        ehubState.busy = true
        topState.setBusy(true)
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
                topState.updateAreaResults(response.results)
                topState.applyScenarioState(response.results)
            }
            topState.scope.clearScopeIfKind("contract")
        } catch (err) {
            ehubState.error = {
                key: "ehub.error.request",
                detail: errText(err),
            }
        } finally {
            ehubState.busy = false
            topState.setBusy(false)
        }
    }

    // First click picks the receiver, second the sender; picking the sender returns the mode to DEFAULT.
    registerMapClickHandler("CAPACITY_SHARING_SELECTION", (click) => {
        const ids = clickedConnIds(click)
        const id =
            ids.find((gcId: string) => topState.results.gcIds.has(gcId)) ?? null
        if (pickCapacitySharingGc(id) === "sending") {
            setUiMode("DEFAULT")
        }
    })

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
        isCustomAsset(topState.scope.selectedGcId)
            && customGcState.settings?.id === topState.scope.selectedGcId
            ? customGcState.settings
            : null,
    )

    // A connection that no year run has covered yet: a new custom one, or one a scenario or a slider switched
    // on. Right after the change it is on the map but not in the results yet; after a reload it has a row in
    // the results, without year numbers.
    const gcAwaitingResults = $derived.by(() => {
        const selectedId = topState.scope.selectedGcId
        if (!selectedId) {
            return false
        }
        const row = (topState.results.areaData?.gridConnections ?? []).find(
            (connection) => connection.id === selectedId,
        )
        if (!row) {
            return mapConns.has(selectedId)
        }
        return hasNoYearNumbers(row)
    })
    const awaitingGcName = $derived(
        customGcSettings?.name
            ?? tf("rc.scope.connection", {
                name:
                    topState.results.gcRows.get(
                        topState.scope.selectedGcId ?? "",
                    )?.name
                    || mapConns.get(topState.scope.selectedGcId ?? "")?.name
                    || topState.scope.selectedGcId
                    || "",
            }),
    )

    async function afterCustomGcChange(
        response: CustomGcResponse,
        unrunId: string,
    ) {
        // The settings of a newly drawn asset wait until that asset is selected (`selectNewCustomGc`). Put in
        // place here, while another drawn asset is still selected, they make that other asset's page go
        // away and come back for a moment.
        if (
            !response.settings
            || response.settings.id === topState.scope.selectedGcId
        ) {
            applyServerState(response)
        }
        topState.applyScenarioState(response)
        topState.markUnrun(unrunId)
        const [freshGeo, freshCatalog] = await Promise.all([
            client.fetchGeo(dataset).catch(() => null),
            client
                .fetchCatalog(dataset, topState.inputTabs.coopId)
                .catch(() => null),
        ])
        if (freshGeo) {
            geo = freshGeo
        }
        if (freshCatalog) {
            topState.applyCatalog(
                freshCatalog,
                dataset,
                topState.inputTabs.coopId,
            )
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
        topState.scope.selectMapConnection(id)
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
        const selectedId = topState.scope.selectedGcId
        if (selectedId && isCustomAsset(selectedId)) {
            loadCustomGcs(selectedId)
        }
    }

    $effect(() => {
        const id = topState.scope.selectedGcId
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

    // A standing hub's members, for MapView's cut: only these stay on the map, even during the NFATO pick.
    const mapHub = $derived(
        ehubState.phase === "ACTIVE"
            ? { pandids: ehubPandIds, gcIds: ehubState.members }
            : null,
    )
    // The hub branches read `phase`, not `open`: a configured hub keeps its members coloured while the
    // rail shows another type's sliders ("the selection coloring should not disappear").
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
                : topState.scope.buildingSelection
                  ? {
                        pandid: topState.scope.buildingSelection.pandid,
                        pandids: [
                            String(topState.scope.buildingSelection.pandid),
                        ],
                        gcIds: topState.scope.buildingSelection.knownIds,
                        activeGcId:
                            topState.scope.buildingSelection.index > 0
                                ? (topState.scope.buildingSelection.connIds[
                                      topState.scope.buildingSelection.index - 1
                                  ] ?? null)
                                : null,
                    }
                  : { pandid: null, pandids: [], gcIds: [], activeGcId: null },
    )
    // What lies below the selected station, as the station's own results name it: the stations under it, and
    // the buildings and asset shapes of the connections they feed. Only in the plain map mode, and only once
    // the results on screen are that station's, since right after a click they still describe the last one.
    const mapDownstream = $derived.by(() => {
        const view: ResultsView | null = topState.results.scopedResults
        const scope = view?.scope
        const selectedNodeId = topState.scope.selectedNodeId
        if (
            uiModeState.current !== "DEFAULT"
            || !selectedNodeId
            || scope?.kind !== "node"
            || scope.id !== selectedNodeId
        ) {
            return null
        }
        const gcIds = (scope.downstreamGridConnectionIds ?? []).map(String)
        const pandIds = new Set<string>()
        for (const id of gcIds) {
            const buildingId = engineBuildingOf.get(id)
            if (buildingId) {
                pandIds.add(buildingId)
            }
        }
        return {
            nodeIds: (scope.downstreamGridNodeIds ?? []).map(String),
            pandIds: [...pandIds],
            gcIds,
        }
    })
    // `gcIds` above is only filled by a building/filter/hub selection. A bare click on a connection only
    // sets `selectedGcId`, which never reached the map — so a clicked solar/wind/battery/charger asset
    // wouldn't light up even though a building would. It rides along separately here so the existing
    // layers (rings, building fill) keep their own source and only the asset dots read it.
    const mapSelection = $derived({
        ...mapSelectionScope,
        nodeId: topState.scope.selectedStationId,
        gcId: topState.scope.selectedGcId,
        downstream: mapDownstream,
    })

    // Whether the results on screen were read while an energy hub was being put together. It is noted per
    // read and kept with those results, so the heading still fits them while the next read is under way.
    let resultsOfHubInMaking = $state(false)
    $effect(() => {
        if (topState.results.scopedResults) {
            resultsOfHubInMaking = untrack(() => hubSelectionMode)
        }
    })

    // Writes dataset + scenario to the URL hash so the current view is shareable. Reads state, writes only
    // history (not state) — so no effect loop. See `parseHash` for why the slider standings stay out of it.
    $effect(() => {
        const datasetId = dataset
        const scenario = topState.scenarioNameOf()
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

    // Load a dataset from the engine (catalog + results).
    async function loadDataset(datasetId: string, cancelled: () => boolean) {
        loading = true
        topState.setError(null)
        heatNetworkNoticeShown = false
        buildingAsk = null
        contractAsk = null
        topState.scope.resetForDataset()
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
        customCoop.removeCustomCoopOf(datasetId)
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
        fetch(resolveAssetUrl(`data/${datasetId}.chargers.geojson`), { cache: "no-store", credentials: "include" })
            .then((response) => (response.ok ? response.json() : null))
            .then((json) => {
                if (!cancelled() && json) {
                    chargers = json
                }
            })
            .catch(() => {})
        // Grid congestion (national capacity map): feeder-area choropleth, static layer.
        fetch(resolveAssetUrl(`data/${datasetId}.congestie.geojson`), { cache: "no-store", credentials: "include" })
            .then((response) => (response.ok ? response.json() : null))
            .then((json) => {
                if (!cancelled() && json) {
                    congestie = json
                }
            })
            .catch(() => {})
        // Grid outages (Liander iStoringen, PC4, rolling 12mo): static layer.
        fetch(resolveAssetUrl(`data/${datasetId}.storingen.geojson`), { cache: "no-store", credentials: "include" })
            .then((response) => (response.ok ? response.json() : null))
            .then((json) => {
                if (!cancelled() && json) {
                    storingen = json
                }
            })
            .catch(() => {})
        // Feeder areas (bottom-up from the building→transformer linkage): static layer, refreshable.
        fetch(resolveAssetUrl(`data/${datasetId}.feeders.geojson`), { cache: "no-store", credentials: "include" })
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
            topState.applyDatasetCatalog(catalogData, datasetId)
            noticeLoadWarnings(catalogData.loadWarningsArray)
            filterCoopId = null
            filterCoopIds = []
            filterAsks++
            topState.applyDatasetResults(initialResults)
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
                    !== topState.scenarioNameOf(
                        catalogData.scenarioUUID ?? null,
                        catalogData,
                    )
            ) {
                // The hash carries the readable NAME; the engine is addressed by UUID, which is assigned per load,
                // so it is resolved against the catalog that was just read rather than stored in the link.
                const picked = catalogData.scenariosArray.find(
                    (scenario) =>
                        scenario.scenarioNameDutch === hashState.scenario
                        || scenario.scenarioNameEnglish === hashState.scenario,
                )
                if (picked) {
                    topState.pickScenario(picked.scenarioUUID)
                }
            }
            play()
        } catch (err) {
            if (!cancelled()) {
                topState.setError(errText(err))
                topState.clearResults()
                topState.clearCatalog()
            }
        } finally {
            if (!cancelled()) {
                loading = false
            }
        }
    }

    // The model this page opened last. Plain, not $state: it must not make the effect below run again.
    let openedDataset: string | null = null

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
        // Switching to another model: the server closes the one left behind, so its memory can be used again.
        if (openedDataset && openedDataset !== datasetId) {
            client.closeSession(openedDataset).catch(() => {})
        }
        openedDataset = datasetId
        let cancelled = false
        setLiveDataset(datasetId)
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
            topState.results.scopedResults?.timeParameters?.timeStep_h
            ?? topState.results.areaData?.timeParameters?.timeStep_h
        untrack(() => setTimeStep(stepH))
    })

    // The header can wrap to two rows on a narrow window, which changes every fixed size below it. This
    // effect only reads the <header> element's own height and writes it (+13px) to --lux-header-gap on
    // the app root; --lux-header-offset derives from that. Without the observer the flat fallback in
    // lux-tokens.css is used. The same observer also decides which logos fit — see the drop-order comment
    // near HEADER_FIT_MARGIN below — so one measurement drives both the height token and the logo decision.
    $effect(() => {
        if (typeof ResizeObserver === "undefined") {
            // No observer, no measurement: fall back to the old behaviour (two rows are allowed) rather than
            // letting a nowrap row run off the screen unmeasured.
            headerWrap = true
            return
        }
        const header = uiRoot().querySelector("header")
        if (!header) {
            return
        }
        const apply = () => {
            const height = header.offsetHeight
            if (height > 0) {
                uiRoot().style.setProperty(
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
            uiRoot().style.removeProperty("--lux-header-gap")
        }
    })

    // A public version of a model switches off the filter and the energy hub, since either could single out a
    // company whose data is hidden, and the header says so. The catalog tells, and only the catalog of the
    // model on screen counts: while another model loads, or after a failed load, there is no public version.
    const isPublicModel = $derived(
        topState.inputTabs.catalogDataset === dataset
            && topState.inputTabs.catalog?.settings.isPublicModel === true,
    )
    // The ESDL button, only where the project switches it on for this model. For the same reason as the filter and the
    // energy hub, a public version has none, nor has a model with companies whose data is hidden: the totals per
    // grid node in the file could single out such a company. The server refuses those too. Like the public version,
    // only the catalog of the model on screen counts, so the button waits while a model loads.
    const esdlExportShown = $derived(
        resolveOption(esdlExport, optionContext) === true
            && !isPublicModel
            && topState.inputTabs.catalogDataset === dataset
            && topState.inputTabs.catalog?.settings.hasHiddenCompanyData !== true,
    )
    // The filter or the energy hub may still be open from the model before. A public version closes them.
    $effect(() => {
        if (!isPublicModel) {
            return
        }
        untrack(() => {
            if (filterOpen) {
                toggleFilterPanel()
            }
            setEHubOpen(false)
        })
    })

    // The bar is always the full width of the window, so the observer above only ever fires on a RESIZE.
    // What it cannot see is the CONTENT of the row getting wider or narrower on its own: the NL->EN switch
    // makes labels longer, the clock's speed changes its words, the dataset picker fills in once
    // /datasets answers, and the public-version warning comes and goes with the model. This sibling effect
    // re-runs the same fit after any of those, one frame later — by then the new widths are laid out and
    // getBoundingClientRect tells the truth.
    $effect(() => {
        void datasets
        void liveClock.speed
        void langState.current
        void isPublicModel
        if (typeof requestAnimationFrame === "undefined") {
            return
        }
        const frameId = requestAnimationFrame(() => {
            const header = uiRoot().querySelector("header")
            if (header) {
                fitHeader(header)
            }
        })
        return () => cancelAnimationFrame(frameId)
    })

    // The Calculate band is its own module under the header (components/calcbar/), fed `unrun`, `busy` and
    // `triggerFullSimulation` directly rather than routed through ResultsPanel. The condition below picks the
    // screens it may appear on: the engine has answered, the first read has landed, and the right rail is
    // showing the results column — every scope of it, a transformer included, but not the
    // company portal (which has its own calculate button). Whether it actually shows anything on those
    // screens is the module's own call, off `unrun` and its own states — a "done" state that outlives the
    // last unrun edit needs to survive past when this condition would otherwise take the module down.
    const showCalcBar = $derived(
        !!(
            !topState.error
            && !loading
            && topState.results.areaData
            && topState.results.scopedResults
            && !topState.scope.portalOpen
        ),
    )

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
</script>

<!-- The frame is the model's window: fixed panels, container queries and --lux-window-w/-h go by its box instead of
     the browser window. The app inside it carries the theme and the language. The UI zoom goes on the app too: the
     zoom level comes from a container query on the frame, and an element can't be styled by a query on its own
     size. -->
<div class="lux-frame">
    <div class="lux-app" data-theme={themeState.current} lang={langState.current}>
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
                    showChargers={layerOn.chargers}
                    showCongestie={layerOn.congestion}
                    {congMode}
                    {congSource}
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
                    {shownMapLayers}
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
            publicModel={isPublicModel}
            onendsession={onEndSession}
            onesdlexport={esdlExportShown ? exportEsdl : undefined}
            busy={topState.busy}
        />

        <!-- The map's own controls, on the map: the building selection top-left beside the scenario rail, and the
             drawer with the layers and the legend at the bottom centre. None has anything to act on without a map,
             or under the portal. -->
        {#if geo && !topState.scope.portalOpen}
            <MapDrawer bind:open={mapDrawerOpen}>
                {#snippet layers()}
                    <MapLayersControl
                        overlay={mapOverlay}
                        {overlaySlots}
                        layers={offeredMapLayers}
                        {layerOn}
                        ontoggle={(id: string) => (layerOn[id] = !layerOn[id])}
                        bind:congMode
                        bind:congSource
                        {congestionDirection}
                        {supplyAreaLevel}
                        {supplyAreaLevels}
                        {gridImpactDirection}
                        {heatGridLevel}
                        {heatGridLevels}
                        onselect={selectOverlay}
                        ondirection={(d) => (congestionDirection = d)}
                        onsupplylevel={(level) => (supplyAreaLevel = level)}
                        ongridimpactdirection={(d) => (gridImpactDirection = d)}
                        onheatgridlevel={(level) => (heatGridLevel = level)}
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
                    blocked={customGcModeActive || isPublicModel}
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
                {dataset}
                busy={topState.busy}
                busyNote={topState.scenario.loadingScenario
                    ? t("rc.calc.loadingScenario")
                    : topState.scenario.savingScenario
                      ? t("controls.saveScenario.busy")
                      : undefined}
                saved={topState.scenario.scenarioSaved}
                staged={topState.unrun}
                blocked={customGcModeActive}
                onrun={topState.triggerFullSimulation}
            />
        {/if}

        <Onboarding open={showIntro} onclose={closeIntro} />

        <!-- The pop-up for a warning or an error: one at a time, closed only with its button. -->
        <MessagePopup />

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
                onpickgc={topState.scope.selectKnownConnection}
            />
        {/snippet}

        <!-- Putting a hub together is ONE screen: the prompt box with the filter panel that picks its members
             directly underneath, both starting below the top strip (#155). That is the source's own layout —
             `f_startEnergyHubConfiguration` opens `gr_filterInterface` and moves it under the prompt box. The
             picker carries no ✕ there, and the header's filter button is hidden for the same reason: the way out
             is "Energiehub voltooien" or "Annuleer configuratie" on the box above it. -->
        {#if ehubState.phase === "SELECTING" && topState.results.areaData}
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
        {:else if filterOpen && topState.results.areaData}
            {@render filterPanel(true, true)}
        {/if}

        <!-- The standing hub's signpost: the same corner the selection banner left, now saying the mode is on.
             Passive (pointer-events: none), so it never takes a click off the map — the NFATO pick needs them
             all. Stays up on every type tab, because the hub stands regardless of which sliders are showing. -->
        {#if ehubState.phase === "ACTIVE" && topState.results.areaData}
            <EHubActiveBanner count={ehubState.members.length} />
        {/if}

        <!-- The capacity-sharing modal, which only the hub card can open. -->
        {#if ehubState.open && topState.results.areaData && ehubState.tab === "NFATO"}
            <CapacitySharingModal
                gcOptions={topState.results.gcOptions}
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
                onviewpair={topState.scope.viewContractPair}
                ondismisserror={() => (ehubState.error = null)}
            />
        {/snippet}

        <!-- Multi-connection building click: address picker (index 0 = building total). -->
        {#if topState.scope.buildingSelection && topState.scope.showPicker}
            <div
                class="pointer-events-auto fixed left-1/2 top-[var(--lux-header-offset)] z-30 w-[min(340px,calc(0.92*var(--lux-window-w)))] -translate-x-1/2"
            >
                <GcPicker
                    entries={pickerEntries}
                    index={topState.scope.buildingSelection.index}
                    heading={t("map.building.heading")}
                    onpick={topState.scope.applyBuildingIndex}
                    onclose={clearMapSelection}
                />
            </div>
        {/if}

        {#if topState.scope.selectedStationId && nodePickerEntries.length}
            <div
                class="pointer-events-auto fixed left-1/2 top-[var(--lux-header-offset)] z-30 w-[min(340px,calc(0.92*var(--lux-window-w)))] -translate-x-1/2"
            >
                <GcPicker
                    entries={nodePickerEntries}
                    index={nodePickerIndex}
                    heading={tf("map.station.heading", {
                        id: topState.scope.selectedStationId,
                    })}
                    hint={t("map.station.pickerHint")}
                    totalName={t("map.station.whole")}
                    onpick={pickNodeOfStation}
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
        {#if topState.scope.selectedGc && topState.scope.luxScope.kind === "model" && !topState.scope.showPicker}
            <div
                class="pointer-events-auto fixed left-1/2 top-[var(--lux-header-offset)] z-30 w-[min(360px,calc(0.92*var(--lux-window-w)))] -translate-x-1/2 lux-panel p-4"
            >
                <div class="flex items-start justify-between gap-2">
                    <div class="min-w-0">
                        <div class="text-xs text-faint">{t("common.connection")}</div>
                        <div class="break-all font-heading text-sm font-semibold">
                            {topState.scope.selectedGc.name
                                || topState.scope.selectedGc.id}
                        </div>
                    </div>
                    <button
                        type="button"
                        onclick={topState.scope.clearSelectedGc}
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
                            {fmtMWh(topState.scope.selectedGc.produced_MWh)}
                            <span class="text-xs text-muted">MWh</span>
                        </div>
                    </div>
                    <div>
                        <div class="text-xs text-faint">{t("common.consumption")}</div>
                        <div class="tabular-nums">
                            {fmtMWh(topState.scope.selectedGc.consumed_MWh)}
                            <span class="text-xs text-muted">MWh</span>
                        </div>
                    </div>
                    <div>
                        <div class="text-xs text-faint">{t("common.import")}</div>
                        <div class="tabular-nums">
                            {fmtMWh(topState.scope.selectedGc.import_MWh)}
                            <span class="text-xs text-muted">MWh</span>
                        </div>
                    </div>
                    <div>
                        <div class="text-xs text-faint">{t("common.export")}</div>
                        <div class="tabular-nums">
                            {fmtMWh(topState.scope.selectedGc.export_MWh)}
                            <span class="text-xs text-muted">MWh</span>
                        </div>
                    </div>
                    <div>
                        <div class="text-xs text-faint">{t("common.peakOfftake")}</div>
                        <div class="tabular-nums">
                            {fmt1(topState.scope.selectedGc.peakDelivery_kW)}
                            <span class="text-xs text-muted">kW</span>
                        </div>
                    </div>
                    <div>
                        <div class="text-xs text-faint">
                            {t("app.readout.peakFeedinShort")}
                        </div>
                        <div class="tabular-nums">
                            {fmt1(topState.scope.selectedGc.peakFeedin_kW)}
                            <span class="text-xs text-muted">kW</span>
                        </div>
                    </div>
                </div>
            </div>
        {/if}

        <!-- Indeterminate progress bar during the first load and any recompute (~10s) -->
        {#if loading || topState.busy}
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
            aria-busy={loading || topState.busy}
            class="zone-grid pointer-events-auto relative z-20 space-y-3 px-3 pb-6 lg:pointer-events-none lg:fixed lg:inset-0 lg:space-y-0 lg:p-0"
            class:zone-grid--over={topState.scope.portalOpen}
        >
            {#if topState.error}
                <div
                    class="pointer-events-auto mx-auto mt-4 w-fit max-w-[calc(0.92*var(--lux-window-w))] lux-panel p-4 text-center text-danger-fg lg:absolute lg:left-1/2 lg:top-[var(--lux-header-offset)] lg:mt-0 lg:-translate-x-1/2"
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
            {:else if topState.results.areaData}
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
                        {#if topState.inputTabs.catalog}
                            <!-- One rail, whatever it is addressing. While a hub stands `catalog` IS the hub's document: the
                     same sliders read over its members (#155), via the hub's `coopId`. `inputTabs` is a
                     project's row of tabs for the AREA and names slider ids by hand, so it does not apply to a
                     hub whose document may not serve them. -->
                            <ControlPanel
                                catalog={topState.inputTabs.catalog}
                                scenarioUUID={topState.scenario.scenarioUUID}
                                sliderRanges={topState.inputTabs.sliderRanges}
                                disabledControls={topState.inputTabs.disabledIds}
                                shownControls={topState.inputTabs.shownById}
                                inputTabs={!topState.inputTabs.coopId
                                && topState.inputTabs.catalogDataset === dataset
                                    ? activeInputTabs
                                    : undefined}
                                sliderValues={topState.inputTabs.sliderValues}
                                oninput={topState.setSliderValue}
                                oncommit={topState.commitAllSliders}
                                onscenario={topState.pickScenario}
                                onsavescenario={topState.saveScenario}
                                savingScenario={topState.scenario.savingScenario}
                                saveScenarioError={topState.scenario.saveScenarioError}
                                ondismisssaveerror={topState.clearSaveScenarioError}
                                busy={topState.busy}
                                stagedScenario={topState.scenario.stagedScenario}
                                onehub={isPublicModel ? undefined : setEHubOpen}
                                ehubOpen={ehubState.open}
                                ehubConfigured={ehubState.phase !== "IDLE"}
                                ehubActive={ehubState.phase === "ACTIVE"}
                                ehubSliderScope={topState.inputTabs.coopId
                                && ehubState.phase === "ACTIVE"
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

                <div class="panel-dock panel-right pointer-events-auto w-full">
                    <div class="results-content" class:lux-blocked={customGcModeActive}>
                        {#if topState.scope.portalOpen}
                            <CompanyPanel
                                {dataset}
                                chartSelection={resolvedChartSelection}
                                gcId={topState.scope.selectedGcId ?? ""}
                                payload={topState.results.areaData}
                                results={topState.results.scopedResults}
                                busy={topState.busy}
                                staged={topState.unrun}
                                onback={topState.scope.closeCompanyPortal}
                                onpick={topState.scope.selectKnownConnection}
                                onedit={topState.markUnrun}
                                onrun={topState.triggerFullSimulation}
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
                        {:else if topState.results.scopedResults}
                            <ResultsPanel
                                results={topState.results}
                                busy={topState.busy}
                                {dataset}
                                highlightId={topState.scope.selectedGcId}
                                unrun={topState.unrun}
                                hubCoopId={topState.inputTabs.coopId}
                                hubSelecting={resultsOfHubInMaking}
                                buildingOf={engineBuildingOf}
                                buildingConns={engineBuildingConns}
                                scenarioName={topState.scenarioNameOf()}
                                onportal={topState.scope.companyAvailable
                                    ? topState.scope.openCompanyPortal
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
    </div>
</div>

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

    @container lux-window (min-width: 1024px) {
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
    @container lux-window (min-width: 1700px) {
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
    @container lux-window (min-width: 1024px) {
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
        width: min(340px, calc(0.92 * var(--lux-window-w)));
        transform: translateX(-50%);
        pointer-events: auto;
    }
    /* Beside the rails it stands right of the filter panel, level with its top, and follows that panel when
     it moves. It takes the width the map has left, within limits, so on a small window it lies partly over
     the results. This box is as tall as the filter panel and stays inside the window. The pop-up in it is
     never taller than that: a long list scrolls inside it. Only the pop-up takes clicks. */
    @supports (anchor-name: --lux-filter-panel) {
        @container lux-window (min-width: 1024px) {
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
