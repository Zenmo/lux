<script lang="ts">
    import type {ProjectLogo} from "../../render-options"
    import Logo from "./Logo.svelte"
    import LanguageSwitch from "./LanguageSwitch.svelte"
    import ThemeToggle from "./ThemeToggle.svelte"
    import ExitFullscreenButton from "./ExitFullscreenButton.svelte"
    import EsdlExportButton from "./EsdlExportButton.svelte"
    import SegmentedControl, {type SegOption,} from "../common/SegmentedControl.svelte"
    import LiveClock from "../../map/LiveClock.svelte"
    import { t } from "../../i18n/labels"
    import InfoPopover from "../common/InfoPopover.svelte"

    // The map's own controls live on the map now: the building selection top-left (MapFilterButton), and the
    // layers and the legend in the drawer at the bottom centre (MapDrawer). What stays up here is what is not
    // about the map's content: which area, how it is drawn, the year's clock, language and theme.
    let {
        logoHeight,
        logos,
        showLogos,
        showZenmo,
        headerWrap,
        datasets,
        dims,
        basemaps,
        dataset = $bindable(),
        viewDim = $bindable(),
        basemap = $bindable(),
        blocked = false,
        publicModel = false,
        onendsession = undefined,
        onesdlexport = undefined,
        busy = false,
    }: {
        logoHeight: number
        logos: ProjectLogo[]
        /** One flag per logo: a logo that doesn't fit is dropped without leaving a gap. */
        showLogos: boolean[]
        showZenmo: boolean
        headerWrap: boolean
        datasets: SegOption[]
        dims: SegOption[]
        basemaps: SegOption[]
        dataset?: string
        viewDim?: string
        basemap?: string
        blocked?: boolean
        /** The model on screen is a public version, with some features switched off. */
        publicModel?: boolean
        onendsession?: () => void | Promise<void>
        /** Downloads the model as an ESDL file; the button is left out when this is not set. */
        onesdlexport?: () => void | Promise<void>
        /** Something is running, such as the year simulation: the ESDL button waits. */
        busy?: boolean
    } = $props()
</script>

<!-- Header is solid (not translucent), so there's nothing to blur behind it; py-0 lets logoHeight set the
     header height (see fitHeader in the parent). The bar never wraps while a logo is on it; `is-wrapping`
     (every logo gone, last resort) re-enables wrapping in the <style> block below. -->
<header
    class="sticky inset-x-0 top-0 z-30 flex items-center gap-3 border-b border-border bg-surface px-4 py-0 lg:fixed lg:gap-4 lg:px-6"
    class:is-wrapping={headerWrap}
    class:lux-blocked={blocked}
    style="min-height:{logoHeight + 1}px"
>
    <h1 class="flex">
        <Logo height={logoHeight} />
    </h1>
    <!-- A public version of a model has some features switched off, and says so next to the logo. The full
         sentence only fits on a wide window; a narrower one shows the short form. The ⓘ explains it either
         way. Like the buttons, it is never dropped from the row, so the logos make room for it. -->
    {#if publicModel}
        <div class="flex items-center gap-1.5 font-heading text-sm font-semibold text-danger-fg">
            <span class="hidden 2xl:inline">{t("app.publicVersion.warning")}</span>
            <span class="2xl:hidden">{t("app.publicVersion.title")}</span>
            <InfoPopover
                title={t("app.publicVersion.title")}
                info={{ what: t("app.publicVersion.info") }}
            />
        </div>
    {/if}
    <!-- TWO SPACERS, one on each side of the button block: both grow from zero, so the leftover space is
         split in two equal halves and the buttons sit in the middle of whatever is left — centred in the
         remaining space, however many logos on the right (LUX on the left is fixed either way). They are
         marked `spacer` because the fit measurement must count their gap but never their width. -->
    <div data-headbar="spacer" aria-hidden="true"></div>
    <!-- The model picker, only when there is more than one model to pick from. -->
    {#if datasets.length > 1}
        <SegmentedControl
            options={datasets}
            bind:value={dataset}
            ariaLabel={t("app.aria.dataset")}
            variant="ghost"
        />
        <span class="h-5 w-px shrink-0 bg-border" aria-hidden="true"></span>
    {/if}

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
    <LiveClock />
    <span class="h-5 w-px shrink-0 bg-border" aria-hidden="true"></span>
    <!-- Language and sun/moon are the same size box, so the gap between them matches
         LanguageSwitch's own internal spacing. -->
    <div class="flex items-center gap-2">
        {#if onesdlexport}
            <EsdlExportButton onclick={onesdlexport} {busy} />
        {/if}
        <ExitFullscreenButton />
        <LanguageSwitch />
        <ThemeToggle />
        {#if onendsession}
            <button
                type="button"
                data-testid="end-session-button"
                onclick={() => onendsession()}
                title={t("app.endSessionHint")}
                aria-label={t("app.endSessionHint")}
                class="flex h-[29px] cursor-pointer items-center gap-1.5 rounded-sm border border-danger-fg/40 bg-danger-bg px-2.5 font-heading text-sm font-semibold text-danger-fg transition hover:border-danger-fg"
            >
                <!-- power -->
                <svg
                    class="h-[15px] w-[15px]"
                    viewBox="0 0 24 24"
                    fill="none"
                    stroke="currentColor"
                    stroke-width="2.5"
                    aria-hidden="true"
                >
                    <path d="M12 3v8M6.3 6.3a8 8 0 1 0 11.4 0" />
                </svg>
                {t("app.endSession")}
            </button>
        {/if}
    </div>
    <div data-headbar="spacer" aria-hidden="true"></div>
    <!-- Project logo(s), then Zenmo — the last children of the bar. Zenmo drops first on a narrow window,
         or unconditionally once there are more than 2 project logos; project logos then drop last index
         first. A dropped logo isn't in the DOM, so it leaves no gap. -->
    {#each logos as logo, i (i)}
        {#if showLogos[i]}
            {#if logo.href}
                <a
                        class="flex"
                        data-headbar="logo-{i}"
                        href={logo.href}
                        target="_blank"
                        rel="noopener"
                >
                    <logo.component height={logoHeight}/>
                </a>
            {:else}
                <div class="flex" data-headbar="logo-{i}">
                    <logo.component height={logoHeight}/>
                </div>
            {/if}
        {/if}
    {/each}
    {#if showZenmo}
        <a class="flex"
           href="https://zenmo.com"
           target="_blank"
           rel="noopener"
           data-headbar="zenmo">
            <Logo brand="zenmo" height={logoHeight}/>
        </a>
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
