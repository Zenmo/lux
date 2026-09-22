<script lang="ts">
  // THE LAYER BUTTONS — bottom-left of the map, right beside the scenario/slider rail, in the shape of Google
  // Maps' own layers button: a square picture of the map with its name on it. There are two, stacked, because
  // there are two kinds of layer, and both open the same way — a strip of pictures to the right, exactly as
  // tall as the button that opened it:
  //
  //   KAARTLAGEN   what is drawn over the map: the cables & lines and the congestion map. Each is on or
  //                off on its own.
  //   GEBOUWLAGEN  which value colours the buildings (the kaartlaag). Exactly one is on, so it is a choice
  //                between pictures, each drawn in that layer's own palette — readable before it is made.
  //
  // A button's own picture shows what it currently holds: Gebouwlagen is drawn in the active colouring,
  // Kaartlagen with the layers that are switched on. Which colourings exist is `loadedOverlays` — the
  // project's own list — and the scale of the chosen one (class names and counts) is in the legend window.
  //
  // THE STRIP NEVER GROWS. A layer with a sub-choice (the congestion map's offtake/feed-in, the congestion
  // colouring's direction) shows it as a small segmented column right after its own picture, inside the
  // same height. Every tile in it is the same width, with room for a name on two rows — see --lyr-tile.
  //
  // Colour is never the only carrier: a picture that is on has a ring AND a check mark AND a bold name; a
  // colouring that cannot be chosen is dashed and faded, with the reason in its tooltip.
  import { t } from '../../i18n/labels'
  import { loadedOverlays, projectTypeOf, type MapOverlay, type OverlaySlot } from '../../overlays'
  import { overlayVar, overlayClassCount } from '../../map/overlayPalette'

  type CongestionDirection = 'afname' | 'teruglevering' | 'beide'

  let { dataset = '', overlay = 'DEFAULT' as MapOverlay, resultsReady = false, activeOverlayTypes = null,
    congestionDirection = 'afname' as CongestionDirection,
    showNet = $bindable(true), showCongestie = $bindable(false), congMode = $bindable('afname'),
    onselect, ondirection }: {
    dataset?: string
    overlay?: MapOverlay
    /** does the engine payload carry per-connection results? gates the colourings that need a year run */
    resultsReady?: boolean
    /** `catalog.settings.activeMapOverlayTypes`, parsed; null = no project list (static snapshot) */
    activeOverlayTypes?: readonly MapOverlay[] | null
    congestionDirection?: CongestionDirection
    showNet?: boolean
    showCongestie?: boolean
    congMode?: 'afname' | 'opwek'
    onselect?: (id: MapOverlay) => void
    ondirection?: (d: CongestionDirection) => void
  } = $props()

  /** Which strip is open. One at a time: opening the other button swaps them. */
  let open = $state<'map' | 'buildings' | null>(null)
  const toggle = (which: 'map' | 'buildings'): void => { open = open === which ? null : which }

  const slots = $derived<readonly OverlaySlot[]>(loadedOverlays(projectTypeOf(dataset), activeOverlayTypes))

  /** Served by the API AND, where the colouring needs one, a completed year run. */
  function enabledOf(s: OverlaySlot): boolean {
    return s.enabled && (!s.def.requiresResults || resultsReady)
  }
  /** A tile's tooltip: where the colouring's numbers come from. DEFAULT has no such note. */
  function noteOf(s: OverlaySlot): string {
    return s.def.sourceNoteKey ? t(s.def.sourceNoteKey) : ''
  }
  /** Why a colouring is off — the year-run sentence wins over the "not served" note. */
  function reasonOf(s: OverlaySlot): string {
    if (!s.enabled) return noteOf(s)
    return t('map.overlay.needsYearRun')
  }
  function pick(s: OverlaySlot): void {
    if (enabledOf(s)) onselect?.(s.def.id)
  }

  // ONE MINI MAP, drawn for every picture: two streets crossing and twelve building blocks. A colouring's
  // picture fills the blocks with its own classes in a fixed, mixed order, so a sequential scale shows as a
  // spread of its shades rather than a gradient running across the picture.
  const BLOCKS: ReadonlyArray<readonly [number, number, number, number]> = [
    [4, 4, 9, 9], [15, 4, 8, 20], [4, 15, 9, 9], [33, 4, 19, 9], [33, 16, 8, 8], [44, 16, 8, 8],
    [4, 34, 19, 8], [4, 45, 8, 7], [15, 45, 8, 7], [33, 34, 8, 18], [44, 34, 8, 8], [44, 45, 8, 7],
  ]
  const MIX = [0, 2, 1, 4, 3, 0, 1, 3, 2, 4, 1, 0]
  function blockColors(id: MapOverlay): string[] {
    if (id === 'DEFAULT') return BLOCKS.map(() => 'var(--lux-accent-fill)')
    const classes = overlayClassCount(id) || 8
    return BLOCKS.map((_block, i) => overlayVar(id, (MIX[i] % classes) + 1))
  }

  const CONG_MODES: ReadonlyArray<{ id: 'afname' | 'opwek'; key: 'app.layers.congOfftake' | 'app.layers.congFeedin' }> = [
    { id: 'afname', key: 'app.layers.congOfftake' },
    { id: 'opwek', key: 'app.layers.congFeedin' },
  ]
  const DIRECTIONS: ReadonlyArray<{ id: CongestionDirection; key: 'map.overlay.congestion.afname' | 'map.overlay.congestion.teruglevering' | 'map.overlay.congestion.beide' }> = [
    { id: 'afname', key: 'map.overlay.congestion.afname' },
    { id: 'teruglevering', key: 'map.overlay.congestion.teruglevering' },
    { id: 'beide', key: 'map.overlay.congestion.beide' },
  ]

  function onKey(e: KeyboardEvent): void {
    if (open && e.key === 'Escape') { e.stopPropagation(); open = null }
  }
