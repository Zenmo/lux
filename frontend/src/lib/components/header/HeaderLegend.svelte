<script>
  // Legend button in the header, opening the same kind of popover as the Layers button beside it
  //
  // Content comes from the shared map-chrome state (lib/map/mapChrome.svelte.js), published there by
  // MapView; LegendBody.svelte renders the rows.
  //
  import LegendBody from '../../map/LegendBody.svelte'
  import { mapChrome } from '../../map/mapChrome.svelte.js'
  import { t } from '../../i18n/labels'

  let open = $state(false)

  const groups = $derived(mapChrome.legendGroups ?? [])
</script>

<div class="relative">
  <button
    type="button"
    onclick={() => (open = !open)}
    aria-expanded={open}
    data-testid="map-legend-toggle"
    aria-label={t('mapLegend.title')}
    title={t(open ? 'mapLegend.hide' : 'mapLegend.show')}
    class="grid h-8 w-8 place-items-center cursor-pointer transition hover:bg-border/40 rounded-sm focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent/50 {open ? 'border-accent bg-accent/10 text-accent' : 'border-border text-muted hover:border-accent hover:text-accent'}">
    <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M8 6h13M8 12h13M8 18h13"/><path d="M3 6h.01M3 12h.01M3 18h.01"/></svg>
  </button>
  {#if open}
    <button type="button" class="fixed inset-0 z-20 cursor-default" aria-label={t('common.close')} onclick={() => (open = false)}></button>
    <div class="absolute right-0 top-9 z-30 flex max-h-[calc(100vh-6rem)] w-72 flex-col gap-2 overflow-y-auto rounded-lg border border-border bg-surface p-3 shadow-lg lux-scroll"
         data-testid="map-legend-body">
      <LegendBody {groups} />
    </div>
  {/if}
</div>