<script lang="ts">
    // Icon only, no visible word: the hover text and aria-label carry the words instead, since a header
    // carrying three choice lists, four buttons and two logos has no room to spare for it. The hover
    // shows the button's name; the aria-label says where a click goes.
    //
    // Colour carries nothing here (colourblind-safe): which theme is active reads from the icon's
    // SHAPE — a sun (light theme active) or a moon (dark theme active) — and from the aria text.
    // There is no colour difference between the two states.
    import { themeState, toggleTheme } from "../../theme.svelte.js"
    import { t } from "../../i18n/labels"

    // One sentence says both where you are and where you're going: "Switch to light theme" appears on
    // the moon button (so: currently dark), "Switch to dark theme" on the sun button (so: currently light).
    const hint = $derived(
        t(themeState.current === "dark" ? "theme.toLight" : "theme.toDark"),
    )
</script>

<button
    class="nd-theme-toggle nd-theme-toggle--icon cursor-pointer transition hover:bg-border/40 rounded-sm"
    onclick={toggleTheme}
    title={t("theme.title")}
    aria-label={hint}
    data-testid="theme-toggle"
    data-theme-state={themeState.current}
>
    {#if themeState.current === "dark"}
        <!-- moon -->
        <svg
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            stroke-width="2"
            aria-hidden="true"
        >
            <path d="M21 12.8A9 9 0 1 1 11.2 3a7 7 0 0 0 9.8 9.8z" />
        </svg>
    {:else}
        <!-- sun -->
        <svg
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            stroke-width="2"
            aria-hidden="true"
        >
            <circle cx="12" cy="12" r="4" />
            <path
                d="M12 2v2M12 20v2M2 12h2M20 12h2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"
            />
        </svg>
    {/if}
</button>

<style>
    /* Without a text label, .nd-theme-toggle's asymmetric padding looks off; this makes it a square
     that lines up with the round ? button and the LEGEND/Layers pills (all 32px). */
    .nd-theme-toggle--icon {
        padding: 0;
        width: 29px;
        height: 29px;
        justify-content: center;
        gap: 0;
    }
</style>
