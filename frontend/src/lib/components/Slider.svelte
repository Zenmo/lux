<script>
  // Generic, catalog-driven slider (docs/ui/ARCHITECTURE.md §2c). Renders ANY slider from its metadata
  // (min/max/step/unit/label/value) — no per-slider code. LUX has no slider class, so this is built purely
  // from var(--lux-*) tokens (DESIGN.md §0.1): a filled accent track, a surface thumb, hover + focus-visible
  // states, and a >=24px hit target. Promote to lux-components.css as `.lux-slider` once it stabilises.
  // Two-way `value` via $bindable; `oninput(id, value)` fires on every move. Since A-47 App QUEUES that
  // move instead of sending it — nothing recomputes until the run button is pressed.
  // `describedby` is the id of the `gewijzigd` mark ControlPanel prints beside this control when it is in
  // that queue. Without it the mark is floating text a screen reader never ties to the control it belongs
  // to; with it, moving to the slider reads "…, gewijzigd".
  let { def, value = $bindable(), oninput, disabled = false, describedby = undefined } = $props()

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
    aria-describedby={describedby}
    oninput={handle}
  />
</div>

<style>
  /* Geometry from the remake, not from taste (E4). Measured in the remake clone's Levels XML
     (`if-remake\_alp\Agents\tab*\Levels\Level.level.xml`, <Control Type="Slider"><BasicProperties …>):
     tabElectricity 14x 360x30 + 1x 355x30, tabHeating 13x 360x30, tabMobility 12x 360x30 + 1x 355x30.
     So the slider itself is 360 px wide and 30 px tall; the value read-out is a separate right-aligned
     Text at x=380 (spec tabElectricity §"Value readouts moved from x=245 to x=380"), which makes the
     whole row ~400 px. Both numbers are capped, not fixed: in the 336 px left dock the row is narrower
     than 400 and simply stays 100 %, in the 440/560 px right dock the cap is what stops it stretching. */
  .slider { display: flex; flex-direction: column; gap: var(--lux-space-2); max-width: 400px; }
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
  /* The read-out is ORDINARY TEXT, not accent. It was var(--lux-accent) (teal), which read as a link or
     a control rather than as the number the slider currently holds; --lux-text is the New black #1d1d1b
     in light and #f4f3f0 in dark, so it inverts with the theme instead of being hardcoded. Nothing else
     on the row changes: the rail, the fill and the thumb border stay accent, so the accent still marks
     what is draggable and the number no longer competes with it. It is still distinct from the .name
     label beside it — same colour now, but heading font, one step larger, and tabular-nums. */
  .val {
    font-family: var(--lux-font-heading);
    font-size: var(--lux-text-base);
    font-variant-numeric: tabular-nums;
    color: var(--lux-text);
    white-space: nowrap;
  }
  /* The unit stays --lux-text-muted: against a full-strength black number it reads as the quieter
     half of the pair (7.17:1 on --lux-surface in light, so still AA on its own), which is the
     hierarchy the accent read-out used to get from hue alone. */
  .unit {
    margin-left: var(--lux-space-1);
    font-family: var(--lux-font-body);
    font-size: var(--lux-text-xs);
    color: var(--lux-text-muted);
  }

  /* Range input: reset native chrome, rebuild the rail from tokens. Filled portion = accent up to --pct. */
  input[type='range'] {
    -webkit-appearance: none;
    appearance: none;
    width: 100%;
    max-width: 360px;          /* the remake's slider width (see .slider above) */
    height: 30px;              /* the remake's native-control height; also >=24px hit target (DESIGN.md §0.8) */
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
