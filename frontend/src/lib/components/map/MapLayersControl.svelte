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
    // slides it out right after its own picture. The pictures follow the window's height, so the strip is
    // smaller on a laptop and larger on a tall screen. A strip too long for the map wraps onto a next row.
    //
    // Colour is never the only carrier: a picture that is on has a ring AND a check mark AND a bold name; a
    // colouring that cannot be chosen is dashed and faded, with the reason in its tooltip.
    import { slide } from "svelte/transition"
    import { t } from "../../i18n/labels"
    import {
        loadedOverlays,
        type MapOverlay,
        type OverlaySlot,
    } from "../../overlays"
    import { resolveMapLayers, type MapLayerId } from "../../mapLayers"
    import { overlayVar, overlayClassCount } from "../../map/overlayPalette"
    import { BUILDING_TYPE_TOKENS } from "../../map/buildingTypes"

    type CongestionDirection = "afname" | "teruglevering" | "beide"

    let {
        overlay = "DEFAULT" as MapOverlay,
        resultsReady = false,
        activeOverlayTypes = null,
        congestionDirection = "afname" as CongestionDirection,
        mapLayers = undefined,
        mapLayersForDataset = undefined,
        layerOn,
        ontoggle,
        congMode = $bindable("afname"),
        onselect,
        ondirection,
    }: {
        overlay?: MapOverlay
        /** does the engine payload carry per-connection results? gates the colourings that need a year run */
        resultsReady?: boolean
        /** `catalog.settings.activeMapOverlayTypes`, parsed; null = no project list (catalog not loaded yet) */
        activeOverlayTypes?: readonly MapOverlay[] | null
        congestionDirection?: CongestionDirection
        /** Which layers this project offers, in order. Unset means the default two. */
        mapLayers?: readonly MapLayerId[]
        mapLayersForDataset?: readonly MapLayerId[]
        /** Which layers are switched on, by id. */
        layerOn: Record<MapLayerId, boolean>
        ontoggle: (id: MapLayerId) => void
        congMode?: "afname" | "opwek"
        onselect?: (id: MapOverlay) => void
        ondirection?: (d: CongestionDirection) => void
    } = $props()

    /** The layers the strip draws, in the project's own order. */
    const layers = $derived(resolveMapLayers(mapLayers, mapLayersForDataset))

    // A sub-choice slides out; honour the OS setting the rest of the app honours.
    const motion =
        typeof matchMedia === "function"
        && matchMedia("(prefers-reduced-motion: reduce)").matches
            ? 0
            : 160

    const slots = $derived<readonly OverlaySlot[]>(
        loadedOverlays(activeOverlayTypes),
    )

    /** Served by the API AND, where the colouring needs one, a completed year run. */
    function enabledOf(s: OverlaySlot): boolean {
        return s.enabled && (!s.def.requiresResults || resultsReady)
    }
    /** A tile's tooltip: where the colouring's numbers come from. DEFAULT has no such note. */
    function noteOf(s: OverlaySlot): string {
        return s.def.sourceNoteKey ? t(s.def.sourceNoteKey) : ""
    }
    /** Why a colouring is off — the year-run sentence wins over the "not served" note. */
    function reasonOf(s: OverlaySlot): string {
        if (!s.enabled) {
            return noteOf(s)
        }
        return t("map.overlay.needsYearRun")
    }
    function pick(s: OverlaySlot): void {
        if (enabledOf(s)) {
            onselect?.(s.def.id)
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
    function blockColors(id: MapOverlay): string[] {
        // The default view has no classes: its picture is one blue, the middle shade of the buildings.
        if (id === "DEFAULT") {
            return BLOCKS.map(
                () => `var(${BUILDING_TYPE_TOKENS.GENERIC_COMPANY})`,
            )
        }
        const classes = overlayClassCount(id) || 8
        return BLOCKS.map((_block, i) => overlayVar(id, (MIX[i] % classes) + 1))
    }

    const CONG_MODES: ReadonlyArray<{
        id: "afname" | "opwek"
        key: "app.layers.congOfftake" | "app.layers.congFeedin"
    }> = [
        { id: "afname", key: "app.layers.congOfftake" },
        { id: "opwek", key: "app.layers.congFeedin" },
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

<!-- One option's face. The tick slot is always there, empty when unchosen, so the words never shift
     as the choice moves down the column — and the chosen one is marked by shape, not only by fill. -->
{#snippet optFace(label: string)}
    <span class="lyr__opttick" aria-hidden="true">
        <svg
            viewBox="0 0 24 24"
            width="9"
            height="9"
            fill="none"
            stroke="currentColor"
            stroke-width="4"
            stroke-linecap="round"
            stroke-linejoin="round"
        >
            <path d="m5 12.5 4.5 4.5L19 7.5" />
        </svg>
    </span>
    <span class="lyr__optw" data-text={label}>{label}</span>
{/snippet}

<div class="lyr" id="map-layers-strip" data-testid="map-layers-strip">
    <!-- GEBOUWLAGEN -->
    <div
        class="lyr__set"
        role="radiogroup"
        aria-label={t("map.layers.buildings")}
        data-testid="map-layers-colouring"
    >
        {#each slots as s (s.def.id)}
            {@const enabled = enabledOf(s)}
            <div class="lyr__item">
                <button
                    type="button"
                    class="lyr__tile"
                    role="radio"
                    aria-checked={overlay === s.def.id}
                    aria-disabled={!enabled}
                    data-overlay-id={s.def.id}
                    data-enabled={enabled}
                    title={enabled ? noteOf(s) : reasonOf(s)}
                    onclick={() => pick(s)}
                >
                    <span class="lyr__pic">
                        {@render buildings(
                            blockColors(s.def.id),
                        )}{#if overlay === s.def.id}{@render check()}{/if}
                    </span>
                    <span class="lyr__name">{t(s.def.labelKey)}</span>
                </button>
                {#if s.def.id === "CONGESTION" && overlay === "CONGESTION"}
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
            <div class="lyr__item">
                <button
                    type="button"
                    class="lyr__tile"
                    role="switch"
                    aria-checked={layerOn[layer.id]}
                    data-testid="map-layers-{layer.id}"
                    title={t(layer.labelKey)}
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
                        class="lyr__opts"
                        role="radiogroup"
                        aria-label={t(layer.labelKey)}
                        transition:slide={{ axis: "x", duration: motion }}
                    >
                        {#each CONG_MODES as o (o.id)}
                            <button
                                type="button"
                                class="lyr__opt"
                                role="radio"
                                aria-checked={congMode === o.id}
                                onclick={() => (congMode = o.id)}
                            >
                                {@render optFace(t(o.key))}
                            </button>
                        {/each}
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
        display: flex;
        flex-wrap: wrap;
        row-gap: var(--lux-space-1);
        overflow: hidden;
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
        gap: var(--lux-space-1);
        padding-right: var(--lux-space-1);
    }
    .lyr__set--map {
        margin-left: -2px;
        padding-left: var(--lux-space-1);
        padding-right: 0;
        border-left: 2px solid var(--lux-border-strong);
    }
    /* A picture and, right after it, its sub-choice. */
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
    /* Cannot be chosen: faded picture, dashed frame, faint name — and the reason in the tooltip. */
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

    /* The sub-choice right after a picture — the congestion map's afname/invoeding and the congestion
     colouring's afname/teruglevering/beide, one control drawn by one set of rules. A segmented
     groove, not loose outlined pills: those read as buttons you may press in any combination, which
     is the opposite of a radiogroup. */
    .lyr__opts {
        flex: none;
        display: flex;
        flex-direction: column;
        gap: 2px;
        margin-left: var(--lux-space-1);
        padding: 2px;
        border: 1px solid var(--lux-border);
        border-radius: var(--lux-radius-sm);
        background: var(--lux-surface-2);
    }
    /* Grid, not flex: the tick column is one width on every row, so the words start on one line. */
    .lyr__opt {
        display: grid;
        grid-template-columns: 9px auto;
        align-items: center;
        gap: 4px;
        min-height: calc(var(--lyr-line) + 3px);
        padding: 0 var(--lux-space-1_5) 0 var(--lux-space-1);
        border: 0;
        border-radius: 5px;
        background: transparent;
        color: var(--lux-text-muted);
        font-size: var(--lyr-text);
        line-height: 1;
        white-space: nowrap;
        cursor: pointer;
        transition:
            background var(--lux-transition),
            color var(--lux-transition);
    }
    .lyr__opt:hover {
        background: var(--lux-surface);
        color: var(--lux-text);
    }
    .lyr__opt:focus-visible {
        outline: 2px solid var(--lux-focus);
        outline-offset: 1px;
    }
    /* Chosen: the fill, the tick and the weight, three cues for one state — colour alone never carries it. */
    .lyr__opt[aria-checked="true"] {
        background: var(--lux-accent-fill);
        color: var(--lux-on-accent);
        font-weight: 700;
        box-shadow: 0 1px 2px rgba(0, 0, 0, 0.18);
    }
    .lyr__opttick {
        display: inline-flex;
        visibility: hidden;
    }
    .lyr__opt[aria-checked="true"] .lyr__opttick {
        visibility: visible;
    }
    /* The bold copy of the word is wider than the plain one, so the groove would widen as the choice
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
