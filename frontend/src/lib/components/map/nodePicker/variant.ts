// WHICH of the three GridNode pop-up designs this page shows (issue #151).
//
// The issue asks for two things that pull in opposite directions: several designs live side by side so they
// can be compared, AND a single design that can be lifted into its own branch and merged. This module is the
// seam between them. Everything variant-aware in the app reads `activeVariant()`; nothing else knows a letter
// exists. `node tools/pick-node-picker-variant.mjs <a|b|c>` deletes the other two components, replaces the
// dispatcher with a direct import and deletes THIS FILE — so the merged branch carries no switch at all.
//
// TWO WAYS TO CHOOSE, in this order:
//   1. `?nodepicker=b` in the URL — per-tab, survives a reload, and lets one dev server show all three.
//   2. `VITE_NODE_PICKER_VARIANT=b` at build/serve time — what `npm run dev:variant-b` sets, so each of the
//      three localhost ports opens on its own design with no query string to remember or to lose.
// Anything unrecognised falls back to A rather than throwing: a mistyped letter should show the app, not a
// white screen, and the badge in the pop-up header says which design is actually on.

export const VARIANTS = ['a', 'b', 'c'] as const
export type Variant = (typeof VARIANTS)[number]

export const DEFAULT_VARIANT: Variant = 'a'

/** The `?nodepicker=` query parameter. Also the name of the env var's suffix, kept in one place. */
export const VARIANT_PARAM = 'nodepicker'

const isVariant = (v: string | null | undefined): v is Variant =>
  !!v && (VARIANTS as readonly string[]).includes(v.toLowerCase())

const normalise = (v: string | null | undefined): Variant | null =>
  isVariant(v) ? (v.toLowerCase() as Variant) : null

/**
 * The design this page must render. Evaluated per call (not cached) so that a variant switched through the
 * pop-up's own badge — which rewrites the query string with `history.replaceState` — takes effect at once.
 */
export function activeVariant(): Variant {
  const fromUrl = typeof location !== 'undefined'
    ? normalise(new URLSearchParams(location.search).get(VARIANT_PARAM))
    : null
  if (fromUrl) return fromUrl
  const fromEnv = normalise(import.meta.env?.VITE_NODE_PICKER_VARIANT as string | undefined)
  return fromEnv ?? DEFAULT_VARIANT
}

/** This page's URL with `?nodepicker=<v>` set — for the badge's own links, so the rest of the query survives. */
export function variantHref(v: Variant): string {
  if (typeof location === 'undefined') return `?${VARIANT_PARAM}=${v}`
  const url = new URL(location.href)
  url.searchParams.set(VARIANT_PARAM, v)
  return url.pathname + url.search + url.hash
}
