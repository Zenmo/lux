<script lang="ts">
    // The standing hub's signpost on the map, the counterpart of EHubSelectionBanner: that one says
    // a hub is being built, this one says one is on. Passive — no buttons, no clicks taken off the
    // map. The ways out stay on the hub card and in the NFATO modal.
    import { t, tf } from "../../i18n/labels"

    let {
        count = 0,
    }: {
        /** how many grid connections the hub holds (ehubState.members) */
        count?: number
    } = $props()
</script>

<aside class="eha" data-testid="ehub-active-banner" data-members={count}>
    <h2 class="eha__title">{t("ehub.title.active")}</h2>
    <p class="eha__count" data-testid="ehub-active-count">
        {tf("ehub.selection.count", { n: count })}
    </p>
</aside>

<style>
    /* The same band the selection banner wears, docked at its edge so the eye stays put when the
       hub lands. accent-fill + on-accent are the same hex in either theme (4.86:1), so it reads
       identically light and dark. */
    .eha {
        position: fixed;
        top: var(--lux-header-offset);
        left: var(--lux-space-3);
        z-index: 26;
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-1);
        padding: var(--lux-space-2) var(--lux-space-3);
        border: 1px solid var(--lux-accent-fill);
        border-radius: var(--lux-radius-md);
        background: color-mix(in srgb, var(--lux-accent-fill) 94%, transparent);
        backdrop-filter: blur(8px);
        /* The clicks it would swallow belong to the map: the capacity-sharing pick works this corner. */
        pointer-events: none;
    }
    /* Level with the selection banner's docked edge, by the same formula. The filter button that
       sits left of it is hidden while a hub stands, so the corner is free. */
    @media (min-width: 1024px) {
        .eha {
            left: calc(
                var(--lux-dock-left-clear) + var(--lux-map-control) +
                    var(--lux-zone-gap)
            );
        }
    }

    .eha__title {
        margin: 0;
        font-family: var(--lux-font-display);
        font-size: var(--lux-text-base);
        line-height: 1.2;
        text-transform: uppercase;
        letter-spacing: 0.06em;
        color: var(--lux-on-accent);
    }
    .eha__count {
        margin: 0;
        font-size: var(--lux-text-xs);
        line-height: 1.35;
        color: var(--lux-on-accent);
    }
</style>
