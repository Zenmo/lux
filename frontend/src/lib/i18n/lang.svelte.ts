// THE UI LANGUAGE (A-16 "make the interface bilingual"). One exported `$state` object, exactly the shape the
// theme store already uses (`lib/theme.svelte.js` → `themeState`): default `nl`, persisted to localStorage,
// and mirrored onto `document.documentElement.lang` so the browser, screen readers and the CSS `:lang()`
// selector all agree with what is on screen.
//
// Why the state lives HERE and not in `labels.ts`: runes only compile in `.svelte.ts` / `.svelte.js` modules,
// and `labels.ts` is a plain `.ts` module imported by the app. A `$state` proxy carries its own signals, so a
// plain module that READS `langState.current` — which is what `t()` in labels.ts does — is still reactive
// inside a component. That is what makes the switch re-render every visible label without a page reload.

export type Lang = "nl" | "en"

/** The offered languages, in the order the switch cycles through them. */
export const LANGS: readonly Lang[] = ["nl", "en"]

export function isLang(v: unknown): v is Lang {
    return v === "nl" || v === "en"
}

const KEY = "lux-lang"

/** `nl` ships as the default — this is a Dutch grid/energy-transition tool; English is the second reading. */
export const langState = $state<{ current: Lang }>({ current: "nl" })

/**
 * The project's own words for texts of the library, by the key of the text. A plain `$state` object like the
 * language itself, so that `t()` in labels.ts is still reactive when it reads it.
 */
export const labelOverrides = $state<{ current: Record<string, unknown> }>({
    current: {},
})

/**
 * Called once at start-up (main.js), next to initTheme(): restore the saved choice, else stay Dutch. A
 * project that is in one language gives it as [fixed]: the app starts in it whatever was saved.
 */
export function initLang(fixed?: Lang): void {
    if (fixed) {
        apply(fixed)
        return
    }
    let initial: Lang = "nl"
    try {
        const saved = localStorage.getItem(KEY)
        if (isLang(saved)) {
            initial = saved
        }
    } catch {
        /* ignore */
    }
    apply(initial)
}

/** Switch the UI language. A no-op when it is already the active one. */
export function setLanguage(lang: Lang): void {
    if (lang !== langState.current) {
        apply(lang)
    }
}

function apply(lang: Lang): void {
    langState.current = lang
    try {
        document.documentElement.lang = lang
    } catch {
        /* ignore */
    }
    try {
        localStorage.setItem(KEY, lang)
    } catch {
        /* ignore */
    }
}
