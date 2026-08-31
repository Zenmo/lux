<script lang="ts">
  // The map-overlay control: a strip of CustomButton slots with radio semantics (no deselect on
  // re-click), plus a legend for the chosen overlay's scale and (for CONGESTION) a direction choice.
  //
  // This is a section inside the header's "Layers" popover, not a separate floating panel — there is
  // only one layers control, and it lives there.
  //
  // Slot order and every string come from lib/overlays.ts / lib/i18n/labels.ts, not from markup. Which
  // buttons exist is driven by `activeOverlayTypes` (the project's own overlay list) — an overlay the
  // project doesn't enable gets no button at all.
  //
  // Colourblind rule: each legend row shows the swatch AND the rank number drawn on the building AND a
  // line whose width matches that building's outline width. Three cues, only one of which is colour.
  import CustomButton from '../common/CustomButton.svelte'
  import SegmentedControl from '../common/SegmentedControl.svelte'
  import { t, tf } from '../../i18n/labels'
  import DemoBadge from './DemoBadge.svelte'
  import { isDemoFed, demoRow } from '../../demoData'
  import { loadedOverlays, bucketsFor, overlayDef, projectTypeOf,
    type MapOverlay, type OverlaySlot } from '../../overlays'
  // Swatch colours come from the styleguide table (overlayVar), not from bucketsFor()'s own `color`
  // column — that guarantees the legend always matches what the map draws, since both read the same
  // table (lib/map/overlayPalette.ts).
  import { overlayVar, OVERLAY_UNKNOWN_TOKEN } from '../../map/overlayPalette'

  /**
   * No `color` field: the swatch comes from overlayVar('GRID_NEIGHBOURS', rank). `unknown` marks
   * buildings that hang under no MS ring — no rank, no ring node — drawn with the same striped
   * "unknown" swatch used by the other overlays.
   */
  export interface LoopLegendRow {
    readonly rank: number
    readonly nodeId: string
    readonly count: number
    readonly unknown?: boolean
  }
  export type CongestionDirection = 'afname' | 'teruglevering' | 'beide'

  let { dataset = '', overlay = 'DEFAULT' as MapOverlay, resultsReady = false,
    activeOverlayTypes = null, congestionDirection = 'afname' as CongestionDirection,
    loopLegend = [] as readonly LoopLegendRow[], onselect, ondirection }: {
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

<!-- A section inside the header's layers popover, not a floating panel of its own. -->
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

    <!-- One legend group per overlay; DEFAULT has no value coding, so no rows. This is the SCALE of the
         chosen overlay, not the map's own legend of feature classes — that lives in the header's
         separate Legend button (components/header/HeaderLegend.svelte, fed via lib/map/mapChrome.svelte.js).
         Each overlay's scale belongs next to the button that chooses it. -->
    <div class="ovl-legend" data-testid="map-overlay-legend">
      <p class="ovl-legend__title">{t('map.overlay.legendTitle')}</p>
      <p class="ovl-legend__note">{t(activeDef.sourceNoteKey)}</p>
      <!-- The DEMO DATA badge, shown only for an overlay lib/demoData.ts declares as demo-fed. Text +
           shape, never colour alone. Today that is CUSTOM and nothing else. -->
      {#if isDemoFed(`map.overlay.${overlay}`)}
        <p class="ovl-legend__note"><DemoBadge id={`map.overlay.${overlay}`} /></p>
        <p class="ovl-legend__hint">{demoRow(`map.overlay.${overlay}`)?.source}</p>
      {/if}

      {#if overlay === 'CONGESTION'}
        <!-- Header + three direction options. -->
        <p class="ovl-legend__sub">{t('map.overlay.congestion.direction')}</p>
        <!-- Same connected choice-list shape used elsewhere. -->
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
            <!-- Two shape cues alongside the grey, like the "no value" row below: a dash instead of a
                 rank number and a dashed swatch — so this row never reads as loop 1 without colour. -->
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
    </div>
</div>

<style>
  /* Text never goes below --lux-text-xs (12px), even where the button labels would otherwise be smaller.
     No position/width/background here — those come from the layers panel around it; this block only
     manages its own internal stacking. */
  .ovl-strip {
    display: flex;
    flex-direction: column;
    gap: var(--lux-space-2);
  }

  .ovl-buttons { display: flex; flex-direction: column; gap: var(--lux-space-1); }
  .ovl-slot { display: flex; flex-direction: column; gap: var(--lux-space-1); }

  /* Four button states (default / selected / disabled / disabled+selected), distinguished by line width
     and line style rather than colour, so the distinction survives greyscale.
     Deliberate deviation: disabled+selected is NOT visually identical to plain disabled — the check
     mark and fill stay legible, so it's still clear which overlay is active while its results are stale. */
  .ovl-slot :global(.cbtn) {
    width: 100%; justify-content: flex-start; text-align: left;
    border-color: var(--lux-accent-border);   /* default: thin accent line */
  }
  .ovl-slot :global(.cbtn__label) { white-space: normal; }
  /* Selected: a thicker outer ring (doesn't resize the box), on top of the primitive's own check-mark,
     inset ring and bold weight. */
  .ovl-slot :global(.cbtn--selected) {
    box-shadow: inset 0 0 0 2px var(--lux-accent-fill), 0 0 0 2px var(--lux-accent-border);
  }
  /* Disabled: dashed line + flat surface, no opacity fade — labels here are already the smallest text
     on the map screen and must stay readable. */
  .ovl-slot :global(.cbtn:disabled) {
    opacity: 1;
    background: var(--lux-surface);
    border-style: dashed;
    border-color: var(--lux-border-strong);
    color: var(--lux-text-faint);
  }
  /* Disabled + selected: disabled surface and dashed line, but the check mark and bold label survive
     so an active-but-unavailable overlay stays identifiable. */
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
  /* corner-audit: exempt — legend swatch, 12x10px. Too small for the house corner shape to read as
     anything but a rendering fault; swatch shape carries meaning here and must stay identical across
     all legend marks. */
  .ovl-sw { display: inline-block; width: 12px; height: 10px; border-radius: 2px; flex: none; }
  /* "no value" carries three shape cues next to its grey: dashed swatch, dash glyph, empty width slot. */
  .ovl-sw--none { border: 1px dashed var(--lux-text-faint); background-clip: padding-box; }
  /* corner-audit: exempt — legend line mark, 14px wide, 1px radius. Same family as .ovl-sw. */
  .ovl-w { display: inline-block; width: 14px; border-radius: 1px; flex: none; }
  .ovl-w--none { height: 1px; background: var(--lux-border-strong); }

  /* The three direction pills are SegmentedControl now; the primitive carries the state cues. */
  .ovl-dirs { display: flex; flex-wrap: wrap; gap: var(--lux-space-1); }
</style>
