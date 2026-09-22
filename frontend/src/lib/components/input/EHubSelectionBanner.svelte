<script lang="ts">
    // Shown as a banner across the top of the map while a selection is in progress, not in the left rail — the
    // rest of the e-hub content lives in EHubCard.svelte. Clicking the map during selection shares the filter
    // panel's click handling, so nothing else of that panel needs to render here. The left rail's dimming is
    // App.svelte's filter blocker, which already fires on phase === 'SELECTING'.
    //
    // The refusal dialog lives here rather than on the card, because the button that can refuse (start energy
    // hub) is on this band. It renders inline next to that button, with no backdrop and no click-blocker.
    import { t, tf } from "../../i18n/labels"
    import { ehubState } from "../../ehub.svelte"

    let {
        onfinalize,
        oncancelselection,
        ondismisserror,
    }: {
        onfinalize?: () => void
        oncancelselection?: () => void
        ondismisserror?: () => void
    } = $props()
</script>

<aside
    class="ehb pointer-events-auto"
    data-testid="ehub-selection-banner"
    data-phase={ehubState.phase}
    data-members={ehubState.members.length}
>
    <div class="ehb__head">
        <span class="ehb__ico" aria-hidden="true">
            <!-- A pointer icon, not the filter funnel — this banner isn't the filter panel, even though clicks
           share its handling. -->
            <svg
                viewBox="0 0 24 24"
                width="16"
                height="16"
                fill="none"
                stroke="currentColor"
                stroke-width="2"
                stroke-linecap="round"
                stroke-linejoin="round"
            >
                <path d="M5 3l6 17 2.2-6.8L20 11z" />
            </svg>
        </span>
        <h2 class="ehb__title">{t("ehub.title.selection")}</h2>
    </div>

    {#if ehubState.error}
        <div
            class="ehb__error"
            role="alert"
            data-testid="ehub-error"
            data-error-key={ehubState.error.key}
        >
            <p>{t(ehubState.error.key)}</p>
            {#if ehubState.error.detail}
                <p class="ehb__error-engine">
                    <b>{t("ehub.error.engine")}</b>
                    <span data-testid="ehub-error-engine">
                        {ehubState.error.detail}
                    </span>
                </p>
            {/if}
            <div class="ehb__error-act">
                <button
                    type="button"
                    class="ehb__confirm"
                    title={t("ehub.error.dismiss")}
                    onclick={() => ondismisserror?.()}
                >
                    Bevestig
                </button>
            </div>
        </div>
    {/if}

    <div class="ehb__body">
        <div class="ehb__say">
            <p class="ehb__prompt" data-testid="ehub-selection-prompt">
                {t("ehub.selection.prompt")}
            </p>
            <p class="ehb__hint" data-testid="ehub-selection-count">
                {tf("ehub.selection.count", { n: ehubState.members.length })}
            </p>
            {#if ehubState.members.length < 2}
                <p class="ehb__hint">{t("ehub.selection.needTwo")}</p>
            {/if}
        </div>
        <div class="ehb__act">
            <button
                type="button"
                class="ehb__btn ehb__btn--go"
                data-testid="ehub-finalize"
                disabled={ehubState.members.length < 2}
                onclick={() => onfinalize?.()}
            >
                {t("ehub.selection.finalize")}
            </button>
            <button
                type="button"
                class="ehb__btn"
                data-testid="ehub-cancel-selection"
                onclick={() => oncancelselection?.()}
            >
                {t("ehub.selection.cancel")}
            </button>
        </div>
    </div>
</aside>

<style>
    /* A floating band across the top of the map, level with the rails, between the filter button in the
     top-left corner and the legend's flap at the top-right.
     Ink: --lux-on-accent on --lux-accent-fill measures 4.86:1, and both tokens are the same hex in either
     theme, so this band reads identically in light and dark. */
    .ehb {
        position: fixed;
        left: var(--lux-space-3);
        right: var(--lux-space-3);
        top: var(--lux-header-offset);
        z-index: 26;
        max-height: min(
            46vh,
            calc(100vh - var(--lux-header-offset) - var(--lux-space-5))
        );
        overflow-y: auto;
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-1_5);
        padding: var(--lux-space-3);
        border: 1px solid var(--lux-accent-fill);
        border-radius: var(--lux-radius-md);
        background: color-mix(in srgb, var(--lux-accent-fill) 94%, transparent);
        backdrop-filter: blur(8px);
    }
    /* Clear of the docked rails, like the filter panel and the overlay strip. */
    @media (min-width: 1024px) {
        .ehb {
            /* Right of the filter button in the map's top-left corner and short of the legend's flap at its
         top-right edge — both sit at this same height. */
            left: calc(
                var(--lux-dock-left-clear) + var(--lux-map-control) +
                    var(--lux-zone-gap)
            );
            right: auto;
            width: min(
                560px,
                calc(
                    100vw - var(--lux-dock-left-clear) -
                        var(--lux-dock-right-clear) - var(--lux-map-control) -
                        var(--lux-map-tab) - 2 * var(--lux-zone-gap)
                )
            );
        }
    }

    .ehb__head {
        display: flex;
        align-items: center;
        gap: var(--lux-space-2);
        padding-bottom: var(--lux-space-2);
        border-bottom: 1px solid
            color-mix(in srgb, var(--lux-on-accent) 35%, transparent);
    }
    .ehb__title {
        flex: 1;
        min-width: 0;
        font-family: var(--lux-font-display);
        font-size: var(--lux-text-lg);
        line-height: 1.2;
        text-transform: uppercase;
        letter-spacing: 0.06em;
        color: var(--lux-on-accent);
    }
    .ehb__ico {
        display: inline-flex;
        flex: none;
        align-items: center;
        color: var(--lux-on-accent);
    }

    /* Two halves: what to do on the left, the action on the right. */
    .ehb__body {
        display: flex;
        flex-wrap: wrap;
        align-items: flex-start;
        gap: var(--lux-space-3);
    }
    .ehb__say {
        flex: 1 1 220px;
        min-width: 0;
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-1);
    }
    .ehb__act {
        flex: 0 0 auto;
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-1);
        min-width: 170px;
    }

    .ehb__prompt {
        font-size: var(--lux-text-sm);
        font-weight: 700;
        color: var(--lux-on-accent);
    }
    .ehb__hint {
        font-size: var(--lux-text-xs);
        line-height: 1.35;
        color: var(--lux-on-accent);
    }

    /* Outline button, white on the band. */
    .ehb__btn {
        padding: var(--lux-space-1_5) var(--lux-space-2);
        border: 1px solid
            color-mix(in srgb, var(--lux-on-accent) 60%, transparent);
        border-radius: var(--lux-radius-sm);
        background: transparent;
        color: var(--lux-on-accent);
        font-size: var(--lux-text-xs);
        font-weight: 600;
        cursor: pointer;
    }
    .ehb__btn:hover:not(:disabled) {
        background: color-mix(in srgb, var(--lux-on-accent) 16%, transparent);
        border-color: var(--lux-on-accent);
    }
    .ehb__btn:disabled {
        opacity: 0.45;
        cursor: not-allowed;
    }
    /* White fill, teal ink — an inversion that makes this the loudest thing on the band, so it also gets the
     display face. Must come after the .ehb__btn rules above (same specificity, source order wins). */
    .ehb__btn--go {
        padding: var(--lux-space-2) var(--lux-space-3);
        background: var(--lux-on-accent);
        border-color: var(--lux-on-accent);
        color: var(--lux-accent-fill);
        font-family: var(--lux-font-display);
        font-size: var(--lux-text-sm);
        text-transform: uppercase;
        letter-spacing: 0.06em;
    }
    .ehb__btn--go:hover:not(:disabled) {
        background: var(--lux-on-accent);
        border-color: var(--lux-on-accent);
        color: var(--lux-accent-fill-hover);
    }

    /* Both dialog colour tokens are theme-independent, so this reads the same in light and dark. */
    .ehb__error {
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
    .ehb__error-engine {
        margin-top: var(--lux-space-1);
        font-size: var(--lux-text-xs);
        color: color-mix(
            in srgb,
            var(--lux-warning-dialog-fg) 78%,
            var(--lux-warning-dialog-bg)
        );
    }
    .ehb__error-act {
        display: flex;
        justify-content: flex-end;
        margin-top: var(--lux-space-1_5);
    }
    .ehb__confirm {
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
    .ehb__confirm:hover {
        background: color-mix(
            in srgb,
            var(--lux-warning-dialog-fg) 12%,
            var(--lux-warning-dialog-bg)
        );
    }
</style>
