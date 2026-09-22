<script lang="ts">
    // The multi-GC building picker: opens when a clicked building has more than one grid connection.
    //
    // Index semantics are load-bearing:
    //   index 0   = the building TOTAL — a temporary engine coop over ALL contained connections;
    //   index k≥1 = the k-th contained connection.
    // Index 0 is the default the picker opens on.
    //
    // Addresses are also a scrollable LIST, not only a prev/next cycle — a cycle alone is unusable for a
    // building with many connections. Both routes drive the same index.
    //
    // Honest gap: /results serves connection IDs, not street addresses, so entries show "the k-th address"
    // with the raw id next to it, rather than a real street address.
    import CustomButton from "../common/CustomButton.svelte"
    import { t, tf } from "../../i18n/labels"

    export interface GcEntry {
        readonly id: string
        /** does the engine know this connection? (the BAG coupling is wider than the GC population) */
        readonly known: boolean
    }

    let {
        pandid = "",
        entries = [] as readonly GcEntry[],
        index = 0,
        onpick,
        onclose,
    }: {
        pandid?: string
        entries?: readonly GcEntry[]
        /** 0 = building total, k = entries[k-1] */
        index?: number
        onpick?: (index: number) => void
        onclose?: () => void
    } = $props()

    const knownCount = $derived(entries.filter((e) => e.known).length)
    const canPrev = $derived(index > 0)
    const canNext = $derived(index < entries.length)

    const statusText = $derived(
        index === 0
            ? tf("map.building.accumulatedStatus", { n: knownCount })
            : tf("map.building.viewingNth", { k: index }),
    )
</script>

<div
    class="lux-panel gc-picker"
    data-testid="gc-picker"
    data-pandid={pandid}
    data-index={index}
    role="dialog"
    aria-label={tf("map.building.multiTitle", {
        n: entries.length,
        id: pandid,
    })}
