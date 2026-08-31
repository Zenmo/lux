<script>
  import Logo from './Logo.svelte'
  import HeaderLegend from './HeaderLegend.svelte'
  import SunToggle from './SunToggle.svelte'
  import LanguageSwitch from './LanguageSwitch.svelte'
  import ThemeToggle from './ThemeToggle.svelte'
  import SegmentedControl from '../common/SegmentedControl.svelte'
  import MapOverlayStrip from '../map/MapOverlayStrip.svelte'
  import SunClock from '../../map/SunClock.svelte'
  import { sunClock } from '../../map/sunClock.svelte.js'
  import { t } from '../../i18n/labels'

  let {
    logoHeight,
    showLux, showZenmo, headerWrap,
    live,
    datasets, dims, basemaps,
    dataset = $bindable(), viewDim = $bindable(), basemap = $bindable(),
    showNet = $bindable(), knelpunt = $bindable(),
    showCongestie = $bindable(), congMode = $bindable(),
    geo, portalOpen,
    mapOverlay, resultsReady, activeOverlayTypes,
    congestionDirection = $bindable(), loopLegend,
    onselectoverlay,
    filterOpen, onclickfilter, selectionIds,
    onhelp,
    /**
     * #155 — the whole bar sits out the energy-hub SELECTION. Every control up here (dataset, view,
     * basemap, layers, legend, filter, sun, language, theme) acts on the state the selection tool stands
     * on, so one click during hub selection left only "Annuleer configuratie". `inert` takes the bar out of
     * mouse, keyboard AND screen reader in one attribute; the dimming is `header[inert]` in the style block
     * below. Only while SELECTING — once the hub stands the bar is fully live again, filter button included.
     */
    inert = false,
  } = $props()

  // The 'Layers' popover is purely a header concern — nothing outside this component reads it.
  let layersOpen = $state(false)
</script>

<!-- Header is solid (not translucent), so there's nothing to blur behind it; py-0 lets logoHeight set the
     header height (see fitHeader in the parent). The bar never wraps while a logo is on it; `is-wrapping`
     (both logos gone, last resort) re-enables wrapping in the <style> block below. -->
