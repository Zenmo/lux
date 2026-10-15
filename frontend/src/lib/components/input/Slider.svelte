<script lang="ts">
    import { tick } from "svelte"

    // Generic, catalog-driven slider (docs/ui/ARCHITECTURE.md §2c). Renders ANY slider from its metadata
    // (min/max/step/unit/label/value) — no per-slider code. LUX has no slider class, so this is built purely
    // from var(--lux-*) tokens (DESIGN.md §0.1): a filled accent track, a surface thumb, hover + focus-visible
    // states, and a >=24px hit target. Promote to lux-components.css as `.lux-slider` once it stabilises.
    // Two-way `value` via $bindable; `oninput(id, value)` fires on every move.
    // `oncommit(id, value)` fires ONCE, when the knob is let go: that is the moment App asks the engine to
    // apply the value, so a drag across the track is one request instead of one per pixel.
    // The number beside the label is a small text box as well. A value typed there counts as letting go of
    // the knob at that value, once you press Enter or leave the box.
    //
    // `def` is structural, not the catalog's own class — same reasoning as Checkbox's.
    import type { Snippet } from "svelte"

    let {
        def,
        min = undefined,
        max = undefined,
        value = $bindable(),
        oninput,
        oncommit = () => {},
        disabled = false,
        info = undefined,
    }: {
        def: {
            readonly id: string
            readonly label: string
            readonly min: number
            readonly max: number
            readonly step: number
            readonly unit?: string | null
        }
        /** Overrides the DTO's bounds with the model-derived range, when the engine reported one. */
        min?: number
        max?: number
        value?: number
        oninput?: (id: string, value: number) => void
        oncommit?: (id: string, value: number) => void
        disabled?: boolean
        /** `info`: an optional snippet (the row's ⓘ button) rendered beside the value readout, so the label,
         *  the value and the ⓘ share one row and the track alone owns the row below — full width, not
         *  squeezed by a separate info column beside it. */
        info?: Snippet
    } = $props()

    const lo = $derived(min ?? def.min)
    const hi = $derived(max ?? def.max)
    const span = $derived(hi - lo || 1)
    const pct = $derived(
        Math.min(100, Math.max(0, ((Number(value) - lo) / span) * 100)),
    )
    // As many decimals as the step is written with: a step of 0.1 shows one, a step of 0.001 shows three.
    const decimals = $derived(
        Math.min(6, String(def.step).split(".")[1]?.length ?? 0),
    )
    const readout = $derived(formatted(Number(value)))

    /** A number in Dutch notation. Without the thousands dot it is the plain number you would type. */
    function formatted(number: number, useGrouping = true) {
        return number.toLocaleString("nl-NL", {
            minimumFractionDigits: decimals,
            maximumFractionDigits: decimals,
            useGrouping,
            // No minus sign on a number that rounds to zero.
            signDisplay: "negative",
        })
    }

    function handle(e: Event) {
        value = parseFloat((e.target as HTMLInputElement).value)
        oninput?.(def.id, value)
    }

    function commit(e: Event) {
        oncommit?.(def.id, parseFloat((e.target as HTMLInputElement).value))
    }

    // --- The value box. Only digits can be typed. A minus sign only as the first character, and only on a
    // slider that goes below zero. One comma or dot only on a slider with decimals; the two mean the same.
    const allowMinus = $derived(lo < 0)
    const allowDecimal = $derived(decimals > 0)
    // Phones show a number pad, except where a minus sign is needed: that pad often has none.
    const keypad = $derived(
        allowMinus ? "text" : allowDecimal ? "decimal" : "numeric",
    )
    // Wide enough for the longest value the slider can show, so the row stays put while you type.
    const boxWidth = $derived(
        Math.max(formatted(lo).length, formatted(hi).length, readout.length),
    )

    let editing = $state(false)
    let draft = $state("") // the text in the box while you type
    let before = "" // the text the box started with, to tell whether anything was typed

    /** The characters of `text` the box accepts, read from left to right. */
    function allowedPart(text: string) {
        let kept = ""
        for (const char of text) {
            const isDigit = char >= "0" && char <= "9"
            const isMinus = char === "-" && allowMinus && kept === ""
            const isSeparator =
                (char === "," || char === ".")
                && allowDecimal
                && !/[,.]/.test(kept)
            if (isDigit || isMinus || isSeparator) {
                kept += char
            }
        }
        return kept
    }

    /** A typed number rounded to the slider's step, then kept between its minimum and maximum. */
    function onTheSlider(number: number) {
        const rounded =
            def.step > 0 ? Math.round(number / def.step) * def.step : number
        // Cuts off rounding noise such as 12.300000000000001.
        return Math.min(hi, Math.max(lo, Number(rounded.toFixed(10))))
    }

    function startEditing(e: FocusEvent) {
        const box = e.currentTarget as HTMLInputElement
        draft = formatted(Number(value), false)
        before = draft
        editing = true
        // Select the whole number once it is in the box, so typing replaces it.
        tick().then(() => box.select())
    }

    function onBoxInput(e: Event) {
        const box = e.currentTarget as HTMLInputElement
        const kept = allowedPart(box.value)
        if (kept !== box.value) {
            // Take the blocked character out again, and put the cursor back where it was.
            const caret = allowedPart(
                box.value.slice(0, box.selectionStart ?? box.value.length),
            ).length
            box.value = kept
            box.setSelectionRange(caret, caret)
        }
        draft = kept
    }

    function onBoxKey(e: KeyboardEvent) {
        const box = e.currentTarget as HTMLInputElement
        if (e.key === "Enter") {
            box.blur()
        } else if (e.key === "Escape") {
            draft = before // back to the old text, so leaving the box changes nothing
            box.blur()
        }
    }

    function finishEditing() {
        editing = false
        const typed = parseFloat(draft.replace(",", "."))
        if (draft === before || !Number.isFinite(typed)) {
            return
        }
        const next = onTheSlider(typed)
        if (next === value) {
            return
        }
        value = next
        oninput?.(def.id, next)
        oncommit?.(def.id, next)
    }
