// The row shape of a chart's Kengetallen block — shared by the chart that fills the block and the
// component that draws it.
//
// `featured` is what issue #218 adds: a chart marks the two to four figures that ARE the chart, and those
// get a card each at the top of the view; the rest keep the thin two-column rows, folded away behind
// "Zie meer". The choice sits with the chart because only the branch that builds a chart's rows knows
// which of them is its headline — the component never guesses.

export interface KeyFigureRow {
    label: string
    /** Already formatted (fmtMWh / fmt1 / fmtEur / fmtPct) — nothing downstream of this calculates. */
    value: string
    unit?: string
    /** Difference against the Huidige situatie, sign included. Shown neutrally: the sign carries direction. */
    delta?: string
    /** Drawn as a card above the graph instead of as a row in the folded list. */
    featured?: boolean
}
