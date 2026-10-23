// The row shape of a chart's Kengetallen block — shared by the chart that fills the block and the
// component that draws it.
//
// `featured` is what issue #218 adds: a chart marks the figures that ARE the chart, and those
// get a card each at the top of the view; the rest keep the thin two-column rows, folded away behind
// "Zie meer". The choice sits with the chart because only the branch that builds a chart's rows knows
// which of them is its headline — the component never guesses.

import type { InfoText } from "../../chartInfo.js"

export interface KeyFigureRow {
    label: string
    /** Already formatted (fmtMWh / fmt1 / fmtEur / fmtPct) — nothing downstream of this calculates. */
    value: string
    unit?: string
    /** The same figure of the Huidige situatie, already formatted. Shown on a second line. */
    reference?: string
    /** Difference against the Huidige situatie, sign included. */
    delta?: string
    /** Whether that difference is good or bad for the reader. Without it the difference is shown neutrally. */
    deltaTone?: "good" | "bad"
    /** What the figure is made of, already put into words. Shown behind an info icon. */
    info?: string | InfoText
    /** Drawn as a card above the graph instead of as a row in the folded list. */
    featured?: boolean
    wide?: boolean
    compact?: boolean
    centred?: boolean
}
