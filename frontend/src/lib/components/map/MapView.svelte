<script lang="ts">
    // Full-screen MapLibre map for the grid + buildings (DESIGN.md §7). A swappable raster basemap
    // (dark/light/PDOK/aerial) with the model drawn on top as GeoJSON — transformer nodes as points, and the
    // MODELLED buildings as real BAG footprints (2D fill / 3D fill-extrusion at 3DBAG height / 3D+ real
    // LoD2.2 roofs). Colours come from the LUX tokens.
    //   geo       = the `GeoResponse` DTO                        (GET /geo)
    //               `buildings[]` HAS CARRIED THE FOOTPRINTS SINCE WP1. Until then they came from a static
    //               file alongside the app (`data/<ds>.buildings.geojson`); now `buildingsFC` builds them
    //               from `geo.buildings[].polygon`, the same ring `gisAreasFC` uses for the assets and with
    //               the same lat/lon swap. One source for WHICH buildings exist, WHERE they are and WHICH
    //               connections sit in them — those three could previously drift apart.
    //   viewDim   = '2d' | '3d' | '3dplus'   (view toggle; 3d/3d+ tilt isometric)
    //               '3d' has had no button since 21 Aug — App only offers 2D and 3dplus. The branch stays
    //               because `3dplus` uses the same extrusion: no longer as a fallback (WP1 left that empty)
    //               but as the CLICK TARGET under the roofs — see `houses-ext` in addLayersOnce
    //   basemap   = 'dark' | 'light' | 'luchtfoto'   (dark/light follow the app theme)
    import { uiRoot } from "../../uiRoot"
    import { onMount, untrack } from "svelte"
    import maplibregl from "maplibre-gl"
    import type {
        ExpressionSpecification,
        FilterSpecification,
        GeoJSONSource,
    } from "maplibre-gl"
    import {
        showRoofs as roofsShow,
        hideRoofs as roofsHide,
        setRoofColors,
        roofHeights,
    } from "../../map/roofs.js"
    import SegmentedControl from "../common/SegmentedControl.svelte"
    import { pause as livePause } from "../../map/liveClock.svelte.js"
    import MapLegend from "../../map/MapLegend.svelte"
    import { zoomScaleAt, zoomScaled } from "../../map/zoomScale"
    import { geometryAreaM2, ringAreaM2 } from "../../map/clickSize"
    import { hiddenDataOf } from "../../map/hiddenData"
    import type {
        LegendGroup,
        MapLegendRow,
    } from "../../map/mapChrome.svelte.js"
    // Map-layer colours: token names only, never hex — see lib/map/overlayPalette.ts.
    import {
        overlayToken,
        overlayLineToken,
        overlayVar,
        overlayOwnLineVar,
        OVERLAY_UNKNOWN_TOKEN,
    } from "../../map/overlayPalette"
    import {
        BUILDING_LINE_TOKEN,
        BUILDING_TYPES,
        BUILDING_TYPE_LABEL_KEYS,
        BUILDING_TYPE_TOKENS,
        OTHER_BUILDING_TOKEN,
        type BuildingType,
    } from "../../map/buildingTypes"
    import {
        ASSET_TYPES,
        ASSET_TYPE_LABEL_KEYS,
        ASSET_TYPE_TOKENS,
        assetConnectionsOf,
        assetLineToken,
        assetObjectsOf,
        hasOwnShape,
    } from "../../map/assetTypes"
    // Reads only from the map-layer registry: class boundaries and their labels, so the legend names exactly
    // the classes the map paints.
    import {
        bucketsFor,
        overlayDef,
        ordinalOf,
        coloursAssets,
        MAP_OVERLAY_TYPES,
        type HeatGridLevel,
        type LayerInfo,
        type MapOverlay,
    } from "../../overlays"
    import type { LegendItem } from "../../buildingLayers"
    import type { InfoText } from "../../chartInfo"
    import { labelText, t, tf, type LabelKey } from "../../i18n/labels"
    import { COLOUR_SLOTS } from "../../map/supplyAreaColours"
    const HEAT_GRID_ROW_KEYS: Readonly<Record<HeatGridLevel, LabelKey>> = {
        ROOT: "map.overlay.heatGrid.row.root",
        TRANSPORT: "map.overlay.heatGrid.row.transport",
        DISTRIBUTION: "map.overlay.heatGrid.row.distribution",
    }
    const HEAT_GRID_MANY_KEYS: Readonly<Record<HeatGridLevel, LabelKey>> = {
        ROOT: "map.overlay.heatGrid.many.root",
        TRANSPORT: "map.overlay.heatGrid.many.transport",
        DISTRIBUTION: "map.overlay.heatGrid.many.distribution",
    }
    import {
        mapLayerInfo,
        type CapacityDirection,
        type CapacitySource,
        type MapLayer,
        type MapLayerContext,
        type MapLayerLegendRow,
    } from "../../mapLayers"
    import { getLuxContextReader, type LuxContext } from "../../luxContext"
    import type { GeoGisObject, GeoResponse } from "lux-shared"

    /** A standing hub's members: the buildings they sit in, and the connection ids themselves. */
    type HubMembers = {
        readonly pandids: readonly string[]
        readonly gcIds: readonly string[]
    }

    let {
        geo = null,
        chargers = null,
        congestie = null,
        storingen = null,
        feeders = null,
        showChargers = false,
        showCongestie = false,
        congMode = "afname",
        congSource = "totaal",
        showStoringen = false,
        showFeeders = false,
        feederLevel = "LV",
        viewDim = "2d",
        basemap = "dark",
        dataset = "",
        onselect = null,
        onselectnode = null,
        onbuilding = null,
        onbackground = null,
        overlayPaint = null,
        shownMapLayers = [],
        selection = null,
        drawing = null,
        hub = null,
    }: {
        /** `/geo` — the geo DTO, plus parsed JSON payloads for the static layers. */
        geo?: GeoResponse | null
        chargers?: any
        congestie?: any
        storingen?: any
        feeders?: any
        showChargers?: boolean
        showCongestie?: boolean
        congMode?: CapacityDirection
        congSource?: CapacitySource
        showStoringen?: boolean
        showFeeders?: boolean
        feederLevel?: "LV" | "MS" | "HV"
        viewDim?: "2d" | "3d" | "3dplus"
        basemap?: "dark" | "light" | "luchtfoto"
        dataset?: string
        onselect?: ((id: string) => void) | null
        onselectnode?: ((id: string) => void) | null
        onbuilding?:
            | ((building: {
                  pandid: string
                  connIds: string[]
                  lngLat: { lng: number; lat: number }
              }) => void)
            | null
        onbackground?: ((point: { lng: number; lat: number }) => void) | null
        /** App's map-layer paint state: `{id, ranks, rankList, nodeRanks?, buildingTypes?}`. */
        overlayPaint?: any
        /** Switched on, in strip order. */
        shownMapLayers?: readonly MapLayer[]
        /** The current map selection, owned by App. */
        selection?: any
        /** What App derives while a custom GC is being drawn. */
        drawing?: any
        /**
         * The standing hub's members, or null. While set, the map shows only these connections
         * (whatever the selection is) and frames them once when the hub lands.
         */
        hub?: HubMembers | null
    } = $props()

    let container: HTMLDivElement
    // The map, alive from the onMount below until the component is destroyed — it is assigned exactly once
    // and never nulled. Declared with a definite-assignment assertion rather than `| null`: a nullable type
    // would need an assertion at ~120 reads, because narrowing does not survive into the nested MapLibre
    // callbacks. The `if (map)` guards the code does keep are runtime belt-and-braces.
    let map!: maplibregl.Map
    let loaded = false

    /** A FeatureCollection built from parsed payloads: MapLibre only needs the shape, and the properties
     *  are payload-driven, so the features stay loose while `type` keeps its literal. */
    type LooseFC = {
        type: "FeatureCollection"
        features: any[]
    }

    /** The click chain marks the DOM event so a background click does not undo a selection hit. The flag is
     *  not part of MapLibre's own event type, so both halves read it through one cast. */
    const markNetHit = (e: { originalEvent: unknown }) => {
        ;(e.originalEvent as { _netHit?: boolean })._netHit = true
    }
    const isNetHit = (e: { originalEvent: unknown }) =>
        !!(e.originalEvent as { _netHit?: boolean })?._netHit

    type LayerClick = (e: any) => void
    const layerClicks = new Map<string, { kind: string; handle: LayerClick }>()
    const onLayerClick = (layer: string, kind: string, handle: LayerClick) => {
        layerClicks.set(layer, { kind, handle })
    }
    const clickSizeOf = (feature: any): number => {
        const own = feature.properties?.clickArea
        return typeof own === "number" ? own : geometryAreaM2(feature.geometry)
    }
    function showCapacityUnder(e: any): void {
        const winner = e.features?.[0]?.layer?.id
        if (!winner || layerClicks.get(winner)?.kind === "overlay" || !map.getLayer("congestie-fill")) {
            return
        }
        const area = map.queryRenderedFeatures(e.point, { layers: ["congestie-fill"] })[0]
        if (area?.properties) {
            selected = { congestie: area.properties }
        } else if (selected?.congestie) {
            selected = null
        }
    }
    function clickSmallest(e: any): string | null {
        const layers = [...layerClicks.entries()]
            .filter(
                ([layer, click]) =>
                    map.getLayer(layer) && layerClickAllowed(click.kind),
            )
            .map(([layer]) => layer)
        if (!layers.length) {
            return null
        }
        let smallest: any = null
        let smallestSize = Infinity
        for (const feature of map.queryRenderedFeatures(e.point, { layers })) {
            const size = clickSizeOf(feature)
            if (size < smallestSize) {
                smallest = feature
                smallestSize = size
            }
        }
        if (!smallest) {
            return null
        }
        e.features = [smallest]
        layerClicks.get(smallest.layer.id)?.handle(e)
        return smallest.layer.id
    }

    /** The GeoJSON source under `id`, typed so `setData` is available. */
    const geojsonSource = (id: string) =>
        map.getSource(id) as GeoJSONSource | undefined

    /** A filter assembled at draw time: which predicates it holds depends on the state. This is the one
     *  place the loose array is brought to the type MapLibre's API declares. */
    const asFilter = (value: any[]): FilterSpecification =>
        value as FilterSpecification
    /** The same for a paint expression. */
    const expr = (value: any[]): ExpressionSpecification =>
        value as ExpressionSpecification

    const currentTheme = () =>
        uiRoot().getAttribute("data-theme") || "dark"

    function tok(name: string, fallback: string) {
        const value = getComputedStyle(uiRoot())
            .getPropertyValue(name)
            .trim()
        return value || fallback
    }

    // Every map layer colour comes from a named palette in lux/dataviz-tokens.css: one definition per ramp,
    // so the map, the read-out card and the legend can't drift apart. MapLibre needs a RESOLVED colour
    // string, not a `var(...)`, so every paint value goes through dv(). The one literal here is the
    // "stylesheet not applied" guard: a neutral grey belonging to no ramp, so a missing token shows up as
    // visibly wrong rather than a plausible-but-false class colour. Palettes stay lazy (functions, not
    // consts) — dv() may only be read after the CSS is applied.
    const DV_GUARD = "#6b7280"
    const dv = (name: string) => tok(name, DV_GUARD)

    // The outline width of the buildings, the parking areas and the loose assets (charging area, solar farm,
    // wind farm, battery). One width, so all these shapes have the same outline in every building layer.
    const SHAPE_LINE_WIDTH = 1.5

    // Basemaps (raster). Dark/light = CARTO no-labels (theme-driven); luchtfoto = PDOK ortho25.
    // The `bg:` literals below stay literal — do not tokenise them. They're matched to the third-party tile
    // imagery, not the LUX palette; a token would flash the wrong colour under luchtfoto while its tiles load.
    // Brightness (raster-brightness-max), saturation and contrast tune each raster so the panels on top keep
    // a clear step against the ground in both themes. Dim a map with brightness alone: opacity stays 1 so the
    // two never stack. `pale` marks the maps with a light background: a thin line needs a deeper colour there.
    const CARTO_KEY = import.meta.env?.VITE_CARTO_KEY
    const cartoTiles = (style: string) =>
        ["a", "b"].map(
            (s) =>
                `https://${s}.basemaps.cartocdn.com/${style}/{z}/{x}/{y}.png?key=${CARTO_KEY}`,
        )
    const BASES = {
        dark: {
            tiles: cartoTiles("dark_nolabels"),
            attr: "© OpenStreetMap © CARTO",
            bg: "#070a0f",
            brightness: 0.64,
            saturation: 0,
            contrast: -0.08,
            pale: false,
        },
        // CARTO Voyager without labels, mostly drained of colour: pale ground, white streets, faint water and parks.
        // A touch less white than a plain light map, so the white panels stand off it.
        light: {
            tiles: cartoTiles("rastertiles/voyager_nolabels"),
            attr: "© OpenStreetMap © CARTO",
            bg: "#f2efe9",
            brightness: 0.98,
            saturation: -0.75,
            contrast: 0,
            pale: true,
        },
        luchtfoto: {
            tiles: [
                "https://service.pdok.nl/hwh/luchtfotorgb/wmts/v1_0/Actueel_ortho25/EPSG:3857/{z}/{x}/{y}.jpeg",
            ],
            attr: t("map.attr.pdokAerial"),
            bg: "#1a1f1c",
            brightness: 0.77,
            saturation: -0.18,
            contrast: 0,
            pale: false,
        },
    }
    const base = (basemapKey: string) =>
        BASES[basemapKey as keyof typeof BASES] || BASES.dark

    // Unknown load = grey (never invent "0 = low load"). One ramp for the whole app (dataviz-tokens.css palette 4).
    const LOAD_TOKENS = {
        onbekend: "--dv-load-unknown",
        laag: "--dv-load-low",
        matig: "--dv-load-mid",
        hoog: "--dv-load-high",
        over: "--dv-load-over",
    }
    // What each type of grid node looks like on the map: its shape and its width in pixels before the zoom
    // scaling, and what the legend calls it. This table is the one place that says which type has which
    // shape. The legend has a row per type, in the order of this table: from low to high voltage. A project
    // can give its grid nodes a shape of their own from the model; the map then draws that shape instead
    // (see nodeFC).
    type NodeShape = "triangle" | "diamond" | "dot"
    /** [engine type, shape, width in px, label key] */
    type NodeKind = [string, NodeShape, number, LabelKey]
    const NODE_KINDS: NodeKind[] = [
        ["LVLV", "triangle", 10, "map.legend.lvlvStation"],
        ["MVLV", "triangle", 13, "map.legend.mvlvStation"],
        ["MVMV", "diamond", 16, "map.legend.mvmvStation"],
        ["HVMV", "diamond", 20, "map.legend.hvmvStation"],
        ["HVHV", "diamond", 24, "map.legend.hvhvStation"],
        // A heat network has many points close together, so they are drawn small.
        ["DISTRIBUTION", "dot", 4, "map.legend.distributionHeatStation"],
        ["TRANSPORT", "dot", 5.3, "map.legend.transportHeatStation"],
        ["ROOT", "dot", 6.7, "map.legend.heatStation"],
    ]
    const nodeKindOf = (type: string | null | undefined) =>
        NODE_KINDS.find((kind) => kind[0] === type)
    // Types with the same shape differ in size on the map. The legend swatch shows that too: its size next
    // to the largest type with the same shape.
    const nodeSwatchSize = ([, shape, width]: NodeKind) =>
        width
        / Math.max(
            ...NODE_KINDS.filter((kind) => kind[1] === shape).map(
                (kind) => kind[2],
            ),
        )
    // A charging station without a shape of its own is drawn by the map as a hexagon: as wide as an MS-LS
    // station, and sized by the zoom in the same way.
    const CHARGER_SYMBOL_WIDTH = 13
    // The outline of a grid node, and of the selected one. They follow the zoom like the shape itself.
    const NODE_LINE_WIDTH = 2
    const NODE_LINE_WIDTH_SEL = 3.5
    // The high-voltage stations have a lighter colour than the other grid nodes, on the map and in the legend.
    // Heat grid nodes use warm orange and amber shades so they stand apart from electricity nodes in both shape and colour.
    const HV_NODE_TYPES = ["HVMV", "HVHV"]
    const HEAT_NODE_TYPES = ["DISTRIBUTION", "TRANSPORT"]
    const HEAT_STATION_TYPES = ["ROOT"]
    // A heat network point is small, and so is its outline: a third of the outline of the other grid nodes.
    const nodeLineWidth = (width: unknown) =>
        zoomScaled([
            "*",
            [
                "match",
                ["get", "type"],
                [...HEAT_NODE_TYPES, ...HEAT_STATION_TYPES],
                1 / 3,
                1,
            ],
            width,
        ])
    const nodeColorToken = (type: string) =>
        HV_NODE_TYPES.includes(type)
            ? "--lux-accent-strong"
            : HEAT_STATION_TYPES.includes(type)
              ? "--dv-node-heat-station"
              : HEAT_NODE_TYPES.includes(type)
                ? "--dv-node-heat"
                : "--lux-accent-fill"
    // Model transformer nodes (engine /geo): type colour, unless a map layer colours them (applyOverlay).
    const gnTypeColor = (): ExpressionSpecification =>
        [
            "match",
            ["get", "type"],
            HV_NODE_TYPES,
            tok("--lux-accent-strong", "#6cc5c9"),
            HEAT_STATION_TYPES,
            dv("--dv-node-heat-station"),
            HEAT_NODE_TYPES,
            dv("--dv-node-heat"),
            tok("--lux-accent-fill", "#007e84"),
        ] as ExpressionSpecification

    // Added with `addLayer(layer, "bottom")`, like the cables.
    let bottomLayerIds: string[] = []
    // Everything above the bottom layers, bottom to top. The choropleth kaartlagen insert themselves before
    // 'houses-fill' rather than being added here; their fills are listed so this still names the lowest
    // shape whichever ground layers a project draws.
    const GROUND_ORDER = [
        "nbh-fill",
        "nbh-sel-fill",
        "nbh-line",
        "parking-fill",
        "parking-line",
        "congestie-fill",
        "storingen-fill",
        "feeders-fill",
        "houses-fill",
        "houses-sel-fill",
        "houses-line",
        "houses-sel",
        "houses-ext",
        "grid-nodes",
        "grid-nodes-line",
    ]
    // Overlay layers bottom to top; the basemap is inserted BELOW the first of these (swap only the 'base'
    // raster, never map.setStyle — that would wipe every GeoJSON layer). The bottom layers lead the list, so
    // a basemap swap re-inserts the raster under them, not over them.
    const firstOverlayId = () =>
        [...bottomLayerIds, ...GROUND_ORDER].find((id) => map.getLayer(id))
    // A MapLayer's "top" layer goes below these.
    const TOP_LAYER_CEILING = ["houses-sel", "houses-ext", "grid-nodes"]
    // The transformers must always stay on top — see `raiseMarkers()`, since other layers are added after
    // them and would otherwise cover them.
    const MARKER_LAYERS = ["grid-nodes", "grid-nodes-line"]

    // Minimal inline style: a flat LUX background so 'load' fires immediately (independent of the network);
    // the raster basemap and layers arrive async on top of it.
    function baseStyle(): maplibregl.StyleSpecification {
        return {
            version: 8,
            sources: {},
            layers: [
                {
                    id: "bg",
                    type: "background",
                    paint: { "background-color": base(basemap).bg },
                },
            ],
        }
    }

    function applyBase(basemapKey: string) {
        if (!map) {
            return
        }
        const spec = base(basemapKey)
        if (map.getLayer("base")) {
            map.removeLayer("base")
        }
        if (map.getSource("base")) {
            map.removeSource("base")
        }
        map.addSource("base", {
            type: "raster",
            tiles: spec.tiles,
            tileSize: 256,
            attribution: spec.attr,
        })
        map.addLayer(
            {
                id: "base",
                type: "raster",
                source: "base",
                // Born with its final paint: setting it afterwards would animate from the defaults (a
                // bright flash on every switch, MapLibre's 300 ms paint transition).
                paint: {
                    "raster-brightness-max": spec.brightness,
                    "raster-saturation": spec.saturation,
                    "raster-contrast": spec.contrast,
                },
            },
            firstOverlayId(),
        )
        if (map.getLayer("bg")) {
            map.setPaintProperty("bg", "background-color", spec.bg)
        }
        notifyBasemapListeners()
        // The building fill follows the map's ground. Untracked, so the basemap effect does not also rerun on
        // every state the overlay paint reads: rerunning it rebuilds the raster.
        untrack(applyOverlayPaint)
    }

    /** The corners of the shape the map gives a grid node or a charging station, as [lon, lat] around its
     *  position. The shape is `width` pixels wide at this zoom, so it is rebuilt whenever the zoom changes. */
    function nodeSymbolRing(
        lat: number,
        lon: number,
        shape: NodeShape | "hexagon",
        width: number,
        zoom: number,
    ) {
        // One pixel in degrees of longitude at this zoom. The map stretches north-south more the further
        // from the equator, so the same pixel is fewer degrees of latitude.
        const lonPerPx = 360 / (512 * 2 ** zoom)
        const latPerPx = lonPerPx * Math.cos((lat * Math.PI) / 180)
        const half = width / 2
        const height = (width * Math.sqrt(3)) / 2
        // Corners as [east, north] in pixels from the position. The triangle has equal sides and points up.
        // The hexagon has equal sides too, with a corner at the top and at the bottom.
        const side = width / Math.sqrt(3)
        const corners =
            shape === "triangle"
                ? [
                      [0, (2 * height) / 3],
                      [half, -height / 3],
                      [-half, -height / 3],
                  ]
                : shape === "hexagon"
                  ? [
                        [0, side],
                        [half, side / 2],
                        [half, -side / 2],
                        [0, -side],
                        [-half, -side / 2],
                        [-half, side / 2],
                    ]
                  : shape === "dot"
                    ? Array.from({ length: 24 }, (_, i) => {
                          const angle = (2 * Math.PI * i) / 24
                          return [half * Math.cos(angle), half * Math.sin(angle)]
                      })
                    : [
                          [0, half],
                          [half, 0],
                          [0, -half],
                          [-half, 0],
                      ]
        return corners.map(([east, north]) => [
            lon + east * lonPerPx,
            lat + north * latPerPx,
        ])
    }
    // GeoJSON sources: transformer nodes + building footprints. The map draws a transformer itself, in the
    // shape of its type and a size that follows the zoom, unless the model gives it a shape of its own.
    function nodeFC(geo: GeoResponse | null): LooseFC {
        const nodeRanks = overlayPaint?.nodeRanks ?? null
        const zoom = map?.getZoom() ?? 13
        const scale = zoomScaleAt(zoom)
        return {
            type: "FeatureCollection",
            // SUBMV nodes don't belong on the map: they sit at the same location as their parent transformer
            // and aren't something you'd click. Only this source skips them; /geo still delivers them, so the
            // rest of the interface (congestion colouring, filters, the grid layer) can still use them.
            features: (geo?.gridNodesArray ?? [])
                .filter((node) => node.type !== "SUBMV")
                .map((node) => {
                    const props: Record<string, any> = {
                        id: node.id,
                        type: node.type ?? "",
                        clickArea: 0,
                    }
                    const rank = nodeRanks?.[String(node.id)]
                    if (rank) {
                        props.ovl = rank
                    }
                    // A shape from the model wins: a project gave its grid nodes their own. A type that is
                    // not in the table is drawn as the second row, a transformer.
                    const own = (node.pointsArray ?? []).map(([lat, lon]) => [
                        lon,
                        lat,
                    ])
                    const [, shape, width] =
                        nodeKindOf(node.type) ?? NODE_KINDS[1]
                    const ring =
                        own.length > 2
                            ? own
                            : nodeSymbolRing(
                                  node.lat,
                                  node.lon,
                                  shape,
                                  width * scale,
                                  zoom,
                              )
                    // Either way it is an open ring; repeating the first corner closes the outline.
                    ring.push(ring[0])
                    return {
                        type: "Feature",
                        geometry: {
                            type: "Polygon",
                            coordinates: [ring],
                        },
                        properties: props,
                    }
                }),
        }
    }
    // No more fallback dot for connections without a footprint (#157). This used to draw a grey dot for
    // every /geo connection that fell outside every BAG footprint, based on the static layer's own
    // `conn_ids` field — but building-to-connection membership comes from the engine
    // (/geo.buildings[].gridConnectionIds), so that dot could claim a connection was footprint-less when
    // the engine actually placed it in a building. The map now follows the engine: what the engine puts in
    // a building is that building on the map, and this layer draws nothing else. The GIS assets (charger,
    // solar farm, wind farm, battery) keep their own fill layers (`gis-assets`, below) and were never part
    // of this fallback.
    // Map layers: App supplies `overlayPaint` = { id, ranks:{pandid->rank}, rankList:[rank…],
    // nodeRanks?:{nodeId->rank} }, plus buildingTypes:{pandid->type} under DEFAULT
    // (lib/map/buildingTypes.ts). Rank is 1..n from lib/overlays.ts; a missing
    // rank means 'unknown' (never silently rank 1). Every rank carries THREE cues — colour, a hatch pattern,
    // and outline width — the colourblind rule: meaning never rides on colour alone.
    const HATCH_KINDS = ["solid", "vertical", "horizontal", "diagonal", "cross"]
    const hatchOf = (rank: number) =>
        HATCH_KINDS[(rank - 1) % HATCH_KINDS.length]
    const overlayActive = () =>
        !!overlayPaint && overlayPaint.id && overlayPaint.id !== "DEFAULT"
    /** Does the chosen layer also colour the loose assets? Then they take a class, like the buildings. */
    const assetsTakeOverlay = () =>
        overlayActive() && coloursAssets(overlayPaint.id)

    // ── THE BUILDINGS THIS MAP DRAWS ────────────────────────────────────────────────────────────────────
    // WHICH buildings exist is an engine question, and `/geo` answers it: the server applies the same
    // `isDrawn` as `/buildings-3d` (a building counts as long as one of its connections is active), so 2D
    // and 3D+ can no longer disagree about the set. One filter remains here: a ring with too few points to
    // be a surface. `/geo` returns `polygon: null` when the WKT was missing or unreadable, and such a
    // building can't be drawn — its connections do still exist, but since #157 nothing draws them either.
    const drawnBuildings = (geo: GeoResponse | null) =>
        (geo?.buildingsArray ?? []).filter(
            (building) => (building.pointsArray?.length ?? 0) > 2,
        )

    // Adds the rank as a feature property; MapLibre can't use feature-state in layout props, so the
    // property travels with the data (162 and 658 features respectively — negligible).
    //
    // `pandid` AND `conn_ids` STILL CARRY THOSE NAMES, but now come from `/geo`: `b.id` is the same BAG
    // building id the geojson carried (`GIS_Building.p_id`), and `b.gridConnectionIds` is
    // `c_containedGridConnections` — the link App has used as its primary source since G3-U5. The NAMES stay
    // because the whole app calls this thing a pandid (selection.pandid, overlayPaint.ranks, GcPicker); only
    // the SOURCE changed. So a pandid the engine spells differently from the old geojson now wins — which
    // was the intention.
    //
    // `/geo` delivers every ring as [[lat, lon], …]; GeoJSON wants [lon, lat]. Exactly the same swap
    // `gisAreasFC` does further down, and for the same reason: it is the loader parser's lat-first order.
    // The rings arrive CLOSED (measured: 162/162 and 658/658), as WKT polygons are supposed to be.
    function buildingsFC(geo: GeoResponse | null): LooseFC {
        const ranks = overlayActive() ? (overlayPaint.ranks ?? {}) : null
        const buildingColors = resolvedBuildingColors()
        const buildingTypes = overlayPaint?.buildingTypes ?? {}
        // `height` = ridge height, taken from the 3D+ response roofs.js already holds (see `roofHeights` there).
        // Only filled while the roofs are up; `houses-ext` filters on it itself with ['has','h'].
        const heights = roofHeights()
        return {
            type: "FeatureCollection",
            features: drawnBuildings(geo).map((building) => {
                const ring = (building.pointsArray ?? []).map(([lat, lon]) => [
                    lon,
                    lat,
                ])
                const props: Record<string, any> = {
                    pandid: String(building.id),
                    conn_ids: building.gridConnectionIdsArray.map(String),
                    clickArea: ringAreaM2(ring),
                }
                if (hidden.shapes.has(String(building.id))) {
                    props.hidden = true
                }
                const rank = ranks?.[String(building.id)]
                if (rank) {
                    props.ovl = rank
                }
                const color = buildingColors[String(building.id)]
                if (color) {
                    props.ovlColor = color
                }
                const buildingType = buildingTypes[String(building.id)]
                if (buildingType) {
                    props.buildingType = buildingType
                }
                const height = heights?.[String(building.id)]
                if (height) {
                    props.h = height
                }
                return {
                    type: "Feature",
                    geometry: {
                        type: "Polygon",
                        coordinates: [ring],
                    },
                    properties: props,
                }
            }),
        }
    }

    // Hatch tiles (8x8) as map images; MapLibre tiles them over the fill itself.
    // NB: addImage rejects a canvas element ("mismatched image size") — it needs ImageData.
    function hatchImage(kind: string) {
        const size = 8
        const canvas = document.createElement("canvas")
        canvas.width = size
        canvas.height = size
        const ctx = canvas.getContext("2d")!
        ctx.clearRect(0, 0, size, size)
        ctx.strokeStyle = dv("--dv-scrim-hatch")
        ctx.lineWidth = 1.4
        ctx.beginPath()
        if (kind === "vertical") {
            ctx.moveTo(2, -1)
            ctx.lineTo(2, size + 1)
            ctx.moveTo(6, -1)
            ctx.lineTo(6, size + 1)
        } else if (kind === "horizontal") {
            ctx.moveTo(-1, 2)
            ctx.lineTo(size + 1, 2)
            ctx.moveTo(-1, 6)
            ctx.lineTo(size + 1, 6)
        } else if (kind === "diagonal") {
            ctx.moveTo(-2, size + 2)
            ctx.lineTo(size + 2, -2)
            ctx.moveTo(-2, 2)
            ctx.lineTo(2, -2)
            ctx.moveTo(size - 2, size + 2)
            ctx.lineTo(size + 2, size - 2)
        } else if (kind === "cross") {
            ctx.moveTo(2, -1)
            ctx.lineTo(2, size + 1)
            ctx.moveTo(6, -1)
            ctx.lineTo(6, size + 1)
            ctx.moveTo(-1, 2)
            ctx.lineTo(size + 1, 2)
            ctx.moveTo(-1, 6)
            ctx.lineTo(size + 1, 6)
        }
        ctx.stroke()
        return ctx.getImageData(0, 0, size, size)
    }
    function addHatchImages() {
        for (const kind of HATCH_KINDS) {
            const id = `lux-hatch-${kind}`
            if (kind === "solid" || map.hasImage(id)) {
                continue
            }
            try {
                map.addImage(id, hatchImage(kind), { pixelRatio: 1 })
            } catch (error) {
                console.warn("hatch image failed", kind, error)
            }
        }
    }
    // ['match', ['get','ovl'], 1, colour1, ...] with an explicit 'unknown' colour as fallback.
    // One token for "no value for this object" (dataviz palette 8).
    const overlayUnknown = () => dv(OVERLAY_UNKNOWN_TOKEN)
    // A map-layer class's colour comes from the style guide, not the data. App supplies WHICH ranks exist
    // (a data question — how many loops, how many filled classes); overlayPalette.ts supplies what colours
    // them. App sends the ranks as a plain list, so there's no colour value anywhere that nothing reads.
    const colourSlotOf = (rank: number): number =>
        Number(overlayPaint?.colourSlotByRank?.[rank] ?? rank)
    /**
     * Turn a project's CSS colour into one MapLibre can draw. MapLibre can't read `var(--token)`, so let the
     * browser work out the colour on a hidden element and hand over the result.
     */
    function resolveCssColor(color: string): string {
        if (!CSS.supports("color", color)) {
            console.error(`buildingOverlays: "${color}" is not a CSS colour`)
            return overlayUnknown()
        }
        // An undefined `var(--token)` comes out as the inherited text colour, which looks like a real class.
        const token = /^var\(\s*(--[\w-]+)\s*\)$/.exec(color)?.[1]
        if (token && !tok(token, "")) {
            console.error(`buildingOverlays: ${token} is not defined`)
            return overlayUnknown()
        }
        const probe = document.createElement("span")
        probe.style.display = "none"
        probe.style.color = color
        uiRoot().append(probe)
        const resolved = getComputedStyle(probe).color
        probe.remove()
        return resolved || overlayUnknown()
    }
    /** The fill colour of one class of the chosen layer, ready for MapLibre. */
    function overlayClassColor(rank: number): string {
        const legendItems: readonly LegendItem[] | undefined =
            overlayPaint?.legendItems
        if (legendItems) {
            const color = legendItems[rank - 1]?.color
            return color ? resolveCssColor(color) : overlayUnknown()
        }
        return dv(overlayToken(overlayPaint.id, colourSlotOf(rank)))
    }
    /** The outline colour of one class. A building layer's row without an outline of its own takes its fill. */
    function overlayClassLineColor(rank: number): string {
        if (overlayPaint?.legendItems) {
            const outline = (overlayPaint.legendItems as readonly LegendItem[])[rank - 1]?.outline
            return outline ? resolveCssColor(outline) : overlayClassColor(rank)
        }
        return dv(overlayLineToken(overlayPaint.id, colourSlotOf(rank)))
    }
    /**
     * The buildings a building layer coloured outside its legend rows, ready for MapLibre. Resolve each
     * colour once: a smooth scale often repeats a colour, and every resolve touches the page.
     */
    function resolvedBuildingColors(): Record<string, string> {
        const resolved: Record<string, string> = {}
        if (!overlayActive()) {
            return resolved
        }
        const cache = new Map<string, string>()
        for (const [pandid, color] of Object.entries(
            (overlayPaint.buildingColors ?? {}) as Record<string, string>,
        )) {
            let resolvedColor = cache.get(color)
            if (resolvedColor === undefined) {
                resolvedColor = resolveCssColor(color)
                cache.set(color, resolvedColor)
            }
            resolved[pandid] = resolvedColor
        }
        return resolved
    }
    /** A building's own colour when it has one, else the colour of its class. */
    const withBuildingColor = (
        classColor: ExpressionSpecification | string,
    ): ExpressionSpecification =>
        [
            "case",
            ["has", "ovlColor"],
            ["to-color", ["get", "ovlColor"]],
            classColor,
        ] as ExpressionSpecification
    const ovlColors = () => {
        const out: Record<string, string> = {}
        for (const rank of overlayPaint?.rankList ?? []) {
            out[rank] = overlayClassColor(Number(rank))
        }
        return out
    }
    // The outline of a class is its fill colour, unless the class has a line colour of its own.
    const ovlLineColors = () => {
        const out: Record<string, string> = {}
        for (const rank of overlayPaint?.rankList ?? []) {
            out[rank] = overlayClassLineColor(Number(rank))
        }
        return out
    }
    // DEFAULT's building colours: one shade per building type, matched on the `buildingType` property.
    const buildingTypeColor = (): ExpressionSpecification => {
        const expr: any[] = ["match", ["get", "buildingType"]]
        for (const type of BUILDING_TYPES) {
            expr.push(type, dv(BUILDING_TYPE_TOKENS[type]))
        }
        expr.push(dv(OTHER_BUILDING_TOKEN))
        return expr as ExpressionSpecification
    }
    // DEFAULT's building fill opacity per zoom level. A pale map gets a stronger fill: any thinner and the
    // pale ground washes through, so the blues turn grey. The dark map and the aerial photo get the thinner
    // one. The legend's building-type swatches take the same
    // opacity, so a swatch shows the shade the map paints over the basemap rather than the bare token.
    const BUILDING_FILL_OPACITY_STOPS = {
        darkGround: [
            [13, 0.45],
            [16, 0.62],
            [19, 0.7],
        ],
        paleGround: [
            [13, 0.6],
            [16, 0.8],
            [19, 0.85],
        ],
    }
    const buildingFillOpacityStops = () =>
        BUILDING_FILL_OPACITY_STOPS[
            base(basemap).pale ? "paleGround" : "darkGround"
        ]
    const buildingFillOpacity = () => [
        "interpolate",
        ["linear"],
        ["zoom"],
        ...buildingFillOpacityStops().flat(),
    ]
    // The flat grades the other DEFAULT layers paint with. Named so a grade never lives in two
    // places: the layer definitions below and applyOverlayPaint paint from the same row.
    const BUILDING_LINE_OPACITY = 0.8
    const ASSET_FILL_OPACITY = 0.82
    const HATCH_FILL_OPACITY = [
        "interpolate",
        ["linear"],
        ["zoom"],
        13,
        0.55,
        17,
        0.85,
    ]
    // Low and zoom-dependent: zoomed out the buurt IS the picture, zoomed in it's context behind the panden.
    // Anything above ~0.3 turned the buildings on top into one flat field of one colour.
    const NBH_FILL_OPACITY = [
        "interpolate",
        ["linear"],
        ["zoom"],
        11,
        0.3,
        14,
        0.2,
        17,
        0.12,
    ]
    const NBH_LINE_OPACITY = 0.9
    const NBH_LINE_WIDTH = 2
    const NBH_LINE_OPACITY_UNDER_CAPACITY = 0.35
    const NBH_LINE_WIDTH_UNDER_CAPACITY = 0.75
    function applyNbhLine() {
        if (!map.getLayer("nbh-line")) {
            return
        }
        map.setPaintProperty("nbh-line", "line-width", showCongestie ? NBH_LINE_WIDTH_UNDER_CAPACITY : NBH_LINE_WIDTH)
        map.setPaintProperty("nbh-line", "line-opacity", fadeOutside(showCongestie ? NBH_LINE_OPACITY_UNDER_CAPACITY : NBH_LINE_OPACITY, isDownAsset()))
    }
    const SUPPLY_NBH_FILL_OPACITY = [
        "interpolate",
        ["linear"],
        ["zoom"],
        11,
        0.5,
        14,
        0.42,
        17,
        0.3,
    ]
    // The selection fills of a building, an asset shape and a buurt.
    const SEL_FILL_OPACITY = [
        "interpolate",
        ["linear"],
        ["zoom"],
        13,
        0.55,
        16,
        0.7,
        19,
        0.78,
    ]
    const ASSET_SEL_FILL_OPACITY = 0.95
    const NBH_SEL_FILL_OPACITY = 0.35
    // Below a selected station. What lies below takes the selection yellow at this share of its usual
    // opacity, so the station itself stays the strongest; everything else keeps this share of its own
    // opacity: enough to find your way, clearly not part of it.
    const DOWNSTREAM_SHARE = 0.65
    const DOWNSTREAM_NODE_OPACITY = 0.75
    const FADED_SHARE = 0.2
    function buildingFillOpacityAt(zoom: number) {
        const stops = buildingFillOpacityStops()
        if (zoom <= stops[0][0]) {
            return stops[0][1]
        }
        for (let index = 1; index < stops.length; index++) {
            const [fromZoom, fromOpacity] = stops[index - 1]
            const [toZoom, toOpacity] = stops[index]
            if (zoom <= toZoom) {
                return (
                    fromOpacity
                    + ((toOpacity - fromOpacity) * (zoom - fromZoom))
                        / (toZoom - fromZoom)
                )
            }
        }
        return stops[stops.length - 1][1]
    }
    // Same map-layer colour on the 3D+ roofs. 2D colours `houses-fill`, 3D colours `houses-ext`, and 3D+
    // sets that extrusion's opacity to 0 since the three.js roofs sit on top of it — without this block,
    // 3D+ would stay LUX teal under any map layer. One source for all three: the same `overlayPaint.ranks`
    // and style-guide table, written out here as pandid -> colour because a three.js material can't read a
    // MapLibre expression.
    function applyRoofColors() {
        if (!map || !roofsOn) {
            return
        }
        // Selection wins over the map-layer colour, on all three surfaces. A three.js material can't read an
        // expression, so the selected buildings are just written last into the same table — one rule, and
        // 3D+ needs no selection logic of its own.
        const selectedIds = selectionFills() ? selPandIds() : []
        // Below a selected station: the same two colours as the 3D extrusion, whatever map layer is on.
        const below = downstream()
        if (below) {
            const colors: Record<string, string> = {}
            for (const pandid of below.pandIds) {
                colors[pandid] = dv("--lux-map-downstream")
            }
            for (const pandid of selectedIds) {
                colors[pandid] = selColor()
            }
            setRoofColors(map, { colors, fallback: dv("--lux-map-faded") })
            return
        }
        if (!overlayActive()) {
            // Three.js roofs can't be filtered, so under a hub the non-members go grey instead.
            if (hub) {
                const colors: Record<string, string> = {}
                for (const pandid of hubPandIds()) {
                    colors[pandid] = dv("--lux-map-hub")
                }
                fadeHiddenRoofs(colors, new Set(hubPandIds()))
                for (const pandid of selectedIds) {
                    colors[pandid] = selColor()
                }
                setRoofColors(map, {
                    colors,
                    fallback: dv(OTHER_BUILDING_TOKEN),
                })
                return
            }
            const colors: Record<string, string> = {}
            for (const [pandid, type] of Object.entries(
                overlayPaint?.buildingTypes ?? {},
            )) {
                colors[pandid] = dv(BUILDING_TYPE_TOKENS[type as BuildingType])
            }
            fadeHiddenRoofs(colors)
            for (const pandid of selectedIds) {
                colors[pandid] = selColor()
            }
            setRoofColors(map, { colors, fallback: dv(OTHER_BUILDING_TOKEN) })
            return
        }
        const members = hub ? new Set(hubPandIds()) : null
        const colors: Record<string, string> = {}
        for (const [pandid, rank] of Object.entries(overlayPaint.ranks ?? {})) {
            if (members && !members.has(pandid)) {
                continue
            }
            colors[pandid] = overlayClassColor(Number(rank))
        }
        for (const [pandid, color] of Object.entries(
            resolvedBuildingColors(),
        )) {
            if (!members || members.has(pandid)) {
                colors[pandid] = color
            }
        }
        for (const pandid of members ?? []) {
            colors[pandid] ??= overlayUnknown()
        }
        fadeHiddenRoofs(colors, members)
        for (const pandid of selectedIds) {
            colors[pandid] = selColor()
        }
        setRoofColors(map, {
            colors,
            fallback: members ? dv(OTHER_BUILDING_TOKEN) : overlayUnknown(),
        })
    }
    function ovlMatch(table: any, fallback: any): ExpressionSpecification {
        const expr: any[] = ["match", ["get", "ovl"]]
        for (const [rank, val] of Object.entries(table ?? {})) {
            expr.push(Number(rank), val)
        }
        if (expr.length === 2) {
            return fallback
        } // no ranks -> no data-driven expression
        expr.push(fallback)
        return expr as ExpressionSpecification
    }
    // `applyOverlayPaint` sets only paint properties; `applyOverlay` does that plus re-uploading the two
    // sources. Needed because selection now shares the same paints (extrusion, transformer node): a click
    // must repaint them without re-sending the geojson, so applySelection calls only the paint half.
    function applyOverlayPaint() {
        if (!map || !loaded) {
            return
        }
        // Debug handle next to window.__zeroMap: lets map-layer state be read without a screenshot
        // (WebGL screenshots freeze — DOM/queryRenderedFeatures is the reliable route).
        if (typeof window !== "undefined") {
            window.__zeroOverlay = overlayPaint
        }
        const overlayIsActive = overlayActive()
        const colors = overlayIsActive ? ovlColors() : null
        const lineColors = overlayIsActive ? ovlLineColors() : null
        if (map.getLayer("houses-fill")) {
            map.setPaintProperty(
                "houses-fill",
                "fill-color",
                overlayIsActive
                    ? withBuildingColor(ovlMatch(colors, overlayUnknown()))
                    : memberColor(buildingTypeColor()),
            )
            map.setPaintProperty(
                "houses-fill",
                "fill-opacity",
                fadeOutside(
                    seeThroughIfHidden(
                        overlayIsActive
                            ? [
                                  "interpolate",
                                  ["linear"],
                                  ["zoom"],
                                  13,
                                  0.5,
                                  16,
                                  0.62,
                                  19,
                                  0.68,
                              ]
                            : buildingFillOpacity(),
                    ),
                    isDownPand(),
                ),
            )
        }
        if (map.getLayer("houses-ovl-hatch")) {
            map.setPaintProperty(
                "houses-ovl-hatch",
                "fill-opacity",
                fadeOutside(seeThroughIfHidden(HATCH_FILL_OPACITY), isDownPand()),
            )
        }
        if (map.getLayer("houses-line")) {
            const lineBase = overlayIsActive
                ? withBuildingColor(ovlMatch(lineColors, overlayUnknown()))
                : dv(BUILDING_LINE_TOKEN)
            map.setPaintProperty(
                "houses-line",
                "line-color",
                downstream()
                    ? withSel(isDownPand(), selColor(), lineBase)
                    : lineBase,
            )
            map.setPaintProperty(
                "houses-line",
                "line-opacity",
                fadeOutside(
                    overlayIsActive ? 0.95 : BUILDING_LINE_OPACITY,
                    isDownPand(),
                ),
            )
            map.setPaintProperty("houses-line", "line-dasharray", hiddenDash())
        }
        // The loose assets: the class colour under a layer that applies to them, else their own colour.
        if (map.getLayer("gis-asset-fill")) {
            const assetsColoured = assetsTakeOverlay()
            map.setPaintProperty(
                "gis-asset-fill",
                "fill-color",
                assetsColoured
                    ? ovlMatch(colors, overlayUnknown())
                    : memberColor(assetColor(ASSET_TYPE_TOKENS)),
            )
            map.setPaintProperty(
                "gis-asset-line",
                "line-color",
                assetsColoured
                    ? ovlMatch(lineColors, overlayUnknown())
                    : assetColor(ASSET_LINE_TOKENS),
            )
            map.setPaintProperty(
                "gis-asset-fill",
                "fill-opacity",
                fadeOutside(seeThroughIfHidden(ASSET_FILL_OPACITY), isDownAsset()),
            )
            map.setPaintProperty(
                "gis-asset-line",
                "line-opacity",
                fadeOutside(1, isDownAsset()),
            )
            map.setPaintProperty("gis-asset-line", "line-dasharray", hiddenDash())
        }
        if (map.getLayer("nbh-fill")) {
            const nbhIsColoured = nbhAreasColoured()
            map.setPaintProperty(
                "nbh-fill",
                "fill-color",
                nbhIsColoured
                    ? ovlMatch(colors, overlayUnknown())
                    : dv("--dv-gis-neighbourhood"),
            )
            map.setPaintProperty(
                "nbh-line",
                "line-color",
                nbhIsColoured
                    ? ovlMatch(lineColors, overlayUnknown())
                    : dv("--dv-gis-neighbourhood-line"),
            )
            map.setPaintProperty(
                "nbh-fill",
                "fill-opacity",
                fadeOutside(
                    nbhIsColoured ? SUPPLY_NBH_FILL_OPACITY : NBH_FILL_OPACITY,
                    isDownAsset(),
                ),
            )
            applyNbhLine()
        }
        if (map.getLayer("houses-ext")) {
            const extBase = overlayIsActive
                ? withBuildingColor(ovlMatch(colors, overlayUnknown()))
                : memberColor(buildingTypeColor())
            // A building in 3D cannot be made see-through on its own, so below a selected station the
            // lighter yellow and the fade are colours of their own.
            map.setPaintProperty(
                "houses-ext",
                "fill-extrusion-color",
                downstream()
                    ? expr([
                          "case",
                          isSelFillPand(),
                          selColor(),
                          isDownPand(),
                          dv("--lux-map-downstream"),
                          dv("--lux-map-faded"),
                      ])
                    : withSel(
                          isSelFillPand(),
                          selColor(),
                          anyHidden()
                              ? expr(["case", isHidden(), dv("--lux-map-faded"), extBase])
                              : extBase,
                      ),
            )
        }
        // 3D+: the roofs carry the map-layer colour per building. In 2D/3D this does nothing (nothing mounted).
        applyRoofColors()
        // Transformer nodes colour too under CONGESTION / GRID_NEIGHBOURS.
        if (map.getLayer("grid-nodes")) {
            const nodeOn =
                overlayIsActive
                && overlayPaint.nodeRanks
                && Object.keys(overlayPaint.nodeRanks).length > 0
            const nodeBase = nodeOn
                ? ovlMatch(colors, overlayUnknown())
                : gnTypeColor()
            map.setPaintProperty(
                "grid-nodes",
                "fill-color",
                withSel(
                    expr(["any", isSelNode(), isDownNode()]),
                    selColor(),
                    nodeBase,
                ),
            )
            // The stations below the selected one take the selection yellow a little lighter; the others fade.
            map.setPaintProperty(
                "grid-nodes",
                "fill-opacity",
                downstream()
                    ? expr([
                          "case",
                          isSelNode(),
                          1,
                          isDownNode(),
                          DOWNSTREAM_NODE_OPACITY,
                          FADED_SHARE,
                      ])
                    : 1,
            )
            map.setPaintProperty(
                "grid-nodes-line",
                "line-opacity",
                fadeOutside(1, expr(["any", isSelNode(), isDownNode()])),
            )
            // The selected transformer gets a thicker outline: a shape cue alongside colour, since a map
            // layer already colours these nodes too (colourblind rule).
            map.setPaintProperty(
                "grid-nodes-line",
                "line-width",
                nodeLineWidth(
                    withSel(isSelNode(), NODE_LINE_WIDTH_SEL, NODE_LINE_WIDTH),
                ),
            )
        }
    }

    function applyOverlay() {
        applyOverlayPaint()
        if (!map || !loaded) {
            return
        }
        applySelectionFills()
        applyParking()
        geojsonSource("neighbourhoods")?.setData(nbhAreasFC(geo))
        geojsonSource("houses")?.setData(buildingsFC(geo))
        geojsonSource("grid-nodes")?.setData(nodeFC(geo))
        geojsonSource("gis-assets")?.setData(gisAreasFC(geo))
    }

    // Selection on the map: the object itself colours. selection = { pandid, pandids:[...], gcIds:[...],
    // activeGcId, nodeId, kind, downstream }, where kind: 'hub' marks the one selection that is a MODE rather
    // than a pick: the members of a STANDING energy hub, and downstream is what lies below a selected station.
    //
    // COLOUR says WHICH OBJECT is selected — the building (2D fill, 3D extrusion, and 3D+ roof) and the
    // transformer node. Two selection colours: the ordinary `--lux-map-selected` yellow, and the hub's
    // own `--lux-map-hub` teal for a standing hub's members, so the members read as energy-hub mode
    // rather than as an ordinary click-select — the same distinction the source made by re-parenting
    // the map into UI_EnergyHub's dashboard. Which ADDRESS within the selection is open is shown by the
    // right-hand panel.
    //
    // While a hub stands (the `hub` prop), everything that is not a member is taken off the map — see
    // applyHubFilter. That follows `hub`, not the selection, so it holds during the NFATO pick too.
    //
    // Colourblind rule: colour never carries this alone. The building keeps its thick outline and the
    // transformer grows and gets a thicker halo — needed because an active map layer's class-1 viridis
    // colour (#fde725) sits close to this selection yellow (#ffff00), and shape is what tells them apart.
    // The hub teal keeps that same outline on every member building (lux-tokens.css, both --lux-map-hub
    // rows say so).
    const isHubSel = () => selection?.kind === "hub"
    const selColor = () =>
        dv(isHubSel() ? "--lux-map-hub" : "--lux-map-selected")
    /**
     * Does the selection fill its shapes? Not while a hub stands with a map layer on: the hub IS the
     * selection, so filling every member would hide the layer the user just picked. Nothing is lost,
     * because the map holds only members then, and each keeps its teal outline.
     */
    const selectionFills = () => !isHubSel() || !overlayActive()
    /** A FILTER selection can cover multiple buildings; a single building click counts as a list of one. */
    function selPandIds() {
        return selection?.pandids?.length
            ? selection.pandids.map(String)
            : selection?.pandid
              ? [String(selection.pandid)]
              : []
    }
    // Predicates per object kind. `to-string` because the engine serves node/connection ids both numeric
    // (e.g. survey-derived connections) and textual, and `in` doesn't compare across types.
    const isSelFillPand = () =>
        expr([
            "in",
            ["get", "pandid"],
            ["literal", selectionFills() ? selPandIds() : []],
        ])
    // Asset shapes also light up on a bare click on a connection (selection.gcId), not only when that
    // connection sits in a building, filter, or e-hub selection. Each asset is one feature (MultiPolygon),
    // so all four turbines of a wind farm light up together.
    const selAssetIds = () => {
        const ids = (selection?.gcIds ?? []).map(String)
        if (selection?.gcId && !ids.includes(String(selection.gcId))) {
            ids.push(String(selection.gcId))
        }
        return ids
    }
    const isSelAsset = () =>
        expr(["in", ["to-string", ["get", "id"]], ["literal", selAssetIds()]])
    const isSelNode = () =>
        expr([
            "in",
            ["to-string", ["get", "id"]],
            ["literal", selection?.nodeId ? [String(selection.nodeId)] : []],
        ])
    const withSel = (
        pred: any,
        whenSelected: any,
        whenNot: any,
    ): ExpressionSpecification => expr(["case", pred, whenSelected, whenNot])

    // A selected station shows what lies below it (`selection.downstream`, null for any other selection):
    // the stations under it and the buildings and asset shapes of the connections they feed take the
    // selection yellow a little lighter, and everything else on the map fades.
    const downstream = (): {
        nodeIds: string[]
        pandIds: string[]
        gcIds: string[]
    } | null => selection?.downstream ?? null
    const isDownPand = () =>
        expr([
            "in",
            ["get", "pandid"],
            ["literal", downstream()?.pandIds ?? []],
        ])
    const isDownAsset = () =>
        expr([
            "in",
            ["to-string", ["get", "id"]],
            ["literal", downstream()?.gcIds ?? []],
        ])
    const isDownNode = () =>
        expr([
            "in",
            ["to-string", ["get", "id"]],
            ["literal", downstream()?.nodeIds ?? []],
        ])
    /**
     * An opacity, as a number, a zoom curve or another expression, times `share` wherever `where` holds. A zoom
     * curve keeps the zoom on the outside, as MapLibre requires, and takes the condition into each of its steps.
     */
    function scaledWhere(
        opacity: number | any[],
        where: ExpressionSpecification,
        share: number,
    ): any {
        const scaled = (value: number | any[]) => [
            "case",
            where,
            typeof value === "number" ? value * share : ["*", value, share],
            value,
        ]
        if (typeof opacity === "number" || opacity[0] !== "interpolate") {
            return scaled(opacity)
        }
        const [interpolate, kind, input, ...stops] = opacity
        return [
            interpolate,
            kind,
            input,
            ...stops.map((value: number | any[], index: number) =>
                index % 2 ? scaled(value) : value,
            ),
        ]
    }
    /** While a station shows what lies below it, everything outside `keep` fades. */
    const fadeOutside = (
        opacity: number | any[],
        keep: ExpressionSpecification,
    ) =>
        downstream()
            ? scaledWhere(opacity, expr(["!", keep]), FADED_SHARE)
            : opacity

    // A building or asset whose data is hidden from the user (see lib/map/hiddenData.ts) cannot be selected
    // on its own. The map draws it see-through, at this share of its opacity, and with a dashed outline, so
    // the look does not ride on the fill alone. In 3D, where a block cannot be see-through on its own, it
    // takes the faded colour instead. Nothing changes while nothing is hidden.
    const hidden = $derived(hiddenDataOf(geo))
    const HIDDEN_SHARE = 0.35
    const HIDDEN_DASH = [2, 1.5]
    const anyHidden = () => hidden.shapes.size > 0
    const isHidden = () => expr(["==", ["get", "hidden"], true])
    const seeThroughIfHidden = (opacity: number | any[]) =>
        anyHidden() ? scaledWhere(opacity, isHidden(), HIDDEN_SHARE) : opacity
    /** The dashes of an outline: dashed where the data is hidden, solid elsewhere. Null is MapLibre's own solid line. */
    const hiddenDash = () =>
        anyHidden()
            ? expr(["case", isHidden(), ["literal", HIDDEN_DASH], ["literal", [1, 0]]])
            : null
    /** The 3D+ roofs whose data is hidden take the faded colour; `only`, when given, limits that to those. */
    function fadeHiddenRoofs(
        colors: Record<string, string>,
        only: ReadonlySet<string> | null = null,
    ) {
        for (const pandid of hidden.shapes) {
            if (!only || only.has(pandid)) {
                colors[pandid] = dv("--lux-map-faded")
            }
        }
    }

    const hubPandIds = () => (hub?.pandids ?? []).map(String)
    /** With no map layer on, a hub's members all wear the hub teal; otherwise their own colour. */
    const memberColor = (own: ExpressionSpecification | string) =>
        hub ? dv("--lux-map-hub") : own
    const hubGcIds = () => (hub?.gcIds ?? []).map(String)

    /**
     * While a hub stands, the building, asset and neighbourhood layers hold only its members, and
     * the public chargers are hidden. `null` restores a layer's own filter; only `houses-ext` has
     * one (`has h`). Cables, transformers and parking stay as the user set them.
     */
    function applyHubFilter() {
        if (!map || !loaded) {
            return
        }
        const inPands = hub
            ? expr(["in", ["get", "pandid"], ["literal", hubPandIds()]])
            : null
        const inAssets = hub
            ? expr([
                  "in",
                  ["to-string", ["get", "id"]],
                  ["literal", hubGcIds()],
              ])
            : null
        for (const layer of ["houses-fill", "houses-line"]) {
            if (map.getLayer(layer)) {
                map.setFilter(layer, inPands)
            }
        }
        for (const layer of [
            "gis-asset-fill",
            "gis-asset-line",
            "nbh-fill",
            "nbh-line",
        ]) {
            if (map.getLayer(layer)) {
                map.setFilter(layer, inAssets)
            }
        }
        if (map.getLayer("houses-ext")) {
            map.setFilter(
                "houses-ext",
                inPands ? ["all", ["has", "h"], inPands] : ["has", "h"],
            )
        }
        if (map.getLayer("chargers")) {
            map.setLayoutProperty(
                "chargers",
                "visibility",
                showChargers && !hub ? "visible" : "none",
            )
        }
    }

    /**
     * The selection's own fill on the three 2D layers. They bake their colour at creation; the
     * hub/ordinary switch and a theme swap both change what selColor() resolves to, so the colour
     * travels with every apply. Which shapes are filled follows the map layer, so applyOverlay calls
     * this too — see selectionFills.
     */
    function applySelectionFills() {
        if (!map || !loaded) {
            return
        }
        const fills = selectionFills()
        for (const layer of [
            "houses-sel-fill",
            "gis-asset-sel-fill",
            "nbh-sel-fill",
        ]) {
            if (map.getLayer(layer)) {
                map.setPaintProperty(layer, "fill-color", selColor())
            }
        }
        // What lies below a selected station shares these fills, a little lighter than the selection.
        const below = downstream()
        if (map.getLayer("houses-sel-fill")) {
            map.setFilter(
                "houses-sel-fill",
                expr([
                    "in",
                    ["get", "pandid"],
                    [
                        "literal",
                        [
                            ...(fills ? selPandIds() : []),
                            ...(below?.pandIds ?? []),
                        ],
                    ],
                ]),
            )
            map.setPaintProperty(
                "houses-sel-fill",
                "fill-opacity",
                below
                    ? scaledWhere(
                          SEL_FILL_OPACITY,
                          isDownPand(),
                          DOWNSTREAM_SHARE,
                      )
                    : SEL_FILL_OPACITY,
            )
        }
        const assetFill = expr([
            "in",
            ["to-string", ["get", "id"]],
            [
                "literal",
                [...(fills ? selAssetIds() : []), ...(below?.gcIds ?? [])],
            ],
        ])
        for (const [layer, opacity] of [
            ["gis-asset-sel-fill", ASSET_SEL_FILL_OPACITY],
            ["nbh-sel-fill", NBH_SEL_FILL_OPACITY],
        ] as const) {
            if (map.getLayer(layer)) {
                map.setFilter(layer, assetFill)
                map.setPaintProperty(
                    layer,
                    "fill-opacity",
                    below
                        ? scaledWhere(opacity, isDownAsset(), DOWNSTREAM_SHARE)
                        : opacity,
                )
            }
        }
    }

    function applySelection() {
        if (!map || !loaded) {
            return
        }
        const inPands = expr([
            "in",
            ["get", "pandid"],
            ["literal", selPandIds()],
        ])
        applySelectionFills()
        applyHubFilter()
        if (map.getLayer("houses-sel")) {
            map.setFilter("houses-sel", inPands)
            map.setPaintProperty(
                "houses-sel",
                "line-color",
                tok("--lux-accent-strong", "#6cc5c9"),
            )
        }
        // The extrusion and the transformer node share their paint property with the map layer, so they go
        // through the same helper — the paint half, without re-uploading the sources.
        applyOverlayPaint()
    }

    // Click a transformer -> show its load detail (congestion). No feeder-area computation here — that's a
    // data/engine concern (a sum over building->transformer links), not something the UI invents.
    /** What the read-out dock shows: a transformer, charger, feeder area or outage — shapes differ per kind. */
    let selected = $state<any>(null)
    let capacityTab = $state<"dso" | "tennet">("dso")
    $effect(() => {
        const area = selected?.congestie?.vg ?? null
        capacityTab = area != null && congSource === "tennet" ? "tennet" : "dso"
    })
    function clearSelection() {
        selected = null
        clearHighlight()
    }

    // Grid congestion (national capacity map): feeder-area choropleth, offtake or feed-in.
    const congestieFC = (congestie: any): LooseFC =>
        congestie && congestie.type === "FeatureCollection"
            ? congestie
            : { type: "FeatureCollection", features: [] }
    // Same four classes as the congestion layer, one definition: dataviz-tokens.css palette 4 (3 = queue/over, 0 = ample).
    const congValue = (source: CapacitySource, mode: CapacityDirection) =>
        source === "totaal"
            ? ["coalesce", ["get", `totaal_${mode}`], ["get", mode], -1]
            : ["coalesce", ["get", `${source}_${mode}`], -1]
    type CapacityBlock = { key: LabelKey; afname: string; opwek: string }
    function capacityBlocksOf(props: any, prefix: string): CapacityBlock[] {
        const mw = (value: any) => (value == null ? "—" : `${Math.round(value * 10) / 10} MW`)
        const whole = (value: any) => (value == null ? "—" : String(Math.round(value)))
        return [
            { key: "map.readout.capAvailable", afname: mw(props?.[`${prefix}cap_af`]), opwek: mw(props?.[`${prefix}cap_op`]) },
            { key: "map.readout.capRequired", afname: mw(props?.[`${prefix}ben_af`]), opwek: mw(props?.[`${prefix}ben_op`]) },
            { key: "map.readout.capRequests", afname: whole(props?.[`${prefix}verzoeken_af`]), opwek: whole(props?.[`${prefix}verzoeken_op`]) },
            { key: "map.readout.capQueue", afname: mw(props?.[`${prefix}wacht_af`]), opwek: mw(props?.[`${prefix}wacht_op`]) },
            { key: "map.readout.capResolved", afname: whole(props?.[`${prefix}opgelost_af`]), opwek: whole(props?.[`${prefix}opgelost_op`]) },
        ]
    }
    function areaTennetProps(vg: string): any {
        const sizeByTennetArea = new Map<string, number>()
        const propsByTennetArea = new Map<string, any>()
        for (const feature of congestieFC(congestie).features) {
            const props = feature.properties
            if (props?.vg !== vg || props.kind === "area" || !props.tennet_gebied_af) {
                continue
            }
            sizeByTennetArea.set(props.tennet_gebied_af, (sizeByTennetArea.get(props.tennet_gebied_af) ?? 0) + geometryAreaM2(feature.geometry))
            propsByTennetArea.set(props.tennet_gebied_af, props)
        }
        let largest: string | null = null
        for (const [tennetArea, size] of sizeByTennetArea) {
            if (largest == null || size > (sizeByTennetArea.get(largest) ?? 0)) {
                largest = tennetArea
            }
        }
        return largest == null ? null : propsByTennetArea.get(largest)
    }
    function areaTennetState(vg: string, mode: CapacityDirection): number {
        let worst = -1
        for (const feature of congestieFC(congestie).features) {
            const state = feature.properties?.vg === vg ? feature.properties[`tennet_${mode}`] : null
            if (state != null) {
                worst = Math.max(worst, state)
            }
        }
        return worst
    }
    const congColor = (source: CapacitySource, mode: CapacityDirection): ExpressionSpecification =>
        expr([
            "match",
            congValue(source, mode),
            3,
            dv(LOAD_TOKENS.over),
            2,
            dv(LOAD_TOKENS.hoog),
            1,
            dv(LOAD_TOKENS.matig),
            0,
            dv(LOAD_TOKENS.laag),
            dv(LOAD_TOKENS.onbekend),
        ])
    // unknown barely visible
    const congOpacity = (source: CapacitySource, mode: CapacityDirection): ExpressionSpecification =>
        expr(["case", ["<", congValue(source, mode), 0], 0.1, 0.34])
    // Companion cue: outline width steps with the class, so the choropleth still reads without colour.
    const CAPACITY_LINE_WIDTH = 0.8
    const CAPACITY_LINE_WIDTH_SELECTED = 3
    const CAPACITY_SELECTED_COLOUR = "#ffffff"
    const CAPACITY_SELECTED_WASH_OPACITY = 0.25
    const isSelectedArea = (selectedArea: string | null) => ["==", ["get", "vg"], selectedArea ?? ""]
    const congWidth = (selectedArea: string | null): ExpressionSpecification =>
        expr(["case", isSelectedArea(selectedArea), CAPACITY_LINE_WIDTH_SELECTED, CAPACITY_LINE_WIDTH])
    const congLineColor = (source: CapacitySource, mode: CapacityDirection, selectedArea: string | null): ExpressionSpecification =>
        expr(["case", isSelectedArea(selectedArea), CAPACITY_SELECTED_COLOUR, congColor(source, mode)])
    const congLineOpacity = (selectedArea: string | null): ExpressionSpecification =>
        expr(["case", isSelectedArea(selectedArea), 1, 0.7])
    const congWashFilter = (selectedArea: string | null): FilterSpecification =>
        asFilter(["all", ["!=", ["get", "kind"], "area"], isSelectedArea(selectedArea)])
    const selectedCapacityArea = (): string | null => selected?.congestie?.vg ?? null
    function addCongestieLayers() {
        if (!congestie || map.getSource("congestie")) {
            return
        }
        map.addSource("congestie", {
            type: "geojson",
            data: congestieFC(congestie),
        })
        // Low in the stack (just above the basemap, below buildings/grid) so lines stay readable.
        const before = ["houses-fill", "grid-nodes"].find((id) =>
            map.getLayer(id),
        )
        map.addLayer(
            {
                id: "congestie-fill",
                type: "fill",
                source: "congestie",
                filter: ["!=", ["get", "kind"], "area"],
                layout: { visibility: showCongestie ? "visible" : "none" },
                paint: {
                    "fill-color": congColor(congSource, congMode),
                    "fill-opacity": congOpacity(congSource, congMode),
                    "fill-antialias": false,
                },
            },
            before,
        )
        map.addLayer(
            {
                id: "congestie-wash",
                type: "fill",
                source: "congestie",
                filter: congWashFilter(selectedCapacityArea()),
                layout: { visibility: showCongestie ? "visible" : "none" },
                paint: {
                    "fill-color": CAPACITY_SELECTED_COLOUR,
                    "fill-opacity": CAPACITY_SELECTED_WASH_OPACITY,
                    "fill-antialias": false,
                },
            },
            before,
        )
        map.addLayer(
            {
                id: "congestie-line",
                type: "line",
                source: "congestie",
                filter: ["!=", ["get", "kind"], "patch"],
                layout: { visibility: showCongestie ? "visible" : "none" },
                paint: {
                    "line-color": congLineColor(congSource, congMode, selectedCapacityArea()),
                    "line-width": congWidth(selectedCapacityArea()),
                    "line-opacity": congLineOpacity(selectedCapacityArea()),
                },
            },
            before,
        )
        map.on("mouseenter", "congestie-fill", () => showHoverCursor("overlay"))
        map.on("mouseleave", "congestie-fill", showRestCursor)
        onLayerClick("congestie-fill", "overlay", (e) => {
            const props = e.features?.[0]?.properties
            if (!props) {
                return
            }
            markNetHit(e)
            selected = { congestie: props }
        })
    }
    function refreshCongestie() {
        geojsonSource("congestie")?.setData(congestieFC(congestie))
    }
    function applyCongestie() {
        applyNbhLine()
        for (const id of ["congestie-fill", "congestie-wash", "congestie-line"]) {
            if (!map.getLayer(id)) {
                continue
            }
            map.setLayoutProperty(
                id,
                "visibility",
                showCongestie ? "visible" : "none",
            )
        }
        if (map.getLayer("congestie-fill")) {
            map.setPaintProperty(
                "congestie-fill",
                "fill-color",
                congColor(congSource, congMode),
            )
            map.setPaintProperty(
                "congestie-fill",
                "fill-opacity",
                congOpacity(congSource, congMode),
            )
            map.setPaintProperty(
                "congestie-line",
                "line-color",
                congLineColor(congSource, congMode, selectedCapacityArea()),
            )
            map.setPaintProperty(
                "congestie-line",
                "line-width",
                congWidth(selectedCapacityArea()),
            )
            map.setPaintProperty(
                "congestie-line",
                "line-opacity",
                congLineOpacity(selectedCapacityArea()),
            )
        }
        if (map.getLayer("congestie-wash")) {
            map.setFilter("congestie-wash", congWashFilter(selectedCapacityArea()))
        }
    }

    // Grid outages (Liander iStoringen, PC4, rolling 12 months): choropleth by outage count.
    const storingenFC = (storingen: any): LooseFC =>
        storingen && storingen.type === "FeatureCollection"
            ? storingen
            : { type: "FeatureCollection", features: [] }
    // 'rgba(0,0,0,0)' is MapLibre's transparent sentinel for '0 outages' — not a palette colour, stays literal.
    const storColor = (): ExpressionSpecification =>
        expr([
            "step",
            ["get", "n12"],
            "rgba(0,0,0,0)",
            1,
            dv("--dv-outage-low"),
            5,
            dv("--dv-outage-mid"),
            10,
            dv("--dv-outage-high"),
        ])
    const storOpacity = expr(["case", ["<", ["get", "n12"], 1], 0.0, 0.5])
    // Companion cue: outline width steps with the outage count.
    const storWidth = expr([
        "step",
        ["get", "n12"],
        0.4,
        1,
        0.8,
        5,
        1.6,
        10,
        2.6,
    ])
    function addStoringenLayers() {
        if (!storingen || map.getSource("storingen")) {
            return
        }
        map.addSource("storingen", {
            type: "geojson",
            data: storingenFC(storingen),
        })
        const before = ["houses-fill", "grid-nodes"].find((id) =>
            map.getLayer(id),
        )
        map.addLayer(
            {
                id: "storingen-fill",
                type: "fill",
                source: "storingen",
                layout: { visibility: showStoringen ? "visible" : "none" },
                paint: {
                    "fill-color": storColor(),
                    "fill-opacity": storOpacity,
                },
            },
            before,
        )
        map.addLayer(
            {
                id: "storingen-line",
                type: "line",
                source: "storingen",
                layout: { visibility: showStoringen ? "visible" : "none" },
                paint: {
                    "line-color": dv("--dv-outage-line"),
                    "line-width": storWidth,
                    "line-opacity": [
                        "case",
                        ["<", ["get", "n12"], 1],
                        0.15,
                        0.6,
                    ],
                },
            },
            before,
        )
        map.on("mouseenter", "storingen-fill", () => showHoverCursor("overlay"))
        map.on("mouseleave", "storingen-fill", showRestCursor)
        onLayerClick("storingen-fill", "overlay", (e) => {
            const props = e.features?.[0]?.properties
            if (!props) {
                return
            }
            markNetHit(e)
            selected = { storing: props }
        })
    }
    function refreshStoringen() {
        geojsonSource("storingen")?.setData(storingenFC(storingen))
    }
    function applyStoringenVisibility() {
        for (const id of ["storingen-fill", "storingen-line"]) {
            if (map.getLayer(id)) {
                map.setLayoutProperty(
                    id,
                    "visibility",
                    showStoringen ? "visible" : "none",
                )
            }
        }
    }

    // Feeder areas: LV/MV/HV fills built bottom-up from the building->transformer link. The shape comes
    // from the data; the map only renders it, no computation here. One level at a time (feederLevel); a
    // click highlights the nested LV->MV->HV chain via the node_id/parent_*-ids.
    const feedersFC = (feeders: any): LooseFC =>
        feeders && feeders.type === "FeatureCollection"
            ? feeders
            : { type: "FeatureCollection", features: [] }
    // One definition for the app (dataviz-tokens.css palette 6). `feederVar` gives the CSS variable for the
    // read-out card below, `feederColor` the resolved string MapLibre needs — same token, two forms.
    const FEEDER_TOKENS: Record<string, string> = {
        LV: "--dv-feeder-lv",
        MS: "--dv-feeder-ms",
        HV: "--dv-feeder-hv",
    } // sky / violet / pink
    const feederVar = (lvl: string) =>
        `var(${FEEDER_TOKENS[lvl] || "--dv-feeder-fallback"})`
    const feederColor = (lvl: string) =>
        dv(FEEDER_TOKENS[lvl] || "--dv-feeder-fallback")
    const FEEDER_LAYERS = [
        "feeders-fill",
        "feeders-line",
        "feeders-line-est",
        "feeders-hl",
    ]
    const lvlFilter = (lvl: string) => expr(["==", ["get", "level"], lvl])
    function addFeederLayers() {
        if (!feeders || map.getSource("feeders")) {
            return
        }
        map.addSource("feeders", { type: "geojson", data: feedersFC(feeders) })
        // Below buildings/grid (just above congestion/outages) so buildings and grid lines stay readable.
        const before = ["houses-fill", "grid-nodes"].find((id) =>
            map.getLayer(id),
        )
        const vis = showFeeders ? "visible" : "none"
        map.addLayer(
            {
                id: "feeders-fill",
                type: "fill",
                source: "feeders",
                filter: lvlFilter(feederLevel),
                layout: { visibility: vis },
                paint: {
                    "fill-color": feederColor(feederLevel),
                    "fill-opacity": 0.22,
                },
            },
            before,
        )
        // Certain hierarchy = solid border; estimated (attach bridge) = dashed, honestly flagged.
        map.addLayer(
            {
                id: "feeders-line",
                type: "line",
                source: "feeders",
                filter: asFilter([
                    "all",
                    lvlFilter(feederLevel),
                    ["==", ["get", "zeker"], true],
                ]),
                layout: { visibility: vis },
                paint: {
                    "line-color": feederColor(feederLevel),
                    "line-width": 1.4,
                    "line-opacity": 0.85,
                },
            },
            before,
        )
        map.addLayer(
            {
                id: "feeders-line-est",
                type: "line",
                source: "feeders",
                filter: asFilter([
                    "all",
                    lvlFilter(feederLevel),
                    ["!=", ["get", "zeker"], true],
                ]),
                layout: { visibility: vis },
                paint: {
                    "line-color": feederColor(feederLevel),
                    "line-width": 1.2,
                    "line-opacity": 0.7,
                    "line-dasharray": [2, 1.5],
                },
            },
            before,
        )
        // Highlight chain (on click): above the fills, no level filter (shows LV+MV+HV together).
        map.addLayer(
            {
                id: "feeders-hl",
                type: "line",
                source: "feeders",
                filter: ["in", ["get", "node_id"], ["literal", []]],
                layout: { visibility: vis },
                paint: {
                    "line-color": dv("--dv-feeder-highlight"),
                    "line-width": 2.6,
                    "line-opacity": 0.95,
                },
            },
            before,
        )
        map.on("mouseenter", "feeders-fill", () => showHoverCursor("overlay"))
        map.on("mouseleave", "feeders-fill", showRestCursor)
        onLayerClick("feeders-fill", "overlay", (e) => {
            const props = e.features?.[0]?.properties
            if (!props) {
                return
            }
            markNetHit(e)
            selected = { feeder: props }
            highlightChain(props)
        })
    }
    function refreshFeeders() {
        geojsonSource("feeders")?.setData(feedersFC(feeders))
    }
    function highlightChain(props: any) {
        if (!map?.getLayer("feeders-hl")) {
            return
        }
        // Chain nodes: LV -> its parent_MS + parent_HV; MV -> its parent_HV; HV -> itself.
        const ids =
            props.level === "LV"
                ? [props.node_id, props.parent_MS, props.parent_HV]
                : props.level === "MS"
                  ? [props.node_id, props.parent_HV]
                  : [props.node_id]
        map.setFilter(
            "feeders-hl",
            expr([
                "in",
                ["get", "node_id"],
                ["literal", ids.filter(Boolean).map(String)],
            ]),
        )
    }
    function clearHighlight() {
        if (map?.getLayer("feeders-hl")) {
            map.setFilter(
                "feeders-hl",
                expr(["in", ["get", "node_id"], ["literal", []]]),
            )
        }
    }
    function applyFeeders() {
        const vis = showFeeders ? "visible" : "none"
        for (const id of FEEDER_LAYERS) {
            if (map.getLayer(id)) {
                map.setLayoutProperty(id, "visibility", vis)
            }
        }
        if (!map.getLayer("feeders-fill")) {
            return
        }
        const color = feederColor(feederLevel)
        map.setFilter("feeders-fill", lvlFilter(feederLevel))
        map.setPaintProperty("feeders-fill", "fill-color", color)
        map.setFilter(
            "feeders-line",
            asFilter([
                "all",
                lvlFilter(feederLevel),
                ["==", ["get", "zeker"], true],
            ]),
        )
        map.setPaintProperty("feeders-line", "line-color", color)
        map.setFilter(
            "feeders-line-est",
            asFilter([
                "all",
                lvlFilter(feederLevel),
                ["!=", ["get", "zeker"], true],
            ]),
        )
        map.setPaintProperty("feeders-line-est", "line-color", color)
    }

    // Public EV chargers (Open Charge Map): point layer, radius ~ number of charge points.
    const chargersFC = (chargers: any): LooseFC =>
        chargers && chargers.type === "FeatureCollection"
            ? chargers
            : { type: "FeatureCollection", features: [] }
    function addChargerLayers() {
        if (!chargers || map.getSource("chargers")) {
            return
        }
        map.addSource("chargers", {
            type: "geojson",
            data: chargersFC(chargers),
        })
        map.addLayer({
            id: "chargers",
            type: "circle",
            source: "chargers",
            layout: { visibility: showChargers && !hub ? "visible" : "none" },
            paint: {
                "circle-radius": [
                    "interpolate",
                    ["linear"],
                    ["zoom"],
                    11,
                    [
                        "min",
                        7,
                        [
                            "+",
                            3,
                            ["*", 0.4, ["coalesce", ["get", "points"], 1]],
                        ],
                    ],
                    16,
                    [
                        "min",
                        12,
                        [
                            "+",
                            5,
                            ["*", 0.7, ["coalesce", ["get", "points"], 1]],
                        ],
                    ],
                ],
                "circle-color": dv("--dv-marker-charger"),
                "circle-opacity": 0.85,
                "circle-stroke-width": 1.5,
                "circle-stroke-color": dv("--dv-marker-charger-halo"),
            },
        })
        map.on("mouseenter", "chargers", () => showHoverCursor("overlay"))
        map.on("mouseleave", "chargers", showRestCursor)
        onLayerClick("chargers", "overlay", (e) => {
            const props = e.features?.[0]?.properties
            if (!props) {
                return
            }
            markNetHit(e)
            selected = {
                charger: {
                    title: props.title,
                    town: props.town,
                    kw: props.kw,
                    totkw: props.totkw,
                    points: props.points,
                },
            }
        })
        raiseMarkers()
    }
    function refreshChargers() {
        geojsonSource("chargers")?.setData(chargersFC(chargers))
    }

    // Standalone assets with their own outline: charger, solar farm, wind farm, and grid battery. They come
    // from /geo.connections with a `gisType` and a `polygon`. Not to be confused with the Open Charge Map
    // layer above, which is unrelated real-world context.
    //
    // A charger may come without a polygon. The map then draws it as a hexagon around its position, with a
    // size in pixels that follows the zoom like the grid nodes. A polygon from the model is drawn as it is.
    //
    // Only present while active: deactivating a connection removes it from /geo, so the "active chargers in
    // area" slider makes chargers appear and disappear as App re-reads /geo after every change.
    //
    // The shape is the click target, not just the dot: the dot stays as a handle when zoomed far out (a
    // charger outline is then a couple of pixels), but both layers open the same connection.
    //
    // Which connections count as an asset, and their colours, are in lib/map/assetTypes.ts.
    const closedRing = (rawRing: number[][]) => {
        const ring = rawRing.map(([lat, lon]) => [lon, lat])
        const first = ring[0]
        const last = ring[ring.length - 1]
        if (first[0] !== last[0] || first[1] !== last[1]) {
            ring.push([first[0], first[1]])
        }
        return ring
    }
    // The shape the map gives a charging station that has none of its own: a hexagon around its position.
    const chargerSymbolRing = (gisObject: GeoGisObject, zoom: number) => {
        const ring = nodeSymbolRing(
            gisObject.lat,
            gisObject.lon,
            "hexagon",
            CHARGER_SYMBOL_WIDTH * zoomScaleAt(zoom),
            zoom,
        )
        ring.push(ring[0])
        return ring
    }
    // Under a layer that applies to assets, an asset carries its class in `ovl`, as a building does.
    const gisAreasFC = (geo: GeoResponse | null): LooseFC => {
        const ranks = assetsTakeOverlay()
            ? (overlayPaint.ranks ?? {})
            : null
        const zoom = map?.getZoom() ?? 13
        return {
            type: "FeatureCollection",
            features: assetObjectsOf(geo).map((gisObject) => {
                const props: Record<string, any> = {
                    id: gisObject.gridConnectionIdsArray[0],
                    pandid: gisObject.id,
                    conn_ids: gisObject.gridConnectionIdsArray.map(String),
                    gisType: gisObject.type,
                }
                if (gisObject.id && hidden.shapes.has(String(gisObject.id))) {
                    props.hidden = true
                }
                const rank = gisObject.id ? ranks?.[gisObject.id] : undefined
                if (rank) {
                    props.ovl = rank
                }
                const geometry = {
                    type: "MultiPolygon",
                    // A shape from the model wins, at its real size on the map.
                    coordinates: hasOwnShape(gisObject)
                        ? [[closedRing(gisObject.pointsArray!)]]
                        : [[chargerSymbolRing(gisObject, zoom)]],
                }
                props.clickArea = hasOwnShape(gisObject)
                    ? geometryAreaM2(geometry)
                    : 0
                return {
                    type: "Feature",
                    geometry,
                    properties: props,
                }
            }),
        }
    }
    const ASSET_LINE_TOKENS = Object.fromEntries(
        ASSET_TYPES.map((type) => [type, assetLineToken(type)]),
    )
    // One colour per kind, as a MapLibre match on the same property /geo sends along.
    const assetColor = (
        tokens: Readonly<Record<string, string>>,
    ): ExpressionSpecification => {
        const match: any[] = ["match", ["get", "gisType"]]
        for (const type of ASSET_TYPES) {
            match.push(type, dv(tokens[type]))
        }
        match.push(overlayUnknown())
        return expr(match)
    }

    function addGisAssetLayers() {
        if (!geo || map.getSource("gis-assets")) {
            return
        }
        map.addSource("gis-assets", { type: "geojson", data: gisAreasFC(geo) })
        map.addLayer({
            id: "gis-asset-fill",
            type: "fill",
            source: "gis-assets",
            // 0.82 keeps white recognisably white (0.45 turned the wind farm grey against a dark basemap;
            // 0.92 made everything shout) while still taking the edge off the coloured shapes — for the wind
            // farm this is the only lever, since nothing is lighter than white.
            paint: {
                "fill-color": assetColor(ASSET_TYPE_TOKENS),
                "fill-opacity": ASSET_FILL_OPACITY,
            },
        })
        // Selected asset: the same selection-yellow fill as a selected building (--lux-map-selected), over
        // its own colour. Only the filter moves (applySelection); colour and opacity are fixed, since this is one class.
        map.addLayer({
            id: "gis-asset-sel-fill",
            type: "fill",
            source: "gis-assets",
            filter: ["in", ["to-string", ["get", "id"]], ["literal", []]],
            paint: {
                "fill-color": dv("--lux-map-selected"),
                "fill-opacity": ASSET_SEL_FILL_OPACITY,
            },
        })
        map.addLayer({
            id: "gis-asset-line",
            type: "line",
            source: "gis-assets",
            paint: {
                "line-color": assetColor(ASSET_LINE_TOKENS),
                "line-width": SHAPE_LINE_WIDTH,
            },
        })
        // The layers start in the assets' own colours; a chosen map layer repaints them from here.
        applyOverlayPaint()
        map.on("mouseenter", "gis-asset-fill", () => showHoverCursor("asset"))
        map.on("mouseleave", "gis-asset-fill", showRestCursor)
        onLayerClick("gis-asset-fill", "asset", (e) => {
            const id = e.features?.[0]?.properties?.id
            if (!id) {
                return
            }
            if (!layerClickAllowed("asset")) {
                return
            }
            if (transformerTakesClick(e)) {
                return
            }
            markNetHit(e) // the background click below must not clear this selection again
            selectGisObject(e)
        })
        // The shapes were just added on top of everything; the transformers belong above them.
        raiseMarkers()
    }
    function refreshGisAssets() {
        if (!map.getSource("gis-assets")) {
            addGisAssetLayers()
            return
        }
        geojsonSource("gis-assets")!.setData(gisAreasFC(geo))
    }

    // Buurten (GCNeighborhood): a grid connection like any other, but its shape is an entire neighbourhood
    // instead of a roof or a plot. It arrives the same way the four assets above do — /geo.connections with
    // `gisType: 'NEIGHBOURHOOD'` and a polygon — and a click opens the same connection detail card a company
    // building opens.
    //
    // Its own layers, not the `gis-assets` ones, for one reason: ORDER. The four assets are drawn over the
    // buildings because they are small objects standing on the map. A buurt is the ground the buildings stand
    // on, so at 0.82 fill it would hide a whole town and swallow every building click. These three layers go
    // at the very bottom of GROUND_ORDER — under the parking shapes, under the panden — with a fill you can
    // see through and an outline that carries the shape. Everything on top keeps its own click.
    const nbhAreasOf = (geo: GeoResponse | null) =>
        (geo?.gisObjectsArray ?? []).filter(
            (gisObject) =>
                gisObject.type === "NEIGHBOURHOOD"
                && hasOwnShape(gisObject),
        )
    const nbhAreasFC = (geo: GeoResponse | null): LooseFC => {
        const ranks = nbhAreasColoured() ? (overlayPaint.ranks ?? {}) : null
        return {
            type: "FeatureCollection",
            features: nbhAreasOf(geo).map((gisObject) => {
                const props: Record<string, any> = {
                    id: gisObject.gridConnectionIdsArray[0],
                    pandid: gisObject.id,
                    conn_ids: gisObject.gridConnectionIdsArray.map(String),
                }
                const rank = gisObject.id ? ranks?.[gisObject.id] : undefined
                if (rank) {
                    props.ovl = rank
                }
                const geometry = {
                    type: "MultiPolygon",
                    coordinates: [[closedRing(gisObject.pointsArray!)]],
                }
                props.clickArea = geometryAreaM2(geometry)
                return {
                    type: "Feature",
                    geometry,
                    properties: props,
                }
            }),
        }
    }

    function addNeighbourhoodLayers() {
        if (!map || map.getSource("neighbourhoods")) {
            return
        }
        map.addSource("neighbourhoods", {
            type: "geojson",
            data: nbhAreasFC(geo),
        })
        map.addLayer({
            id: "nbh-fill",
            type: "fill",
            source: "neighbourhoods",
            paint: {
                "fill-color": dv("--dv-gis-neighbourhood"),
                "fill-opacity": NBH_FILL_OPACITY as ExpressionSpecification,
            },
        })
        // Selected buurt: the same selection-yellow as a selected building, over its own colour. Only the
        // filter moves (applySelection); colour and opacity are fixed, since this is one class.
        map.addLayer({
            id: "nbh-sel-fill",
            type: "fill",
            source: "neighbourhoods",
            filter: ["in", ["to-string", ["get", "id"]], ["literal", []]],
            paint: {
                "fill-color": dv("--lux-map-selected"),
                "fill-opacity": NBH_SEL_FILL_OPACITY,
            },
        })
        map.addLayer({
            id: "nbh-line",
            type: "line",
            source: "neighbourhoods",
            paint: {
                "line-color": dv("--dv-gis-neighbourhood-line"),
                "line-width": showCongestie ? NBH_LINE_WIDTH_UNDER_CAPACITY : NBH_LINE_WIDTH,
                "line-opacity": showCongestie ? NBH_LINE_OPACITY_UNDER_CAPACITY : NBH_LINE_OPACITY,
            },
        })
        map.on("mouseenter", "nbh-fill", () => showHoverCursor("neighbourhood"))
        map.on("mouseleave", "nbh-fill", showRestCursor)
        onLayerClick("nbh-fill", "neighbourhood", (e) => {
            const id = e.features?.[0]?.properties?.id
            if (!id) {
                return
            }
            // 'neighbourhood', not 'asset': while a custom GC is being drawn a buurt click does nothing, exactly
            // like a building click. Only the REMOVE mode's own asset shapes stay clickable there.
            if (!layerClickAllowed("neighbourhood")) {
                return
            }
            if (transformerTakesClick(e)) {
                return
            }
            markNetHit(e) // the background click below must not clear this selection again
            const stationId = supplyStationOf(e.features?.[0]?.properties)
            if (stationId) {
                onselectnode?.(stationId)
                return
            }
            selectGisObject(e)
        })
    }
    function refreshNeighbourhoods() {
        if (!map) {
            return
        }
        if (!map.getSource("neighbourhoods")) {
            addNeighbourhoodLayers()
            return
        }
        geojsonSource("neighbourhoods")!.setData(nbhAreasFC(geo))
    }

    // Parking spaces (#129): the parking-shapes half of the PARKING_TYPE map layer. The type travels in
    // /geo.parkingSpaces and the style guide decides the colour — five classes: the three named ones plus
    // two folded silently into "private".
    //
    // Buildings colour on the SAME scale, with the parking kind the server works out from the Buildings
    // sheet's `private_parking` column. One legend, two kinds of object; that building half
    // flows through `overlayPaint.ranks`, same as every other layer.
    //
    // Only visible under this map layer — without it there are no shapes, no legend, no colour without an
    // explanation.
    //
    // A shape without a type gets the unknown colour, never class 1 — same rule as every other categorical
    // layer.
    const PARKING_OVERLAY = "PARKING_TYPE"
    const parkingOn = () => overlayPaint?.id === PARKING_OVERLAY
    const parkingBuckets = () => bucketsFor(PARKING_OVERLAY)

    const parkingFC = (geo: GeoResponse | null): LooseFC => ({
        type: "FeatureCollection",
        features: (geo?.parkingSpacesArray ?? [])
            .filter((space) => (space.pointsArray?.length ?? 0) > 2)
            .map((space) => {
                // /geo delivers the ring as [[lat, lon], …]; GeoJSON wants [lon, lat] — same flip as elsewhere.
                const ordinal = ordinalOf(PARKING_OVERLAY, space.type)
                const rank = ordinal == null ? null : ordinal + 1
                return {
                    type: "Feature",
                    geometry: {
                        type: "Polygon",
                        coordinates: [
                            (space.pointsArray ?? []).map(([lat, lon]) => [
                                lon,
                                lat,
                            ]),
                        ],
                    },
                    properties: {
                        id: space.id,
                        type: space.type ?? null,
                        annotation: space.annotation ?? null,
                        ...(rank ? { ovl: rank } : {}),
                    },
                }
            }),
    })

    /** rank -> colour, from the style-guide table; same shape as `ovlColors()`, different set of rows. */
    const parkingColors = () => {
        const out: Record<number, string> = {}
        for (const b of parkingBuckets()) {
            out[b.rank] = dv(overlayToken(PARKING_OVERLAY, b.rank))
        }
        return out
    }

    function addParkingLayers() {
        if (!map || map.getSource("parking")) {
            return
        }
        map.addSource("parking", { type: "geojson", data: parkingFC(geo) })
        map.addLayer({
            id: "parking-fill",
            type: "fill",
            source: "parking",
            layout: { visibility: "none" },
            paint: {
                "fill-color": ovlMatch(parkingColors(), overlayUnknown()),
                "fill-opacity": [
                    "interpolate",
                    ["linear"],
                    ["zoom"],
                    13,
                    0.55,
                    16,
                    0.72,
                    19,
                    0.8,
                ],
            },
        })
        map.addLayer({
            id: "parking-hatch",
            type: "fill",
            source: "parking",
            filter: asFilter([
                "all",
                ["has", "hatch"],
                ["!=", ["get", "hatch"], "solid"],
            ]),
            layout: { visibility: "none" },
            paint: {
                "fill-pattern": [
                    "match",
                    ["get", "hatch"],
                    "vertical",
                    "lux-hatch-vertical",
                    "horizontal",
                    "lux-hatch-horizontal",
                    "diagonal",
                    "lux-hatch-diagonal",
                    "cross",
                    "lux-hatch-cross",
                    "lux-hatch-vertical",
                ],
                "fill-opacity": [
                    "interpolate",
                    ["linear"],
                    ["zoom"],
                    13,
                    0.55,
                    17,
                    0.85,
                ],
            },
        })
        map.addLayer({
            id: "parking-line",
            type: "line",
            source: "parking",
            layout: { visibility: "none" },
            paint: {
                "line-color": ovlMatch(parkingColors(), overlayUnknown()),
                "line-width": SHAPE_LINE_WIDTH,
                "line-opacity": 0.95,
            },
        })
    }

    /** Visible only while PARKING_TYPE is the chosen layer; otherwise both layers stay off. */
    function applyParking() {
        if (!map || !loaded || !map.getLayer("parking-fill")) {
            return
        }
        const parkingIsOn = parkingOn()
        for (const id of ["parking-fill", "parking-line"]) {
            if (map.getLayer(id)) {
                map.setLayoutProperty(
                    id,
                    "visibility",
                    parkingIsOn ? "visible" : "none",
                )
            }
        }
        if (!parkingIsOn) {
            return
        }
        map.setPaintProperty(
            "parking-fill",
            "fill-color",
            ovlMatch(parkingColors(), overlayUnknown()),
        )
        map.setPaintProperty(
            "parking-line",
            "line-color",
            ovlMatch(parkingColors(), overlayUnknown()),
        )
    }

    function refreshParking() {
        if (!map) {
            return
        }
        if (!map.getSource("parking")) {
            addParkingLayers()
            return
        }
        geojsonSource("parking")!.setData(parkingFC(geo))
    }

    const SUPPLY_AREAS_OVERLAY = "SUPPLY_AREAS"
    const supplyAreasOn = () => overlayPaint?.id === SUPPLY_AREAS_OVERLAY
    const nbhAreasColoured = () => assetsTakeOverlay()
    const supplyStationOf = (props: any): string | null =>
        supplyAreasOn()
            ? (overlayPaint.areaByRank?.[Number(props?.ovl)] ?? null)
            : null

    function wireBackgroundClick() {
        // The station circles are gone, and with them their hover/click handling. What's
        // left is the background click, which clears this map's own read-out. What it does to the
        // SELECTION is not this map's call: `onbackground` goes through the same mode router as any other
        // click, and only the DEFAULT mode falls back to clearing it — FILTER/EHUBSELECTION never reach that
        // branch, so a click on nothing there clears nothing.
        map.on("click", (e) => {
            if (isNetHit(e)) {
                return
            }
            const clickedLayer = clickSmallest(e)
            if (clickedLayer) {
                showCapacityUnder(e)
                if (clickedLayer === "congestie-fill") {
                    onbackground?.({ lng: e.lngLat.lng, lat: e.lngLat.lat })
                }
                return
            }
            if (!drawing?.mode) {
                clearSelection()
            }
            onbackground?.({ lng: e.lngLat.lng, lat: e.lngLat.lat })
        })
    }

    function fitTo(geo: GeoResponse | null) {
        const bounds = new maplibregl.LngLatBounds()
        for (const building of drawnBuildings(geo)) {
            for (const [lat, lon] of building.pointsArray ?? []) {
                bounds.extend([lon, lat])
            }
        }
        for (const gisObject of assetObjectsOf(geo)) {
            if (hasOwnShape(gisObject)) {
                for (const [lat, lon] of gisObject.pointsArray ?? []) {
                    bounds.extend([lon, lat])
                }
            } else {
                bounds.extend([gisObject.lon, gisObject.lat])
            }
        }
        for (const gisObject of nbhAreasOf(geo)) {
            for (const [lat, lon] of gisObject.pointsArray ?? []) {
                bounds.extend([lon, lat])
            }
        }
        for (const node of geo?.gridNodesArray ?? []) {
            if (node.type === "SUBMV") {
                continue
            }
            if ((node.pointsArray?.length ?? 0) > 2) {
                for (const [lat, lon] of node.pointsArray!) {
                    bounds.extend([lon, lat])
                }
            } else {
                bounds.extend([node.lon, node.lat])
            }
        }
        if (bounds.isEmpty()) {
            return false
        }
        // A map without a size yet (mounted in a box that is still hidden) cannot be framed. The area then
        // stays un-framed, and the resize observer frames it as soon as the map has a size.
        if (container.clientWidth === 0 || container.clientHeight === 0) {
            return false
        }
        const options = {
            padding: fitPadding({
                top: pxOf("--lux-header-offset") + RAIL_GUTTER,
                left: pxOf("--lux-dock-left-clear") + RAIL_GUTTER,
                right: pxOf("--lux-dock-right-clear") + RAIL_GUTTER,
                bottom: 80,
            }),
            duration: 0,
            maxZoom: 17,
        }
        if (!map.cameraForBounds(bounds, options)) {
            return false
        }
        map.fitBounds(bounds, options)
        return true
    }

    /** A fit never takes more room around the area than this share of the map's width or height. */
    const MAX_FIT_PADDING_SHARE = 0.7

    /**
     * The room a fit leaves around the area, for the header and the rails, shrunk to the map's own size.
     *
     * That room follows the WINDOW, but the map can be smaller than the window: a model mounted in the LUX
     * Orchestrator sits in a viewport panel of at most ~930 px wide, less than the two rails together (892 px,
     * 1052 px from a 1700 px window). With the full room MapLibre refuses to fit at all, and the map stays on its
     * starting view over the demo area. So each pair of opposite sides gets at most MAX_FIT_PADDING_SHARE of the
     * map: in a small map the area then lies partly under a rail, but it is on screen.
     */
    function fitPadding(padding: { top: number; left: number; right: number; bottom: number }) {
        const horizontal = Math.min(
            1,
            (MAX_FIT_PADDING_SHARE * container.clientWidth) / Math.max(1, padding.left + padding.right),
        )
        const vertical = Math.min(
            1,
            (MAX_FIT_PADDING_SHARE * container.clientHeight) / Math.max(1, padding.top + padding.bottom),
        )
        return {
            top: padding.top * vertical,
            bottom: padding.bottom * vertical,
            left: padding.left * horizontal,
            right: padding.right * horizontal,
        }
    }
    /** The area the camera has already been set to. See `fitIfNewArea`. */
    let fittedDataset: string | null = null
    /**
     * Point the camera at the area — BUT ONLY IF IT IS A DIFFERENT AREA.
     *
     * `/geo` is re-read after EVERY edit (a scenario, a slider), and `getGeo` returns a fresh object each
     * time, so the effect below runs again. If that called `fitBounds` unconditionally, the map would jump
     * back to the whole area on every scenario switch and your rotated, zoomed-in view would be gone.
     * Framing belongs to a NEW area, not to new numbers about the same area.
     *
     * The area only counts as done once it has actually been framed: an empty `/geo` (no points yet) must
     * not cancel the real framing that comes after it.
     */
    function fitIfNewArea(geo: GeoResponse | null) {
        if (fittedDataset === dataset) {
            return
        }
        if (fitTo(geo)) {
            fittedDataset = dataset
        }
    }

    /** A layout CSS var in pixels, `calc()` included: a hidden probe lets the browser resolve it. */
    function pxOf(name: string): number {
        const probe = document.createElement("div")
        probe.style.position = "fixed"
        probe.style.visibility = "hidden"
        probe.style.left = `var(${name}, 0px)`
        container.appendChild(probe)
        const px = probe.offsetLeft
        probe.remove()
        return px
    }

    // Room the fit leaves for the hub banner under the header, and a gutter next to the rails.
    const HUB_BANNER_CLEAR = 76
    const RAIL_GUTTER = 12

    /** Frame the hub's members — their outlines, not just their points — inside the free map area. */
    function fitToHub(members: HubMembers) {
        const bounds = new maplibregl.LngLatBounds()
        const gcIds = new Set(members.gcIds.map(String))
        for (const conn of geo?.connectionsArray ?? []) {
            if (!gcIds.has(String(conn.id))) {
                continue
            }
            bounds.extend([conn.lon, conn.lat])
        }
        for (const gisObject of geo?.gisObjectsArray ?? []) {
            if (!gisObject.gridConnectionIdsArray.some((gcId) => gcIds.has(String(gcId)))) {
                continue
            }
            for (const [lat, lon] of gisObject.pointsArray ?? []) {
                bounds.extend([lon, lat])
            }
        }
        const pandids = new Set(members.pandids.map(String))
        for (const building of drawnBuildings(geo)) {
            if (pandids.has(String(building.id))) {
                for (const [lat, lon] of building.pointsArray ?? []) {
                    bounds.extend([lon, lat])
                }
            }
        }
        if (bounds.isEmpty()) {
            return
        }
        map.fitBounds(bounds, {
            padding: fitPadding({
                top: pxOf("--lux-header-offset") + HUB_BANNER_CLEAR,
                left: pxOf("--lux-dock-left-clear") + RAIL_GUTTER,
                right: pxOf("--lux-dock-right-clear") + RAIL_GUTTER,
                bottom: 80,
            }),
            maxZoom: 17,
            duration: 600,
        })
    }
    // Fit once per hub: when it lands, or lands again with other members after a reconfigure.
    // App re-derives `hub` freely, so this keys on the member list, not the object.
    let fittedHub: string | null = null
    $effect(() => {
        const key = hub ? [...hub.gcIds].map(String).sort().join(",") : null
        if (!key) {
            fittedHub = null
            return
        }
        if (map && loaded && key !== fittedHub) {
            fittedHub = key
            fitToHub(hub!)
        }
    })
    // The cut follows `hub` on its own: a hub can land or go without the selection changing.
    $effect(() => {
        const hubDep = hub // eslint-disable-line no-unused-vars
        if (map && loaded) {
            applyHubFilter()
            applyOverlayPaint()
        }
    })

    // The string branch is still needed, even now that `buildingsFC` builds the features itself and puts
    // `conn_ids` in as a REAL array: MapLibre runs a geojson source through its own vector-tile encoding,
    // which hands a composite property back as JSON text in `e.features`. What goes in is therefore not
    // always what comes out — this is the place that absorbs that.
    const connIdsOf = (props: any) => {
        let ids = props?.conn_ids
        if (typeof ids === "string") {
            try {
                ids = JSON.parse(ids)
            } catch {
                ids = []
            }
        }
        return ids ?? []
    }
    const firstConnId = (props: any) => connIdsOf(props)[0] ?? null
    const selectGisObject = (e: any) => {
        const properties = e.features?.[0]?.properties
        const ids = connIdsOf(properties).map(String)
        const pandid = properties?.pandid
        if (onbuilding && pandid) {
            onbuilding({
                pandid: String(pandid),
                connIds: ids,
                lngLat: { lng: e.lngLat.lng, lat: e.lngLat.lat },
            })
            return
        }
        const id = ids[0] ?? null
        if (id) {
            onselect?.(id)
        }
    }

    function addLayersOnce() {
        if (map.getSource("houses")) {
            return
        }
        // Ground shapes first: parking spaces belong UNDER buildings, and style order is draw order. The buurt
        // vlakken go under those again — they are the ground the parking spaces and the panden lie on.
        addNeighbourhoodLayers()
        addParkingLayers()
        map.addSource("houses", {
            type: "geojson",
            data: buildingsFC(geo),
            promoteId: "pandid",
        })
        map.addSource("grid-nodes", { type: "geojson", data: nodeFC(geo) })

        // 2D footprint (fill) — the default view; a blue shade per building type.
        map.addLayer({
            id: "houses-fill",
            type: "fill",
            source: "houses",
            paint: {
                "fill-color": buildingTypeColor(),
                "fill-opacity":
                    buildingFillOpacity() as unknown as ExpressionSpecification,
            },
        })
        // Hatch layer above the fill: the pattern (not colour) also carries the class — colourblind rule.
        addHatchImages()
        map.addLayer({
            id: "houses-ovl-hatch",
            type: "fill",
            source: "houses",
            filter: asFilter([
                "all",
                ["has", "hatch"],
                ["!=", ["get", "hatch"], "solid"],
            ]),
            layout: { visibility: "none" },
            paint: {
                "fill-pattern": [
                    "match",
                    ["get", "hatch"],
                    "vertical",
                    "lux-hatch-vertical",
                    "horizontal",
                    "lux-hatch-horizontal",
                    "diagonal",
                    "lux-hatch-diagonal",
                    "cross",
                    "lux-hatch-cross",
                    "lux-hatch-vertical",
                ],
                "fill-opacity": HATCH_FILL_OPACITY as ExpressionSpecification,
            },
        })
        // The selection fill — above the map-layer fill and the hatch, so a selected building is visible even
        // with a map layer active. Only the filter moves (applySelection); the colour is fixed, and so is the
        // opacity, except that what lies below a selected station takes it lighter.
        map.addLayer({
            id: "houses-sel-fill",
            type: "fill",
            source: "houses",
            filter: ["in", ["get", "pandid"], ["literal", []]],
            paint: {
                "fill-color": dv("--lux-map-selected"),
                "fill-opacity": SEL_FILL_OPACITY as ExpressionSpecification,
            },
        })
        map.addLayer({
            id: "houses-line",
            type: "line",
            source: "houses",
            paint: {
                "line-color": dv(BUILDING_LINE_TOKEN),
                "line-width": SHAPE_LINE_WIDTH,
                "line-opacity": BUILDING_LINE_OPACITY,
            },
        })
        // Selection outline of the clicked building (thick + accent; a shape cue alongside the fill above).
        map.addLayer({
            id: "houses-sel",
            type: "line",
            source: "houses",
            filter: ["in", ["get", "pandid"], ["literal", []]],
            paint: {
                "line-color": tok("--lux-accent-strong", "#6cc5c9"),
                "line-width": 3,
                "line-opacity": 1,
            },
        })
        // 3D extrusion at 3DBAG height (hidden until 3D/3D+). filter ['has','h'] = buildings with a height only.
        //
        // IN 3D+ THIS IS THE CLICK TARGET, not the display: the roofs sit above it and this layer lies beneath
        // them at opacity 0 (see setViewDim). That is not a side effect but the only way a building can be
        // clicked in 3D+ — roofs.js has no raycaster, and `houses-fill` is off in 3D.
        //
        // WHERE `h` COMES FROM, since WP1. It used to come from the static geojson (3DBAG height per building).
        // That is gone and `/geo` carries no height, so it now comes from `/buildings-3d` — the response that
        // has arrived in 3D+ anyway — through `roofHeights()` in roofs.js. No second source, no extra request,
        // no invented constant. CONSEQUENCE: the click target exists for exactly the buildings 3D+ draws — the
        // shells, and the estimated blocks roofs.js raises for buildings without one (at a default height in an
        // area without any shell). The old fallback "3D+ without roofs shows the visible extrusion" is only
        // reached for an area with no buildings to draw. Real heights for a project without 3DBAG are WP6a in
        // docs/gis-data-from-backend.md.
        map.addLayer({
            id: "houses-ext",
            type: "fill-extrusion",
            source: "houses",
            filter: ["has", "h"],
            layout: { visibility: "none" },
            paint: {
                "fill-extrusion-color": buildingTypeColor(),
                "fill-extrusion-height": ["get", "h"],
                "fill-extrusion-base": 0,
                "fill-extrusion-opacity": 0.9,
            },
        })
        // Transformers stay on top: HVMV accent-strong, rest accent-fill (a map layer recolours).
        map.addLayer({
            id: "grid-nodes",
            type: "fill",
            source: "grid-nodes",
            paint: {
                "fill-color": gnTypeColor(),
            },
        })
        map.addLayer({
            id: "grid-nodes-line",
            type: "line",
            source: "grid-nodes",
            layout: { "line-join": "round" },
            paint: {
                "line-width": nodeLineWidth(NODE_LINE_WIDTH),
                "line-color": tok("--lux-surface", "#1d1d1b"),
            },
        })

        wireInteractions()
        wireBackgroundClick()
        addDrawingLayers()
    }

    //
    const DRAW_RED = "#ff0000"
    const vertexFC = (): LooseFC => ({
        type: "FeatureCollection",
        features: (drawing?.vertices ?? []).map((v: any, i: number) => ({
            type: "Feature",
            geometry: { type: "Point", coordinates: [v.lng, v.lat] },
            properties: { i },
        })),
    })
    const previewFC = (): LooseFC => {
        const ring = (drawing?.preview ?? []).map((v: any) => [v.lng, v.lat])
        if (ring.length < 3) {
            return { type: "FeatureCollection", features: [] }
        }
        return {
            type: "FeatureCollection",
            features: [
                {
                    type: "Feature",
                    geometry: {
                        type: "Polygon",
                        coordinates: [[...ring, ring[0]]],
                    },
                    properties: {},
                },
            ],
        }
    }

    function addDrawingLayers() {
        if (map.getSource("cgc-preview")) {
            return
        }
        map.addSource("cgc-preview", { type: "geojson", data: previewFC() })
        map.addSource("cgc-vertices", { type: "geojson", data: vertexFC() })
        map.addLayer({
            id: "cgc-preview-fill",
            type: "fill",
            source: "cgc-preview",
            paint: { "fill-color": DRAW_RED, "fill-opacity": 0.2 },
        })
        map.addLayer({
            id: "cgc-preview-line",
            type: "line",
            source: "cgc-preview",
            paint: {
                "line-color": DRAW_RED,
                "line-width": 1.5,
                "line-dasharray": [2, 1.5],
            },
        })
        map.addLayer({
            id: "cgc-vertices",
            type: "circle",
            source: "cgc-vertices",
            paint: {
                "circle-radius": 4,
                "circle-color": DRAW_RED,
                "circle-stroke-width": 1.5,
                "circle-stroke-color": tok("--lux-on-accent", "#ffffff"),
            },
        })
        raiseMarkers()
    }

    function refreshDrawing() {
        if (!map || !loaded) {
            return
        }
        if (!map.getSource("cgc-preview")) {
            addDrawingLayers()
            return
        }
        geojsonSource("cgc-preview")!.setData(previewFC())
        geojsonSource("cgc-vertices")!.setData(vertexFC())
    }

    function layerClickAllowed(layer: string) {
        const mode = drawing?.mode ?? null
        if (!mode) {
            return true
        }
        if (mode === "REMOVE") {
            return layer === "asset"
        }
        return (
            (drawing?.phase ?? "polygon") === "transformer" && layer === "node"
        )
    }

    /** A click on a transformer selects the transformer, whatever shape lies under it. */
    function transformerTakesClick(e: maplibregl.MapMouseEvent) {
        return (
            layerClickAllowed("node")
            && !!map.getLayer("grid-nodes")
            && map.queryRenderedFeatures(e.point, { layers: ["grid-nodes"] })
                .length > 0
        )
    }

    // While an asset is placed, the cursor stays a crosshair. While its substation is picked, the cursor is
    // the normal one, and only a transformer turns it into a hand.
    function isPickingTransformer() {
        return drawing?.mode === "ADD" && drawing.phase === "transformer"
    }
    function showHoverCursor(layer: string) {
        const canvas = map.getCanvas()
        if (isPickingTransformer()) {
            canvas.style.cursor = layerClickAllowed(layer) ? "pointer" : ""
        } else if (drawing?.mode === "ADD") {
            canvas.style.cursor = "crosshair"
        } else {
            canvas.style.cursor = "pointer"
        }
    }
    function showRestCursor() {
        map.getCanvas().style.cursor =
            drawing?.mode && !isPickingTransformer() ? "crosshair" : ""
    }

    function wireInteractions() {
        // No hover popup (too distracting): mouse-over does nothing. The cursor becomes a hand over anything
        // with data, and a click opens that connection's detail card.
        // A building click is the only entry point into the click chain. One connection => select it
        // directly; more than one => the address picker. The hit test stays MapLibre's; MapView decides
        // nothing about the selection itself.
        const clickHouse = (e: any) => {
            const feature = e.features?.[0]
            if (!feature) {
                return
            }
            if (!layerClickAllowed("building")) {
                return
            }
            if (transformerTakesClick(e)) {
                return
            }
            markNetHit(e)
            const stationId = supplyStationOf(feature.properties)
            if (stationId) {
                onselectnode?.(stationId)
                return
            }
            const ids = connIdsOf(feature.properties).map(String)
            const pandid = String(feature.properties?.pandid ?? "")
            if (onbuilding) {
                onbuilding({
                    pandid,
                    connIds: ids,
                    lngLat: { lng: e.lngLat.lng, lat: e.lngLat.lat },
                })
                return
            }
            const id = ids[0] ?? null
            if (id) {
                onselect?.(id)
            }
        }
        for (const layerId of ["houses-fill", "houses-ext"]) {
            map.on("mouseenter", layerId, () => showHoverCursor("building"))
            map.on("mouseleave", layerId, showRestCursor)
            onLayerClick(layerId, "building", clickHouse)
        }
        // Model transformer node: click opens its per-scope detail panel. Registered after the building
        // handlers so a transformer wins on overlap; _netHit stops the background click from clearing it.
        map.on("mouseenter", "grid-nodes", () => showHoverCursor("node"))
        map.on("mouseleave", "grid-nodes", showRestCursor)
        onLayerClick("grid-nodes", "node", (e) => {
            const feature = e.features?.[0]
            if (!feature) {
                return
            }
            if (!layerClickAllowed("node")) {
                return
            }
            markNetHit(e)
            onselectnode?.(feature.properties.id)
        })
    }

    function refreshData() {
        geojsonSource("houses")?.setData(buildingsFC(geo))
        geojsonSource("grid-nodes")?.setData(nodeFC(geo))
        refreshNeighbourhoods()
        refreshParking()
    }

    // View: 2D (flat), 3D (extrusion + isometric tilt), 3D+ (real LoD2.2 roofs).
    let roofsOn = false
    /**
     * Puts the point layers back on top, so a transformer is never hidden under another shape.
     *
     * Why this is needed: style order is draw order, and a layer added later lands on top of the ones
     * before it. The asset shapes, the public chargers and the 3D+ roofs are all added after the point
     * layers, so each of them calls this once it is on the map. The roof layer is `renderingMode: '3d'`;
     * MapLibre draws everything after the first 3D layer without a depth test, purely in style order, so
     * "on top" here literally means "later in the list".
     *
     * `moveLayer(id)` with no second argument puts a layer at the back of the list, which is the top of
     * the map.
     */
    function raiseMarkers() {
        if (!map) {
            return
        }
        for (const id of MARKER_LAYERS) {
            if (map.getLayer(id)) {
                map.moveLayer(id)
            }
        }
    }

    // Layers drawn through the `MapLayer` interface: the cables and a project's own. Remove them when the
    // dataset changes, because their data belongs to one area.
    const readLuxContext = getLuxContextReader()
    interface DrawnMapLayer {
        readonly dataset: string | undefined
        /** Once set, late calls from the layer's async code do nothing. */
        removed: boolean
        removeFromMap: () => void
        readonly addedLayerIds: string[]
        /** So the basemap goes in below them. */
        readonly bottomLayerIds: string[]
        /** Layers with an `onFeatureClick` handler. */
        readonly clickableLayerIds: string[]
        readonly resultsListeners: Set<(context: LuxContext) => void>
        readonly geoListeners: Set<(geo: GeoResponse | null) => void>
        readonly basemapListeners: Set<(pale: boolean) => void>
    }
    const drawnMapLayers = new Map<string, DrawnMapLayer>()
    /** Set with `setLegend`, by layer id. */
    let mapLayerLegends = $state<
        Record<string, readonly MapLayerLegendRow[]>
    >({})
    const showOverlayHoverCursor = () => showHoverCursor("overlay")
    const paleBasemap = () => base(basemap).pale

    function addMapLayer(layer: MapLayer) {
        const drawnLayer: DrawnMapLayer = {
            dataset,
            removed: false,
            removeFromMap: () => {},
            addedLayerIds: [],
            bottomLayerIds: [],
            clickableLayerIds: [],
            resultsListeners: new Set(),
            geoListeners: new Set(),
            basemapListeners: new Set(),
        }
        const listenTo = <T,>(listeners: Set<T>, listener: T) => {
            if (drawnLayer.removed) {
                return () => {}
            }
            listeners.add(listener)
            return () => listeners.delete(listener)
        }
        const context: MapLayerContext = {
            current: readLuxContext,
            addLayer: (layerSpecification, position = "top") => {
                if (drawnLayer.removed) {
                    return
                }
                drawnLayer.addedLayerIds.push(layerSpecification.id)
                if (position === "bottom") {
                    map.addLayer(
                        layerSpecification,
                        GROUND_ORDER.find((id) => map.getLayer(id)),
                    )
                    drawnLayer.bottomLayerIds.push(layerSpecification.id)
                    bottomLayerIds.push(layerSpecification.id)
                } else {
                    map.addLayer(
                        layerSpecification,
                        TOP_LAYER_CEILING.find((id) => map.getLayer(id)),
                    )
                }
                raiseMarkers()
            },
            setLegend: (rows) => {
                if (!drawnLayer.removed) {
                    mapLayerLegends[layer.id] = rows
                }
            },
            geo: () => geo,
            onGeoChange: (listener) =>
                listenTo(drawnLayer.geoListeners, listener),
            paleBasemap,
            onBasemapChange: (listener) =>
                listenTo(drawnLayer.basemapListeners, listener),
            onResultsChange: (listener) =>
                listenTo(drawnLayer.resultsListeners, listener),
            onFeatureClick: (layerId, handler) => {
                if (drawnLayer.removed) {
                    return
                }
                // Allow one handler per layer id. Replacing another layer's handler would break its clicks.
                if (layerClicks.has(layerId)) {
                    console.error(
                        `mapLayers: clicks on "${layerId}" are already handled`,
                    )
                    return
                }
                drawnLayer.clickableLayerIds.push(layerId)
                map.on("mouseenter", layerId, showOverlayHoverCursor)
                map.on("mouseleave", layerId, showRestCursor)
                onLayerClick(layerId, "overlay", (event) =>
                    handler(event.features[0]),
                )
            },
        }
        // Store the layer before adding it, so switching it off still cleans up if adding fails halfway.
        drawnMapLayers.set(layer.id, drawnLayer)
        const sourceIdsBefore = new Set(Object.keys(map.getStyle().sources))
        try {
            drawnLayer.removeFromMap = layer.addToMap(map, context)
        } catch (error) {
            console.error(`mapLayers: adding layer "${layer.id}" failed`, error)
            // Clean up, or switching it on again fails on a source that already exists.
            const addedSourceIds = Object.keys(map.getStyle().sources).filter(
                (sourceId) => !sourceIdsBefore.has(sourceId),
            )
            drawnLayer.removeFromMap = () => {
                for (const layerId of drawnLayer.addedLayerIds) {
                    if (map.getLayer(layerId)) {
                        map.removeLayer(layerId)
                    }
                }
                for (const sourceId of addedSourceIds) {
                    if (map.getSource(sourceId)) {
                        map.removeSource(sourceId)
                    }
                }
            }
        }
        raiseMarkers()
    }

    function removeMapLayer(id: string) {
        const drawnLayer = drawnMapLayers.get(id)
        if (!drawnLayer) {
            return
        }
        drawnLayer.removed = true
        drawnMapLayers.delete(id)
        delete mapLayerLegends[id]
        for (const layerId of drawnLayer.clickableLayerIds) {
            layerClicks.delete(layerId)
            map.off("mouseenter", layerId, showOverlayHoverCursor)
            map.off("mouseleave", layerId, showRestCursor)
        }
        bottomLayerIds = bottomLayerIds.filter(
            (layerId) => !drawnLayer.bottomLayerIds.includes(layerId),
        )
        try {
            drawnLayer.removeFromMap()
        } catch (error) {
            console.error(`mapLayers: removing layer "${id}" failed`, error)
        }
    }

    function syncMapLayers(
        shownLayers: readonly MapLayer[],
        openDataset: string | undefined,
    ) {
        if (!loaded) {
            return
        }
        const shownIds = new Set(shownLayers.map((layer) => layer.id))
        for (const [id, drawnLayer] of [...drawnMapLayers]) {
            if (!shownIds.has(id) || drawnLayer.dataset !== openDataset) {
                removeMapLayer(id)
            }
        }
        for (const layer of shownLayers) {
            if (!drawnMapLayers.has(layer.id)) {
                addMapLayer(layer)
            }
        }
    }
    $effect(() => {
        const shownLayers = shownMapLayers
        const openDataset = dataset
        untrack(() => syncMapLayers(shownLayers, openDataset))
    })

    /** A failing listener doesn't stop the others. */
    function notifyMapLayers<T>(
        listenersOf: (drawnLayer: DrawnMapLayer) => Set<(value: T) => void>,
        value: T,
    ) {
        for (const drawnLayer of drawnMapLayers.values()) {
            for (const listener of listenersOf(drawnLayer)) {
                try {
                    listener(value)
                } catch (error) {
                    console.error("mapLayers: a listener failed", error)
                }
            }
        }
    }
    const notifyGeoListeners = () =>
        notifyMapLayers((drawnLayer) => drawnLayer.geoListeners, geo)
    const notifyBasemapListeners = () =>
        notifyMapLayers(
            (drawnLayer) => drawnLayer.basemapListeners,
            paleBasemap(),
        )
    const shownResults = $derived(readLuxContext().results)
    $effect(() => {
        void shownResults
        untrack(() =>
            notifyMapLayers(
                (drawnLayer) => drawnLayer.resultsListeners,
                readLuxContext(),
            ),
        )
    })

    /**
     * Mount the 3D+ roofs and set `roofsOn`. Returns `false` if the area changed while loading — that result
     * is then stale and the caller must do nothing further with it.
     *
     * `force` re-fetches the geometry even though the layer is already up: that is what a scenario switch
     * needs, because there WHICH buildings are drawn changes without the view changing.
     */
    async function mountRoofs(force = false) {
        const forDataset = dataset
        // The footprints go along so roofs.js can draw an estimated block for a building without a shell.
        const mounted = await roofsShow(
            map,
            forDataset,
            tok("--lux-accent-fill", "#007e84"),
            drawnBuildings(geo),
            force,
        ).catch(() => false)
        // If the area changes while the geometry loads, this result is stale: writing it into `roofsOn` anyway
        // turned a successful new mount back to `false`, and 3D+ looked empty.
        if (forDataset !== dataset) {
            return false
        }
        roofsOn = mounted
        // The heights only exist AFTER this mount, and `houses-ext` — 3D+'s click target — reads them from the
        // feature property `h`. So rewrite the source, in both directions: on a successful mount they are added,
        // on a failed one they belong out. Without this the first 3D+ switch stays click-less.
        if (map.getSource("houses")) {
            geojsonSource("houses")!.setData(buildingsFC(geo))
        }
        if (roofsOn) {
            raiseMarkers()
            applyRoofColors()
        }
        return true
    }

    async function setViewDim(dim: string) {
        if (!map || !loaded) {
            return
        }
        const is3d = dim === "3d" || dim === "3dplus"
        const wantRoofs = dim === "3dplus"

        // Roofs (3D+): try to show them. If that works, the extrusion stays in the stack but invisible
        // (opacity 0) as the hover/click target UNDER the roofs — since WP1 it takes its height from that same
        // response (see `houses-ext` in addLayersOnce).
        //
        // THE FALLBACK BELOW HAS BECOME AN EMPTY SHELL. "If the area has no 3D, fall back to the visible
        // extrusion so 3D+ is never an empty map" — that worked when the height came from a DIFFERENT file than
        // the roofs. Now they come from the same response, so no roofs = no heights = an empty extrusion. The
        // lines stay because they will be correct again as soon as WP6a sources the height elsewhere; what is
        // gone is the promise.
        if (wantRoofs) {
            if (!(await mountRoofs())) {
                return
            } // gebied gewisseld tijdens het laden; deze uitkomst is oud
        } else if (roofsOn) {
            roofsHide(map)
            roofsOn = false
        }
        const roofsShown = wantRoofs && roofsOn

        if (map.getLayer("houses-fill")) {
            map.setLayoutProperty(
                "houses-fill",
                "visibility",
                is3d ? "none" : "visible",
            )
        }
        if (map.getLayer("houses-line")) {
            map.setLayoutProperty(
                "houses-line",
                "visibility",
                is3d ? "none" : "visible",
            )
        }
        // The two selection layers are 2D fills; in 3D(+) the extrusion/roof carries the selection colour instead.
        if (map.getLayer("houses-sel-fill")) {
            map.setLayoutProperty(
                "houses-sel-fill",
                "visibility",
                is3d ? "none" : "visible",
            )
        }
        if (map.getLayer("houses-sel")) {
            map.setLayoutProperty(
                "houses-sel",
                "visibility",
                is3d ? "none" : "visible",
            )
        }
        if (map.getLayer("houses-ext")) {
            map.setLayoutProperty(
                "houses-ext",
                "visibility",
                is3d ? "visible" : "none",
            )
            map.setPaintProperty(
                "houses-ext",
                "fill-extrusion-opacity",
                roofsShown ? 0 : 0.9,
            )
        }

        // Camera: only the pitch changes (isometric for 3D(+), flat for 2D). Bearing/zoom/center stay put so
        // orientation survives switching between 2D/3D/3D+.
        map.easeTo({ pitch: is3d ? 60 : 0, duration: 900 })
    }

    function applyLight() {
        if (!map || !loaded) {
            return
        }
        map.setLight({
            anchor: "map",
            position: [1.15, 160, 30],
            color: "#ffffff",
            intensity: 0.5,
        })
    }

    function retokenize() {
        if (!map) {
            return
        }
        if (map.getLayer("grid-nodes-line")) {
            map.setPaintProperty(
                "grid-nodes-line",
                "line-color",
                tok("--lux-surface", "#1d1d1b"),
            )
        }
        // Building and node colours live in applyOverlay: it picks between the LUX tokens (DEFAULT) and the
        // map-layer scale, so a theme switch doesn't override an active map layer.
        applyOverlay()
        applySelection()
    }

    onMount(() => {
        map = new maplibregl.Map({
            container,
            style: baseStyle(),
            center: [4.705, 52.514],
            zoom: 13,
            maxPitch: 75,
            canvasContextAttributes: { antialias: true },
            // No MapLibre attribution control of its own: the source text plus the ⓘ toggle became one plain
            // attribution line in the map's bottom-right corner, below in this file. The attribution itself
            // doesn't disappear — `refreshSources()` reads the same `sources[*].attribution` that control
            // would show.
            attributionControl: false,
        })
        if (typeof window !== "undefined") {
            window.__zeroMap = map
        } // debug handle
        // Any style/source change (basemap swap, layer added) can change the source list.
        map.on("styledata", refreshSources)
        map.on("zoomend", () => {
            legendZoom = map.getZoom()
        })
        // The grid nodes and charging stations the map draws itself have their size in pixels, so their
        // shapes are rebuilt as the zoom changes.
        map.on("zoom", () => {
            geojsonSource("grid-nodes")?.setData(nodeFC(geo))
            if (assetObjectsOf(geo).some((gisObject) => !hasOwnShape(gisObject))) {
                geojsonSource("gis-assets")?.setData(gisAreasFC(geo))
            }
        })
        map.on("load", () => {
            loaded = true
            map.resize()
            addLayersOnce() // overlays first...
            applyBase(basemap) // ...then the basemap underneath them
            applyLight()
            refreshSources()
            if (geo) {
                refreshData()
                fitIfNewArea(geo)
            }
            if (congestie) {
                addCongestieLayers()
            }
            if (storingen) {
                addStoringenLayers()
            }
            if (feeders) {
                addFeederLayers()
            }
            if (chargers) {
                addChargerLayers()
            }
            if (geo) {
                addGisAssetLayers()
            }
            applyOverlay()
            applySelection()
            if (viewDim !== "2d") {
                setViewDim(viewDim)
            }
            syncMapLayers(shownMapLayers, dataset)
        })
        // A resize also frames an area that could not be framed yet, because the map had no size then.
        const resizeObserver = new ResizeObserver(() => {
            map?.resize()
            if (loaded && geo) {
                fitIfNewArea(geo)
            }
        })
        resizeObserver.observe(container)
        setTimeout(() => map?.resize(), 300)
        // Follow the theme toggle: re-tokenise vector colours (App handles the basemap swap via the basemap prop).
        const themeObserver = new MutationObserver(() => retokenize())
        themeObserver.observe(uiRoot(), {
            attributes: true,
            attributeFilter: ["data-theme"],
        })
        // The clock timer lives in the store so the button can start it without knowing about the map, so it
        // must be stopped here too: once the map is gone there's nothing left to light.
        return () => {
            livePause()
            themeObserver.disconnect()
            resizeObserver.disconnect()
            for (const id of [...drawnMapLayers.keys()]) {
                removeMapLayer(id)
            }
            map?.remove()
        }
    })

    // React to prop changes (each effect reads only its own state -> no cross-triggers).
    $effect(() => {
        const nextBasemap = basemap
        if (map && loaded) {
            applyBase(nextBasemap)
        }
    })
    $effect(() => {
        const nextViewDim = viewDim
        if (map && loaded) {
            setViewDim(nextViewDim)
        }
    })
    // (An effect used to sit here that pushed the BAG footprints into roofs.js, because the 3D+ layer had to
    // reconstruct from them which triangle belonged to which building. `/buildings-3d` delivers the surfaces
    // per building, so that link — and this second data source for it — no longer exists.)
    $effect(() => {
        const nextGeo = geo
        if (!map || !loaded || !nextGeo) {
            return
        }
        refreshData()
        notifyGeoListeners()
        refreshGisAssets() // /geo is opnieuw gelezen: welke assets AAN staan kan veranderd zijn
        // What is hidden comes with /geo too, and the see-through look and the dashes only paint while there is any.
        untrack(applyOverlayPaint)
        // ...and that applies just as much to the BUILDINGS. A scenario can pause a connection; the server only
        // draws a building while one is active, so if 3D+ is on the geometry has to be fetched again. App reads
        // /geo after every edit, so this effect is exactly the moment. `force` bypasses the "already mounted"
        // gate, which would otherwise filter out precisely this change.
        if (roofsOn) {
            mountRoofs(true)
        }
        fitIfNewArea(nextGeo) // alleen bij een ANDER gebied — zie fitIfNewArea
    })
    $effect(() => {
        const chargersDep = chargers // eslint-disable-line no-unused-vars
        if (!map || !loaded || !chargersDep) {
            return
        }
        if (map.getSource("chargers")) {
            refreshChargers()
        } else {
            addChargerLayers()
        }
    })
    $effect(() => {
        const showChargersDep = showChargers
        if (map && loaded && map.getLayer("chargers")) {
            map.setLayoutProperty(
                "chargers",
                "visibility",
                showChargersDep && !hub ? "visible" : "none",
            )
        }
    }) // eslint-disable-line no-unused-vars
    $effect(() => {
        const congestieDep = congestie // eslint-disable-line no-unused-vars
        if (!map || !loaded || !congestieDep) {
            return
        }
        if (map.getSource("congestie")) {
            refreshCongestie()
        } else {
            addCongestieLayers()
        }
    })
    $effect(() => {
        const showCongestieDep = showCongestie,
            congModeDep = congMode,
            congSourceDep = congSource,
            selectedAreaDep = selectedCapacityArea()
        if (map && loaded) {
            applyCongestie()
        }
    }) // eslint-disable-line no-unused-vars
    $effect(() => {
        const storingenDep = storingen // eslint-disable-line no-unused-vars
        if (!map || !loaded || !storingenDep) {
            return
        }
        if (map.getSource("storingen")) {
            refreshStoringen()
        } else {
            addStoringenLayers()
        }
    })
    $effect(() => {
        const showStoringenDep = showStoringen
        if (map && loaded) {
            applyStoringenVisibility()
        }
    }) // eslint-disable-line no-unused-vars
    $effect(() => {
        const feedersDep = feeders // eslint-disable-line no-unused-vars
        if (!map || !loaded || !feedersDep) {
            return
        }
        if (map.getSource("feeders")) {
            refreshFeeders()
        } else {
            addFeederLayers()
        }
    })
    $effect(() => {
        const showFeedersDep = showFeeders,
            feederLevelDep = feederLevel
        if (map && loaded) {
            applyFeeders()
        }
    }) // eslint-disable-line no-unused-vars
    // Map-layer choice: re-set the colours in one go.
    $effect(() => {
        const overlayPaintDep = overlayPaint
        if (map && loaded) {
            applyOverlay()
        }
    }) // eslint-disable-line no-unused-vars
    $effect(() => {
        const drawingDep = drawing // eslint-disable-line no-unused-vars
        if (!map || !loaded) {
            return
        }
        refreshDrawing()
        showRestCursor()
    })
    // Selection (building + its connections + the active address).
    $effect(() => {
        const selectionDep = selection,
            geoDep = geo
        if (map && loaded) {
            applySelection()
        }
    }) // eslint-disable-line no-unused-vars

    // ── Z3 — WHAT THE LEGEND ABOVE THE MAP SHOWS ──────────────────────────────────────────────────────
    // The original puts a "LEGENDA" box under the map with four rows and their counts:
    // Selection · Detailed company: 13 · Standard company: 208 · Other buildings
    // (screenshots-anylogic\chrome_qj2sOwbncI.png). We take over its SHAPE — class + name + count — but
    // only for the classes this map actually draws: under DEFAULT, `houses-fill` paints every building
    // type in its own shade (lib/map/buildingTypes.ts), and each type on the map gets a row.
    //
    // The counts are derived, not tallied during drawing: once per data change.
    // While a hub stands the legend counts its members only, because that is all the map draws.
    const legendBuildings = $derived.by(() => {
        const all = drawnBuildings(geo)
        if (!hub) {
            return all
        }
        const members = new Set(hubPandIds())
        return all.filter((building) => members.has(String(building.id)))
    })
    const legendBuildingCount = $derived(legendBuildings.length)
    // The zoom level at the end of the last zoom, so a swatch can take the fill opacity the map paints at.
    let legendZoom = $state(13)
    /** The 2D fill is translucent, so the swatch takes its opacity at the current zoom. The 3D extrusion and
     *  roofs are drawn nearly opaque and lit by the sun, so there the swatch stays solid. */
    const buildingSwatchOpacity = $derived(
        viewDim === "2d" ? buildingFillOpacityAt(legendZoom) : 1,
    )
    /** Drawn buildings per DEFAULT building type; the `null` key counts those without one. */
    const legendBuildingTypeCounts = $derived.by(() => {
        const counts = new Map<string | null, number>()
        for (const building of legendBuildings) {
            const type =
                overlayPaint?.buildingTypes?.[String(building.id)] ?? null
            counts.set(type, (counts.get(type) ?? 0) + 1)
        }
        return counts
    })
    /**
     * The grid nodes, counted per type. The legend only reads the types the map draws (see nodeFC). A grid node
     * with several locations is in /geo once per location, and counts once.
     */
    const legendNodeCounts = $derived.by(() => {
        const idsPerType = new Map<string, Set<string>>()
        for (const node of geo?.gridNodesArray ?? []) {
            const type = node.type ?? ""
            const ids = idsPerType.get(type) ?? new Set<string>()
            ids.add(String(node.id))
            idsPerType.set(type, ids)
        }
        const counts = new Map<string, number>()
        for (const [type, ids] of idsPerType) {
            counts.set(type, ids.size)
        }
        return counts
    })
    const hubGcIdSet = $derived(hub ? new Set(hubGcIds()) : null)
    const legendAssets = $derived.by(() => {
        const all = assetConnectionsOf(geo)
        return hubGcIdSet
            ? all.filter((conn) => hubGcIdSet.has(String(conn.id)))
            : all
    })
    /** The loose assets on the map, counted per kind. */
    const legendAssetCounts = $derived.by(() => {
        const counts = new Map<string, number>()
        for (const conn of legendAssets) {
            const type = conn.gisType ?? ""
            counts.set(type, (counts.get(type) ?? 0) + 1)
        }
        return counts
    })
    const legendAssetObjects = $derived.by(() => {
        const all = assetObjectsOf(geo)
        return hubGcIdSet
            ? all.filter((gisObject) => gisObject.gridConnectionIdsArray.some((gcId) => hubGcIdSet.has(String(gcId))))
            : all
    })
    const legendNeighbourhoods = $derived.by(() => {
        const all = nbhAreasOf(geo)
        return hubGcIdSet
            ? all.filter((gisObject) => gisObject.gridConnectionIdsArray.some((gcId) => hubGcIdSet.has(String(gcId))))
            : all
    })
    const legendNeighbourhoodCount = $derived(legendNeighbourhoods.length)
    /** The drawn buildings and assets whose data is hidden, each counted once. */
    const legendHiddenCount = $derived(
        new Set(
            [
                ...legendBuildings.map((building) => building.id),
                ...legendAssetObjects.map((gisObject) => gisObject.id),
            ].filter((id) => !!id && hidden.shapes.has(String(id))),
        ).size,
    )
    // How many buildings are coloured as selection (`houses-sel-fill` + `houses-sel`)? One for a building
    // click, more for a filter selection.
    const legendSelCount = $derived(
        selection?.pandids?.length
            ? selection.pandids.length
            : selection?.pandid
              ? 1
              : 0,
    )
    // "Sources": the attribution line under the zoom buttons, instead of MapLibre's own text and ⓘ toggle.
    // The list isn't written by hand — it's read from the map style's own sources
    // (`map.getStyle().sources[*].attribution`), the exact same input MapLibre's own AttributionControl
    // would show, which is why `attributionControl: false` is safe in the constructor: this replaces the
    // display, not the attribution itself. Adding a source later just means one more `attribution:` on it;
    // this list picks it up automatically. Order: the basemap ('base') first, then the rest in style order,
    // duplicates removed.
    const BASE_SOURCE_ID = "base"
    let mapSources = $state<{ id: string; text: string; isBase: boolean }[]>([])
    function refreshSources() {
        if (!map) {
            return
        }
        let style: any
        try {
            style = map.getStyle()
        } catch {
            return
        } // style not ready yet: the next styledata picks it up
        const entries = Object.entries(
            (style?.sources ?? {}) as Record<string, any>,
        )
        const result: { id: string; text: string; isBase: boolean }[] = []
        for (const [id, source] of entries) {
            const text =
                typeof source?.attribution === "string"
                    ? source.attribution.trim()
                    : ""
            if (!text) {
                continue
            }
            result.push({ id, text, isBase: id === BASE_SOURCE_ID })
        }
        result.sort((a, b) => Number(b.isBase) - Number(a.isBase))
        const seen = new Set<string>()
        const deduped = result.filter((entry) =>
            seen.has(entry.text) ? false : (seen.add(entry.text), true),
        )
        // Only write if something actually changed: `styledata` fires often.
        if (
            deduped.length !== mapSources.length
            || deduped.some(
                (entry, index) => entry.text !== mapSources[index]?.text,
            )
        ) {
            mapSources = deduped
        }
    }

    // The chosen map layer in the legend: the layer already coloured the buildings, but the legend used to
    // stay silent about it, so colour alone carried the meaning until high zoom (where the rank number
    // appears on the building). This group adds the two colourless carriers: the class name in words and
    // the count in digits.
    const overlayId = $derived(overlayPaint?.id ?? "DEFAULT")
    const overlayOn = $derived(!!overlayId && overlayId !== "DEFAULT")
    /** The chosen layer colours the loose assets too, so they have no row of their own. */
    const assetsColoured = $derived(overlayOn && coloursAssets(overlayId))
    /** The chosen layer colours the transformers too, so they have no row of their own. */
    const nodesColoured = $derived(
        overlayOn && Object.keys(overlayPaint?.nodeRanks ?? {}).length > 0,
    )
    const nbhColoured = $derived(assetsColoured)
    const gisObjectIds = $derived(new Set((geo?.gisObjectsArray ?? []).map((gisObject) => gisObject.id).filter((gisObjectId): gisObjectId is string => !!gisObjectId)))
    const shownGisObjectIds = $derived(new Set([...(assetsColoured ? legendAssetObjects : []), ...(nbhColoured ? legendNeighbourhoods : [])].map((gisObject) => gisObject.id).filter((gisObjectId): gisObjectId is string => !!gisObjectId)))
    // Counted from the same rank table the map paints with, so the legend can't quote a different
    // number than what's on screen. Under a hub, only the members are on screen.
    const overlayCounts = $derived.by(() => {
        const counts = new Map()
        const pandIds = hub ? new Set(hubPandIds()) : null
        for (const [mapObjectId, rank] of Object.entries(
            overlayPaint?.ranks ?? {},
        )) {
            if (gisObjectIds.has(mapObjectId)) {
                if (!shownGisObjectIds.has(mapObjectId)) {
                    continue
                }
            } else if (pandIds && !pandIds.has(mapObjectId)) {
                continue
            }
            counts.set(rank, (counts.get(rank) ?? 0) + 1)
        }
        // PARKING_TYPE also colours parking spaces, which aren't in `ranks` (that's buildings). The legend
        // counts what the layer draws, so both — otherwise a class that only occurs on shapes would always
        // show a 0 while the map still draws it.
        if (overlayId === "PARKING_TYPE") {
            for (const space of geo?.parkingSpacesArray ?? []) {
                const ordinal = ordinalOf("PARKING_TYPE", space.type)
                if (ordinal != null) {
                    counts.set(ordinal + 1, (counts.get(ordinal + 1) ?? 0) + 1)
                }
            }
        }
        return counts
    })
    /** What the "no value" row is measured against: everything this layer can colour. */
    const legendUnitCount = $derived(
        legendBuildingCount
            + (overlayId === "PARKING_TYPE"
                ? (geo?.parkingSpacesArray ?? []).length
                : 0)
            + (assetsColoured ? legendAssetObjects.length : 0)
            + (nbhColoured ? legendNeighbourhoodCount : 0),
    )
    /** The ⓘ of a legend group, headed by the name of what it explains. No texts, no ⓘ. */
    const legendInfo = (
        name: string,
        text: InfoText | null | undefined,
    ): LegendGroup["info"] => (text ? { name, text } : undefined)
    // The two groups that are always there explain the plain map: its buildings and its stations.
    const BUILDINGS_INFO: LayerInfo = {
        what: "mapLegend.info.buildings.what",
        read: "mapLegend.info.buildings.read",
    }
    const STATIONS_INFO: LayerInfo = {
        what: "mapLegend.info.stations.what",
        read: "mapLegend.info.stations.read",
    }
    const overlayLegendGroup = $derived.by((): LegendGroup | null => {
        if (!overlayOn) {
            return null
        }
        const counts = overlayCounts
        const rows: MapLegendRow[] = []
        if (overlayId === "GRID_NEIGHBOURS") {
            // Which rings exist comes from App (`ringByRank`), not from `nodeRanks` — that also holds the
            // ring's transformers.
            const ringByRank: Record<number, string> =
                overlayPaint?.ringByRank ?? {}
            const ranks = Object.keys(ringByRank)
                .map(Number)
                .sort((a, b) => a - b)
            for (const rank of ranks) {
                const count = counts.get(rank) ?? 0
                if (!count) {
                    continue
                }
                rows.push({
                    label: ringByRank[rank],
                    shape: "square",
                    color: overlayVar(overlayId, rank),
                    count,
                })
            }
        } else if (overlayPaint?.areaByRank != null) {
            const areaByRank: Record<number, string> =
                overlayPaint?.areaByRank ?? {}
            const ranks = Object.keys(areaByRank)
                .map(Number)
                .sort((a, b) => a - b)
            const heatGridLevel: HeatGridLevel = overlayPaint?.heatGridLevel ?? "ROOT"
            if (overlayId === "HEAT_GRID" && ranks.length > COLOUR_SLOTS) {
                const slots = [...new Set(ranks.map(colourSlotOf))].sort((a, b) => a - b)
                rows.push({
                    label: `${ranks.length} ${t(HEAT_GRID_MANY_KEYS[heatGridLevel])}`,
                    shape: "square",
                    colors: slots.map((slot) => overlayVar(overlayId, slot)),
                    count: ranks.reduce((sum, rank) => sum + (counts.get(rank) ?? 0), 0),
                })
            } else {
                for (const rank of ranks) {
                    rows.push({
                        label: overlayId !== "HEAT_GRID" ? areaByRank[rank] : ranks.length === 1 ? t(HEAT_GRID_ROW_KEYS[heatGridLevel]) : `${t(HEAT_GRID_ROW_KEYS[heatGridLevel])} ${rank}`,
                        shape: "square",
                        color: overlayVar(overlayId, colourSlotOf(rank)),
                        count: counts.get(rank) ?? 0,
                    })
                }
            }
        } else if (overlayPaint?.legendItems) {
            const legendItems: readonly LegendItem[] = overlayPaint.legendItems
            legendItems.forEach((item, index) => {
                rows.push({
                    label: labelText(item.label),
                    shape: "square",
                    color: item.color,
                    outline: item.outline,
                    count: counts.get(index + 1) ?? 0,
                })
            })
        } else {
            // The classes and their text come from lib/overlays.ts bucketsFor, the definition App ranks with.
            for (const b of bucketsFor(overlayId)) {
                const count = counts.get(b.rank) ?? 0
                if (overlayId === "HEATING_TYPE" && !count) {
                    continue
                }
                rows.push({
                    label: b.label,
                    shape: "square",
                    color: overlayVar(overlayId, b.rank),
                    outline: overlayOwnLineVar(overlayId, b.rank),
                    count,
                })
            }
        }
        // "No value" is never class 1 — only shown if buildings without a value actually exist, since a row
        // with a 0 would suggest a class the map doesn't draw.
        // A building painted in a colour of its own has a value too, even though no row counts it.
        const hubMembers = hub ? new Set(hubPandIds()) : null
        let ranked = Object.keys(overlayPaint?.buildingColors ?? {}).filter(
            (pandid) => !hubMembers || hubMembers.has(pandid),
        ).length
        for (const count of counts.values()) {
            ranked += count
        }
        const unknown = Math.max(0, legendUnitCount - ranked)
        // The unknown row may appear here on its own: a model with no MS ring at all colours everything grey
        // under grid-neighbours, and a silent legend is worse than one row explaining why. Hence testing
        // rows OR unknown, not rows alone.
        if (!rows.length && !unknown) {
            return null
        }
        // A plain grey square, the same as the plain grey fill the map draws for these buildings.
        if (unknown) {
            rows.push({
                label: t(overlayId === "HEAT_GRID" ? "map.overlay.heatGrid.none" : "map.overlay.unknown"),
                shape: "square",
                color: `var(${OVERLAY_UNKNOWN_TOKEN})`,
                count: unknown,
            })
        }
        const overlayName = overlayPaint?.buildingLayer
            ? labelText(overlayPaint.buildingLayer.label)
            : t(overlayDef(overlayId).labelKey)
        // The ⓘ: a library layer has texts of its own; a project's own layer shows its note, when it has one.
        const projectNote = overlayPaint?.buildingLayer?.note
        const info: InfoText | null = (
            MAP_OVERLAY_TYPES as readonly string[]
        ).includes(overlayId)
            ? overlayDef(overlayId as MapOverlay).info
            : projectNote
              ? { what: labelText(projectNote) }
              : null
        return {
            title: `${t("map.legend.overlayTitle")} - ${overlayName}`,
            info: legendInfo(overlayName, info),
            rows,
        }
    })

    // Every colour arrives as a CSS variable — the same tokens the map layers above resolve via dv(). No
    // hex anywhere in this block, so the legend and the map can't drift apart again.
    const legendGroups = $derived.by((): LegendGroup[] => {
        const out: LegendGroup[] = []
        // The chosen map layer sits on top: it's the only block that changes when you pick a different
        // layer, so it belongs where you see it immediately.
        if (overlayLegendGroup) {
            out.push(overlayLegendGroup)
        }
        const base: MapLegendRow[] = []
        if (hub) {
            base.push({
                label: t("map.legend.hubMembers"),
                shape: "square",
                color: "var(--lux-map-hub)",
                count: hub.gcIds.length,
            })
        }
        // A hub's own members are already the row above; only a pick on top of them gets a row.
        if (legendSelCount && !isHubSel()) {
            base.push({
                label: t(
                    legendSelCount > 1
                        ? "map.legend.selectionMany"
                        : "map.legend.selectionOne",
                ),
                shape: "square",
                color: "var(--lux-map-selected)",
                count: legendSelCount,
            })
        }
        // The building-type rows only apply when no building layer is on. With a layer on, the buildings take
        // the layer's class colours, and the block above already lists those. Under a hub they are all teal.
        if (!overlayOn && !hub) {
            for (const type of BUILDING_TYPES) {
                const count = legendBuildingTypeCounts.get(type)
                if (!count) {
                    continue
                }
                base.push({
                    label: t(BUILDING_TYPE_LABEL_KEYS[type]),
                    shape: "square",
                    color: `var(${BUILDING_TYPE_TOKENS[type]})`,
                    count,
                    opacity: buildingSwatchOpacity,
                })
            }
            const otherCount = legendBuildingTypeCounts.get(null)
            if (otherCount) {
                base.push({
                    label: t("map.legend.otherBuilding"),
                    shape: "square",
                    color: `var(${OTHER_BUILDING_TOKEN})`,
                    count: otherCount,
                    opacity: buildingSwatchOpacity,
                })
            }
        }
        // A neighbourhood is a see-through area with a clear outline, and the swatch shows it that way.
        if (legendNeighbourhoodCount && !nbhColoured) {
            base.push({
                label: t("map.legend.neighbourhood"),
                shape: "square",
                color: "color-mix(in srgb, var(--dv-gis-neighbourhood) 30%, transparent)",
                outline: "var(--dv-gis-neighbourhood-line)",
                count: legendNeighbourhoodCount,
            })
        }
        // The loose assets have a row per kind while they are drawn in their own colour. Under a layer that
        // colours them, they are counted in that layer's classes instead.
        if (!assetsColoured && !hub) {
            for (const type of ASSET_TYPES) {
                const count = legendAssetCounts.get(type)
                if (!count) {
                    continue
                }
                base.push({
                    label: t(ASSET_TYPE_LABEL_KEYS[type]),
                    shape: "square",
                    color: `var(${ASSET_TYPE_TOKENS[type]})`,
                    outline: `var(${assetLineToken(type)})`,
                    count,
                })
            }
        }
        // What cannot be selected on its own because its data is hidden: see-through with a dashed outline in
        // 2D, the faded colour in 3D, as the map draws it.
        if (legendHiddenCount) {
            base.push({
                label: t("map.legend.hiddenData"),
                shape: "square",
                ...(viewDim === "2d"
                    ? {
                          color: "color-mix(in srgb, var(--lux-text-muted) 25%, transparent)",
                          outline: `var(${BUILDING_LINE_TOKEN})`,
                          outlineDashed: true,
                      }
                    : {
                          color: "var(--lux-map-faded)",
                          outline: `var(${BUILDING_LINE_TOKEN})`,
                      }),
                count: legendHiddenCount,
            })
        }
        out.push({
            title: t("map.legend.buildingsTitle"),
            info: legendInfo(t("map.legend.buildingsTitle"), BUILDINGS_INFO),
            rows: base,
        })
        // The grid nodes have a group of their own: a row per type, in the shape and colour the map draws
        // them in. Under a layer that colours them, they take the layer's classes and have no rows of their own.
        if (!nodesColoured) {
            const stations: MapLegendRow[] = []
            for (const kind of NODE_KINDS) {
                const [type, shape, , labelKey] = kind
                const count = legendNodeCounts.get(type)
                if (!count) {
                    continue
                }
                stations.push({
                    label: t(labelKey),
                    shape,
                    size: nodeSwatchSize(kind),
                    color: `var(${nodeColorToken(type)})`,
                    count,
                })
            }
            out.push({
                title: t("map.legend.stationsTitle"),
                info: legendInfo(t("map.legend.stationsTitle"), STATIONS_INFO),
                rows: stations,
            })
        }

        // Symbols for the active layers, spelled out in full. One legend, reading its colours from the same
        // tokens as the map layers above.
        // The cables and a project's own layers, in strip order.
        for (const layer of shownMapLayers) {
            const rows = mapLayerLegends[layer.id] ?? layer.legend ?? []
            if (rows.length) {
                const title = labelText(layer.label)
                out.push({
                    title,
                    info: legendInfo(title, mapLayerInfo(layer.id)),
                    rows: rows.map((row) => ({
                        label: labelText(row.label),
                        shape: row.shape ?? "square",
                        color: row.color,
                    })),
                })
            }
        }
        if (showCongestie && congestie) {
            out.push({
                title: t("map.legend.congestionTitle"),
                info: legendInfo(
                    t("map.legend.congestionTitle"),
                    mapLayerInfo("congestion"),
                ),
                note: tf("map.legend.capacityNote", {
                    source: t(
                        congSource === "tennet"
                            ? "app.layers.capSourceTennet"
                            : congSource === "rnb"
                              ? "app.layers.capSourceDso"
                              : "app.layers.capSourceTotal",
                    ),
                    direction: t(
                        congMode === "opwek"
                            ? "app.layers.congFeedin"
                            : "app.layers.congOfftake",
                    ),
                }),
                rows: [
                    {
                        label: t("map.legend.ample"),
                        shape: "square",
                        color: "var(--dv-load-low)",
                    },
                    {
                        label: t("map.legend.limited"),
                        shape: "square",
                        color: "var(--dv-load-mid)",
                    },
                    {
                        label: t("map.legend.full"),
                        shape: "square",
                        color: "var(--dv-load-high)",
                    },
                    {
                        label: t("map.legend.queue"),
                        shape: "square",
                        color: "var(--dv-load-over)",
                    },
                ],
            })
        }
        if (showStoringen && storingen) {
            out.push({
                title: t("map.legend.outagesTitle"),
                note: t("map.legend.outagesNote"),
                rows: [
                    {
                        label: t("map.legend.outages14"),
                        shape: "square",
                        color: "var(--dv-outage-low)",
                    },
                    {
                        label: t("map.legend.outages59"),
                        shape: "square",
                        color: "var(--dv-outage-mid)",
                    },
                    {
                        label: t("map.legend.outages10"),
                        shape: "square",
                        color: "var(--dv-outage-high)",
                    },
                ],
            })
        }
        if (showFeeders && feeders) {
            const lvl = t(
                feederLevel === "LV"
                    ? "map.level.lvTrafo"
                    : feederLevel === "MS"
                      ? "map.level.mvStation"
                      : "map.level.hvStation",
            )
            out.push({
                title: t("map.legend.feedersTitle"),
                note: `(${lvl})`,
                rows: [
                    {
                        label: t("map.legend.feederArea"),
                        shape: "square",
                        color: feederVar(feederLevel),
                    },
                    {
                        label: t("map.legend.feederEstimated"),
                        shape: "line",
                        color: feederVar(feederLevel),
                        dashed: true,
                    },
                ],
            })
        }
        if (showChargers && chargers && !hub) {
            out.push({
                title: t("map.legend.chargersTitle"),
                rows: [
                    {
                        label: t("map.legend.publicCharger"),
                        shape: "dot",
                        color: "var(--dv-marker-charger)",
                    },
                ],
            })
        }
        return out
    })
