<script lang="ts">
    /**
     * CAPEX & maintenance asset selection dialog: 15 checkboxes in two columns (8 left, 7 right), a close button, no
     * OK/Cancel — a tick takes effect immediately, so this component reports every change up and keeps no
     * copy of the state.
     *
     * Rows come from `capexAssets.ts`, mapped onto the engine's own 15-entry asset order. Which rows have
     * numbers is read off the payload the engine already sent: a row it didn't send, or sent with count 0, is
     * disabled with its reason in words — never drawn as a zero to fill a hole.
     *
     * Colour carries nothing: a ticked row is the check-mark shape plus a bold label; a disabled row is an
     * empty box, a faint label, and its written reason.
     */
    import { tick } from "svelte"
    import { t, tf } from "../../i18n/labels"
    import {
        CAPEX_ASSET_ROWS,
        capexRowModel,
        defaultIncludedAssets,
        toggleIncluded,
    } from "../../capexAssets"
    import type { CapexRowModel } from "../../capexAssets"
    import type { CapexMaintenanceAsset } from "lux-shared"

    let {
        open = false,
        assets = [],
        included = defaultIncludedAssets(),
        onchange,
        onclose,
        scopeLabel = "",
        idPrefix = "capexcfg",
    }: {
        /** Driven by the panel's existing `capexConfigOpen` boolean. */
        open?: boolean
        /** The payload's CAPEX & maintenance asset list — `costs.capexMaintenance.assets`, exactly as the engine sent it. */
        assets?: readonly CapexMaintenanceAsset[] | null
        /**
         * The keys that count in the total right now. The caller owns this state; the default is all 15 ticked,
         * so a mount that forgets to pass it shows the payload unfiltered instead of silently excluding assets.
         */
        included?: readonly string[]
        /** Fires with the complete new key list on every tick; the caller owns the state. */
        onchange?: (next: string[]) => void
        onclose?: () => void
        /** Optional: whose numbers these are ("the whole model", a connection id) — shown under the title. */
        scopeLabel?: string
        /** Set a second value when two of these live on one screen, so the element ids stay unique. */
        idPrefix?: string
    } = $props()

    const rows = $derived<CapexRowModel[]>(capexRowModel(assets, included))
    const left = $derived(rows.filter((row) => row.column === 1))
    const right = $derived(rows.filter((row) => row.column === 2))
    const servedCount = $derived(rows.filter((row) => !row.disabled).length)
    const includedCount = $derived(
        rows.filter((row) => row.state === "included").length,
    )
    const deadCount = $derived(rows.filter((row) => row.disabled).length)

    const titleId = $derived(`${idPrefix}-title`)
    const hintId = $derived(`${idPrefix}-hint`)

    let card = $state<HTMLDivElement | undefined>(undefined)
    let closeButton = $state<HTMLButtonElement | undefined>(undefined)
    $effect(() => {
        if (open) {
            void tick().then(() => closeButton?.focus())
        }
    })

    function toggle(key: string): void {
        onchange?.(toggleIncluded(included, key))
    }

    /** Escape closes; Tab stays inside the card (aria-modal is true, so the ring may not leak to the page). */
    function onKeydown(event: KeyboardEvent): void {
        if (event.key === "Escape") {
            event.stopPropagation()
            onclose?.()
            return
        }
        if (event.key !== "Tab" || !card) {
            return
        }
        const focusable = Array.from(
            card.querySelectorAll<HTMLElement>(
                'button, [href], input:not([disabled]), select, textarea, [tabindex]:not([tabindex="-1"])',
            ),
        ).filter((element) => element.offsetParent !== null)
        if (focusable.length === 0) {
            return
        }
        const first = focusable[0]
        const last = focusable[focusable.length - 1]
        const activeElement = document.activeElement
        if (!event.shiftKey && activeElement === last) {
            event.preventDefault()
            first?.focus()
        } else if (event.shiftKey && activeElement === first) {
            event.preventDefault()
            last?.focus()
        }
    }
</script>

