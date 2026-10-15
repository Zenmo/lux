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
    /* Centred under the top bar: the hub is a state of the whole screen. --lux-header-offset
       already clears the Calculate bar. accent-fill + on-accent are the same hex in both themes
       (4.86:1). */
    .eha {
        position: fixed;
        top: var(--lux-header-offset);
        left: 50%;
        transform: translateX(-50%);
        z-index: 26;
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-1);
        padding: var(--lux-space-2) var(--lux-space-3);
        border: 1px solid var(--lux-accent-fill);
        border-radius: var(--lux-radius-md);
        background: color-mix(in srgb, var(--lux-accent-fill) 94%, transparent);
        backdrop-filter: blur(8px);
        /* Clicks go through to the map: the capacity-sharing pick needs them. */
        pointer-events: none;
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
