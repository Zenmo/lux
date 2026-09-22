<script lang="ts">
    import type { Snippet } from "svelte"

    let {
        variant = "grey",
        label,
        sublabel,
        disabled = false,
        title = undefined,
        onclick,
        testid,
        controlId,
        icon,
    }: {
        variant?: "go" | "grey"
        label: string
        sublabel?: string
        disabled?: boolean
        title?: string
        onclick?: () => void
        testid?: string
        controlId?: string
        icon: Snippet
    } = $props()
</script>

<button
    type="button"
    class="big-action big-action--{variant}"
    data-testid={testid}
    data-control-id={controlId}
    {disabled}
    {title}
    onclick={() => onclick?.()}
>
    <span class="big-action__sign" aria-hidden="true">{@render icon()}</span>
    <span class="big-action__text">
        <b>{label}</b>
        {#if sublabel}<small>{sublabel}</small>{/if}
    </span>
</button>

<style>
    .big-action {
        display: flex;
        align-items: center;
        gap: var(--lux-space-2);
        width: 100%;
        max-width: 360px;
        min-height: 60px;
        padding: var(--lux-space-2);
        border: 1px solid var(--lux-accent-border);
        border-radius: var(--lux-radius-sm);
        background: color-mix(in srgb, var(--lux-accent-fill) 14%, transparent);
        color: var(--lux-text);
        text-align: left;
        cursor: pointer;
    }
    .big-action:hover:not(:disabled) {
        border-color: var(--lux-accent-fill);
    }
    .big-action:disabled {
        opacity: 0.5;
        cursor: not-allowed;
    }
    /* White on --lux-accent-fill measures 4.86:1, so the sublabel keeps the same ink instead of a faded tint,
     which would drop below AA contrast. */
    .big-action--go {
        background: var(--lux-accent-fill);
        border-color: var(--lux-accent-fill);
        color: var(--lux-on-accent);
    }
    .big-action--go:hover:not(:disabled) {
        background: var(--lux-accent-fill-hover);
        border-color: var(--lux-accent-fill-hover);
    }
    .big-action--go .big-action__sign {
        background: color-mix(in srgb, var(--lux-on-accent) 22%, transparent);
        color: var(--lux-on-accent);
    }
    .big-action--go .big-action__text small {
        color: var(--lux-on-accent);
    }
    .big-action--grey {
        border-color: var(--lux-border);
        background: var(--lux-surface);
    }
    .big-action__sign {
        display: grid;
        place-items: center;
        width: 26px;
        height: 26px;
        flex: none;
        border-radius: var(--lux-radius-sm);
        background: var(--lux-surface-2);
        color: var(--lux-text);
        font-size: var(--lux-text-base);
        font-weight: 800;
    }
    .big-action__text {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-1);
        min-width: 0;
    }
    .big-action__text b {
        font-size: var(--lux-text-sm);
        font-weight: 700;
    }
    .big-action__text small {
        font-size: var(--lux-text-xs);
        color: var(--lux-text-faint);
        line-height: 1.3;
    }
</style>
