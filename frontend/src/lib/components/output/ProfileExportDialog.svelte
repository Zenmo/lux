<script lang="ts">
    /**
     * The Profielen export menu — ChartProfielen's `gr_exportMenu`, redrawn. The workbook itself is
     * `profileExport.ts`; this file is the markup and the dialog's own state.
     *
     * The asset-profile section shows only while electricity is ticked, as the original hid
     * `gr_exportAssetFlows` behind `checkbox_electricity`.
     *
     * Colour carries nothing: a ticked row is the tick plus a bold label, a disabled one an empty box and a
     * faint label.
     */
    import { tick, untrack } from "svelte"
    import SegmentedControl from "../common/SegmentedControl.svelte"
    import { t, tf } from "../../i18n/labels"
    import {
        defaultSelection,
        downloadProfileWorkbook,
        exportOptions,
    } from "../../profileExport"
    import type { ExportRow, ExportUnit } from "../../profileExport"
    import type { UiData } from "../../resultsUi"

    let {
        open = false,
        data,
        dataset = "",
        live = false,
        onclose,
    }: {
        open?: boolean
        /** The payload the chart behind this dialog is drawing — the export writes exactly that. */
        data: UiData
        /** Which dataset to read the members of a group from. Only the per-connection option needs it. */
        dataset?: string
        /** Is an engine answering? The per-connection option reads each member live, so without one it cannot run. */
        live?: boolean
        onclose?: () => void
    } = $props()

    /** The per-connection option's key in `picked`. Not a carrier and not an asset flow — see `selection`. */
    const PER_MEMBER = "perMember"

    const options = $derived(exportOptions(data))

    let picked = $state<string[]>([])
    let unit = $state<ExportUnit>("kWh")
    let busy = $state(false)
    let failed = $state(false)
    /** Counts the member reads, so a slow group export is not a frozen button. */
    let progress = $state<{ done: number; total: number } | null>(null)

    // Re-seeded on open, so unticking everything and closing does not leave the dialog empty next time.
    // `untrack` keeps it keyed on `open`: a recompute must not re-tick the rows under the reader.
    $effect(() => {
        if (!open) {
            return
        }
        untrack(() => {
            picked = defaultSelection(exportOptions(data))
            failed = false
        })
    })

    /** The series to write. [PER_MEMBER] is a choice about the workbook, not a column, so it is filtered out. */
    const selection = $derived(
        new Set(picked.filter((key) => key !== PER_MEMBER)),
    )
    /** Reads `picked`, not `selection`: the per-connection row is ticked but is not a series. */
    const isTicked = (key: string): boolean => picked.includes(key)
    const electricityPicked = $derived(selection.has("ELECTRICITY"))
    const canDownload = $derived(selection.size > 0 && !busy)

    /**
     * `checkbox_exportPerGCCoop`, at group scope only — an ExportRow so it draws through the same snippet.
     * Members are read live at download time (`profileExport.memberSheets`), so without an engine the option
     * is disabled rather than failing halfway through.
     */
    const members = $derived<{ id: string; label: string }[]>(
        (data.members ?? []).map((member) => ({
            id: member.id,
            label: member.label,
        })),
    )
    const perMemberRow = $derived<ExportRow | null>(
        (data.scope?.kind ?? "model") !== "coop"
            ? null
            : {
                  key: PER_MEMBER,
                  label: t("export.perMember"),
                  disabled: !live || members.length === 0,
                  reason:
                      !live || members.length === 0
                          ? t("export.perMember.needsEngine")
                          : "",
              },
    )
    const perMemberPicked = $derived(
        perMemberRow != null
            && !perMemberRow.disabled
            && picked.includes(PER_MEMBER),
    )

    function toggle(key: string): void {
        picked = picked.includes(key)
            ? picked.filter((one) => one !== key)
            : [...picked, key]
    }

    async function download(): Promise<void> {
        busy = true
        failed = false
        progress = null
        try {
            const perMember = perMemberPicked ? { dataset, members } : null
            await downloadProfileWorkbook(
                data,
                selection,
                unit,
                perMember,
                (done, total) => (progress = { done, total }),
            )
            onclose?.()
        } catch (error) {
            console.error("[profile-export] writing the workbook failed", error)
            failed = true
        } finally {
            busy = false
            progress = null
        }
    }

    /**
     * Move the dialog to `document.body`. Inside `<main>` — a stacking context at z-20 — the scrim's z-index
     * is scored within it, so the header (z-30) and the map buttons (z-26) draw over the card and keep taking
     * clicks. At body level the z-index means what it says. Same trap `App.svelte` notes for the portal.
     */
    function portal(node: HTMLElement): { destroy: () => void } {
        document.body.appendChild(node)
        return { destroy: () => node.remove() }
    }

    let card = $state<HTMLDivElement | undefined>(undefined)
    let closeButton = $state<HTMLButtonElement | undefined>(undefined)
    $effect(() => {
        if (open) {
            void tick().then(() => closeButton?.focus())
        }
    })

    /** Escape closes; Tab stays inside the card, since `aria-modal` alone does not hold the ring. */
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
                'button, input:not([disabled]), [tabindex]:not([tabindex="-1"])',
            ),
        ).filter((element) => element.offsetParent !== null)
        if (focusable.length === 0) {
            return
        }
        const first = focusable[0]
        const last = focusable[focusable.length - 1]
        if (!event.shiftKey && document.activeElement === last) {
            event.preventDefault()
            first?.focus()
        } else if (event.shiftKey && document.activeElement === first) {
            event.preventDefault()
            last?.focus()
        }
    }
