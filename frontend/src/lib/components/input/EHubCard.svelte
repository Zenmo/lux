<script lang="ts">
    // The e-hub content, rendered as the BODY of ControlPanel's context card (the card shell draws the header
    // and icon, same as every other type card). While a selection is running, the map keeps its own banner
    // (EHubSelectionBanner) and this rail is dimmed by App.svelte's filter blocker.
    //
    // Every row renders from the `EHUB_CONTROLS` registry in lib/ehub.svelte.ts — no control id is hardcoded in
    // this markup's logic, so an unservable row just shows disabled with its reason. The "Remove all" chip
    // reflects the engine's own has-any-contract flag rather than local session state, so it survives a reload.
    import { t, tf } from "../../i18n/labels"
    import { EHUB_CONTROLS, ehubState } from "../../ehub.svelte"
    import { slotState } from "../../scenarioSlots.svelte"
    import BigActionButton from "../common/BigActionButton.svelte"
    import ScenarioSlotsPanel from "./ScenarioSlotsPanel.svelte"
    import CapacitySharingContractsList from "./CapacitySharingContractsList.svelte"

    let {
        onstart,
        onaddnfato,
        onremoveall,
        onfinalize,
        onreconfigure,
        onexit,
        onviewpair,
        ondismisserror,
    }: {
        onstart?: () => void
        onaddnfato?: () => void
        onremoveall?: () => void
        onfinalize?: () => void
        onreconfigure?: () => void
        onexit?: () => void
        onviewpair?: (receivingId: string, sendingId: string) => void
        ondismisserror?: () => void
    } = $props()

    const byId = (id: string) => EHUB_CONTROLS.find((c) => c.id === id)!
    const start = byId("button_startEHub")
    const loadScenario = byId("gr_scenarioLoadingButton")
    const addNfato = byId("gr_energieHubButton")
    const removeAll = byId("gr_removeCapacitySharingContracts")

    const MEMBERS_SHOWN = 9 // shows up to 9 names, then "+ N others"
    const shownMembers = $derived(ehubState.members.slice(0, MEMBERS_SHOWN))
    const otherMembers = $derived(
        Math.max(0, ehubState.members.length - MEMBERS_SHOWN),
    )

    /** While a selection is running, its own refusal banner lives on the map, not here. */
    const selecting = $derived(ehubState.phase === "SELECTING")

    const slotCount = $derived(slotState.slots.length)
</script>

<div
    class="eh"
    data-testid="ehub-card"
    data-phase={ehubState.phase}
    data-tab={ehubState.tab}
    data-contracts={ehubState.contracts.length}
    data-has-contracts={ehubState.hasContracts}
    data-members={ehubState.members.length}
