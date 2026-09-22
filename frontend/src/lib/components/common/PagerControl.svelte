<script lang="ts">
    let {
        page,
        total,
        onprevious,
        onnext,
        previousLabel,
        nextLabel,
        prefix = "",
    }: {
        page: number
        total: number
        onprevious?: () => void
        onnext?: () => void
        previousLabel: string
        nextLabel: string
        prefix?: string
    } = $props()
</script>

<!-- arrow · "Page i/n" · arrow, centred; the caller hides this when there's one page or none. -->
<div class="pager">
    <button
        type="button"
        onclick={() => onprevious?.()}
        aria-label={previousLabel}
        title={previousLabel}
        class="pager__btn"
    >
        <svg
            viewBox="0 0 24 24"
            width="15"
            height="15"
            fill="none"
            stroke="currentColor"
            stroke-width="2.5"
            stroke-linecap="round"
            stroke-linejoin="round"
            aria-hidden="true"
        >
            <path d="m15 18-6-6 6-6" />
        </svg>
    </button>
    <span class="pager__label">{prefix}{page}/{total}</span>
    <button
        type="button"
        onclick={() => onnext?.()}
        aria-label={nextLabel}
        title={nextLabel}
        class="pager__btn"
    >
        <svg
            viewBox="0 0 24 24"
            width="15"
            height="15"
            fill="none"
            stroke="currentColor"
            stroke-width="2.5"
            stroke-linecap="round"
            stroke-linejoin="round"
            aria-hidden="true"
        >
            <path d="m9 18 6-6-6-6" />
        </svg>
    </button>
</div>

<style>
    .pager {
        display: flex;
        align-items: center;
        justify-content: center;
        gap: var(--lux-space-3);
        margin-top: var(--lux-space-3);
    }
    .pager__btn {
        display: grid;
        place-items: center;
        width: 28px;
        height: 28px;
        border: 1px solid var(--lux-border);
        border-radius: var(--lux-radius-full);
        background: transparent;
        color: var(--lux-text-muted);
        cursor: pointer;
        transition:
            border-color var(--lux-transition),
            color var(--lux-transition);
    }
    .pager__btn:hover {
        border-color: var(--lux-accent-border);
        color: var(--lux-accent-strong);
    }
    .pager__label {
        font: 600 var(--lux-text-xs)/1 var(--lux-font-heading);
        font-variant-numeric: tabular-nums;
        color: var(--lux-text-muted);
    }
</style>
