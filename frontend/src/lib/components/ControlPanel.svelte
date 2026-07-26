<script>
  // ── Z1 — the LEFT COLUMN of the main screen, in the ORIGINAL AnyLogic order ────────────────────────────
  // Plan: "Svelte UI in the AnyLogic order" (vault), zone Z1. Measured against Auke's own capture of the
  // original app: screenshots-anylogic\chrome_qj2sOwbncI.png (opening screen), chrome_BSqTJprJKl.png
  // (Elektriciteit page 2 = COLLECTIEF), chrome_5XzbSMjL9p.png (Warmte), chrome_O3VnQiOMv0.png +
  // chrome_99yncCPgz7.png (Transport pages 1 and 2), chrome_nJ9BPgvLTa.png (the ⓘ popover).
  //
  // The original stacks three blocks, top to bottom, and that is now exactly what this component renders:
  //   1. SCENARIO   — a vertical RADIO list (Huidige situatie / Toekomstplannen / Buurtbatterij / Waterstof /
  //                   Custom for the businesspark), every row with an ⓘ button on the far right.
  //   2. TYPES      — four square buttons in one row (Elektriciteit / Warmte / Transport / E-hub), each with
  //                   its own icon AND its own colour, with the "Pagina i/n" pager directly underneath.
  //   3. the CONTEXT CARD — a tinted card (pale yellow / pink / lavender) whose blocky header is the group
  //                   name (BEDRIJVEN, COLLECTIEF) and whose body is that page's sliders.
  //
  // WHAT DID NOT CHANGE: the data. Everything still comes from GET /catalog (tab → group → slider, recovered
  // from the tab-agents' presentation XML), every binding is the same, the page system is the same
  // (`c_loadedPageGroups` + `v_currentPageIndex` + `gr_pageIndicator`, wrapping at both ends via modulo),
  // and the same three primitives render the controls. This unit REORDERED and RESTYLED; it rewrote no logic.
  //
  // GROUND RULES HONOURED (plan §3):
  //  - colours are the ORIGINAL's, from lux-tokens.css (--lux-type-*), measured off the PNG pixels;
  //  - rough position + rough click chain only — not a pixel clone;
  //  - COLOUR IS NEVER THE ONLY CARRIER (Auke is colourblind): the selected scenario has a filled dot AND a
  //    bold label; the active type button has a fill AND a 2px border AND a bolder label AND its own icon
  //    shape AND its own word. Everything reads in greyscale.
  import Slider from './Slider.svelte'
  import Checkbox from './Checkbox.svelte'
  import Dropdown from './Dropdown.svelte'
  import InfoPopover from './InfoPopover.svelte'
  import { rovingTabs } from '../tablist.js'
  import { t } from '../i18n/labels'

  let {
    catalog,
    sliderValues = $bindable(),
    oninput,
    onscenario,
    busy = false,
    // The original's fourth TYPE button. In lux2 the energy hub lives in a FLOATING panel (EHubPanel), which
    // App.svelte opens — so this component only asks for it. Optional on purpose: without the prop the button
    // still stands in its right place in the row but says so instead of pretending. See the integration note.
    onehub = undefined,
    ehubOpen = false,
  } = $props()

  // svelte-ignore state_referenced_locally -- initial value only, on purpose; the $effect below re-validates
  // activeTab on every catalog change, so the live reference the warning asks for exists one line down.
  let activeTab = $state(catalog.tabs?.[0]?.id)
  // Keep the active tab valid across dataset/scenario reloads (tabs can differ per project).
  $effect(() => {
    if (!catalog.tabs?.some((t) => t.id === activeTab)) activeTab = catalog.tabs?.[0]?.id
  })
  const current = $derived(catalog.tabs?.find((tab) => tab.id === activeTab) ?? catalog.tabs?.[0])

  // --- The four TYPE buttons -------------------------------------------------------------------------------
  // The catalog serves three tabs (electricity / warmte / mobility). The original's row has FOUR buttons and
  // calls the third one "Transport", not "Mobiliteit" — so the word is overridden here, in the view, and the
  // catalog label stays the fallback. Hardcoded Dutch, listed in the integration note for the i18n batch.
  const TYPE_LABEL = { electricity: 'Elektriciteit', warmte: 'Warmte', mobility: 'Transport' }
  const typeLabel = (tab) => TYPE_LABEL[tab.id] ?? tab.label

  // --- Remake page system (tabArea, REMAKE_DELTA - interface.md §3) -------------------------------------------
  // Every tab in the remake splits its sliders over PAGES (`c_loadedPageGroups` + `v_currentPageIndex`) and
  // navigates with `gr_pageIndicator`: "Pagina i/n" between a left and a right arrow, wrapping at both ends
  // (f_nextPage/f_previousPage use modulo), and hidden entirely when a tab has one page or none.
  // Page membership comes from the catalog's own groups in add-order — data-driven, no hardcoded page lists.
  //
  // OPTION B (Auke, 26 Jul): a page the ORIGINAL has and we do not build yet gets an EMPTY page in the right
  // place in the click chain, labelled "Nog niet gebouwd — hier komt …". One such page exists in Z1:
  // Transport page 2/2 ("Verhouding - VrachtWagens" + "Verhouding - Busjes", screenshot chrome_99yncCPgz7).
  // The catalog drops group `mob_companies2` because the five truck/van sliders behind it are deliberately not
  // exposed (SliderCatalog.GROUP_ORDER comment: the source's replacement while-loops can hang), so the page
  // simply is not served. The guard below means the placeholder disappears by itself the day it is.
  const PLACEHOLDER_PAGES = {
    mobility: [{
      id: 'mob_companies2',
      label: 'Verhouding — vrachtwagens en busjes',
      placeholder: 'Nog niet gebouwd — hier komt "Verhouding - VrachtWagens" en "Verhouding - Busjes"',
    }],
  }
  // A section INSIDE a page that the original has and we do not: the three "Lokaal niveau" add-buttons on the
  // COLLECTIEF page (screenshot chrome_BSqTJprJKl). Placing custom assets on the map is not ported (it needs
  // f_createGridConnectionDuringRuntime + GIS polygons), which SliderCatalog states as well.
  const PLACEHOLDER_SECTIONS = {
    el_collective: {
      title: 'Nog niet gebouwd — hier komt "Lokaal niveau - Individuele assets toevoegen"',
      detail: 'In het origineel staan hier de knoppen Zonnepark, Windpark en Buurtbatterij.',
    },
  }

  let pageIndex = $state(0)
  const pages = $derived.by(() => {
    const real = current?.groups ?? []
    if (real.length === 0) return real
    const extra = (PLACEHOLDER_PAGES[current?.id] ?? []).filter((p) => !real.some((g) => g.id === p.id))
    return extra.length ? [...real, ...extra] : real
  })
  const page = $derived(pages[Math.min(pageIndex, pages.length - 1)])
  const pageNumber = $derived(pages.length ? Math.min(pageIndex, pages.length - 1) + 1 : 0)
  function nextPage() { if (pages.length) pageIndex = (Math.min(pageIndex, pages.length - 1) + 1) % pages.length }
  function previousPage() { if (pages.length) pageIndex = (Math.min(pageIndex, pages.length - 1) - 1 + pages.length) % pages.length }

  // --- The ⓘ buttons ---------------------------------------------------------------------------------------
  // The original puts an ⓘ next to every scenario row and every slider; its text is served WITH the catalog
  // (GET /catalog → `infoTexts`, and each slider carries the KEY in `infoKey`). Nothing is invented here: a
  // slider or scenario with no served text says so, in the same option-B wording.
  const infoTexts = $derived(catalog.infoTexts ?? {})
  /** InfoPopover's ChartInfo shape wants all three levels; only `what` has served content here. */
  const infoOf = (what) => ({ what, read: '', source: '' })
  /** Scenario help: the remake's dynamic `scenario1..6` slots. Absent today ⇒ the honest placeholder. */
  function scenarioInfo(name, i) {
    return infoOf(infoTexts[`scenario${i + 1}`] ?? `Nog niet gebouwd — hier komt de uitleg bij het scenario "${name}".`)
  }
  function sliderInfo(def) {
    return infoOf((def.infoKey ? infoTexts[def.infoKey] : null) ?? `Nog niet gebouwd — hier komt de uitleg bij "${def.label}".`)
  }
