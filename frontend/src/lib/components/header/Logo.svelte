<script lang="ts">
    import { themeState } from "../../theme.svelte.js"
    import luxLogo from "../../assets/LUX-logo.svg"
    import luxLogoDark from "../../assets/LUX-logo-dark.svg"
    import zenmoLogo from "../../assets/zenmo-logo.svg"
    import zenmoLogoDark from "../../assets/zenmo-logo-dark.svg"

    type Brand = "lux" | "zenmo"
    let {
        height = 32,
        brand = "lux",
        alt = undefined,
    }: { height?: number; brand?: Brand; alt?: string } = $props()

    let failed = $state(false)
    const NAME: Record<Brand, string> = {
        lux: "LUX energy twin",
        zenmo: "Zenmo",
    }
    const label = $derived(alt ?? NAME[brand])
    const src = $derived(
        brand === "lux"
            ? themeState.current === "dark"
                ? luxLogoDark
                : luxLogo
            : themeState.current === "dark"
              ? zenmoLogoDark
              : zenmoLogo,
    )
</script>

<!-- The text wordmark, drawn only when the logo SVG fails to load. Its size is NOT a type-scale choice:
   it is a fraction of the `height` the caller asked the image for, so the fallback fills the same box the
   picture would have. `max(…, var(--lux-text-xs))` keeps the scale's 12px floor underneath that anyway —
   at the default height of 32 the "energy twin" line computes to 10.9px, and a wordmark too small to read
   is not a logo. The two faces are the Holon display and heading fonts, as everywhere else. -->
{#if failed}
    {#if brand === "zenmo"}
        <span
            class="inline-flex items-baseline align-middle"
            role="img"
            aria-label={label}
            style="font-family:var(--lux-font-display); font-size:max({height
                * 0.5}px, var(--lux-text-xs)); line-height:1; color:var(--lux-text)"
        >
            zenmo
        </span>
    {:else}
        <span
            class="inline-flex items-baseline gap-1.5 align-middle"
            role="img"
            aria-label={label}
        >
            <span
                style="font-family:var(--lux-font-display); font-size:max({height
                    * 0.62}px, var(--lux-text-xs)); line-height:1; color:var(--lux-text)"
            >
                LUX
            </span>
            <span
                style="font-family:var(--lux-font-heading); font-size:max({height
                    * 0.34}px, var(--lux-text-xs)); line-height:1; letter-spacing:0.06em; color:var(--lux-accent-fill)"
            >
                energy twin
            </span>
        </span>
    {/if}
{:else}
    <img
        {src}
        alt={label}
        style="height:{height}px; width:auto; display:block"
        onerror={() => (failed = true)}
    />
{/if}
