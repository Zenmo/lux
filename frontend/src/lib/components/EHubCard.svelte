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
  import NotBuiltYet from './NotBuiltYet.svelte'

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
</script>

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

    <!-- gr_saveAndLoadScenarios (§3.2 row 3): the original's dashboard has a two-tab save/load panel right
         here. Nothing behind it is ported (AnyLogic user files), so this is Auke's option B: the empty block
         in the right place in the click chain, with the reason underneath. -->
    <p class="eh__sub">{t('ehub.dashboard.saveLoad')}</p>
    <NotBuiltYet name="het opslaan en laden van scenario's" block />
    <p class="eh__note" data-testid="ehub-saveload-note">{t('ehub.dashboard.saveLoad.note')}</p>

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

    <!-- 2 — gr_scenarioLoadingButton (grey + download.png). Blocked-honest: no scenario store is ported. -->
    <button type="button" class="eh__big eh__big--grey" data-testid="ehub-load-scenario"
            data-control-id={loadScenario.id} disabled={!loadScenario.served}>
      <span class="eh__big-sign" aria-hidden="true">
        <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2"
             stroke-linecap="round" stroke-linejoin="round"><path d="M12 4v11M7 11l5 5 5-5"/><path d="M5 17.5V20h14v-2.5"/></svg>
      </span>
      <span class="eh__big-text">
        <b>{t(loadScenario.labelKey)}</b>
        <small>{t(loadScenario.subLabelKey!)}</small>
      </span>
    </button>
    {#if !loadScenario.served}
      <p class="eh__note" data-testid="ehub-blocked-note">{t(loadScenario.noteKey!)}</p>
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
</style>