</script>

<svelte:window onkeydown={onKey} />

{#snippet buildings(colors: readonly string[])}
  <svg class="lyr__svg" viewBox="0 0 56 56" preserveAspectRatio="xMidYMid slice" aria-hidden="true">
    <rect width="56" height="56" class="lyr__ground" />
    <rect x="0" y="27" width="56" height="4" class="lyr__street" />
    <rect x="26" y="0" width="4" height="56" class="lyr__street" />
    {#each BLOCKS as [x, y, w, h], i (i)}
      <rect {x} {y} width={w} height={h} rx="1" fill={colors[i]} />
    {/each}
  </svg>
{/snippet}

{#snippet mapLayers(net: boolean, congestion: boolean)}
  <svg class="lyr__svg" viewBox="0 0 56 56" preserveAspectRatio="xMidYMid slice" aria-hidden="true">
    <rect width="56" height="56" class="lyr__ground" />
    {#if congestion}
      <path d="M0 0 H30 L24 26 L0 30 Z" fill="var(--dv-load-low)" />
      <path d="M30 0 H56 V24 L24 26 Z" fill="var(--dv-load-mid)" />
      <path d="M0 30 L24 26 L32 56 H0 Z" fill="var(--dv-load-high)" />
      <path d="M24 26 L56 24 V56 H32 Z" fill="var(--dv-load-over)" />
      <path d="M30 0 L24 26 L32 56 M0 30 L24 26 L56 24" fill="none" class="lyr__edge" />
    {:else}
      {#each BLOCKS as [x, y, w, h], i (i)}<rect {x} {y} width={w} height={h} rx="1" class="lyr__muted" />{/each}
    {/if}
    {#if net}
      <path d="M-2 40 L20 29 L36 31 L58 12" fill="none" stroke="var(--dv-vclass-10kv)" stroke-width="3" />
      <path d="M28 -2 L28 58" fill="none" stroke="var(--dv-vclass-150kv)" stroke-width="3" stroke-dasharray="5 3" />
      <circle cx="20" cy="29" r="3.5" fill="var(--dv-station-net)" />
      <circle cx="36" cy="31" r="3.5" fill="var(--dv-station-net)" />
    {/if}
  </svg>
{/snippet}

{#snippet check()}
  <span class="lyr__check" aria-hidden="true">
    <svg viewBox="0 0 24 24" width="10" height="10" fill="none" stroke="currentColor" stroke-width="3.5" stroke-linecap="round" stroke-linejoin="round"><path d="m5 12.5 4.5 4.5L19 7.5"/></svg>
  </span>
{/snippet}

<!-- The inside of ONE option in a sub-choice. The tick slot is always there, empty on the options that
     are not chosen, so the words never shift sideways as the choice moves down the column — and the
     chosen one is marked by a SHAPE as well as by the fill it sits on. -->
{#snippet optFace(label: string)}
  <span class="lyr__opttick" aria-hidden="true">
    <svg viewBox="0 0 24 24" width="9" height="9" fill="none" stroke="currentColor" stroke-width="4" stroke-linecap="round" stroke-linejoin="round"><path d="m5 12.5 4.5 4.5L19 7.5"/></svg>
  </span>
  <span class="lyr__optw" data-text={label}>{label}</span>
{/snippet}

<div class="lyr" data-testid="map-layers" data-open={open ?? 'none'}>
  {#if open}
    <!-- Outside click closes, and is swallowed: closing a strip must not also select a building. The two
         buttons sit above it, so going from one strip straight to the other is one click. -->
    <button type="button" class="lyr__backdrop" aria-label={t('common.close')} onclick={() => (open = null)}></button>
  {/if}

  <div class="lyr__grid">
    <!-- KAARTLAGEN -->
    <button type="button" class="lyr__btn lyr__btn--map" aria-expanded={open === 'map'} data-testid="map-layers-toggle"
            title={t('map.overlay.group')} onclick={() => toggle('map')}>
      {@render mapLayers(showNet, showCongestie)}
      <span class="lyr__btnlbl">{t('map.overlay.group')}</span>
    </button>
    {#if open === 'map'}
      <div class="lyr__strip lyr__strip--map" role="group" aria-label={t('map.overlay.group')} data-testid="map-layers-general">
        <button type="button" class="lyr__tile" role="switch" aria-checked={showNet} data-testid="map-layers-net"
                title={t('app.layers.netLines')} onclick={() => (showNet = !showNet)}>
          <span class="lyr__pic">{@render mapLayers(true, false)}{#if showNet}{@render check()}{/if}</span>
          <span class="lyr__name">{t('app.layers.netLines')}</span>
        </button>
        <button type="button" class="lyr__tile" role="switch" aria-checked={showCongestie} data-testid="map-layers-congestion"
                title={t('app.layers.congestion')} onclick={() => (showCongestie = !showCongestie)}>
          <span class="lyr__pic">{@render mapLayers(false, true)}{#if showCongestie}{@render check()}{/if}</span>
          <span class="lyr__name">{t('app.layers.congestionShort')}</span>
        </button>
        {#if showCongestie}
          <div class="lyr__opts" role="radiogroup" aria-label={t('app.layers.congestion')}>
            {#each CONG_MODES as o (o.id)}
              <button type="button" class="lyr__opt" role="radio" aria-checked={congMode === o.id}
                      onclick={() => (congMode = o.id)}>{@render optFace(t(o.key))}</button>
            {/each}
          </div>
        {/if}
      </div>
    {/if}

    <!-- GEBOUWLAGEN -->
    <button type="button" class="lyr__btn lyr__btn--buildings" aria-expanded={open === 'buildings'} data-testid="building-layers-toggle"
            title={t('map.layers.buildings')} onclick={() => toggle('buildings')}>
      {@render buildings(blockColors(overlay))}
      <span class="lyr__btnlbl">{t('map.layers.buildings')}</span>
    </button>
    {#if open === 'buildings'}
      <div class="lyr__strip lyr__strip--buildings" role="radiogroup" aria-label={t('app.layers.overlayHeading')} data-testid="map-layers-colouring">
        {#each slots as s (s.def.id)}
          {@const enabled = enabledOf(s)}
          <button type="button" class="lyr__tile" role="radio" aria-checked={overlay === s.def.id}
                  aria-disabled={!enabled} data-overlay-id={s.def.id} data-enabled={enabled}
                  title={enabled ? noteOf(s) : reasonOf(s)} onclick={() => pick(s)}>
            <span class="lyr__pic">{@render buildings(blockColors(s.def.id))}{#if overlay === s.def.id}{@render check()}{/if}</span>
            <span class="lyr__name">{t(s.def.labelKey)}</span>
          </button>
          {#if s.def.id === 'CONGESTION' && overlay === 'CONGESTION'}
            <!-- The congestion colouring reads one direction of the load at a time. -->
            <div class="lyr__opts" role="radiogroup" aria-label={t('map.overlay.congestion.direction')}>
              {#each DIRECTIONS as d (d.id)}
                <button type="button" class="lyr__opt" role="radio" aria-checked={congestionDirection === d.id}
                        data-testid="congestion-direction" onclick={() => ondirection?.(d.id)}>{@render optFace(t(d.key))}</button>
              {/each}
            </div>
          {/if}
        {/each}
      </div>
    {/if}
  </div>
</div>

<style>
  /* Bottom-left of the MAP, not of the window: from lg up the map starts one gutter to the right of the
     left rail, and the buttons start exactly there. Below lg the app stacks and they fall back to the
     window's own corner. */
  .lyr {
    --lyr-btn: var(--lux-map-layer-btn);
    --lyr-gap: var(--lux-space-2);
    /* The strip's OWN type scale, one step under --lux-text-xs (12px). That token carries a "never
       smaller than 12px" rule for body text, and this is deliberately outside it: these are picture
       CAPTIONS — the mini map is what is being chosen and the word names it — and each one is also the
       tile's `title`, so the text is reachable at full size. It buys two things at once: a name fits
       on two rows in a much narrower tile, and the line the rows save goes back into the picture.
       Revisit together if the 12px floor is ever made absolute.

       One width for every tile in both strips, and one line height for their names. The strip's
       height is fixed (--lyr-btn), so these and .lyr__pic share one budget: 40 + 2 + 27 = 69px of
       the 70px an 80px strip has inside its border and padding.

       74px is not a round number, it is a measurement: minus the tile's own 2 * 4px it leaves 66px,
       and the widest single word any of these labels can put on a line is "consumption" at 64.2px
       BOLD. Bold is the number that counts — the chosen tile's name goes to 700, and sizing to the
       regular 60.4px would mean the word re-wrapped to a third row the moment you picked it, in a
       box that only has two. Anything narrower costs that label its second row. */
    --lyr-text: 11px;
    --lyr-tile: 74px;
    --lyr-line: 13px;
    position: fixed;
    left: var(--lux-space-3);
    bottom: var(--lux-space-3);
    z-index: 26;
  }
  @media (min-width: 1024px) {
    .lyr { left: calc(var(--lux-rail-left-w) + 2 * var(--lux-zone-gap)); bottom: var(--lux-zone-gap); }
  }

  .lyr__backdrop { position: fixed; inset: 0; z-index: 0; cursor: default; background: transparent; border: 0; }

  /* Two rows, one per button, each with its strip beside it. The grid itself lets clicks through, so the
     empty cell next to the closed button does not block the map. */
  .lyr__grid {
    position: relative;
    z-index: 1;
    display: grid;
    grid-template-columns: var(--lyr-btn) auto;
    grid-template-rows: var(--lyr-btn) var(--lyr-btn);
    gap: var(--lyr-gap);
    pointer-events: none;
  }
  .lyr__grid > * { pointer-events: auto; }
  .lyr__btn--map { grid-area: 1 / 1; }
  .lyr__strip--map { grid-area: 1 / 2; }
  .lyr__btn--buildings { grid-area: 2 / 1; }
  .lyr__strip--buildings { grid-area: 2 / 2; }

  /* THE BUTTONS: the picture fills the square, and the name sits on a dark fade at its foot, so it reads
     the same over every palette and in both themes. */
  .lyr__btn {
    position: relative;
    display: block;
    width: var(--lyr-btn);
    height: var(--lyr-btn);
    padding: 0;
    overflow: hidden;
    border: 2px solid #ffffff;
    border-radius: var(--lux-radius-md);
    background: var(--lux-surface-2);
    box-shadow: var(--lux-shadow-2);
    cursor: pointer;
    transition: box-shadow var(--lux-transition), transform var(--lux-transition);
  }
  .lyr__btn:hover { box-shadow: var(--lux-shadow-3); transform: translateY(-1px); }
  .lyr__btn:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 2px; }
  /* Open carries a second cue next to aria-expanded: the frame turns to the accent and thickens. */
  .lyr__btn[aria-expanded='true'] { border-color: var(--lux-accent-fill); box-shadow: 0 0 0 2px var(--lux-accent-fill), var(--lux-shadow-2); }
  .lyr__btn > .lyr__svg { position: absolute; inset: 0; width: 100%; height: 100%; }
  .lyr__btnlbl {
    position: absolute;
    inset: auto 0 0 0;
    padding: 16px 2px 5px;
    background: linear-gradient(to bottom, transparent, rgba(0, 0, 0, 0.8) 55%);
    color: #ffffff;
    font-size: var(--lyr-text);
    font-weight: 700;
    line-height: 1;
    text-align: center;
    white-space: nowrap;
  }

  .lyr__svg { display: block; }
  .lyr__ground { fill: var(--lux-surface-2); }
  .lyr__street { fill: var(--lux-border-strong); }
  .lyr__muted { fill: var(--lux-border); }
  .lyr__edge { stroke: var(--lux-surface); stroke-width: 1.5; }

  /* THE STRIP: exactly the button's height, never taller — a sub-choice sits beside its picture rather than
     under it. Too many pictures for the window scroll sideways instead of wrapping onto a second row. */
  .lyr__strip {
    box-sizing: border-box;
    display: flex;
    align-items: stretch;
    gap: var(--lux-space-1);
    height: var(--lyr-btn);
    width: max-content;
    max-width: calc(100vw - var(--lyr-btn) - var(--lyr-gap) - 2 * var(--lux-space-3));
    /* 4px, not 5: the height is fixed at the button's, and the tiles now spend two text rows inside it
       (--lyr-line). Every pixel of padding comes straight off the picture. */
    padding: 4px;
    overflow-x: auto;
    overflow-y: hidden;
    scrollbar-width: none;
    border: 1px solid var(--lux-border);
    border-radius: var(--lux-radius-md);
    background: var(--lux-surface);
    box-shadow: var(--lux-shadow-3);
  }
  .lyr__strip::-webkit-scrollbar { display: none; }
  @media (min-width: 1024px) {
    .lyr__strip { max-width: calc(100vw - var(--lux-rail-left-w) - 2 * var(--lux-zone-gap) - var(--lyr-btn) - var(--lyr-gap) - var(--lux-space-3)); }
  }

  /* A picture with its name under it, Google Maps' tile.

     EVERY TILE IS THE SAME WIDTH, in both strips (--lyr-tile). It used to be `min-width: 60px` and then
     whatever its own word needed, so a strip was a row of tiles of as many widths as it had names, and
     the pictures — the thing you are actually choosing between — landed at that many unrelated
     spacings. A fixed width puts them on an even pitch, and buys the longer names a second row instead
     of a wider tile. */
  .lyr__tile {
    flex: none;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 2px;
    width: var(--lyr-tile);
    padding: 0 var(--lux-space-1);
    border: 0;
    border-radius: var(--lux-radius-sm);
    background: transparent;
    color: var(--lux-text-muted);
    cursor: pointer;
  }
  .lyr__tile:hover { background: var(--lux-surface-2); color: var(--lux-text); }
  .lyr__tile:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: -2px; }
  /* 40px, down from 44: the two name rows cost the picture something, but --lyr-text hands most of it
     straight back, and the mini map is the same drawing either way. */
  .lyr__pic {
    position: relative;
    flex: none;
    width: 40px;
    height: 40px;
    overflow: hidden;
    border: 2px solid var(--lux-border);
    border-radius: var(--lux-radius-sm);
  }
  .lyr__pic .lyr__svg { width: 100%; height: 100%; }
  /* TWO ROWS, ALWAYS — the box is exactly `2 * --lyr-line` whether the name fills it or not, so a
     one-word tile and a two-word tile put their pictures on the same line and the strip reads as a row
     rather than a skyline. That fixed box does what the hidden bold copy used to: with the width fixed by
     --lyr-tile and the height fixed here, a name going bold on selection can no longer re-wrap or
     re-size anything, so the copy and its `data-text` are gone. (The sub-choice below still keeps one:
     THAT groove is sized by its own words.)

     A word too long for the tile is HYPHENATED, not chopped: Congestiekaart reads as "Congestie-" /
     "kaart" rather than "Congestieka" / "art". That needs the document's `lang`, which lang.svelte.ts
     already mirrors from the language switch, so the break follows the language the word is in.
     `overflow-wrap` stays as the last resort for a word no dictionary can split, and anything past two
     rows is cut rather than allowed to push the picture out of the strip. */
  .lyr__name {
    display: block;
    width: 100%;
    /* Two lines plus 1px: two 13px line boxes measure 27, not 26 — the second one's baseline lands on
       a half pixel and the browser rounds the block up. Without the allowance that rounding is exactly
       what gets cut, which is the descender of the p in "consumptie". */
    height: calc(2 * var(--lyr-line) + 1px);
    overflow: hidden;
    font-size: var(--lyr-text);
    line-height: var(--lyr-line);
    text-align: center;
    hyphens: auto;
    overflow-wrap: anywhere;
  }
  /* On: a ring round the picture, a check mark on it, and a bold name — three cues besides hue. */
  .lyr__tile[aria-checked='true'] { color: var(--lux-text); }
  .lyr__tile[aria-checked='true'] .lyr__pic { border-color: var(--lux-accent-fill); box-shadow: 0 0 0 1px var(--lux-accent-fill); }
  .lyr__tile[aria-checked='true'] .lyr__name { font-weight: 700; }
  .lyr__check {
    position: absolute;
    top: 1px;
    right: 1px;
    display: grid;
    place-items: center;
    width: 15px;
    height: 15px;
    border-radius: var(--lux-radius-full);
    background: var(--lux-accent-fill);
    color: var(--lux-on-accent);
  }
  /* Cannot be chosen: faded picture, dashed frame, faint name — and the reason in the tooltip. */
  .lyr__tile[aria-disabled='true'] { cursor: not-allowed; color: var(--lux-text-faint); }
  .lyr__tile[aria-disabled='true']:hover { background: transparent; color: var(--lux-text-faint); }
  .lyr__tile[aria-disabled='true'] .lyr__pic { border-style: dashed; border-color: var(--lux-border-strong); }
  .lyr__tile[aria-disabled='true'] .lyr__svg { opacity: 0.4; }

  /* A SUB-CHOICE beside its picture — the congestion kaartlaag's afname/opwek, and the congestion
     GEBOUWLAAG's afname/teruglevering/beide. Both are the same control and both are drawn by these
     rules, because they ask the same question about the same number and a reader who has learnt one
     has learnt the other.

     They used to be loose outlined pills, each one boxed in its own border, which reads as three
     independent buttons you may press in any combination — the opposite of what a radiogroup is. They
     are one segmented control now: a single groove holding the options, the chosen one lifted out of it
     as a filled card. That is the app's own shape for "exactly one of these" (TypeTabs' four type
     buttons, the header's segmented controls), so the answer is legible before any of it is read.

     The divider stays: it is what ties the column to the picture on its left rather than to the tile
     that follows it. */
  .lyr__opts {
    flex: none;
    display: flex;
    flex-direction: column;
    justify-content: center;
    align-self: center;
    gap: 2px;
    margin-left: var(--lux-space-1);
    padding: 3px;
    border-left: 1px solid var(--lux-border);
    border-radius: 0 var(--lux-radius-sm) var(--lux-radius-sm) 0;
    background: var(--lux-surface-2);
  }
  /* A grid, not flex, so the tick column is the same width on every row and the words start on one
     line — the same reason `.lyr__name` has a fixed box. */
  .lyr__opt {
    display: grid;
    grid-template-columns: 9px auto;
    align-items: center;
    gap: 4px;
    min-height: 19px;
    padding: 0 var(--lux-space-1_5) 0 var(--lux-space-1);
    border: 0;
    border-radius: 5px;
    background: transparent;
    color: var(--lux-text-muted);
    font-size: var(--lyr-text);
    line-height: 1;
    white-space: nowrap;
    cursor: pointer;
    transition: background var(--lux-transition), color var(--lux-transition);
  }
  .lyr__opt:hover { background: var(--lux-surface); color: var(--lux-text); }
  .lyr__opt:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 1px; }
  /* Chosen: the fill, the tick and the weight, three cues for one state — colour alone never carries it. */
  .lyr__opt[aria-checked='true'] {
    background: var(--lux-accent-fill);
    color: var(--lux-on-accent);
    font-weight: 700;
    box-shadow: 0 1px 2px rgba(0, 0, 0, 0.18);
  }
  .lyr__opttick { display: inline-flex; visibility: hidden; }
  .lyr__opt[aria-checked='true'] .lyr__opttick { visibility: visible; }
  /* The bold copy of the word is wider than the plain one, so the groove would widen as the choice
     moves. Reserve the bold width on every row up front. */
  .lyr__optw { display: inline-flex; flex-direction: column; align-items: flex-start; }
  .lyr__optw::after { content: attr(data-text); height: 0; overflow: hidden; visibility: hidden; font-weight: 700; }
</style>
