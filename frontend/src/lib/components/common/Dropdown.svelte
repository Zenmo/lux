<script lang="ts">
    // Generic, catalog-driven dropdown for ENUM-kind sliders (laadstrategie). Renders ANY discrete choice from its
    // metadata (label + def.options[]) — no per-control code. The value is the INDEX into def.options (a number, so
    // it flows through the same numeric POST channel as every other control). When value falls OUTSIDE the option
    // range the engine reports a "gemengde" (mixed) fleet — AnyLogic's "Gevarieerd" — shown here as a disabled,
    // non-selectable current value (DESIGN.md: state also carried by text, not colour alone).
    // `value` is the index via $bindable; `oninput(id, index)` fires on change, which for a choice is also the commit.
    //
    // `def` is structural, not the catalog's own class — same reasoning as Checkbox's.
    let {
        def,
        options = undefined,
        value = $bindable(),
        oninput,
        disabled = false,
    }: {
        def: {
            readonly id: string
            readonly label: string
            readonly options?: readonly string[]
        }
        /** Overrides `def.options`; the catalog passes its DTO's native array here. */
        options?: readonly string[]
        value?: number
        oninput?: (id: string, value: number) => void
        disabled?: boolean
    } = $props()

    const list = $derived(options ?? def.options ?? [])
    const idx = $derived(Number(value))
    const isMixed = $derived(!(idx >= 0 && idx < list.length))

    function handle(e: Event) {
        value = parseInt((e.target as HTMLSelectElement).value, 10)
        oninput?.(def.id, value)
    }
</script>

<div class="dropdown" class:disabled>
    <label class="name" for={`dd-${def.id}`} title={def.label}>
        {def.label}
    </label>
    <select
        id={`dd-${def.id}`}
        class="select"
        value={isMixed ? "__mixed__" : String(idx)}
        {disabled}
        aria-label={def.label}
        onchange={handle}
    >
        {#if isMixed}
            <option value="__mixed__" disabled selected>
                Gevarieerd (gemengd)
            </option>
        {/if}
        {#each list as label, i (label)}
            <option value={String(i)}>{label}</option>
        {/each}
    </select>
</div>

<style>
    .dropdown {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-2);
    }
    .dropdown.disabled {
        opacity: 0.5;
    }

    .name {
        font-size: var(--lux-text-sm);
        font-weight: 600;
        color: var(--lux-text);
        cursor: pointer;
    }
    .select {
        width: 100%;
        min-height: 32px; /* >=24px hit target (DESIGN.md §0.8) */
        padding: var(--lux-space-2) var(--lux-space-3);
        font-family: var(--lux-font-body);
        font-size: var(--lux-text-sm);
        color: var(--lux-text);
        background: var(--lux-surface);
        border: 1px solid var(--lux-border);
        border-radius: var(--lux-radius-md);
        cursor: pointer;
        transition: border-color var(--lux-transition);
    }
    .select:hover:not(:disabled) {
        border-color: var(--lux-accent-strong);
    }
    /* No :focus-visible rule here on purpose (E4). This file used to write
     `outline: 2px solid var(--lux-accent); outline-offset: 1px` — the wrong token (--lux-accent is the
     TEXT accent, not --lux-focus) and the wrong offset. The one focus contract lives in lux-tokens.css:229
     (2px --lux-focus, 2px offset, measured 4.19-9.27:1 against every background it can land on); every
     component override was a way to drift off it, so the override is gone and the token rule applies. */
    .select:disabled {
        cursor: not-allowed;
    }
</style>
