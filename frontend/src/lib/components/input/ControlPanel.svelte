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
  // CHANGED 27 juli (Auke: "de blokken Scenario en types tot 1 blok maken en de tekst 'TYPES' verwijderen"):
  // blocks 1 and 2 now share ONE lux-panel card and the word "TYPES" is off the screen. The order in which
  // things appear is untouched — only the two card shells became one, with a hairline rule where the gap
  // between the cards used to be. The same sitting moved the grey "Een handmatige schuif…" note off the panel
  // and into the ⓘ of the Custom scenario (see `scenarioInfo` below).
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
  import Checkbox from '../common/Checkbox.svelte'
  import Dropdown from '../common/Dropdown.svelte'
  import InfoPopover from '../common/InfoPopover.svelte'
  import SegmentedControl from '../common/SegmentedControl.svelte'
  import { rovingTabs } from '../../tablist.js'
  import { t, tf } from '../../i18n/labels'
  import { registerScenarioSource } from '../../scenarioSlots.svelte'

  let {
    catalog,
    sliderValues = $bindable(),
    oninput,
    onscenario,
    busy = false,
    stagedScenario = null, // picked but not calculated yet: the list shows it, the model has not run it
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
    oncommit = undefined,   // fires when a slider knob is RELEASED (App applies it to the engine)
    ehubCard = undefined,
    /** Blocky card title for the e-hub slot; App varies it with the hub's phase. */
    ehubTitle = 'ENERGY HUB',
    // ── #155 — DE SCHUIVEN VAN DE ENERGIEHUB ────────────────────────────────────────────────────────────
    // "Als ik mijn E-hub heb gemaakt moet ik naar een ander tabblad kunnen zonder uit de Ehub gegooid te
    // worden. Maar in plaats van de originele schuiven voor het hele model komt er een nieuwe, identieke set
    // schuiven die alleen voor de geconfigureerde EHub werkt."
    //
    // IDENTIEK IS LETTERLIJK BEDOELD: `hubCatalog` is hetzelfde document uit dezelfde bouwer, alleen over de
    // leden van de hub (GET /catalog?ids=…, backend SliderScope). Deze component tekent dus geen tweede
    // scherm; hij tekent hetzelfde scherm uit een andere catalogus. Dat is ook wat de bron doet: één
    // `UI_Tabs`-agent, twee keer geïnitialiseerd met een andere verzameling aansluitingen.
    //
    // Welke groepen erin zitten beslist de MOTOR, niet deze component: een hub zonder woningen krijgt geen
    // woning-groepen geserveerd en dus ook geen woning-schuiven — de andere helft van dezelfde vraag.
    /** De catalogus van de staande hub, of null. */
    hubCatalog = null,
    /** De standen van die catalogus. Eigen object, zodat de model-standen blijven staan waar ze stonden. */
    hubSliderValues = $bindable({}),
    /** Staat er een hub, en is er een schuif-type gekozen (dus niet de E-hub-kaart zelf)? */
    hubSliders = false,
    /** Hoeveel aansluitingen die hub telt — de kaartkop zegt het in woorden. */
    hubMemberCount = 0,
  } = $props()

  /**
   * Welke catalogus dit paneel tekent. Eén instantie, twee bronnen: door van catalogus te WISSELEN in plaats
   * van een tweede paneel te monteren, blijven `activeTab` en `pageIndex` staan — je klikt op Warmte en je
   * krijgt Warmte, niet het eerste tabblad opnieuw.
   */
  const shown = $derived(hubSliders && hubCatalog ? hubCatalog : catalog)
  /** Tekent dit paneel op dit moment de hub-schuiven? (Alleen waar als er ook echt een hub-catalogus is.) */
  const onHub = $derived(!!(hubSliders && hubCatalog))

  // svelte-ignore state_referenced_locally -- initial value only, on purpose; the $effect below re-validates
  // activeTab on every catalog change, so the live reference the warning asks for exists one line down.
  let activeTab = $state(catalog.tabs?.[0]?.id)
  // Keep the active tab valid across dataset/scenario reloads (tabs can differ per project).
  $effect(() => {
    if (!shown.tabs?.some((t) => t.id === activeTab)) activeTab = shown.tabs?.[0]?.id
  })
  /** The E-hub is not one of the catalog's tabs (it serves no sliders), so its selection rides on `ehubOpen`
      and `activeTab` keeps remembering which SLIDER type to return to when the hub is left. */
  const ehubSelected = $derived(!!onehub && ehubOpen)
  const current = $derived(shown.tabs?.find((tab) => tab.id === activeTab) ?? shown.tabs?.[0])

  // --- The four TYPE buttons -------------------------------------------------------------------------------
  // The catalog serves three tabs (electricity / warmte / mobility). The original's row has FOUR buttons and
  // calls the third one "Transport", not "Mobiliteit" — so the word is overridden here, in the view, and the
  // catalog label stays the fallback. Hardcoded Dutch, listed in the integration note for the i18n batch.
  const TYPE_LABEL_KEY = { electricity: 'controls.type.electricity', warmte: 'controls.type.heat', mobility: 'controls.type.transport' }
  const typeLabel = (tab) => (TYPE_LABEL_KEY[tab.id] ? t(TYPE_LABEL_KEY[tab.id]) : tab.label)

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
      get label() { return t('controls.page.companiesVehicleMix') },
      get placeholder() { return t('controls.page.companiesVehicleMix.placeholder') },
      get detail() { return t('controls.page.companiesVehicleMix.detail') },
    }],
  }
  // Sub-headings the ORIGINAL draws INSIDE a page, above a run of sliders. They are presentation text in the
  // AnyLogic model, not catalog data, so they are transcribed here from Auke's own captures and keyed by group
  // id. A heading names controls that are ALREADY served — it invents no control and no number.
  const PAGE_SECTION_TITLE = {
    get el_collective() { return t('controls.section.regional') }, // chrome_BSqTJprJKl.png, above the four served controls
  }
  // Sliders die BINNEN een pagina een nieuw blok beginnen. Geen kopje - alleen lucht: de voertuigmix-pagina
  // draagt eerst de drie auto-schuiven en daarna de twee busjes-schuiven, en zonder die extra ruimte lezen ze
  // als een lijst van vijf in plaats van twee groepen (Auke). De ruimte komt VOOR de genoemde schuif.
  const BLOCK_STARTS_AT_SLIDER = new Set(['company_vans_electric_pct'])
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
      get title() { return t('controls.section.local') },
      get placeholder() { return t('controls.section.local.placeholder') },
      get detail() { return t('controls.section.local.detail') },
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
  /** Is this the scenario the original calls "Custom"? The test goes through the label row, never through a
      hardcoded word, and asks BOTH columns — today they both say "Custom", and in the header switch's
      key-display mode `t()` hands back the key, which would match neither. */
  const isCustomScenario = (name) => name === t('controls.custom', 'nl') || name === t('controls.custom', 'en')
  /** The sentence that stood as grey note text under the scenario list until 27 juli (Auke: "verwijder de
      tekst 'Een handmatige schuif… het jaar.' van de huidige plek op de interface en koppel het aan het
      'i-tje' van Custom"). Same three table rows as before, joined here instead of in the template. The word
      Custom is no longer bold: the popover body is one plain <p>, and bolding a word inside it would mean
      injecting HTML into a translated string — plain text beats injected markup. */
  const customNote = () => `${t('controls.customNote.a')}${t('controls.custom')}${t('controls.customNote.b')}`
  /** Scenario help: the remake's dynamic `scenario1..6` slots. Absent today ⇒ the honest placeholder — except
      for Custom, which gets the note above instead. Precedence is unchanged: a text the ENGINE serves for this
      slot still wins over both fallbacks (`??` on the served value, exactly as before). */
  function scenarioInfo(name, i) {
    const fallback = isCustomScenario(name) ? customNote() : tf('controls.info.scenario', { name })
    return infoOf(infoTexts[`scenario${i + 1}`] ?? fallback)
  }
  function sliderInfo(def) {
    // Een geblokkeerde rij draagt de reden van de bron zelf (G5-E3 `disabledReason`): waarom hij er wel staat
    // en toch niet meegeeft. Die gaat voor op de gewone helptekst - bij een vastgezette knop is dat precies
    // de vraag die de lezer heeft.
    if (def.disabled && def.disabledReason) return infoOf(def.disabledReason)
    return infoOf((def.infoKey ? infoTexts[def.infoKey] : null) ?? tf('controls.info.slider', { name: def.label }))
  }
