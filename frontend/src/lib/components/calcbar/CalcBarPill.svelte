<script lang="ts">
    // ── v2 "Pill" — the smallest thing that can still be honest ────────────────────────────────────
    // The argument: this control now floats over the MAP, and the map is the picture people came for.
    // So the module asks for the least screen it can get away with: a rounded pill, the action in
    // words, and the state compressed from a sentence to a COUNT — the one number that decides
    // whether you should press it.
    //
    // What it gives up, deliberately: the resting sentence ("showing the last calculated result") is
    // not drawn. It is not dropped either — it stays in an off-screen live region, so a screen reader
    // still gets it. A hover shows only the button's name, with "not available" while it can't be
    // pressed. That trade is the thing to judge here: is the count enough, or does the picture need the
    // sentence in the open?
    import { tf } from "../../i18n/labels"
    import { icon } from "../../resultsIcons"
    import type { CalcBarViewProps } from "./types"

    let {
        state,
        label,
        note,
        staged,
        busy,
        progress,
        blocked,
        ariaLabel,
        onrun,
    }: CalcBarViewProps = $props()

    // Busy and done are events, not resting states, so the pill lets them take the label's place for
    // the moment they last. At rest and when stale the label stays the action, which is what a button
    // this small has to keep saying.
    const shown = $derived(state === "busy" || state === "flash" ? note : label)
</script>

<button
    type="button"
    class="cb-pill"
    class:lux-blocked={blocked}
    data-testid="rc-calc"
    data-state={state}
    disabled={busy || blocked}
    title={busy || blocked ? tf("common.unavailable", { name: label }) : label}
    aria-label={ariaLabel}
    onclick={onrun}
>
    <span class="cb-pill__ic" aria-hidden="true">
        {#if busy}<span class="cb-spinner"></span>{:else}{@html icon(
                "play",
                22,
            )}{/if}
    </span>
    <span class="cb-pill__label">{shown}</span>
    {#if state === "stale"}<span class="cb-pill__count" aria-hidden="true">
            {staged}
        </span>{/if}
    {#if busy && progress !== null}
        <span class="cb-pill__label cb-pill__percent">
            {Math.floor(progress * 100)}%
        </span>
        <span
            class="cb-pill__bar"
            style:background-size="{progress * 100}% 100%"
        ></span>
    {/if}
    <span class="sr-only" aria-live="polite">{note}</span>
</button>

<style>
    /* Large on purpose: this is the one button that runs the model, and it floats over the map. */
    .cb-pill {
        position: relative;
        display: inline-flex;
        align-items: center;
        gap: var(--lux-space-2);
        min-height: 48px;
        padding: 8px 24px 8px 18px;
        background: var(--lux-accent-fill);
        color: var(--lux-on-accent);
        border: 0;
        border-radius: var(--lux-radius-full);
        box-shadow: var(--lux-shadow-2);
        cursor: pointer;
    }
    .cb-pill:hover:not(:disabled) {
        background: var(--lux-accent-fill-hover);
    }
    .cb-pill:focus-visible {
        outline: 2px solid var(--lux-focus);
        outline-offset: 2px;
    }
    .cb-pill:disabled {
        cursor: progress;
    }
    .cb-pill__ic {
        display: inline-flex;
        flex: none;
    }
    /* The label may shorten to an ellipsis: on a narrow window the dock is narrower than the longest
     "busy" sentence, and the full text stays for screen readers. */
    .cb-pill__label {
        min-width: 0;
        overflow: hidden;
        font: 800 var(--lux-text-lg)/1.2 var(--lux-font-heading);
        letter-spacing: 0.02em;
        white-space: nowrap;
        text-overflow: ellipsis;
    }
    /* The count IS the state here, so it carries the same weight the slab gives its whole note: a
     filled disc that inverts the pill's colours, plus the ring below — never hue alone. */
    .cb-pill__count {
        flex: none;
        min-width: 28px;
        padding: 1px 8px;
        border-radius: var(--lux-radius-full);
        background: var(--lux-on-accent);
        color: var(--lux-accent-fill);
        font: 800 var(--lux-text-base)/1.6 var(--lux-font-heading);
        text-align: center;
    }
    .cb-pill[data-state="stale"] {
        background: var(--lux-accent-fill-hover);
        box-shadow:
            var(--lux-shadow-2),
            0 0 0 3px var(--lux-accent-subtle);
    }
    /* Done: the pill states it for the 1.6 s the flash lasts and then goes back to the action. */
    .cb-pill[data-state="flash"] {
        background: var(--lux-accent-fill-hover);
    }
    .cb-pill:has(.cb-pill__bar) {
        padding: 12px 24px 28px;
    }
    .cb-pill__percent {
        min-width: 4.5ch;
        font-variant-numeric: tabular-nums;
        text-align: right;
    }
    .cb-pill__bar {
        position: absolute;
        inset: auto 24px 14px;
        height: 4px;
        border-radius: var(--lux-radius-full);
        background: color-mix(in srgb, var(--lux-on-accent) 30%, transparent)
            linear-gradient(var(--lux-on-accent), var(--lux-on-accent))
            no-repeat;
        transition: background-size 200ms linear;
    }
    .cb-spinner {
        flex: none;
        width: 20px;
        height: 20px;
        border: 2px solid var(--lux-on-accent);
        border-top-color: transparent;
        border-radius: var(--lux-radius-full);
        animation: cb-spin 900ms linear infinite;
    }
    @keyframes cb-spin {
        to {
            transform: rotate(360deg);
        }
    }
    @media (prefers-reduced-motion: reduce) {
        .cb-spinner {
            animation-duration: 0.01ms;
        }
    }
</style>
