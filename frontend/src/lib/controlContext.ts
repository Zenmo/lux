// What a control on the input rail needs to draw itself. ControlPanel publishes it once and every control on
// a page reads it, the library's own controls and a project's alike.
//
// It exists so that a control can be a component instead of an id. The catalog definitions, the current
// values and the commit handlers used to live inside ControlPanel, so a page could only name a slider and
// let ControlPanel draw it: a project could choose which built-in sliders a page showed, but could not put
// anything of its own between them. Reading this context, StandardControl is an ordinary component that takes
// a slider id, and a project's control sits in the same list on the same terms (issue #336).

import { getContext, setContext } from "svelte"
import type { CatalogSlider } from "lux-shared"
import type { InfoText } from "./chartInfo"

/**
 * One control as the catalog describes it.
 *
 * `options` is left out because the catalog serves it as a Kotlin list while the widgets take a JavaScript
 * array. The array is on `optionsArray`, which is what every caller reads anyway.
 */
export type ControlDefinition = Omit<CatalogSlider, "options">

/** A control definition with its label in the language on screen, which is the label the widgets print. */
export type LocalizedControl = ControlDefinition & { readonly label: string }

const CONTROL_CONTEXT_KEY = Symbol("lux-controls")

export interface ControlContext {
    /** Every control the open catalog serves, by id. A page names ids; this is where they resolve. */
    readonly definitions: Record<string, CatalogSlider>
    /** The current value of every control, by id. Written through `oninput` and `oncommit`. */
    readonly values: Record<string, number>
    /** The bounds a control offers: the engine's own range when it reported one. */
    readonly boundsFor: (
        control: ControlDefinition,
    ) => readonly [number, number]
    /** The same control with its label in the language on screen. */
    readonly localize: (control: CatalogSlider) => LocalizedControl
    /** The help text behind a control's info button. */
    readonly infoTextFor: (control: ControlDefinition) => InfoText
    /** Fires while a slider moves. */
    readonly oninput: (controlId: string, value: number) => void
    /** Fires once a value is final: a knob released, a box left, a checkbox or dropdown changed. */
    readonly oncommit: (controlId: string, value: number) => void
    /** A year is running, so controls are inert meanwhile. */
    readonly busy: boolean
}

/** [readContext] is called on every read rather than stored, so a control always sees current values. */
export function setControlContext(readContext: () => ControlContext): void {
    setContext(CONTROL_CONTEXT_KEY, readContext)
}

/** Throws instead of returning nothing: a control outside the rail is a wiring mistake, and rendering an
 *  empty control would hide it. */
export function getControlContext(): ControlContext {
    const readContext = getContext<() => ControlContext>(CONTROL_CONTEXT_KEY)
    if (!readContext) {
        throw new Error(
            "No control context. A LUX control has to be rendered inside the input rail.",
        )
    }
    return {
        get definitions() {
            return readContext().definitions
        },
        get values() {
            return readContext().values
        },
        get boundsFor() {
            return readContext().boundsFor
        },
        get localize() {
            return readContext().localize
        },
        get infoTextFor() {
            return readContext().infoTextFor
        },
        get oninput() {
            return readContext().oninput
        },
        get oncommit() {
            return readContext().oncommit
        },
        get busy() {
            return readContext().busy
        },
    }
}
