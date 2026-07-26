<script lang="ts">
  // The remake's `gr_hubSliders` — the hub configurator's LANDING panel, state 1 of the 2-state configurator
  // (`f_setTab(HUB)`; state 2 is CapacitySharingModal = `gr_nfatoSettings`, `f_setTab(NFATO)`).
  //
  // Source: `REMAKE_SPEC - tabMobility + tabEHub.md` §gr_hubSliders (rows 1-4b) and §UI_EnergyHub 3.2 for the
  // dashboard the hub lands on. Panel order is the source's own top-to-bottom:
  //   1  button_startEHub                    "Start een energiehub" / "Groepeer bedrijven, verken GTO's …"
  //   2  gr_scenarioLoadingButton            "Scenario laden" / "Laad een opgeslagen scenario in"
  //   3  txt_capacitySharing                 "Capaciteitsdeling"
  //   4  gr_ATObutton   ├ gr_energieHubButton               "Voeg non-firm ATO toe"
  //                     └ gr_removeCapacitySharingContracts "Verwijder alles"  (hidden until a contract exists)
  //
  // Every row is rendered from `EHUB_CONTROLS` in lib/ehub.svelte.ts — no control id appears in this markup's
  // logic, so a row that becomes servable flips one field in the registry (issue #5). Rows whose stack does not
  // exist are shown DISABLED with the reason on screen, the deviation G4-② and G4-③ established.
  //
  // One deliberate improvement over the remake, stated: "Verwijder alles" appears whenever the ENGINE reports a
  // contract (`hasAnyCapacitySharingContract`), not — as in the remake — only after a confirm in this session.
  // The remake hides the chip again after a reload even when contracts exist (spec §Behavioral changes 2).
  import { t, tf } from '../i18n/labels'
  import { EHUB_CONTROLS, ehubCoverage, ehubState } from '../ehub.svelte'
  import { fmt1 } from '../format.js'

  let { onstart, onaddnfato, onremoveall, onfinalize, oncancelselection, onreconfigure, onexit,
    onclose, onviewpair, ondismisserror }: {
    onstart?: () => void
    onaddnfato?: () => void
    onremoveall?: () => void
    onfinalize?: () => void
    oncancelselection?: () => void
    onreconfigure?: () => void
    onexit?: () => void
    onclose?: () => void
    onviewpair?: (receivingId: string, sendingId: string) => void
    ondismisserror?: () => void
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
</script>

<aside class="eh pointer-events-auto" data-testid="ehub-panel"
       data-phase={ehubState.phase} data-tab={ehubState.tab}
       data-contracts={ehubState.contracts.length} data-has-contracts={ehubState.hasContracts}
       data-members={ehubState.members.length}>
  <div class="eh__head">
    <h2 class="eh__title">{ehubState.phase === 'ACTIVE' ? t('ehub.dashboard.title') : t('ehub.panel.title')}</h2>
    <button type="button" class="eh__x" aria-label={t('ehub.panel.close')} title={t('ehub.panel.close')}
            data-testid="ehub-close" onclick={() => onclose?.()}>✕</button>
  </div>
  <p class="eh__hint" data-testid="ehub-coverage">
    {tf('ehub.coverage', { live: coverage.live, total: coverage.total, blocked: coverage.blocked })}
  </p>

  <!-- A refusal, always with the engine's own sentence underneath when there is one. -->
  {#if ehubState.error}
    <div class="eh__error" role="alert" data-testid="ehub-error" data-error-key={ehubState.error.key}>
      <p>{t(ehubState.error.key)}</p>
      {#if ehubState.error.detail}
        <p class="eh__error-engine"><b>{t('ehub.error.engine')}</b>
          <span data-testid="ehub-error-engine">{ehubState.error.detail}</span></p>
      {/if}
      <button type="button" class="eh__x" onclick={() => ondismisserror?.()}
              aria-label={t('ehub.error.dismiss')}>✕</button>
    </div>
  {/if}

  {#if ehubState.phase === 'IDLE'}
    <!-- 1 — button_startEHub (composite: teal rect + plus.png). Enters OL_UIMode.EHUBSELECTION. -->
    <button type="button" class="eh__big" data-testid="ehub-start" data-control-id={start.id}
            disabled={!start.served} onclick={() => onstart?.()}>
      <span class="eh__big-sign" aria-hidden="true">+</span>
      <span class="eh__big-text">
        <b>{t(start.labelKey)}</b>
        <small>{t(start.subLabelKey!)}</small>
      </span>
    </button>

    <!-- 2 — gr_scenarioLoadingButton (grey + download.png). Blocked-honest: no scenario store is ported. -->
    <button type="button" class="eh__big eh__big--grey" data-testid="ehub-load-scenario"
            data-control-id={loadScenario.id} disabled={!loadScenario.served}>
      <span class="eh__big-sign" aria-hidden="true">↓</span>
      <span class="eh__big-text">
        <b>{t(loadScenario.labelKey)}</b>
        <small>{t(loadScenario.subLabelKey!)}</small>
      </span>
    </button>
    {#if !loadScenario.served}
      <p class="eh__note" data-testid="ehub-blocked-note">{t(loadScenario.noteKey!)}</p>
    {/if}
  {:else if ehubState.phase === 'SELECTING'}
    <!-- EHUBSELECTION: the forced-click screen. Clicks share FILTER's case (spec §7.1). -->
    <p class="eh__prompt" data-testid="ehub-selection-prompt">{t('ehub.selection.prompt')}</p>
    <p class="eh__hint" data-testid="ehub-selection-count">
      {tf('ehub.selection.count', { n: ehubState.members.length })}
    </p>
    <div class="eh__row">
      <button type="button" class="eh__btn eh__btn--on" data-testid="ehub-finalize"
              disabled={ehubState.members.length < 2} onclick={() => onfinalize?.()}>
        {t('ehub.selection.finalize')}
      </button>
      <button type="button" class="eh__btn" data-testid="ehub-cancel-selection"
              onclick={() => oncancelselection?.()}>{t('ehub.selection.cancel')}</button>
    </div>
    {#if ehubState.members.length < 2}
      <p class="eh__hint">{t('ehub.selection.needTwo')}</p>
    {/if}
  {:else}
    <!-- EHUB: the dashboard's essentials — members, the two live composites of UI_EnergyHub §3.2. -->
    <p class="eh__sub">{t('ehub.dashboard.members')}</p>
    <ul class="eh__chips" data-testid="ehub-members">
      {#each shownMembers as id (id)}<li class="eh__chip">{id}</li>{/each}
      {#if otherMembers > 0}<li class="eh__chip eh__chip--more">{tf('ehub.dashboard.others', { n: otherMembers })}</li>{/if}
    </ul>
    <p class="eh__hint">{t('ehub.dashboard.collective')}</p>
    <div class="eh__row">
      <button type="button" class="eh__btn" data-testid="ehub-reconfigure"
              onclick={() => onreconfigure?.()}>{t('ehub.dashboard.reconfigure')}</button>
      <button type="button" class="eh__btn" data-testid="ehub-exit"
              onclick={() => onexit?.()}>{t('ehub.dashboard.exit')}</button>
    </div>
    <p class="eh__note" data-testid="ehub-saveload-note">
      <b>{t('ehub.dashboard.saveLoad')}</b> — {t('ehub.dashboard.saveLoad.note')}
    </p>
  {/if}

  <!-- 3/4 — txt_capacitySharing + gr_ATObutton. Available in every phase, exactly as the panel is. -->
  <div class="eh__cs">
    <p class="eh__sub">{t('ehub.capacitySharing.header')}</p>
    <p class="eh__hint">{t('ehub.capacitySharing.subtitle')}</p>
    <div class="eh__row">
      <button type="button" class="eh__btn eh__btn--on" data-testid="ehub-add-nfato" data-control-id={addNfato.id}
              disabled={!addNfato.served || ehubState.busy} onclick={() => onaddnfato?.()}>
        + {t(addNfato.labelKey)}
      </button>
      <!-- PresentationFlag=false in the source; here derived from the engine's has-any-contract flag. -->
      {#if ehubState.hasContracts}
        <button type="button" class="eh__btn eh__btn--danger" data-testid="ehub-remove-all"
                data-control-id={removeAll.id} disabled={ehubState.busy} onclick={() => onremoveall?.()}>
          {t(removeAll.labelKey)}
        </button>
      {/if}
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

  <!-- Blocked-honest roll-up: every registry row whose stack does not exist, named with its reason. -->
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
</aside>

<style>
  /* E4 restyle — same three moves as FilterPanel, nothing else changed (no markup, no string, no behaviour):
     literals to tokens (1x hardcoded white on the accent fill -> --lux-on-accent; 4x --lux-danger-fg lost
     a hardcoded red fallback that can never fire), 16 raw font sizes of 10-11 px
     lifted to the 12 px floor of lux-tokens.css:42, and the shared panel-header pattern (head row with a
     bottom border, .lux-panel-title's recipe at --lux-text-base, 22 px close button). The two component
     focus rules are gone: they repeated lux-tokens.css:229 verbatim, and one contract beats four copies. */
  .eh {
    position: fixed;
    left: var(--lux-space-3);
    top: var(--lux-header-offset);
    z-index: 26;
    width: 320px;
    max-height: calc(100vh - var(--lux-header-offset) - var(--lux-space-5));
    overflow-y: auto;
    display: flex;
    flex-direction: column;
    gap: var(--lux-space-1_5);
    padding: var(--lux-space-3);
    border: 1px solid var(--lux-border);
    border-radius: var(--lux-radius-md);
    background: color-mix(in srgb, var(--lux-surface) 95%, transparent);
    backdrop-filter: blur(8px);
  }
  /* Clear of the docked left panel (336 px + gutter), like the filter panel and the overlay strip. */
  @media (min-width: 1024px) { .eh { left: 360px; } }

  .eh__head {
    display: flex; align-items: center; justify-content: space-between; gap: var(--lux-space-3);
    padding-bottom: var(--lux-space-2); border-bottom: 1px solid var(--lux-border);
  }
  .eh__title {
    flex: 1; min-width: 0;
    font: 600 var(--lux-text-base)/1.2 var(--lux-font-heading);
    letter-spacing: 0.01em; color: var(--lux-text);
  }
  .eh__x {
    flex: none; display: grid; place-items: center; width: 22px; height: 22px;
    border: 0; border-radius: var(--lux-radius-sm); background: transparent;
    color: var(--lux-text-faint); font-size: var(--lux-text-xs); line-height: 1; cursor: pointer;
  }
  .eh__x:hover { color: var(--lux-text); background: var(--lux-surface-2); }

  .eh__sub {
    margin-top: var(--lux-space-1);
    font: 700 var(--lux-text-xs)/1.2 var(--lux-font-heading);
    letter-spacing: 0.06em; color: var(--lux-text-muted);
  }
  .eh__hint { font-size: var(--lux-text-xs); line-height: 1.35; color: var(--lux-text-faint); }
  .eh__note {
    font-size: var(--lux-text-xs); line-height: 1.35; color: var(--lux-text-faint);
    border-left: 2px solid var(--lux-border); padding-left: var(--lux-space-1_5);
  }
  .eh__prompt { font-size: var(--lux-text-xs); font-weight: 700; color: var(--lux-accent-strong); }

  /* button_startEHub / gr_scenarioLoadingButton: the source's 360×60 composite with its sign square.
     E4 puts those two numbers on the element: max-width 360 px and min-height 60 px, both read from
     REMAKE_SPEC - tabMobility + tabEHub §gr_hubSliders rows 1-2 ("rect 360×60 teal", "rect 360×60 grey"). */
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
  .eh__big--grey { border-color: var(--lux-border); background: var(--lux-surface-2); }
  .eh__big-sign {
    display: grid; place-items: center; width: 26px; height: 26px; flex: none;
    border-radius: var(--lux-radius-sm); background: var(--lux-surface);
    font-size: var(--lux-text-base); font-weight: 800;
  }
  .eh__big-text { display: flex; flex-direction: column; gap: var(--lux-space-1); min-width: 0; }
  .eh__big-text b { font-size: var(--lux-text-sm); font-weight: 700; }
  .eh__big-text small { font-size: var(--lux-text-xs); color: var(--lux-text-faint); line-height: 1.3; }

  .eh__row { display: flex; gap: var(--lux-space-1); }
  .eh__btn {
    flex: 1; padding: var(--lux-space-1_5) var(--lux-space-2);
    border: 1px solid var(--lux-border); border-radius: var(--lux-radius-sm);
    background: var(--lux-surface-2); color: var(--lux-text-muted);
    font-size: var(--lux-text-xs); font-weight: 600; cursor: pointer;
  }
  .eh__btn:hover:not(:disabled) { border-color: var(--lux-accent-border); color: var(--lux-accent-strong); }
  .eh__btn:disabled { opacity: 0.45; cursor: not-allowed; }
  /* On-state: fill + border + weight 600->800, three cues, so it reads without colour (DESIGN.md §0.3). */
  .eh__btn--on { background: var(--lux-accent-fill); border-color: var(--lux-accent-fill); color: var(--lux-on-accent); font-weight: 800; }
  .eh__btn--danger { border-color: var(--lux-danger-fg); color: var(--lux-danger-fg); background: transparent; }
  .eh__btn--wide { width: 100%; flex: none; margin-top: var(--lux-space-1); }

  .eh__cs { border-top: 1px solid var(--lux-border); padding-top: var(--lux-space-1_5); }

  .eh__chips { display: flex; flex-wrap: wrap; gap: var(--lux-space-1); list-style: none; margin: 0; padding: 0; }
  .eh__chip {
    padding: var(--lux-space-1) var(--lux-space-2); border: 1px solid var(--lux-border);
    border-radius: var(--lux-radius-full);
    background: var(--lux-surface-2); font-size: var(--lux-text-xs); color: var(--lux-text);
  }
  .eh__chip--more { border-style: dashed; color: var(--lux-text-faint); }

  .eh__contracts { list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; gap: var(--lux-space-1_5); }
  .eh__contract {
    display: flex; flex-direction: column; gap: var(--lux-space-1);
    padding: var(--lux-space-1_5); border: 1px solid var(--lux-border); border-radius: var(--lux-radius-sm);
    background: var(--lux-surface-2); font-size: var(--lux-text-xs);
  }
  .eh__flows { width: 100%; margin-top: var(--lux-space-1); border-collapse: collapse; font-size: var(--lux-text-xs); }
  .eh__flows th, .eh__flows td { padding: var(--lux-space-1); text-align: right; }
  .eh__flows thead th { color: var(--lux-text-faint); font-weight: 600; }
  .eh__flows tbody th { text-align: left; font-weight: 600; color: var(--lux-text-muted); }
  .eh__flows td { font-variant-numeric: tabular-nums; }

  .eh__error {
    position: relative; padding: var(--lux-space-1_5) var(--lux-space-6) var(--lux-space-1_5) var(--lux-space-2);
    border: 1px solid var(--lux-danger-fg); border-radius: var(--lux-radius-sm);
    background: color-mix(in srgb, var(--lux-danger-fg) 8%, transparent);
    font-size: var(--lux-text-xs); line-height: 1.35; color: var(--lux-text);
  }
  .eh__error .eh__x { position: absolute; right: var(--lux-space-1); top: var(--lux-space-1); }
  .eh__error-engine { margin-top: var(--lux-space-1); font-size: var(--lux-text-xs); color: var(--lux-text-muted); }

  .eh__blocked {
    border-top: 1px solid var(--lux-border); padding-top: var(--lux-space-1_5);
    font-size: var(--lux-text-xs); color: var(--lux-text-faint);
  }
  .eh__blocked > summary { cursor: pointer; font-weight: 700; color: var(--lux-text-muted); }
  .eh__blocked-row { margin-top: var(--lux-space-1); line-height: 1.35; }
</style>
