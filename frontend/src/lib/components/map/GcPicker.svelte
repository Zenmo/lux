<script lang="ts">
    // The pop-up for a building with more than one grid connection: one button for the whole building
    // and one button per connection. It opens on the whole building.
    import { t } from "../../i18n/labels"

    export interface GcEntry {
        readonly id: string
        /** What the button says: the connection's company name, else its address. */
        readonly name: string
        /** What `onpick` is called with for this connection. 0 is kept for the whole building. */
        readonly index: number
    }

    let {
        entries = [] as readonly GcEntry[],
        index = 0,
        onpick,
        onclose,
    }: {
        entries?: readonly GcEntry[]
        /** The button that is on: 0 = the whole building, otherwise an entry's own index. */
        index?: number
        onpick?: (index: number) => void
        onclose?: () => void
    } = $props()
</script>

<div
    class="lux-panel gc-picker"
    data-testid="gc-picker"
    data-index={index}
    role="dialog"
    aria-label={t("map.building.pickerHint")}
>
    <button
        type="button"
        class="gc-picker__close"
        aria-label={t("map.building.close")}
        onclick={() => onclose?.()}
    >
        <svg
            viewBox="0 0 24 24"
            width="12"
            height="12"
            fill="none"
            stroke="currentColor"
            stroke-width="2.5"
            stroke-linecap="round"
            aria-hidden="true"
        >
            <path d="M6 6l12 12M18 6L6 18" />
        </svg>
    </button>

    <div
        class="gc-picker__list"
        role="listbox"
        aria-label={t("map.building.pickerHint")}
        data-testid="gc-picker-list"
    >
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
            {t("map.building.accumulated")}
        </button>

        {#each entries as entry (entry.id)}
            <button
                type="button"
                role="option"
                aria-selected={index === entry.index}
                data-testid="gc-picker-option"
                data-option-index={entry.index}
                data-gcid={entry.id}
                class="gc-opt"
                class:gc-opt--on={index === entry.index}
                onclick={() => onpick?.(entry.index)}
            >
                {entry.name}
            </button>
        {/each}
    </div>
</div>

<style>
    .gc-picker {
        position: relative;
        padding: var(--lux-space-3);
    }
    /* The close button sits on the corner of the pop-up, so the list keeps its full width. */
    .gc-picker__close {
        position: absolute;
        top: -10px;
        right: -10px;
        display: grid;
        place-items: center;
        width: 24px;
        height: 24px;
        border-radius: var(--lux-radius-full);
        border: 1px solid var(--lux-border-strong);
        background: var(--lux-surface);
        color: var(--lux-text-muted);
        box-shadow: var(--lux-shadow-1);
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

    .gc-picker__list {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-1);
        max-height: 240px;
        overflow-y: auto;
    }

    .gc-opt {
        flex: none;
        width: 100%;
        padding: var(--lux-space-2) var(--lux-space-3);
        border: 1px solid var(--lux-border);
        border-radius: var(--lux-radius-sm);
        background: var(--lux-surface-2);
        color: var(--lux-text);
        font-size: var(--lux-text-sm);
        text-align: left;
        overflow-wrap: anywhere;
        cursor: pointer;
    }
    .gc-opt:hover {
        border-color: var(--lux-accent-border);
        color: var(--lux-accent-strong);
    }
    .gc-opt:focus-visible {
        outline: 2px solid var(--lux-focus);
        outline-offset: -2px;
    }
    /* On: accent fill plus bold type — never colour alone (same rule as CustomButton). */
    .gc-opt--on,
    .gc-opt--on:hover {
        border-color: var(--lux-accent-fill);
        background: var(--lux-accent-fill);
        color: var(--lux-on-accent);
        font-weight: 700;
    }
</style>
