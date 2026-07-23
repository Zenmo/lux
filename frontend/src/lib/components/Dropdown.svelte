<script>
  // Generic, catalog-driven dropdown for ENUM-kind sliders (laadstrategie). Renders ANY discrete choice from its
  // metadata (label + def.options[]) — no per-control code. The value is the INDEX into def.options (a number, so
  // it flows through the same numeric POST channel as every other control). When value falls OUTSIDE the option
  // range the engine reports a "gemengde" (mixed) fleet — AnyLogic's "Gevarieerd" — shown here as a disabled,
  // non-selectable current value (DESIGN.md: state also carried by text, not colour alone).
  // `value` is the index via $bindable; `oninput(id, index)` fires on change (App debounces + POSTs like a slider).
  let { def, value = $bindable(), oninput, disabled = false } = $props()

  const options = $derived(def.options ?? [])
  const idx = $derived(Number(value))
  const isMixed = $derived(!(idx >= 0 && idx < options.length))

  function handle(e) {
    value = parseInt(e.target.value, 10)
    oninput?.(def.id, value)
  }
</script>

<div class="dropdown" class:disabled>
  <label class="name" for={`dd-${def.id}`} title={def.label}>{def.label}</label>
  <select
    id={`dd-${def.id}`}
    class="select"
    value={isMixed ? '__mixed__' : String(idx)}
    {disabled}
    aria-label={def.label}
    onchange={handle}>
    {#if isMixed}
      <option value="__mixed__" disabled selected>Gevarieerd (gemengd)</option>
    {/if}
    {#each options as label, i (label)}
      <option value={String(i)}>{label}</option>
    {/each}
  </select>
</div>

<style>
  .dropdown { display: flex; flex-direction: column; gap: var(--lux-space-2); }
  .dropdown.disabled { opacity: 0.5; }

  .name {
    font-size: var(--lux-text-sm);
    font-weight: 600;
    color: var(--lux-text);
    cursor: pointer;
  }
  .select {
    width: 100%;
    min-height: 32px;                 /* >=24px hit target (DESIGN.md §0.8) */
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
  .select:hover:not(:disabled) { border-color: var(--lux-accent-strong); }
  .select:focus-visible { outline: 2px solid var(--lux-accent); outline-offset: 1px; }
  .select:disabled { cursor: not-allowed; }
</style>