{#snippet checkRow(row: CapexRowModel)}
    <!-- One check-box row. `data-state` is the machine-readable state for a test; the human-readable one is the
       tick, the label weight and (for a disabled row) the sentence behind it. -->
    <label
        class="cx__row"
        class:cx__row--dead={row.disabled}
        data-asset={row.key}
        data-state={row.state}
    >
        <input
            type="checkbox"
            class="cx__box"
            checked={row.state === "included"}
            disabled={row.disabled}
            aria-describedby={row.disabled
                ? `${idPrefix}-why-${row.key}`
                : undefined}
            onchange={() => toggle(row.key)}
        />
        <span class="cx__labels">
            <span class="cx__label">{t(row.labelKey)}</span>
            {#if row.disabled}
                <span class="cx__why" id={`${idPrefix}-why-${row.key}`}>
                    {row.reason}
                </span>
            {/if}
        </span>
    </label>
{/snippet}

{#if open}
    <!-- The scrim: a click on the backdrop itself closes (`target === currentTarget`, so a click inside the card
       is simply not the backdrop and needs no stopPropagation on the card). Both handlers sit here, so Escape
       works wherever the focus is inside the dialog and the card stays a plain non-interactive container. -->
    <div
        class="cx__scrim"
        data-testid="capex-config-scrim"
        role="presentation"
        onclick={(event) => {
            if (event.target === event.currentTarget) {
                onclose?.()
            }
        }}
        onkeydown={onKeydown}
    >
        <div
            bind:this={card}
            class="cx"
            role="dialog"
            aria-modal="true"
            aria-labelledby={titleId}
            aria-describedby={hintId}
            data-testid="capex-config-modal"
            tabindex="-1"
        >
            <button
                bind:this={closeButton}
                type="button"
                class="cx__close"
                data-testid="capex-config-close"
                aria-label={t("common.close")}
                onclick={() => onclose?.()}
            >
                <svg
                    viewBox="0 0 24 24"
                    width="16"
                    height="16"
                    fill="none"
                    stroke="currentColor"
                    stroke-width="2"
                    stroke-linecap="round"
                    aria-hidden="true"
                >
                    <path d="M6 6l12 12M18 6L6 18" />
                </svg>
            </button>

            <h2 class="cx__title" id={titleId}>{t("capex.dialog.title")}</h2>
            <p class="cx__hint" id={hintId}>{t("capex.dialog.hint")}</p>
            {#if scopeLabel}
                <p class="cx__scope">
                    {tf("capex.dialog.scope", { scope: scopeLabel })}
                </p>
            {/if}

            <div class="cx__cols">
                <div class="cx__col">
                    {#each left as row (row.key)}{@render checkRow(row)}{/each}
                </div>
                <div class="cx__col">
                    {#each right as row (row.key)}{@render checkRow(row)}{/each}
                </div>
            </div>

            <!-- The count in words, so the state of the dialog reads without looking at 15 boxes — and so the grey
           rows are explained once instead of fifteen times. All three numbers are counts of what the engine
           sent; none of them is a euro. -->
            <p class="cx__foot" data-testid="capex-config-count">
                {t("capex.dialog.countA")}
                <b>{includedCount}</b>
                {t("capex.dialog.countB")}
                <b>{servedCount}</b>
                {t("capex.dialog.countC")}
                {#if deadCount > 0}
                    {tf("capex.dialog.dead", { n: deadCount })}
                {/if}
                {#if servedCount > 0 && includedCount === 0}
                    {t("capex.dialog.noneTicked")}
                {/if}
            </p>
            <p class="cx__foot cx__foot--faint">
                {tf("capex.dialog.foot", { n: CAPEX_ASSET_ROWS.length })}
            </p>
        </div>
    </div>
{/if}

<style>
    /* Tokens only. --lux-surface flips to near-black in the dark theme, so this dialog follows the app. */
    .cx__scrim {
        position: fixed;
        inset: 0;
        z-index: var(--lux-z-drawer);
        display: grid;
        place-items: center;
        padding: var(--lux-space-4);
        background: color-mix(in srgb, var(--lux-bg) 62%, transparent);
        /* Literal duration, like Onboarding.svelte: --lux-transition is "140ms ease" and would repeat the timing
       function inside the animation shorthand. */
        animation: cxfade 0.32s ease both;
    }
    .cx {
        position: relative;
        width: min(560px, 100%);
        max-height: calc(var(--lux-window-h) - 2 * var(--lux-space-5));
        overflow-y: auto;
        padding: var(--lux-space-5) var(--lux-space-5) var(--lux-space-4);
        border: 1px solid var(--lux-border-strong);
        border-radius: var(--lux-radius-md);
        background: var(--lux-surface);
        box-shadow: var(--lux-shadow-3);
    }
    /* Same 32 px round icon button as the app header and the splash close, so it reads as one control family. */
    .cx__close {
        position: absolute;
        top: var(--lux-space-3);
        right: var(--lux-space-3);
        display: grid;
        place-items: center;
        width: 32px;
        height: 32px;
        border: 1px solid var(--lux-border);
        border-radius: var(--lux-radius-full);
        background: transparent;
        color: var(--lux-text-muted);
        cursor: pointer;
        transition:
            color var(--lux-transition),
            border-color var(--lux-transition);
    }
    .cx__close:hover {
        color: var(--lux-accent);
        border-color: var(--lux-accent-border);
    }

    .cx__title {
        margin: 0 var(--lux-space-7);
        font: 600 var(--lux-text-lg)/1.25 var(--lux-font-heading);
        color: var(--lux-text);
        text-align: center;
        text-wrap: balance;
    }
    .cx__hint {
        margin-top: var(--lux-space-2);
        font-size: var(--lux-text-xs);
        color: var(--lux-text-muted);
        text-align: center;
    }
    .cx__scope {
        margin-top: var(--lux-space-1);
        font-size: var(--lux-text-xs);
        color: var(--lux-text-faint);
        text-align: center;
    }

    /* 8 left / 7 right. Under 460px the two columns become one — the labels are long enough that side-by-side
     would truncate. */
    .cx__cols {
        display: grid;
        grid-template-columns: 1fr 1fr;
        gap: var(--lux-space-2) var(--lux-space-5);
        margin-top: var(--lux-space-5);
    }
    @media (max-width: 460px) {
        .cx__cols {
            grid-template-columns: 1fr;
        }
    }
    .cx__col {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-1);
        min-width: 0;
    }

    /* 30px clears the >=24px hit-target minimum — the same number Checkbox.svelte stands on. */
    .cx__row {
        display: flex;
        align-items: flex-start;
        gap: var(--lux-space-2);
        min-height: 30px;
        padding: var(--lux-space-1) 0;
        cursor: pointer;
    }
    .cx__row--dead {
        cursor: not-allowed;
    }
    .cx__box {
        flex: none;
        width: 18px;
        height: 18px;
        margin-top: 1px;
        accent-color: var(--lux-accent-fill);
    }
    .cx__labels {
        display: flex;
        flex-direction: column;
        min-width: 0;
    }
    /* Weight is the second cue next to the tick: a counted asset is bold, an un-ticked one is not, a disabled
     one is faint as well. Three cues, no hue among them. */
    .cx__label {
        font-family: var(--lux-font-body);
        font-size: var(--lux-text-sm);
        line-height: 1.25;
        color: var(--lux-text);
    }
    .cx__row[data-state="included"] .cx__label {
        font-weight: 700;
    }
    .cx__row[data-state="excluded"] .cx__label {
        font-weight: 400;
        color: var(--lux-text-muted);
    }
    .cx__row--dead .cx__label {
        font-weight: 400;
        color: var(--lux-text-faint);
    }
    .cx__why {
        margin-top: 1px;
        font-family: var(--lux-font-body);
        font-size: var(--lux-text-xs);
        line-height: 1.3;
        color: var(--lux-text-faint);
    }

    .cx__foot {
        margin-top: var(--lux-space-4);
        padding-top: var(--lux-space-3);
        border-top: 1px solid var(--lux-border);
        font-family: var(--lux-font-body);
        font-size: var(--lux-text-xs);
        line-height: 1.4;
        color: var(--lux-text-muted);
    }
    .cx__foot b {
        font-variant-numeric: tabular-nums;
        color: var(--lux-text);
    }
    .cx__foot--faint {
        margin-top: var(--lux-space-2);
        padding-top: 0;
        border-top: 0;
        color: var(--lux-text-faint);
    }

    @keyframes cxfade {
        from {
            opacity: 0;
        }
        to {
            opacity: 1;
        }
    }
    @media (prefers-reduced-motion: reduce) {
        .cx__scrim {
            animation: none;
        }
    }
</style>
