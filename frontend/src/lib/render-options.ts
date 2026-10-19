import type { Component, ComponentProps } from "svelte"
import StandardControl from "./components/input/StandardControl.svelte"
import type { TypeIconId } from "./components/common/TypeIcon.svelte"
import type { ProjectLabel } from "./i18n/labels"
import type { LuxScope } from "./luxContext"
import type { MapLayerId } from "./mapLayers"
import type { MapOverlay } from "./overlays"
import type { ChartSelection } from "./results"

/** Content a project can override on top of the shared LUX layout. */
export interface LuxRenderOptions {
    logos?: ProjectLogo[]
    /**
     * Which charts each results category offers, listed in the order the menu shows them. The categories
     * themselves are always in the same order, so which key comes first here makes no difference. An empty
     * list hides a category.
     */
    chartSelection?: Provider<ChartSelection>
    /**
     * Which building colourings the Gebouwlagen strip offers, in the order it shows them. DEFAULT is always
     * offered, so a list that leaves it out still gets it first. Start from `defaultBuildingOverlays`;
     * left out, the strip holds DEFAULT alone.
     */
    buildingOverlays?: Provider<readonly MapOverlay[]>
    /**
     * Which layers the Kaartlagen strip offers, in the order it shows them. Start from `defaultMapLayers`.
     * A layer the strip has no tile for is skipped with a console warning.
     */
    mapLayers?: Provider<readonly MapLayerId[]>
    /**
     * The tabs of controls this project shows in place of the catalog's own. A tab's `id` is the id of
     * the catalog tab it replaces: `electricity`, `warmte` or `mobility`. If the catalog has no tab with
     * that id, that tab is skipped.
     */
    inputTabs?: Provider<readonly InputTab[]>
}

/**
 * An option the project gives outright, or as a function of what is on screen.
 *
 * A project that wants the same setting everywhere gives the value. One that wants it to differ per
 * dataset gives a function and reads `context.dataset` to decide.
 */
export type Provider<T> = T | ((context: OptionContext) => T)

/**
 * What an option is resolved against.
 *
 * Deliberately less than the whole context in luxContext.ts. Slider values and results change on every run,
 * so an option that could read them would rebuild the menus while a slider is still being dragged.
 */
export interface OptionContext {
    readonly dataset: string
    readonly scope: LuxScope
}

export function resolveOption<T>(
    option: Provider<T> | undefined,
    context: OptionContext,
): T | undefined {
    return typeof option === "function"
        ? (option as (context: OptionContext) => T)(context)
        : option
}

/**
 * One colour of the project's, in both themes — the counterpart of `ProjectLabel`'s two languages.
 *
 * Each value is any CSS colour: a hex, or `var(--your-token)` for a project that keeps its colours in a
 * stylesheet of its own. Both themes, because a colour handed to the library is one it cannot darken and
 * still be right about.
 */
export interface ProjectColor {
    readonly light: string
    /** Left out, the light colour is used in the dark theme too. */
    readonly dark?: string
}

/** One project mark in the header. `href`, when given, makes the logo a link */
export interface ProjectLogo {
    readonly component: Component<{ height: number }>
    readonly href?: string
}

/**
 * One tab of controls a project shows in place of the catalog's own.
 *
 * [id] names the catalog tab this stands in for. [icon] and [accentColor] are what its button and card
 * look like; left out, both keep what the catalog tab already wears.
 */
export interface InputTab {
    readonly id: string
    readonly label: ProjectLabel
    /** The glyph on the button: one of the library's own looks, or the project's own component. */
    readonly icon?: TypeIconId | Component<{ size: number }>
    /**
     * The tab's own colour, in both themes. The button's fill, its card's title and the pale tint behind
     * its icon are all mixed from this one colour, so keep it PALE: the picked button writes near-black
     * on it, which is also why the library's own four are pale.
     */
    readonly accentColor?: ProjectColor
    /** The controls the tab offers, in order, built-in and project-own alike. See [ControlEntry]. */
    readonly content: readonly ControlEntry[]
}

/**
 * One control on a page: a component and the props it gets.
 *
 * A built-in control is a component like any other — `standardControl(id)` below builds the entry for one —
 * so a project's own control sits in the same list on the same terms, in whatever order it likes. A custom
 * component reads what it needs from the rail's context (`getControlContext`).
 */
export interface ControlEntry {
    readonly component: Component<any>
    readonly props?: Record<string, unknown>
    /** A sub-heading printed above this control. */
    readonly sectionLabel?: ProjectLabel
}

/** What an entry can carry besides the component and its props. */
export interface ControlEntryExtras {
    readonly sectionLabel?: ProjectLabel
}

/**
 * One entry for a page, with [props] checked against what [component] actually takes.
 *
 * The page holds entries for different components, so the list itself cannot say which props belong to
 * which — the pairing is checked here, where both are still in hand. A component with required props asks
 * for them, one with none takes no second argument, and a prop it does not have is an error.
 */
export function control<T extends Component<any>>(
    component: T,
    ...rest: {} extends ComponentProps<T>
        ? [props?: ComponentProps<T>, extras?: ControlEntryExtras]
        : [props: ComponentProps<T>, extras?: ControlEntryExtras]
): ControlEntry {
    const [props, extras] = rest
    return {
        component,
        props: props as Record<string, unknown> | undefined,
        sectionLabel: extras?.sectionLabel,
    }
}

/** The entry for one of the catalog's own controls. An id the open catalog doesn't serve is dropped with a
 *  console error rather than blanking the tab. */
export function standardControl(
    sliderId: string,
    settings: { layout?: "auto" | "radio"; sectionLabel?: ProjectLabel } = {},
): ControlEntry {
    return control(
        StandardControl,
        { sliderId, layout: settings.layout ?? "auto" },
        { sectionLabel: settings.sectionLabel },
    )
}
