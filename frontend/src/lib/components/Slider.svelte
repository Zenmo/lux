<script>
  // Generic, catalog-driven slider (docs/ui/ARCHITECTURE.md §2c). Renders ANY slider from its metadata
  // (min/max/step/unit/label/value) — no per-slider code. LUX has no slider class, so this is built purely
  // from var(--lux-*) tokens (DESIGN.md §0.1): a filled accent track, a surface thumb, hover + focus-visible
  // states, and a >=24px hit target. Promote to lux-components.css as `.lux-slider` once it stabilises.
  // Two-way `value` via $bindable; `oninput(id, value)` fires on every move (App debounces the POST).
  let { def, value = $bindable(), oninput, disabled = false } = $props()

  const span = $derived(def.max - def.min || 1)
  const pct = $derived(Math.min(100, Math.max(0, ((value - def.min) / span) * 100)))
  const decimals = $derived(def.step > 0 && def.step < 1 ? 1 : 0)
  const readout = $derived(
    Number(value).toLocaleString('nl-NL', { minimumFractionDigits: decimals, maximumFractionDigits: decimals })
  )

  function handle(e) {
    value = parseFloat(e.target.value)
    oninput?.(def.id, value)
  }
</script>

<div class="slider" class:disabled>
  <div class="head">
    <label class="name" for={`sl-${def.id}`} title={def.label}>{def.label}</label>
    <output class="val" for={`sl-${def.id}`}>{readout}<span class="unit">{def.unit}</span></output>
  </div>
  <input
    id={`sl-${def.id}`}
    type="range"
    min={def.min}
    max={def.max}
    step={def.step}
    {value}
    {disabled}
    style={`--pct:${pct}%`}
    aria-label={def.label}
    aria-valuetext={`${readout} ${def.unit}`.trim()}
    oninput={handle}
  />
</div>

<style>
  .slider { display: flex; flex-direction: column; gap: var(--lux-space-2); }
  .slider.disabled { opacity: 0.5; }

  .head {
    display: flex;
    align-items: baseline;
    justify-content: space-between;
    gap: var(--lux-space-3);
  }
  .name {
    font-size: var(--lux-text-sm);
    font-weight: 600;
    color: var(--lux-text);
    cursor: pointer;
  }
  .val {
    font-family: var(--lux-font-heading);
    font-size: var(--lux-text-base);
    font-variant-numeric: tabular-nums;
    color: var(--lux-accent);
    white-space: nowrap;
  }
  .unit {
    margin-left: 3px;
    font-family: var(--lux-font-body);
    font-size: var(--lux-text-xs);
    color: var(--lux-text-muted);
  }

  /* Range input: reset native chrome, rebuild the rail from tokens. Filled portion = accent up to --pct. */
  input[type='range'] {
    -webkit-appearance: none;
    appearance: none;
    width: 100%;
    height: 24px;              /* >=24px hit target (DESIGN.md §0.8) */
    margin: 0;
    background: transparent;
    cursor: pointer;
  }
  input[type='range']:disabled { cursor: not-allowed; }

  /* WebKit track */
  input[type='range']::-webkit-slider-runnable-track {
    height: 6px;
    border-radius: var(--lux-radius-full);
    background: linear-gradient(
      to right,
      var(--lux-accent-fill) 0%,
      var(--lux-accent-fill) var(--pct),
      var(--lux-surface-2) var(--pct),
      var(--lux-surface-2) 100%
    );
    border: 1px solid var(--lux-border);
  }
  /* Firefox track + progress */
  input[type='range']::-moz-range-track {
    height: 6px;
    border-radius: var(--lux-radius-full);
    background: var(--lux-surface-2);
    border: 1px solid var(--lux-border);
  }
  input[type='range']::-moz-range-progress {
    height: 6px;
    border-radius: var(--lux-radius-full);
    background: var(--lux-accent-fill);
  }

  /* WebKit thumb */
  input[type='range']::-webkit-slider-thumb {
    -webkit-appearance: none;
    appearance: none;
    margin-top: -6px;          /* centre 18px thumb on the 6px track */
    width: 18px;
    height: 18px;
    border-radius: var(--lux-radius-full);
    background: var(--lux-surface);
    border: 2px solid var(--lux-accent-fill);
    box-shadow: var(--lux-shadow-1);
    transition: border-color var(--lux-transition), transform var(--lux-transition);
  }
  input[type='range']:hover::-webkit-slider-thumb { border-color: var(--lux-accent-strong); transform: scale(1.08); }
  input[type='range']:active::-webkit-slider-thumb { background: var(--lux-accent-subtle); }

  /* Firefox thumb */
  input[type='range']::-moz-range-thumb {
    width: 18px;
    height: 18px;
    border-radius: var(--lux-radius-full);
    background: var(--lux-surface);
    border: 2px solid var(--lux-accent-fill);
    box-shadow: var(--lux-shadow-1);
  }
  input[type='range']:hover::-moz-range-thumb { border-color: var(--lux-accent-strong); }
</style>