</script>

<div class="map" bind:this={container}></div>

<!-- The legend: collapsed, above the map, in the same shape as the layers button. -->
<MapLegend groups={legendGroups} />

<!-- The zoom buttons, in the map's bottom-right corner. They are drawn here and not by the map library, so
     they grow with the rest of the page on a large screen. -->
<div class="mapzoom">
    <button
        type="button"
        data-testid="map-zoom-in"
        title={t("map.zoom.in")}
        aria-label={t("map.zoom.in")}
        onclick={() => map?.zoomIn()}
    >
        <svg viewBox="0 0 24 24" aria-hidden="true">
            <path d="M12 6v12M6 12h12" />
        </svg>
    </button>
    <button
        type="button"
        data-testid="map-zoom-out"
        title={t("map.zoom.out")}
        aria-label={t("map.zoom.out")}
        onclick={() => map?.zoomOut()}
    >
        <svg viewBox="0 0 24 24" aria-hidden="true">
            <path d="M6 12h12" />
        </svg>
    </button>
</div>

<!-- The attribution line, right under the zoom buttons and right-aligned with them: "© OpenStreetMap © CARTO"
     on the map basemap, the PDOK line on the aerial photo. The text comes from the map style itself (see
     refreshSources), so whatever MapLibre's own attribution control would show is what shows here; adding a
     source is one more `attribution:`, not a sentence to rewrite by hand. The full text is in the tooltip in
     case the line is cut short on a narrow map. -->
{#if mapSources.length}
    <p
        class="mapattr"
        data-testid="map-sources"
        data-count={mapSources.length}
        title={mapSources
            .map((s) => s.text.replace(/<[^>]*>/g, ""))
            .join(" · ")}
    >
        {#each mapSources as s, i (s.id)}
            <!-- MapLibre-attributies mogen HTML met links bevatten; die komen uit onze eigen BASES-tabel
           en uit de kaartstijl, niet van de gebruiker. -->
            {#if i > 0}<span aria-hidden="true">·</span>{/if}
            <span data-source-id={s.id}>{@html s.text}</span>
        {/each}
    </p>
{/if}

<!-- Read-out: appears on clicking a transformer (load), charger, feeder area, or outage. -->
{#if selected}
    <!-- `readout-dock` sets the header offset via --lux-header-offset — one number, one place. -->
    <div
        class="readout-dock absolute left-1/2 z-10 w-[min(calc(0.92*var(--lux-window-w)),22rem)] -translate-x-1/2"
    >
        <div class="lux-panel flex flex-col gap-1.5 px-3 py-2 text-xs">
            {#if selected.charger}
                <div class="flex items-start justify-between gap-2">
                    <span class="font-heading font-semibold text-text">
                        🔌 {selected.charger.title || t("map.readout.charger")}
                    </span>
                    <button
                        type="button"
                        onclick={() => (selected = null)}
                        aria-label={t("common.close")}
                        class="grid h-5 w-5 place-items-center rounded-full text-muted transition hover:bg-border hover:text-text"
                    >
                        ✕
                    </button>
                </div>
                <span class="text-muted">
                    {selected.charger.town || ""}{selected.charger.points
                        ? tf(
                              selected.charger.points > 1
                                  ? "map.readout.chargePoints"
                                  : "map.readout.chargePoint",
                              { n: selected.charger.points },
                          )
                        : ""}
                </span>
                {#if selected.charger.kw}<span class="text-muted">
                        {tf("map.readout.chargerKw", {
                            kw: selected.charger.kw,
                        })}{selected.charger.totkw
                            ? tf("map.readout.chargerTotKw", {
                                  kw: selected.charger.totkw,
                              })
                            : ""}
                    </span>{/if}
            {:else if selected.congestie}
                {@const congestieProps = selected.congestie}
                {@const afState = areaTennetState(congestieProps.vg, "afname")}
                {@const opState = areaTennetState(congestieProps.vg, "opwek")}
                {@const tennetProps = areaTennetProps(congestieProps.vg)}
                {@const lbl = (state: number) =>
                    t(
                        state >= 3
                            ? "map.readout.congQueue"
                            : state === 2
                              ? "map.readout.congFull"
                              : state === 1
                                ? "map.readout.congLimited"
                                : state === 0
                                  ? "map.readout.congAmple"
                                  : "map.readout.congUnknown",
                    )}
                <!-- Same ramp as the map (dataviz palette 4) and the same second cue: ring width steps with the
             class, so the dot reads without colour too. -->
                {@const dot = (state: number) =>
                    state >= 3
                        ? "var(--dv-load-over)"
                        : state === 2
                          ? "var(--dv-load-high)"
                          : state === 1
                            ? "var(--dv-load-mid)"
                            : state === 0
                              ? "var(--dv-load-low)"
                              : "var(--dv-load-unknown)"}
                {@const ring = (state: number) =>
                    state >= 3
                        ? 2.6
                        : state === 2
                          ? 1.8
                          : state === 1
                            ? 1.2
                            : state === 0
                              ? 0.6
                              : 0}
                <div class="flex items-start justify-between gap-2">
                    <span class="flex flex-col">
                        <span class="text-faint">{t("map.readout.capKicker")}</span>
                        <span class="font-heading font-semibold text-text">
                            {congestieProps.naam || congestieProps.vg}
                        </span>
                        {#if congestieProps.rnb}<span class="text-muted">{congestieProps.rnb}</span>{/if}
                    </span>
                    <button
                        type="button"
                        onclick={() => (selected = null)}
                        aria-label={t("common.close")}
                        class="grid h-5 w-5 place-items-center rounded-full text-muted transition hover:bg-border hover:text-text"
                    >
                        ✕
                    </button>
                </div>
                {#snippet capacityRows(blocks: CapacityBlock[])}
                    {#each blocks as block (block.key)}
                        <div class="flex flex-col gap-0.5 border-t border-border pt-1.5">
                            <span class="font-semibold text-text">{t(block.key)}</span>
                            <div class="grid grid-cols-2 gap-2">
                                <span class="flex flex-col">
                                    <span class="text-faint">{t("app.layers.congOfftake")}</span>
                                    <span class="text-muted">{block.afname}</span>
                                </span>
                                <span class="flex flex-col">
                                    <span class="text-faint">{t("app.layers.congFeedin")}</span>
                                    <span class="text-muted">{block.opwek}</span>
                                </span>
                            </div>
                        </div>
                    {/each}
                {/snippet}
                {#snippet tennetStatus()}
                    <div class="flex flex-col gap-0.5 border-t border-border pt-1.5">
                        <span class="font-semibold text-text">{t("map.readout.capTennet")}</span>
                        <div class="grid grid-cols-2 gap-2">
                            {#each [{ key: "app.layers.congOfftake", state: afState }, { key: "app.layers.congFeedin", state: opState }] as const as cell (cell.key)}
                                <span class="flex flex-col">
                                    <span class="text-faint">{t(cell.key)}</span>
                                    <span class="flex items-center gap-1.5 text-muted">
                                        <span
                                            class="lg-dot"
                                            style="width:9px;height:9px;background:{dot(
                                                cell.state,
                                            )};box-shadow:0 0 0 {ring(
                                                cell.state,
                                            )}px var(--lux-text-muted)"
                                        ></span>
                                        {lbl(cell.state)}
                                    </span>
                                </span>
                            {/each}
                        </div>
                    </div>
                {/snippet}
                {#if tennetProps}
                    <div class="self-start">
                        <SegmentedControl
                            options={[
                                { value: "dso", label: t("app.layers.capSourceDso") },
                                { value: "tennet", label: t("app.layers.capSourceTennet") },
                            ]}
                            value={capacityTab}
                            onselect={(tab) => (capacityTab = tab)}
                            ariaLabel={t("app.layers.capSource")}
                            size="sm"
                            testid="capacity-readout-tab"
                        />
                    </div>
                {/if}
                {#if tennetProps && capacityTab === "tennet"}
                    <div class="flex flex-col">
                        <span class="text-faint">{t("map.readout.capTennetKicker")}</span>
                        <span class="font-heading font-semibold text-text">{tennetProps.tennet_gebied_af}</span>
                    </div>
                    {@render tennetStatus()}
                    {@render capacityRows(capacityBlocksOf(tennetProps, "tennet_"))}
                {:else}
                    {@render capacityRows(capacityBlocksOf(congestieProps, ""))}
                {/if}
                <span class="text-faint">{t("map.readout.nbnlSource")}</span>
            {:else if selected.storing}
                {@const storingProps = selected.storing}
                <div class="flex items-start justify-between gap-2">
                    <span class="font-heading font-semibold text-text">
                        {tf("map.readout.postcodeArea", {
                            pc4: storingProps.pc4,
                        })}
                    </span>
                    <button
                        type="button"
                        onclick={() => (selected = null)}
                        aria-label={t("common.close")}
                        class="grid h-5 w-5 place-items-center rounded-full text-muted transition hover:bg-border hover:text-text"
                    >
                        ✕
                    </button>
                </div>
                <!-- Outages ramp (dataviz palette 5) + ring width as a second cue; the count is also shown in digits. -->
                <span class="flex items-center gap-1.5 text-muted">
                    <span
                        class="lg-dot"
                        style="width:9px;height:9px;background:{storingProps.n12
                        >= 10
                            ? 'var(--dv-outage-high)'
                            : storingProps.n12 >= 5
                              ? 'var(--dv-outage-mid)'
                              : storingProps.n12 >= 1
                                ? 'var(--dv-outage-low)'
                                : 'var(--dv-load-unknown)'};box-shadow:0 0 0 {storingProps.n12
                        >= 10
                            ? 2.6
                            : storingProps.n12 >= 5
                              ? 1.6
                              : storingProps.n12 >= 1
                                ? 0.8
                                : 0}px var(--lux-text-muted)"
                    ></span>
                    {tf(
                        storingProps.n12 === 1
                            ? "map.readout.outageLineOne"
                            : "map.readout.outageLine",
                        { n12: storingProps.n12, ntot: storingProps.ntot },
                    )}
                </span>
                <span class="text-faint">{t("map.readout.outageSource")}</span>
            {:else if selected.feeder}
                {@const feederProps = selected.feeder}
                {@const lvlLabel = t(
                    feederProps.level === "LV"
                        ? "map.readout.feederLv"
                        : feederProps.level === "MS"
                          ? "map.readout.feederMv"
                          : "map.readout.feederHv",
                )}
                <div class="flex items-start justify-between gap-2">
                    <span class="font-heading font-semibold text-text">
                        {feederProps.naam || feederProps.trafo_id || "—"}
                    </span>
                    <button
                        type="button"
                        onclick={clearSelection}
                        aria-label={t("common.close")}
                        class="grid h-5 w-5 place-items-center rounded-full text-muted transition hover:bg-border hover:text-text"
                    >
                        ✕
                    </button>
                </div>
                <span class="flex items-center gap-1.5 text-muted">
                    <span
                        class="lg-sw"
                        style="background:{feederVar(
                            feederProps.level,
                        )};opacity:0.8"
                    ></span>
                    {lvlLabel}
                </span>
                <span class="text-muted">
                    {tf("map.readout.feederBuildings", {
                        n: feederProps.n_panden,
                    })}{feederProps.level === "MS"
                        ? tf("map.readout.feederLvCount", {
                              n: feederProps.n_lv,
                          })
                        : feederProps.level === "HV"
                          ? tf("map.readout.feederMvCount", {
                                n: feederProps.n_ms,
                            })
                          : ""}
                </span>
                {#if feederProps.level === "LV"}<span class="text-faint">
                        {tf("map.readout.hierarchyPrefix", {
                            state: t(
                                feederProps.zeker
                                    ? "map.readout.hierarchyCertain"
                                    : "map.readout.hierarchyEstimated",
                            ),
                        })}{feederProps.reached_tennet
                            ? ""
                            : t("map.readout.noTennet")}
                    </span>{/if}
                <span class="text-faint">{t("map.readout.feederShape")}</span>
            {:else}
                <div class="flex items-start justify-between gap-2">
                    <span class="font-heading font-semibold text-text">
                        {selected.st}{selected.name
                            ? ` — ${selected.name}`
                            : ""}
                    </span>
                    <button
                        type="button"
                        onclick={clearSelection}
                        aria-label={t("common.close")}
                        class="grid h-5 w-5 place-items-center rounded-full text-muted transition hover:bg-border hover:text-text"
                    >
                        ✕
                    </button>
                </div>
                {#if selected.ratio != null}
                    <!-- Transformer load: same ramp and same ring-width step as the stations on the map. -->
                    <span class="mt-1 flex items-center gap-1.5 text-muted">
                        <span
                            class="lg-dot"
                            style="width:8px;height:8px;background:{selected.ratio
                            >= 1
                                ? 'var(--dv-load-over)'
                                : selected.ratio >= 0.8
                                  ? 'var(--dv-load-high)'
                                  : selected.ratio >= 0.6
                                    ? 'var(--dv-load-mid)'
                                    : 'var(--dv-load-low)'};box-shadow:0 0 0 {selected.ratio
                            >= 1
                                ? 2.6
                                : selected.ratio >= 0.8
                                  ? 1.8
                                  : selected.ratio >= 0.6
                                    ? 1.2
                                    : 0.6}px var(--lux-text-muted)"
                        ></span>
                        {tf("map.readout.trafoLoad", {
                            pct: Math.round(selected.ratio * 100),
                            peak: Math.max(
                                selected.afn || 0,
                                selected.ter || 0,
                            ),
                            kva: selected.kva,
                        })}
                        <span class="text-faint">
                            {t("map.readout.estimated")}
                        </span>
                    </span>
                {:else}
                    <span class="text-faint">
                        {t("map.readout.noTrafoData")}
                    </span>
                {/if}
                <span class="text-faint">{t("map.readout.clickToClear")}</span>
            {/if}
        </div>
    </div>
{/if}

<style>
    /* Undoes the page zoom: the map stays sharp and shows more instead of bigger. */
    .map {
        position: absolute;
        inset: 0;
        width: 100%;
        height: 100%;
        zoom: calc(1 / var(--lux-ui-scale));
    }
    /* One number for "hangs under the header" — see --lux-header-offset in lux-tokens.css. */
    .readout-dock {
        top: var(--lux-header-offset);
        max-height: calc(100% - var(--lux-header-offset) - 4.5rem);
        overflow-y: auto;
    }

    /* THE ZOOM BUTTONS: one upright pill in the brand teal with a white plus and minus, on top of the
     attribution line and on the right edge of the visible map. */
    .mapzoom {
        position: absolute;
        right: var(--lux-map-edge-right);
        bottom: calc(
            var(--lux-space-3) + var(--lux-map-attr-h) + var(--lux-space-1)
        );
        z-index: 12;
        display: flex;
        flex-direction: column;
        overflow: hidden;
        border: 1px solid var(--lux-brand-teal);
        border-radius: var(--lux-radius-full);
        background: var(--lux-brand-teal);
    }
    .mapzoom button {
        display: grid;
        place-items: center;
        width: var(--lux-map-zoom-btn);
        height: var(--lux-map-zoom-btn);
        padding: 0;
        border: 0;
        background: transparent;
        color: #ffffff;
        cursor: pointer;
    }
    .mapzoom button + button {
        border-top: 1px solid rgba(255, 255, 255, 0.4);
    }
    .mapzoom button:hover {
        background: var(--lux-accent-fill-hover);
    }
    .mapzoom button:focus-visible {
        outline: 2px solid var(--lux-focus);
        outline-offset: -2px;
    }
    .mapzoom svg {
        width: 12px;
        height: 12px;
        fill: none;
        stroke: currentColor;
        stroke-width: 3;
        stroke-linecap: round;
    }

    /* THE ATTRIBUTION LINE, along the bottom of the map: its right edge on the right edge of the visible
     map, its bottom level with the rails. The zoom buttons stand on top of it and share that right edge.
     Always one line — on a narrow map it ends in an ellipsis instead of wrapping, with the full text in the
     tooltip.
     The translucent plate keeps it legible on every basemap: the muted ink on the surface at 88%
     measures at least 5.4:1 in either theme, even with pure black or pure white showing through. */
    .mapattr {
        --mapattr-left: var(--lux-space-3);
        position: absolute;
        right: var(--lux-map-edge-right);
        bottom: var(--lux-space-3);
        z-index: 12;
        max-width: calc(
            100% - var(--mapattr-left) - var(--lux-map-edge-right) -
                var(--lux-space-3)
        );
        height: var(--lux-map-attr-h);
        margin: 0;
        padding: 0 var(--lux-space-1_5);
        overflow: hidden;
        border-radius: var(--lux-radius-sm);
        background: color-mix(in srgb, var(--lux-surface) 88%, transparent);
        color: var(--lux-text-muted);
        font-size: var(--lux-text-xs);
        line-height: var(--lux-map-attr-h);
        white-space: nowrap;
        text-overflow: ellipsis;
    }
    @container lux-window (min-width: 1024px) {
        .mapattr {
            --mapattr-left: var(--lux-dock-left-clear);
        }
    }
    /* From 1280px up the tabs of the drawer stand in the middle of this row, and the line ends one gap
     before them: it gets half of what the tabs leave of the visible map. MapDrawer publishes their width. */
    @container lux-window (min-width: 1280px) {
        .mapattr {
            max-width: calc(
                (
                        100% - var(--mapattr-left) - var(--lux-map-edge-right) -
                            var(--lux-map-tabs-w, 0px)
                    ) /
                    2 - var(--lux-space-2)
            );
        }
    }
    /* Links a source brings along (MapLibre supplies HTML) must stay visibly links. */
    .mapattr :global(a) {
        color: inherit;
        text-decoration: underline;
    }

    /* Only the swatches the read-out panel above uses. The dot carries its class in two cues: the fill
     (dataviz palette) and the ring width (box-shadow, set per row) — the same ring-width step the map
     layers use. */
    .lg-dot {
        display: inline-block;
        border-radius: var(--lux-radius-full);
        flex: none;
    }
    /* corner-audit: exempt — map legend swatch, 12x10px. Too small for the house shape (A-35) to read
     as anything but a rendering fault, and its shape is a meaning cue that must match the other rows. */
    .lg-sw {
        display: inline-block;
        width: 12px;
        height: 10px;
        border-radius: 2px;
        opacity: 0.55;
        flex: none;
    }
</style>
