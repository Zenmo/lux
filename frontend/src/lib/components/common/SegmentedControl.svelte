<script module lang="ts">
    /** One choice in the strip. `value` is whatever `value` is compared against — a string, or a slot index. */
    export type SegOption = {
        value: any
        label: string
        /** the engine cannot serve it — not clickable */
        disabled?: boolean
        /** the original has it, this app does not yet — still clickable */
        notBuilt?: boolean
        /** glyph name, see the `glyph` snippet below */
        icon?: string
        /** the icon IS the segment: the label moves into a screen-reader-only span and (through `title`) into
         *  the tooltip — never thrown away */
        hideLabel?: boolean
        title?: string
        testid?: string
    }
</script>

<script lang="ts">
    /**
     * THE choice list — one control for every "pick exactly one of these" in the app: a connected box of
     * square choices. Anything genuinely independent on/off (a checkbox) stays a checkbox instead.
     *
     * Selection never rides on hue alone. The chosen segment carries FOUR cues at once:
     *   1. a filled background (the one cue that is colour),
     *   2. a much bigger luminance step than its neighbours, so it survives a greyscale print,
     *   3. weight 800 against 600,
     *   4. shape — it lifts out of the strip as a card (shadow + its own border).
     *
     * API kept backwards-compatible with the header's uses in App.svelte:
     *   <SegmentedControl options={[{value,label}]} bind:value ariaLabel="…" />
     *
     * Extensions (this file is the primitive; everything else consumes it):
     *   - options[].notBuilt  — a choice the app doesn't build yet. Stays clickable (opens the
     *                           "not built yet" panel) and carries a dashed chip inside itself.
     *   - options[].disabled  — the engine genuinely cannot serve it: not clickable, label still readable,
     *                           marked with a lock glyph and a hatched fill (never by colour alone). Set
     *                           `notBuilt` as well when it should ALSO carry the chip.
     *   - options[].icon      — an optional small glyph left of the label.
     *   - options[].hideLabel — the glyph stands alone and the label becomes screen-reader-only. Pass
     *                           `title` as well: that is where the mouse user reads the word.
     *   - layout="wrap"       — same strip, allowed to run onto a second line (5+ options).
     *   - layout="column"     — vertical variant for long lists; segments go full width, label left-aligned.
     *   - after               — a snippet rendered per option NEXT TO the segment, inside the box. This is
     *                           how the scenario list keeps its ⓘ button reachable per row.
     *   - onselect            — for call sites that own their state and only want the click; when it is
     *                           given, `value` is read-only and never written.
     *   - variant             — visual only:
     *       'boxed'  (default) — house-corner card, teal-fill active. Every non-header call site.
     *       'light'            — header's 2D/3D, Kaart/Foto: active segment is white instead of teal-filled.
     *       'ghost'            — header's dataset picker: no track, each option is its own button.
     */

    import { uiDocument } from "../../uiRoot"
    import type { Snippet } from "svelte"
    import { t } from "../../i18n/labels"

    let {
        /** [{ value, label, disabled?, notBuilt?, icon?, title?, testid? }] */
        options = [],
        value = $bindable(),
        ariaLabel = "",
        variant = "boxed",
        /**
         * 'tabs'  → role=tablist/tab   (+aria-selected)
         * 'radio' → role=radiogroup/radio (+aria-checked)
         * 'multi' → role=group of toggles (+aria-pressed); `value` is then the ARRAY of chosen values and
         *           `onselect` fires with the one that was hit, for the call site to toggle. Same box, same
         *           cues — used where several answers may be on at once (the neighbourhood picker).
         */
        as = "tabs",
        /** 'row' (default) · 'wrap' (may run onto a second line) · 'column' (vertical, full-width segments) */
        layout = "row",
        /** 'md' (default) · 'sm' (dense rows: the overflow group, in-card sub-choices) */
        size = "md",
        /** id of the panel the segments drive, for role=tabs */
        controls = undefined,
        /** segment ids become `${idPrefix}${value}` — needed where a tabpanel points back with aria-labelledby */
        idPrefix = undefined,
        /** called with the picked value; when given, `value` is treated as read-only */
        onselect = undefined,
        /** the WHOLE strip is inert (e.g. the portal's compare header). Per-option `disabled` is the other case. */
        disabled = false,
        /** data-testid on the container */
        testid = undefined,
        /** snippet(option) rendered beside each segment, inside the box (e.g. an ⓘ button) */
        after = undefined,
    }: {
        options?: SegOption[]
        value?: any
        ariaLabel?: string
        as?: "tabs" | "radio" | "multi"
        layout?: "row" | "wrap" | "column"
        size?: "md" | "sm"
        controls?: string
        idPrefix?: string
        onselect?: (value: any) => void
        disabled?: boolean
        testid?: string
        after?: Snippet<[SegOption]>
        variant?: "boxed" | "light" | "ghost"
    } = $props()

    const tabs = $derived(as === "tabs")
    const multi = $derived(as === "multi")
    const isOn = (v: any) =>
        Array.isArray(value) ? value.includes(v) : value === v

    function pick(opt: SegOption) {
        if (opt.disabled) {
            return
        }
        if (onselect) {
            onselect(opt.value)
        } else {
            value = opt.value
        }
    }

    /** Roving focus, same keys as lib/tablist.ts but working for role=radio too, so this file stays self-contained. */
    function roving(node: HTMLElement) {
        // A multi-select group is NOT a roving set: every toggle stays in the Tab order, as toggles should be.
        if (node.dataset.multi === "true") {
            return { destroy() {} }
        }
        const items = () =>
            Array.from(
                node.querySelectorAll<HTMLElement>(
                    '[role="tab"],[role="radio"]',
                ),
            )
        const chosen = (el: HTMLElement) =>
            el.getAttribute("aria-selected") === "true"
            || el.getAttribute("aria-checked") === "true"
        function applyTabindex() {
            const list = items()
            let sel = list.findIndex(chosen)
            if (sel < 0) {
                sel = 0
            }
            list.forEach((el, i) => {
                el.tabIndex = i === sel ? 0 : -1
            })
        }
        function onKeydown(e: KeyboardEvent) {
            const list = items()
            const i = list.indexOf(uiDocument().activeElement as HTMLElement)
            if (i < 0) {
                return
            }
            let ni = i
            switch (e.key) {
                case "ArrowRight":
                case "ArrowDown":
                    ni = (i + 1) % list.length
                    break
                case "ArrowLeft":
                case "ArrowUp":
                    ni = (i - 1 + list.length) % list.length
                    break
                case "Home":
                    ni = 0
                    break
                case "End":
                    ni = list.length - 1
                    break
                default:
                    return
            }
            e.preventDefault()
            list[ni].focus()
            list[ni].click() // automatic activation — the segment's own onclick sets the state
        }
        node.addEventListener("keydown", onKeydown)
        applyTabindex()
        const mo = new MutationObserver(applyTabindex)
        mo.observe(node, {
            attributes: true,
            subtree: true,
            attributeFilter: ["aria-selected", "aria-checked"],
        })
        return {
            destroy() {
                node.removeEventListener("keydown", onKeydown)
                mo.disconnect()
            },
        }
    }
