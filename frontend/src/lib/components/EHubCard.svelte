<script lang="ts">
  // Z5 — the E-HUB CONTENT, as the CONTEXT CARD of the left column.
  //
  // WHERE THIS CAME FROM (Auke, 26 Jul): until tonight this content was a FLOATING panel over the map
  // (EHubPanel.svelte, mounted from App.svelte). The original AnyLogic app does not float it: it puts the
  // teal ENERGY HUB card in the LEFT COLUMN, directly under the four TYPE buttons — the very slot where
  // BEDRIJVEN's sliders appear when Elektriciteit is the chosen type. Measured on the capture the atlas
  // lists as row 11, screenshots-anylogic\chrome_wmmQptXJqX.png: E-hub type active, and the card sits under
  // the TYPES row at the same x and the same width as the scenario block above it.
  // So this component is now the BODY of ControlPanel's context card. It draws no header and no ✕: the card
  // shell around it (ControlPanel `.z1-card`) draws the blocky "ENERGY HUB" title with the E-hub icon, the
  // same way every other type's card does, and you leave the hub by picking another type.
  //
  // WHAT STAYED OVER THE MAP, and why: the EHUB SELECTIE state. The original keeps the card in the left
  // column (dimmed) and puts the selection banner across the top of the map — atlas row 12,
  // screenshots-anylogic\chrome_O9iu5k57BT.png. That banner is EHubSelectionBanner.svelte. The dimming is
  // already there: App.svelte draws the filter blocker over this whole rail while phase === 'SELECTING'.
  //
  // Panel order is the source's own top-to-bottom (REMAKE_SPEC - tabMobility + tabEHub §gr_hubSliders):
  //   1  button_startEHub                    "Start een energiehub" / "Groepeer bedrijven, verken GTO's …"
  //   2  gr_scenarioLoadingButton            "Scenario laden" / "Laad een opgeslagen scenario in"
  //   3  txt_capacitySharing                 "Capaciteitsdeling"   (+ share icon, as im_capacitySharing)
  //   4  gr_ATObutton   ├ gr_energieHubButton               "Voeg non-firm ATO toe"
  //                     └ gr_removeCapacitySharingContracts "Verwijder alles"  (hidden until a contract exists)
  // ACTIVE order follows §3.2's visual order: reconfigure/exit → save/load panel → gr_ehubMembers.
  //
  // Every row is rendered from `EHUB_CONTROLS` in lib/ehub.svelte.ts — no control id appears in this markup's
  // logic, so a row that becomes servable flips one field in the registry (issue #5). Rows whose stack does not
  // exist are shown DISABLED with the reason on screen, the deviation G4-② and G4-③ established. Every honesty
  // text is unchanged from the floating panel: same keys, same words, same place in the click chain.
  //
  // One deliberate improvement over the remake, stated: "Verwijder alles" appears whenever the ENGINE reports a
  // contract (`hasAnyCapacitySharingContract`), not — as in the remake — only after a confirm in this session.
  // The remake hides the chip again after a reload even when contracts exist (spec §Behavioral changes 2).
  import { t, tf } from '../i18n/labels'
  import { EHUB_CONTROLS, ehubCoverage, ehubState } from '../ehub.svelte'
  import { fmt1 } from '../format.js'
  import {
    SCENARIO_SLOT_NAME_MAX, deleteSlot, loadSlot, refreshSlots, saveSlot, slotExists, slotSize, slotState,
    slotWhen,
  } from '../scenarioSlots.svelte'

  let { onstart, onaddnfato, onremoveall, onfinalize, onreconfigure, onexit,
    onviewpair, ondismisserror, onviewpipes, pipesOn = false }: {
    onstart?: () => void
    onaddnfato?: () => void
    onremoveall?: () => void
    onfinalize?: () => void
    onreconfigure?: () => void
    onexit?: () => void
    onviewpair?: (receivingId: string, sendingId: string) => void
    ondismisserror?: () => void
    /** The original's circles icon top-right over the map: draw the pipe/cable network (chrome_rmfkl4MNb9.png).
        The layer itself lives in App.svelte (`showNet`); the control is rendered live only when the integrator
        wires it and stays a disabled stub with its reason until then. */
    onviewpipes?: () => void
    pipesOn?: boolean
  } = $props()

  const byId = (id: string) => EHUB_CONTROLS.find((c) => c.id === id)!
  const start = byId('button_startEHub')
  const loadScenario = byId('gr_scenarioLoadingButton')
  const addNfato = byId('gr_energieHubButton')
  const removeAll = byId('gr_removeCapacitySharingContracts')
  const coverage = ehubCoverage()

  const MEMBERS_SHOWN = 9 // f_initializeEnergyHubMemberNames: 10 slots, "+ N anderen" past 10 with N = size − 9
  const shownMembers = $derived(ehubState.members.slice(0, MEMBERS_SHOWN))
  const otherMembers = $derived(Math.max(0, ehubState.members.length - MEMBERS_SHOWN))
  /** The largest hour of a 24-value shared-capacity profile — "how much did this contract actually move?" */
  const peakOf = (a: readonly number[] | undefined) => (a?.length ? Math.max(...a) : 0)

  /** While the selection runs, the REFUSAL belongs next to the button that refused — and that button is on
      the banner over the map, not here. One error, one place. */
  const selecting = $derived(ehubState.phase === 'SELECTING')

  // ── R5 — SAVE AND LOAD A SCENARIO, on THIS device ────────────────────────────────────────────────────────
  // Until tonight "Scenario laden" was honestly dead: the button stood in its right place and said, in the
  // registry note, that the original's store (AnyLogic user files, `f_saveScenario` /
  // `f_initializeUserSavedScenarios` / `f_loadScenario`) is not ported. That note stays exactly as it was —
  // both in the blocked roll-up at the foot of this card and in the panel below — because it is still true.
  //
  // What is NEW is a smaller thing that does work: the sliders and the selected scenario's name, written into
  // THIS BROWSER on THIS DEVICE under a name the user types (../scenarioSlots.svelte.ts, localStorage). No
  // engine call, no server, no pretence that the original's saved-model store came back. Every screen that
  // offers it says so in words, and the panel names what a slot does NOT contain.
  //
  // The SHAPE is the original's own inline panel `gr_saveAndLoadScenarios` (REMAKE_SPEC §3.1/3.2): two tab
  // buttons "Bewaar een scenario" / "Laad een scenario in", each opening one sub-panel and collapsing again
  // when its own tab is clicked a second time; the save side is an edit box plus an icon button
  // (`eb_scenarioName` + `image_saveScenario`, instruction text verbatim); the load side is a picker plus an
  // icon button (`combobox_selectScenario` + `image_loadScenario`, default item "Geen Saves Beschikbaar",
  // instruction text verbatim). Deliberate deviations, both stated on screen: a slot can be DELETED (the
  // original has no delete, and on-device slots need housekeeping somewhere), and with an empty list the load
  // button is disabled with the original's own sentence next to it instead of raising the original's error
  // screen — no dead click.
  //
  // Placement follows the original: inline on the ACTIVE dashboard (where `gr_saveAndLoadScenarios` sits), and
  // behind the pre-hub "Scenario laden" button on the landing panel (where `gr_scenarioLoadingButton` sits).
  // One snippet renders both, so the two can never drift apart.
  //
  // Hardcoded Dutch, on purpose and for one night only: the locale tables are owned by the open translation
  // PRs (#42 / #50 / #53), so these strings go into the i18n batch afterwards — the same call NotBuiltYet.svelte
  // makes. Nothing here carries meaning by colour alone (Auke is colourblind): the open tab is bold AND
  // underlined AND marked aria-expanded, and every outcome is a sentence.
  let slotsOpen = $state(false)              // the landing panel's disclosure ("Scenario laden")
  let slotTab = $state<'none' | 'save' | 'load'>('none') // the original opens with both sub-panels collapsed
  let nameField = $state('')
  let pickedName = $state('')
  let saidGood = $state('')                  // last outcome sentence, measured off what actually happened
  let confirmDelete = $state('')             // the slot name awaiting a second click, so nothing is lost by one

  /** The selected slot: what the picker shows, falling back to the newest. */
  const pickedSlot = $derived(slotState.slots.find((s) => s.name === pickedName) ?? slotState.slots[0])
  const slotCount = $derived(slotState.slots.length)
  const willOverwrite = $derived(slotExists(nameField))

  function openTab(tab: 'save' | 'load') {
    slotTab = slotTab === tab ? 'none' : tab
    saidGood = ''
    slotState.error = ''
    confirmDelete = ''
    if (slotTab !== 'none') refreshSlots() // another browser tab may have written since we last looked
  }

  /** "1 schuif" / "16 schuiven" — the count is measured, and the word agrees with it. */
  const schuiven = (n: number) => `${n} ${n === 1 ? 'schuif' : 'schuiven'}`

  function doSave() {
    const slot = saveSlot(nameField)
    saidGood = slot ? `Bewaard als "${slot.name}" — ${schuiven(slotSize(slot))}, ${slotWhen(slot)}.` : ''
    if (slot) pickedName = slot.name
  }

  function doLoad() {
    const target = pickedSlot
    if (!target) return
    const report = loadSlot(target.name)
    if (!report) { saidGood = ''; return }
    const total = report.applied + report.missing.length + report.outOfRange.length
    const parts = [`${report.applied} van de ${schuiven(total)} gezet`]
    // Named, not just counted: a skipped slider that stays nameless is a number nobody can check.
    if (report.missing.length > 0) {
      parts.push(`${report.missing.length} overgeslagen — niet meer aangeboden door de rekenmachine (${report.missing.join(', ')})`)
    }
    if (report.outOfRange.length > 0) {
      parts.push(`${report.outOfRange.length} overgeslagen — de bewaarde waarde valt buiten het bereik van nu (${report.outOfRange.join(', ')})`)
    }
    // Only claim a recompute when something was actually posted; with nothing applied, nothing was sent.
    const tail = report.applied > 0
      ? ' De rekenmachine rekent het jaar opnieuw. Het scenariovakje hierboven volgt de rekenmachine, niet het slot.'
      : ' Er is niets naar de rekenmachine gestuurd, dus er is ook niets herrekend.'
    saidGood = `Geladen uit "${target.name}": ${parts.join(' · ')}.${tail}`
  }

  function doDelete() {
    const target = pickedSlot
    if (!target) return
    if (confirmDelete !== target.name) { confirmDelete = target.name; return }
    deleteSlot(target.name)
    confirmDelete = ''
    pickedName = ''
    saidGood = `"${target.name}" staat niet meer op dit apparaat.`
  }
