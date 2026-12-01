<script lang="ts">
    // THE LAYER PICTURES: one strip that holds the two kinds of layer, with a line between them. It is the
    // "Lagen" part of the drawer at the bottom centre of the map (MapDrawer.svelte).
    //
    //   GEBOUWLAGEN  which value colours the buildings. Exactly one is on, so it is a choice between
    //                pictures, each drawn in that layer's own palette — readable before it is made.
    //   KAARTLAGEN   what is drawn over the map: the cables & lines and the congestion map. Each is on or
    //                off on its own.
    //
    // Which colourings exist is `loadedOverlays` — the project's own list — and the scale of the chosen one
    // (class names and counts) is in the legend.
    //
    // A layer with a sub-choice (the congestion map's offtake/feed-in, the congestion colouring's direction)
    // shows it on top of the window, straight above its own picture and turned a quarter. The strip keeps
    // its width that way, so a sub-choice never pushes the pictures onto a next row. The pictures follow the
    // window's height, so the strip is smaller on a laptop and larger on a tall screen. A strip too long for
    // the map wraps onto a next row.
    //
    // Colour is never the only carrier: a picture that is on has a ring AND a check mark AND a bold name; a
    // colouring that cannot be chosen is dashed and faded, and its hover text says it is not available.
    //
    // Hovering a picture shows only its name. What a layer shows and how to read it is in the legend, behind
    // the ⓘ next to the layer.
    import { slide } from "svelte/transition"
    import { labelText, t, tf } from "../../i18n/labels"
    import {
        SUPPLY_AREA_LEVELS,
        GRID_IMPACT_DIRECTIONS,
        type GridImpactDirection,
        type HeatGridLevel,
        type OverlaySlot,
        type SupplyAreaLevel,
    } from "../../overlays"
    import {
        resolveMapLayers,
        type CapacityDirection,
        type CapacitySource,
        type MapLayerDef,
        type MapLayerId,
    } from "../../mapLayers"
    import {
        CATEGORICAL_COLOUR_COUNT,
        OVERLAY_UNKNOWN_TOKEN,
        overlayVar,
        overlayClassCount,
    } from "../../map/overlayPalette"
    import { BUILDING_TYPE_TOKENS } from "../../map/buildingTypes"

    type CongestionDirection = "afname" | "teruglevering" | "beide"

    let {
        overlay = "DEFAULT",
        overlaySlots,
        congestionDirection = "afname" as CongestionDirection,
        supplyAreaLevel = "MVLV" as SupplyAreaLevel,
        supplyAreaLevels = SUPPLY_AREA_LEVELS,
        gridImpactDirection = "delivery" as GridImpactDirection,
        heatGridLevel = "ROOT" as HeatGridLevel,
        heatGridLevels = [] as readonly HeatGridLevel[],
        mapLayers = undefined,
        layerOn,
        ontoggle,
        congMode = $bindable("afname"),
        congSource = $bindable("totaal"),
        onselect,
        ondirection,
        onsupplylevel,
        ongridimpactdirection,
        onheatgridlevel,
    }: {
        /** The id of the chosen colouring. */
        overlay?: string
        /** The building colourings this project offers, in order. */
        overlaySlots: readonly OverlaySlot[]
        congestionDirection?: CongestionDirection
        supplyAreaLevel?: SupplyAreaLevel
        supplyAreaLevels?: readonly SupplyAreaLevel[]
        gridImpactDirection?: GridImpactDirection
        heatGridLevel?: HeatGridLevel
        heatGridLevels?: readonly HeatGridLevel[]
        /** Which layers this project offers, in order. Unset means the default two. */
        mapLayers?: readonly MapLayerId[]
        /** Which layers are switched on, by id. */
        layerOn: Record<MapLayerId, boolean>
        ontoggle: (id: MapLayerId) => void
        congMode?: CapacityDirection
        congSource?: CapacitySource
        onselect?: (id: string) => void
        ondirection?: (d: CongestionDirection) => void
        onsupplylevel?: (level: SupplyAreaLevel) => void
        ongridimpactdirection?: (direction: GridImpactDirection) => void
        onheatgridlevel?: (level: HeatGridLevel) => void
    } = $props()

    /** The layers the strip draws, in the project's own order. */
    const layers = $derived(resolveMapLayers(mapLayers))

    // A sub-choice slides out; honour the OS setting the rest of the app honours.
    const motion =
        typeof matchMedia === "function"
        && matchMedia("(prefers-reduced-motion: reduce)").matches
            ? 0
            : 320

    /**
     * Served by the API. A colouring that needs a simulated year can be picked without one too: the app then
     * explains in a pop-up why it shows the standard map instead.
     */
    function enabledOf(s: OverlaySlot): boolean {
        return s.enabled
    }
    function nameOf(s: OverlaySlot): string {
        return "custom" in s ? labelText(s.custom.label) : t(s.def.labelKey)
    }
    /** A tile's hover text: its name, and whether it can be chosen. */
    function hoverOf(s: OverlaySlot): string {
        return enabledOf(s)
            ? nameOf(s)
            : tf("common.unavailable", { name: nameOf(s) })
    }
    /** A map layer's name on hover: the one under its picture, without the hyphenation hint. */
    function layerNameOf(layer: MapLayerDef): string {
        return t(layer.shortLabelKey ?? layer.labelKey).replace(/\u00AD/g, "")
    }
    function pick(s: OverlaySlot): void {
        if (enabledOf(s)) {
            onselect?.(s.id)
        }
    }

    // ONE MINI MAP, drawn for every picture: two streets crossing and twelve building blocks. A colouring's
    // picture fills the blocks with its own classes in a fixed, mixed order, so a sequential scale shows as a
    // spread of its shades rather than a gradient running across the picture.
    const BLOCKS: ReadonlyArray<readonly [number, number, number, number]> = [
        [4, 4, 9, 9],
        [15, 4, 8, 20],
        [4, 15, 9, 9],
        [33, 4, 19, 9],
        [33, 16, 8, 8],
        [44, 16, 8, 8],
        [4, 34, 19, 8],
        [4, 45, 8, 7],
        [15, 45, 8, 7],
        [33, 34, 8, 18],
        [44, 34, 8, 8],
        [44, 45, 8, 7],
    ]
    const MIX = [0, 2, 1, 4, 3, 0, 1, 3, 2, 4, 1, 0]
    function blockColors(slot: OverlaySlot): string[] {
        // A project colouring's picture uses its own class colours.
        if ("custom" in slot) {
            let classColors: string[] = []
            try {
                classColors = slot.custom
                    .legendItems([])
                    .map((item) => item.color)
            } catch (error) {
                console.error(
                    `buildingOverlays: "${slot.custom.id}" failed`,
                    error,
                )
            }
            if (!classColors.length) {
                return BLOCKS.map(() => `var(${OVERLAY_UNKNOWN_TOKEN})`)
            }
            return BLOCKS.map(
                (_block, i) => classColors[MIX[i] % classColors.length],
            )
        }
        const id = slot.def.id
        // The default view has no classes: its picture is one blue, the middle shade of the buildings.
        if (id === "DEFAULT") {
            return BLOCKS.map(
                () => `var(${BUILDING_TYPE_TOKENS.GENERIC_COMPANY})`,
            )
        }
        const classes = overlayClassCount(id) || CATEGORICAL_COLOUR_COUNT
        return BLOCKS.map((_block, i) => overlayVar(id, (MIX[i] % classes) + 1))
    }

    const CONG_MODES: ReadonlyArray<{
        id: CapacityDirection
        key: "app.layers.congOfftake" | "app.layers.congFeedin"
    }> = [
        { id: "afname", key: "app.layers.congOfftake" },
        { id: "opwek", key: "app.layers.congFeedin" },
    ]
    const CONG_SOURCES: ReadonlyArray<{
        id: CapacitySource
        key:
            | "app.layers.capSourceTotal"
            | "app.layers.capSourceTennet"
            | "app.layers.capSourceDso"
    }> = [
        { id: "totaal", key: "app.layers.capSourceTotal" },
        { id: "tennet", key: "app.layers.capSourceTennet" },
        { id: "rnb", key: "app.layers.capSourceDso" },
    ]
    const DIRECTIONS: ReadonlyArray<{
        id: CongestionDirection
        key:
            | "map.overlay.congestion.afname"
            | "map.overlay.congestion.teruglevering"
            | "map.overlay.congestion.beide"
    }> = [
        { id: "afname", key: "map.overlay.congestion.afname" },
        { id: "teruglevering", key: "map.overlay.congestion.teruglevering" },
        { id: "beide", key: "map.overlay.congestion.beide" },
    ]
    const GRID_IMPACT_KEYS: Readonly<Record<GridImpactDirection, "map.overlay.gridImpact.delivery" | "map.overlay.gridImpact.feedin">> = {
        delivery: "map.overlay.gridImpact.delivery",
        feedin: "map.overlay.gridImpact.feedin",
    }
    const HEAT_GRID_KEYS: Readonly<Record<HeatGridLevel, "map.overlay.heatGrid.root" | "map.overlay.heatGrid.transport" | "map.overlay.heatGrid.distribution">> = {
        ROOT: "map.overlay.heatGrid.root",
        TRANSPORT: "map.overlay.heatGrid.transport",
        DISTRIBUTION: "map.overlay.heatGrid.distribution",
    }
    // The longest word among the sub-choices, in letters. Every sub-choice is made that long, so the two
    // groups are equally high.
    const longestChoice = $derived(
        Math.max(
            ...[...CONG_MODES, ...CONG_SOURCES, ...DIRECTIONS].map(
                (choice) => t(choice.key).length,
            ),
            ...Object.values(GRID_IMPACT_KEYS).map((key) => t(key).length),
            ...Object.values(HEAT_GRID_KEYS).map((key) => t(key).length),
        ),
    )

    let strip: HTMLDivElement | undefined = $state()
    let lowered: Record<string, boolean> = $state({})

    function measureRows(): void {
        if (!strip) {
            return
        }
        const items = [...strip.querySelectorAll<HTMLElement>(".lyr__item")]
        const tileTop = (item: HTMLElement) => item.querySelector(".lyr__tile")?.getBoundingClientRect().top ?? 0
        const firstTop = items.length > 0 ? tileTop(items[0]) : 0
        const next: Record<string, boolean> = {}
        for (const item of items) {
            next[item.dataset.key ?? ""] = tileTop(item) > firstTop + 1
        }
        lowered = next
    }

    $effect(() => {
        if (!strip) {
            return
        }
        const observer = new ResizeObserver(measureRows)
        observer.observe(strip)
        return () => observer.disconnect()
    })
