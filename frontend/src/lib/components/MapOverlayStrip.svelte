<script lang="ts">
  // The remake's map-overlay control (REMAKE_SPEC - Zero_Interface shell.md §3): a `Lagen` collapse toggle
  // (`gr_mapOverlayButtonOpening`, verbatim text) over a strip of 8 CustomButton slots (`gr_layerButtons`),
  // radio semantics (`f_selectMapOverlayButton`: no deselect-by-reclick), plus the per-overlay legend group
  // (`gr_mapOverlayLegenda`) and the congestion direction radio (`rb_mapOverlayLegend_congestion`).
  //
  // Everything comes from lib/overlays.ts — the slot order is `f_initializeMapOverlayButtons`' add-order, not
  // markup (issue #5). Every string comes from lib/i18n/labels.ts.
  //
  // Colorblind rule: each legend row shows the swatch AND the rank number that is drawn on the building AND a
  // line whose width matches that building's outline width. Three cues, only one of which is colour.
  import CustomButton from './CustomButton.svelte'
  import { t, tf } from '../i18n/labels'
  import DemoBadge from './DemoBadge.svelte'
  import { isDemoFed, demoRow } from '../demoData'
  import { loadedOverlays, bucketsFor, overlayDef, OVERLAY_UNKNOWN_COLOR, projectTypeOf,
    type MapOverlay, type OverlaySlot } from '../overlays'

  export interface LoopLegendRow { readonly rank: number; readonly color: string; readonly nodeId: string; readonly count: number }
  export type CongestionDirection = 'afname' | 'teruglevering' | 'beide'

  let { dataset = '', overlay = 'DEFAULT' as MapOverlay, resultsReady = false, open = true,
    congestionDirection = 'afname' as CongestionDirection, loopLegend = [] as readonly LoopLegendRow[],
    onselect, ondirection, ontoggle }: {
    dataset?: string
    overlay?: MapOverlay
    /** does the engine payload carry per-connection results? gates ELECTRICITY_CONSUMPTION / PV / CONGESTION */
    resultsReady?: boolean
    open?: boolean
    congestionDirection?: CongestionDirection
    loopLegend?: readonly LoopLegendRow[]
    onselect?: (id: MapOverlay) => void
    ondirection?: (d: CongestionDirection) => void
    ontoggle?: (open: boolean) => void
  } = $props()

  const projectType = $derived(projectTypeOf(dataset))
  const slots = $derived<readonly OverlaySlot[]>(loadedOverlays(projectType))
  const buckets = $derived(bucketsFor(overlay, projectType))
  const activeDef = $derived(overlayDef(overlay))

  /** CustomButton.setEnabled: served by the API AND (when needed) a completed run. */
  function enabledOf(s: OverlaySlot): boolean {
    return s.enabled && (!s.def.requiresResults || resultsReady)
  }
  /** Why a button is off — the verbatim year-run string wins over the "not served" note. */
  function reasonOf(s: OverlaySlot): string {
    if (!s.enabled) return t(s.def.sourceNoteKey)
    return t('map.overlay.needsYearRun')
  }

  const DIRECTIONS: ReadonlyArray<{ id: CongestionDirection; key: 'map.overlay.congestion.afname' | 'map.overlay.congestion.teruglevering' | 'map.overlay.congestion.beide' }> = [
    { id: 'afname', key: 'map.overlay.congestion.afname' },
    { id: 'teruglevering', key: 'map.overlay.congestion.teruglevering' },
    { id: 'beide', key: 'map.overlay.congestion.beide' },
  ]
</script>

