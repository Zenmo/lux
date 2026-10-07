<script lang="ts">
    // Head row for a floating token-styled panel: title left, 22px square close button right, bordered
    // underneath. Shared shape for FilterPanel, EHubSelectionBanner and CapacitySharingModal — kept as one
    // component so the three can't drift out of sync with each other.
    let {
        title,
        onclose,
        closeLabel = "",
        closeTestid = "panel-close",
        closable = true,
        compact = false,
    }: {
        title: string
        onclose?: () => void
        /** aria-label / title text for the close button; falls back to a bare "×" tooltip if omitted */
        closeLabel?: string
        closeTestid?: string
        /** `false` leaves the ✕ off — for a panel another screen opened and owns the way out of. */
        closable?: boolean
        /** `true` gives a smaller title with less room under it, for a small window such as the legend. */
        compact?: boolean
    } = $props()
</script>

<div class="fph" class:fph--compact={compact}>
    <h2 class="fph__title">{title}</h2>
    {#if closable}
        <button
            type="button"
            class="fph__x"
            aria-label={closeLabel}
            title={closeLabel}
            data-testid={closeTestid}
            onclick={() => onclose?.()}
        >
            ✕
        </button>
    {/if}
</div>

<style>
    .fph {
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: var(--lux-space-3);
        padding-bottom: var(--lux-space-2);
        border-bottom: 1px solid var(--lux-border);
    }
    /* Same display-face heading style as the left column's SCENARIO/TYPES headings, so every floating
     panel's title reads as one family. */
    .fph__title {
        flex: 1;
        min-width: 0;
        font: 400 var(--lux-text-base)/1.15 var(--lux-font-display);
        letter-spacing: 0.03em;
        color: var(--lux-text);
    }
    .fph--compact {
        padding-bottom: var(--lux-space-1);
    }
    .fph--compact .fph__title {
        font-size: var(--lux-text-sm);
    }
    .fph__x {
        flex: none;
        display: grid;
        place-items: center;
        width: 22px;
        height: 22px;
        border: 0;
        border-radius: var(--lux-radius-sm);
        background: transparent;
        color: var(--lux-text-faint);
        font-size: var(--lux-text-xs);
        line-height: 1;
        cursor: pointer;
    }
    .fph__x:hover {
        color: var(--lux-text);
        background: var(--lux-surface-2);
    }
</style>
