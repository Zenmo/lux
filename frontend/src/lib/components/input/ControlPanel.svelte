<script>
  // ── Z1 — the LEFT COLUMN: three stacked blocks — a SCENARIO radio list (each row with an info
  // button), four TYPE buttons (Electricity / Heat / Transport / E-hub) with a page pager below them,
  // and a tinted CONTEXT CARD whose body is that page's sliders. Scenario and type share one panel
  // card with a hairline rule between them.
  //
  // Data comes entirely from GET /catalog (tab → group → slider); paging wraps at both ends.
  //
  // Colour is never the only cue: the selected scenario has a filled dot AND a bold label; the active
  // type button has a fill AND a border AND bold text AND its own icon shape. Everything must still
  // read in greyscale.
  import Slider from './Slider.svelte'
  import Checkbox from '../common/Checkbox.svelte'
  import Dropdown from '../common/Dropdown.svelte'
  import InfoPopover from '../common/InfoPopover.svelte'
  import SegmentedControl from '../common/SegmentedControl.svelte'
  import TypeIcon from '../common/TypeIcon.svelte'   // #155: the scope line's e-hub glyph
  import TypeTabs from '../common/TypeTabs.svelte'
  import TypeCard from '../common/TypeCard.svelte'
  import PagerControl from '../common/PagerControl.svelte'
  import { untrack } from 'svelte'
  import { t, tf } from '../../i18n/labels'
  import { registerScenarioSource } from '../../scenarioSlots.svelte'

  let {
    catalog,
    sliderValues = $bindable(),
    oninput,
    onscenario,
    busy = false,
    stagedScenario = null, // picked but not calculated yet: the list shows it, the model has not run it
    // E-hub is a TYPE like the other three: choosing it fills the context card with e-hub content
    // instead of opening a separate panel. `onehub(on)` tells App the type was picked (true) or left
    // (false); App owns the e-hub state and hands the card body back in via the `ehubCard` snippet, so
    // this component never touches e-hub state directly. Optional: without the prop the button still
    // renders, just disabled.
    onehub = undefined,
    /** Is the E-hub the chosen type right now? App owns this (ehubState.open); no second copy lives here. */
    ehubOpen = false,
    /** The e-hub card BODY, rendered by App inside this component's context-card slot. */
    oncommit = undefined,   // fires when a slider knob is RELEASED (App applies it to the engine)
    ehubCard = undefined,
    /** Blocky card title for the e-hub slot; App varies it with the hub's phase. */
    ehubTitle = 'ENERGY HUB',
    // #155 — THE ENERGY HUB'S OWN SLIDERS. Once a hub stands, picking another type shows a second set of
    // sliders that acts only on that hub. "Identical" is literal: `hubCatalog` is the same document from the
    // same builder over the hub's members (SliderScope on the engine side), so this component draws no second
    // screen — it draws the same screen from a different catalog, exactly as the source initialises one
    // `UI_Tabs` agent twice with two different connection collections. Which groups it contains is the
    // ENGINE's answer, not this component's: a hub with no houses is served no household groups.
    /** The standing hub's catalog, or null. */
    hubCatalog = null,
    /** Its slider values. Its own object, so the model's standings stay where they were. */
    hubSliderValues = $bindable({}),
    /** Does a hub stand AND is a slider type chosen (i.e. not the E-hub card itself)? */
    hubSliders = false,
    /** How many connections that hub holds — the card says it in words. */
    hubMemberCount = 0,
    onaddcustomgc = undefined,
    onremovecustomgc = undefined,
    onremoveallcustomgc = undefined,
    customGcAssets = [],
    customGcSettings = null,
    customGcDrawing = null,
    oncustomgccommit = undefined,
  } = $props()

  /**
   * Which catalog this panel draws. One instance, two sources: SWAPPING the catalog rather than mounting a
   * second panel keeps `activeTab` and `pageIndex` alive — click Warmte and you get Warmte, not tab one again.
   */
  const shown = $derived(hubSliders && hubCatalog ? hubCatalog : catalog)
  /** Is this panel drawing the hub's sliders right now? (Only once its catalog has actually arrived.) */
  const onHub = $derived(!!(hubSliders && hubCatalog))

  const drawingKind = $derived(customGcDrawing?.mode === 'ADD' ? customGcDrawing.kind : null)

  // The contracted capacity only does anything while curtailment is on — it is the ceiling the curtailment
  // management feeds back to — so the row is shown only then, per kind.
  const CURTAILMENT_GATED = {
    customGCSolarfarmContractedCapacity_kW: 'customGCSolarfarmCurtailment',
    customGCWindfarmContractedCapacity_MW: 'customGCWindfarmCurtailment',
  }
  const customGcControlShown = (def) => {
    const toggle = CURTAILMENT_GATED[def.id]
    return !toggle || !!customGcValues[toggle]
  }

  let customGcValues = $state({})
  $effect(() => {
    if (!customGcSettings) return
    const next = {}
    for (const def of customGcSettings.controls ?? []) next[def.id] = def.value
    customGcValues = next
  })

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
  // The catalog labels the third tab "Mobiliteit"; the UI calls it "Transport" instead — overridden here in
  // the view, catalog label kept as fallback.
  const TYPE_LABEL_KEY = { electricity: 'controls.type.electricity', warmte: 'controls.type.heat', mobility: 'controls.type.transport' }
  const typeLabel = (tab) => (TYPE_LABEL_KEY[tab.id] ? t(TYPE_LABEL_KEY[tab.id]) : tab.label)
  // What TypeTabs draws: the catalog's own tabs, then the E-hub, whose id is not a catalog tab at all.
  // A tab's id IS its look here — 'electricity' | 'warmte' | 'mobility' — so `type` and `id` coincide.
  const typeTabs = $derived([
    // `shown`, not `catalog`: with a hub standing this row offers the tabs the HUB is served, which can be
    // fewer than the model's (a hub of companies gets no household groups at all) — #155.
    ...(shown.tabs ?? []).map((tab) => ({ id: tab.id, type: tab.id, label: typeLabel(tab) })),
    { id: 'ehub', type: 'ehub', label: 'E-hub', disabled: !onehub, testid: 'z1-type-ehub',
      title: t(onehub ? 'controls.ehub.show' : 'controls.ehub.notWired'),
      // #155: a hub stands but you are looking at another type — the dot says the sliders beside it act on it.
      marked: hubSliders },
  ])
  const activeType = $derived(ehubSelected ? 'ehub' : activeTab)
  /** One click router for the row: the E-hub is App's to open, the other three are a page change here. */
  function pickTypeTab(id) {
    if (id === 'ehub') onehub?.(true)
    else pickType(id)
  }

  // --- Page system -------------------------------------------------------------------------------
  // Sliders are split into PAGES per tab (one page per catalog group, in catalog order), with a
  // "prev · i/n · next" pager that wraps and hides itself when a tab has one page or none.
  //
  // A page the app doesn't have real data for yet renders as a placeholder rather than being hidden or
  // faked. `PLACEHOLDER_PAGES` below is keyed by group id, so the day the catalog actually serves that
  // group, the real page takes its place automatically.
  const PLACEHOLDER_PAGES = {
    mobility: [{
      id: 'mob_companies2',
      // Label matches the engine's own name for this group, so the header won't rename itself once
      // the group starts being served.
      get label() { return t('controls.page.companiesVehicleMix') },
      get placeholder() { return t('controls.page.companiesVehicleMix.placeholder') },
      get detail() { return t('controls.page.companiesVehicleMix.detail') },
    }],
  }
  // Sub-headings shown above a run of sliders inside a page; presentation-only, keyed by group id. A
  // heading only labels controls that are already served — it never implies a control that isn't there.
  const PAGE_SECTION_TITLE = {
    get el_collective() { return t('controls.section.regional') },
  }
  // Sliders that start a new visual block within a page (extra spacing before them, no heading) — so a
  // page mixing two slider groups reads as two groups instead of one long list.
  const BLOCK_STARTS_AT_SLIDER = new Set(['company_vans_electric_pct'])
  const LOCAL_SECTION_PAGE = 'el_collective'

  const CUSTOM_GC_TAB = 'electricity'
  const CUSTOM_GC_PAGE_TITLE = {
    SOLARFARM: () => t('customgc.page.SOLARFARM'),
    WINDFARM: () => t('customgc.page.WINDFARM'),
    BATTERY: () => t('customgc.page.BATTERY'),
  }
  const customGcPage = $derived(
    customGcSettings && current?.id === CUSTOM_GC_TAB
      ? {
        id: `customgc:${customGcSettings.id}`,
        label: (CUSTOM_GC_PAGE_TITLE[customGcSettings.kind] ?? (() => customGcSettings.name))(),
        custom: customGcSettings,
      }
      : null)

  let pageIndex = $state(0)
  const pages = $derived.by(() => {
    const real = current?.groups ?? []
    const extra = real.length === 0
      ? []
      : (PLACEHOLDER_PAGES[current?.id] ?? []).filter((p) => !real.some((g) => g.id === p.id))
    const base = extra.length ? [...real, ...extra] : real
    return customGcPage ? [...base, customGcPage] : base
  })
  const page = $derived(pages[Math.min(pageIndex, pages.length - 1)])
  const pageNumber = $derived(pages.length ? Math.min(pageIndex, pages.length - 1) + 1 : 0)
  function nextPage() { if (pages.length) pageIndex = (Math.min(pageIndex, pages.length - 1) + 1) % pages.length }
  function previousPage() { if (pages.length) pageIndex = (Math.min(pageIndex, pages.length - 1) - 1 + pages.length) % pages.length }

  // Picking a self-drawn asset on the map opens ITS page, wherever the rail happens to be: the settings
  // group lives on the electricity tab, so bring the rail there first — leaving the hub type if that is
  // what is showing. The jump to the page itself is the effect below, which can only run once `pages`
  // has been recomputed for the new tab; hence two effects rather than one.
  let switchedTabForCustomGcId = $state(null)
  $effect(() => {
    const id = customGcSettings?.id ?? null
    if (id === switchedTabForCustomGcId) return
    switchedTabForCustomGcId = id
    if (!id) return
    if (!catalog.tabs?.some((tab) => tab.id === CUSTOM_GC_TAB)) return
    if (ehubSelected) onehub?.(false)
    if (untrack(() => activeTab) !== CUSTOM_GC_TAB) {
      activeTab = CUSTOM_GC_TAB
      pageIndex = 0
    }
  })

  let pageIndexBeforeCustomGc = $state(null)
  let shownCustomGcPageId = $state(null)
  $effect(() => {
    const id = customGcPage?.id ?? null
    const lastIndex = Math.max(0, pages.length - 1)
    if (id === shownCustomGcPageId) return
    if (id) {
      if (shownCustomGcPageId === null) pageIndexBeforeCustomGc = untrack(() => pageIndex)
      shownCustomGcPageId = id
      pageIndex = lastIndex
    } else {
      const back = pageIndexBeforeCustomGc
      shownCustomGcPageId = null
      pageIndexBeforeCustomGc = null
      if (back !== null && untrack(() => pageIndex) > lastIndex) pageIndex = Math.min(back, lastIndex)
    }
  })

  // Registers this component as the read/write source for the on-device scenario slots (UI lives in
  // the e-hub card, storage in scenarioSlots.svelte.ts) — this is the only component holding both
  // `sliderValues` and `oninput`, so no other component reaches into slider state directly.
  //
  // Only this component knows which ids the engine currently serves and their ranges, so loading a
  // saved slot accepts, skips (missing) or skips (out of range) each value here — never clamps
  // silently. Values are written one `oninput` call at a time; App debounces them into a single
  // POST /values.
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
  /** Text for the Custom scenario's info popover (previously shown as a note under the scenario list).
      Kept as three joined string-table rows rather than raw HTML, since bolding "Custom" would mean
      injecting markup into a translated string. */
  const customNote = () => `${t('controls.customNote.a')}${t('controls.custom')}${t('controls.customNote.b')}`
  /** Scenario help: the remake's dynamic `scenario1..6` slots. Absent today ⇒ the honest placeholder — except
      for Custom, which gets the note above instead. Precedence is unchanged: a text the ENGINE serves for this
      slot still wins over both fallbacks (`??` on the served value, exactly as before). */
  function scenarioInfo(name, i) {
    const fallback = isCustomScenario(name) ? customNote() : tf('controls.info.scenario', { name })
    return infoOf(infoTexts[`scenario${i + 1}`] ?? fallback)
  }
  function sliderInfo(def) {
    // A disabled slider's own `disabledReason` (why it's shown but inert) takes priority over the
    // generic help text — that's the question a locked control actually raises.
    if (def.disabled && def.disabledReason) return infoOf(def.disabledReason)
    return infoOf((def.infoKey ? infoTexts[def.infoKey] : null) ?? tf('controls.info.slider', { name: def.label }))
  }