<!-- The strip floats over the map, clear of the two docked panels (see the media query below). -->
<div class="ovl-strip pointer-events-auto" data-testid="map-overlay-strip" data-overlay={overlay}>
  <!-- gr_mapOverlayButtonOpening: OnClick gr_layerButtons.setVisible(!isVisible()) -->
  <button type="button" class="ovl-toggle" aria-expanded={open} data-testid="map-overlay-toggle"
          onclick={() => ontoggle?.(!open)}>
    <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><path d="m12 2 9 5-9 5-9-5 9-5Z"/><path d="m3 12 9 5 9-5"/><path d="m3 17 9 5 9-5"/></svg>
    <span>{t('map.overlay.toggle')}</span>
    <svg class="ovl-chev" class:ovl-chev--open={open} viewBox="0 0 24 24" width="12" height="12" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" aria-hidden="true"><path d="m6 9 6 6 6-6"/></svg>
  </button>

  {#if open}
    <div class="ovl-buttons" role="group" aria-label={t('map.overlay.group')} data-testid="map-overlay-buttons">
      {#each slots as s, i (s.def.id)}
        <div class="ovl-slot" data-slot={i} data-overlay-id={s.def.id} data-enabled={enabledOf(s)}>
          <CustomButton
            label={t(s.def.labelKey)}
            selected={overlay === s.def.id}
            enabled={enabledOf(s)}
            title={enabledOf(s) ? t(s.def.sourceNoteKey) : reasonOf(s)}
            onclick={() => onselect?.(s.def.id)} />
          {#if !enabledOf(s)}
            <p class="ovl-note" data-testid="map-overlay-blocked-note">{reasonOf(s)}</p>
          {/if}
        </div>
      {/each}
    </div>

    <!-- gr_mapOverlayLegenda: one legend group per overlay; DEFAULT has no value coding, so no rows.
         Z3 — WAAROM DEZE LEGENDA HIER BLIJFT en niet mee naar boven verhuist: dit is niet de LEGENDA van
         de kaart, maar de schaal van de GEKOZEN kaartlaag, en die hoort bij de knop die hem kiest. Dat
         is ook wat het flex-lab-patroon doet dat Auke aanwijst (screenshots-anylogic\firefox_cQWn5NsLAv.png):
         elke laag draagt zijn eigen stip in het lagen-paneel zelf. De LEGENDA van de kaart — de klassen
         die het origineel onder de kaart zet — hangt nu boven-links over de kaart (MapLegend, gevoed
         door MapView). -->
    <div class="ovl-legend" data-testid="map-overlay-legend">
      <p class="ovl-legend__title">{t('map.overlay.legendTitle')}</p>
      <p class="ovl-legend__note">{t(activeDef.sourceNoteKey)}</p>
      <!-- G5-F5: the DEMO DATA badge, shown only for an overlay that lib/demoData.ts declares as demo-fed.
           Text + shape, never colour alone (Auke is colourblind). Today that is CUSTOM and nothing else. -->
      {#if isDemoFed(`map.overlay.${overlay}`)}
        <p class="ovl-legend__note"><DemoBadge id={`map.overlay.${overlay}`} /></p>
        <p class="ovl-legend__hint">{demoRow(`map.overlay.${overlay}`)?.source}</p>
      {/if}

      {#if overlay === 'CONGESTION'}
        <!-- rb_mapOverlayLegend_congestion: header + 3 options, verbatim -->
        <p class="ovl-legend__sub">{t('map.overlay.congestion.direction')}</p>
        <div class="ovl-dirs" role="radiogroup" aria-label={t('map.overlay.congestion.direction')}>
          {#each DIRECTIONS as d (d.id)}
            <button type="button" role="radio" aria-checked={congestionDirection === d.id}
                    data-testid="congestion-direction" data-direction={d.id}
                    class="ovl-dir" class:ovl-dir--on={congestionDirection === d.id}
                    onclick={() => ondirection?.(d.id)}>{t(d.key)}</button>
          {/each}
        </div>
      {/if}

      {#if overlay === 'GRID_NEIGHBOURS'}
        {#each loopLegend as row (row.nodeId)}
          <span class="ovl-row" data-testid="map-overlay-legend-row">
            <span class="ovl-rank">{row.rank}</span>
            <span class="ovl-sw" style="background:{row.color}"></span>
            <span>{t('map.overlay.loopPrefix')}{row.rank} · {row.nodeId} ({row.count})</span>
          </span>
        {/each}
        {#if loopLegend.length}<p class="ovl-legend__hint">{t('map.overlay.rankHint')}</p>{/if}
      {:else if buckets.length}
        {#each buckets as b (b.rank)}
          <span class="ovl-row" data-testid="map-overlay-legend-row">
            <span class="ovl-rank">{b.rank}</span>
            <span class="ovl-sw" style="background:{b.color}"></span>
            <span class="ovl-w" style="height:{b.lineWidth}px;background:{b.color}"></span>
            <span>{b.label}</span>
          </span>
        {/each}
        <!-- "geen waarde": rank glyph is a dash, the swatch is DASHED and there is no width bar — three
             shape differences from a real bucket, so it can never be read as class 1 without colour. -->
        <span class="ovl-row" data-testid="map-overlay-legend-row">
          <span class="ovl-rank ovl-rank--none">–</span>
          <span class="ovl-sw ovl-sw--none" style="background:{OVERLAY_UNKNOWN_COLOR}"></span>
          <span class="ovl-w ovl-w--none"></span>
          <span>{t('map.overlay.unknown')}</span>
        </span>
        <p class="ovl-legend__hint">{t('map.overlay.rankHint')}</p>
      {/if}
    </div>
  {/if}
</div>

<style>
  /* Type: every size in this file used to be 9, 10 or 11 px — seven declarations, all under the token
     file's own 12 px floor ("NOOIT kleiner dan 12px", lux-tokens.css). All seven now read --lux-text-xs.
     The remake's own labels are 10 pt (`txt_mapOverlayButton0`, HOLONline2 10) and its `Lagen` toggle 12 pt
     (`txt_mapOverlayButtonOpening`) — the floor wins over the 10 pt, and that deviation is on the record.
     Spacing: the same pass moved 2/3/5 px values onto the 4 px scale (6 px is the one legal in-between
     step, --lux-space-1_5). Width went 216 -> 232 px to absorb the bigger type; the strip is our own
     vertical adaptation of a horizontal row of 60x60 squares, so no spec number moves. */
  /* PLAATS (Z3, plan "Svelte UI in de AnyLogic order"): LINKSONDER IN DE KAART — precies waar het
     origineel zijn `Lagen`-tegel zet (screenshots-anylogic\chrome_qj2sOwbncI.png, linksonder in het
     kaartkader). Dat was hier al zo; alleen het getal 360 is vervangen door het token dat de
     skeleton-unit er voor benoemde. De bovenkant stopt onder de LEGENDA-knop die nu boven-links over
     de kaart hangt (MapLegend, top = --lux-header-offset + ~32px knop), zodat de twee kaartknoppen
     elkaar niet raken zolang de legenda ingeklapt is. */
  .ovl-strip {
    position: fixed;
    left: var(--lux-space-3);
    bottom: var(--lux-space-3);
    z-index: 25;
    width: 232px;
    max-height: calc(100vh - var(--lux-header-offset) - 60px);
    overflow-y: auto;
    display: flex;
    flex-direction: column;
    gap: var(--lux-space-2);
    padding: var(--lux-space-2);
    border: 1px solid var(--lux-border);
    border-radius: var(--lux-radius-md);
    background: color-mix(in srgb, var(--lux-surface) 92%, transparent);
    backdrop-filter: blur(8px);
  }
  /* Clear of the docked left panel (336 px + 12 px gutter) once the panels float over the map.
     Dat is exact --lux-dock-left-clear; het losse getal 360 is weg. */
  @media (min-width: 1024px) { .ovl-strip { left: var(--lux-dock-left-clear); } }

  /* De `Lagen`-knop draagt nu de kleur van het origineel (grondregel 1): de donkerteal tegel met wit
     opschrift, gemeten als #008080 (--lux-tabbar-bg / --lux-tabbar-fg in lux-tokens.css, atlas-tabel).
     Wit op die teal is 4.77:1 — AA voor gewone tekst. De kleur is thema-onafhankelijk, net als de rest
     van dat gemeten palet, dus de knop ziet er in beide thema's hetzelfde uit — precies de bedoeling
     bij een knop die over een kaart hangt. */
  .ovl-toggle {
    display: flex; align-items: center; gap: var(--lux-space-2);
    width: 100%; padding: var(--lux-space-1_5) var(--lux-space-2);
    border: 1px solid var(--lux-tabbar-bg); border-radius: var(--lux-radius-sm);
    background: var(--lux-tabbar-bg); color: var(--lux-tabbar-fg);
    font-family: var(--lux-font-heading); font-size: var(--lux-text-xs); font-weight: 700;
    letter-spacing: 0.02em; cursor: pointer;
  }
  .ovl-toggle:hover { border-color: var(--lux-accent-border); background: var(--lux-accent-fill); color: var(--lux-on-accent); }
  .ovl-toggle:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 2px; }
  .ovl-chev { margin-left: auto; transition: transform var(--lux-transition); }
  .ovl-chev--open { transform: rotate(180deg); }

  .ovl-buttons { display: flex; flex-direction: column; gap: var(--lux-space-1); }
  .ovl-slot { display: flex; flex-direction: column; gap: var(--lux-space-1); }

  /* ── The CustomButton 4-state visual model, as the remake styles THESE eight slots ─────────────────
     REMAKE_SPEC - Zero_Interface shell §1.1 + §3.1; values re-read from the remake clone
     (Zero_Interface/Variables.xml, v_mapOverlayButton*Styling — CustomButtonStateStyle(fill, text, line,
     lineStyle, lineWidth)):
       default              (239,239,239) · black · line (148,215,209) · SOLID · 1
       selected             white         · black · line (148,215,209) · SOLID · 2
       disabled             silver        · black · line gray          · SOLID · 1
       disabledAndSelected  == disabled   (the constructor passes the disabled record twice, 8/8 slots)
     Translated to LUX tokens, keeping the model's OWN carriers rather than its literal colours: what
     separates selected from default in the source is the LINE WIDTH (1 -> 2), and what the record makes
     available for disabled is the LINE STYLE. Both are non-colour, so both are used as such here.
     ONE DELIBERATE DEVIATION: the source makes disabled+selected pixel-identical to disabled, which would
     hide which overlay is active while results are stale. The check mark stays; the fill goes disabled. */
  .ovl-slot :global(.cbtn) {
    width: 100%; justify-content: flex-start; text-align: left;
    border-color: var(--lux-accent-border);   /* state 1 default: the source's teal line, width 1 */
  }
  .ovl-slot :global(.cbtn__label) { white-space: normal; }
  /* state 2 selected — line width 2 (an outer ring, so the box does not resize), on top of the primitive's
     own three cues: check-mark glyph, inset ring and weight 800. */
  .ovl-slot :global(.cbtn--selected) {
    box-shadow: inset 0 0 0 2px var(--lux-accent-fill), 0 0 0 2px var(--lux-accent-border);
  }
  /* state 3 disabled — DASHED line (the record's lineStyle slot) + a flat surface. The primitive's blanket
     opacity 0.45 is dropped here: it also faded the label, and this strip's labels are already the smallest
     text on the map screen. Shape and text stay readable; only the colour goes quiet. */
  .ovl-slot :global(.cbtn:disabled) {
    opacity: 1;
    background: var(--lux-surface);
    border-style: dashed;
    border-color: var(--lux-border-strong);
    color: var(--lux-text-faint);
  }
  /* state 4 disabled + selected — disabled surface, dashed line, but the check mark and the bold label
     survive so the active-yet-unavailable overlay is still identifiable. */
  .ovl-slot :global(.cbtn--selected:disabled) {
    background: var(--lux-surface-2);
    color: var(--lux-text-muted);
    box-shadow: inset 0 0 0 2px var(--lux-border-strong);
  }

  .ovl-note { padding: 0 var(--lux-space-1) var(--lux-space-1); font-size: var(--lux-text-xs); line-height: 1.35; color: var(--lux-text-faint); }

  .ovl-legend { display: flex; flex-direction: column; gap: var(--lux-space-1); border-top: 1px solid var(--lux-border); padding-top: var(--lux-space-2); }
  .ovl-legend__title { font-family: var(--lux-font-heading); font-size: var(--lux-text-xs); font-weight: 700; letter-spacing: 0.08em; color: var(--lux-text-faint); }
  .ovl-legend__note, .ovl-legend__hint { font-size: var(--lux-text-xs); line-height: 1.35; color: var(--lux-text-faint); }
  .ovl-legend__sub { margin-top: var(--lux-space-1); font-size: var(--lux-text-xs); font-weight: 600; color: var(--lux-text-muted); }

  .ovl-row { display: flex; align-items: center; gap: var(--lux-space-1_5); font-size: var(--lux-text-xs); color: var(--lux-text-muted); }
  .ovl-rank {
    display: inline-grid; place-items: center; flex: none;
    width: 18px; height: 18px; border-radius: var(--lux-radius-sm);
    border: 1px solid var(--lux-border); background: var(--lux-surface-2);
    font-size: var(--lux-text-xs); font-weight: 700; color: var(--lux-text);
  }
  .ovl-rank--none { color: var(--lux-text-faint); }
  .ovl-sw { display: inline-block; width: 12px; height: 10px; border-radius: 2px; flex: none; }
  /* "geen waarde" carries three shape cues next to its grey: dashed swatch, dash glyph, empty width slot. */
  .ovl-sw--none { border: 1px dashed var(--lux-text-faint); background-clip: padding-box; }
  .ovl-w { display: inline-block; width: 14px; border-radius: 1px; flex: none; }
  .ovl-w--none { height: 1px; background: var(--lux-border-strong); }

  .ovl-dirs { display: flex; flex-wrap: wrap; gap: var(--lux-space-1); }
  .ovl-dir {
    padding: var(--lux-space-1) var(--lux-space-1_5); border: 1px solid var(--lux-border); border-radius: var(--lux-radius-full);
    background: transparent; color: var(--lux-text-muted); font-size: var(--lux-text-xs); cursor: pointer;
  }
  /* Chosen direction: accent fill + weight 700 + an inset ring — the same three-cue recipe as CustomButton
     and .gc-opt--on, so no state in this screen is signalled by colour alone. */
  .ovl-dir--on {
    border-color: var(--lux-accent-fill); background: var(--lux-accent-fill);
    color: var(--lux-on-accent); font-weight: 700;
    box-shadow: inset 0 0 0 2px var(--lux-accent-fill);
  }
  .ovl-dir:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 2px; }
</style>
