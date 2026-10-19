<script lang="ts">
    // THE FOUR TYPE BUTTONS — Elektriciteit · Warmte · Transport · and a fourth (E-hub on the main screen,
    // Aansluiting in the Bedrijfsportaal), as ONE component, because two screens have to draw them the same.
    // They were written for ControlPanel (Z1) and lived there alone until the Bedrijfsportaal asked for the
    // same row; copying the markup and the six colour rules would have meant two places to keep identical, so
    // the row moved here whole and both screens render this.
    //
    // Colour is never the only cue, exactly as before: the active button has a fill AND a lifted shadow AND
    // weight 800 AND its own icon shape, so the row still reads in greyscale.
    import TypeIcon from "./TypeIcon.svelte"
    import { rovingTabs } from "../../tablist.js"
    import type { Component } from "svelte"
    import type { ProjectColor } from "../../render-options"

    export interface TypeTab {
        /** What `onpick` hands back — the caller's own id for this tab. */
        readonly id: string
        /** Which look it wears (icon + colour): electricity | warmte | mobility | ehub | connection. */
        readonly type: string
        /** A glyph of the caller's own, drawn instead of the set's own icon for this `type`. */
        readonly icon?: Component<{ size: number }>
        /** A colour of the caller's own, in place of the one its `type` carries. */
        readonly accentColor?: ProjectColor
        readonly label: string
        /** Rendered, but announced as unavailable — never hidden (a missing button explains nothing). */
        readonly disabled?: boolean
        readonly title?: string
        readonly testid?: string
        /** This tab holds something live right now — drawn as a dot, so it is findable while another tab is open. */
        readonly marked?: boolean
        /** What the dot means, for screen readers. Required for the dot to carry any meaning at all. */
        readonly markLabel?: string
        /** The thing behind the dot is not just there but ON right now — the dot breathes (scales up
            and down). E-hub passes this while a hub is ACTIVE: the mode is findable from every type
            tab without opening the fourth one. Size only; the colour never changes. */
        readonly pulsing?: boolean
    }

    let {
        tabs,
        active,
        ariaLabel,
        idPrefix,
        controls,
        testid = undefined,
        onpick,
    }: {
        tabs: readonly TypeTab[]
        /** The selected tab's id, or null when the selection lives somewhere else entirely. */
        active: string | null
        ariaLabel: string
        /** Prefix for each button's DOM id, so a panel can point back at its tab with aria-labelledby. */
        idPrefix: string
        /** The id of the tabpanel these tabs drive. */
        controls: string
        testid?: string
        onpick: (id: string) => void
    } = $props()

    /**
     * A caller's own colour, handed to the CSS below as two properties rather than one: the stylesheet
     * picks between them per theme, which it could not do if the live value arrived inline — an inline
     * declaration beats every rule that would have swapped it.
     */
    const ownAccent = (color: ProjectColor | undefined) =>
        color
            ? `--own-light: ${color.light}; --own-dark: ${color.dark ?? color.light}`
            : undefined
</script>

<div
    class="types"
    role="tablist"
    aria-label={ariaLabel}
    use:rovingTabs
    data-testid={testid}