</script>

{#snippet checkRow(row: ExportRow)}
    <label
        class="pe__row"
        class:pe__row--dead={row.disabled}
        data-key={row.key}
        data-state={row.disabled ? "dead" : isTicked(row.key) ? "on" : "off"}
    >
        <input
            type="checkbox"
            class="pe__box"
            checked={isTicked(row.key)}
            disabled={row.disabled || busy}
            aria-describedby={row.reason ? `pe-why-${row.key}` : undefined}
            onchange={() => toggle(row.key)}
        />
        <span class="pe__labels">
            <span class="pe__label">{row.label}</span>
            {#if row.reason}<span class="pe__why" id={`pe-why-${row.key}`}>
                    {row.reason}
                </span>{/if}
        </span>
    </label>
{/snippet}

{#if open}
    <div
        class="pe__scrim"
        data-testid="profile-export-scrim"
        role="presentation"
        use:portal
        onclick={(event) => {
            if (event.target === event.currentTarget) {
                onclose?.()
            }
        }}
        onkeydown={onKeydown}
    >
        <div
            bind:this={card}
            class="pe"
            role="dialog"
            aria-modal="true"
            aria-labelledby="pe-title"
            data-testid="profile-export-dialog"
            tabindex="-1"
        >
            <button
                bind:this={closeButton}
                type="button"
                class="pe__close"
                data-testid="profile-export-close"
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

            <h2 class="pe__title" id="pe-title">{t("export.title")}</h2>

            <h3 class="pe__section">{t("export.carriers")}</h3>
            <div class="pe__cols">
                {#each options.carriers as row (row.key)}{@render checkRow(
                        row,
                    )}{/each}
            </div>

            {#if electricityPicked}
                <h3 class="pe__section">{t("export.flows")}</h3>
                <div class="pe__cols">
                    {#each options.flows as row (row.key)}{@render checkRow(
                            row,
                        )}{/each}
                </div>
            {/if}

            {#if perMemberRow}
                <div class="pe__wide">{@render checkRow(perMemberRow)}</div>
            {/if}

            <div class="pe__foot">
                <span class="pe__unit">
                    <span class="pe__unitLabel" id="pe-unit">
                        {t("export.unit")}
                    </span>
                    <SegmentedControl
                        options={[
                            { value: "kWh", label: "kWh" },
                            { value: "kW", label: "kW" },
                        ]}
                        bind:value={unit}
                        ariaLabel={t("export.unit")}
                    />
                </span>
                <button
                    type="button"
                    class="pe__download"
                    data-testid="profile-export-download"
                    disabled={!canDownload}
                    onclick={download}
                >
                    {#if busy && progress}{tf("export.busyMember", {
                            done: progress.done,
                            total: progress.total,
                        })}
                    {:else if busy}{t("export.busy")}
                    {:else}{t("export.download")}{/if}
                </button>
            </div>

            {#if failed}
                <p class="pe__note pe__note--bad" role="alert">
                    {t("export.failed")}
                </p>
            {:else if picked.length === 0}
                <p class="pe__note">{t("export.nothingPicked")}</p>
            {/if}
        </div>
    </div>
{/if}

<style>
    .pe__scrim {
        position: fixed;
        inset: 0;
        z-index: var(--lux-z-drawer);
        display: grid;
        place-items: center;
        padding: var(--lux-space-4);
        background: color-mix(in srgb, var(--lux-bg) 62%, transparent);
        animation: pefade 0.18s ease both;
    }
    .pe {
        position: relative;
        width: min(620px, 100%);
        max-height: calc(100vh - 2 * var(--lux-space-5));
        overflow-y: auto;
        padding: var(--lux-space-5) var(--lux-space-5) var(--lux-space-4);
        border: 1px solid var(--lux-border-strong);
        border-radius: var(--lux-radius-md);
        background: var(--lux-surface);
        box-shadow: var(--lux-shadow-3);
    }
    .pe__close {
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
    .pe__close:hover {
        color: var(--lux-accent);
        border-color: var(--lux-accent-border);
    }

    .pe__title {
        margin: 0 var(--lux-space-7);
        font: 600 var(--lux-text-lg)/1.25 var(--lux-font-heading);
        color: var(--lux-text);
        text-align: center;
        text-wrap: balance;
    }
    .pe__section {
        margin: var(--lux-space-5) 0 var(--lux-space-2);
        font: 600 var(--lux-text-sm)/1.3 var(--lux-font-heading);
        color: var(--lux-text);
    }
    .pe__cols {
        display: grid;
        grid-template-columns: 1fr 1fr;
        gap: 0 var(--lux-space-5);
    }
    @media (max-width: 460px) {
        .pe__cols {
            grid-template-columns: 1fr;
        }
    }

    /* 30px clears the >=24px hit target — the same number Checkbox.svelte stands on. */
    .pe__row {
        display: flex;
        align-items: flex-start;
        gap: var(--lux-space-2);
        min-height: 30px;
        padding: var(--lux-space-1) 0;
        cursor: pointer;
    }
    .pe__row--dead {
        cursor: not-allowed;
    }
    .pe__wide {
        margin-top: var(--lux-space-4);
    }
    .pe__box {
        flex: none;
        width: 18px;
        height: 18px;
        margin-top: 1px;
        accent-color: var(--lux-accent-fill);
    }
    .pe__labels {
        display: flex;
        flex-direction: column;
        min-width: 0;
    }
    /* Weight is the second cue beside the tick, so the state reads in greyscale. */
    .pe__label {
        font: 400 var(--lux-text-sm)/1.25 var(--lux-font-body);
        color: var(--lux-text);
    }
    .pe__row[data-state="on"] .pe__label {
        font-weight: 700;
    }
    .pe__row[data-state="off"] .pe__label {
        color: var(--lux-text-muted);
    }
    .pe__row--dead .pe__label {
        color: var(--lux-text-faint);
    }
    .pe__why {
        margin-top: 1px;
        font: 400 var(--lux-text-xs)/1.3 var(--lux-font-body);
        color: var(--lux-text-faint);
    }

    .pe__foot {
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: var(--lux-space-4);
        flex-wrap: wrap;
        margin-top: var(--lux-space-5);
        padding-top: var(--lux-space-3);
        border-top: 1px solid var(--lux-border);
    }
    .pe__unit {
        display: inline-flex;
        align-items: center;
        gap: var(--lux-space-2);
    }
    .pe__unitLabel {
        font: 600 var(--lux-text-sm)/1 var(--lux-font-body);
        color: var(--lux-text);
    }
    .pe__download {
        padding: var(--lux-space-2) var(--lux-space-5);
        border: 1px solid var(--lux-accent-border);
        border-radius: var(--lux-radius-sm);
        background: var(--lux-accent-fill);
        color: var(--lux-on-accent);
        font: 700 var(--lux-text-sm)/1 var(--lux-font-body);
        cursor: pointer;
    }
    .pe__download:disabled {
        opacity: 0.45;
        cursor: not-allowed;
    }
    .pe__download:focus-visible {
        outline: 2px solid var(--lux-focus);
        outline-offset: 2px;
    }

    .pe__note {
        margin-top: var(--lux-space-2);
        font-size: var(--lux-text-xs);
        color: var(--lux-text-faint);
    }
    .pe__note--bad {
        color: var(--lux-danger-fg);
    }

    @keyframes pefade {
        from {
            opacity: 0;
        }
        to {
            opacity: 1;
        }
    }
    @media (prefers-reduced-motion: reduce) {
        .pe__scrim {
            animation: none;
        }
    }
</style>
