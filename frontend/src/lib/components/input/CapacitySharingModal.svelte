<script lang="ts">
    // The eight capacity-sharing controls come from the engine (GET /capacity-sharing), each with its own
    // min/max/step/default; this component only supplies label keys and renders whatever it's handed, split
    // into Week/Weekend columns by the control's own `column` field.
    //
    // No control has a per-change callback — sliders are read only at confirm time, so moving one posts
    // nothing; the whole panel is one batched submit.
    import SegmentedControl from "../common/SegmentedControl.svelte"
    import { t, tf } from "../../i18n/labels"
    import {
        DIRECTION,
        WEEKEND_DISTINCTION,
        ehubState,
    } from "../../ehub.svelte"
    import type { EHubControlDef } from "../../ehub.svelte"
    import type { CapacitySharingControl } from "lux-shared"
    import { EHUB_CONTROLS } from "../../ehub.svelte"

    let {
        gcOptions = [] as readonly { id: string; type?: string }[],
        onconfirm,
        oncancel,
    }: {
        /** Every connection the engine serves — the dropdown fallback for the map click. */
        gcOptions?: readonly { id: string; type?: string }[]
        onconfirm?: () => void
        oncancel?: () => void
    } = $props()

    const defOf = (id: string): EHubControlDef | undefined =>
        EHUB_CONTROLS.find((def) => def.id === id)
    const labelOf = (control: CapacitySharingControl): string => {
        const def = defOf(control.id)
        return def ? t(def.labelKey) : (control.sourceLabel ?? "")
    }

    const weekendOn = $derived(ehubState.values[WEEKEND_DISTINCTION] === true)
    const weekCols = $derived(
        ehubState.controls.filter((control) => control.column === "week"),
    )
    const weekendCols = $derived(
        ehubState.controls.filter((control) => control.column === "weekend"),
    )
    const direction = $derived(
        ehubState.controls.find((control) => control.id === DIRECTION),
    )
    const weekendCheckbox = $derived(
        ehubState.controls.find(
            (control) => control.id === WEEKEND_DISTINCTION,
        ),
    )

    /** The three radio options in source index order (0 = offtake, 1 = feed-in, 2 = both). */
    const DIRECTION_KEYS = [
        "ehub.nfato.direction.afname",
        "ehub.nfato.direction.teruglevering",
        "ehub.nfato.direction.beide",
    ] as const

    const num = (id: string, fallback: number): number => {
        const value = ehubState.values[id]
        return typeof value === "number" ? value : fallback
    }
    /** The source shares AT NIGHT when start > end — worth saying, since the sliders make it easy to hit. */
    const nightWrap = $derived(
        num("sl_capacitySharingWeekStartTime", 8)
            > num("sl_capacitySharingWeekEndTime", 20),
    )
</script>

<div
    class="cs"
    role="dialog"
    aria-modal="false"
    aria-label={t("ehub.nfato.title")}
    data-testid="ehub-nfato"
