// THE UI LANGUAGE (A-16 "make the interface bilingual"). One exported `$state` object, exactly the shape the
// theme store already uses (`lib/theme.svelte.js` → `themeState`): default `nl`, persisted to localStorage,
// and mirrored onto `document.documentElement.lang` so the browser, screen readers and the CSS `:lang()`
// selector all agree with what is on screen.
//
// Why the state lives HERE and not in `labels.ts`: runes only compile in `.svelte.ts` / `.svelte.js` modules,
// and `labels.ts` is a plain `.ts` table imported by 15 files. A `$state` proxy carries its own signals, so a
// plain module that READS `langState.current` — which is what `t()` in labels.ts does — is still reactive
// inside a component. That is what makes the switch re-render every visible label without a page reload.

// A-19-C adds a THIRD switch position, `key` — a display mode, not a language. In it `t()`/`tf()` return the
// table key itself, so every text on the running app announces the row it comes from (`results.chart.balans`
// sits on the Balans button). Same idea as i18next's `cimode`. It exists so ONE screenshot per screen is
// self-annotating: the visible text IS the row in the word list, which answers "which row is this button?"
// with no OCR and no tagging. See lux2-vault\Plans\Research - UI text management (NL-EN).md §4, option C.

export type Lang = 'nl' | 'en' | 'key'

/** The offered switch positions, in the order the switch shows them. `key` is a display mode, not a language. */
export const LANGS: readonly Lang[] = ['nl', 'en', 'key']

export function isLang(v: unknown): v is Lang {
  return v === 'nl' || v === 'en' || v === 'key'
}

const KEY = 'lux-lang'

/** `nl` ships as the default — this is a Dutch grid/energy-transition tool; English is the second reading. */
export const langState = $state<{ current: Lang }>({ current: 'nl' })

/** Called once at start-up (main.js), next to initTheme(): restore the saved choice, else stay Dutch. */
export function initLang(): void {
  let initial: Lang = 'nl'
  try {
    const saved = localStorage.getItem(KEY)
    if (isLang(saved)) initial = saved
  } catch { /* ignore */ }
  apply(initial)
}

/** Switch the UI language. A no-op when it is already the active one. */
export function setLanguage(lang: Lang): void {
  if (lang !== langState.current) apply(lang)
}

function apply(lang: Lang): void {
  langState.current = lang
  // `key` is not a BCP-47 language tag, so the html lang attribute keeps the Dutch reading: the document is
  // still a Dutch page, only its labels are replaced by their row names. Writing `lang="key"` would lie to
  // the browser, screen readers and the CSS `:lang()` selector.
  try { document.documentElement.lang = lang === 'key' ? 'nl' : lang } catch { /* ignore */ }
  try { localStorage.setItem(KEY, lang) } catch { /* ignore */ }
}
