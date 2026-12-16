<script lang="ts">
    // THE CONTEXT CARD that sits under the type buttons — the tab PAGE. Plain white/surface card; the type
    // whose tab is open comes through in the title, the icon, and (via --card-hue/--card-tint) whatever
    // controls it holds — sliders on the main screen, the e-hub body, the Bedrijfsportaal's company stack.
    //
    // It left ControlPanel with TypeTabs, for the same reason: the accent vars and the title are what make
    // a page belong to its button, and a second copy of those rules is a second thing to keep true.
    import TypeIcon from "./TypeIcon.svelte"
    import type { Component, Snippet } from "svelte"
    import type { ThemedColor } from "../../render-options"

    let {
        id,
        labelledBy,
        type,
        icon = undefined,
        accentColor = undefined,
        page = undefined,
        title,
        testid = undefined,
        tight = false,
        busy = false,
        scroll = false,
        titleEnd = undefined,
        children,
    }: {
        id: string
        /** The DOM id of the tab this page belongs to (TypeTabs' `idPrefix`-`id`). */
        labelledBy: string
        /** Which look it wears — the same value the tab carries. */
        type: string
        /** A glyph of the caller's own, drawn instead of the set's own icon for this `type`. */
        icon?: Component<{ size: number }>
        /** A colour of the caller's own, in place of the one its `type` carries. */
        accentColor?: ThemedColor
        /** Which page of that type is open, when the type has more than one. */
        page?: string
        title: string
        testid?: string
        /** Slider rows sit tighter than the card's default gap. */
        tight?: boolean
        busy?: boolean
        /**
         * The card is as tall as its content, but never taller than the height left where it sits. Past that
         * its body scrolls, instead of the card growing and making its container scroll. Opt-in: the
         * container needs a height of its own (Z1's rail), and one that is itself a scroller would end up
         * with two scrollbars for one list.
         */
        scroll?: boolean
        /** Drawn at the right of the title, such as an info button for the whole page. */
        titleEnd?: Snippet
        children: Snippet
    } = $props()

    // Pass both of the caller's colours, and let the rules below pick one per theme.
    const accentStyle = $derived(
        accentColor
            ? `--own-light: ${accentColor.light}; --own-dark: ${accentColor.dark}`
            : undefined,
    )
</script>

<!-- A <div>, not a <section>: `role="tabpanel"` on a sectioning element trips Svelte's
     a11y_no_noninteractive_element_to_interactive_role check. -->
<div
    {id}
    role="tabpanel"
    aria-labelledby={labelledBy}
    tabindex="0"
    class="card"
    class:is-scroll={scroll}
    class:has-own-accent={!!accentColor}
    style={accentStyle}
    data-type={type}
    data-page={page}
    data-testid={testid}
