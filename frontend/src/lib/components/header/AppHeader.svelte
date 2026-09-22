<script>
    import Logo from "./Logo.svelte"
    import LanguageSwitch from "./LanguageSwitch.svelte"
    import ThemeToggle from "./ThemeToggle.svelte"
    import SegmentedControl from "../common/SegmentedControl.svelte"
    import SunClock from "../../map/SunClock.svelte"
    import { t } from "../../i18n/labels"

    // The map's own controls live on the map now: the building selection top-left (MapFilterButton), the
    // legend folded against the top-right edge (MapLegendWindow) and Kaartlagen and Gebouwlagen bottom-left
    // (MapLayersControl). What stays up here is what is not about the map's content: which area, how it is
    // drawn, the year's clock, language and theme.
    let {
        logoHeight,
        logos,
        showLogos,
        showZenmo,
        headerWrap,
        live,
        datasets,
        dims,
        basemaps,
        dataset = $bindable(),
        viewDim = $bindable(),
        basemap = $bindable(),
    } = $props()
</script>

<!-- Header is solid (not translucent), so there's nothing to blur behind it; py-0 lets logoHeight set the
     header height (see fitHeader in the parent). The bar never wraps while a logo is on it; `is-wrapping`
     (every logo gone, last resort) re-enables wrapping in the <style> block below. -->
<header
    class="sticky inset-x-0 top-0 z-30 flex items-center gap-3 border-b border-border bg-surface px-4 py-0 lg:fixed lg:gap-4 lg:px-6"
    class:is-wrapping={headerWrap}
    style="min-height:{logoHeight + 1}px"
>
    <h1 class="flex">
        <Logo height={logoHeight} />
    </h1>
    <!-- Shown only when the engine isn't live, since the screen is then a frozen snapshot. -->
    {#if !live}
        <span
            class="lux-status lux-status--warning"
            title={t("app.static.title")}
        >
            <svg
                viewBox="0 0 24 24"
                width="13"
                height="13"
                fill="none"
                stroke="currentColor"
                stroke-width="2.5"
                aria-hidden="true"
            >
                <circle cx="12" cy="12" r="9" />
                <path d="M12 8v4M12 16h.01" />
            </svg>
            {t("app.static.badge")}
        </span>
    {/if}
    <!-- TWO SPACERS, one on each side of the button block: both grow from zero, so the leftover space is
         split in two equal halves and the buttons sit in the middle of whatever is left — centred in the
         remaining space, however many logos on the right (LUX on the left is fixed either way). They are
         marked `spacer` because the fit measurement must count their gap but never their width. -->
    <div data-headbar="spacer" aria-hidden="true"></div>
    <SegmentedControl
        options={datasets}
        bind:value={dataset}
        ariaLabel={t("app.aria.dataset")}
        variant="ghost"
    />
    <span class="h-5 w-px shrink-0 bg-border" aria-hidden="true"></span>

    <SegmentedControl
        options={dims}
        bind:value={viewDim}
        ariaLabel={t("app.aria.view")}
        variant="light"
    />
    <SegmentedControl
        options={basemaps}
        bind:value={basemap}
        ariaLabel={t("app.aria.basemap")}
        variant="light"
    />

    <span class="h-5 w-px shrink-0 bg-border" aria-hidden="true"></span>
    <!-- "Speel het jaar": play/pause, the simulated time and date, and the playback speed. Always on the
         bar — it is the year's clock, not a map setting; the shadows on the map are switched separately. -->
    <SunClock variant="bar" />
    <span class="h-5 w-px shrink-0 bg-border" aria-hidden="true"></span>
    <!-- Language and sun/moon are the same size box, so the gap between them matches LanguageSwitch's
         own internal spacing. -->
    <div class="flex items-center gap-2">
        <LanguageSwitch />
        <ThemeToggle />
    </div>
    <div data-headbar="spacer" aria-hidden="true"></div>
    <!-- Project logo(s), then Zenmo — the last children of the bar. Zenmo drops first on a narrow window,
         or unconditionally once there are more than 2 project logos; project logos then drop last index
         first. A dropped logo isn't in the DOM, so it leaves no gap. -->
    {#each logos as LogoComponent, i (i)}
        {#if showLogos[i]}
            <div class="flex" data-headbar="logo-{i}">
                <LogoComponent height={logoHeight} />
            </div>
        {/if}
    {/each}
    {#if showZenmo}
        <div class="flex" data-headbar="zenmo">
            <Logo brand="zenmo" height={logoHeight} />
        </div>
    {/if}
</header>

<style>
    header {
        flex-wrap: nowrap;
    }

    header > :global(*) {
        flex: 0 0 auto;
    }

    header > :global([data-headbar="spacer"]) {
        flex: 1 1 0%;
    }

    header.is-wrapping {
        flex-wrap: wrap;
        justify-content: center;
    }

    header.is-wrapping > :global([data-headbar="spacer"]) {
        flex: 0 0 0%;
    }
</style>