>
    <div class="gc-picker__head">
        <div class="min-w-0">
            <p class="gc-picker__title" data-testid="gc-picker-title">
                {tf("map.building.multiTitle", {
                    n: entries.length,
                    id: pandid,
                })}
            </p>
            <p class="gc-picker__status" data-testid="gc-picker-status">
                {statusText}
            </p>
        </div>
        <button
            type="button"
            class="gc-picker__close"
            aria-label={t("map.building.close")}
            onclick={() => onclose?.()}
        >
            <svg
                viewBox="0 0 24 24"
                width="14"
                height="14"
                fill="none"
                stroke="currentColor"
                stroke-width="2"
                stroke-linecap="round"
                aria-hidden="true"
            >
                <path d="M6 6l12 12M18 6L6 18" />
            </svg>
        </button>
    </div>

    <p class="gc-picker__hint">{t("map.building.pickerHint")}</p>

    <div class="gc-picker__cycle">
        <CustomButton
            label={t("map.building.previous")}
            enabled={canPrev}
            onclick={() => onpick?.(index - 1)}
        />
        <CustomButton
            label={t("map.building.next")}
            enabled={canNext}
            onclick={() => onpick?.(index + 1)}
        />
    </div>

    <div
        class="gc-picker__list"
        role="listbox"
        aria-label={t("map.building.pickerHint")}
        data-testid="gc-picker-list"
    >
        <!-- index 0 — the accumulated default (a real engine coop over the contained connections) -->
        <button
            type="button"
            role="option"
            aria-selected={index === 0}
            data-testid="gc-picker-option"
            data-option-index="0"
            class="gc-opt"
            class:gc-opt--on={index === 0}
            onclick={() => onpick?.(0)}
        >
            <span class="gc-opt__rank">Σ</span>
            <span class="gc-opt__text">
                <span class="gc-opt__label">
                    {t("map.building.accumulated")}
                </span>
                <span class="gc-opt__sub">
                    {tf("scope.coop.members", { n: knownCount })}
                </span>
            </span>
        </button>

        {#each entries as e, i (e.id)}
            <button
                type="button"
                role="option"
                aria-selected={index === i + 1}
                disabled={!e.known}
                data-testid="gc-picker-option"
                data-option-index={i + 1}
                data-gcid={e.id}
                data-known={e.known}
                class="gc-opt"
                class:gc-opt--on={index === i + 1}
                onclick={() => e.known && onpick?.(i + 1)}
            >
                <span class="gc-opt__rank">{i + 1}</span>
                <span class="gc-opt__text">
                    <span class="gc-opt__label">
                        {tf("map.building.viewingNth", { k: i + 1 })}
                    </span>
                    <span class="gc-opt__sub">
                        {e.known
                            ? e.id
                            : `${e.id} — ${t("map.building.notInEngine")}`}
                    </span>
                </span>
            </button>
        {/each}
    </div>
</div>

<style>
    .gc-picker {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-2);
        padding: var(--lux-space-3);
    }
    .gc-picker__head {
        display: flex;
        align-items: flex-start;
        justify-content: space-between;
        gap: var(--lux-space-2);
    }
    .gc-picker__title {
        font-family: var(--lux-font-heading);
        font-size: var(--lux-text-sm);
        font-weight: 700;
        color: var(--lux-text);
        overflow-wrap: anywhere;
    }
    .gc-picker__status {
        margin-top: var(--lux-space-1);
        font-size: var(--lux-text-xs);
        color: var(--lux-accent-strong);
    }
    .gc-picker__hint {
        font-size: var(--lux-text-xs);
        color: var(--lux-text-faint);
    }
    .gc-picker__close {
        flex: none;
        display: grid;
        place-items: center;
        width: 24px;
        height: 24px;
        border-radius: var(--lux-radius-sm);
        color: var(--lux-text-faint);
        background: transparent;
        border: 0;
        cursor: pointer;
    }
    .gc-picker__close:hover {
        color: var(--lux-text);
        background: var(--lux-surface-2);
    }
    .gc-picker__close:focus-visible {
        outline: 2px solid var(--lux-focus);
        outline-offset: 2px;
    }

    .gc-picker__cycle {
        display: flex;
        gap: var(--lux-space-1_5);
    }
    .gc-picker__list {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-1);
        max-height: 240px;
        overflow-y: auto;
    }

    /* Dashed line instead of a blanket opacity fade — Previous/Next must stay legible even when disabled
     at the ends of the list. */
    .gc-picker__cycle :global(.cbtn:disabled) {
        opacity: 1;
        background: var(--lux-surface);
        border-style: dashed;
        border-color: var(--lux-border-strong);
        color: var(--lux-text-faint);
    }

    .gc-opt {
        display: flex;
        align-items: center;
        gap: var(--lux-space-2);
        width: 100%;
        padding: var(--lux-space-1_5) var(--lux-space-2);
        border: 1px solid var(--lux-border);
        border-radius: var(--lux-radius-sm);
        background: var(--lux-surface-2);
        color: var(--lux-text-muted);
        text-align: left;
        cursor: pointer;
    }
    .gc-opt:hover:not(:disabled) {
        border-color: var(--lux-accent-border);
        color: var(--lux-accent-strong);
    }
    /* "not in the engine": dashed border + faint text, not a blanket fade — the row's own sub-line says why. */
    .gc-opt:disabled {
        border-style: dashed;
        border-color: var(--lux-border-strong);
        color: var(--lux-text-faint);
        cursor: not-allowed;
    }
    .gc-opt:focus-visible {
        outline: 2px solid var(--lux-focus);
        outline-offset: 2px;
    }
    /* Selected: accent fill PLUS a heavier ring and bold type — never colour alone (same rule as CustomButton). */
    .gc-opt--on {
        border-color: var(--lux-accent-fill);
        background: var(--lux-accent-fill);
        color: var(--lux-on-accent);
        box-shadow: inset 0 0 0 2px var(--lux-accent-fill);
        font-weight: 700;
    }
    .gc-opt__rank {
        flex: none;
        display: inline-grid;
        place-items: center;
        width: 18px;
        height: 18px;
        border-radius: var(--lux-radius-sm);
        background: var(--lux-surface);
        color: var(--lux-text);
        font-size: var(--lux-text-xs);
        font-weight: 700;
    }
    .gc-opt__text {
        display: flex;
        min-width: 0;
        flex-direction: column;
    }
    .gc-opt__label {
        font-size: var(--lux-text-xs);
    }
    .gc-opt__sub {
        font-size: var(--lux-text-xs);
        opacity: 0.8;
        overflow-wrap: anywhere;
    }
</style>
