<script lang="ts">
    // The NL/EN language switch, in the header so it's reachable from every screen — and in the
    // Bedrijfsportaal's own top bar, which is a screen that covers the header.
    import { langState, setLanguage, type Lang } from "../../i18n/lang.svelte"
    import { t } from "../../i18n/labels"

    const other = $derived<Lang>(langState.current === "nl" ? "en" : "nl")

    const ENDONYM: Record<Lang, string> = { nl: "Nederlands", en: "English" }

    /** One click = the other language. */
    function switchLanguage() {
        setLanguage(other)
    }
</script>

<div
    class="flex items-center gap-2"
    role="group"
    aria-label={t("lang.switch")}
    data-testid="lang-switch"
>
    <!-- Shares the theme toggle's class, so the two can't drift apart visually. The label IS the state,
       so aria-label spells out both halves: where you are, and where the click goes. The hover shows only
       the button's name. -->
    <button
        type="button"
        class="nd-theme-toggle lang-toggle cursor-pointer transition hover:bg-border/40 rounded-sm border"
        onclick={switchLanguage}
        data-testid="lang-toggle"
        data-lang={langState.current}
        title={t("lang.switch")}
        aria-label={`Taal / Language: ${ENDONYM[langState.current]}. ${other.toUpperCase()} — ${ENDONYM[other]}`}
    >
        {langState.current.toUpperCase()}
    </button>
</div>

<style>
    /* ONE SQUARE, TWICE: the language toggle and the theme toggle share one 29x29 box. NL and EN are both
     two capitals; tabular-nums plus the fixed width keep the header from shifting when the language
     switches. */
    .lang-toggle {
        width: 29px;
        height: 29px;
        padding: 0;
        justify-content: center;
        gap: 0;
        font-weight: 700;
        font-variant-numeric: tabular-nums;
        letter-spacing: 0.04em;
    }
</style>
