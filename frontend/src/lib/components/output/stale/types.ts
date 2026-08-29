// ============================================================================================
// The contract between the outdated-results module and whichever face draws it (issue #140).
//
// Same split, and for the same reason, as `../../calcbar/types.ts`: `StaleChrome.svelte` resolves
// WHETHER the picture is outdated and hands exactly this to a face; a face turns it into pixels and
// does nothing else. Keeping the contract here rather than in `variants.svelte.ts` is what lets the
// comparison lab be deleted whole when a design is picked — see README.md.
//
// The two modules answer different halves of the same question, which is why they are two modules:
// the Calculate bar is about the INPUT ("there is something to simulate", top of the screen), this
// one is about the OUTPUT ("what you are reading is from before that", on the charts themselves).
// ============================================================================================

/**
 * Everything a face gets. Deliberately a number and one optional callback: a face decides how to
 * DRAW the fact that the picture is stale, never how that fact is established — that is
 * `StaleChrome.svelte`'s job, off App's `unrun`.
 */
export interface StaleChromeViewProps {
  /**
   * Edits the picture on screen has not been through a year run with — App's `unrun`, the same
   * number the Calculate bar counts, so the two can never disagree about how many there are.
   * Always ≥ 1 while a face is mounted: at 0 the module draws nothing.
   */
  count?: number
  /**
   * Run the engine — App's `runCalculation`. Optional because only ONE of the five faces offers a
   * button of its own; issue #160 moved that control into its own module and the other four defer
   * to it. A face that takes this on is buying a second way to press the same button, and its own
   * header has to say why that is worth it.
   */
  onrun?: (() => void) | undefined
}
