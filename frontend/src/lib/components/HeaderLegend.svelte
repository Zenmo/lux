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
  //
  // ROND EN ZONDER WOORD (Auke, 27 juli). Het woord LEGENDA is uit de balk verdwenen en zit nu in de
  // tooltip én in `aria-label`; de knop is dezelfde 32 px-cirkel als de ?-knop, zodat Lagen, Legenda,
  // Filters en ? één familie vormen. Het RIJTAL blijft: het hangt als klein plaatje over de rand van de
  // cirkel en staat óók in het aria-label, dus het cijfer is niet ingeruild voor een kleurtint.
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
    aria-label={`${t('mapLegend.title')} (${rowCount})`}
    title={t(open ? 'mapLegend.hide' : 'mapLegend.show')}
    class="relative grid h-8 w-8 place-items-center rounded-full border transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent/50 {open ? 'border-accent bg-accent/10 text-accent' : 'border-border text-muted hover:border-accent hover:text-accent'}">
    <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M8 6h13M8 12h13M8 18h13"/><path d="M3 6h.01M3 12h.01M3 18h.01"/></svg>
    <span class="pointer-events-none absolute -right-1 -top-1 grid h-4 min-w-[16px] place-items-center rounded-full border border-border bg-surface-2 px-1 text-[10px] font-bold leading-none tabular-nums text-muted" aria-hidden="true">{rowCount}</span>
  </button>
  {#if open}
    <button type="button" class="fixed inset-0 z-20 cursor-default" aria-label={t('common.close')} onclick={() => (open = false)}></button>
    <div class="absolute right-0 top-9 z-30 flex max-h-[calc(100vh-6rem)] w-72 flex-col gap-2 overflow-y-auto rounded-lg border border-border bg-surface p-3 shadow-lg lux-scroll"
         data-testid="map-legend-body">
      <LegendBody {groups} />
    </div>
  {/if}
</div>
