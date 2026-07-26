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
  import SegmentedControl from './SegmentedControl.svelte'
  import { rovingTabs } from '../tablist.js'
  import { t } from '../i18n/labels'
  import { registerScenarioSource } from '../scenarioSlots.svelte'

  let {
    catalog,
    sliderValues = $bindable(),
    oninput,
    onscenario,
    busy = false,
    // The original's fourth TYPE button. Auke, 26 Jul: it is a TYPE like the other three, so choosing it
    // fills the context card below with the e-hub content — it does NOT open a floating panel any more.
    // `onehub(on)` tells App the E-hub type was picked (true) or left for another type (false); App owns the
    // state and hands the card body back in as the `ehubCard` snippet, so this component stays ignorant of
    // the whole e-hub wiring. Optional on purpose: without the prop the button still stands in its right
    // place in the row but says so instead of pretending.
    onehub = undefined,
    /** Is the E-hub the chosen type right now? App owns this (ehubState.open); no second copy lives here. */
    ehubOpen = false,
    /** The e-hub card BODY, rendered by App inside this component's context-card slot. */
    ehubCard = undefined,
    /** Blocky card title for the e-hub slot; App varies it with the hub's phase. */
    ehubTitle = 'ENERGY HUB',
  } = $props()

  // svelte-ignore state_referenced_locally -- initial value only, on purpose; the $effect below re-validates
  // activeTab on every catalog change, so the live reference the warning asks for exists one line down.
  let activeTab = $state(catalog.tabs?.[0]?.id)
  // Keep the active tab valid across dataset/scenario reloads (tabs can differ per project).
  $effect(() => {
    if (!catalog.tabs?.some((t) => t.id === activeTab)) activeTab = catalog.tabs?.[0]?.id
  })
  /** The E-hub is not one of the catalog's tabs (it serves no sliders), so its selection rides on `ehubOpen`
      and `activeTab` keeps remembering which SLIDER type to return to when the hub is left. */
  const ehubSelected = $derived(!!onehub && ehubOpen)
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
  //
  // MEASURED AGAINST THE LIVE ENGINE, 26 Jul, GET http://localhost:8080/catalog (24 642 bytes, HTTP 200): the
  // mobility tab serves ONE group, `mob_companies1` "Bedrijven — algemeen", with 2 controls
  // (company_spread_charging, company_mobility_demand_reduction_pct). `mob_companies2` is not in the payload,
  // so the five truck/van ratio sliders do not exist to bind — hence this page, not a fake one. The filter in
  // `pages` below keys on the group ID, so the day the catalog does serve `mob_companies2` the real page takes
  // this one's place automatically and the placeholder disappears with it. Checked 26 Jul by running that
  // filter over the live payload twice: as served → 2 pages, page 2 is this placeholder; with a
  // `mob_companies2` group spliced into the same payload → 2 pages, page 2 is the real group and the
  // placeholder is gone. (There is no test runner in this frontend yet, so that is a harness over the real
  // JSON, not a committed unit test — the rendering of the served state below IS verified in the browser.)
  const PLACEHOLDER_PAGES = {
    mobility: [{
      id: 'mob_companies2',
      // The label the ENGINE already has for this group (SliderCatalog.GROUP_ORDER declares
      // `new GroupDef("mob_companies2", "mobility", "Mobiliteit", "Bedrijven — voertuigmix")`), so the header
      // does not rename itself on the day the group starts arriving. The ORIGINAL's own blocky header on this
      // page is "BEDRIJVEN", the same word as page 1/2 — but the app already shows the engine's composed label
      // on page 1 ("Bedrijven — algemeen"), and matching that is what keeps the two pages apart here.
      label: 'Bedrijven — voertuigmix',
      placeholder: 'Nog niet gebouwd — hier komen de twee verhoudingsblokken van deze pagina',
      detail: 'In het origineel staan hier "Verhouding - VrachtWagens" (Elektrisch, Waterstof, Fossiele brandstof) en "Verhouding - Busjes" (Elektrisch, Fossiele brandstof): vijf schuiven van 0 tot 100%. De rekenmachine kent deze pagina wél — de groep mob_companies2 staat in haar lijst — maar geeft hem leeg terug: die vijf schuiven staan met opzet dicht, omdat de vervangingslus in de bron erop kan blijven hangen. Gaan ze open, dan vult deze pagina zichzelf en verdwijnt dit blok.',
    }],
  }
  // Sub-headings the ORIGINAL draws INSIDE a page, above a run of sliders. They are presentation text in the
  // AnyLogic model, not catalog data, so they are transcribed here from Auke's own captures and keyed by group
  // id. A heading names controls that are ALREADY served — it invents no control and no number.
  const PAGE_SECTION_TITLE = {
    el_collective: 'Regionaal niveau', // chrome_BSqTJprJKl.png, above the four served controls
  }
  // A section INSIDE a page that the original has and we do not: the three "Lokaal niveau" add-buttons on the
  // COLLECTIEF page (screenshot chrome_BSqTJprJKl). The heading is the original's own; the block underneath
  // says what is missing and what is real.
  //
  // MEASURED, same catalog read: the electricity tab DOES serve `el_collective` "Collectief" with all four of
  // the original's "Regionaal niveau" controls — large_scale_pv_ha (11.8–61.8 ha), large_scale_wind_mw
  // (9.2–29.2 MW), grid_batteries_mwh (10–30 MWh) and the grid_curtailment checkbox — so those render live and
  // are NOT placeholders. Only the three yellow add-buttons are missing, and they are not sliders at all:
  // they drop a single park or battery onto the map, which needs f_createGridConnectionDuringRuntime plus the
  // GIS polygons. No catalog group can ever fill them, so this one has no auto-replace guard by design.
  const PLACEHOLDER_SECTIONS = {
    el_collective: {
      title: 'Lokaal niveau - Individuele assets toevoegen',
      placeholder: 'Nog niet gebouwd — hier komt het blok met de knoppen Zonnepark, Windpark en Buurtbatterij',
      detail: 'Die drie knoppen zetten in het origineel één park of één batterij los op de kaart; dat vraagt een netaansluiting tijdens de run (f_createGridConnectionDuringRuntime) en de GIS-polygonen, en die laag is niet geport. De vier schuiven hierboven zijn wél echt: die komen rechtstreeks uit de rekenmachine.',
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

  // --- R5 — the source end of the e-hub card's on-device scenario slots -------------------------------------
  // The slots themselves live in ../scenarioSlots.svelte.ts (localStorage, this device only) and the UI for
  // them sits in the e-hub card. This component is the one that can both READ the live slider values and write
  // them BACK through the app's own path, because it holds `bind:sliderValues` and `oninput`. So it registers
  // itself as the source; the card never touches slider state, and no component reaches into another's state.
  //
  // The catalog knowledge stays here as well: only THIS component knows which ids the engine serves right now
  // and what range each one has, so it is here that a saved value is accepted, skipped as gone, or skipped as
  // out of range — counted, never clamped silently. Writing calls `oninput` per slider, which App collects in
  // its 220 ms debounce, so one load is ONE POST /values and one recompute.
  const sliderDefs = $derived.by(() => {
    /** @type {Record<string, any>} */
    const out = {}
    for (const tab of catalog.tabs ?? []) for (const g of tab.groups ?? []) for (const s of g.sliders ?? []) out[s.id] = s
    return out
  })
  $effect(() => {
    registerScenarioSource({
      read: () => ({ scenario: catalog?.scenario ?? null, values: { ...sliderValues } }),
      write: (values) => {
        /** @type {string[]} */ const missing = []
        /** @type {string[]} */ const outOfRange = []
        let applied = 0
        for (const [id, v] of Object.entries(values)) {
          const def = sliderDefs[id]
          if (!def) { missing.push(id); continue }
          if (typeof def.min === 'number' && typeof def.max === 'number' && (v < def.min || v > def.max)) {
            outOfRange.push(id)
            continue
          }
          sliderValues[id] = v
          oninput?.(id, v)
          applied++
        }
        return { applied, missing, outOfRange }
      },
    })
    return () => registerScenarioSource(null)
  })

  /** Picking one of the three slider types also LEAVES the hub, when the hub was the chosen type. */
  function pickType(id) {
    activeTab = id
    pageIndex = 0
    if (ehubSelected) onehub?.(false)
  }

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

<!-- The ⓘ that belongs to one scenario segment. Passed to SegmentedControl as its `after` snippet, so the
     button lands beside its own segment and keeps working exactly as before (same InfoPopover, same text). -->
{#snippet scenarioInfoBtn(opt)}
  <InfoPopover title={opt.label} info={scenarioInfo(opt.label, catalog.scenarios.indexOf(opt.value))} />
{/snippet}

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
    <!-- B1: the original's E-hub glyph (chrome_qj2sOwbncI.png, TYPE button 4) is FOUR SOLID dots in a
         diamond — top, left, right, bottom — joined by three links running top→left→right→bottom. The links
         closing the diamond at the top and the bottom are deliberately absent there, so they are absent here.
         The app drew three outlined circles with two links, which is a different figure. -->
    <svg viewBox="0 0 24 24" width="19" height="19" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" aria-hidden="true">
      <path d="M10.6 5.4 6 10.4M6.9 12h10.2M17.4 13.6l-4.6 5"/>
      <circle cx="12" cy="4" r="2.3" fill="currentColor" stroke="none"/><circle cx="4.6" cy="12" r="2.3" fill="currentColor" stroke="none"/>
      <circle cx="19.4" cy="12" r="2.3" fill="currentColor" stroke="none"/><circle cx="12" cy="20" r="2.3" fill="currentColor" stroke="none"/>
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
    <!-- A2 (Auke, 26 Jul): the five ring-and-dot radios are now the header's connected square choice-list,
         stacked (layout="column") because the names are long. The ⓘ per scenario is NOT lost: it rides
         along in the `after` snippet, so it sits immediately right of its own segment, inside the same box
         — the original puts it in exactly that spot (chrome_qj2sOwbncI.png, left rail). -->
    <div class="z1-radios">
      <SegmentedControl
        as="radio"
        layout="column"
        ariaLabel="Kies scenario"
        value={catalog.scenario}
        onselect={(v) => onscenario?.(v)}
        options={catalog.scenarios.map((name) => ({ value: name, label: name }))}
        after={scenarioInfoBtn} />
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
          aria-selected={!ehubSelected && activeTab === tab.id}
          aria-controls="subj-panel"
          class="z1-type"
          data-type={tab.id}
          onclick={() => pickType(tab.id)}>
          <span class="z1-type-icon">{@render typeIcon(tab.id)}</span>
          <span class="z1-type-label">{typeLabel(tab)}</span>
        </button>
      {/each}
      <!-- The original's fourth type — and since 26 Jul (Auke) a type like any other: choosing it fills the
           context card below with the e-hub content, in the same slot where BEDRIJVEN's sliders appear.
           Measured against screenshots-anylogic\chrome_wmmQptXJqX.png, where the teal ENERGY HUB card sits
           directly under this row of four buttons. -->
      <button
        type="button"
        role="tab"
        id="subj-tab-ehub"
        aria-selected={ehubSelected}
        aria-controls="subj-panel"
        aria-disabled={!onehub}
        class="z1-type"
        data-type="ehub"
        data-testid="z1-type-ehub"
        title={onehub ? 'De energiehub tonen' : 'De energiehub is hier nog niet aangesloten'}
        onclick={() => onehub?.(true)}>
        <span class="z1-type-icon">{@render typeIcon('ehub')}</span>
        <span class="z1-type-label">E-hub</span>
      </button>
    </div>

    <!-- gr_pageIndicator: arrow · "Pagina i/n" · arrow — hidden when the tab has one page (or none).
         In the original it sits between the TYPE buttons and the card; that is where it sits now. -->
    {#if !ehubSelected && pages.length > 1}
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
  <!-- The E-hub type fills this same slot with its own card: same shell, same tint recipe, same blocky
       title, only the body differs (App hands it in as `ehubCard`). That is exactly what the original does —
       there is no floating e-hub panel there, and there is none here any more. -->
  {#if ehubSelected && ehubCard}
    <div
      id="subj-panel"
      role="tabpanel"
      aria-labelledby="subj-tab-ehub"
      tabindex="0"
      class="z1-card"
      data-type="ehub"
      data-page="ehub"
      data-testid="z1-card-ehub">
      <h3 class="z1-card-title">
        <span class="z1-card-icon">{@render typeIcon('ehub')}</span>
        <span>{ehubTitle}</span>
      </h3>
      <div class="z1-card-body" class:is-busy={busy}>{@render ehubCard()}</div>
    </div>
  {:else if current && page}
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
          <div class="z1-gap" data-testid="z1-placeholder" data-gap-for={page.id}>
            <p>{page.placeholder}</p>
            {#if page.detail}<p class="z1-gap-detail">{page.detail}</p>{/if}
          </div>
        {:else}
          <!-- The original's own sub-heading above the served controls, when this page has one. -->
          {#if PAGE_SECTION_TITLE[page.id]}
            <p class="z1-section" data-testid="z1-section">{PAGE_SECTION_TITLE[page.id]}</p>
          {/if}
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
            <!-- Heading in the ORIGINAL's words, then the honest block: the reader sees the same two-section
                 page the original has, and reads inside the block which half is real. -->
            <p class="z1-section" data-testid="z1-section">{PLACEHOLDER_SECTIONS[page.id].title}</p>
            <div class="z1-gap" data-testid="z1-placeholder" data-gap-for={page.id}>
              <p>{PLACEHOLDER_SECTIONS[page.id].placeholder}</p>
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

  /* ---- 1. SCENARIO — the choice list (SegmentedControl, layout="column"). The ring-and-dot radio and
     its three state cues moved INTO the primitive, where every choice list in the app now gets them. */
  .z1-radios { display: flex; flex-direction: column; }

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
  /* The e-hub card's pale teal, measured off chrome_wmmQptXJqX.png (--lux-type-ehub-card #bae5e1) — the same
     tint the floating panel wore, now on the shell all four types share. */
  .z1-card[data-type='ehub'] { --z1-tint: var(--lux-type-ehub-card); --z1-accent: var(--lux-type-ehub); }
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

  /* The original's sub-heading inside a page ("Regionaal niveau", "Lokaal niveau - Individuele assets
     toevoegen"). The card body is a 24 px-gap flex column, so the heading is pulled 12 px down to sit with
     the block it names instead of floating between two of them. */
  .z1-section {
    margin-bottom: calc(-1 * var(--lux-space-3));
    font: 700 var(--lux-text-sm)/1.3 var(--lux-font-body);
    color: var(--lux-text);
  }

  /* Option B: a screen the original has and we do not yet, named, in the right place in the click chain. */
  .z1-gap {
    padding: var(--lux-space-4);
    border: 1px dashed var(--lux-border-strong); border-radius: var(--lux-radius-md);
    background: color-mix(in srgb, var(--lux-surface) 55%, transparent);
    font-size: var(--lux-text-sm); font-weight: 600; line-height: 1.4; color: var(--lux-text-muted);
  }
  .z1-gap-detail { margin-top: var(--lux-space-2); font-weight: 400; font-size: var(--lux-text-xs); color: var(--lux-text-faint); }
</style>
