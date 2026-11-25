<script lang="ts">
    // The pop-up for a building with more than one grid connection: one button for the whole building
    // and one button per connection. A Σ marks the whole building, a number each connection.
    //
    // It is used in two ways. To look at a building, one button is on at a time and a click shows those
    // results right away; it opens on the whole building. To pick connections for the manual selection,
    // every button switches on and off by itself, and nothing changes until "Bevestig".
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
        picked = undefined as readonly string[] | undefined,
        heading = undefined as string | undefined,
        hint = undefined as string | undefined,
        totalName = undefined as string | undefined,
        onpick,
        onclose,
        onconfirm,
    }: {
        entries?: readonly GcEntry[]
        /** The button that is on: 0 = the whole building, otherwise an entry's own index. */
        index?: number
        /** Given while connections are picked for the manual selection: the ones that are switched on. */
        picked?: readonly string[]
        /** A line of text above the buttons. */
        heading?: string
        hint?: string
        totalName?: string
        onpick?: (index: number) => void
        onclose?: () => void
        /** Picking only: "Bevestig" was clicked. */
        onconfirm?: () => void
    } = $props()

    const picking = $derived(picked !== undefined)
    const isOn = (entry: GcEntry): boolean =>
        picked ? picked.includes(entry.id) : index === entry.index
    /** The button for the whole building is on when it is the one shown, or when every connection is picked. */
    const allOn = $derived(picked ? entries.every(isOn) : index === 0)
    const label = $derived(
        hint
            ?? t(picking ? "filter.button.manual" : "map.building.pickerHint"),
    )
</script>

<!-- Picking several: a box at the end of the row, ticked when it is switched on. -->
{#snippet tick(on: boolean)}
    {#if picking}
        <span class="gc-opt__tick" aria-hidden="true">
            {#if on}
                <svg
                    viewBox="0 0 24 24"
                    width="12"
                    height="12"
                    fill="none"
                    stroke="currentColor"
                    stroke-width="3.5"
                    stroke-linecap="round"
                    stroke-linejoin="round"
                >
                    <path d="M5 12l5 5L20 7" />
                </svg>
            {/if}
        </span>
    {/if}
{/snippet}

<div
    class="lux-panel gc-picker"
    data-testid="gc-picker"
    data-index={index}
    data-picking={picking}
    role="dialog"
    aria-label={label}
>
    {#if !picking}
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
    {/if}

    {#if heading}
        <p class="gc-picker__heading" data-testid="gc-picker-heading">
            {heading}
        </p>
    {/if}

    <div
        class="gc-picker__list"
        role={picking ? "group" : "listbox"}
        aria-label={label}
        data-testid="gc-picker-list"
    >
        <button
            type="button"
            role={picking ? undefined : "option"}
            aria-selected={picking ? undefined : allOn}
            aria-pressed={picking ? allOn : undefined}
            data-testid="gc-picker-option"
            data-option-index="0"
            class="gc-opt"
            class:gc-opt--on={allOn}
            onclick={() => onpick?.(0)}
        >
            <span class="gc-opt__rank" aria-hidden="true">Σ</span>
            <span class="gc-opt__name">
                {totalName ?? t("map.building.accumulated")}
            </span>
            {@render tick(allOn)}
        </button>

        {#each entries as entry, position (entry.id)}
            {@const on = isOn(entry)}
            <button
                type="button"
                role={picking ? undefined : "option"}
                aria-selected={picking ? undefined : on}
                aria-pressed={picking ? on : undefined}
                data-testid="gc-picker-option"
                data-option-index={entry.index}
                data-gcid={entry.id}
                class="gc-opt"
                class:gc-opt--on={on}
                onclick={() => onpick?.(entry.index)}
            >
                <span class="gc-opt__rank" aria-hidden="true">
                    {position + 1}
                </span>
                <span class="gc-opt__name">{entry.name}</span>
                {@render tick(on)}
            </button>
        {/each}
    </div>

    {#if picking}
        <div class="gc-picker__actions">
            <button
                type="button"
                class="lux-btn lux-btn--sm lux-btn--primary"
                data-testid="gc-picker-confirm"
                onclick={() => onconfirm?.()}
            >
                {t("filter.manual.confirm")}
            </button>
            <button
                type="button"
                class="lux-btn lux-btn--sm lux-btn--secondary"
                data-testid="gc-picker-cancel"
                onclick={() => onclose?.()}
            >
                {t("filter.manual.cancel")}
            </button>
        </div>
    {/if}
</div>

<style>
    /* Never taller than the room it is given: the list in the middle then scrolls. */
    .gc-picker {
        position: relative;
        display: flex;
        flex-direction: column;
        max-height: 100%;
        padding: var(--lux-space-3);
    }
    .gc-picker__heading {
        flex: none;
        margin-bottom: var(--lux-space-2);
        font-size: var(--lux-text-xs);
        line-height: 1.35;
        color: var(--lux-text-muted);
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
        min-height: 0;
        max-height: 240px;
        overflow-y: auto;
    }

    .gc-opt {
        flex: none;
        display: flex;
        align-items: center;
        gap: var(--lux-space-2);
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

    /* The Σ of the whole building, or the place of a connection in the list. */
    .gc-opt__rank {
        flex: none;
        display: inline-grid;
        place-items: center;
        min-width: 18px;
        height: 18px;
        padding: 0 2px;
        border-radius: var(--lux-radius-sm);
        background: var(--lux-surface);
        color: var(--lux-text);
        font-size: var(--lux-text-xs);
        font-weight: 700;
    }
    .gc-opt__name {
        flex: 1;
        min-width: 0;
    }

    .gc-opt__tick {
        flex: none;
        display: grid;
        place-items: center;
        width: 16px;
        height: 16px;
        border: 1.5px solid currentColor;
        border-radius: var(--lux-radius-sm);
    }

    /* "Bevestig" and "Annuleer" under the list, behind a line, side by side and equally wide. */
    .gc-picker__actions {
        flex: none;
        display: flex;
        gap: var(--lux-space-1_5);
        margin-top: var(--lux-space-2);
        padding-top: var(--lux-space-2);
        border-top: 1px solid var(--lux-border);
    }
    .gc-picker__actions > button {
        flex: 1;
        justify-content: center;
    }
</style>
