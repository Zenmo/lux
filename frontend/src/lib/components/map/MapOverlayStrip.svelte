<script lang="ts">
  // The remake's map-overlay control (REMAKE_SPEC - Zero_Interface shell.md §3): a strip of 8 CustomButton
  // slots (`gr_layerButtons`) with radio semantics (`f_selectMapOverlayButton`: no deselect-by-reclick),
  // plus the per-overlay legend group (`gr_mapOverlayLegenda`) and the congestion direction radio
  // (`rb_mapOverlayLegend_congestion`).
  //
  // SMAAKRONDE 1 (Auke, 26 juli): dit blok hing als eigen `Lagen`-tegel linksonder over de kaart, terwijl er
  // bovenin al een `Lagen`-knop stond — twee lagen-knoppen. Het is nu een SECTIE BINNEN die ene knop: geen
  // eigen positie, geen eigen open/dicht-toggle (de popover erboven is de toggle). Er is nog één lagen-
  // bediening, en die staat bovenaan.
  //
  // Everything comes from lib/overlays.ts — the slot order is `f_initializeMapOverlayButtons`' add-order, not
  // markup (issue #5). Every string comes from lib/i18n/labels.ts.
  //
  // WELKE KNOPPEN ER STAAN (21 aug): precies de lagen uit `ProjectSettings.active_map_overlay_types` van dit
  // project, doorgegeven als `activeOverlayTypes`. De strip toonde tot vandaag alle acht enum-waarden, met de
  // niet-gekozen lagen grijs erachter — waaronder CUSTOM, de projectspecifieke haak die in de bron letterlijk
  // "OVERSCHRIJF DIT VELD" heet. Wat het project niet aanzet, is nu geen knop meer.
  //
  // Colorblind rule: each legend row shows the swatch AND the rank number that is drawn on the building AND a
  // line whose width matches that building's outline width. Three cues, only one of which is colour.
  import CustomButton from '../common/CustomButton.svelte'
  import SegmentedControl from '../common/SegmentedControl.svelte'
  import { t, tf } from '../../i18n/labels'
  import DemoBadge from './DemoBadge.svelte'
  import { isDemoFed, demoRow } from '../../demoData'
  import { loadedOverlays, bucketsFor, overlayDef, projectTypeOf,
    type MapOverlay, type OverlaySlot } from '../../overlays'
  // De KLEUREN van de schaal komen uit de stijlgids, niet uit de bucket-tabel: `bucketsFor()` levert de
  // grenzen, de teksten, het rangnummer en de lijndikte, maar zijn `color`-kolom is een hex-letterlijk uit
  // lib/overlays.ts en wordt hier niet meer gelezen. Zo tekenen deze swatches gegarandeerd hetzelfde als
  // de kaart, die dezelfde tabel gebruikt (lib/map/overlayPalette.ts).
  import { overlayVar, OVERLAY_UNKNOWN_TOKEN } from '../../map/overlayPalette'

  /**
   * Geen `color` in deze rij: de swatch komt uit overlayVar('GRID_NEIGHBOURS', rank), zie hierboven.
   * `unknown` markeert de rij van de panden die onder geen enkele MS-ring hangen: die heeft geen rang en
   * geen ring-knoop, en wordt met dezelfde gestreepte onbekend-swatch getekend als bij de andere lagen.
   */
  export interface LoopLegendRow {
    readonly rank: number
    readonly nodeId: string
    readonly count: number
    readonly unknown?: boolean
  }
  export type CongestionDirection = 'afname' | 'teruglevering' | 'beide'

  /**
   * Eén rij per parkeersoort die dit project ECHT laadt (issue #129) — App telt ze uit /geo.parkingSpaces,
   * zoals de bron `c_modelActiveParkingSpaceTypes` tijdens het laden vult en zijn legenda daaruit opbouwt.
   * `unknown` markeert de vlakken zonder type: geen rang, geen breedtebalk, gestreepte swatch.
   */
  export interface ParkingLegendRow {
    readonly rank: number
    readonly label: string
    readonly lineWidth: number
    readonly count: number
    readonly unknown?: boolean
  }

  let { dataset = '', overlay = 'DEFAULT' as MapOverlay, resultsReady = false,
    activeOverlayTypes = null, congestionDirection = 'afname' as CongestionDirection,
    loopLegend = [] as readonly LoopLegendRow[], parkingLegend = [] as readonly ParkingLegendRow[],
    onselect, ondirection }: {
    dataset?: string
    overlay?: MapOverlay
    /** does the engine payload carry per-connection results? gates ELECTRICITY_CONSUMPTION / PV / CONGESTION */
    resultsReady?: boolean
    /**
     * `ProjectSettings.active_map_overlay_types`, as served in `catalog.settings.activeMapOverlayTypes` and
     * parsed by `parseActiveMapOverlayTypes`. THIS decides which buttons exist — the strip offers what the
     * project listed and nothing more. null = no project list (the static-snapshot fallback), which sends
     * `loadedOverlays` to its per-project-type add-order.
     */
    activeOverlayTypes?: readonly MapOverlay[] | null
    congestionDirection?: CongestionDirection
    loopLegend?: readonly LoopLegendRow[]
    /** de parkeervlak-klassen van PARKING_TYPE; leeg als het project geen parkeervlakken laadt */
    parkingLegend?: readonly ParkingLegendRow[]
    onselect?: (id: MapOverlay) => void
    ondirection?: (d: CongestionDirection) => void
  } = $props()

  const projectType = $derived(projectTypeOf(dataset))
  const slots = $derived<readonly OverlaySlot[]>(loadedOverlays(projectType, activeOverlayTypes))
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

