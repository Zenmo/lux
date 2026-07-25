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

    <!-- gr_mapOverlayLegenda: one legend group per overlay; DEFAULT has no value coding, so no rows. -->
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
        <span class="ovl-row" data-testid="map-overlay-legend-row">
          <span class="ovl-rank ovl-rank--none">–</span>
          <span class="ovl-sw" style="background:{OVERLAY_UNKNOWN_COLOR}"></span>
          <span>{t('map.overlay.unknown')}</span>
        </span>
        <p class="ovl-legend__hint">{t('map.overlay.rankHint')}</p>
      {/if}
    </div>
  {/if}
</div>

<style>
  .ovl-strip {
    position: fixed;
    left: 12px;
    bottom: 12px;
    z-index: 25;
    width: 216px;
    max-height: calc(100vh - 140px);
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
  /* Clear of the docked left panel (336 px + 12 px gutter) once the panels float over the map. */
  @media (min-width: 1024px) { .ovl-strip { left: 360px; } }

  .ovl-toggle {
    display: flex; align-items: center; gap: var(--lux-space-2);
    width: 100%; padding: 6px 8px;
    border: 1px solid var(--lux-border); border-radius: var(--lux-radius-sm);
    background: var(--lux-surface-2); color: var(--lux-text);
    font-family: var(--lux-font-heading); font-size: var(--lux-text-xs); font-weight: 700;
    letter-spacing: 0.02em; cursor: pointer;
  }
  .ovl-toggle:hover { border-color: var(--lux-accent-border); color: var(--lux-accent-strong); }
  .ovl-toggle:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 2px; }
  .ovl-chev { margin-left: auto; transition: transform var(--lux-transition); }
  .ovl-chev--open { transform: rotate(180deg); }

  .ovl-buttons { display: flex; flex-direction: column; gap: 4px; }
  .ovl-slot { display: flex; flex-direction: column; gap: 2px; }
  /* The CustomButton primitive is inline by default; in this vertical strip it fills the width and wraps. */
  .ovl-slot :global(.cbtn) { width: 100%; justify-content: flex-start; text-align: left; }
  .ovl-slot :global(.cbtn__label) { white-space: normal; }

  .ovl-note { padding: 0 4px 2px; font-size: 10px; line-height: 1.35; color: var(--lux-text-faint); }

  .ovl-legend { display: flex; flex-direction: column; gap: 3px; border-top: 1px solid var(--lux-border); padding-top: var(--lux-space-2); }
  .ovl-legend__title { font-family: var(--lux-font-heading); font-size: 10px; font-weight: 700; letter-spacing: 0.08em; color: var(--lux-text-faint); }
  .ovl-legend__note, .ovl-legend__hint { font-size: 10px; line-height: 1.35; color: var(--lux-text-faint); }
  .ovl-legend__sub { margin-top: 2px; font-size: 10px; font-weight: 600; color: var(--lux-text-muted); }

  .ovl-row { display: flex; align-items: center; gap: 5px; font-size: 11px; color: var(--lux-text-muted); }
  .ovl-rank {
    display: inline-grid; place-items: center; flex: none;
    width: 14px; height: 14px; border-radius: 3px;
    border: 1px solid var(--lux-border); background: var(--lux-surface-2);
    font-size: 9px; font-weight: 700; color: var(--lux-text);
  }
  .ovl-rank--none { color: var(--lux-text-faint); }
  .ovl-sw { display: inline-block; width: 12px; height: 10px; border-radius: 2px; flex: none; }
  .ovl-w { display: inline-block; width: 14px; border-radius: 1px; flex: none; }

  .ovl-dirs { display: flex; flex-wrap: wrap; gap: 3px; }
  .ovl-dir {
    padding: 2px 6px; border: 1px solid var(--lux-border); border-radius: 999px;
    background: transparent; color: var(--lux-text-muted); font-size: 10px; cursor: pointer;
  }
  .ovl-dir--on { border-color: var(--lux-accent-fill); background: var(--lux-accent-fill); color: #fff; font-weight: 700; }
  .ovl-dir:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 2px; }
</style>
