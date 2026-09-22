<script>
    // Generic, catalog-driven slider (docs/ui/ARCHITECTURE.md §2c). Renders ANY slider from its metadata
    // (min/max/step/unit/label/value) — no per-slider code. LUX has no slider class, so this is built purely
    // from var(--lux-*) tokens (DESIGN.md §0.1): a filled accent track, a surface thumb, hover + focus-visible
    // states, and a >=24px hit target. Promote to lux-components.css as `.lux-slider` once it stabilises.
    // Two-way `value` via $bindable; `oninput(id, value)` fires on every move (App debounces the POST).
    // `oncommit(id, value)` fires ONCE, when the knob is let go: that is the moment App asks the engine to
    // apply the value, so a drag across the track is one request instead of one per pixel.
    /** `info`: an optional snippet (the row's ⓘ button) rendered beside the value readout, so the label,
     *  the value and the ⓘ share one row and the track alone owns the row below — full width, not
     *  squeezed by a separate info column beside it. */
    let {
        def,
        value = $bindable(),
        oninput,
        oncommit = () => {},
        disabled = false,
        info = undefined,
    } = $props()

    const span = $derived(def.max - def.min || 1)
    const pct = $derived(
        Math.min(100, Math.max(0, ((value - def.min) / span) * 100)),
    )
    const decimals = $derived(def.step > 0 && def.step < 1 ? 1 : 0)
    const readout = $derived(
        Number(value).toLocaleString("nl-NL", {
            minimumFractionDigits: decimals,
            maximumFractionDigits: decimals,
        }),
    )

    function handle(e) {
        value = parseFloat(e.target.value)
        oninput?.(def.id, value)
    }

    function commit(e) {
        oncommit?.(def.id, parseFloat(e.target.value))
    }
</script>

<div class="slider" class:disabled>
    <div class="head">
        <label class="name" for={`sl-${def.id}`} title={def.label}>
            {def.label}
        </label>
        <div class="head__right">
            <output class="val" for={`sl-${def.id}`}>
                {readout}
                <span class="unit">{def.unit}</span>
            </output>
            {#if info}{@render info()}{/if}
        </div>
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
        onchange={commit}
    />
</div>

<style>
    /* No width cap: the row fills whatever the layout gives it (the remake's fixed 360/400px no longer
     applies now the left rail's own width is a redesign choice, not the remake's). The track's empty
     portion is a faint tint of the active type's own hue, not a neutral grey — a colour-coded "well"
     rather than a plain rail. Falls back to plain teal outside a TypeCard. */
    .slider {
        --track-empty: color-mix(
            in srgb,
            var(--card-hue, var(--lux-accent-fill)) 15%,
            var(--lux-surface)
        );
        display: flex;
        flex-direction: column;
    }
    .slider.disabled {
        opacity: 0.5;
    }

    .head {
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: var(--lux-space-3);
    }
    /* The value readout and the ⓘ (when a caller passes one) as one cluster, right-aligned — the track
     below spans the row's full width instead of sharing it with a separate info column. */
    .head__right {
        display: flex;
        align-items: center;
        gap: var(--lux-space-1_5);
        flex: none;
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
        color: var(--card-accent, var(--lux-accent));
        background: var(--chip-bg, transparent);
        padding: 2px 8px;
        border-radius: 6px;
        white-space: nowrap;
    }
    .unit {
        margin-left: var(--lux-space-1);
        font-family: var(--lux-font-body);
        font-size: var(--lux-text-xs);
        color: var(--lux-text-muted);
    }

    /* Range input: reset native chrome, rebuild the rail from tokens. Filled portion = accent up to --pct. */
    input[type="range"] {
        -webkit-appearance: none;
        appearance: none;
        width: 100%;
        height: 30px; /* the remake's native-control height; also >=24px hit target (DESIGN.md §0.8) */
        margin: 0;
        background: transparent;
        cursor: pointer;
    }
    input[type="range"]:disabled {
        cursor: not-allowed;
    }

    /* WebKit track */
    input[type="range"]::-webkit-slider-runnable-track {
        height: 6px;
        border-radius: var(--lux-radius-full);
        background: linear-gradient(
            to right,
            var(--card-hue, var(--lux-accent-fill)) 0%,
            var(--card-hue, var(--lux-accent-fill)) var(--pct),
            var(--track-empty) var(--pct),
            var(--track-empty) 100%
        );
    }
    /* Firefox track + progress */
    input[type="range"]::-moz-range-track {
        height: 6px;
        border-radius: var(--lux-radius-full);
        background: var(--track-empty);
    }
    input[type="range"]::-moz-range-progress {
        height: 6px;
        border-radius: var(--lux-radius-full);
        background: var(--card-hue, var(--lux-accent-fill));
    }

    /* WebKit thumb */
    input[type="range"]::-webkit-slider-thumb {
        -webkit-appearance: none;
        appearance: none;
        margin-top: -6px; /* centre 18px thumb on the 6px track */
        width: 18px;
        height: 18px;
        border-radius: var(--lux-radius-full);
        background: var(--lux-surface);
        border: 2px solid var(--card-hue, var(--lux-accent-fill));
        box-shadow: var(--lux-shadow-1);
        transition:
            border-color var(--lux-transition),
            transform var(--lux-transition);
    }
    input[type="range"]:hover::-webkit-slider-thumb {
        border-color: var(--card-accent, var(--lux-accent-strong));
        transform: scale(1.08);
    }
    input[type="range"]:active::-webkit-slider-thumb {
        background: var(--lux-accent-subtle);
    }

    /* Firefox thumb */
    input[type="range"]::-moz-range-thumb {
        width: 18px;
        height: 18px;
        border-radius: var(--lux-radius-full);
        background: var(--lux-surface);
        border: 2px solid var(--card-hue, var(--lux-accent-fill));
        box-shadow: var(--lux-shadow-1);
    }
    input[type="range"]:hover::-moz-range-thumb {
        border-color: var(--card-accent, var(--lux-accent-strong));
    }
</style>