</script>

<!-- The ⓘ that belongs to one scenario segment. Passed to SegmentedControl as its `after` snippet, so the
     button lands beside its own segment and keeps working exactly as before (same InfoPopover, same text). -->
{#snippet scenarioInfoBtn(opt)}
  <InfoPopover title={opt.label} info={scenarioInfo(opt.label, catalog.scenarios.indexOf(opt.value))} />
{/snippet}

<!-- One icon set, used twice: in the TYPE button and again in the context card's header, so the card is
     recognisable as "the card of this type" without reading the colour.
     Alle vier de vakjes zijn 19x19. De e-hub-ruit vult dat vakje bijna helemaal (fill-ratio 0.946 op de
     lange as); bliksem, vlam en auto deden dat niet en oogden daardoor kleiner. Daarom dragen die drie een
     krappere viewBox, zodat hun glyph even groot uitkomt als de e-hub (Auke). De paden zelf zijn niet
     aangeraakt - alleen het kader eromheen. -->
{#snippet typeIcon(id)}
  {#if id === 'warmte'}
    <svg viewBox="3.12 1.52 17.76 17.76" width="19" height="19" fill="currentColor" aria-hidden="true">
      <path d="M12.6 2c.3 2.6-.6 4.2-2.2 5.7C8.6 9.4 7 11 7 13.5A5 5 0 0 0 17 14c0-3.4-2-5.3-3-7.4-.5 1.3-1.2 2-2 2.5.9-2.3.9-4.7.6-7.1Z"/>
    </svg>
  {:else if id === 'mobility'}
    <svg viewBox="2.51 3.01 17.97 17.97" width="19" height="19" fill="currentColor" aria-hidden="true">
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
    <svg viewBox="0.93 1.43 21.14 21.14" width="19" height="19" fill="currentColor" aria-hidden="true">
      <path d="M13.4 2 4.8 13.1h5.4L9.3 22l8.9-11.4h-5.5L13.4 2Z"/>
    </svg>
  {/if}
{/snippet}

<div class="z1">
  <!-- ── 1+2. SCENARIO and TYPES — ONE card since 27 juli (Auke). The scenario radio list with its ⓘ per row
       sits on top, the four type buttons and the "Pagina i/n" pager underneath, inside the same lux-panel.
       BOTH data-testids survive the merge, so nothing that targets either one breaks: `z1-scenario` on the
       card, `z1-types` on the tablist div that holds the buttons. ─────────────────────────────────────── -->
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
        ariaLabel={t('controls.scenarioGroup')}
        value={stagedScenario ?? catalog.scenario}
        onselect={(v) => onscenario?.(v)}
        options={catalog.scenarios.map((name) => ({ value: name, label: name }))}
        after={scenarioInfoBtn} />
    </div>

    <!-- ── 2. TYPES — the four square buttons, then the "Pagina i/n" pager, exactly as in the original, but
         since 27 juli inside the card above and WITHOUT its "TYPES" heading (Auke). Nothing is lost by
         dropping the <h2>: every button carries its own word AND its own icon shape, and the tablist keeps
         its aria-label, so the group is still named for a screen reader and still readable in greyscale.
         The hairline rule on `.z1-types` is what now says "a second thing starts here". -->
    <div class="z1-types" role="tablist" aria-label={t('controls.typeAria')} use:rovingTabs data-testid="z1-types">
      {#each shown.tabs ?? [] as tab (tab.id)}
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
        data-hub-standing={hubSliders}
        title={t(onehub ? 'controls.ehub.show' : 'controls.ehub.notWired')}
        onclick={() => onehub?.(true)}>
        <span class="z1-type-icon">{@render typeIcon('ehub')}</span>
        <span class="z1-type-label">E-hub</span>
        <!-- #155: er STAAT een hub, maar je kijkt naar een ander type. Zonder dit merkje zegt de knoppenrij
             precies hetzelfde als wanneer er helemaal geen hub is, terwijl de schuiven ernaast wél op die hub
             werken. Vorm, geen kleur alleen: een stip die er is of niet is (Auke is kleurenblind). -->
        {#if hubSliders}<span class="z1-type-dot" aria-hidden="true"></span>{/if}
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
      data-page={page.id}
      data-scope={onHub ? 'ehub' : 'model'}>
      <h3 class="z1-card-title">
        <span class="z1-card-icon">{@render typeIcon(activeTab)}</span>
        <span>{page.label}</span>
      </h3>

      <!-- #155: EEN HUB-SCHUIF MAG NOOIT VOOR EEN MODEL-SCHUIF DOORGAAN. Ze zien er identiek uit — dat is de
           bedoeling — dus zegt de kaart in woorden op wie ze werken, met het aantal erbij. De ruit-glyph van de
           E-hub staat ernaast, dezelfde vorm als op de typeknop, zodat het ook zonder kleur leest. -->
      {#if onHub}
        <p class="z1-scope" data-testid="z1-hub-scope">
          <span class="z1-scope-icon">{@render typeIcon('ehub')}</span>
          <span>{tf('controls.scope.ehub', { n: hubMemberCount })}</span>
        </p>
      {/if}

      <div class="z1-card-body is-controls" class:is-busy={busy}>
        <!-- #155: hub staat, catalogus nog onderweg. Terugvallen op de model-schuiven zou hier het ergste
             van twee kwaden zijn: ze zien er identiek uit en werken op het hele gebied. Dus liever één regel
             die zegt wat er gebeurt. -->
        {#if hubSliders && !hubCatalog}
          <div class="z1-gap" data-testid="z1-hub-loading"><p>{t('controls.scope.ehubLoading')}</p></div>
        {:else if page.placeholder}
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
            <div class="z1-ctl" class:starts-block={BLOCK_STARTS_AT_SLIDER.has(def.id)}>
              <div class="z1-ctl-main">
                <!-- G5-E3: een rij die de MOTOR als `disabled` aanlevert is zichtbaar maar niet te bedienen -
                     de bron heeft er geen effect achter (of het effect zou de modelstaat slopen), en een knop
                     die meegeeft maar niets doet is erger dan een knop die vastzit. De reden staat in de i-tje
                     ernaast. Tot vandaag werd `def.disabled` hier niet doorgegeven en waren die rijen gewoon
                     versleepbaar. -->
                <!-- #155: dezelfde drie primitieven, alleen uit een ander standen-object zodra de hub-schuiven
                     op het scherm staan. De takken zijn hier uitgeschreven en niet samengevat in één
                     uitdrukking, omdat `bind:` een echte plek in het geheugen wil - een `?:` is dat niet. -->
                {#if def.kind === 'CHECKBOX'}
                  {#if onHub}
                    <Checkbox {def} bind:value={hubSliderValues[def.id]} {oninput} disabled={busy || !!def.disabled} />
                  {:else}
                    <Checkbox {def} bind:value={sliderValues[def.id]} {oninput} disabled={busy || !!def.disabled} />
                  {/if}
                {:else if def.kind === 'ENUM'}
                  {#if onHub}
                    <Dropdown {def} bind:value={hubSliderValues[def.id]} {oninput} disabled={busy || !!def.disabled} />
                  {:else}
                    <Dropdown {def} bind:value={sliderValues[def.id]} {oninput} disabled={busy || !!def.disabled} />
                  {/if}
                {:else}
                  {#if onHub}
                    <Slider {def} bind:value={hubSliderValues[def.id]} {oninput} {oncommit} disabled={busy || !!def.disabled} />
                  {:else}
                    <Slider {def} bind:value={sliderValues[def.id]} {oninput} {oncommit} disabled={busy || !!def.disabled} />
                  {/if}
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

  /* #155 — de regel die zegt op WIE de schuiven van deze kaart werken. Alleen zichtbaar bij een staande hub;
     accentrand + accent-ink, want hij moet als een uitspraak lezen en niet als een gewone tussenkop. */
  .z1-scope {
    display: flex; align-items: center; gap: var(--lux-space-1_5);
    margin: 0 0 var(--lux-space-3);
    padding: var(--lux-space-1_5) var(--lux-space-2);
    border: 1px solid var(--lux-accent-border);
    border-radius: var(--lux-radius-sm);
    background: color-mix(in srgb, var(--lux-accent-fill) 12%, transparent);
    font: 700 var(--lux-text-xs)/1.35 var(--lux-font-heading);
    color: var(--lux-accent-strong);
  }
  .z1-scope-icon { display: inline-flex; flex: none; align-items: center; }
  /* Het "er staat een hub"-merkje op de vierde typeknop. Hij hangt in de hoek van de knop, zoals het
     aantal op de filterknop in de bovenbalk. */
  .z1-type-dot {
    position: absolute; top: 4px; right: 4px;
    width: 7px; height: 7px; border-radius: var(--lux-radius-full);
    background: var(--lux-accent-fill);
  }
  .z1-scope-icon :global(svg) { width: 14px; height: 14px; }

  /* The original writes SCENARIO in its blocky display face, in caps, in the LUX teal. (It writes TYPES the
     same way; that heading is gone since 27 juli — Auke — so this rule now dresses one heading, not two.
     ResultsPanel's `.charthead__title` copies these five values on purpose, so they are not free to drift.) */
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
  /* The grey "Een handmatige schuif…" note that used to close this block is gone from the panel (Auke,
     27 juli); its text now lives in the ⓘ of the Custom scenario, so `.z1-note` / `.z1-strong` went with it. */

  /* ---- 2. TYPES — four buttons in one row, icon over word. Since 27 juli this half shares the scenario
     card, so it carries its own separation: a hairline rule plus, above and below it, the same amount of
     space the two separate cards used to have between them. Merging the cards must not turn the rail into
     one soup of controls — the rule and the two space-4 gaps are what keep them reading as two things. */
  .z1-types {
    display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: var(--lux-space-2);
    margin-top: var(--lux-space-4);
    padding-top: var(--lux-space-4);
    border-top: 1px solid var(--lux-border);
  }
  .z1-type {
    position: relative;              /* het "er staat een hub"-merkje hangt in de hoek van deze knop (#155) */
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
  /* The slider card only: the control rows sit closer together than the 24 px default (Auke). Scoped with
     `is-controls` so the E-hub card, which fills this same shell with its own layout, keeps the old rhythm.
     Nothing outside this card body moves: the title, the scenario list, the type row and the page
     indicator all keep the spacing they had. */
  .z1-card-body.is-controls { gap: var(--lux-space-4); }
  .z1-card-body.is-busy { opacity: 0.6; }

  /* One control row = the control itself plus the original's ⓘ. The primitives (Slider / Checkbox /
     Dropdown) are shared and frozen for this unit, so the ⓘ sits beside the row instead of inside the
     label; moving it next to the label is a request in the integration note. */
  .z1-ctl { display: flex; align-items: flex-start; gap: var(--lux-space-1_5); }
  /* A row that opens a new block inside the page: 12 px on top of the body's own 16 px gap, so the break
     between two groups of sliders reads as wider than the space between two rows of one group. */
  .z1-ctl.starts-block { margin-top: var(--lux-space-3); }
  .z1-ctl-main { flex: 1; min-width: 0; }
  .z1-ctl-info { flex: none; padding-top: 2px; }

  /* The original's sub-heading inside a page ("Regionaal niveau", "Lokaal niveau - Individuele assets
     toevoegen"). The card body is a 16 px-gap flex column, so the heading is pulled 8 px down to sit with
     the block it names instead of floating between two of them. (Half the body gap, as before: the pull
     followed the gap from 24/12 to 16/8, so the heading keeps hugging its own block.) */
  .z1-section {
    margin-bottom: calc(-1 * var(--lux-space-2));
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