</script>

<!-- Glyph set kept deliberately small — a shape is added only when a specific segment needs one:
       · lock    — this app's own honesty mark for a choice the engine refuses;
       · factory — the business-park area choice;
       · home    — the residential area choice;
       · region  — the region area choice.
     All four share one drawing language: 24x24 box, no fill, currentColor stroke at 2, so they inherit
     the segment's ink and its chosen/unchosen state without a rule of their own. -->
{#snippet glyph(name: string)}
    {#if name === "lock"}
        <svg
            viewBox="0 0 24 24"
            width="12"
            height="12"
            fill="none"
            stroke="currentColor"
            stroke-width="2"
            aria-hidden="true"
        >
            <rect x="3" y="11" width="18" height="11" rx="2" />
            <path d="M7 11V7a5 5 0 0 1 10 0v4" />
        </svg>
    {:else if name === "factory"}
        <!-- Chimney on the left, sawtooth shed roof to the right of it, standing on the ground line. -->
        <svg
            viewBox="0 0 24 24"
            width="14"
            height="14"
            fill="none"
            stroke="currentColor"
            stroke-width="2"
            stroke-linejoin="round"
            aria-hidden="true"
        >
            <path d="M2 21h20" />
            <path d="M5 21V6h3v6" />
            <path d="M8 21V12l5 3v-3l5 3v6" />
        </svg>
    {:else if name === "home"}
        <!-- Roof, two walls, a door — the plainest house that still reads as one at 14 px. -->
        <svg
            viewBox="0 0 24 24"
            width="14"
            height="14"
            fill="none"
            stroke="currentColor"
            stroke-width="2"
            stroke-linejoin="round"
            aria-hidden="true"
        >
            <path d="M3 10.5 12 3l9 7.5" />
            <path d="M5 9.5V21h14V9.5" />
            <path d="M10 21v-6h4v6" />
        </svg>
    {:else if name === "region"}
        <!-- A folded map with one internal border: an AREA of buurten, not a single building. -->
        <svg
            viewBox="0 0 24 24"
            width="14"
            height="14"
            fill="none"
            stroke="currentColor"
            stroke-width="2"
            stroke-linejoin="round"
            aria-hidden="true"
        >
            <path d="M2 6.5 9 4l6 2.5L22 4v13.5L15 20l-6-2.5L2 20z" />
            <path d="M9 4v13.5" />
            <path d="M15 6.5V20" />
        </svg>
    {/if}
{/snippet}

<div
    class="seg seg--{layout} seg--{size} seg--{variant}"
    class:seg--off={disabled}
    role={multi ? "group" : tabs ? "tablist" : "radiogroup"}
    aria-label={ariaLabel}
    data-testid={testid}
    data-multi={multi ? "true" : undefined}
    use:roving
>
    {#each options as opt (opt.value)}
        {@const on = isOn(opt.value)}
        {@const item = after ? "seg__row" : ""}
        <div class={item || undefined} role="presentation">
            <button
                type="button"
                role={multi ? undefined : tabs ? "tab" : "radio"}
                id={idPrefix ? `${idPrefix}${opt.value}` : undefined}
                aria-selected={tabs && !multi ? on : undefined}
                aria-checked={!tabs && !multi ? on : undefined}
                aria-pressed={multi ? on : undefined}
                aria-controls={tabs && !multi ? controls : undefined}
                disabled={opt.disabled || disabled || undefined}
                title={opt.title}
                data-testid={opt.testid}
                data-value={opt.value}
                class="seg__btn"
                class:is-active={on}
                class:seg__btn--off={opt.disabled}
                class:seg__btn--icon={opt.hideLabel}
                onclick={() => pick(opt)}
            >
                {#if opt.disabled}<span class="seg__glyph" aria-hidden="true">
                        {@render glyph("lock")}
                    </span>
                {:else if opt.icon}<span class="seg__glyph" aria-hidden="true">
                        {@render glyph(opt.icon)}
                    </span>{/if}
                <!-- hideLabel: the word leaves the strip but not the button — it stays here for the screen reader
             and it is on the button as `title` for the mouse. Never a naked icon. -->
                {#if opt.hideLabel}<span class="sr-only">{opt.label}</span>
                {:else}<span class="seg__label">{opt.label}</span>{/if}
                {#if opt.notBuilt}<span class="seg__todo">
                        {t("seg.notBuilt")}
                    </span>{/if}
            </button>
            {#if after}{@render after(opt)}{/if}
        </div>
    {/each}
</div>

<style>
    /* Geometry is defined locally rather than via the global `.lux-seg button {…}` rule, because that rule
     would also style the ⓘ button a call site passes through the `after` snippet, which is not a segment. */
    .seg {
        display: inline-flex;
        align-items: center;
        vertical-align: middle;
        padding: 3px;
        gap: 2px;
        background: var(--lux-surface-2);
        border-radius: var(--lux-radius-sm);
        flex-wrap: nowrap;
    }
    .seg--wrap {
        flex-wrap: wrap;
    }
    /* Choice lists are full-bleed rows, not an inset strip: no outer padding/gap/background of their own —
     each row draws its own hairline divider instead (below). */
    .seg--column {
        display: flex;
        flex-direction: column;
        align-items: stretch;
        width: 100%;
        padding: 0;
        gap: 0;
        background: none;
        /* corner-audit: exempt — full-bleed list (its own outer card carries the house shape), not a
       lifted strip; squaring here just removes the (now invisible) strip's own corners. */
        border-radius: 0;
    }
    .seg--column > :global(*) {
        width: 100%;
    }

    /* A per-option row exists only when a call site passes the `after` snippet (the scenario list's ⓘ). */
    .seg__row {
        display: flex;
        align-items: center;
        gap: var(--lux-space-1);
    }
    .seg__row .seg__btn {
        flex: 1 1 auto;
        min-width: 0;
    }
    .seg--column .seg__row:not(:last-child) {
        border-bottom: 1px solid var(--lux-border);
    }

    .seg__btn {
        display: inline-flex;
        align-items: center;
        justify-content: center;
        gap: var(--lux-space-1_5);
        font: 600 var(--lux-text-sm)/1.15 var(--lux-font-heading);
        padding: 6px 12px;
        border: 0;
        /* Square top-right corner (house corner-radius rule); the group outline (`.seg` above) gets its
       own radius independently, from --lux-radius-sm. */
        border-radius: 4px 0 4px 4px;
        background: transparent;
        color: var(--lux-text-muted);
        cursor: pointer;
        text-align: center;
        transition:
            background var(--lux-transition),
            color var(--lux-transition);
    }
    .seg--sm .seg__btn {
        font-size: var(--lux-text-xs);
        padding: 4px 9px;
    }
    /* Choice lists (scenario, Bedrijfsportaal's stack picker) read as rows, not compact chips — more
     breathing room per row than the default strip, no corner cut (the rows are flush, not a lifted
     chip), and a 3px rail on the left that lights up on the active row instead. */
    .seg--column .seg__btn {
        justify-content: flex-start;
        text-align: left;
        padding: 9px var(--lux-space-4);
        /* corner-audit: exempt — a full-bleed row, not a lifted card; the house corner is a card-shape
       cue this list deliberately drops (see .seg--column above). */
        border-radius: 0;
        border-left: 3px solid transparent;
    }
    .seg__label {
        overflow: hidden;
        text-overflow: ellipsis;
        white-space: nowrap;
    }
    .seg--wrap .seg__label,
    .seg--column .seg__label {
        white-space: normal;
    }
    .seg__glyph {
        flex: none;
        display: inline-flex;
    }

    .seg__btn:hover:not(.is-active):not(:disabled) {
        background: var(--lux-surface);
        color: var(--lux-text);
    }
    .seg__btn:focus-visible {
        outline: 2px solid var(--lux-focus);
        outline-offset: 1px;
    }

    /* The chosen segment: fill + luminance step + weight 800 + a card lifted out of the strip.
     Four cues, one of which is colour — never colour alone. */
    .seg__btn.is-active {
        background: var(--lux-accent-fill);
        color: var(--lux-on-accent);
        font-weight: 800;
        box-shadow: 0 1px 2px rgba(0, 0, 0, 0.28);
    }

    /* 'column' — the app's choice lists (scenario, Bedrijfsportaal's stack picker): a tinted row instead
     of a solid fill, since a full-width chip of solid colour reads heavier than a list needs. Still two
     cues beyond hue: weight 800 (inherited from .seg__btn.is-active) and the left rail. */
    .seg--column .seg__btn.is-active {
        background: var(--lux-accent-subtle);
        color: var(--lux-accent-fill);
        border-left-color: var(--lux-accent-fill);
        box-shadow: none;
    }

    /* When an `after` control rides beside the segment (the scenario list's ⓘ), the tint and rail belong
     to the whole row — otherwise the icon sits on plain white next to a tinted label. The segment
     itself goes transparent so the two don't double up. */
    .seg--column .seg__row {
        border-left: 3px solid transparent;
        /* The segment button carries its own left inset (padding, above); the row needs the matching
       inset on the right for whatever `after` renders there (the scenario list's ⓘ), so it isn't
       flush against the card's edge. */
        padding-right: var(--lux-space-3);
    }
    .seg--column .seg__row:has(.seg__btn.is-active) {
        background: var(--lux-accent-subtle);
        border-left-color: var(--lux-accent-fill);
    }
    .seg--column .seg__row .seg__btn {
        border-left: none;
    }
    .seg--column .seg__row .seg__btn.is-active {
        background: transparent;
    }

    /* The whole strip inert (the portal's compare header): dimmed and not clickable, but NOT re-marked
     per option — the panel body says in words what it is. */
    .seg--off {
        opacity: 0.75;
    }
    .seg--off .seg__btn {
        cursor: not-allowed;
    }

    /* 'light' — header's 2D/3D, Kaart/Foto: active segment is white instead of teal-filled. */
    .seg--light .seg__btn.is-active {
        background: var(--lux-surface);
        color: var(--lux-accent-strong);
        box-shadow: 0 1px 3px rgba(0, 0, 0, 0.18);
    }

    /* 'ghost' — header's dataset picker: no track, each option is its own button. A button that shows its name
     is as wide as the name; one with only an icon is a square. */
    .seg--ghost {
        padding: 0;
        gap: var(--lux-space-1);
        background: transparent;
        border: 0;
        border-radius: 0;
    }
    .seg--ghost .seg__btn {
        min-width: 32px;
        height: 32px;
        padding: 0 10px;
        border-radius: var(--lux-radius-sm);
    }
    .seg--ghost .seg__btn--icon {
        width: 32px;
        padding: 0;
    }
    .seg--ghost .seg__btn:hover:not(.is-active):not(:disabled) {
        background: var(--lux-surface-2);
        color: var(--lux-text);
    }
    .seg--ghost .seg__btn.is-active {
        background: var(--lux-accent-subtle);
        color: var(--lux-accent);
        font-weight: 600;
        box-shadow: none;
    }

    /* An option the engine cannot serve: readable, not clickable, and it says why in words + a lock. */
    .seg__btn--off {
        cursor: not-allowed;
        color: var(--lux-text-faint);
        background: repeating-linear-gradient(
            -45deg,
            transparent,
            transparent 4px,
            var(--lux-border) 4px,
            var(--lux-border) 5px
        );
    }

    /* A choice the app doesn't build yet says so ON the segment, in words. Dashed outline + the
     sentence carry it; colour carries nothing here. */
    .seg__todo {
        flex: none;
        font-size: var(--lux-text-xs);
        font-weight: 600;
        line-height: 1.1;
        color: currentColor;
        opacity: 0.85;
        border: 1px dashed currentColor;
        border-radius: var(--lux-radius-sm);
        padding: 1px 5px;
    }
</style>