<!-- Een sectie in het lagen-paneel bovenin, geen zwevende tegel meer. -->
<div class="ovl-strip" data-testid="map-overlay-strip" data-overlay={overlay}>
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
         die het origineel onder de kaart zet — hing tot 27 juli boven-links OVER de kaart en is sindsdien
         een eigen knop in de kopbalk, direct naast Lagen (components/header/HeaderLegend.svelte, gevoed via
         lib/map/mapChrome.svelte.js). -->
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
        <!-- A2 (Auke, 26 Jul): same connected square choice-list as everywhere else. Same handler, same ids. -->
        <div class="ovl-dirs">
          <SegmentedControl
            as="radio"
            layout="wrap"
            size="sm"
            ariaLabel={t('map.overlay.congestion.direction')}
            value={congestionDirection}
            onselect={(v) => ondirection?.(v)}
            options={DIRECTIONS.map((d) => ({ value: d.id, label: t(d.key), testid: 'congestion-direction' }))} />
        </div>
      {/if}

      {#if overlay === 'GRID_NEIGHBOURS'}
        {#each loopLegend as row (`${row.rank}|${row.nodeId}`)}
          {#if row.unknown}
            <!-- Twee vormcues naast het grijs, net als de "geen waarde"-rij hieronder: een streepje in
                 plaats van een rangnummer en een gestreepte swatch. (De breedtebalk is de derde cue van
                 die rij; de lus-rijen hierboven dragen er zelf geen, dus hier zou hij niets scheiden.)
                 Zo leest deze rij ook zonder kleur nooit als lus 1. -->
            <span class="ovl-row" data-testid="map-overlay-legend-row">
              <span class="ovl-rank ovl-rank--none">–</span>
              <span class="ovl-sw ovl-sw--none" style="background:var({OVERLAY_UNKNOWN_TOKEN})"></span>
              <span>{t('map.overlay.unknown')} ({row.count})</span>
            </span>
          {:else}
            <span class="ovl-row" data-testid="map-overlay-legend-row">
              <span class="ovl-rank">{row.rank}</span>
              <span class="ovl-sw" style="background:{overlayVar('GRID_NEIGHBOURS', row.rank)}"></span>
              <span>{t('map.overlay.loopPrefix')}{row.rank} · {row.nodeId} ({row.count})</span>
            </span>
          {/if}
        {/each}
        {#if loopLegend.length}<p class="ovl-legend__hint">{t('map.overlay.rankHint')}</p>{/if}
      {:else if buckets.length}
        {#each buckets as b (b.rank)}
          <span class="ovl-row" data-testid="map-overlay-legend-row">
            <span class="ovl-rank">{b.rank}</span>
            <span class="ovl-sw" style="background:{overlayVar(overlay, b.rank)}"></span>
            <span class="ovl-w" style="height:{b.lineWidth}px;background:{overlayVar(overlay, b.rank)}"></span>
            <span>{b.label}</span>
          </span>
        {/each}
        <!-- "geen waarde": rank glyph is a dash, the swatch is DASHED and there is no width bar — three
             shape differences from a real bucket, so it can never be read as class 1 without colour. -->
        <span class="ovl-row" data-testid="map-overlay-legend-row">
          <span class="ovl-rank ovl-rank--none">–</span>
          <span class="ovl-sw ovl-sw--none" style="background:var({OVERLAY_UNKNOWN_TOKEN})"></span>
          <span class="ovl-w ovl-w--none"></span>
          <span>{t('map.overlay.unknown')}</span>
        </span>
        <p class="ovl-legend__hint">{t('map.overlay.rankHint')}</p>
      {/if}

      <!-- issue #129 — TWEEDE BLOK van Parkeertype: de parkeervlakken zelf, op hun eigen OL_ParkingSpaceType.
           Het staat apart en niet tussen de rijen hierboven, want dat zijn de PANDEN (eigen oprit / openbaar
           parkeren) en dit zijn de VLAKKEN. Twee klassenverzamelingen, twee kleurenrijtjes, twee kopjes —
           anders zou rang 1 in de ene lijst dezelfde swatch krijgen als rang 1 in de andere. Ontbreekt het
           project een soort, dan ontbreekt zijn rij: precies wat c_modelActiveParkingSpaceTypes doet. -->
      {#if overlay === 'PARKING_TYPE' && parkingLegend.length}
        <p class="ovl-legend__sub">{t('map.overlay.parkingSpaces.legend')}</p>
        <p class="ovl-legend__note">{t('map.overlay.parkingSpaces.note')}</p>
        {#each parkingLegend as row (row.unknown ? 'unknown' : row.rank)}
          {#if row.unknown}
            <span class="ovl-row" data-testid="map-overlay-parking-row">
              <span class="ovl-rank ovl-rank--none">–</span>
              <span class="ovl-sw ovl-sw--none" style="background:var({OVERLAY_UNKNOWN_TOKEN})"></span>
              <span class="ovl-w ovl-w--none"></span>
              <span>{row.label} ({row.count})</span>
            </span>
          {:else}
            <span class="ovl-row" data-testid="map-overlay-parking-row">
              <span class="ovl-rank">{row.rank}</span>
              <span class="ovl-sw" style="background:{overlayVar('PARKING_SPACE', row.rank)}"></span>
              <span class="ovl-w" style="height:{row.lineWidth}px;background:{overlayVar('PARKING_SPACE', row.rank)}"></span>
              <span>{row.label} ({row.count})</span>
            </span>
          {/if}
        {/each}
      {/if}
    </div>
</div>

<style>
  /* Type: every size in this file used to be 9, 10 or 11 px — seven declarations, all under the token
     file's own 12 px floor ("NOOIT kleiner dan 12px", lux-tokens.css). All seven now read --lux-text-xs.
     The remake's own labels are 10 pt (`txt_mapOverlayButton0`, HOLONline2 10) and its `Lagen` toggle 12 pt
     (`txt_mapOverlayButtonOpening`) — the floor wins over the 10 pt, and that deviation is on the record.
     Spacing: the same pass moved 2/3/5 px values onto the 4 px scale (6 px is the one legal in-between
     step, --lux-space-1_5). Width went 216 -> 232 px to absorb the bigger type; the strip is our own
     vertical adaptation of a horizontal row of 60x60 squares, so no spec number moves. */
  /* PLAATS (smaakronde 1): niet meer linksonder over de kaart, maar IN het lagen-paneel van de knop
     bovenin. Vandaar geen position/width/achtergrond meer — die komen nu van het paneel eromheen;
     dit blok regelt alleen zijn eigen stapeling. */
  .ovl-strip {
    display: flex;
    flex-direction: column;
    gap: var(--lux-space-2);
  }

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
  /* corner-audit: exempt — legend swatch, 12x10px. The house shape (top-right square, A-35) is for
     rectangles you read as boxes; on a mark this small a 2px notch reads as a rendering fault, and
     swatch shape carries meaning here, so it stays identical across all the legend marks. */
  .ovl-sw { display: inline-block; width: 12px; height: 10px; border-radius: 2px; flex: none; }
  /* "geen waarde" carries three shape cues next to its grey: dashed swatch, dash glyph, empty width slot. */
  .ovl-sw--none { border: 1px dashed var(--lux-text-faint); background-clip: padding-box; }
  /* corner-audit: exempt — legend line mark, 14px wide, 1px radius. Same family as .ovl-sw. */
  .ovl-w { display: inline-block; width: 14px; border-radius: 1px; flex: none; }
  .ovl-w--none { height: 1px; background: var(--lux-border-strong); }

  /* The three direction pills are SegmentedControl now; the primitive carries the state cues. */
  .ovl-dirs { display: flex; flex-wrap: wrap; gap: var(--lux-space-1); }
</style>
