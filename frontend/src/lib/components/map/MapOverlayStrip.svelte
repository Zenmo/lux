<script lang="ts">
  // The map-overlay control: a strip of CustomButton slots with radio semantics (no deselect on
  // re-click), plus (for CONGESTION) a direction choice.
  //
  // This is a section inside the header's "Layers" popover, not a separate floating panel — there is
  // only one layers control, and it lives there. The chosen overlay's legend is not drawn here: it lives
  // in the header's Legend button (components/header/HeaderLegend.svelte, fed via lib/map/mapChrome.svelte.js).
  //
  // Slot order and every string come from lib/overlays.ts / lib/i18n/labels.ts, not from markup. Which
  // buttons exist is driven by `activeOverlayTypes` (the project's own overlay list) — an overlay the
  // project doesn't enable gets no button at all.
  import CustomButton from '../common/CustomButton.svelte'
  import SegmentedControl from '../common/SegmentedControl.svelte'
  import { t, tf } from '../../i18n/labels'
  import { loadedOverlays, projectTypeOf, type MapOverlay, type OverlaySlot } from '../../overlays'

  export type CongestionDirection = 'afname' | 'teruglevering' | 'beide'

  let { dataset = '', overlay = 'DEFAULT' as MapOverlay, resultsReady = false,
    activeOverlayTypes = null, congestionDirection = 'afname' as CongestionDirection,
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
    onselect?: (id: MapOverlay) => void
    ondirection?: (d: CongestionDirection) => void
  } = $props()

  const projectType = $derived(projectTypeOf(dataset))
  const slots = $derived<readonly OverlaySlot[]>(loadedOverlays(projectType, activeOverlayTypes))

  /** CustomButton.setEnabled: served by the API AND (when needed) a completed run. */
  function enabledOf(s: OverlaySlot): boolean {
    return s.enabled && (!s.def.requiresResults || resultsReady)
  }
  /** The button's tooltip: where the overlay's numbers come from. DEFAULT has no such note. */
  function noteOf(s: OverlaySlot): string {
    return s.def.sourceNoteKey ? t(s.def.sourceNoteKey) : ''
  }
  /** Why a button is off — the verbatim year-run string wins over the "not served" note. */
  function reasonOf(s: OverlaySlot): string {
    if (!s.enabled) return noteOf(s)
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
            title={enabledOf(s) ? noteOf(s) : reasonOf(s)}
            onclick={() => onselect?.(s.def.id)} />
          {#if !enabledOf(s)}
            <p class="ovl-note" data-testid="map-overlay-blocked-note">{reasonOf(s)}</p>
          {/if}
        </div>
      {/each}
    </div>

    {#if overlay === 'CONGESTION'}
      <!-- Header + three direction options. -->
      <div class="congestion-direction">
        <p class="congestion-direction__title">{t('map.overlay.congestion.direction')}</p>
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
      </div>
    {/if}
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

  .congestion-direction {
    display: flex; flex-direction: column; gap: var(--lux-space-1);
    border-top: 1px solid var(--lux-border); padding-top: var(--lux-space-2);
  }
  .congestion-direction__title { font-size: var(--lux-text-xs); font-weight: 600; color: var(--lux-text-muted); }

  /* The three direction pills are SegmentedControl now; the primitive carries the state cues. */
  .ovl-dirs { display: flex; flex-wrap: wrap; gap: var(--lux-space-1); }
</style>
