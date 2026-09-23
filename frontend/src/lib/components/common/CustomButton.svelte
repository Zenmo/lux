<script lang="ts">
    // CustomButton — the remake's hand-drawn button primitive, as one generic Svelte component.
    // Mirrors `Class.CustomButton.java` from zero_results_UI@main_UI-remake: a rounded rectangle + optional text +
    // optional image, with the same three-part API surface — selected / visible / enabled — and the same
    // state machine (default · selected · disabled · disabled+selected). It replaces AnyLogic's native
    // Control:Button/RadioButton across the remade screens; here it backs the results header's mode buttons and
    // the fixed pool of 6 chart-slot buttons.
    //
    // Two deliberate deviations from the Java original, both documented for the G2 spec:
    //  1. `visible=false` removes the button from the DOM (AnyLogic keeps the shape and hides it) — same effect
    //     for the user, and it keeps the accessibility tree honest about how many slots are actually offered.
    //  2. Colors come from LUX tokens, never from AnyLogic Color literals; and SELECTION IS NEVER COLOR-ALONE.
    //     The lead developer is colorblind, so a selected button also carries a shape cue (check mark), a heavier
    //     ring and bolder type — WCAG 1.4.1 "use of color" — on top of the accent fill.
    import type { Snippet } from "svelte"

    let {
        label,
        selected = false,
        enabled = true,
        visible = true,
        icon,
        onclick,
        title = "",
        role = "button",
        id = "",
        controls = "",
        size = "md",
    }: {
        /** Button text (always from the string table — see lib/i18n/labels-data.mjs). */
        label: string
        /** CustomButton.setSelected(...) */
        selected?: boolean
        /** CustomButton.setEnabled(...) */
        enabled?: boolean
        /** CustomButton.setVisible(...) */
        visible?: boolean
        /** Optional leading image, the analogue of CustomButton's ShapeImage slot. */
        icon?: Snippet
        onclick?: () => void
        title?: string
        /** 'tab' wires the button into an ARIA tablist (the mode/chart selectors); 'button' stays a plain button. */
        role?: "button" | "tab"
        id?: string
        /** id of the panel this button controls (role="tab" only). */
        controls?: string
        size?: "md" | "lg"
    } = $props()
</script>

{#if visible}
    <button
        type="button"
        {id}
        role={role === "tab" ? "tab" : undefined}
        aria-selected={role === "tab" ? selected : undefined}
        aria-pressed={role === "tab" ? undefined : selected}
        aria-controls={role === "tab" && controls ? controls : undefined}
        disabled={!enabled}
        title={title || label}
        onclick={() => enabled && onclick?.()}
        class="cbtn cbtn--{size}"
        class:cbtn--selected={selected}
    >
        {#if selected}
            <!-- Shape cue for the selected state (never color alone). -->
            <svg
                class="cbtn__mark"
                viewBox="0 0 24 24"
                width="13"
                height="13"
                fill="none"
                stroke="currentColor"
                stroke-width="3.5"
                stroke-linecap="round"
                stroke-linejoin="round"
                aria-hidden="true"
            >
                <path d="M20 6 9 17l-5-5" />
            </svg>
        {/if}
        {#if icon}<span class="cbtn__icon" aria-hidden="true">
                {@render icon()}
            </span>{/if}
        <span class="cbtn__label">{label}</span>
    </button>
{/if}

<style>
    /* Rounded rect + label (+ optional icon) — the remake's button shape, LUX tokens only. */
    .cbtn {
        display: inline-flex;
        align-items: center;
        gap: var(--lux-space-2);
        border-radius: var(--lux-radius-md);
        border: 1px solid var(--lux-border);
        background: var(--lux-surface-2);
        color: var(--lux-text-muted);
        font-family: var(--lux-font-body);
        font-weight: 600;
        line-height: 1;
        cursor: pointer;
        transition:
            background var(--lux-transition),
            border-color var(--lux-transition),
            color var(--lux-transition);
    }
    .cbtn--md {
        padding: 7px 12px;
        font-size: var(--lux-text-xs);
    }
    .cbtn--lg {
        padding: 10px 16px;
        font-size: var(--lux-text-sm);
    }

    .cbtn:hover:not(:disabled) {
        border-color: var(--lux-accent-border);
        color: var(--lux-accent-strong);
    }
    .cbtn:focus-visible {
        outline: 2px solid var(--lux-focus);
        outline-offset: 2px;
    }

    /* Selected: accent fill (Lux green) + THREE non-color cues — check mark, 2px ring, bold type.
     E5: the two white colour literals here were 2 of the 11 sites the E0 audit found writing white-on-accent
     by hand; --lux-on-accent (added by E1) is now the one place that decides it, measured 4.86:1 on the fill. */
    .cbtn--selected {
        background: var(--lux-accent-fill);
        color: var(--lux-on-accent);
        border-color: var(--lux-accent-fill);
        box-shadow:
            inset 0 0 0 2px var(--lux-accent-fill),
            0 0 0 1px var(--lux-accent-border);
        font-weight: 800;
    }
    .cbtn--selected:hover:not(:disabled) {
        background: var(--lux-accent-fill-hover);
        color: var(--lux-on-accent);
        border-color: var(--lux-accent-fill-hover);
    }

    /* Disabled: the remake greys the fill; we also keep the shape, so a disabled+selected button stays readable. */
    .cbtn:disabled {
        opacity: 0.45;
        cursor: not-allowed;
    }

    .cbtn__mark {
        flex: none;
    }
    .cbtn__icon {
        display: inline-flex;
        flex: none;
    }
    .cbtn__label {
        white-space: nowrap;
    }
</style>
