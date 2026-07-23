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
  const current = $derived(catalog.tabs?.find((t) => t.id === activeTab) ?? catalog.tabs?.[0])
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
          onclick={() => (activeTab = tab.id)}>{tab.label}</button>
      {/each}
    </div>
  {/if}

  <!-- The active tab's groups, each a panel that mirrors the source grouping -->
  {#if current}
    <div id="subj-panel" role="tabpanel" aria-labelledby={`subj-tab-${activeTab}`} tabindex="0" class="flex flex-col gap-4 focus-visible:outline-none">
      {#each current.groups as group (group.id)}
        <Panel title={group.label}>
          <div class="flex flex-col gap-5" class:opacity-60={busy}>
            {#each group.sliders as def (def.id)}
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
      {/each}
    </div>
  {/if}
</div>