</script>

<!-- One icon set, used twice: in the TYPE button and again in the context card's header, so the card is
     recognisable as "the card of this type" without reading the colour. -->
{#snippet typeIcon(id)}
  {#if id === 'warmte'}
    <svg viewBox="0 0 24 24" width="19" height="19" fill="currentColor" aria-hidden="true">
      <path d="M12.6 2c.3 2.6-.6 4.2-2.2 5.7C8.6 9.4 7 11 7 13.5A5 5 0 0 0 17 14c0-3.4-2-5.3-3-7.4-.5 1.3-1.2 2-2 2.5.9-2.3.9-4.7.6-7.1Z"/>
    </svg>
  {:else if id === 'mobility'}
    <svg viewBox="0 0 24 24" width="19" height="19" fill="currentColor" aria-hidden="true">
      <path d="M5.6 10.2 6.9 6.9A2.2 2.2 0 0 1 9 5.5h6a2.2 2.2 0 0 1 2.1 1.4l1.3 3.3c.9.3 1.6 1.2 1.6 2.2v3.1c0 .6-.5 1-1 1h-1v1.1c0 .5-.4.9-.9.9h-1c-.5 0-.9-.4-.9-.9V16.5h-8v1.1c0 .5-.4.9-.9.9h-1c-.5 0-.9-.4-.9-.9V16.5H4c-.6 0-1-.5-1-1v-3.1c0-1 .7-1.9 1.6-2.2Zm2.1.3h8.6l-1-2.5a.8.8 0 0 0-.7-.5H9.4a.8.8 0 0 0-.7.5l-1 2.5Zm-1.4 2.2a1.1 1.1 0 1 0 0 2.2 1.1 1.1 0 0 0 0-2.2Zm11.4 0a1.1 1.1 0 1 0 0 2.2 1.1 1.1 0 0 0 0-2.2Z"/>
    </svg>
  {:else if id === 'ehub'}
    <svg viewBox="0 0 24 24" width="19" height="19" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" aria-hidden="true">
      <circle cx="6.5" cy="12" r="2.4"/><circle cx="17.5" cy="6.6" r="2.4"/><circle cx="17.5" cy="17.4" r="2.4"/>
      <path d="m8.7 10.9 6.6-3.2M8.7 13.1l6.6 3.2"/>
    </svg>
  {:else}
    <svg viewBox="0 0 24 24" width="19" height="19" fill="currentColor" aria-hidden="true">
      <path d="M13.4 2 4.8 13.1h5.4L9.3 22l8.9-11.4h-5.5L13.4 2Z"/>
    </svg>
  {/if}
{/snippet}

<div class="z1">
  <!-- ── 1. SCENARIO — the original's first block: a vertical radio list, an ⓘ per row ────────────────── -->
  <section class="lux-panel z1-block" data-testid="z1-scenario">
    <h2 class="z1-heading">Scenario</h2>
    <div class="z1-radios" role="radiogroup" aria-label="Kies scenario">
      {#each catalog.scenarios as name, i (name)}
        {@const on = catalog.scenario === name}
        <div class="z1-radio-row" class:is-on={on}>
          <button
            type="button"
            role="radio"
            aria-checked={on}
            class="z1-radio"
            data-scenario={name}
            onclick={() => onscenario?.(name)}>
            <span class="z1-dot" aria-hidden="true"></span>
            <span class="z1-radio-label">{name}</span>
          </button>
          <InfoPopover title={name} info={scenarioInfo(name, i)} />
        </div>
      {/each}
    </div>
    <p class="z1-note">
      Een handmatige schuif zet het scenario op <span class="z1-strong">Custom</span> en herrekent het jaar.
    </p>
  </section>

  <!-- ── 2. TYPES — the four square buttons, then the "Pagina i/n" pager, exactly as in the original ──── -->
  <section class="lux-panel z1-block" data-testid="z1-types">
    <h2 class="z1-heading">Types</h2>
    <div class="z1-types" role="tablist" aria-label="Type" use:rovingTabs>
      {#each catalog.tabs ?? [] as tab (tab.id)}
        <button
          type="button"
          role="tab"
          id={`subj-tab-${tab.id}`}
          aria-selected={activeTab === tab.id}
          aria-controls="subj-panel"
          class="z1-type"
          data-type={tab.id}
          onclick={() => { activeTab = tab.id; pageIndex = 0 }}>
          <span class="z1-type-icon">{@render typeIcon(tab.id)}</span>
          <span class="z1-type-label">{typeLabel(tab)}</span>
        </button>
      {/each}
      <!-- The original's fourth type. Here it opens the FLOATING energy-hub panel (plan ground rule 3: the
           floating panels stay floating), so this button only reports and forwards the state. -->
      <button
        type="button"
        role="tab"
        aria-selected={!!onehub && ehubOpen}
        aria-disabled={!onehub}
        class="z1-type"
        data-type="ehub"
        data-testid="z1-type-ehub"
        title={onehub ? 'Energiehub openen' : 'De energiehub opent nu via de knop bij de kaart'}
        onclick={() => onehub?.()}>
        <span class="z1-type-icon">{@render typeIcon('ehub')}</span>
        <span class="z1-type-label">E-hub</span>
      </button>
    </div>

    <!-- gr_pageIndicator: arrow · "Pagina i/n" · arrow — hidden when the tab has one page (or none).
         In the original it sits between the TYPE buttons and the card; that is where it sits now. -->
    {#if pages.length > 1}
      <div class="z1-pager">
        <button type="button" onclick={previousPage} aria-label={t('controls.page.previous')} title={t('controls.page.previous')} class="z1-pager-btn">
          <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="m15 18-6-6 6-6"/></svg>
        </button>
        <span class="z1-pager-label">{t('controls.page.prefix')}{pageNumber}/{pages.length}</span>
        <button type="button" onclick={nextPage} aria-label={t('controls.page.next')} title={t('controls.page.next')} class="z1-pager-btn">
          <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="m9 18 6-6-6-6"/></svg>
        </button>
      </div>
    {/if}
  </section>

  <!-- ── 3. The CONTEXT CARD — tinted by the active type, blocky group name, then the sliders ─────────── -->
  {#if current && page}
    <!-- A <div>, not a <section>: `role="tabpanel"` on a sectioning element trips Svelte's
         a11y_no_noninteractive_element_to_interactive_role check (same reason the previous version used one). -->
    <div
      id="subj-panel"
      role="tabpanel"
      aria-labelledby={`subj-tab-${activeTab}`}
      tabindex="0"
      class="z1-card"
      data-type={activeTab}
      data-page={page.id}>
      <h3 class="z1-card-title">
        <span class="z1-card-icon">{@render typeIcon(activeTab)}</span>
        <span>{page.label}</span>
      </h3>

      <div class="z1-card-body" class:is-busy={busy}>
        {#if page.placeholder}
          <p class="z1-gap" data-testid="z1-placeholder">{page.placeholder}</p>
        {:else}
          {#each page.sliders ?? [] as def (def.id)}
            <div class="z1-ctl">
              <div class="z1-ctl-main">
                {#if def.kind === 'CHECKBOX'}
                  <Checkbox {def} bind:value={sliderValues[def.id]} {oninput} disabled={busy} />
                {:else if def.kind === 'ENUM'}
                  <Dropdown {def} bind:value={sliderValues[def.id]} {oninput} disabled={busy} />
                {:else}
                  <Slider {def} bind:value={sliderValues[def.id]} {oninput} disabled={busy} />
                {/if}
              </div>
              <div class="z1-ctl-info"><InfoPopover title={def.label} info={sliderInfo(def)} /></div>
            </div>
          {/each}

          {#if PLACEHOLDER_SECTIONS[page.id]}
            <div class="z1-gap" data-testid="z1-placeholder">
              <p>{PLACEHOLDER_SECTIONS[page.id].title}</p>
              <p class="z1-gap-detail">{PLACEHOLDER_SECTIONS[page.id].detail}</p>
            </div>
          {/if}
        {/if}
      </div>
    </div>
  {/if}
</div>

<style>
  /* Z1's own look. Every value is a token; the four type colours are the ORIGINAL's, measured off the
     screenshots (lux-tokens.css "THE ORIGINAL APP'S OWN PALETTE"). Those measured hexes are light-theme
     values and do not flip with the theme, so the one place where that matters — the big tinted card —
     mixes them into --lux-surface in dark mode (bottom of this file). */
  .z1 { display: flex; flex-direction: column; gap: var(--lux-space-3); }

  .z1-block { padding: var(--lux-space-4); }

  /* The original writes SCENARIO and TYPES in its blocky display face, in caps, in the LUX teal. */
  .z1-heading {
    margin: 0 0 var(--lux-space-3);
    font: 400 var(--lux-text-lg)/1.1 var(--lux-font-display);
    letter-spacing: 0.05em;
    text-transform: uppercase;
    color: var(--lux-accent);
  }

  /* ---- 1. SCENARIO radios ---- */
  .z1-radios { display: flex; flex-direction: column; gap: 2px; }
  .z1-radio-row {
    display: flex; align-items: center; justify-content: space-between; gap: var(--lux-space-2);
    padding: 2px var(--lux-space-1) 2px 0;
    border-radius: var(--lux-radius-sm);
  }
  .z1-radio-row:hover { background: var(--lux-surface-2); }

  .z1-radio {
    flex: 1; min-width: 0;
    display: flex; align-items: center; gap: var(--lux-space-2);
    min-height: 28px; padding: 0 var(--lux-space-1);
    border: 0; background: transparent; cursor: pointer; text-align: left;
    font: 600 var(--lux-text-sm)/1.25 var(--lux-font-body);
    color: var(--lux-text);
  }
  /* Three cues for "this one is picked", none of them hue: a FILLED dot, a heavier label, and the ring
     going solid. Reads in greyscale (DESIGN.md §0.3 — Auke is colourblind). */
  .z1-dot {
    flex: none; width: 15px; height: 15px; border-radius: var(--lux-radius-full);
    border: 2px solid var(--lux-border-strong); background: var(--lux-surface);
    display: grid; place-items: center;
    transition: border-color var(--lux-transition);
  }
  .z1-dot::after {
    content: ''; width: 7px; height: 7px; border-radius: var(--lux-radius-full);
    background: transparent; transition: background var(--lux-transition);
  }
  .z1-radio-row.is-on .z1-dot { border-color: var(--lux-accent-fill); }
  .z1-radio-row.is-on .z1-dot::after { background: var(--lux-accent-fill); }
  .z1-radio-row.is-on .z1-radio { font-weight: 800; color: var(--lux-text); }
  .z1-radio-label { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }

  .z1-note {
    margin-top: var(--lux-space-3);
    font-size: var(--lux-text-xs); line-height: 1.4; color: var(--lux-text-faint);
  }
  .z1-strong { font-weight: 700; color: var(--lux-text-muted); }

  /* ---- 2. TYPES — four buttons in one row, icon over word ---- */
  .z1-types { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: var(--lux-space-2); }
  .z1-type {
    display: flex; flex-direction: column; align-items: center; justify-content: flex-start;
    gap: var(--lux-space-1_5);
    min-height: 66px; padding: var(--lux-space-2) 2px;
    border: 1px solid var(--lux-border); border-radius: var(--lux-radius-md);
    background: var(--lux-surface); color: var(--lux-text);
    font: 600 var(--lux-text-xs)/1.15 var(--lux-font-body);
    cursor: pointer;
    transition: border-color var(--lux-transition), background var(--lux-transition);
  }
  .z1-type:hover { border-color: var(--lux-accent-border); }
  .z1-type[aria-disabled='true'] { opacity: 0.55; }
  .z1-type-icon { display: grid; place-items: center; height: 20px; }
  .z1-type-label { text-align: center; overflow-wrap: anywhere; }

  /* Inactive: the icon already carries the type's own colour, so the row reads as four different things
     before anything is selected — the original does the same. */
  .z1-type[data-type='electricity'] .z1-type-icon { color: var(--lux-type-electricity); }
  .z1-type[data-type='warmte'] .z1-type-icon { color: var(--lux-type-heat); }
  .z1-type[data-type='mobility'] .z1-type-icon { color: var(--lux-type-transport); }
  .z1-type[data-type='ehub'] .z1-type-icon { color: var(--lux-accent); }

  /* Active: fill + 2px border + weight 800 + the word, four cues on top of the hue. */
  .z1-type[aria-selected='true'] {
    border-width: 2px; padding: calc(var(--lux-space-2) - 1px) 1px;
    font-weight: 800; color: var(--lux-type-ink);
  }
  .z1-type[aria-selected='true'] .z1-type-icon { color: var(--lux-type-ink); }
  .z1-type[data-type='electricity'][aria-selected='true'] { background: var(--lux-type-electricity); border-color: var(--lux-type-electricity); }
  .z1-type[data-type='warmte'][aria-selected='true'] { background: var(--lux-type-heat); border-color: var(--lux-type-heat); }
  .z1-type[data-type='mobility'][aria-selected='true'] { background: var(--lux-type-transport); border-color: var(--lux-type-transport); }
  .z1-type[data-type='ehub'][aria-selected='true'] { background: var(--lux-type-ehub); border-color: var(--lux-type-ehub); }

  /* Pager — the original's "‹ Pagina 1/2 ›", centred under the four buttons. */
  .z1-pager { display: flex; align-items: center; justify-content: center; gap: var(--lux-space-3); margin-top: var(--lux-space-3); }
  .z1-pager-btn {
    display: grid; place-items: center; width: 28px; height: 28px;
    border: 1px solid var(--lux-border); border-radius: var(--lux-radius-full);
    background: transparent; color: var(--lux-text-muted); cursor: pointer;
    transition: border-color var(--lux-transition), color var(--lux-transition);
  }
  .z1-pager-btn:hover { border-color: var(--lux-accent-border); color: var(--lux-accent-strong); }
  .z1-pager-label {
    font: 600 var(--lux-text-xs)/1 var(--lux-font-heading);
    font-variant-numeric: tabular-nums; color: var(--lux-text-muted);
  }

  /* ---- 3. The tinted context card ---- */
  .z1-card {
    --z1-tint: var(--lux-type-electricity-card);
    --z1-accent: var(--lux-type-electricity);
    padding: var(--lux-space-4);
    border: 1px solid var(--lux-border);
    border-radius: var(--lux-radius-lg);
    box-shadow: var(--lux-shadow-1);
    background: var(--z1-tint);
  }
  .z1-card[data-type='warmte'] { --z1-tint: var(--lux-type-heat-card); --z1-accent: var(--lux-type-heat); }
  .z1-card[data-type='mobility'] { --z1-tint: var(--lux-type-transport-card); --z1-accent: var(--lux-type-transport); }
  /* The measured card tints are LIGHT-theme pixels (plan §4: light first). In dark mode the same hue is
     mixed into the dark surface instead, so the card stays a card and every text token keeps working. */
  :global([data-theme='dark']) .z1-card { background: color-mix(in srgb, var(--z1-tint) 18%, var(--lux-surface)); }

  .z1-card-title {
    display: flex; align-items: center; gap: var(--lux-space-2);
    margin: 0 0 var(--lux-space-4);
    font: 400 var(--lux-text-lg)/1.1 var(--lux-font-display);
    letter-spacing: 0.04em; text-transform: uppercase; color: var(--lux-text);
  }
  .z1-card-icon { display: grid; place-items: center; color: var(--lux-text); }

  .z1-card-body { display: flex; flex-direction: column; gap: var(--lux-space-5); }
  .z1-card-body.is-busy { opacity: 0.6; }

  /* One control row = the control itself plus the original's ⓘ. The primitives (Slider / Checkbox /
     Dropdown) are shared and frozen for this unit, so the ⓘ sits beside the row instead of inside the
     label; moving it next to the label is a request in the integration note. */
  .z1-ctl { display: flex; align-items: flex-start; gap: var(--lux-space-1_5); }
  .z1-ctl-main { flex: 1; min-width: 0; }
  .z1-ctl-info { flex: none; padding-top: 2px; }

  /* Option B: a screen the original has and we do not yet, named, in the right place in the click chain. */
  .z1-gap {
    padding: var(--lux-space-4);
    border: 1px dashed var(--lux-border-strong); border-radius: var(--lux-radius-md);
    background: color-mix(in srgb, var(--lux-surface) 55%, transparent);
    font-size: var(--lux-text-sm); font-weight: 600; line-height: 1.4; color: var(--lux-text-muted);
  }
  .z1-gap-detail { margin-top: var(--lux-space-2); font-weight: 400; font-size: var(--lux-text-xs); color: var(--lux-text-faint); }
</style>
