// ============================================================================================
// The comparison lab's registry (issue #160).
//
// THIS FILE IS PART OF THE LAB, NOT OF THE MODULE. `tools/calcbar-pick.mjs` deletes it along with
// CalcBarLab and the picker when a design is chosen, so nothing here may be imported by
// CalculateBar or by a face except behind a `calcbar:lab` tag. The contract every face implements
// lives in `types.ts` next door, which is the part that ships.
//
// WHY A LAB AT ALL. The move asked for by #160 came with a request for SEVERAL designs to choose
// between, so the module ships as one shared brain (CalculateBar.svelte) and N interchangeable
// faces. Each face is a self-contained .svelte file that renders the same props and nothing else,
// so a face can be judged, replaced or thrown away without touching the logic that runs the engine.
//
// HOW TO LOOK AT THEM
//   http://localhost:5175/?calcbar=v1   … and v2, v3, v4 — one URL per design.
// The parameter also switches on a picker next to the module, so a reviewer can flip between the
// four without editing the address bar. Without the parameter the app draws the default face and
// never mounts any of this: the lab is opt-in and invisible to anyone who did not ask for it.
// ============================================================================================

/** One face, as the picker and the extraction script see it. */
export interface CalcBarVariant {
  /** URL value: `?calcbar=<id>`. */
  id: string
  /** Short name, shown in the picker. Not translated: these are lab identifiers, like the `?v=v22`
   *  of new_ui_design — they never reach a user who did not type the parameter. */
  name: string
  /** One line on what this design argues for, so the picker is a comparison and not four buttons. */
  gist: string
}

/* --------------------------------------------------------------------------------------------
   THE REGISTRY. One line per face, each tagged `calcbar:<id>` — tools/calcbar-pick.mjs reads the
   ids out of here, so keep it one variant per line.
   -------------------------------------------------------------------------------------------- */
export const VARIANTS: readonly CalcBarVariant[] = [
  { id: 'v1', name: 'Bar', gist: 'The shipped slab, lifted out of the column: label left, state right.' }, /* calcbar:v1 */
  { id: 'v2', name: 'Pill', gist: 'Smallest footprint over the map; the state becomes a count, not a sentence.' }, /* calcbar:v2 */
  { id: 'v3', name: 'Split', gist: 'Action and state as two welded cells — the state is a peer, not a caption.' }, /* calcbar:v3 */
  { id: 'v4', name: 'Quiet', gist: 'Silent until it matters: plain at rest, loud only when edits are unrun.' }, /* calcbar:v4 */
]

/** Which face the lab opens on when the parameter names none. It mirrors the `calcbar:default`
 *  import in CalculateBar.svelte, which is the line that decides what the app actually ships. */
export const DEFAULT_VARIANT = 'v1'

/** The query parameter. A query parameter, not the hash: the hash already carries the app's own
 *  shareable state (#ds/#sc/#s), and a design choice has no business inside it. */
export const CALCBAR_PARAM = 'calcbar'

/**
 * Which face to draw, and whether the caller asked for one by name.
 *
 * `explicit` is what mounts the lab at all: it exists only for someone who typed the parameter. An
 * unknown value (`?calcbar=nope`) still counts as asking — it opens the lab on the default face
 * rather than silently ignoring the request.
 */
export function readVariant(search?: string): { id: string; explicit: boolean } {
  const q = search ?? (typeof location === 'undefined' ? '' : location.search)
  let raw: string | null = null
  try { raw = new URLSearchParams(q).get(CALCBAR_PARAM) } catch { raw = null }
  if (raw === null) return { id: DEFAULT_VARIANT, explicit: false }
  const want = raw.trim().toLowerCase()
  const hit = VARIANTS.find((v) => v.id === want || v.name.toLowerCase() === want)
  return { id: hit ? hit.id : DEFAULT_VARIANT, explicit: true }
}

/**
 * Put the chosen face in the address bar without reloading, so the URL stays the thing you send to
 * someone else. `replaceState`, not `pushState`: flipping through four designs should not bury the
 * page you came from under four history entries.
 */
export function writeVariantToUrl(id: string): void {
  if (typeof location === 'undefined' || typeof history === 'undefined') return
  try {
    const url = new URL(location.href)
    url.searchParams.set(CALCBAR_PARAM, id)
    history.replaceState(history.state, '', url)
  } catch { /* a browser that refuses the rewrite still gets the right module drawn */ }
}