<header class="sticky inset-x-0 top-0 z-30 flex items-center gap-3 border-b border-border bg-surface px-4 py-0 lg:fixed lg:gap-4 lg:px-6"
        class:is-wrapping={headerWrap} style="min-height:{logoHeight + 1}px" {inert}>
  <!-- LUX and Zenmo logos, same height. Zenmo sits at the end of the bar and is the first to drop on a
       narrow window — a dropped logo isn't in the DOM, so it leaves no gap or reader text. -->
  {#if showLux}
    <h1 class="flex" data-headbar="lux"><Logo height={logoHeight} /></h1>
  {/if}
  <!-- Shown only when the engine isn't live, since the screen is then a frozen snapshot. -->
  {#if !live}
    <span class="lux-status lux-status--warning" title={t('app.static.title')}>
      <svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="2.5" aria-hidden="true"><circle cx="12" cy="12" r="9"/><path d="M12 8v4M12 16h.01"/></svg>
      {t('app.static.badge')}
    </span>
  {/if}
  <!-- TWO SPACERS, one on each side of the button block: both grow from zero, so the leftover space is
       split in two equal halves and the buttons sit in the middle of whatever is left — centred outright
       once both logos are gone, and centred in the remaining space when only LUX is still there. They
       are marked `spacer` because the fit measurement must count their gap but never their width. -->
  <div data-headbar="spacer" aria-hidden="true"></div>
  <SegmentedControl options={datasets} bind:value={dataset} ariaLabel={t('app.aria.dataset')} />
  <SegmentedControl options={dims} bind:value={viewDim} ariaLabel={t('app.aria.view')} />
  <SegmentedControl options={basemaps} bind:value={basemap} ariaLabel={t('app.aria.basemap')} />
  <!-- Layers popover: on/off per map layer, plus the map-overlay picker. One layers button, in the header. -->
  <div class="relative">
    <!-- Icon-only, round, matching the ? button — Layers, Legend, Filters and ? are one family of
         circles. Open/active is never colour alone: `aria-expanded`, the tooltip, and the fill are
         three separate cues. -->
    <button
      type="button"
      onclick={() => (layersOpen = !layersOpen)}
      aria-expanded={layersOpen}
      aria-label={t('map.overlay.toggle')}
      title={t('app.layers.title')}
      class="grid h-8 w-8 place-items-center rounded-full border transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent/50 {layersOpen || knelpunt ? 'border-accent bg-accent/10 text-accent' : 'border-border text-muted hover:border-accent hover:text-accent'}">
      <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><path d="m12 2 9 5-9 5-9-5 9-5Z"/><path d="m3 12 9 5 9-5"/><path d="m3 17 9 5 9-5"/></svg>
    </button>
    {#if layersOpen}
      <button type="button" class="fixed inset-0 z-20 cursor-default" aria-label={t('common.close')} onclick={() => (layersOpen = false)}></button>
      <div class="absolute right-0 top-9 z-30 max-h-[calc(100vh-5rem)] w-72 overflow-y-auto rounded-lg border border-border bg-surface p-2 shadow-lg lux-scroll">
        <p class="px-2 pb-1 pt-1 font-heading text-xs font-semibold text-faint">{t('app.layers.electricityGrid')}</p>
        <label class="flex cursor-pointer items-center gap-2 rounded px-2 py-1.5 text-xs text-text hover:bg-border/40">
          <input type="checkbox" bind:checked={showNet} class="accent-accent" />
          {t('app.layers.netLines')}
        </label>
        <label class="flex cursor-pointer items-center gap-2 rounded px-2 py-1.5 text-xs {showNet ? 'text-text' : 'text-faint'} hover:bg-border/40">
          <input type="checkbox" bind:checked={knelpunt} disabled={!showNet} class="accent-accent" />
          {t('app.layers.trafoBottlenecks')}
        </label>
        <p class="px-2 pt-1 text-[11px] leading-snug text-faint">{t('app.layers.trafoNote')}</p>
        <!-- Public EV chargers, outages and feeder areas have no picker row in this menu, but the layers
             and their `show*` flags still exist above (just unreachable at false) — restoring one is a
             one-line markup change. -->
        <p class="px-2 pb-1 pt-2 font-heading text-xs font-semibold text-faint">{t('app.layers.extra')}</p>
        <label class="flex cursor-pointer items-center gap-2 rounded px-2 py-1.5 text-xs text-text hover:bg-border/40">
          <input type="checkbox" bind:checked={showCongestie} class="accent-accent" />
          {t('app.layers.congestion')}
        </label>
        {#if showCongestie}
          <div class="flex items-center gap-1 px-2 pb-1 pt-0.5">
            <button type="button" onclick={() => (congMode = 'afname')} class="rounded px-2 py-0.5 text-[11px] {congMode === 'afname' ? 'bg-accent/15 text-accent' : 'text-muted hover:text-text'}">{t('app.layers.congOfftake')}</button>
            <button type="button" onclick={() => (congMode = 'opwek')} class="rounded px-2 py-0.5 text-[11px] {congMode === 'opwek' ? 'bg-accent/15 text-accent' : 'text-muted hover:text-text'}">{t('app.layers.congFeedin')}</button>
          </div>
        {/if}
        <!-- The map-overlay picker: which value colours the buildings. Hidden while the company portal
             is open, since that screen has no map. -->
        {#if geo && !portalOpen}
          <p class="px-2 pb-1 pt-2 font-heading text-xs font-semibold text-faint">{t('app.layers.overlayHeading')}</p>
          <div class="px-2 pb-1">
            <MapOverlayStrip {dataset} overlay={mapOverlay} {resultsReady} {activeOverlayTypes}
                             {congestionDirection} {loopLegend}
                             onselect={onselectoverlay} ondirection={(d) => (congestionDirection = d)} />
          </div>
        {/if}
      </div>
    {/if}
  </div>
  <!-- Legend button: same content, swatches and counts as before, sourced from
       lib/map/mapChrome.svelte.js (published by MapView). Hidden without a map or during the company
       portal. -->
  {#if geo && !portalOpen}
    <HeaderLegend />
  {/if}
  <!-- Filter button: opens the filter panel and switches to FILTER mode. Icon-only, round, matching
       Layers/Legend beside it; the selection count shows as a badge on the corner. -->
  <button
    type="button"
    onclick={onclickfilter}
    aria-pressed={filterOpen}
    aria-label={filterOpen && selectionIds.length ? `${t('filter.panel.open')} (${selectionIds.length})` : t('filter.panel.open')}
    data-testid="filter-button"
    title={t('filter.panel.title')}
    class="relative grid h-8 w-8 place-items-center rounded-full border transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent/50 {filterOpen ? 'border-accent bg-accent/10 text-accent' : 'border-border text-muted hover:border-accent hover:text-accent'}">
    <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M3 5h18l-7 8v6l-4 2v-8L3 5Z"/></svg>
    {#if filterOpen && selectionIds.length}
      <span class="pointer-events-none absolute -right-1 -top-1 grid h-4 min-w-[16px] place-items-center rounded-full bg-accent px-1 text-[10px] font-bold leading-none text-on-accent" aria-hidden="true">{selectionIds.length}</span>
    {/if}
  </button>
  <!-- Sun controls: the toggle switches the map's sun lighting on/off (default off — nothing should
       flicker on load); the clock (play/pause + time/date) only shows while the toggle is on. -->
  {#if geo && !portalOpen}
    <SunToggle />
    {#if sunClock.enabled}<SunClock variant="bar" />{/if}
  {/if}
  <button
    type="button"
    onclick={onhelp}
    aria-label={t('app.help.aria')}
    title={t('app.help.aria')}
    class="grid h-8 w-8 place-items-center rounded-full border border-border text-muted transition hover:border-accent hover:text-accent focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent/50">
    <span class="font-heading text-base font-semibold">?</span>
  </button>
  <!-- Language switch: shows the current language plus a KEY-mode toggle; state reads as text, not colour. -->
  <!-- Language, #, and sun/moon are the same size box, so the gap between them matches LanguageSwitch's
       own internal spacing. -->
  <div class="flex items-center gap-1">
    <LanguageSwitch />
    <ThemeToggle />
  </div>
  <div data-headbar="spacer" aria-hidden="true"></div>
  <!-- Zenmo is the last child of the bar and the first to drop on a narrow window. -->
  {#if showZenmo}
    <div class="flex" data-headbar="zenmo"><Logo brand="zenmo" height={logoHeight} /></div>
  {/if}
</header>

<style>
  /* #155 — the visible half of `inert`: you can see the bar is sitting this one out, instead of clicking
     at it. `pointer-events` is stated alongside because that is the property that stops the clicking. */
  header[inert] { opacity: 0.45; pointer-events: none; filter: saturate(0.6); }
  header { flex-wrap: nowrap; }
  header > :global(*) { flex: 0 0 auto; }
  header > :global([data-headbar='spacer']) { flex: 1 1 0%; }
  header.is-wrapping { flex-wrap: wrap; justify-content: center; }
  header.is-wrapping > :global([data-headbar='spacer']) { flex: 0 0 0%; }
</style>