<script lang="ts">
    // Scenario save/load persists sliders and the scenario name to this browser's localStorage only — no
    // engine call, no server. Two tabs (save/load), each expanding its own sub-panel and collapsing again on a
    // second click. Deliberate deviations from the original: a slot can be deleted (on-device slots need
    // housekeeping somewhere), and an empty list disables the load button with an explanation instead of a
    // dead click. Never colour alone: the open tab is bold, underlined, and marked aria-expanded.
    import { t, tf } from "../../i18n/labels"
    import {
        SCENARIO_SLOT_NAME_MAX,
        deleteSlot,
        loadSlot,
        refreshSlots,
        saveSlot,
        slotExists,
        slotSize,
        slotState,
        slotWhen,
    } from "../../scenarioSlots.svelte"

    let { where = "dash" }: { where?: string } = $props()

    let slotTab = $state<"none" | "save" | "load">("none") // the original opens with both sub-panels collapsed
    let nameField = $state("")
    let pickedName = $state("")
    let saidGood = $state("") // last outcome sentence, reflecting what actually happened
    let confirmDelete = $state("") // the slot name awaiting a second click, so nothing is lost by one

    /** The selected slot: what the picker shows, falling back to the newest. */
    const pickedSlot = $derived(
        slotState.slots.find((s) => s.name === pickedName)
            ?? slotState.slots[0],
    )
    const slotCount = $derived(slotState.slots.length)
    const willOverwrite = $derived(slotExists(nameField))

    function openTab(tab: "save" | "load") {
        slotTab = slotTab === tab ? "none" : tab
        saidGood = ""
        slotState.error = ""
        confirmDelete = ""
        if (slotTab !== "none") {
            refreshSlots()
        } // another browser tab may have written since we last looked
    }

    /** Pluralizes the slider count in the outcome sentence. */
    const schuiven = (n: number) =>
        tf(n === 1 ? "ehub.slots.slider" : "ehub.slots.sliders", { n })

    function doSave() {
        const slot = saveSlot(nameField)
        saidGood = slot
            ? tf("ehub.slots.saved", {
                  name: slot.name,
                  sliders: schuiven(slotSize(slot)),
                  when: slotWhen(slot),
              })
            : ""
        if (slot) {
            pickedName = slot.name
        }
    }

    function doLoad() {
        const target = pickedSlot
        if (!target) {
            return
        }
        const report = loadSlot(target.name)
        if (!report) {
            saidGood = ""
            return
        }
        const total =
            report.applied + report.missing.length + report.outOfRange.length
        const parts = [
            tf("ehub.slots.setCount", {
                applied: report.applied,
                sliders: schuiven(total),
            }),
        ]
        // Named, not just counted: a skipped slider that stays nameless is a number nobody can check.
        if (report.missing.length > 0) {
            parts.push(
                tf("ehub.slots.skippedMissing", {
                    n: report.missing.length,
                    names: report.missing.join(", "),
                }),
            )
        }
        if (report.outOfRange.length > 0) {
            parts.push(
                tf("ehub.slots.skippedRange", {
                    n: report.outOfRange.length,
                    names: report.outOfRange.join(", "),
                }),
            )
        }
        // Only claim a recompute when something was actually posted; with nothing applied, nothing was sent.
        const tail = t(
            report.applied > 0
                ? "ehub.slots.tailRecomputed"
                : "ehub.slots.tailNothing",
        )
        saidGood = tf("ehub.slots.loaded", {
            name: target.name,
            parts: parts.join(" · "),
            tail,
        })
    }

    function doDelete() {
        const target = pickedSlot
        if (!target) {
            return
        }
        if (confirmDelete !== target.name) {
            confirmDelete = target.name
            return
        }
        deleteSlot(target.name)
        confirmDelete = ""
        pickedName = ""
        saidGood = tf("ehub.slots.deleted", { name: target.name })
    }
</script>

<!-- `where` only keeps the two rendered copies' input ids apart. -->
<div
    class="eh__slots"
    data-testid="ehub-slots"
    data-where={where}
    data-slots={slotCount}
    data-slot-tab={slotTab}