>
    <div class="cs__head">
        <h2 class="cs__title">{t("ehub.nfato.title")}</h2>
    </div>

    <!-- Status line changes once a connection is picked. -->
    <p class="cs__status" data-testid="ehub-status-receiving">
        {ehubState.recievingGC
            ? tf("ehub.nfato.receivingChosen", { id: ehubState.recievingGC })
            : t("ehub.nfato.pickReceiving")}
    </p>
    <p class="cs__status" data-testid="ehub-status-sending">
        {ehubState.sendingGC
            ? tf("ehub.nfato.sendingChosen", { id: ehubState.sendingGC })
            : ehubState.recievingGC
              ? t("ehub.nfato.pickSending")
              : ""}
    </p>

    <!-- Dropdown fallback for connections with no clickable footprint on the map. -->
    <p class="cs__hint">{t("ehub.nfato.pickOnMap")}</p>
    <label class="cs__field">
        <span>{t("ehub.nfato.receivingLabel")}</span>
        <select
            bind:value={ehubState.recievingGC}
            data-testid="ehub-pick-receiving"
        >
            <option value={null}>{t("ehub.nfato.dropdownPlaceholder")}</option>
            {#each gcOptions as gcOption (gcOption.id)}<option
                    value={gcOption.id}
                >
                    {gcOption.id}{gcOption.type ? ` · ${gcOption.type}` : ""}
                </option>{/each}
        </select>
    </label>
    <label class="cs__field">
        <span>{t("ehub.nfato.sendingLabel")}</span>
        <select
            bind:value={ehubState.sendingGC}
            data-testid="ehub-pick-sending"
        >
            <option value={null}>{t("ehub.nfato.dropdownPlaceholder")}</option>
            {#each gcOptions as gcOption (gcOption.id)}<option
                    value={gcOption.id}
                >
                    {gcOption.id}{gcOption.type ? ` · ${gcOption.type}` : ""}
                </option>{/each}
        </select>
    </label>

    {#if direction}
        <!-- Default is index 2 (both directions). -->
        <fieldset
            class="cs__radio"
            data-testid="ehub-direction"
            data-value={num(DIRECTION, 2)}
        >
            <legend>{t("ehub.nfato.direction")}</legend>
            <SegmentedControl
                as="radio"
                layout="wrap"
                size="sm"
                ariaLabel={t("ehub.nfato.direction")}
                value={num(DIRECTION, 2)}
                onselect={(value) => (ehubState.values[DIRECTION] = value)}
                options={direction.optionsArray.map((_opt, index) => ({
                    value: index,
                    label: t(DIRECTION_KEYS[index] ?? "ehub.nfato.direction"),
                }))}
            />
        </fieldset>
    {/if}

    <!-- Toggles the Weekend column. -->
    {#if weekendCheckbox}
        <label class="cs__check" data-testid="ehub-weekend-distinction">
            <input
                type="checkbox"
                checked={weekendOn}
                onchange={(event) =>
                    (ehubState.values[WEEKEND_DISTINCTION] = (
                        event.currentTarget as HTMLInputElement
                    ).checked)}
            />
            {t("ehub.nfato.weekendDistinction")}
        </label>
    {/if}

    <div class="cs__cols" data-weekend={weekendOn}>
        <div class="cs__col" data-testid="ehub-col-week">
            <p class="cs__colhead">{t("ehub.nfato.columnWeek")}</p>
            {#each weekCols as control (control.id)}
                <label class="cs__slider" data-control-id={control.id}>
                    <span>
                        {labelOf(control)}
                        <b>
                            {num(
                                control.id,
                                Number(control.defaultNumeric ?? 0),
                            )}
                        </b>
                        <small>{control.unit}</small>
                    </span>
                    <input
                        type="range"
                        min={control.min}
                        max={control.max}
                        step={control.step}
                        value={num(
                            control.id,
                            Number(control.defaultNumeric ?? 0),
                        )}
                        oninput={(event) =>
                            (ehubState.values[control.id] = Number(
                                (event.currentTarget as HTMLInputElement).value,
                            ))}
                    />
                </label>
            {/each}
        </div>
        {#if weekendOn}
            <div class="cs__col" data-testid="ehub-col-weekend">
                <p class="cs__colhead">{t("ehub.nfato.columnWeekend")}</p>
                {#each weekendCols as control (control.id)}
                    <label class="cs__slider" data-control-id={control.id}>
                        <span>
                            {labelOf(control)}
                            <b>
                                {num(
                                    control.id,
                                    Number(control.defaultNumeric ?? 0),
                                )}
                            </b>
                            <small>{control.unit}</small>
                        </span>
                        <input
                            type="range"
                            min={control.min}
                            max={control.max}
                            step={control.step}
                            value={num(
                                control.id,
                                Number(control.defaultNumeric ?? 0),
                            )}
                            oninput={(event) =>
                                (ehubState.values[control.id] = Number(
                                    (event.currentTarget as HTMLInputElement)
                                        .value,
                                ))}
                        />
                    </label>
                {/each}
            </div>
        {/if}
    </div>

    <p class="cs__hint" data-testid="ehub-window">
        {tf("ehub.nfato.window", {
            start: num("sl_capacitySharingWeekStartTime", 8),
            end: num("sl_capacitySharingWeekEndTime", 20),
            cap: num("sl_capacitySharingWeekCapacity", 100),
        })}
    </p>
    {#if nightWrap}<p class="cs__hint" data-testid="ehub-nightwrap">
            {t("ehub.nfato.nightWrap")}
        </p>{/if}

    <div class="cs__row">
        <button
            type="button"
            class="cs__btn cs__btn--on"
            data-testid="ehub-confirm"
            disabled={ehubState.busy}
            onclick={() => onconfirm?.()}
        >
            {t("ehub.nfato.confirm")}
        </button>
        <button
            type="button"
            class="cs__btn"
            data-testid="ehub-cancel"
            onclick={() => oncancel?.()}
        >
            {t("ehub.nfato.cancel")}
        </button>
    </div>
</div>

<style>
    /* These sliders are native <input type=range>, not Slider.svelte, so the 360px width cap lives on
     .cs__slider input below. */
    .cs {
        position: fixed;
        right: var(--lux-space-3);
        top: var(--lux-header-offset);
        z-index: 27;
        width: min(360px, calc(0.92 * var(--lux-window-w)));
        max-height: calc(
            var(--lux-window-h) - var(--lux-header-offset) - var(--lux-space-5)
        );
        overflow-y: auto;
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-1_5);
        padding: var(--lux-space-3);
        border: 1px solid var(--lux-accent-border);
        border-radius: var(--lux-radius-md);
        background: color-mix(in srgb, var(--lux-surface) 95%, transparent);
        backdrop-filter: blur(8px);
    }
    /* Clears the docked right rail; the second breakpoint matches where the results rail itself widens
     (--lux-rail-right-w-wide), so this panel moves with it. */
    @container lux-window (min-width: 1024px) {
        .cs {
            right: var(--lux-dock-right-clear);
        }
    }
    @container lux-window (min-width: 1700px) {
        .cs {
            right: calc(var(--lux-rail-right-w-wide) + 2 * var(--lux-zone-gap));
        }
    }

    .cs__head {
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: var(--lux-space-3);
        padding-bottom: var(--lux-space-2);
        border-bottom: 1px solid var(--lux-border);
    }
    .cs__title {
        flex: 1;
        min-width: 0;
        font: 600 var(--lux-text-base)/1.2 var(--lux-font-heading);
        letter-spacing: 0.01em;
        color: var(--lux-text);
    }
    .cs__status {
        font-size: var(--lux-text-xs);
        font-weight: 700;
        color: var(--lux-accent-strong);
        min-height: 1em;
    }
    .cs__hint {
        font-size: var(--lux-text-xs);
        line-height: 1.35;
        color: var(--lux-text-faint);
    }

    .cs__field {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-1);
        font-size: var(--lux-text-xs);
        color: var(--lux-text-faint);
    }
    .cs__field select {
        width: 100%;
        padding: var(--lux-space-1) var(--lux-space-1_5);
        border: 1px solid var(--lux-border);
        border-radius: var(--lux-radius-sm);
        background: var(--lux-surface-2);
        color: var(--lux-text);
        font-size: var(--lux-text-xs);
    }

    .cs__radio {
        display: flex;
        flex-wrap: wrap;
        gap: var(--lux-space-2);
        align-items: center;
        border: 0;
        margin: 0;
        padding: 0;
        font-size: var(--lux-text-xs);
        color: var(--lux-text);
    }
    /* Same section-label recipe as .cs__colhead / .fp__sub / .eh__sub — one sub-heading style app-wide. */
    .cs__radio legend {
        font: 700 var(--lux-text-xs)/1.2 var(--lux-font-heading);
        letter-spacing: 0.06em;
        color: var(--lux-text-muted);
    }
    .cs__check {
        display: flex;
        align-items: center;
        gap: var(--lux-space-1_5);
        font-size: var(--lux-text-xs);
        color: var(--lux-text);
        cursor: pointer;
    }

    .cs__cols {
        display: grid;
        grid-template-columns: 1fr;
        gap: var(--lux-space-2);
    }
    .cs__cols[data-weekend="true"] {
        grid-template-columns: 1fr 1fr;
    }
    .cs__col {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-1_5);
        min-width: 0;
    }
    .cs__colhead {
        font: 700 var(--lux-text-xs)/1.2 var(--lux-font-heading);
        letter-spacing: 0.06em;
        color: var(--lux-text-muted);
    }
    .cs__slider {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-1);
        font-size: var(--lux-text-xs);
        color: var(--lux-text-muted);
    }
    .cs__slider b {
        font-variant-numeric: tabular-nums;
        color: var(--lux-text);
    }
    .cs__slider small {
        color: var(--lux-text-faint);
    }
    /* In the one-column layout the 360px cap bites; with the weekend column on, the grid is narrower and
     sliders just stay 100%. */
    .cs__slider input {
        width: 100%;
        max-width: 360px;
        height: 30px;
        accent-color: var(--lux-accent-fill);
    }

    .cs__row {
        display: flex;
        gap: var(--lux-space-1);
        margin-top: var(--lux-space-1);
    }
    .cs__btn {
        flex: 1;
        padding: var(--lux-space-1_5) var(--lux-space-2);
        border: 1px solid var(--lux-border);
        border-radius: var(--lux-radius-sm);
        background: var(--lux-surface-2);
        color: var(--lux-text-muted);
        font-size: var(--lux-text-xs);
        font-weight: 600;
        cursor: pointer;
    }
    .cs__btn:hover:not(:disabled) {
        border-color: var(--lux-accent-border);
        color: var(--lux-accent-strong);
    }
    .cs__btn:disabled {
        opacity: 0.45;
        cursor: not-allowed;
    }
    /* On-state: fill + border + weight jump, three cues, so it reads without colour. */
    .cs__btn--on {
        background: var(--lux-accent-fill);
        border-color: var(--lux-accent-fill);
        color: var(--lux-on-accent);
        font-weight: 800;
    }
</style>