</script>

{#snippet buildings(colors: readonly string[])}
    <svg
        class="lyr__svg"
        viewBox="0 0 56 56"
        preserveAspectRatio="xMidYMid slice"
        aria-hidden="true"
    >
        <rect width="56" height="56" class="lyr__ground" />
        <rect x="0" y="27" width="56" height="4" class="lyr__street" />
        <rect x="26" y="0" width="4" height="56" class="lyr__street" />
        {#each BLOCKS as [x, y, w, h], i (i)}
            <rect {x} {y} width={w} height={h} rx="1" fill={colors[i]} />
        {/each}
    </svg>
{/snippet}

{#snippet layerPreview(id: MapLayerId)}
    {@const net = id === "net"}
    {@const congestion = id === "congestion"}
    <svg
        class="lyr__svg"
        viewBox="0 0 56 56"
        preserveAspectRatio="xMidYMid slice"
        aria-hidden="true"
    >
        <rect width="56" height="56" class="lyr__ground" />
        {#if congestion}
            <path d="M0 0 H30 L24 26 L0 30 Z" fill="var(--dv-load-low)" />
            <path d="M30 0 H56 V24 L24 26 Z" fill="var(--dv-load-mid)" />
            <path d="M0 30 L24 26 L32 56 H0 Z" fill="var(--dv-load-high)" />
            <path d="M24 26 L56 24 V56 H32 Z" fill="var(--dv-load-over)" />
            <path
                d="M30 0 L24 26 L32 56 M0 30 L24 26 L56 24"
                fill="none"
                class="lyr__edge"
            />
        {:else}
            {#each BLOCKS as [x, y, w, h], i (i)}<rect
                    {x}
                    {y}
                    width={w}
                    height={h}
                    rx="1"
                    class="lyr__muted"
                />{/each}
        {/if}
        {#if net}
            <path
                d="M28 -2 L28 58"
                fill="none"
                class="lyr__cable-lv"
                stroke-width="2"
            />
            <path
                d="M-2 40 L20 29 L36 31 L58 12"
                fill="none"
                class="lyr__cable-mv"
                stroke-width="3"
            />
            <circle cx="20" cy="29" r="3.5" fill="var(--dv-station-net)" />
            <circle cx="36" cy="31" r="3.5" fill="var(--dv-station-net)" />
        {/if}
    </svg>
{/snippet}

{#snippet check()}
    <span class="lyr__check" aria-hidden="true">
        <svg
            viewBox="0 0 24 24"
            width="10"
            height="10"
            fill="none"
            stroke="currentColor"
            stroke-width="3.5"
            stroke-linecap="round"
            stroke-linejoin="round"
        >
            <path d="m5 12.5 4.5 4.5L19 7.5" />
        </svg>
    </span>
{/snippet}

<!-- One option's face: its word, with room kept for the bold form, so nothing shifts as the choice moves. -->
{#snippet optFace(label: string)}
    <span class="lyr__optw" data-text={label}>{label}</span>
{/snippet}

<div
    class="lyr"
    id="map-layers-strip"
    data-testid="map-layers-strip"
    style:--lyr-opt-letters={longestChoice}
    bind:this={strip}
>
    <!-- GEBOUWLAGEN -->
    <div
        class="lyr__set"
        role="radiogroup"
        aria-label={t("map.layers.buildings")}
        data-testid="map-layers-colouring"
    >
        {#each overlaySlots as s (s.id)}
            {@const enabled = enabledOf(s)}
            <div
                class="lyr__item"
                data-key="overlay:{s.id}"
                data-lowered={lowered[`overlay:${s.id}`] ?? false}
            >
                <button
                    type="button"
                    class="lyr__tile"
                    role="radio"
                    aria-checked={overlay === s.id}
                    aria-disabled={!enabled}
                    data-overlay-id={s.id}
                    data-enabled={enabled}
                    title={hoverOf(s)}
                    onclick={() => pick(s)}
                >
                    <span class="lyr__pic">
                        {@render buildings(
                            blockColors(s),
                        )}{#if overlay === s.id}{@render check()}{/if}
                    </span>
                    <span class="lyr__name">{nameOf(s)}</span>
                </button>
                {#if s.id === "CONGESTION" && overlay === "CONGESTION"}
                    <!-- The congestion colouring reads one direction of the load at a time. -->
                    <div
                        class="lyr__opts"
                        role="radiogroup"
                        aria-label={t("map.overlay.congestion.direction")}
                        transition:slide={{ axis: "x", duration: motion }}
                    >
                        {#each DIRECTIONS as d (d.id)}
                            <button
                                type="button"
                                class="lyr__opt"
                                role="radio"
                                aria-checked={congestionDirection === d.id}
                                data-testid="congestion-direction"
                                onclick={() => ondirection?.(d.id)}
                            >
                                {@render optFace(t(d.key))}
                            </button>
                        {/each}
                    </div>
                {/if}
                {#if s.id === "HEAT_GRID" && overlay === "HEAT_GRID" && heatGridLevels.length > 1}
                    <div
                        class="lyr__opts"
                        role="radiogroup"
                        aria-label={t("map.overlay.heatGrid.level")}
                        transition:slide={{ axis: "x", duration: motion }}
                    >
                        {#each heatGridLevels as level (level)}
                            <button
                                type="button"
                                class="lyr__opt"
                                role="radio"
                                aria-checked={heatGridLevel === level}
                                data-testid="heat-grid-level"
                                onclick={() => onheatgridlevel?.(level)}
                            >
                                {@render optFace(t(HEAT_GRID_KEYS[level]))}
                            </button>
                        {/each}
                    </div>
                {/if}
                {#if s.id === "GRID_IMPACT" && overlay === "GRID_IMPACT"}
                    <div
                        class="lyr__opts"
                        role="radiogroup"
                        aria-label={t("map.overlay.gridImpact.direction")}
                        transition:slide={{ axis: "x", duration: motion }}
                    >
                        {#each GRID_IMPACT_DIRECTIONS as direction (direction)}
                            <button
                                type="button"
                                class="lyr__opt"
                                role="radio"
                                aria-checked={gridImpactDirection === direction}
                                data-testid="grid-impact-direction"
                                onclick={() => ongridimpactdirection?.(direction)}
                            >
                                {@render optFace(t(GRID_IMPACT_KEYS[direction]))}
                            </button>
                        {/each}
                    </div>
                {/if}
                {#if s.id === "SUPPLY_AREAS" && overlay === "SUPPLY_AREAS"}
                    <div
                        class="lyr__opts"
                        role="radiogroup"
                        aria-label={t("map.overlay.supplyAreas.level")}
                        transition:slide={{ axis: "x", duration: motion }}
                    >
                        {#each supplyAreaLevels as level (level)}
                            <button
                                type="button"
                                class="lyr__opt"
                                role="radio"
                                aria-checked={supplyAreaLevel === level}
                                data-testid="supply-area-level"
                                onclick={() => onsupplylevel?.(level)}
                            >
                                {@render optFace(level)}
                            </button>
                        {/each}
                    </div>
                {/if}
            </div>
        {/each}
    </div>

    <!-- KAARTLAGEN -->
    <div
        class="lyr__set lyr__set--map"
        role="group"
        aria-label={t("map.overlay.group")}
        data-testid="map-layers-general"
    >
        {#each layers as layer (layer.id)}
            <div
                class="lyr__item"
                data-key="layer:{layer.id}"
                data-lowered={lowered[`layer:${layer.id}`] ?? false}
            >
                <button
                    type="button"
                    class="lyr__tile"
                    role="switch"
                    aria-checked={layerOn[layer.id]}
                    data-testid="map-layers-{layer.id}"
                    title={layerNameOf(layer)}
                    onclick={() => ontoggle(layer.id)}
                >
                    <span class="lyr__pic">
                        {@render layerPreview(
                            layer.id,
                        )}{#if layerOn[layer.id]}{@render check()}{/if}
                    </span>
                    <span class="lyr__name">
                        {t(layer.shortLabelKey ?? layer.labelKey)}
                    </span>
                </button>
                {#if layer.choice === "congestionDirection" && layerOn[layer.id]}
                    <div
                        class="lyr__opts lyr__opts--pair"
                        transition:slide={{ axis: "x", duration: motion }}
                    >
                        <div
                            class="lyr__optgroup"
                            role="radiogroup"
                            aria-label={t("app.layers.capSource")}
                        >
                            {#each CONG_SOURCES as o (o.id)}
                                <button
                                    type="button"
                                    class="lyr__opt"
                                    role="radio"
                                    aria-checked={congSource === o.id}
                                    data-testid="capacity-source"
                                    onclick={() => (congSource = o.id)}
                                >
                                    {@render optFace(t(o.key))}
                                </button>
                            {/each}
                        </div>
                        <div
                            class="lyr__optgroup"
                            role="radiogroup"
                            aria-label={t("app.layers.capDirection")}
                        >
                            {#each CONG_MODES as o (o.id)}
                                <button
                                    type="button"
                                    class="lyr__opt"
                                    role="radio"
                                    aria-checked={congMode === o.id}
                                    data-testid="capacity-direction"
                                    onclick={() => (congMode = o.id)}
                                >
                                    {@render optFace(t(o.key))}
                                </button>
                            {/each}
                        </div>
                    </div>
                {/if}
            </div>
        {/each}
    </div>
</div>

<style>
    /* THE STRIP of pictures. Everything in it is sized off one length that follows the window's height, so
     the pictures are smaller on a laptop and larger on a tall screen. The names never go below the type
     scale's floor. A strip too long for the map wraps onto a next row; the box is cut off at its own edge,
     which hides the line in front of the map layers when they start a row (see .lyr__set--map). */
    .lyr {
        --lyr-size: clamp(52px, calc(var(--lux-window-h) / 15), 96px);
        --lyr-text: max(var(--lux-text-xs), calc(var(--lyr-size) / 6));
        /* 6.5 times the text: 70px of name at 12px, the widest word these labels have in bold
       ("consumption"), plus the tile's 2 * 4px. */
        --lyr-tile: calc(var(--lyr-text) * 6.5);
        --lyr-line: calc(var(--lyr-text) * 7 / 6);
        --lyr-pic: calc(var(--lyr-size) * 0.62);
        /* The sub-choices: their text, their length, and where they start above their picture. The text is
       the smallest size of the type scale: the words stand turned above the window and have to stay
       short. Every sub-choice is as long as the longest word needs. They start on the top edge of the
       window, which is the window's own padding above the pictures. */
        --lyr-opt-text: var(--lux-text-xs);
        --lyr-opt-len: calc(
            var(--lyr-opt-text) * (var(--lyr-opt-letters) * 0.5 + 1.2)
        );
        --lyr-rise: var(--mdr-panel-pad, var(--lux-space-2));
        display: flex;
        flex-wrap: wrap;
        row-gap: var(--lux-space-1);
        overflow: hidden;
    }
    /* On a window too narrow for one row of pictures, a sub-choice can belong to a picture in a lower row.
     The rows then move apart for as long as it shows, so it stands between them and covers nothing. */
    .lyr__item[data-lowered="true"]:has(.lyr__opts) {
        margin-top: calc(var(--lyr-opt-len) + var(--lyr-rise));
    }

    .lyr__svg {
        display: block;
    }
    .lyr__ground {
        fill: var(--lux-surface-2);
    }
    .lyr__street {
        fill: var(--lux-border-strong);
    }
    .lyr__muted {
        fill: var(--lux-border);
    }
    .lyr__edge {
        stroke: var(--lux-surface);
        stroke-width: 1.5;
    }
    /* The two kinds of cable, in the colours the map draws them in. The picture has a pale ground on the
     light theme, like a pale map, so it takes the deeper pair there. */
    .lyr__cable-mv {
        stroke: var(--dv-cable-mv);
    }
    .lyr__cable-lv {
        stroke: var(--dv-cable-lv);
    }
    :global([data-theme="light"]) .lyr__cable-mv {
        stroke: var(--dv-cable-mv-pale-map);
    }
    :global([data-theme="light"]) .lyr__cable-lv {
        stroke: var(--dv-cable-lv-pale-map);
    }

    /* The two kinds of layer, side by side, each a row of pictures, with a line between the two: the line
     says where the building layers end and the map layers begin. The line is the left edge of the map
     layers, pulled its own width to the left: beside the building layers it shows, and at the start of a
     row it falls just outside the strip. */
    .lyr__set {
        display: flex;
        flex-wrap: wrap;
        align-items: flex-end;
        align-content: flex-start;
        gap: var(--lux-space-1);
        padding-right: var(--lux-space-1);
    }
    .lyr__set--map {
        margin-left: -2px;
        padding-left: var(--lux-space-1);
        padding-right: 0;
        border-left: 2px solid var(--lux-border-strong);
    }
    /* A picture and its sub-choice. The sub-choice takes no room here: it stands on top of the window. */
    .lyr__item {
        display: flex;
        align-items: center;
    }

    /* A picture with its name under it, Google Maps' tile. One width for every tile in both sets
     (--lyr-tile), so the pictures sit on an even pitch; a long name takes a second row, not a wider
     tile. */
    .lyr__tile {
        flex: none;
        display: flex;
        flex-direction: column;
        align-items: center;
        justify-content: center;
        gap: 2px;
        width: var(--lyr-tile);
        padding: var(--lux-space-1) var(--lux-space-1) 0;
        border: 0;
        border-radius: var(--lux-radius-sm);
        background: transparent;
        color: var(--lux-text-muted);
        cursor: pointer;
    }
    .lyr__tile:hover {
        background: var(--lux-surface-2);
        color: var(--lux-text);
    }
    .lyr__tile:focus-visible {
        outline: 2px solid var(--lux-focus);
        outline-offset: -2px;
    }
    .lyr__pic {
        position: relative;
        flex: none;
        width: var(--lyr-pic);
        height: var(--lyr-pic);
        overflow: hidden;
        border: 2px solid var(--lux-border);
        border-radius: var(--lux-radius-sm);
    }
    .lyr__pic .lyr__svg {
        width: 100%;
        height: 100%;
    }
    /* Exactly two rows whether the name fills them or not, so every picture sits on the same line. A word
     too long to fit hyphenates (Congestie-/kaart) off the document `lang`; `overflow-wrap` is the last
     resort, and a third row is cut rather than allowed to push the picture out. */
    .lyr__name {
        display: block;
        width: 100%;
        /* +1px: two line boxes round up past 2 * --lyr-line (at 13px they measured 27, not 26), and
       without the allowance the rounding cuts the descender off the p in "consumptie". */
        height: calc(2 * var(--lyr-line) + 1px);
        overflow: hidden;
        font-size: var(--lyr-text);
        line-height: var(--lyr-line);
        text-align: center;
        hyphens: auto;
        overflow-wrap: anywhere;
    }
    /* On: a ring round the picture, a check mark on it, and a bold name — three cues besides hue. */
    .lyr__tile[aria-checked="true"] {
        color: var(--lux-text);
    }
    .lyr__tile[aria-checked="true"] .lyr__pic {
        border-color: var(--lux-accent-fill);
        box-shadow: 0 0 0 1px var(--lux-accent-fill);
    }
    .lyr__tile[aria-checked="true"] .lyr__name {
        font-weight: 700;
    }
    .lyr__check {
        position: absolute;
        top: 1px;
        right: 1px;
        display: grid;
        place-items: center;
        width: 14px;
        height: 14px;
        border-radius: var(--lux-radius-full);
        background: var(--lux-accent-fill);
        color: var(--lux-on-accent);
    }
    /* Cannot be chosen: faded picture, dashed frame, faint name — and "not available" in the hover text. */
    .lyr__tile[aria-disabled="true"] {
        cursor: not-allowed;
        color: var(--lux-text-faint);
    }
    .lyr__tile[aria-disabled="true"]:hover {
        background: transparent;
        color: var(--lux-text-faint);
    }
    .lyr__tile[aria-disabled="true"] .lyr__pic {
        border-style: dashed;
        border-color: var(--lux-border-strong);
    }
    .lyr__tile[aria-disabled="true"] .lyr__svg {
        opacity: 0.4;
    }

    /* THE SUB-CHOICE OF A LAYER — the congestion map's afname/invoeding and the congestion colouring's
     afname/teruglevering/beide, one control drawn by one set of rules. It stands on top of the window,
     straight above its picture, and takes no room in the strip.
     It is laid out as a short column and then turned a quarter: its rows stand side by side and the words
     read upwards. So in these rules "left" is the foot of the group on screen, "width" is its height, and
     sliding it open sideways makes it rise out of the window.
     Like the tabs of the drawer it is one shape with the window: the chosen option has the window's own
     surface and no line at its foot, the others are a shade apart. It hangs on the drawer and not on the
     strip, so the strip, which cuts off what sticks out of it, leaves it whole. */
    .lyr__opts {
        position: absolute;
        align-self: flex-start;
        display: flex;
        flex-direction: column;
        transform-origin: top left;
        transform: rotate(-90deg)
            translate(var(--lyr-rise), calc((var(--lyr-tile) - 100%) / 2));
    }
    .lyr__opts--pair {
        gap: var(--lux-space-1);
    }
    .lyr__optgroup {
        display: flex;
        flex-direction: column;
    }
    .lyr__opt {
        display: flex;
        align-items: center;
        justify-content: center;
        box-sizing: border-box;
        width: var(--lyr-opt-len);
        min-width: max-content;
        padding: var(--lux-space-1) var(--lux-space-1_5);
        border: 1px solid var(--lux-border);
        border-left-color: transparent;
        background: var(--lux-surface-2);
        color: var(--lux-text-muted);
        font-size: var(--lyr-opt-text);
        line-height: 1;
        white-space: nowrap;
        cursor: pointer;
        transition:
            background var(--lux-transition),
            color var(--lux-transition);
    }
    /* Joined: two options share the line between them. */
    .lyr__opt + .lyr__opt {
        margin-top: -1px;
    }
    .lyr__opt:hover {
        color: var(--lux-text);
    }
    /* corner-audit: exempt — an option keeps its own corners while it has the focus; the app's focus style
     would round them all. */
    .lyr__opt:focus-visible {
        outline: 2px solid var(--lux-focus);
        outline-offset: -2px;
        border-radius: 0;
    }
    /* corner-audit: exempt — the group is turned a quarter, so this is its top-left corner on screen. */
    .lyr__opt:first-child,
    .lyr__opt:first-child:focus-visible {
        border-radius: 0 6px 0 0;
    }
    /* Chosen: the window's surface, the full ink and the weight. Colour alone never carries it. */
    .lyr__opt[aria-checked="true"] {
        background: var(--lux-surface);
        color: var(--lux-text);
        font-weight: 700;
    }
    /* The bold copy of the word is wider than the plain one, so an option would grow as the choice
     moves. Reserve the bold width on every row up front. */
    .lyr__optw {
        display: inline-flex;
        flex-direction: column;
        align-items: flex-start;
    }
    .lyr__optw::after {
        content: attr(data-text);
        height: 0;
        overflow: hidden;
        visibility: hidden;
        font-weight: 700;
    }
</style>