</script>

<!-- R5 — the on-device scenario slots, in the ORIGINAL's own two-tab shape (`gr_saveAndLoadScenarios`).
     Rendered twice from this one snippet: inline on the ACTIVE dashboard, and behind the landing panel's
     "Scenario laden" button. `where` only keeps the two copies' input ids apart. -->
{#snippet slotsPanel(where: string)}
  <div class="eh__slots" data-testid="ehub-slots" data-where={where}
       data-slots={slotCount} data-slot-tab={slotTab}>
    <!-- The original's two tab rects. Clicking the open one closes it again, as `button_saveScenario`'s
         OnClick does there. Open state = bold + underline + aria-expanded, never hue alone. -->
    <div class="eh__slot-tabs">
      <button type="button" class="eh__slot-tab" data-testid="ehub-slot-tab-save"
              aria-expanded={slotTab === 'save'} onclick={() => openTab('save')}>Bewaar een scenario</button>
      <button type="button" class="eh__slot-tab" data-testid="ehub-slot-tab-load"
              aria-expanded={slotTab === 'load'} onclick={() => openTab('load')}>Laad een scenario in</button>
    </div>

    {#if slotTab === 'save'}
      <!-- gr_saveScenario: eb_scenarioName + image_saveScenario. Instruction text verbatim. -->
      <div class="eh__slot-body">
        <label class="eh__hint" for={`ehub-slot-name-${where}`}>Geef je scenario een naam en klik rechts op het icoontje</label>
        <div class="eh__field">
          <input id={`ehub-slot-name-${where}`} class="eh__input" type="text" data-testid="ehub-slot-name"
                 maxlength={SCENARIO_SLOT_NAME_MAX} placeholder="bijvoorbeeld: veel wind, weinig zon"
                 bind:value={nameField} />
          <button type="button" class="eh__icon-btn" data-testid="ehub-slot-save"
                  disabled={!slotState.connected} onclick={doSave}>
            <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2"
                 stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <path d="M5 4h11l3 3v13H5z"/><path d="M9 4v5h6V4"/><path d="M9 20v-5h6v5"/>
            </svg>
            {willOverwrite ? 'Overschrijf' : 'Bewaar'}
          </button>
        </div>
        {#if willOverwrite}
          <p class="eh__hint" data-testid="ehub-slot-overwrite">
            Er staat al een scenario met deze naam op dit apparaat; bewaren zet dat over.
          </p>
        {/if}
      </div>
    {/if}

    {#if slotTab === 'load'}
      <!-- gr_scenarioLoad: combobox_selectScenario + image_loadScenario. Both the instruction and the
           empty-list item are the original's own words. -->
      <div class="eh__slot-body">
        <label class="eh__hint" for={`ehub-slot-pick-${where}`}>Selecteer een scenario in de keuzelijst en klik op het icoontje</label>
        <div class="eh__field">
          <select id={`ehub-slot-pick-${where}`} class="eh__select" data-testid="ehub-slot-pick"
                  disabled={slotCount === 0} value={pickedSlot?.name ?? ''}
                  onchange={(e) => { pickedName = e.currentTarget.value; confirmDelete = '' }}>
            {#if slotCount === 0}
              <option value="">Geen Saves Beschikbaar</option>
            {:else}
              {#each slotState.slots as s (s.name)}<option value={s.name}>{s.name}</option>{/each}
            {/if}
          </select>
          <button type="button" class="eh__icon-btn" data-testid="ehub-slot-load"
                  disabled={slotCount === 0 || !slotState.connected} onclick={doLoad}>
            <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2"
                 stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <path d="M12 4v11M7 11l5 5 5-5"/><path d="M5 17.5V20h14v-2.5"/>
            </svg>
            Laad
          </button>
        </div>
        {#if pickedSlot}
          <p class="eh__slot-meta" data-testid="ehub-slot-meta">
            {slotWhen(pickedSlot)} · {schuiven(slotSize(pickedSlot))} · bewaard toen het scenario
            "{pickedSlot.scenario ?? 'onbekend'}" aanstond
          </p>
          <button type="button" class="eh__btn eh__btn--danger eh__btn--wide" data-testid="ehub-slot-delete"
                  onclick={doDelete}>
            {confirmDelete === pickedSlot.name ? 'Zeker? Klik nog één keer om te verwijderen' : 'Verwijder van dit apparaat'}
          </button>
        {:else}
          <p class="eh__hint" data-testid="ehub-slot-empty">Er zijn nog geen scenario's opgeslagen.</p>
        {/if}
      </div>
    {/if}

    {#if saidGood}
      <p class="eh__said" data-testid="ehub-slot-said"><b>Gelukt:</b> {saidGood}</p>
    {/if}
    {#if slotState.error}
      <p class="eh__said eh__said--bad" role="alert" data-testid="ehub-slot-error">
        <b>Niet gelukt:</b> {slotState.error}
      </p>
    {/if}
    {#if !slotState.connected}
      <p class="eh__note" data-testid="ehub-slots-disconnected">
        De schuiven staan nog niet op het scherm, dus er is nu niets om te bewaren of in te laden.
      </p>
    {/if}

    <p class="eh__note" data-testid="ehub-slots-honesty">
      Deze scenario's staan alleen in deze browser, op dit apparaat: ze gaan niet naar de rekenmachine, ze
      staan niet op een andere computer en ze zijn weg als je de browsergegevens wist. Een scenario bewaart de
      schuiven en de naam van het scenario dat aanstond — niet de leden van de hub, niet de contracten en niet
      de stand van de simulatie.
    </p>
    <p class="eh__note" data-testid="ehub-slots-original">
      In het origineel loopt dit via AnyLogic-gebruikersbestanden (f_saveScenario /
      f_initializeUserSavedScenarios) en haalt "laden" een heel bewaard model terug; die laag is niet geport.
      Wat hier staat is dus iets kleiners: het zet alleen de schuiven terug.
    </p>
  </div>
{/snippet}

<div class="eh" data-testid="ehub-card"
     data-phase={ehubState.phase} data-tab={ehubState.tab}
     data-contracts={ehubState.contracts.length} data-has-contracts={ehubState.hasContracts}
     data-members={ehubState.members.length}>
  <!-- A refusal, always with the engine's own sentence underneath when there is one. The skin is the
       original's own dialog: pink #f7d9cf with black ink (--lux-warning-dialog-*, measured off
       chrome_chQK4LaEcr.png) and its word for the dismiss, "Bevestig". Both tokens are theme-independent,
       so the pair stays readable in the dark theme too. -->
  {#if ehubState.error && !selecting}
    <div class="eh__error" role="alert" data-testid="ehub-error" data-error-key={ehubState.error.key}>
      <p>{t(ehubState.error.key)}</p>
      {#if ehubState.error.detail}
        <p class="eh__error-engine"><b>{t('ehub.error.engine')}</b>
          <span data-testid="ehub-error-engine">{ehubState.error.detail}</span></p>
      {/if}
      <div class="eh__error-act">
        <button type="button" class="eh__confirm" title={t('ehub.error.dismiss')}
                onclick={() => ondismisserror?.()}>Bevestig</button>
      </div>
    </div>
  {/if}

  {#if ehubState.phase === 'ACTIVE'}
    <!-- EHUB: the dashboard. §3.2's own order — the two actions first (they sit at the top of the original's
         dashboard), then the save/load panel, then the member names. -->
    <div class="eh__row">
      <button type="button" class="eh__btn" data-testid="ehub-reconfigure"
              onclick={() => onreconfigure?.()}>{t('ehub.dashboard.reconfigure')}</button>
      <button type="button" class="eh__btn" data-testid="ehub-exit"
              onclick={() => onexit?.()}>{t('ehub.dashboard.exit')}</button>
    </div>

    <!-- gr_saveAndLoadScenarios (§3.2 row 3): the original's dashboard has its two-tab save/load panel right
         here, inline — so that is where this one sits too. It was an empty option-B block until tonight; now
         the two tabs work, on this device, and the panel itself says what the original did instead and what a
         slot does not contain. -->
    <p class="eh__sub">{t('ehub.dashboard.saveLoad')}</p>
    {@render slotsPanel('dash')}

    <p class="eh__sub">{t('ehub.dashboard.members')}</p>
    <ul class="eh__chips" data-testid="ehub-members">
      {#each shownMembers as id (id)}<li class="eh__chip">{id}</li>{/each}
      {#if otherMembers > 0}<li class="eh__chip eh__chip--more">{tf('ehub.dashboard.others', { n: otherMembers })}</li>{/if}
    </ul>
    <p class="eh__hint">{t('ehub.dashboard.collective')}</p>
  {:else}
    <!-- 1 — button_startEHub (composite: teal rect + plus.png). Enters OL_UIMode.EHUBSELECTION.
         Filled teal here, not a tint: in the original this is the one solid button on the card.
         Shown in IDLE *and* while the selection runs: the original keeps the card standing during
         EHUBSELECTION and only dims it, which App.svelte's filter blocker does over this whole rail. -->
    <button type="button" class="eh__big eh__big--go" data-testid="ehub-start" data-control-id={start.id}
            disabled={!start.served || selecting} onclick={() => onstart?.()}>
      <span class="eh__big-sign" aria-hidden="true">
        <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2.5"
             stroke-linecap="round"><path d="M12 5v14M5 12h14"/></svg>
      </span>
      <span class="eh__big-text">
        <b>{t(start.labelKey)}</b>
        <small>{t(start.subLabelKey!)}</small>
      </span>
    </button>

    <!-- 2 — gr_scenarioLoadingButton (grey + download.png). It opens the panel here, exactly as
         `f_loadScenarioButtonAction()` toggles `gr_scenarioLoad` open there. Its own words stay; the count
         behind them is this device's, so the closed button already tells the truth about what is there. -->
    <button type="button" class="eh__big eh__big--grey" data-testid="ehub-load-scenario"
            data-control-id={loadScenario.id} aria-expanded={slotsOpen} aria-controls="ehub-slots-idle"
            onclick={() => { slotsOpen = !slotsOpen; if (slotsOpen) refreshSlots() }}>
      <span class="eh__big-sign" aria-hidden="true">
        <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2"
             stroke-linecap="round" stroke-linejoin="round"><path d="M12 4v11M7 11l5 5 5-5"/><path d="M5 17.5V20h14v-2.5"/></svg>
      </span>
      <span class="eh__big-text">
        <b>{t(loadScenario.labelKey)}</b>
        <small>{t(loadScenario.subLabelKey!)} — {slotCount === 0
          ? 'nog niets op dit apparaat'
          : `${slotCount} op dit apparaat`}</small>
      </span>
      <span class="eh__big-caret" aria-hidden="true">
        <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2.5"
             stroke-linecap="round" stroke-linejoin="round">
          <path d={slotsOpen ? 'm6 15 6-6 6 6' : 'm6 9 6 6 6-6'}/>
        </svg>
      </span>
    </button>
    <!-- Closed and nothing saved: the served note stands where it always stood, word for word — the state its
         first sentence is about. Open, or once a slot exists, the panel carries the explanation instead. -->
    {#if !slotsOpen && slotCount === 0}
      <p class="eh__note" data-testid="ehub-blocked-note">{t(loadScenario.noteKey!)}</p>
    {/if}
    {#if slotsOpen}
      <div id="ehub-slots-idle">{@render slotsPanel('idle')}</div>
    {/if}

    <!-- While the selection runs the card keeps standing (the original dims it), and it says in one line
         where the action is. Same two strings the banner shows, so nothing new is invented. -->
    {#if selecting}
      <p class="eh__note" data-testid="ehub-card-selecting">
        {t('ehub.selection.prompt')} — {tf('ehub.selection.count', { n: ehubState.members.length })}
      </p>
    {/if}
  {/if}

  <!-- 3/4 — txt_capacitySharing + gr_ATObutton. The two buttons sit inside the light container the source
       draws around them (gr_ATObutton, rect 360×75). -->
  <div class="eh__cs">
    <p class="eh__sub">
      <span class="eh__ico" aria-hidden="true">
        <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2"
             stroke-linecap="round" stroke-linejoin="round"><circle cx="18" cy="5" r="3"/><circle cx="6" cy="12" r="3"/><circle cx="18" cy="19" r="3"/><path d="M8.6 13.5l6.8 4M15.4 6.5l-6.8 4"/></svg>
      </span>
      {t('ehub.capacitySharing.header')}
    </p>
    <div class="eh__ato">
      <p class="eh__hint">{t('ehub.capacitySharing.subtitle')}</p>
      <div class="eh__row">
        <button type="button" class="eh__btn eh__btn--on" data-testid="ehub-add-nfato" data-control-id={addNfato.id}
                disabled={!addNfato.served || ehubState.busy || selecting} onclick={() => onaddnfato?.()}>
          + {t(addNfato.labelKey)}
        </button>
        <!-- PresentationFlag=false in the source; here derived from the engine's has-any-contract flag. -->
        {#if ehubState.hasContracts}
          <button type="button" class="eh__btn eh__btn--danger" data-testid="ehub-remove-all"
                  data-control-id={removeAll.id} disabled={ehubState.busy || selecting} onclick={() => onremoveall?.()}>
            {t(removeAll.labelKey)}
          </button>
        {/if}
      </div>
    </div>
  </div>

  <!-- The contracts and the capacity they actually moved — measured from the engine, not echoed from the form. -->
  <div class="eh__cs">
    <p class="eh__sub">{t('ehub.contracts.header')}</p>
    {#if ehubState.contracts.length === 0}
      <p class="eh__hint" data-testid="ehub-no-contracts">{t('ehub.contracts.none')}</p>
    {:else}
      <ul class="eh__contracts" data-testid="ehub-contracts">
        {#each ehubState.contracts as c, i (c.receivingId + '→' + c.sendingId + i)}
          <li class="eh__contract" data-testid="ehub-contract">
            <b>{tf('ehub.contracts.row', { sending: c.sendingId, receiving: c.receivingId })}</b>
            <span class="eh__hint">{tf('ehub.contracts.mode', { mode: c.mode })}</span>
            <span class="eh__hint" data-testid="ehub-contract-peak">
              {t('ehub.flows.peak')}: {fmt1(peakOf(c.weekCapacities_kW))} kW
            </span>
            {#if ehubState.flows[i]}
              <table class="eh__flows" data-testid="ehub-flows">
                <thead>
                  <tr><th></th><th>{t('ehub.flows.own')}</th><th>{t('ehub.flows.now')}</th><th>{t('ehub.flows.shared')}</th></tr>
                </thead>
                <tbody>
                  <tr data-testid="ehub-flow-receiving">
                    <th scope="row">{t('ehub.flows.receiving')} · {ehubState.flows[i].receiving.id}</th>
                    <td>{fmt1(ehubState.flows[i].receiving.defaultContractedDelivery_kW)}</td>
                    <td>{fmt1(ehubState.flows[i].receiving.contractedDelivery_kW)}</td>
                    <td>{fmt1(ehubState.flows[i].receiving.currentSharedDelivery_kW)}</td>
                  </tr>
                  <tr data-testid="ehub-flow-sending">
                    <th scope="row">{t('ehub.flows.sending')} · {ehubState.flows[i].sending.id}</th>
                    <td>{fmt1(ehubState.flows[i].sending.defaultContractedDelivery_kW)}</td>
                    <td>{fmt1(ehubState.flows[i].sending.contractedDelivery_kW)}</td>
                    <td>{fmt1(ehubState.flows[i].sending.currentSharedDelivery_kW)}</td>
                  </tr>
                </tbody>
              </table>
              <p class="eh__hint">{t('ehub.flows.note')}</p>
              <button type="button" class="eh__btn eh__btn--wide" data-testid="ehub-view-pair"
                      onclick={() => onviewpair?.(c.receivingId, c.sendingId)}>{t('ehub.flows.viewCollective')}</button>
            {/if}
          </li>
        {/each}
      </ul>
    {/if}
  </div>

  <!-- The original's circles icon, top-right over the map: draw the pipe/cable network (chrome_rmfkl4MNb9.png).
       It belongs to the E-hub screen, so it rides with the card — visible whenever the E-hub type is chosen.
       Live when App wires `onviewpipes`; until then a named, disabled stub that says where that layer lives
       today: a control that is visible and honest beats one that silently is not there. -->
  <div class="eh__pipes">
    <button type="button" class="eh__pipe-btn" data-testid="ehub-pipes" disabled={!onviewpipes}
            aria-pressed={onviewpipes ? pipesOn : undefined} onclick={() => onviewpipes?.()}>
      <span class="eh__ico" aria-hidden="true">
        <!-- B1: the original's cable cross-section, re-measured off chrome_rmfkl4MNb9.png — ONE outer ring
             with THREE cores in a trefoil, each core big enough to almost touch its neighbours and the ring. -->
        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.7">
          <circle cx="12" cy="12" r="9"/><circle cx="12" cy="8.25" r="3.2"/>
          <circle cx="8.75" cy="13.9" r="3.2"/><circle cx="15.25" cy="13.9" r="3.2"/>
        </svg>
      </span>
      Leidingen
    </button>
    {#if !onviewpipes}
      <span class="eh__hint">staat nu in het Lagen-menu linksonder</span>
    {/if}
  </div>

  <!-- Blocked-honest roll-up: the coverage sentence and every registry row whose stack does not exist, named
       with its reason. At the foot of the card: the original opens with its Start button, not with a coverage
       count, and this is a reading instrument, not a control. -->
  <p class="eh__hint" data-testid="ehub-coverage">
    {tf('ehub.coverage', { live: coverage.live, total: coverage.total, blocked: coverage.blocked })}
  </p>
  {#if coverage.blocked > 0}
    <details class="eh__blocked" data-testid="ehub-blocked">
      <summary>{t('ehub.blocked.header')} ({coverage.blocked})</summary>
      {#each EHUB_CONTROLS.filter((c) => !c.served) as c (c.id)}
        <p class="eh__blocked-row" data-control-id={c.id}>
          <b>{t(c.labelKey)}</b> — <span>{t(c.noteKey!)}</span>
          <!-- This one row would otherwise read as a contradiction: the button above it now does something.
               It is still listed, because the ORIGINAL's control — restoring a whole saved model from AnyLogic
               user files — is still not ported. So the row says what the button does do instead. -->
          {#if c.id === 'gr_scenarioLoadingButton'}
            <span class="eh__blocked-extra" data-testid="ehub-blocked-extra">Wat de knop hier nu wél doet: de
              schuiven bewaren en terugzetten in deze browser, op dit apparaat.</span>
          {/if}
        </p>
      {/each}
    </details>
  {/if}
</div>

<style>
  /* The card's own look. What CHANGED when this stopped being a floating panel (Auke, 26 Jul): the fixed
     positioning, the width, the max-height, the backdrop blur, the border, the teal tint and the ✕ are all
     gone — ControlPanel's `.z1-card` supplies the shell, the tint (--lux-type-ehub-card) and the blocky
     ENERGY HUB title, exactly as it does for the Elektriciteit / Warmte / Transport cards. What did NOT
     change: every row, every string, every state cue below. */
  .eh {
    display: flex;
    flex-direction: column;
    gap: var(--lux-space-1_5);
  }

  .eh__sub {
    display: flex; align-items: center; gap: var(--lux-space-1_5);
    margin-top: var(--lux-space-1);
    font: 700 var(--lux-text-xs)/1.2 var(--lux-font-heading);
    letter-spacing: 0.06em; color: var(--lux-text-muted);
  }
  .eh__ico { display: inline-flex; flex: none; align-items: center; color: var(--lux-accent); }
  .eh__sub .eh__ico { color: var(--lux-text-muted); }
  .eh__hint { font-size: var(--lux-text-xs); line-height: 1.35; color: var(--lux-text-faint); }
  .eh__note {
    font-size: var(--lux-text-xs); line-height: 1.35; color: var(--lux-text-faint);
    border-left: 2px solid var(--lux-border); padding-left: var(--lux-space-1_5);
  }

  /* button_startEHub / gr_scenarioLoadingButton: the source's 360×60 composite with its sign square
     (REMAKE_SPEC - tabMobility + tabEHub §gr_hubSliders rows 1-2, "rect 360×60 teal" / "rect 360×60 grey"). */
  .eh__big {
    display: flex; align-items: center; gap: var(--lux-space-2); width: 100%; max-width: 360px;
    min-height: 60px;
    padding: var(--lux-space-2);
    border: 1px solid var(--lux-accent-border); border-radius: var(--lux-radius-sm);
    background: color-mix(in srgb, var(--lux-accent-fill) 14%, transparent);
    color: var(--lux-text); text-align: left; cursor: pointer;
  }
  .eh__big:hover:not(:disabled) { border-color: var(--lux-accent-fill); }
  .eh__big:disabled { opacity: 0.5; cursor: not-allowed; }
  /* The solid one. White on --lux-accent-fill measures 4.86:1 (lux-tokens.css), so the subtitle keeps the
     same ink instead of a faded tint — a 12 px line at 3.9:1 would not have passed AA. */
  .eh__big--go {
    background: var(--lux-accent-fill); border-color: var(--lux-accent-fill); color: var(--lux-on-accent);
  }
  .eh__big--go:hover:not(:disabled) { background: var(--lux-accent-fill-hover); border-color: var(--lux-accent-fill-hover); }
  .eh__big--go .eh__big-sign { background: color-mix(in srgb, var(--lux-on-accent) 22%, transparent); color: var(--lux-on-accent); }
  .eh__big--go .eh__big-text small { color: var(--lux-on-accent); }
  .eh__big--grey { border-color: var(--lux-border); background: var(--lux-surface); }
  .eh__big-sign {
    display: grid; place-items: center; width: 26px; height: 26px; flex: none;
    border-radius: var(--lux-radius-sm); background: var(--lux-surface-2);
    color: var(--lux-text); font-size: var(--lux-text-base); font-weight: 800;
  }
  .eh__big-text { display: flex; flex-direction: column; gap: var(--lux-space-1); min-width: 0; }
  .eh__big-text b { font-size: var(--lux-text-sm); font-weight: 700; }
  .eh__big-text small { font-size: var(--lux-text-xs); color: var(--lux-text-faint); line-height: 1.3; }

  .eh__big-caret { flex: none; margin-left: auto; color: var(--lux-text-muted); display: grid; place-items: center; }

  /* R5 — the on-device scenario slots, in the shape of the original's inline gr_saveAndLoadScenarios. */
  .eh__slots {
    display: flex; flex-direction: column; gap: var(--lux-space-1_5);
    margin-top: var(--lux-space-1);
    padding: var(--lux-space-2);
    border: 1px solid var(--lux-border); border-radius: var(--lux-radius-sm);
    background: var(--lux-surface);
  }
  .eh__slot-tabs { display: flex; gap: var(--lux-space-1); }
  /* The original marks the open tab with teal text plus the underline `line_scenarioSaveLoadSelection`. Here
     the underline is 2 px and the weight jumps to 800, so the open tab reads in greyscale as well. */
  .eh__slot-tab {
    flex: 1; padding: var(--lux-space-1_5) var(--lux-space-2);
    border: 1px solid var(--lux-border); border-bottom: 2px solid transparent;
    border-radius: var(--lux-radius-sm) var(--lux-radius-sm) 0 0;
    background: transparent; color: var(--lux-text-muted);
    font-size: var(--lux-text-xs); font-weight: 600; cursor: pointer;
  }
  .eh__slot-tab:hover { border-color: var(--lux-accent-border); color: var(--lux-accent-strong); }
  .eh__slot-tab[aria-expanded='true'] {
    border-bottom-color: var(--lux-accent-fill); background: var(--lux-accent-subtle);
    color: var(--lux-accent-strong); font-weight: 800;
  }
  .eh__slot-body { display: flex; flex-direction: column; gap: var(--lux-space-1_5); }
  .eh__field { display: flex; gap: var(--lux-space-1); align-items: stretch; }
  .eh__input, .eh__select {
    flex: 1; min-width: 0; padding: var(--lux-space-1) var(--lux-space-1_5);
    border: 1px solid var(--lux-border-strong); border-radius: var(--lux-radius-sm);
    background: var(--lux-surface); color: var(--lux-text); font-size: var(--lux-text-xs);
  }
  .eh__input:focus-visible, .eh__select:focus-visible { outline: 2px solid var(--lux-accent-fill); outline-offset: 1px; }
  .eh__select:disabled { opacity: 0.55; }
  /* The original's save/load icon buttons — icon AND word, so the action never rests on a glyph alone. */
  .eh__icon-btn {
    display: inline-flex; align-items: center; gap: var(--lux-space-1); flex: none;
    padding: var(--lux-space-1) var(--lux-space-2);
    border: 1px solid var(--lux-accent-fill); border-radius: var(--lux-radius-sm);
    background: var(--lux-accent-fill); color: var(--lux-on-accent);
    font-size: var(--lux-text-xs); font-weight: 800; cursor: pointer;
  }
  .eh__icon-btn:hover:not(:disabled) { background: var(--lux-accent-fill-hover); border-color: var(--lux-accent-fill-hover); }
  .eh__icon-btn:disabled { opacity: 0.45; cursor: not-allowed; }
  .eh__slot-meta { font-size: var(--lux-text-xs); line-height: 1.35; color: var(--lux-text-muted); }
  /* An outcome sentence. The cue is the word ("Gelukt:" / "Niet gelukt:") plus the bar's thickness — the hue
     is decoration only, so the pair still reads apart in greyscale. */
  .eh__said {
    padding-left: var(--lux-space-1_5); border-left: 3px solid var(--lux-accent-fill);
    font-size: var(--lux-text-xs); line-height: 1.35; color: var(--lux-text-muted);
  }
  .eh__said--bad { border-left-color: var(--lux-danger-fg); border-left-style: double; border-left-width: 4px; }

  .eh__row { display: flex; gap: var(--lux-space-1); }
  .eh__btn {
    flex: 1; padding: var(--lux-space-1_5) var(--lux-space-2);
    border: 1px solid var(--lux-border); border-radius: var(--lux-radius-sm);
    background: var(--lux-surface); color: var(--lux-text-muted);
    font-size: var(--lux-text-xs); font-weight: 600; cursor: pointer;
  }
  .eh__btn:hover:not(:disabled) { border-color: var(--lux-accent-border); color: var(--lux-accent-strong); }
  .eh__btn:disabled { opacity: 0.45; cursor: not-allowed; }
  /* On-state: fill + border + weight 600->800, three cues, so it reads without colour (DESIGN.md §0.3). */
  .eh__btn--on { background: var(--lux-accent-fill); border-color: var(--lux-accent-fill); color: var(--lux-on-accent); font-weight: 800; }
  .eh__btn--on:hover:not(:disabled) { background: var(--lux-accent-fill-hover); color: var(--lux-on-accent); }
  .eh__btn--danger { border-color: var(--lux-danger-fg); color: var(--lux-danger-fg); background: transparent; }
  .eh__btn--wide { width: 100%; flex: none; margin-top: var(--lux-space-1); }

  /* gr_ATObutton: the light container the source draws around the two capacity-sharing buttons. */
  .eh__ato {
    display: flex; flex-direction: column; gap: var(--lux-space-1_5);
    margin-top: var(--lux-space-1);
    padding: var(--lux-space-2);
    border: 1px solid var(--lux-border); border-radius: var(--lux-radius-sm);
    background: var(--lux-surface);
  }

  /* The pipes control — the original's circles icon. */
  .eh__pipes { display: flex; align-items: center; gap: var(--lux-space-2); flex-wrap: wrap; }
  .eh__pipe-btn {
    display: inline-flex; align-items: center; gap: var(--lux-space-1_5);
    padding: var(--lux-space-1) var(--lux-space-2);
    border: 1px solid var(--lux-border); border-radius: var(--lux-radius-full);
    background: var(--lux-surface); color: var(--lux-text-muted);
    font-size: var(--lux-text-xs); font-weight: 600; cursor: pointer;
  }
  .eh__pipe-btn:hover:not(:disabled) { border-color: var(--lux-accent-border); color: var(--lux-accent-strong); }
  .eh__pipe-btn:disabled { opacity: 0.55; cursor: not-allowed; }
  /* On-state: fill + border + weight, never hue alone (Auke is colourblind); the button also keeps its word. */
  .eh__pipe-btn[aria-pressed='true'] {
    border-color: var(--lux-accent-fill); background: var(--lux-accent-subtle); color: var(--lux-accent-strong);
    font-weight: 800;
  }

  .eh__cs { border-top: 1px solid var(--lux-border); padding-top: var(--lux-space-1_5); }

  .eh__chips { display: flex; flex-wrap: wrap; gap: var(--lux-space-1); list-style: none; margin: 0; padding: 0; }
  .eh__chip {
    padding: var(--lux-space-1) var(--lux-space-2); border: 1px solid var(--lux-border);
    border-radius: var(--lux-radius-full);
    background: var(--lux-surface); font-size: var(--lux-text-xs); color: var(--lux-text);
  }
  .eh__chip--more { border-style: dashed; color: var(--lux-text-faint); }

  .eh__contracts { list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; gap: var(--lux-space-1_5); }
  .eh__contract {
    display: flex; flex-direction: column; gap: var(--lux-space-1);
    padding: var(--lux-space-1_5); border: 1px solid var(--lux-border); border-radius: var(--lux-radius-sm);
    background: var(--lux-surface); font-size: var(--lux-text-xs);
  }
  .eh__flows { width: 100%; margin-top: var(--lux-space-1); border-collapse: collapse; font-size: var(--lux-text-xs); }
  .eh__flows th, .eh__flows td { padding: var(--lux-space-1); text-align: right; }
  .eh__flows thead th { color: var(--lux-text-faint); font-weight: 600; }
  .eh__flows tbody th { text-align: left; font-weight: 600; color: var(--lux-text-muted); }
  .eh__flows td { font-variant-numeric: tabular-nums; }

  /* The refusal, in the original's own dialog colours (chrome_chQK4LaEcr.png). Both tokens are
     theme-independent, so this block is deliberately the same in light and dark. */
  .eh__error {
    padding: var(--lux-space-2);
    border: 1px solid color-mix(in srgb, var(--lux-warning-dialog-fg) 25%, var(--lux-warning-dialog-bg));
    border-radius: var(--lux-radius-sm);
    background: var(--lux-warning-dialog-bg);
    font-size: var(--lux-text-xs); line-height: 1.35; color: var(--lux-warning-dialog-fg);
  }
  .eh__error-engine {
    margin-top: var(--lux-space-1); font-size: var(--lux-text-xs);
    color: color-mix(in srgb, var(--lux-warning-dialog-fg) 78%, var(--lux-warning-dialog-bg));
  }
  .eh__error-act { display: flex; justify-content: flex-end; margin-top: var(--lux-space-1_5); }
  .eh__confirm {
    padding: var(--lux-space-1) var(--lux-space-3);
    border: 1px solid color-mix(in srgb, var(--lux-warning-dialog-fg) 45%, var(--lux-warning-dialog-bg));
    border-radius: var(--lux-radius-sm);
    background: transparent; color: var(--lux-warning-dialog-fg);
    font-size: var(--lux-text-xs); font-weight: 800; cursor: pointer;
  }
  .eh__confirm:hover { background: color-mix(in srgb, var(--lux-warning-dialog-fg) 12%, var(--lux-warning-dialog-bg)); }

  .eh__blocked {
    border-top: 1px solid var(--lux-border); padding-top: var(--lux-space-1_5);
    font-size: var(--lux-text-xs); color: var(--lux-text-faint);
  }
  .eh__blocked > summary { cursor: pointer; font-weight: 700; color: var(--lux-text-muted); }
  .eh__blocked-row { margin-top: var(--lux-space-1); line-height: 1.35; }
  .eh__blocked-extra { display: block; margin-top: 2px; color: var(--lux-text-muted); font-weight: 600; }
</style>