</script>

<div class="slider" class:disabled>
    <div class="head">
        <label class="name" for={`sl-${def.id}`} title={def.label}>
            {def.label}
        </label>
        <div class="head__right">
            <!-- A label around the box: a click anywhere on it, the unit included, puts the cursor in the box. -->
            <label class="val">
                <input
                    class="val__box"
                    type="text"
                    inputmode={keypad}
                    autocomplete="off"
                    spellcheck="false"
                    value={editing ? draft : readout}
                    {disabled}
                    style={`width:${boxWidth}ch`}
                    aria-label={def.label}
                    onfocus={startEditing}
                    oninput={onBoxInput}
                    onkeydown={onBoxKey}
                    onblur={finishEditing}
                />
                <span class="unit">{def.unit}</span>
            </label>
            {#if info}{@render info()}{/if}
        </div>
    </div>
    <input
        id={`sl-${def.id}`}
        type="range"
        min={lo}
        max={hi}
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
        color: var(--lux-text);
        cursor: pointer;
    }
    .val {
        display: inline-flex;
        align-items: baseline;
        font-family: var(--lux-font-heading);
        font-size: var(--lux-text-base);
        font-variant-numeric: tabular-nums;
        color: var(--card-accent, var(--lux-accent));
        background: var(--chip-bg, transparent);
        padding: 2px 8px;
        border-radius: 6px;
        white-space: nowrap;
        cursor: text;
        transition: box-shadow var(--lux-transition);
    }
    /* A thin edge on hover shows that the number can be typed in. */
    .slider:not(.disabled) .val:hover {
        box-shadow: inset 0 0 0 1px var(--lux-border-strong);
    }
    /* The usual focus ring, drawn around the whole box instead of around the number alone. */
    .val:focus-within {
        outline: 2px solid var(--lux-focus);
        outline-offset: 2px;
    }
    .slider.disabled .val {
        cursor: not-allowed;
    }
    /* The text field itself is invisible: the box around it keeps the look the plain number had. */
    .val__box {
        margin: 0;
        padding: 0;
        border: 0;
        background: transparent;
        font: inherit;
        color: inherit;
        text-align: right;
        cursor: inherit;
    }
    .val__box:focus-visible {
        outline: none; /* drawn on the box around it, see above */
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
        background: var(--lux-bg);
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
        background: var(--lux-bg);
    }

    /* Firefox thumb */
    input[type="range"]::-moz-range-thumb {
        width: 18px;
        height: 18px;
        border-radius: var(--lux-radius-full);
        background: var(--lux-bg);
        border: 2px solid var(--card-hue, var(--lux-accent-fill));
        box-shadow: var(--lux-shadow-1);
    }
    input[type="range"]:hover::-moz-range-thumb {
        border-color: var(--card-accent, var(--lux-accent-strong));
    }
</style>
