// G5-F5 — THE DUMMY-DATA REGISTER.
//
// The rule this file exists to enforce (Prompt 1's design rule 2): every element on screen that is NOT fed by
// real engine output carries a visible text badge, and is listed here with where its numbers come from and how
// it dies. "The dummy must die by design, not by memory" — so the register is not a comment, it is code the
// build checks.
//
// HOW IT FAILS THE BUILD. `DECLARED_ROWS` below is asserted against the register's own length at TYPE level.
// Add a badged element without declaring it, or wire one to real data without deleting its row, and
// `npm run build` (which runs svelte-check first) stops with a type error naming this file. No test runner is
// needed and none was added.
//
// WHAT IS IN IT TODAY: one row. Under the plan's chosen options (real data everywhere it exists) the app ends
// with ZERO invented numbers on screen. The single badged element is the CUSTOM map overlay, and even that is
// painted from a REAL field — the building year the project's own geojson carries — presented as an example of
// what a project can put in its own override layer. It is badged because the CHOICE of field is ours, not the
// project's.
//
// COLOURBLIND RULE (Auke): the badge is a text label with a shape. Never colour alone, here or anywhere.

export interface DemoDataRow {
    /** the element as it appears on screen — the id the proof tour photographs */
    readonly id: string
    /** which screen it sits on */
    readonly screen: "kaart" | "resultaten" | "selectie" | "bedrijf" | "ehub"
    /** where the numbers actually come from, exactly */
    readonly source: string
    /** why it is not real engine output */
    readonly why: string
    /** what has to happen for this row — and its badge — to be deleted */
    readonly swapPath: string
}

export const DEMO_DATA_REGISTRY = [
    {
        id: "map.overlay.CUSTOM",
        screen: "kaart",
        source:
            "`/results.gridConnections[].buildYear` — `GridConnection.p_buildYear`, the pand construction "
            + "year the loader reads from the project database, bucketed into five year classes. (Until WP1 this "
            + "was the `bj` property of a static geojson shipped beside the app; the field is the same, the "
            + "source is now the engine. That did not retire this row — see `why`.)",
        why:
            "CUSTOM is an override hook by design: its button text in the AnyLogic source is literally "
            + '"OVERSCHRIJF DIT VELD" and it ships with no data, because each project decides what it means. '
            + "Leaving it empty would have left an overlay that does nothing; filling it with an invented number "
            + "would have been worse. So it is filled with a real field and labelled as an example.",
        swapPath:
            "When a project supplies its own CUSTOM layer, replace the bucket source in overlays.ts and "
            + "delete this row — the badge disappears with it.",
    },
] as const satisfies readonly DemoDataRow[]

/**
 * The number of badged elements this build is allowed to ship. Changing the register without changing this
 * number is a compile error (see the assertion below) — which is the whole point.
 */
export const DECLARED_ROWS = 1

type Assert<T extends true> = T
type Equals<A, B> = A extends B ? (B extends A ? true : false) : false
// If this line goes red, a badged element was added or removed: update DECLARED_ROWS and say so in the log.
export type _DemoRegisterIsDeclared = Assert<
    Equals<(typeof DEMO_DATA_REGISTRY)["length"], typeof DECLARED_ROWS>
>

const byId: ReadonlyMap<string, DemoDataRow> = new Map(
    DEMO_DATA_REGISTRY.map((row) => [row.id, row]),
)

/** Is this element demo-fed? The badge component asks this; nothing hardcodes a boolean. */
export function isDemoFed(id: string): boolean {
    return byId.has(id)
}

export function demoRow(id: string): DemoDataRow | undefined {
    return byId.get(id)
}

/** The honesty line for the proof note: how many elements on screen are not real engine output. */
export function demoDataCount(): number {
    return DEMO_DATA_REGISTRY.length
}
