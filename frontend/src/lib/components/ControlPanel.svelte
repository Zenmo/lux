<script>
  // ── Z1 — the LEFT COLUMN of the main screen, in the ORIGINAL AnyLogic order ────────────────────────────
  // Plan: "Svelte UI in the AnyLogic order" (vault), zone Z1. Measured against Auke's own capture of the
  // original app: screenshots-anylogic\chrome_qj2sOwbncI.png (opening screen), chrome_BSqTJprJKl.png
  // (Elektriciteit page 2 = COLLECTIEF), chrome_5XzbSMjL9p.png (Warmte), chrome_O3VnQiOMv0.png +
  // chrome_99yncCPgz7.png (Transport pages 1 and 2), chrome_nJ9BPgvLTa.png (the ⓘ popover).
  //
  // The original stacks three blocks, top to bottom. This component renders those same three, in that same
  // order, inside TWO card shells:
  //   1. SCENARIO   — a vertical RADIO list (Huidige situatie / Toekomstplannen / Buurtbatterij / Waterstof /
  //                   Custom for the businesspark), every row with an ⓘ button on the far right. Own shell.
  //   2+3. the TYPE STRIP ON TOP OF THE CONTEXT CARD — four square buttons in one row (Elektriciteit /
  //                   Warmte / Transport / E-hub), each with its own icon AND its own colour, plus the
  //                   "Pagina i/n" pager under them; together they are the HEADER BAND of the tinted card
  //                   (pale yellow / pink / lavender) whose blocky title is the group name (BEDRIJVEN,
  //                   COLLECTIEF) and whose body is that page's sliders.
  //
  // CHANGED 29 juli — issue #14 remark 1, the one thing Naud, Bas AND Peter each wrote down independently
  // (Auke: "iedereen is het er over eens dat het andere logischer is dus ik geef me over"). The type strip and
  // the pager used to sit inside the SCENARIO card, so they read as four more scenario choices; they steer the
  // sliders, which sat in a separate card underneath them. They now live in the same shell as those sliders.
  // Bas asked for a title on that lower block and it has one: the blocky group name now titles the whole unit,
  // type strip included, instead of titling a card that floated loose under the buttons that drive it.
  // The tablist stays a SIBLING of the tabpanel, never a child: a tablist whose `aria-controls="subj-panel"`
  // points at its own ancestor is broken wiring, however well it reads on screen.
  // Same sitting, remarks 4 and 5 (Peter: the type pictures are too small and less handsome than the
  // original's, "Elektriciteit" barely fits; Auke: "100% eens"): the icons went 19 -> 30 px and the label one
  // step down the scale, both measured — the numbers stand at `.z1-type` and `.z1-type-icon` in the style block.
  //
  // STILL TRUE FROM 27 juli: the word "TYPES" is off the screen (Auke), so the strip carries no heading of its
  // own — every button has its word and its icon shape, and the tablist keeps its aria-label. The same sitting
  // moved the grey "Een handmatige schuif…" note off the panel and into the ⓘ of the Custom scenario (see
  // `scenarioInfo` below).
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
  import { t, tf } from '../i18n/labels'
  import { registerScenarioSource } from '../scenarioSlots.svelte'

  let {
    catalog,
    sliderValues = $bindable(),
    oninput,
    onscenario,
    busy = false,
    // ── A-47: which controls are waiting for the next run ──────────────────────────────────────────────
    // App collects every move instead of sending it (see "NOTHING RECOMPUTES BY ITSELF" in App.svelte).
    // This component only READS the queue to mark the controls that are in it; it never writes to it.
    /** control id -> queued value. A key being present is the whole test. */
    pending = {},
    /** the queued scenario name, or null. Its own slot: it is one setting, not one per slider. */
    pendingScenario = null,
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
  const TYPE_LABEL_KEY = { electricity: 'controls.type.electricity', warmte: 'controls.type.heat', mobility: 'controls.type.transport' }
  const typeLabel = (tab) => (TYPE_LABEL_KEY[tab.id] ? t(TYPE_LABEL_KEY[tab.id]) : tab.label)

  // --- Remake page system (tabArea, REMAKE_DELTA - interface.md §3) -------------------------------------------
  // Every tab in the remake splits its sliders over PAGES (`c_loadedPageGroups` + `v_currentPageIndex`) and
  // navigates with `gr_pageIndicator`: "Pagina i/n" between a left and a right arrow, wrapping at both ends
  // (f_nextPage/f_previousPage use modulo), and hidden entirely when a tab has one page or none.
  // Page membership comes from the catalog's own groups in add-order — data-driven, no hardcoded page lists.
  //
  // A PAGE THE ORIGINAL HAS AND WE DO NOT BUILD YET GETS AN EMPTY PAGE IN THE RIGHT PLACE IN THE CLICK CHAIN,
  // labelled "Nog niet gebouwd — hier komt …". The label is only allowed to disappear when the functionality
  // behind it is actually built; it is not a wording problem (Auke, 29 Jul, card A-50). One such page exists
  // in Z1: Transport page 2/2 ("Verhouding - VrachtWagens" + "Verhouding - Busjes", screenshot
  // chrome_99yncCPgz7).
  //
  // MEASURED AGAINST THE LIVE ENGINE, GET http://localhost:8080/catalog (24 642 bytes, HTTP 200): the mobility
  // tab serves ONE group, `mob_companies1` "Bedrijven — algemeen", with 2 controls (company_spread_charging,
  // company_mobility_demand_reduction_pct). `mob_companies2` is not in the payload, so the five truck/van
  // ratio sliders do not exist to bind — hence this page, not a fake one. The filter in `pages` below keys on
  // the group ID, so the day the catalog does serve `mob_companies2` the real page takes this one's place
  // automatically and the placeholder disappears with it.
  const PLACEHOLDER_PAGES = {
    mobility: [{
      id: 'mob_companies2',
      // The label the ENGINE already has for this group (SliderCatalog.GROUP_ORDER declares
      // `new GroupDef("mob_companies2", "mobility", "Mobiliteit", "Bedrijven — voertuigmix")`), so the header
      // does not rename itself on the day the group starts arriving.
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
  // out of range — counted, never clamped silently. Writing calls `oninput` per slider, which since A-47 App
  // QUEUES instead of sending: loading a slot fills the queue and marks every slider it touched, and the
  // reader presses the run button once for the lot. Nothing recomputes on the load itself.
  const sliderDefs = $derived.by(() => {
    /** @type {Record<string, any>} */
    const out = {}
    for (const tab of catalog.tabs ?? []) for (const g of tab.groups ?? []) for (const s of g.sliders ?? []) out[s.id] = s
    return out
  })
  // A-47, DECIDED AND WRITTEN DOWN: a slot saves WHAT THE CONTROLS SAY, queue included — not the state the
  // engine last computed. Saving while something is queued therefore stores the queued positions and the
  // scenario the radio is standing on. That is the symmetric half of `write` below, which loads a slot INTO
  // the queue: what you save is what you get back, and pressing the run button after either one gives the
  // same numbers. The alternative — saving the last COMPUTED state — would quietly ignore settings the
  // reader can see on the screen at the moment they press Save, which is the more surprising of the two.
  // A slot is a set of control positions to come back to; it never claims to be a set of results.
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
    return infoOf((def.infoKey ? infoTexts[def.infoKey] : null) ?? tf('controls.info.slider', { name: def.label }))
  }
</script>

<!-- The ⓘ that belongs to one scenario segment. Passed to SegmentedControl as its `after` snippet, so the
     button lands beside its own segment and keeps working exactly as before (same InfoPopover, same text). -->
<!-- A-47: the word next to a control that is waiting for the next run. The WORD, not a colour — this app
     never lets ink carry a meaning on its own, and the dashed box reads in greyscale too. -->
<!-- The mark carries an `id` so the control it belongs to can point at it with `aria-describedby`. Without
     that link it is a loose <span> a screen reader never reads together with the slider it is about. -->
{#snippet changedTag(id)}
  {#if id in pending}
    <span class="z1-chg" id={`chg-${id}`} data-testid="z1-changed-tag" data-control={id}>{t('results.stale.changed')}</span>
  {/if}
{/snippet}

{#snippet scenarioInfoBtn(opt)}
  <InfoPopover title={opt.label} info={scenarioInfo(opt.label, catalog.scenarios.indexOf(opt.value))} />
{/snippet}

<!-- One icon set, used twice: in the TYPE button and again in the context card's header, so the card is
     recognisable as "the card of this type" without reading the colour. The two places want two SIZES, so the
     snippet takes one: 30 px in the button (issue #14 remark 4 — Peter: the pictures are too small and less
     handsome than the original's; Auke: "100% eens"), 20 px next to the card's 18 px blocky title, which is
     the size the button used to have. Every branch draws on the same 0 0 24 24 viewBox, so the paths are
     untouched — only the box they are drawn into grows. -->
{#snippet typeIcon(id, size)}
  {#if id === 'warmte'}
    <svg viewBox="0 0 24 24" width={size} height={size} fill="currentColor" aria-hidden="true">
      <path d="M12.6 2c.3 2.6-.6 4.2-2.2 5.7C8.6 9.4 7 11 7 13.5A5 5 0 0 0 17 14c0-3.4-2-5.3-3-7.4-.5 1.3-1.2 2-2 2.5.9-2.3.9-4.7.6-7.1Z"/>
    </svg>
  {:else if id === 'mobility'}
    <svg viewBox="0 0 24 24" width={size} height={size} fill="currentColor" aria-hidden="true">
      <path d="M5.6 10.2 6.9 6.9A2.2 2.2 0 0 1 9 5.5h6a2.2 2.2 0 0 1 2.1 1.4l1.3 3.3c.9.3 1.6 1.2 1.6 2.2v3.1c0 .6-.5 1-1 1h-1v1.1c0 .5-.4.9-.9.9h-1c-.5 0-.9-.4-.9-.9V16.5h-8v1.1c0 .5-.4.9-.9.9h-1c-.5 0-.9-.4-.9-.9V16.5H4c-.6 0-1-.5-1-1v-3.1c0-1 .7-1.9 1.6-2.2Zm2.1.3h8.6l-1-2.5a.8.8 0 0 0-.7-.5H9.4a.8.8 0 0 0-.7.5l-1 2.5Zm-1.4 2.2a1.1 1.1 0 1 0 0 2.2 1.1 1.1 0 0 0 0-2.2Zm11.4 0a1.1 1.1 0 1 0 0 2.2 1.1 1.1 0 0 0 0-2.2Z"/>
    </svg>
  {:else if id === 'ehub'}
    <!-- B1: the original's E-hub glyph (chrome_qj2sOwbncI.png, TYPE button 4) is FOUR SOLID dots in a
         diamond — top, left, right, bottom — joined by three links running top→left→right→bottom. The links
         closing the diamond at the top and the bottom are deliberately absent there, so they are absent here.
         The app drew three outlined circles with two links, which is a different figure. -->
    <svg viewBox="0 0 24 24" width={size} height={size} fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" aria-hidden="true">
      <path d="M10.6 5.4 6 10.4M6.9 12h10.2M17.4 13.6l-4.6 5"/>
      <circle cx="12" cy="4" r="2.3" fill="currentColor" stroke="none"/><circle cx="4.6" cy="12" r="2.3" fill="currentColor" stroke="none"/>
      <circle cx="19.4" cy="12" r="2.3" fill="currentColor" stroke="none"/><circle cx="12" cy="20" r="2.3" fill="currentColor" stroke="none"/>
    </svg>
  {:else}
    <svg viewBox="0 0 24 24" width={size} height={size} fill="currentColor" aria-hidden="true">
      <path d="M13.4 2 4.8 13.1h5.4L9.3 22l8.9-11.4h-5.5L13.4 2Z"/>
    </svg>
  {/if}
{/snippet}

<div class="z1">
  <!-- ── 1. SCENARIO — its own card, and nothing else in it. The radio list with its ⓘ per row is the whole
       block: what used to follow it inside this same shell (the type strip and the pager) now sits in the
       card below, where the sliders it steers are. `z1-scenario` still names this section, so anything that
       targets it keeps working; it just no longer contains the tablist. ──────────────────────────────── -->
  <section class="lux-panel z1-block" data-testid="z1-scenario">
    <h2 class="z1-heading">Scenario
      <!-- A queued scenario is ONE setting, so its mark sits on the block, not on each option. It carries an
           `id` for the same reason the per-slider marks do: the choice list points at it with
           `aria-describedby`, so entering the group reads "Scenario, gewijzigd". -->
      {#if pendingScenario !== null}
        <span class="z1-chg" id="chg-scenario" data-testid="z1-changed-scenario">{t('results.stale.changed')}</span>
      {/if}
    </h2>
    <!-- A2 (Auke, 26 Jul): the five ring-and-dot radios are now the header's connected square choice-list,
         stacked (layout="column") because the names are long. The ⓘ per scenario is NOT lost: it rides
         along in the `after` snippet, so it sits immediately right of its own segment, inside the same box
         — the original puts it in exactly that spot (chrome_qj2sOwbncI.png, left rail). -->
    <div class="z1-radios">
      <!-- LOCKED WHILE THE YEAR RUNS, exactly like every slider, checkbox and dropdown below
           (`disabled={busy}`). Without it the scenario radio was the ONE control still live during a run:
           the click landed, the radio moved, and `runYear`'s success path then emptied the whole queue —
           so an 11-second wait ended with the reader's scenario choice gone, no mark, no band, no message.
           A control that cannot be queued during a run must not look clickable during one. -->
      <SegmentedControl
        as="radio"
        layout="column"
        disabled={busy}
        ariaLabel={t('controls.scenarioGroup')}
        describedby={pendingScenario !== null ? 'chg-scenario' : undefined}
        value={catalog.scenario}
        onselect={(v) => onscenario?.(v)}
        options={catalog.scenarios.map((name) => ({ value: name, label: name }))}
        after={scenarioInfoBtn} />
    </div>
  </section>

  <!-- ── 2+3. The TYPE STRIP AND THE CONTEXT CARD — one unit, one shell ───────────────────────────────────
       `.z1-unit` is the whole lower block: a tinted card whose HEADER BAND is the four type buttons plus the
       "Pagina i/n" pager, and whose BODY is the blocky group name with that page's sliders. The tint and the
       type accent are set here, on the unit, so the band and the body wear the same colour of the same card;
       the body reads them back through inheritance.
       WHY THE STRIP IS NOT INSIDE THE PANEL IT CONTROLS: the tablist and the tabpanel are siblings on
       purpose. Moving the buttons visually onto the card must not make the tablist a descendant of the very
       element its `aria-controls="subj-panel"` points at — that reads to a screen reader as a control living
       inside its own target. Sibling markup, joined shell: both readings are true at once.
       The E-hub type fills the body slot with its own card content: same shell, same tint recipe, same blocky
       title, only the body differs (App hands it in as `ehubCard`). That is exactly what the original does —
       there is no floating e-hub panel there, and there is none here any more. -->
  <div class="z1-unit" data-type={ehubSelected ? 'ehub' : activeTab}>
    <!-- The header band. It carries no "TYPES" heading (Auke, 27 juli) and needs none: every button has its
         own word AND its own icon shape, the tablist keeps its aria-label, and the group name printed
         directly underneath names the block for everyone else. -->
    <div class="z1-unit-head">
      <div class="z1-types" role="tablist" aria-label={t('controls.typeAria')} use:rovingTabs data-testid="z1-types">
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
            <span class="z1-type-icon">{@render typeIcon(tab.id, 30)}</span>
            <span class="z1-type-label">{typeLabel(tab)}</span>
          </button>
        {/each}
        <!-- The original's fourth type — and since 26 Jul (Auke) a type like any other: choosing it fills the
             body below with the e-hub content, in the same slot where BEDRIJVEN's sliders appear. Measured
             against screenshots-anylogic\chrome_wmmQptXJqX.png, where the teal ENERGY HUB card sits directly
             under this row of four buttons. The strip stands OUTSIDE the two body branches, so it survives
             both of them — it is the only way back out of the e-hub, and a way out that disappears when you
             take it is not a way out. -->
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
          title={t(onehub ? 'controls.ehub.show' : 'controls.ehub.notWired')}
          onclick={() => onehub?.(true)}>
          <span class="z1-type-icon">{@render typeIcon('ehub', 30)}</span>
          <span class="z1-type-label">E-hub</span>
        </button>
      </div>

      <!-- gr_pageIndicator: arrow · "Pagina i/n" · arrow — hidden when the tab has one page (or none), and
           hidden for the E-hub, which pages nothing. In the original it sits between the TYPE buttons and the
           card; it still does, on the band that joins the two. -->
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
    </div>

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
          <span class="z1-card-icon">{@render typeIcon('ehub', 20)}</span>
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
          <span class="z1-card-icon">{@render typeIcon(activeTab, 20)}</span>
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
              <!-- `chgId` points the control at its own `gewijzigd` mark through `aria-describedby`; it is
                   undefined while the control is not queued, so nothing dangles. -->
              {@const chgId = def.id in pending ? `chg-${def.id}` : undefined}
              <div class="z1-ctl" class:is-changed={def.id in pending}>
                <div class="z1-ctl-main">
                  {#if def.kind === 'CHECKBOX'}
                    <Checkbox {def} bind:value={sliderValues[def.id]} {oninput} disabled={busy} describedby={chgId} />
                  {:else if def.kind === 'ENUM'}
                    <Dropdown {def} bind:value={sliderValues[def.id]} {oninput} disabled={busy} describedby={chgId} />
                  {:else}
                    <Slider {def} bind:value={sliderValues[def.id]} {oninput} disabled={busy} describedby={chgId} />
                  {/if}
                  {@render changedTag(def.id)}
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
</div>

<style>
  /* Z1's own look. Every value is a token; the four type colours are the ORIGINAL's, measured off the
     screenshots (lux-tokens.css "THE ORIGINAL APP'S OWN PALETTE"). Those measured hexes are light-theme
     values and do not flip with the theme, so the one place where that matters — the big tinted card —
     mixes them into --lux-surface in dark mode (see `.z1-unit` below). */
  .z1 { display: flex; flex-direction: column; gap: var(--lux-space-3); }

  .z1-block { padding: var(--lux-space-4); }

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

  /* ---- 2+3. The LOWER UNIT — one tinted card, header band on top of slider body ----
     The shell lives here, on the wrapper, and not on the body it used to live on, which is the whole point of
     the 29 juli change: the type buttons and the sliders they steer share one card, so the group name printed
     inside it titles the type strip as well. The tint and the accent are declared here for the same reason —
     both halves read them back by inheritance, so the band and the body can never drift apart. The four tints
     are the ORIGINAL's, measured off the screenshots; the e-hub's pale teal comes off chrome_wmmQptXJqX.png
     (--lux-type-ehub-card #bae5e1), the same tint the floating panel wore before it became a type. */
  .z1-unit {
    --z1-tint: var(--lux-type-electricity-card);
    --z1-accent: var(--lux-type-electricity);
    border: 1px solid var(--lux-border);
    border-radius: var(--lux-radius-lg);
    box-shadow: var(--lux-shadow-1);
    background: var(--z1-tint);
  }
  .z1-unit[data-type='warmte'] { --z1-tint: var(--lux-type-heat-card); --z1-accent: var(--lux-type-heat); }
  .z1-unit[data-type='mobility'] { --z1-tint: var(--lux-type-transport-card); --z1-accent: var(--lux-type-transport); }
  .z1-unit[data-type='ehub'] { --z1-tint: var(--lux-type-ehub-card); --z1-accent: var(--lux-type-ehub); }
  /* The measured card tints are LIGHT-theme pixels (plan §4: light first). In dark mode the same hue is
     mixed into the dark surface instead, so the card stays a card and every text token keeps working. */
  :global([data-theme='dark']) .z1-unit { background: color-mix(in srgb, var(--z1-tint) 18%, var(--lux-surface)); }

  /* The HEADER BAND: four type buttons in one row, icon over word, with the pager under them. It is the top
     of that tinted card, not a strip floating above it — square where it meets the body, rounded where it
     meets the shell, one hairline between the two. The tokens file says a box glued to a neighbour writes its
     own radius at the site (the joined edge has to stay straight), which is what the four-value radius below
     does: shell radius minus the shell's own 1px border on the two top corners, 0 on the two bottom ones.
     WHAT SEPARATES BAND FROM BODY IS THE HAIRLINE, not the tone. The surface mix only shades the band a
     little — measured composite on the electricity card, light #fefcef band against a #fdf8d6 body (1.02:1,
     barely a step) and dark #272319 against #362f16 (1.22:1). A reader who sees no colour at all still sees
     the rule, the four bordered buttons and the pager row, which is the whole structure. */
  .z1-unit-head {
    padding: var(--lux-space-2);
    border-bottom: 1px solid var(--lux-border);
    border-radius: calc(var(--lux-radius-lg) - 1px) calc(var(--lux-radius-lg) - 1px) 0 0;
    background: color-mix(in srgb, var(--lux-surface) 62%, transparent);
  }
  /* The four buttons share the rail's width, so every pixel between them is a pixel off the longest word.
     Measured on the shipped left rail: 336px rail minus the dock's 4px inner padding = 332px of panel, minus
     the unit's 2px of border and the band's 16px of padding = 314px, minus three 6px gaps = 74px per button,
     minus each button's 2px of border and 8px of padding = 64px of text width. What has to fit in it is
     "Elektriciteit" in the SELECTED state (weight 800, the widest it ever gets). */
  .z1-types { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: var(--lux-space-1_5); }
  .z1-type {
    display: flex; flex-direction: column; align-items: center; justify-content: flex-start;
    gap: var(--lux-space-1_5);
    min-height: 66px; padding: var(--lux-space-2) var(--lux-space-1);
    border: 1px solid var(--lux-border); border-radius: var(--lux-radius-md);
    background: var(--lux-surface); color: var(--lux-text);
    /* Issue #14 remark 5 (Peter: "de tekst is te groot, Elektriciteit past net niet"). It did not fit, and
       the measurement says why: Source Sans 3 sets "Elektriciteit" at 63.44px at 12px/800, in a text box that
       was 63.5px wide — 0.06px of room, which is why `overflow-wrap: anywhere` (now gone) broke the word in
       half instead. One step down the scale it measures 58.15px at 800 and 55.05px at 600, in the 64px box
       above: 5.9px of room in the worst case, so it sets on one line in either state. This is the ONE place
       in the app below the 12px floor lux-tokens.css sets for text; it is written as a step off that token,
       not as a loose number, and it buys the room the bigger icon above it wants. */
    font: 600 calc(var(--lux-text-xs) - 1px)/1.15 var(--lux-font-body);
    cursor: pointer;
    transition: border-color var(--lux-transition), background var(--lux-transition);
  }
  .z1-type:hover { border-color: var(--lux-accent-border); }
  .z1-type[aria-disabled='true'] { opacity: 0.55; }
  /* Issue #14 remark 4 (Peter: the pictures are too small and less handsome than the original's; Auke:
     "100% eens"). 19px in a 20px box became 30px in a 30px box — the same paths on the same viewBox, drawn
     bigger. The icon shape is also one of the cues that carry the selected state when the colour is gone, so a
     bigger one is a stronger cue and not only a prettier one. The row barely grows: 30 + 6 + a 12.65px line +
     16px of padding + 2px of border measures 66.6px against the 66px floor the button already had. */
  .z1-type-icon { display: grid; place-items: center; height: 30px; }
  /* nowrap, not `overflow-wrap: anywhere`: a word that does not fit must be made to fit, never chopped. */
  .z1-type-label { text-align: center; white-space: nowrap; hyphens: none; }

  /* Inactive: the icon already carries the type's own colour, so the row reads as four different things
     before anything is selected — the original does the same. */
  .z1-type[data-type='electricity'] .z1-type-icon { color: var(--lux-type-electricity); }
  .z1-type[data-type='warmte'] .z1-type-icon { color: var(--lux-type-heat); }
  .z1-type[data-type='mobility'] .z1-type-icon { color: var(--lux-type-transport); }
  .z1-type[data-type='ehub'] .z1-type-icon { color: var(--lux-accent); }

  /* Active: fill + 2px border + weight 800 + its own word + its own icon shape — four of those five still
     stand when the hue is gone. The padding gives back exactly the pixel the second border takes, in both
     directions, so the label's box is 64px wide selected and unselected alike and the row does not twitch as
     you click through the four. */
  .z1-type[aria-selected='true'] {
    border-width: 2px; padding: calc(var(--lux-space-2) - 1px) calc(var(--lux-space-1) - 1px);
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

  /* ---- 3. The BODY of the unit: the blocky group name, then the sliders. It has no shell of its own any
     more — the shell, the tint and the shadow belong to `.z1-unit` above, so that the type strip and these
     sliders are visibly one card and the group name titles both. Only the padding stays here, because the
     header band's padding is tighter than the body's. */
  .z1-card { padding: var(--lux-space-4); }

  .z1-card-title {
    display: flex; align-items: center; gap: var(--lux-space-2);
    margin: 0 0 var(--lux-space-4);
    font: 400 var(--lux-text-lg)/1.1 var(--lux-font-display);
    letter-spacing: 0.04em; text-transform: uppercase; color: var(--lux-text);
  }
  .z1-card-icon { display: grid; place-items: center; color: var(--lux-text); }

  /* Issue #14 remark 6, the half of it that is this file (Auke, in the same breath as the teal slider
     percentages: "de schuifjes mogen dichter op elkaar"). One step down the spacing scale, 24px -> 16px; the
     sliders themselves are another file and were not touched. */
  .z1-card-body { display: flex; flex-direction: column; gap: var(--lux-space-4); }
  .z1-card-body.is-busy { opacity: 0.6; }

  /* One control row = the control itself plus the original's ⓘ. The primitives (Slider / Checkbox /
     Dropdown) are shared and frozen for this unit, so the ⓘ sits beside the row instead of inside the
     label; moving it next to the label is a request in the integration note. */
  .z1-ctl { display: flex; align-items: flex-start; gap: var(--lux-space-1_5); }
  .z1-ctl-main { flex: 1; min-width: 0; }
  .z1-ctl-info { flex: none; padding-top: 2px; }

  /* ── A-47: the mark on a control that is waiting for the next run ────────────────────────────────────
     Same recipe as the company screen's `.chg` (CompanyPanel.svelte), so the two screens mark a queued
     control identically: a dashed box with the WORD in it. Colour carries nothing here — the box shape and
     the word both survive greyscale, which is the standing rule (Auke is colourblind). */
  .z1-chg {
    display: inline-block;
    margin-left: var(--lux-space-1_5);
    padding: 0 var(--lux-space-1);
    border: 1px dashed var(--lux-border-strong);
    border-radius: var(--lux-radius-sm);
    font: 700 var(--lux-text-xs)/1.5 var(--lux-font-body);
    letter-spacing: normal;
    text-transform: none;
    color: var(--lux-text-muted);
    vertical-align: middle;
  }

  /* The original's sub-heading inside a page ("Regionaal niveau", "Lokaal niveau - Individuele assets
     toevoegen"). The card body is a 16 px-gap flex column, so the heading is pulled half a gap down to sit
     with the block it names instead of floating between two of them; the pull follows the gap, which is why
     it moved with it when the rows came closer together. */
  .z1-section {
    margin-bottom: calc(-1 * var(--lux-space-2));
    font: 700 var(--lux-text-sm)/1.3 var(--lux-font-body);
    color: var(--lux-text);
  }
  /* A screen the original has and we do not build yet, named, in the right place in the click chain. */
  .z1-gap {
    padding: var(--lux-space-4);
    border: 1px dashed var(--lux-border-strong); border-radius: var(--lux-radius-md);
    background: color-mix(in srgb, var(--lux-surface) 55%, transparent);
    font-size: var(--lux-text-sm); font-weight: 600; line-height: 1.4; color: var(--lux-text-muted);
  }
  .z1-gap-detail { margin-top: var(--lux-space-2); font-weight: 400; font-size: var(--lux-text-xs); color: var(--lux-text-faint); }
</style>
