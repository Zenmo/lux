// The UI-string API: `t()`/`tf()` and the derived `LabelKey`. The table itself — one row per
// user-visible label, with the frozen Dutch — lives in `labels-data.mjs`: plain ESM with JSDoc
// types, so the `tools/i18n` scripts can read it by importing it. Edit rows there, not here.
//
// Adding a label: add a row to `labels-data.mjs`, then read it through `t()` with that key. Never
// inline a user-visible string in a component — an empty `en` is fine (it falls back to Dutch), a
// missing row is not.
//
// THE DUTCH COLUMN IS FROZEN for every row marked "remake": it is verbatim source text, and changing
// it would silently break the parity claim. Translations go in the `en` column only.

import {
    langState,
    projectLabelState,
    setLanguage,
    setProjectLabelTable,
} from "./lang.svelte"
import type { Lang, ProjectLabels } from "./lang.svelte"
import { LABELS } from "./labels-data.mjs"

export { LABELS, setProjectLabelTable }

export type { Lang, ProjectLabels }

/** One row of the UI-string table. Mirrors the JSDoc `LabelRow` typedef in `labels-data.mjs`. */
export interface LabelRow {
    /** Dutch — the shipping language, and for "remake" rows verbatim from the AnyLogic source. */
    readonly nl: string
    /** English — `t()` falls back to `nl` while a row is still empty. */
    readonly en: string
}

export type LabelKey = keyof typeof LABELS

/**
 * A label a project supplies: one of the library's own keys, a key from its own `labels` table, or the
 * text itself. `(string & {})` rather than plain `string`, which would collapse the union and lose
 * autocomplete on the library's keys.
 */
export type ProjectLabel = LabelKey | (string & {})

/** Switch the UI language. The state itself lives in `lang.svelte.ts` (runes need a `.svelte.ts` module). */
export function setLang(lang: Lang): void {
    setLanguage(lang)
}

/**
 * A raw state id ('jaar', 'zomer', 'hoogste', …) as a word in the active language. Used where a mode id would
 * otherwise leak into user-visible text — the chart download name and its aria-label.
 * An id without a row comes back unchanged, so a new mode never renders as `undefined`.
 */
export function modeName(id: string): string {
    const key = `mode.${id}` as LabelKey
    return Object.prototype.hasOwnProperty.call(LABELS, key) ? t(key) : id
}

export function getLang(): Lang {
    return langState.current
}

/**
 * Read a label. Falls back to Dutch whenever the English column is still empty.
 *
 * The default `lang` is read from the reactive `langState` on EVERY call, so a component that renders
 * a `t()` call re-renders itself when the header switch flips — no page reload, no per-component wiring.
 */
export function t(key: LabelKey, lang: Lang = langState.current): string {
    const row = LABELS[key]
    return (lang === "en" && row.en) || row.nl
}

/**
 * Read a label and fill its `{placeholders}` — the table stays readable ("Pand met {n} adressen: {id}")
 * instead of being split into prefix/infix rows. An unknown placeholder is left untouched, so a typo shows up
 * on screen rather than silently disappearing.
 */
export function tf(
    key: LabelKey,
    vars: Readonly<Record<string, string | number>>,
    lang: Lang = langState.current,
): string {
    return t(key, lang).replace(/\{(\w+)\}/g, (whole, name: string) =>
        Object.prototype.hasOwnProperty.call(vars, name)
            ? String(vars[name])
            : whole,
    )
}

/**
 * Read a project-supplied label: its own table wins, then the library's, else the text is its own label —
 * so a project can name a tab in both languages, reuse a library string, or just write the words.
 *
 * Deliberately not `t()`, which stays closed over `LabelKey` so every library string is still
 * type-checked and the key-parity check can read the calls (tools/i18n).
 */
export function labelText(
    label: ProjectLabel,
    lang: Lang = langState.current,
): string {
    const own = projectLabelState.table
    // Dutch covers a key the English column misses, as it does for the library's own rows.
    const text = own[lang]?.[label] ?? own.nl?.[label]
    if (text) {
        return text
    }
    return Object.prototype.hasOwnProperty.call(LABELS, label)
        ? t(label as LabelKey, lang)
        : label
}

/**
 * Coverage of the English column. Reads the table through a widened view: with every row filled,
 * `LABELS[k].en` narrows to a union of string LITERALS, and TS rejects `!== ''` as a comparison that
 * can never be true. The widened alias keeps the counter honest for the next row someone adds with an
 * empty `en`.
 */
export function translationCoverage(): { total: number; translated: number } {
    const rows: Record<LabelKey, LabelRow> = LABELS
    const keys = Object.keys(rows) as LabelKey[]
    return {
        total: keys.length,
        translated: keys.filter((key) => rows[key].en.length > 0).length,
    }
}
