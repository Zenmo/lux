// ============================================================================================
// The contract between the Calculate-year module and whichever face draws it (issue #160).
//
// This file is the part that survives every choice. `CalculateBar.svelte` resolves the state and
// the words once and hands exactly this to a face; a face turns it into pixels and does nothing
// else. Keeping the contract here rather than in `variants.ts` is what lets the comparison lab be
// deleted whole when a design is picked — see README.md.
// ============================================================================================

/** The four states the module has to be able to say out loud. Same set the results column had. */
export type CalcState = "rest" | "stale" | "busy" | "flash"

/**
 * Everything a face gets. It is deliberately all strings, numbers and one callback: a face decides
 * how to DRAW the state, never what the state means or which words describe it — those come from
 * `rc.calc.*` in the label table, resolved once by CalculateBar so all faces say the same thing.
 */
export interface CalcBarViewProps {
    /** rest | stale | busy | flash — drive the whole look off this, not off `staged`/`busy` alone. */
    state: CalcState
    /** `rc.calc.run` — the action, in the current language. */
    label: string
    /** The honesty line: which of the four states the picture is in. Never omit it silently; a face
     *  that has no room for it must still expose it (an aria-live region), because three of the four
     *  states say the picture is NOT the current inputs. A hover shows only the button's name. */
    note: string
    /** How many edits are staged and unrun. 0 in every state but `stale`. */
    staged: number
    /** The engine is running. The button must be disabled while it is. */
    busy: boolean
    /** How far the run is, 0…1, or null when that is not known. */
    progress: number | null
    blocked: boolean
    /** `rc.calc.aria` — the accessible name of the button. */
    ariaLabel: string
    /** Run the engine. One call, no arguments: the app owns what that means. */
    onrun: () => void
}