>
    <h3 class="card__title">
        <span class="card__icon">
            {#if icon}
                {@const Glyph = icon}
                <Glyph size={19} />
            {:else}
                <TypeIcon id={type} />
            {/if}
        </span>
        <span class="card__text">{title}</span>
        {#if titleEnd}
            <span class="card__end">{@render titleEnd()}</span>
        {/if}
    </h3>
    <!-- `lux-scroll` only while the body IS the scroller: the visible scrollbar is the only thing
       saying the page continues below the fold. -->
    <div
        class="card__body"
        class:is-controls={tight}
        class:is-busy={busy}
        class:lux-scroll={scroll}
    >
        {@render children()}
    </div>
</div>

<style>
    .card {
        --card-tint: var(--lux-type-electricity-card);
        --card-hue: var(--lux-type-electricity);
        --card-accent: var(--lux-type-electricity-strong);
        --chip-bg: var(--card-tint);
        border: 1px solid var(--lux-border-overlay);
        /* The type's colour strip is the card's top border, so no hairline shows above it. */
        border-top: 6px solid var(--card-hue);
        /* corner-audit: exempt — plain rounded corners, not the house-corner cut var(--lux-radius-lg)
       carries elsewhere; redesign (issue #225 follow-up) direction for this card specifically. */
        border-radius: 14px;
        box-shadow: var(--lux-elevation-overlay);
        /* Plain white/surface — colour lives in the top strip, the icon, the sliders and their badge, not
       the card itself. --card-accent is read by Slider, for its value badge and knob borders. */
        background: var(--lux-surface);
        background-clip: padding-box;
        overflow: hidden;
        /* Never squeezed by its column: with `overflow: hidden` above, a squeeze cuts content off rather
       than making it fit. `.card.is-scroll` overrides this. */
        flex: none;
    }
    .card[data-type="warmte"] {
        --card-tint: var(--lux-type-heat-card);
        --card-hue: var(--lux-type-heat);
        --card-accent: var(--lux-type-heat-strong);
    }
    .card[data-type="mobility"] {
        --card-tint: var(--lux-type-transport-card);
        --card-hue: var(--lux-type-transport);
        --card-accent: var(--lux-type-transport-strong);
    }
    /* E-hub's pale teal tint, on the same card shell the other three types share. Its sliders read the
       type's own -strong token, like the other three. */
    .card[data-type="ehub"],
    .card[data-type="connection"] {
        --card-tint: var(--lux-type-ehub-card);
        --card-hue: var(--lux-type-ehub);
        --card-accent: var(--lux-type-ehub-strong);
    }
    /* Derive the card's three shades from the one colour a caller gave. */
    .card.has-own-accent {
        --card-own: var(--own-light);
        --card-hue: var(--card-own);
        --card-tint: color-mix(
            in srgb,
            var(--card-own) 22%,
            var(--lux-surface)
        );
        --card-accent: color-mix(in srgb, var(--card-own) 70%, var(--lux-text));
    }
    :global([data-theme="dark"]) .card.has-own-accent {
        --card-own: var(--own-dark);
    }
    :global([data-theme="dark"]) .card {
        --chip-bg: color-mix(in srgb, var(--card-tint) 18%, var(--lux-surface));
    }
    .card__title {
        display: flex;
        align-items: center;
        gap: 10px;
        margin: 0;
        padding: var(--lux-space-3) var(--lux-space-4);
        /* No fill of its own. The type's colour sits in the strip along the card's top edge and in the icon
         chip: the selected tab above already carries the full fill, and a second full fill right under it
         would repeat the same signal and make the column loud. */
        border-bottom: 1px solid var(--lux-border);
        font: var(--lux-text-xs)/1.2 var(--lux-font-display);
        letter-spacing: 0.07em;
        text-transform: uppercase;
        color: var(--lux-text);
    }
    /* HolonBLOCK2CAPS carries a lot of built-in bottom leading (its line box sits well below the visible
     glyphs), so `align-items: center` on the row centres the wrong box. line-height:1 on the word
     itself removes most of that slack; flex centring then lands on the glyphs, not the font metrics. */
    .card__title .card__text {
        line-height: 1;
    }
    /* What stands at the right of the title is not part of it: it keeps the type of the text around it,
     not the title's capitals and spacing. */
    .card__title .card__end {
        display: flex;
        margin-left: auto;
        font: var(--lux-text-sm) / 1.4 var(--lux-font-body);
        letter-spacing: normal;
        text-transform: none;
    }
    /* The icon rides in a chip of the type's full colour with ink on it, the same pairing as the selected
     tab, so the card and its tab read as one thing. */
    .card__icon {
        display: grid;
        place-items: center;
        flex: none;
        width: 26px;
        height: 26px;
        /* corner-audit: exempt — a small icon chip, same flat-corner direction as .card above. */
        border-radius: 7px;
        background: var(--card-hue);
        color: var(--lux-type-ink);
    }

    .card__body {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-5);
        padding: var(--lux-space-4);
    }
    .card__body.is-controls {
        gap: var(--lux-space-4);
    }
    .card__body.is-busy {
        opacity: 0.6;
    }

    /* The card is as tall as its content. It never grows past that, but it shrinks when it would reach the
     bottom of its column. Then the BODY scrolls, so the title stays put. The 120px floor keeps the title
     and about one control in view. Only when even that does not fit does the container scroll again. */
    .card.is-scroll {
        display: flex;
        flex-direction: column;
        flex: 0 1 auto;
        min-height: 120px;
    }
    .card.is-scroll .card__title {
        flex: none;
    }
    /* overscroll-behavior keeps the wheel in the body instead of carrying on into the rail behind it. */
    .card.is-scroll .card__body {
        min-height: 0;
        overflow-y: auto;
        overscroll-behavior: contain;
    }
</style>
