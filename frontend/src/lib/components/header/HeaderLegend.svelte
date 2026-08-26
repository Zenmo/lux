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
  // Kleurenblind: de open/dicht-stand leest als VORM (het icoon plus de tooltip in woorden) en als
  // `aria-expanded` — nooit als kleur alleen.
  //
  // ROND EN ZONDER WOORD (Auke, 27 juli). Het woord LEGENDA is uit de balk verdwenen en zit nu in de
  // tooltip én in `aria-label`; de knop is dezelfde 32 px-cirkel als de ?-knop, zodat Lagen, Legenda,
  // Filters en ? één familie vormen.
  //
  // NO COUNT ON THE BUTTON (Auke, 27 Jul): "verwijder het cijfer 11 bij de legenda button". The little
  // chip that hung over the corner of the circle with the number of legend rows (11 on the business
  // park) is gone, and the number is out of `aria-label` too — a screen reader should not read out a
  // number nobody asked for either, so the accessible name is now just the legend's own name. The row
  // count is therefore no longer computed anywhere in this file.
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
    class="grid h-8 w-8 place-items-center rounded-full border transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent/50 {open ? 'border-accent bg-accent/10 text-accent' : 'border-border text-muted hover:border-accent hover:text-accent'}">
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