>
    <!-- A refusal, with the engine's own detail sentence underneath when there is one. Both dialog colour
       tokens are theme-independent, so it reads the same in dark mode. -->
    {#if ehubState.error && !selecting}
        <div
            class="eh__error"
            role="alert"
            data-testid="ehub-error"
            data-error-key={ehubState.error.key}
        >
            <p>{t(ehubState.error.key)}</p>
            {#if ehubState.error.detail}
                <p class="eh__error-engine">
                    <b>{t("ehub.error.engine")}</b>
                    <span data-testid="ehub-error-engine">
                        {ehubState.error.detail}
                    </span>
                </p>
            {/if}
            <div class="eh__error-act">
                <button
                    type="button"
                    class="eh__confirm"
                    title={t("ehub.error.dismiss")}
                    onclick={() => ondismisserror?.()}
                >
                    Bevestig
                </button>
            </div>
        </div>
    {/if}

    {#if ehubState.phase === "ACTIVE"}
        <!-- Dashboard: actions first, then save/load, then member names. -->
        <div class="eh__row">
            <button
                type="button"
                class="eh__btn"
                data-testid="ehub-reconfigure"
                onclick={() => onreconfigure?.()}
            >
                {t("ehub.dashboard.reconfigure")}
            </button>
            <button
                type="button"
                class="eh__btn"
                data-testid="ehub-exit"
                onclick={() => onexit?.()}
            >
                {t("ehub.dashboard.exit")}
            </button>
        </div>

        <p class="eh__sub">{t("ehub.dashboard.saveLoad")}</p>
        <ScenarioSlotsPanel where="dash" />

        <p class="eh__sub">{t("ehub.dashboard.members")}</p>
        <ul class="eh__chips" data-testid="ehub-members">
            {#each shownMembers as id (id)}<li class="eh__chip">{id}</li>{/each}
            {#if otherMembers > 0}<li class="eh__chip eh__chip--more">
                    {tf("ehub.dashboard.others", { n: otherMembers })}
                </li>{/if}
        </ul>
        <p class="eh__hint">{t("ehub.dashboard.collective")}</p>
    {:else}
        <!-- Shown both idle and while a selection is running; the running state is dimmed by App.svelte's filter
         blocker, not hidden. -->
        <BigActionButton
            variant="go"
            testid="ehub-start"
            controlId={start.id}
            disabled={!start.served || selecting}
            onclick={() => onstart?.()}
            label={t(start.labelKey)}
            sublabel={t(start.subLabelKey!)}
        >
            {#snippet icon()}
                <svg
                    viewBox="0 0 24 24"
                    width="15"
                    height="15"
                    fill="none"
                    stroke="currentColor"
                    stroke-width="2.5"
                    stroke-linecap="round"
                >
                    <path d="M12 5v14M5 12h14" />
                </svg>
            {/snippet}
        </BigActionButton>

        <!-- Disabled for now; the reason is in the title so hovering still explains it. The subtitle already
         names this device's slot count. -->
        <BigActionButton
            variant="grey"
            testid="ehub-load-scenario"
            controlId={loadScenario.id}
            disabled
            title={t(loadScenario.noteKey!)}
            label={t(loadScenario.labelKey)}
            sublabel={`${t(loadScenario.subLabelKey!)} — ${
                slotCount === 0
                    ? t("ehub.slots.noneOnDevice")
                    : tf("ehub.slots.countOnDevice", { n: slotCount })
            }`}
        >
            {#snippet icon()}
                <svg
                    viewBox="0 0 24 24"
                    width="15"
                    height="15"
                    fill="none"
                    stroke="currentColor"
                    stroke-width="2"
                    stroke-linecap="round"
                    stroke-linejoin="round"
                >
                    <path d="M12 4v11M7 11l5 5 5-5" />
                    <path d="M5 17.5V20h14v-2.5" />
                </svg>
            {/snippet}
        </BigActionButton>

        <!-- Same two strings as the map banner, so nothing new is invented here. -->
        {#if selecting}
            <p class="eh__note" data-testid="ehub-card-selecting">
                {t("ehub.selection.prompt")} — {tf("ehub.selection.count", {
                    n: ehubState.members.length,
                })}
            </p>
        {/if}
    {/if}

    <div class="eh__cs">
        <p class="eh__sub">
            <span class="eh__ico" aria-hidden="true">
                <svg
                    viewBox="0 0 24 24"
                    width="14"
                    height="14"
                    fill="none"
                    stroke="currentColor"
                    stroke-width="2"
                    stroke-linecap="round"
                    stroke-linejoin="round"
                >
                    <circle cx="18" cy="5" r="3" />
                    <circle cx="6" cy="12" r="3" />
                    <circle cx="18" cy="19" r="3" />
                    <path d="M8.6 13.5l6.8 4M15.4 6.5l-6.8 4" />
                </svg>
            </span>
            {t("ehub.capacitySharing.header")}
        </p>
        <div class="eh__ato">
            <p class="eh__hint">{t("ehub.capacitySharing.subtitle")}</p>
            <div class="eh__row">
                <button
                    type="button"
                    class="eh__btn eh__btn--on"
                    data-testid="ehub-add-nfato"
                    data-control-id={addNfato.id}
                    disabled={!addNfato.served || ehubState.busy || selecting}
                    onclick={() => onaddnfato?.()}
                >
                    + {t(addNfato.labelKey)}
                </button>
                <!-- Visible whenever the engine reports any contract, not just this session's own actions. -->
                {#if ehubState.hasContracts}
                    <button
                        type="button"
                        class="eh__btn eh__btn--danger"
                        data-testid="ehub-remove-all"
                        data-control-id={removeAll.id}
                        disabled={ehubState.busy || selecting}
                        onclick={() => onremoveall?.()}
                    >
                        {t(removeAll.labelKey)}
                    </button>
                {/if}
            </div>
        </div>
    </div>

    <CapacitySharingContractsList
        contracts={ehubState.contracts}
        flows={ehubState.flows}
        {onviewpair}
    />
</div>

<style>
    /* This card has no shell of its own — ControlPanel's `.z1-card` supplies the border, background tint and
     title, the same as the other type cards. */
    .eh {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-1_5);
    }

    .eh__sub {
        display: flex;
        align-items: center;
        gap: var(--lux-space-1_5);
        margin-top: var(--lux-space-1);
        font: 700 var(--lux-text-xs)/1.2 var(--lux-font-heading);
        letter-spacing: 0.06em;
        color: var(--lux-text-muted);
    }
    .eh__ico {
        display: inline-flex;
        flex: none;
        align-items: center;
        color: var(--lux-accent);
    }
    .eh__sub .eh__ico {
        color: var(--lux-text-muted);
    }
    .eh__hint {
        font-size: var(--lux-text-xs);
        line-height: 1.35;
        color: var(--lux-text-faint);
    }
    .eh__note {
        font-size: var(--lux-text-xs);
        line-height: 1.35;
        color: var(--lux-text-faint);
        border-left: 2px solid var(--lux-border);
        padding-left: var(--lux-space-1_5);
    }

    .eh__row {
        display: flex;
        gap: var(--lux-space-1);
    }
    .eh__btn {
        flex: 1;
        padding: var(--lux-space-1_5) var(--lux-space-2);
        border: 1px solid var(--lux-border);
        border-radius: var(--lux-radius-sm);
        background: var(--lux-surface);
        color: var(--lux-text-muted);
        font-size: var(--lux-text-xs);
        font-weight: 600;
        cursor: pointer;
    }
    .eh__btn:hover:not(:disabled) {
        border-color: var(--lux-accent-border);
        color: var(--lux-accent-strong);
    }
    .eh__btn:disabled {
        opacity: 0.45;
        cursor: not-allowed;
    }
    /* On-state: fill + border + weight jump, three cues, so it reads without colour. */
    .eh__btn--on {
        background: var(--lux-accent-fill);
        border-color: var(--lux-accent-fill);
        color: var(--lux-on-accent);
        font-weight: 800;
    }
    .eh__btn--on:hover:not(:disabled) {
        background: var(--lux-accent-fill-hover);
        color: var(--lux-on-accent);
    }
    .eh__btn--danger {
        border-color: var(--lux-danger-fg);
        color: var(--lux-danger-fg);
        background: transparent;
    }

    /* Light container around the two capacity-sharing buttons. */
    .eh__ato {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-1_5);
        margin-top: var(--lux-space-1);
        padding: var(--lux-space-2);
        border: 1px solid var(--lux-border);
        border-radius: var(--lux-radius-sm);
        background: var(--lux-surface);
    }

    .eh__cs {
        border-top: 1px solid var(--lux-border);
        padding-top: var(--lux-space-1_5);
    }

    .eh__chips {
        display: flex;
        flex-wrap: wrap;
        gap: var(--lux-space-1);
        list-style: none;
        margin: 0;
        padding: 0;
    }
    .eh__chip {
        padding: var(--lux-space-1) var(--lux-space-2);
        border: 1px solid var(--lux-border);
        border-radius: var(--lux-radius-full);
        background: var(--lux-surface);
        font-size: var(--lux-text-xs);
        color: var(--lux-text);
    }
    .eh__chip--more {
        border-style: dashed;
        color: var(--lux-text-faint);
    }

    /* Both dialog colour tokens are theme-independent, so this reads the same in light and dark. */
    .eh__error {
        padding: var(--lux-space-2);
        border: 1px solid
            color-mix(
                in srgb,
                var(--lux-warning-dialog-fg) 25%,
                var(--lux-warning-dialog-bg)
            );
        border-radius: var(--lux-radius-sm);
        background: var(--lux-warning-dialog-bg);
        font-size: var(--lux-text-xs);
        line-height: 1.35;
        color: var(--lux-warning-dialog-fg);
    }
    .eh__error-engine {
        margin-top: var(--lux-space-1);
        font-size: var(--lux-text-xs);
        color: color-mix(
            in srgb,
            var(--lux-warning-dialog-fg) 78%,
            var(--lux-warning-dialog-bg)
        );
    }
    .eh__error-act {
        display: flex;
        justify-content: flex-end;
        margin-top: var(--lux-space-1_5);
    }
    .eh__confirm {
        padding: var(--lux-space-1) var(--lux-space-3);
        border: 1px solid
            color-mix(
                in srgb,
                var(--lux-warning-dialog-fg) 45%,
                var(--lux-warning-dialog-bg)
            );
        border-radius: var(--lux-radius-sm);
        background: transparent;
        color: var(--lux-warning-dialog-fg);
        font-size: var(--lux-text-xs);
        font-weight: 800;
        cursor: pointer;
    }
    .eh__confirm:hover {
        background: color-mix(
            in srgb,
            var(--lux-warning-dialog-fg) 12%,
            var(--lux-warning-dialog-bg)
        );
    }

    .eh__blocked {
        border-top: 1px solid var(--lux-border);
        padding-top: var(--lux-space-1_5);
        font-size: var(--lux-text-xs);
        color: var(--lux-text-faint);
    }
    .eh__blocked > summary {
        cursor: pointer;
        font-weight: 700;
        color: var(--lux-text-muted);
    }
    .eh__blocked-row {
        margin-top: var(--lux-space-1);
        line-height: 1.35;
    }
    .eh__blocked-extra {
        display: block;
        margin-top: 2px;
        color: var(--lux-text-muted);
        font-weight: 600;
    }
</style>
