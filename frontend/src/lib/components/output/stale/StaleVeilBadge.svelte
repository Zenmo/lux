<script lang="ts">
    // THE FACE (issue #213) — a pale veil at rest, PR #167's badge under the pointer.
    //
    // AT REST a pale, blurring layer lies over the outdated picture, with one pill on it saying what is
    // wrong. It is the same layer that lies over the sliders in filter mode.
    //
    // UNDER THE POINTER (or with the keyboard anywhere inside) the layer goes and the picture is
    // completely clear — nothing is blocked off, hidden or switched off, which was the ask in #140 — and
    // the quieter of the two signals takes over: the amber card border and a centred "Verouderd" label on
    // its top edge. The pill goes at the same moment; by then it has been read, and it would only sit
    // in front of the chart it is talking about.
    //
    // `:focus-within` is not optional: someone stepping through the chart buttons with the keyboard
    // has no pointer to lift the veil with.
    import { t, tf } from "../../../i18n/labels"

    let { count = 0 }: { count?: number } = $props()
</script>

<!-- The overlays are announcements, not controls: `aria-hidden` because StaleChrome already states
     this once for a screen reader, and `pointer-events: none` so none can swallow a click. -->
<div class="stale-veil" aria-hidden="true"></div>
<div class="stale-pill" aria-hidden="true">
    <strong class="stale-pill__what">{t("rc.stale.title")}</strong>
    <span class="stale-pill__why">{tf("rc.stale.why", { n: count })}</span>
</div>

<span class="stale-badge" aria-hidden="true">
    <svg
        viewBox="0 0 24 24"
        width="13"
        height="13"
        aria-hidden="true"
        focusable="false"
    >
        <path
            d="M12 3.6 22 20.4H2L12 3.6Z"
            fill="none"
            stroke="currentColor"
            stroke-width="1.8"
            stroke-linejoin="round"
        />
        <path
            d="M12 9.6v4.4"
            fill="none"
            stroke="currentColor"
            stroke-width="1.8"
            stroke-linecap="round"
        />
        <circle cx="12" cy="17" r="1.05" fill="currentColor" />
    </svg>
    {t("rc.stale.badge")}
</span>

<style>
    /* The veil lies over the whole result card, with the card's own rounded corners. Its colour and blur
     are the same as the layer over the sliders in filter mode. */
    .stale-veil {
        position: absolute;
        inset: 0;
        z-index: 2;
        /* corner-audit: exempt — it follows the card's plain rounded corners. */
        border-radius: 14px;
        background: color-mix(in srgb, var(--lux-surface) 78%, transparent);
        backdrop-filter: blur(2px);
        pointer-events: none;
        transition: opacity 220ms ease;
    }
    :global(.rc-band--scope + .stale-host) .stale-veil {
        border-radius: 0 0 14px 14px;
    }
    :global(.stale-host[data-stale="yes"] .rc-result) {
        transition: border-color 220ms ease;
    }
    /* Clear again, and now the amber line the badge belongs to. Only the colour of the existing border
     changes; width and radius stay, so nothing shifts. */
    :global(.stale-host[data-stale="yes"]:hover .rc-result),
    :global(.stale-host[data-stale="yes"]:focus-within .rc-result) {
        border-color: var(--lux-warning-fg);
    }

    .stale-pill {
        position: absolute;
        top: var(--lux-space-4);
        left: 50%;
        transform: translateX(-50%);
        z-index: 3;
        max-width: min(92%, 380px);
        display: flex;
        flex-direction: column;
        gap: 2px;
        padding: var(--lux-space-2) var(--lux-space-3);
        border: 1px solid var(--lux-warning-fg);
        border-radius: var(--lux-radius-sm);
        background: var(--lux-surface);
        box-shadow: var(--lux-shadow-2);
        color: var(--lux-text);
        text-align: center;
        pointer-events: none;
        transition: opacity 180ms ease;
    }
    .stale-pill__what {
        font: 800 var(--lux-text-sm)/1.2 var(--lux-font-heading);
        color: var(--lux-warning-fg);
        letter-spacing: 0.02em;
    }
    .stale-pill__why {
        font-size: var(--lux-text-xs);
        line-height: 1.35;
        color: var(--lux-text-muted);
    }

    /* CENTRED, where PR #167 had it right-aligned (issue #213). On the top edge and not inside the card
     for the reason that design gives: a label inside the card either covers its tools or pushes the
     header down. */
    .stale-badge {
        position: absolute;
        top: -11px;
        left: 50%;
        transform: translateX(-50%);
        z-index: 3;
        display: inline-flex;
        align-items: center;
        gap: var(--lux-space-1_5);
        padding: 3px var(--lux-space-2);
        border: 1px dashed currentColor;
        border-radius: var(--lux-radius-sm);
        /* Its own ground, not a transparent one: it straddles the top edge of the card. */
        background: var(--lux-surface);
        box-shadow: var(--lux-shadow-1);
        color: var(--lux-warning-fg);
        font: 700 var(--lux-text-xs)/1 var(--lux-font-heading);
        letter-spacing: 0.02em;
        white-space: nowrap;
        opacity: 0;
        pointer-events: none;
        transition: opacity 180ms ease;
    }

    /* The handover: veil and pill out, badge in. */
    :global(.stale-host[data-stale="yes"]:hover) .stale-veil,
    :global(.stale-host[data-stale="yes"]:focus-within) .stale-veil,
    :global(.stale-host[data-stale="yes"]:hover) .stale-pill,
    :global(.stale-host[data-stale="yes"]:focus-within) .stale-pill {
        opacity: 0;
    }
    :global(.stale-host[data-stale="yes"]:hover) .stale-badge,
    :global(.stale-host[data-stale="yes"]:focus-within) .stale-badge {
        opacity: 1;
    }

    /* Whoever turned motion off gets the veil without the fade: the END STATE is the signal, the fade
     was only the dressing. Removing the veil here would remove the signal. */
    @media (prefers-reduced-motion: reduce) {
        :global(.stale-host[data-stale="yes"] .rc-result) {
            transition: none;
        }
        .stale-veil,
        .stale-pill,
        .stale-badge {
            transition: none;
        }
    }
</style>