>
    <div class="eh__slot-tabs">
        <button
            type="button"
            class="eh__slot-tab"
            data-testid="ehub-slot-tab-save"
            aria-expanded={slotTab === "save"}
            onclick={() => openTab("save")}
        >
            {t("ehub.slots.tabSave")}
        </button>
        <button
            type="button"
            class="eh__slot-tab"
            data-testid="ehub-slot-tab-load"
            aria-expanded={slotTab === "load"}
            onclick={() => openTab("load")}
        >
            {t("ehub.slots.tabLoad")}
        </button>
    </div>

    {#if slotTab === "save"}
        <div class="eh__slot-body">
            <label class="eh__hint" for={`ehub-slot-name-${where}`}>
                {t("ehub.slots.nameHint")}
            </label>
            <div class="eh__field">
                <input
                    id={`ehub-slot-name-${where}`}
                    class="eh__input"
                    type="text"
                    data-testid="ehub-slot-name"
                    maxlength={SCENARIO_SLOT_NAME_MAX}
                    placeholder={t("ehub.slots.namePlaceholder")}
                    bind:value={nameField}
                />
                <!-- Disabled for now, same treatment as other blocked controls; the handler stays wired so
             re-enabling later is a one-line change. -->
                <button
                    type="button"
                    class="eh__icon-btn"
                    data-testid="ehub-slot-save"
                    disabled
                    title={t("ehub.slots.original")}
                    onclick={doSave}
                >
                    <svg
                        viewBox="0 0 24 24"
                        width="14"
                        height="14"
                        fill="none"
                        stroke="currentColor"
                        stroke-width="2"
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        aria-hidden="true"
                    >
                        <path d="M5 4h11l3 3v13H5z" />
                        <path d="M9 4v5h6V4" />
                        <path d="M9 20v-5h6v5" />
                    </svg>
                    {t(
                        willOverwrite
                            ? "ehub.slots.overwrite"
                            : "ehub.slots.save",
                    )}
                </button>
            </div>
            {#if willOverwrite}
                <p class="eh__hint" data-testid="ehub-slot-overwrite">
                    {t("ehub.slots.overwriteNote")}
                </p>
            {/if}
        </div>
    {/if}

    {#if slotTab === "load"}
        <div class="eh__slot-body">
            <label class="eh__hint" for={`ehub-slot-pick-${where}`}>
                {t("ehub.slots.pickHint")}
            </label>
            <div class="eh__field">
                <select
                    id={`ehub-slot-pick-${where}`}
                    class="eh__select"
                    data-testid="ehub-slot-pick"
                    disabled={slotCount === 0}
                    value={pickedSlot?.name ?? ""}
                    onchange={(e) => {
                        pickedName = e.currentTarget.value
                        confirmDelete = ""
                    }}
                >
                    {#if slotCount === 0}
                        <option value="">{t("ehub.slots.none")}</option>
                    {:else}
                        {#each slotState.slots as s (s.name)}<option
                                value={s.name}
                            >
                                {s.name}
                            </option>{/each}
                    {/if}
                </select>
                <button
                    type="button"
                    class="eh__icon-btn"
                    data-testid="ehub-slot-load"
                    disabled
                    title={t("ehub.slots.original")}
                    onclick={doLoad}
                >
                    <svg
                        viewBox="0 0 24 24"
                        width="14"
                        height="14"
                        fill="none"
                        stroke="currentColor"
                        stroke-width="2"
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        aria-hidden="true"
                    >
                        <path d="M12 4v11M7 11l5 5 5-5" />
                        <path d="M5 17.5V20h14v-2.5" />
                    </svg>
                    {t("ehub.slots.load")}
                </button>
            </div>
            {#if pickedSlot}
                <p class="eh__slot-meta" data-testid="ehub-slot-meta">
                    {tf("ehub.slots.meta", {
                        when: slotWhen(pickedSlot),
                        sliders: schuiven(slotSize(pickedSlot)),
                        scenario:
                            pickedSlot.scenario
                            ?? t("ehub.slots.unknownScenario"),
                    })}
                </p>
                <button
                    type="button"
                    class="eh__btn eh__btn--danger eh__btn--wide"
                    data-testid="ehub-slot-delete"
                    onclick={doDelete}
                >
                    {t(
                        confirmDelete === pickedSlot.name
                            ? "ehub.slots.confirmDelete"
                            : "ehub.slots.delete",
                    )}
                </button>
            {:else}
                <p class="eh__hint" data-testid="ehub-slot-empty">
                    {t("ehub.slots.empty")}
                </p>
            {/if}
        </div>
    {/if}

    {#if saidGood}
        <p class="eh__said" data-testid="ehub-slot-said">
            <b>{t("ehub.slots.ok")}</b>
            {saidGood}
        </p>
    {/if}
    {#if slotState.error}
        <p
            class="eh__said eh__said--bad"
            role="alert"
            data-testid="ehub-slot-error"
        >
            <b>{t("ehub.slots.failed")}</b>
            {slotState.error}
        </p>
    {/if}
    {#if !slotState.connected}
        <p class="eh__note" data-testid="ehub-slots-disconnected">
            {t("ehub.slots.disconnected")}
        </p>
    {/if}
</div>

<style>
    .eh__slots {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-1_5);
        margin-top: var(--lux-space-1);
        padding: var(--lux-space-2);
        border: 1px solid var(--lux-border);
        border-radius: var(--lux-radius-sm);
        background: var(--lux-surface);
    }
    .eh__slot-tabs {
        display: flex;
        gap: var(--lux-space-1);
    }
    /* The open tab's 2px underline plus a weight jump to 800 make it read in greyscale too. */
    .eh__slot-tab {
        flex: 1;
        padding: var(--lux-space-1_5) var(--lux-space-2);
        border: 1px solid var(--lux-border);
        border-bottom: 2px solid transparent;
        /* House corner shape. MUST stay written out: `var(--lux-radius-sm) var(--lux-radius-sm) 0 0` expands to
       ten values, which makes the browser drop the whole declaration and square all four corners — see the
       trap note in lux-tokens.css. Tab: bottom edge joins the body below, so only the top corners round, and
       the free top-right one goes square. */
        border-radius: 6px 0 0 0;
        background: transparent;
        color: var(--lux-text-muted);
        font-size: var(--lux-text-xs);
        font-weight: 600;
        cursor: pointer;
    }
    .eh__slot-tab:hover {
        border-color: var(--lux-accent-border);
        color: var(--lux-accent-strong);
    }
    .eh__slot-tab[aria-expanded="true"] {
        border-bottom-color: var(--lux-accent-fill);
        background: var(--lux-accent-subtle);
        color: var(--lux-accent-strong);
        font-weight: 800;
    }
    .eh__slot-body {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-1_5);
    }
    .eh__field {
        display: flex;
        gap: var(--lux-space-1);
        align-items: stretch;
    }
    .eh__input,
    .eh__select {
        flex: 1;
        min-width: 0;
        padding: var(--lux-space-1) var(--lux-space-1_5);
        border: 1px solid var(--lux-border-strong);
        border-radius: var(--lux-radius-sm);
        background: var(--lux-surface);
        color: var(--lux-text);
        font-size: var(--lux-text-xs);
    }
    .eh__input:focus-visible,
    .eh__select:focus-visible {
        outline: 2px solid var(--lux-accent-fill);
        outline-offset: 1px;
    }
    .eh__select:disabled {
        opacity: 0.55;
    }
    /* Icon and word together, so the action never rests on a glyph alone. */
    .eh__icon-btn {
        display: inline-flex;
        align-items: center;
        gap: var(--lux-space-1);
        flex: none;
        padding: var(--lux-space-1) var(--lux-space-2);
        border: 1px solid var(--lux-accent-fill);
        border-radius: var(--lux-radius-sm);
        background: var(--lux-accent-fill);
        color: var(--lux-on-accent);
        font-size: var(--lux-text-xs);
        font-weight: 800;
        cursor: pointer;
    }
    .eh__icon-btn:hover:not(:disabled) {
        background: var(--lux-accent-fill-hover);
        border-color: var(--lux-accent-fill-hover);
    }
    .eh__icon-btn:disabled {
        opacity: 0.45;
        cursor: not-allowed;
    }
    .eh__slot-meta {
        font-size: var(--lux-text-xs);
        line-height: 1.35;
        color: var(--lux-text-muted);
    }
    /* Outcome sentence: the word ("Success:"/"Failed:") plus the bar's thickness carry the meaning, so it
     still reads in greyscale. */
    .eh__said {
        padding-left: var(--lux-space-1_5);
        border-left: 3px solid var(--lux-accent-fill);
        font-size: var(--lux-text-xs);
        line-height: 1.35;
        color: var(--lux-text-muted);
    }
    .eh__said--bad {
        border-left-color: var(--lux-danger-fg);
        border-left-style: double;
        border-left-width: 4px;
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
    .eh__btn--danger {
        border-color: var(--lux-danger-fg);
        color: var(--lux-danger-fg);
        background: transparent;
    }
    .eh__btn--wide {
        width: 100%;
        flex: none;
        margin-top: var(--lux-space-1);
    }
</style>
