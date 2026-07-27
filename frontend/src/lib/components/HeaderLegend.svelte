<script>
  // ── DE LEGENDA-KNOP IN DE KOPBALK (Auke, 27 juli) ────────────────────────────────────────────────
  // De LEGENDA hing als losse bediening boven-links over de kaart. Hij staat nu naast Lagen in de
  // kopbalk en klapt als hetzelfde soort uitklap onder de balk open — precies de vorm van de
  // Lagen-popover ernaast, tot en met de klik-buiten-om-te-sluiten laag.
  //
  // De INHOUD is niet aangepast: dezelfde groepen, dezelfde vier swatch-vormen, dezelfde aantallen.
  // Ze komen uit de gedeelde kaart-chrome-state (lib/map/mapChrome.svelte.js), waar MapView ze in
  // publiceert; LegendBody.svelte tekent de rijen, ongewijzigd uit het oude zwevende paneel gelicht.
  //
  // Kleurenblind: de open/dicht-stand leest als VORM (chevron omhoog/omlaag) plus `aria-expanded`,
  // en het aantal rijen staat in cijfers op de knop, zodat de ingeklapte knop al iets zegt.
  import LegendBody from '../map/LegendBody.svelte'
  import { mapChrome } from '../map/mapChrome.svelte.js'
  import { t } from '../i18n/labels'

  let open = $state(false)

  const groups = $derived(mapChrome.legendGroups ?? [])
  const shown = $derived(groups.filter((g) => g && g.rows && g.rows.length))
  const rowCount = $derived(shown.reduce((n, g) => n + g.rows.length, 0))
</script>

<div class="relative">
  <button
    type="button"
    onclick={() => (open = !open)}
    aria-expanded={open}
    data-testid="map-legend-toggle"
    title={t(open ? 'mapLegend.hide' : 'mapLegend.show')}
    class="flex h-8 items-center gap-1.5 rounded-full border px-3 text-xs font-medium transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent/50 {open ? 'border-accent bg-accent/10 text-accent' : 'border-border text-muted hover:border-accent hover:text-accent'}">
    <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M8 6h13M8 12h13M8 18h13"/><path d="M3 6h.01M3 12h.01M3 18h.01"/></svg>
    {t('mapLegend.title')}
    <span class="rounded-full border border-border bg-surface-2 px-1.5 text-[10px] font-bold tabular-nums text-muted">{rowCount}</span>
  </button>
  {#if open}
    <button type="button" class="fixed inset-0 z-20 cursor-default" aria-label={t('common.close')} onclick={() => (open = false)}></button>
    <div class="absolute right-0 top-9 z-30 flex max-h-[calc(100vh-6rem)] w-72 flex-col gap-2 overflow-y-auto rounded-lg border border-border bg-surface p-3 shadow-lg lux-scroll"
         data-testid="map-legend-body">
      <LegendBody {groups} />
    </div>
  {/if}
</div>
