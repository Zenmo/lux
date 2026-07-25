<script>
  // Renders the slider catalog with the REAL AnyLogic layout: a scenario selector, a tab strip (Elektriciteit /
  // Mobiliteit / …), and within the active tab one Panel per source group (Collectief / Bedrijven / Woningen).
  // The tab→group→slider structure comes straight from GET /catalog (recovered from the tab-agents' presentation
  // XML), so the grouping + tab coherence matches the source instead of a flat ad-hoc list. Fully data-driven.
  import Panel from './Panel.svelte'
  import Slider from './Slider.svelte'
  import Checkbox from './Checkbox.svelte'
  import Dropdown from './Dropdown.svelte'
  import { rovingTabs } from '../tablist.js'
  import { t } from '../i18n/labels'

  let {
    catalog,
    sliderValues = $bindable(),
    oninput,
    onscenario,
    busy = false,
  } = $props()

  let activeTab = $state(catalog.tabs?.[0]?.id)
  // Keep the active tab valid across dataset/scenario reloads (tabs can differ per project).
  $effect(() => {
    if (!catalog.tabs?.some((t) => t.id === activeTab)) activeTab = catalog.tabs?.[0]?.id
  })
  const current = $derived(catalog.tabs?.find((tab) => tab.id === activeTab) ?? catalog.tabs?.[0])

  // --- Remake page system (tabArea, REMAKE_DELTA - interface.md §3) -------------------------------------------
  // Every tab in the remake splits its sliders over PAGES (`c_loadedPageGroups` + `v_currentPageIndex`) and
  // navigates with `gr_pageIndicator`: "Pagina i/n" between a left and a right arrow, wrapping at both ends
  // (f_nextPage/f_previousPage use modulo), and hidden entirely when a tab has one page or none.
  // Page membership comes from the catalog's own groups in add-order — data-driven, no hardcoded page lists.
  // (The remake's exact split — households1/2, companies1/2 — is a tab-agent contract the catalog does not
  //  carry yet; when G3 exposes it, only this `pages` line changes.)
  let pageIndex = $state(0)
  const pages = $derived(current?.groups ?? [])
  const page = $derived(pages[Math.min(pageIndex, pages.length - 1)])
  const pageNumber = $derived(pages.length ? Math.min(pageIndex, pages.length - 1) + 1 : 0)
  function nextPage() { if (pages.length) pageIndex = (Math.min(pageIndex, pages.length - 1) + 1) % pages.length }
  function previousPage() { if (pages.length) pageIndex = (Math.min(pageIndex, pages.length - 1) - 1 + pages.length) % pages.length }
</script>

<div class="flex flex-col gap-4">
  <Panel title="Scenario">
    <div class="flex flex-wrap gap-2" role="group" aria-label="Kies scenario">
      {#each catalog.scenarios as name (name)}
        <button
          class="lux-btn lux-btn--sm {catalog.scenario === name ? 'lux-btn--primary' : 'lux-btn--secondary'}"
          aria-pressed={catalog.scenario === name}
          onclick={() => onscenario?.(name)}>{name}</button>
      {/each}
    </div>
    <p class="mt-3 text-xs text-faint">
      Een handmatige schuif zet het scenario op <span class="font-semibold">Custom</span> en herrekent het jaar.
    </p>
  </Panel>

  <!-- Tab strip — the real tab-boom (Elektriciteit / Mobiliteit / …) -->
  {#if catalog.tabs?.length > 1}
    <div class="flex flex-wrap gap-1 border-b border-border pb-2" role="tablist" aria-label="Onderwerp" use:rovingTabs>
      {#each catalog.tabs as tab (tab.id)}
        <button
          role="tab"
          id={`subj-tab-${tab.id}`}
          aria-selected={activeTab === tab.id}
          aria-controls="subj-panel"
          class="lux-btn lux-btn--sm {activeTab === tab.id ? 'lux-btn--primary' : 'lux-btn--ghost'}"
          onclick={() => { activeTab = tab.id; pageIndex = 0 }}>{tab.label}</button>
      {/each}
    </div>
  {/if}

  <!-- The active tab's current PAGE (one group per page, remake pattern) -->
  {#if current && page}
    <div id="subj-panel" role="tabpanel" aria-labelledby={`subj-tab-${activeTab}`} tabindex="0" class="flex flex-col gap-4 focus-visible:outline-none">
      <Panel title={page.label}>
        <div class="flex flex-col gap-5" class:opacity-60={busy}>
          {#each page.sliders as def (def.id)}
            {#if def.kind === 'CHECKBOX'}
              <Checkbox {def} bind:value={sliderValues[def.id]} {oninput} disabled={busy} />
            {:else if def.kind === 'ENUM'}
              <Dropdown {def} bind:value={sliderValues[def.id]} {oninput} disabled={busy} />
            {:else}
              <Slider {def} bind:value={sliderValues[def.id]} {oninput} disabled={busy} />
            {/if}
          {/each}
        </div>
      </Panel>

      <!-- gr_pageIndicator: arrow · "Pagina i/n" · arrow — hidden when the tab has one page (or none) -->
      {#if pages.length > 1}
        <div class="flex items-center justify-center gap-3">
          <button type="button" onclick={previousPage} aria-label={t('controls.page.previous')} title={t('controls.page.previous')}
                  class="grid h-8 w-8 place-items-center rounded-full border border-border text-muted transition hover:border-accent hover:text-accent focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent/50">
            <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="m15 18-6-6 6-6"/></svg>
          </button>
          <span class="font-heading text-xs font-semibold text-muted tabular-nums">{t('controls.page.prefix')}{pageNumber}/{pages.length}</span>
          <button type="button" onclick={nextPage} aria-label={t('controls.page.next')} title={t('controls.page.next')}
                  class="grid h-8 w-8 place-items-center rounded-full border border-border text-muted transition hover:border-accent hover:text-accent focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent/50">
            <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="m9 18 6-6-6-6"/></svg>
          </button>
        </div>
      {/if}
    </div>
  {/if}
</div>
