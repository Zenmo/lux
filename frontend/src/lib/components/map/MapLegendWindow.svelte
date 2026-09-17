<script>
  // THE LEGEND, as a window folded against the map's top-right edge, right beside the results rail. It used
  // to be a button in the header opening a popover; the legend explains the map, so it lives on the map now.
  //
  // Folded, it is only its tab: a narrow upright "LEGENDA" strip on the map's right edge, which keeps the map
  // itself free. A click folds the window out TO THE LEFT of the tab — the tab stays where it was, with its
  // chevron turned round, so the same spot folds it back in.
  //
  // It is a window like the others over the map, so it starts at --lux-header-offset: level with the rails,
  // and below the Calculate bar while that bar is on screen (the opened window is wide enough to reach it).
  //
  // The rows come from the shared map-chrome state, published by MapView; LegendBody.svelte draws them.
  // Open is never colour alone: `aria-expanded`, the chevron's direction, and the window itself.
  import { fly } from 'svelte/transition'
  import LegendBody from '../../map/LegendBody.svelte'
  import { mapChrome } from '../../map/mapChrome.svelte.js'
  import { t } from '../../i18n/labels'

  let open = $state(false)
  const groups = $derived(mapChrome.legendGroups ?? [])
  // A window sliding out is motion; honour the OS setting the rest of the app honours.
  const motion = typeof matchMedia === 'function' && matchMedia('(prefers-reduced-motion: reduce)').matches ? 0 : 160
</script>

<section class="mlw" data-testid="map-legend" data-open={open} aria-label={t('mapLegend.title')}>
  {#if open}
    <div class="mlw__window" id="map-legend-window" data-testid="map-legend-body"
         transition:fly={{ x: 24, duration: motion }}>
      <p class="mlw__title">{t('mapLegend.title')}</p>
      <div class="mlw__body lux-scroll">
        <LegendBody {groups} />
      </div>
    </div>
  {/if}
  <button type="button" class="mlw__tab" data-testid="map-legend-toggle"
          aria-expanded={open} aria-controls="map-legend-window"
          title={t(open ? 'mapLegend.hide' : 'mapLegend.show')} aria-label={t(open ? 'mapLegend.hide' : 'mapLegend.show')}
          onclick={() => (open = !open)}>
    <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true">
      <path d="M8 6h13M8 12h13M8 18h13"/><path d="M3 6h.01M3 12h.01M3 18h.01"/>
    </svg>
    <span class="mlw__tabtxt">{t('mapLegend.title')}</span>
    <!-- Points the way the window moves: out to the left when folded, back in to the right when open. -->
    <svg class="mlw__chev" class:mlw__chev--in={open} viewBox="0 0 24 24" width="14" height="14" fill="none"
         stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
      <path d="m15 6-6 6 6 6"/>
    </svg>
  </button>
</section>

<style>
  /* Top-right of the MAP: one gutter left of the results rail (which widens from 1700px). Below lg the app
     stacks and it falls back to the window's own corner. The window opens to the left of the tab, so the
     tab never moves. */
  .mlw {
    position: fixed;
    top: var(--lux-header-offset);
    right: var(--lux-space-3);
    z-index: 26;
    display: flex;
    align-items: flex-start;
    pointer-events: none;
  }
  .mlw > * { pointer-events: auto; }
  @media (min-width: 1024px) { .mlw { right: var(--lux-dock-right-clear); } }
  @media (min-width: 1700px) { .mlw { right: calc(var(--lux-rail-right-w-wide) + 2 * var(--lux-zone-gap)); } }

  /* THE TAB: an upright strip in the frame the other map buttons use — white border, the same rounding and
     shadow, the brand teal with white ink. */
  .mlw__tab {
    flex: none;
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: var(--lux-space-2);
    width: var(--lux-map-tab);
    padding: var(--lux-space-2) 0;
    border: 2px solid #ffffff;
    border-radius: var(--lux-radius-md);
    background: var(--lux-brand-teal);
    box-shadow: var(--lux-shadow-2);
    color: #ffffff;
    cursor: pointer;
    transition: background var(--lux-transition), box-shadow var(--lux-transition);
  }
  .mlw__tab:hover { background: var(--lux-accent-fill-hover); box-shadow: var(--lux-shadow-3); }
  .mlw__tab:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 2px; }
  /* Open: the same accent ring the layer buttons get when they are open. */
  .mlw__tab[aria-expanded='true'] { border-color: var(--lux-accent-fill); box-shadow: 0 0 0 2px var(--lux-accent-fill), var(--lux-shadow-2); }
  /* The word runs upright, read bottom to top, so the tab stays narrow. */
  .mlw__tabtxt {
    writing-mode: vertical-rl;
    transform: rotate(180deg);
    font-family: var(--lux-font-heading);
    font-size: var(--lux-text-xs);
    font-weight: 700;
    letter-spacing: 0.08em;
    white-space: nowrap;
  }
  .mlw__chev { transition: transform var(--lux-transition); }
  .mlw__chev--in { transform: rotate(180deg); }

  /* THE WINDOW, left of the tab: as tall as its rows need, never lower than the zoom control in the map's
     bottom-right corner; the rows scroll past that. */
  .mlw__window {
    display: flex;
    flex-direction: column;
    gap: var(--lux-space-2);
    width: 300px;
    max-width: calc(100vw - var(--lux-map-tab) - 2 * var(--lux-space-3) - var(--lux-space-2));
    max-height: calc(100vh - var(--lux-header-offset) - 110px);
    margin-right: var(--lux-space-2);
    padding: var(--lux-space-3);
    border: 1px solid var(--lux-border);
    border-radius: var(--lux-radius-md);
    background: var(--lux-surface);
    box-shadow: var(--lux-shadow-3);
  }
  @media (min-width: 1024px) {
    /* No wider than the map to the left of the tab. */
    .mlw__window { max-width: calc(100vw - var(--lux-dock-left-clear) - var(--lux-dock-right-clear) - var(--lux-map-tab) - var(--lux-space-2)); }
  }
  @media (min-width: 1700px) {
    .mlw__window { max-width: calc(100vw - var(--lux-dock-left-clear) - var(--lux-rail-right-w-wide) - 2 * var(--lux-zone-gap) - var(--lux-map-tab) - var(--lux-space-2)); }
  }
  .mlw__title {
    font-family: var(--lux-font-heading);
    font-size: var(--lux-text-xs);
    font-weight: 700;
    letter-spacing: 0.08em;
    color: var(--lux-text-faint);
  }
  .mlw__body {
    display: flex;
    flex-direction: column;
    gap: var(--lux-space-3);
    min-height: 0;
    overflow-y: auto;
  }
</style>