</script>

<!-- The ⓘ that belongs to one scenario segment. Passed to SegmentedControl as its `after` snippet, so the
     button lands beside its own segment and keeps working exactly as before (same InfoPopover, same text). -->
{#snippet scenarioInfoBtn(opt)}
  <InfoPopover title={opt.label} info={scenarioInfo(opt.label, catalog.scenarios.indexOf(opt.value))} />
{/snippet}

<div class="z1">
  <!-- Scenario radio list and the four type buttons share one panel card, with a hairline rule between
       them. Both data-testids are kept: `z1-scenario` on the card, `z1-types` on the tablist div. -->
  <section class="lux-panel z1-block" data-testid="z1-scenario">
    <h2 class="z1-heading">Scenario</h2>
    <!-- Long scenario names, so the choice list stacks vertically; each row's info button rides along
         in the `after` snippet so it stays inside the same box as its segment. -->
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

    <!-- Four type buttons, then the page pager. Dropping the "TYPES" heading loses nothing: each
         button still carries its own word and icon shape, and the tablist keeps its aria-label.
         The row itself is TypeTabs, which the Bedrijfsportaal draws too — one component, one look. -->
    <div class="z1-typerow">
      <TypeTabs tabs={typeTabs} active={activeType} ariaLabel={t('controls.typeAria')}
                idPrefix="subj-tab" controls="subj-panel" testid="z1-types" onpick={pickTypeTab} />
    </div>

    <!-- Pager: arrow · "Page i/n" · arrow — hidden when the tab has one page or none. Sits between the
         type buttons and the card. -->
    {#if !ehubSelected && pages.length > 1}
      <PagerControl page={pageNumber} total={pages.length} onprevious={previousPage} onnext={nextPage}
          previousLabel={t('controls.page.previous')} nextLabel={t('controls.page.next')} prefix={t('controls.page.prefix')} />
    {/if}
  </section>

  <!-- The CONTEXT CARD: tinted by the active type, blocky title, then that page's sliders. E-hub fills
       the same shell with its own body (passed in as `ehubCard`) instead of a separate floating panel. -->
  {#if ehubSelected && ehubCard}
    <TypeCard id="subj-panel" labelledBy="subj-tab-ehub" type="ehub" page="ehub"
              title={ehubTitle} testid="z1-card-ehub" {busy}>
      {@render ehubCard()}
    </TypeCard>
  {:else if current && page}
    <TypeCard id="subj-panel" labelledBy={`subj-tab-${activeTab}`} type={activeTab} page={page.id}
              title={page.label} tight {busy} scope={onHub ? 'ehub' : 'model'}>
        <!-- #155: A HUB SLIDER MUST NEVER PASS FOR A MODEL SLIDER. They look identical — that is the point —
             so the card says in words whose they are, with the count. The E-hub glyph sits beside it, the
             same shape as on the type button, so it reads without colour too. -->
        {#if onHub}
          <p class="z1-scope" data-testid="z1-hub-scope">
            <span class="z1-scope-icon"><TypeIcon id="ehub" /></span>
            <span>{tf('controls.scope.ehub', { n: hubMemberCount })}</span>
          </p>
        {/if}
        <!-- #155: the hub stands but its catalog is still in flight. Falling back to the model sliders would
             be the worst of both: they look identical and act on the whole area. One honest line instead. -->
        {#if hubSliders && !hubCatalog}
          <div class="z1-gap" data-testid="z1-hub-loading"><p>{t('controls.scope.ehubLoading')}</p></div>
        {:else if page.custom}
          <dl class="z1-readouts" data-testid="customgc-readouts">
            <div class="z1-readout">
              <dt>{t('customgc.readout.name')}</dt>
              <dd>{page.custom.name}</dd>
            </div>
            {#if page.custom.readouts?.area_ha !== undefined}
              <div class="z1-readout">
                <dt>{t('customgc.readout.area')}</dt>
                <dd>{(Math.round(page.custom.readouts.area_ha * 10) / 10).toLocaleString('nl-NL')} ha</dd>
              </div>
            {/if}
            {#if page.custom.readouts?.installedCapacity_kW !== undefined}
              <div class="z1-readout">
                <dt>{t('customgc.readout.installed')}</dt>
                <dd>{Math.round(page.custom.readouts.installedCapacity_kW).toLocaleString('nl-NL')} kW</dd>
              </div>
            {/if}
          </dl>
          {#each page.custom.controls ?? [] as def (def.id)}
            {#if customGcControlShown(def)}
            <div class="z1-ctl">
              <div class="z1-ctl-main">
                {#if def.kind === 'CHECKBOX'}
                  <Checkbox {def} bind:value={customGcValues[def.id]} oninput={oncustomgccommit} disabled={busy} />
                {:else if def.kind === 'ENUM'}
                  <Dropdown {def} bind:value={customGcValues[def.id]} oninput={oncustomgccommit} disabled={busy} />
                {:else}
                  <Slider {def} bind:value={customGcValues[def.id]} oncommit={oncustomgccommit} disabled={busy} />
                {/if}
              </div>
            </div>
            {/if}
          {/each}
        {:else if page.placeholder}
          <div class="z1-gap" data-testid="z1-placeholder" data-gap-for={page.id}>
            <p>{page.placeholder}</p>
            {#if page.detail}<p class="z1-gap-detail">{page.detail}</p>{/if}
          </div>
        {:else}
          <!-- Sub-heading above the served controls, when this page has one. -->
          {#if PAGE_SECTION_TITLE[page.id]}
            <p class="z1-section" data-testid="z1-section">{PAGE_SECTION_TITLE[page.id]}</p>
          {/if}
          {#each page.sliders ?? [] as def (def.id)}
            <div class="z1-ctl" class:starts-block={BLOCK_STARTS_AT_SLIDER.has(def.id)}>
              <div class="z1-ctl-main">
                <!-- A control the engine marks `disabled` is shown but inert — enabling it would have no
                     effect (or would corrupt model state). The reason lives in its info popover. -->
                <!-- #155: the same three primitives, only reading a different values object once the hub's
                     sliders are on screen. The branches are written out rather than folded into one
                     expression because `bind:` needs a real assignable place — a ternary is not one. -->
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

          {#if page.id === LOCAL_SECTION_PAGE && onaddcustomgc}
            <p class="z1-section" data-testid="z1-section">{t('controls.section.local')}</p>
            <div class="z1-local" role="group" aria-label={t('customgc.add.aria')} data-testid="customgc-buttons">
              <button type="button" class="z1-local-btn" class:is-active={drawingKind === 'SOLARFARM'} data-kind="SOLARFARM"
                      aria-pressed={drawingKind === 'SOLARFARM'} disabled={busy}
                      data-testid="customgc-add-solarfarm" onclick={() => onaddcustomgc('SOLARFARM')}>
                <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.8"
                     stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                  <path d="M3 17h18l-2.4-9H5.4L3 17ZM9.3 8 8 17M14.7 8 16 17M4.2 12.5h15.6"/>
                </svg>
                <span>{t('customgc.add.solarpark')}</span>
              </button>
              <button type="button" class="z1-local-btn" class:is-active={drawingKind === 'WINDFARM'} data-kind="WINDFARM"
                      aria-pressed={drawingKind === 'WINDFARM'} disabled={busy}
                      data-testid="customgc-add-windfarm" onclick={() => onaddcustomgc('WINDFARM')}>
                <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.8"
                     stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                  <path d="M12 12V21M12 12 5.5 9M12 12l6-4.5M12 12l1.6 7"/><circle cx="12" cy="12" r="1.6"/>
                </svg>
                <span>{t('customgc.add.windpark')}</span>
              </button>
              <button type="button" class="z1-local-btn" class:is-active={drawingKind === 'BATTERY'} data-kind="BATTERY"
                      aria-pressed={drawingKind === 'BATTERY'} disabled={busy}
                      data-testid="customgc-add-battery" onclick={() => onaddcustomgc('BATTERY')}>
                <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.8"
                     stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                  <rect x="3" y="8" width="15" height="9" rx="1.6"/><path d="M21 11v3M7 11v3M11 11v3"/>
                </svg>
                <span>{t('customgc.add.battery')}</span>
              </button>
            </div>
            {#if customGcAssets.length > 0}
              <div class="z1-local z1-local--danger" data-testid="customgc-delete-buttons">
                <button type="button" class="z1-local-btn is-danger" disabled={busy}
                        data-testid="customgc-delete" onclick={() => onremovecustomgc?.()}>
                  <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.8"
                       stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                    <path d="M3 6h18M8 6V4h8v2M6 6l1 14h10l1-14"/>
                  </svg>
                  <span>{t('customgc.delete')}</span>
                </button>
                <button type="button" class="z1-local-btn is-danger" disabled={busy}
                        data-testid="customgc-delete-all" onclick={() => onremoveallcustomgc?.()}>
                  <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.8"
                       stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                    <path d="M3 6h18M8 6V4h8v2M6 6l1 14h10l1-14M10 11v6M14 11v6"/>
                  </svg>
                  <span>{t('customgc.deleteAll')}</span>
                </button>
              </div>
            {/if}
          {/if}
        {/if}
    </TypeCard>
  {/if}
</div>

<style>
  /* All values are tokens. The four type colours are fixed light-theme hexes (lux-tokens.css), so the
     tinted context card mixes them into --lux-surface for dark mode instead of using them directly. */
  .z1 { display: flex; flex-direction: column; gap: var(--lux-space-3); }

  .z1-block { padding: var(--lux-space-4); }

  /* #155 — the line that says WHOSE sliders this card is showing. Only while a hub stands; accent border and
     accent ink, so it reads as a statement rather than as another sub-heading. */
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
  .z1-scope-icon :global(svg) { width: 14px; height: 14px; }
  /* (The #155 "a hub is standing" marker moved to TypeTabs with the buttons it hangs on.) */

  /* ResultsPanel's `.charthead__title` intentionally copies these five values — keep them in sync. */
  .z1-heading {
    margin: 0 0 var(--lux-space-3);
    font: 400 var(--lux-text-lg)/1.1 var(--lux-font-display);
    letter-spacing: 0.05em;
    text-transform: uppercase;
    color: var(--lux-accent);
  }

  /* SCENARIO — SegmentedControl (layout="column"); its ring-and-dot radio styling is shared by every
     choice list in the app. */
  .z1-radios { display: flex; flex-direction: column; }

  /* TYPES — the row of four is TypeTabs (components/common/TypeTabs.svelte), shared with the
     Bedrijfsportaal; what stays here is only where it sits. It shares a panel with the scenario list
     above, so a hairline rule plus matching space-4 gaps keep the two from reading as one
     undifferentiated block. The tinted context card below it is TypeCard, for the same reason. */
  .z1-typerow {
    margin-top: var(--lux-space-4);
    padding-top: var(--lux-space-4);
    border-top: 1px solid var(--lux-border);
  }
  /* One control row = the control plus its info button, placed beside the row rather than inside the
     control's own label. */
  .z1-ctl { display: flex; align-items: flex-start; gap: var(--lux-space-1_5); }
  /* A row that opens a new block inside the page: extra margin on top of the body's own gap, so the
     break between two groups of sliders reads wider than the space between two rows of one group. */
  .z1-ctl.starts-block { margin-top: var(--lux-space-3); }
  .z1-ctl-main { flex: 1; min-width: 0; }
  .z1-ctl-info { flex: none; padding-top: 2px; }

  /* Sub-heading inside a page. Pulled up by half the body's gap so it hugs the block of sliders it
     names instead of floating evenly between two blocks. */
  .z1-section {
    margin-bottom: calc(-1 * var(--lux-space-2));
    font: 700 var(--lux-text-sm)/1.3 var(--lux-font-body);
    color: var(--lux-text);
  }

  .z1-local {
    display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: var(--lux-space-2);
  }
  .z1-local--danger {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    margin-top: var(--lux-space-2);
    padding-top: var(--lux-space-2);
    border-top: 1px solid var(--lux-border);
  }
  /* Same shell as the four type buttons above, so the rail reads as one family: surface fill, one-pixel
     border, the type's colour carried by the icon. Picking one fills it like the selected Elektriciteit
     button — these draw onto the electricity tab, so they borrow its yellow — and it returns to the plain
     shell when the drawing ends. Fill, 2px border and weight 800 travel together, so the active button is
     never signalled by colour alone. */
  .z1-local-btn {
    display: flex; flex-direction: column; align-items: center; gap: var(--lux-space-1);
    padding: var(--lux-space-2) var(--lux-space-1);
    border: 1px solid var(--lux-border); border-radius: var(--lux-radius-sm);
    background: var(--lux-surface);
    font: 600 var(--lux-text-xs)/1.2 var(--lux-font-body); color: var(--lux-text);
    text-align: center; cursor: pointer;
    transition: border-color var(--lux-transition), background var(--lux-transition);
  }
  .z1-local-btn:hover:not(:disabled) { border-color: var(--lux-accent-border); }
  .z1-local-btn.is-active {
    border-width: 2px; padding: calc(var(--lux-space-2) - 1px) calc(var(--lux-space-1) - 1px);
    border-color: var(--lux-type-electricity); background: var(--lux-type-electricity);
    font-weight: 800; color: var(--lux-type-ink);
  }
  .z1-local-btn:disabled { opacity: 0.45; cursor: not-allowed; }
  .z1-local-btn.is-danger {
    border-color: color-mix(in srgb, var(--lux-danger-fg) 55%, transparent);
    background: var(--lux-danger-bg);
    color: var(--lux-danger-fg);
  }
  .z1-local-btn.is-danger:hover:not(:disabled) {
    filter: none;
    background: color-mix(in srgb, var(--lux-danger-fg) 18%, var(--lux-danger-bg));
  }

  .z1-readouts { display: flex; flex-direction: column; gap: var(--lux-space-1); margin: 0; }
  .z1-readout { display: flex; align-items: baseline; justify-content: space-between; gap: var(--lux-space-2); }
  .z1-readout dt { font-size: var(--lux-text-xs); color: var(--lux-text-muted); }
  .z1-readout dd { margin: 0; font: 700 var(--lux-text-sm)/1.2 var(--lux-font-body); color: var(--lux-text); }

  /* A page/section the app doesn't build yet, shown honestly in place rather than hidden. */
  .z1-gap {
    padding: var(--lux-space-4);
    border: 1px dashed var(--lux-border-strong); border-radius: var(--lux-radius-md);
    background: color-mix(in srgb, var(--lux-surface) 55%, transparent);
    font-size: var(--lux-text-sm); font-weight: 600; line-height: 1.4; color: var(--lux-text-muted);
  }
  .z1-gap-detail { margin-top: var(--lux-space-2); font-weight: 400; font-size: var(--lux-text-xs); color: var(--lux-text-faint); }
</style>