>
    {#each tabs as tab (tab.id)}
        <button
            type="button"
            role="tab"
            id={`${idPrefix}-${tab.id}`}
            aria-selected={active === tab.id}
            aria-controls={controls}
            aria-disabled={tab.disabled ? "true" : undefined}
            class="type"
            data-type={tab.type}
            data-testid={tab.testid}
            title={tab.title}
            class:type--own-accent={!!tab.accentColor}
            style={ownAccent(tab.accentColor)}
            onclick={() => onpick(tab.id)}
        >
            <span class="type__icon">
                {#if tab.icon}
                    <tab.icon size={24} />
                {:else}
                    <TypeIcon id={tab.type} size={24} />
                {/if}
            </span>
            <span class="type__label">{tab.label}</span>
            {#if tab.marked}
                <span
                    class="type__dot"
                    class:type__dot--pulse={tab.pulsing}
                    data-testid="type-tab-dot"
                    aria-hidden="true"
                ></span>
                {#if tab.markLabel}<span class="type__sr">
                        {tab.markLabel}
                    </span>{/if}
            {/if}
        </button>
    {/each}
</div>

<style>
    /* One row of equal columns, whatever the count: `minmax(0, 1fr)` is what lets a long word ellipsis
     instead of pushing the row wider than its panel. The row sits in a shared grey groove — one unit,
     not four separate boxed buttons — so the groove carries the padding and gap, not each button. */
    .types {
        display: grid;
        grid-auto-flow: column;
        grid-auto-columns: minmax(0, 1fr);
        gap: 2px;
        background: var(--lux-surface-2);
        border-radius: 10px;
        padding: 3px;
    }
    .type {
        position: relative;
        display: flex;
        flex-direction: column;
        align-items: center;
        justify-content: flex-start;
        gap: var(--lux-space-1_5);
        min-height: 60px;
        padding: var(--lux-space-2) 2px;
        border: 0;
        border-radius: 7px;
        background: transparent;
        color: var(--lux-text);
        font: 600 var(--lux-text-xs)/1.15 var(--lux-font-heading);
        cursor: pointer;
        transition: background var(--lux-transition);
    }
    .type:hover:not([aria-selected="true"]) {
        background: var(--lux-surface);
    }
    .type[aria-disabled="true"] {
        opacity: 0.55;
    }
    /* 24px of glyph in a stated 25px box, so the four labels start on the same line whatever the svg. */
    .type__icon {
        display: grid;
        place-items: center;
        height: 25px;
    }
    .type__label {
        text-align: center;
        overflow-wrap: anywhere;
        font-weight: normal;
    }
    /* "There is something in here" — visible from any other tab, with a ring so it reads on the active
     fill as well as on the groove. The word behind it is .type__sr, never colour alone. */
    .type__dot {
        position: absolute;
        top: 5px;
        right: 5px;
        width: 7px;
        height: 7px;
        border-radius: var(--lux-radius-full);
        background: var(--lux-accent-fill);
        box-shadow: 0 0 0 2px var(--lux-surface-2);
    }
    .type[aria-selected="true"] .type__dot {
        background: var(--lux-type-ink);
        box-shadow: none;
    }
    /* The dot BREATHES while the thing behind it is on (a standing energy hub): it scales up and
       down and nothing else moves — no colour change, no blinking — so the mark reads the same on
       any screenshot and for anyone who cannot see the motion. While on, the dot also grows a
       THICK BORDER in a lighter shade of its own colour (the accent-fill teal, 55% into white),
       so the breathing reads at 11px, not 7px, and the small dot stays findable inside the
       active button's fill. Reduced motion gets the steady bordered dot: the mark stays, only
       the breathing stops (same rule as lux-progress in App.svelte). */
    @keyframes type-dot-pulse {
        0%,
        100% {
            transform: scale(1);
        }
        50% {
            transform: scale(1.5);
        }
    }
    .type__dot--pulse {
        border: 2px solid color-mix(in srgb, var(--lux-accent-fill) 55%, #fff);
        animation: type-dot-pulse 1.6s ease-in-out infinite;
    }
    @media (prefers-reduced-motion: reduce) {
        .type__dot--pulse {
            animation: none;
        }
    }
    .type__sr {
        position: absolute;
        width: 1px;
        height: 1px;
        padding: 0;
        margin: -1px;
        overflow: hidden;
        clip-path: inset(50%);
        white-space: nowrap;
    }

    /* ONE COLOUR PER BUTTON, read twice below: the icon carries it while the button is inactive, so the
     row reads as four different things before anything is selected, and it becomes the fill when the
     button is picked. Each type names its own; a caller with a colour of its own sets --type-accent
     inline, which beats these. A type this set has never heard of lands on the app accent rather than
     on nothing at all. The E-hub's own colour happens to BE that teal — the hub is of this app, and
     the standing hub's apparentness is the map's spotlight's job, not the fourth tab's hue. */
    .type {
        --type-accent: var(--lux-accent-fill);
    }
    .type[data-type="electricity"] {
        --type-accent: var(--lux-type-electricity);
    }
    .type[data-type="warmte"] {
        --type-accent: var(--lux-type-heat);
    }
    .type[data-type="mobility"] {
        --type-accent: var(--lux-type-transport);
    }
    .type[data-type="ehub"],
    .type[data-type="connection"] {
        --type-accent: var(--lux-type-ehub);
    }
    /* The caller's own, after the five above so it wins the tie on source order. */
    .type.type--own-accent {
        --type-accent: var(--own-light);
    }
    :global([data-theme="dark"]) .type.type--own-accent {
        --type-accent: var(--own-dark);
    }
    .type .type__icon {
        color: var(--type-accent);
    }

    /* Active: fill + weight 800 + a lifted shadow + the word, cues on top of the hue. */
    .type[aria-selected="true"] {
        background: var(--type-accent);
        font-weight: 800;
        color: var(--lux-type-ink);
        box-shadow: 0 1px 4px rgba(0, 0, 0, 0.15);
    }
    .type[aria-selected="true"] .type__icon {
        color: var(--lux-type-ink);
    }
</style>
