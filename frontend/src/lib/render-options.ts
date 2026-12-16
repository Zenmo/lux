import type { Component, ComponentProps } from "svelte"
import StandardControl from "./components/input/StandardControl.svelte"
import type { TypeIconId } from "./components/common/TypeIcon.svelte"
import type { LabelKey, Lang, ProjectLabel } from "./i18n/labels"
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
     * Which glyph the dataset picker draws for a dataset, keyed by dataset id. The glyph replaces the
     * dataset's name in the strip — the name stays for screen readers and in the tooltip. A dataset left
     * out keeps its name.
     */
    datasetIcons?: Record<string, DatasetIcon>
    /**
     * The slider tabs to show, in this order. Left out, the app shows its usual Electricity, Heat and
     * Transport tabs.
     *
     * Each tab in the list is one of:
     * - a preset tab with your own pages: `{ id: "electricity", pages: [...] }`
     * - a preset tab as it is: `presetTab("mobility")`
     * - a new tab of your own: `{ id: "warmtenet", label: {...}, pages: [...] }`
     *
     * A preset tab you don't list is hidden. The E-hub button is always shown last.
     *
     * Hiding `electricity` also hides the buttons to add a solar park, wind farm or battery.
     */
    inputTabs?: Provider<readonly InputTab[]>
    /**
     * A results column of the project's own: the tabs to show in place of the usual results menu and its
     * charts. Left out or empty, the app shows its usual results.
     *
     * The usual charts are a fixed set, made for a model of a year of quarter-hours. A project whose model
     * shows something else, a single day at one minute for example, lists its own tabs here. Each tab is a
     * component of the project's own, which reads what it draws from the app's context
     * (`getLuxContextReader`) and can be built from the parts the library's own charts are made of, such as
     * `ChartPanel` and `LiveStream`.
     */
    resultTabs?: Provider<readonly ResultTab[]>
    /**
     * Whether the E-hub is offered among the types on the left. Left out, it is. A project whose model has
     * no group of companies to share a connection, a single station for example, sets it to false.
     */
    energyHub?: boolean
    /**
     * The one language the app is in. Given, the app starts in it and the header has no language switch.
     * Left out, the reader chooses, and the app starts in Dutch.
     */
    language?: Lang
    /**
     * The project's own words for texts of the library, by the key of the text in i18n/labels-data.mjs.
     *
     * For a text that does not fit what the project models: the button that calculates "the year" in a
     * model of one day, or a list of "scenarios" that holds something else. For example:
     *
     *     { "rc.calc.run": { nl: "Dag simuleren", en: "Calculate day" } }
     */
    labels?: Partial<Record<LabelKey, ProjectLabel>>
    /**
     * Whether the scenario list ends with Custom, the row that is chosen once a value is changed by hand.
     * Left out, it does. A project whose scenarios stay chosen when values change (see
     * `InputCatalog.valuesLeaveScenario` in the backend) sets it to false, because the row would never be on.
     * Picking a scenario then also keeps the edits that were not calculated yet, where it otherwise drops them.
     */
    customScenario?: boolean
    /**
     * Whether the model is played live: the clock in the header with its play button and speeds, and the
     * simulation that starts playing when the app opens. Left out, it is. A project that only shows runs
     * that are calculated as a whole, a single day for example, sets it to false: the header then has no
     * clock, and the simulation is never started.
     */
    liveSimulation?: boolean
    /**
     * Whether the map has its drawer at the bottom, with the map layers and the legend. Left out, it does.
     */
    mapDrawer?: boolean
    /**
     * Whether the header offers the map in 3D beside the flat one. Left out, it does. A project whose map
     * gains nothing from buildings that stand up, a single station for example, sets it to false: the map is
     * then always flat and the header has no 2D and 3D to choose from.
     */
    map3D?: boolean
    /**
     * A view of the project's own for the middle of the screen, where the map is: a schematic of what the
     * model holds, for example. Given, the header's choice between the map and the aerial photo offers it
     * first, and the app starts with it. The map stays one click away.
     *
     * The component is drawn in the space between the two rails, under the header. It reads what it shows
     * from the app's context (`getLuxContextReader`).
     *
     * A project with more views of its own gives a list. The app starts with the first.
     */
    centerView?: CenterView | readonly CenterView[]
}

/** A view of the project's own in the middle of the screen, in place of the map. */
export interface CenterView {
    /** The name on its button in the header, beside those of the map and the aerial photo. */
    readonly label: ProjectLabel
    readonly component: Component<any>
    readonly props?: Record<string, unknown>
    /**
     * A view that is a screen of its own: it takes everything under the header, and the two rails are out
     * of sight while it is shown. Its button stands after those of the map and the aerial photo. Left out,
     * the view stands between the rails.
     */
    readonly wholeScreen?: boolean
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
 * A colour for the light theme and its counterpart for the dark one.
 *
 * Value is any CSS colour: `#c3b0ff`, or `var(--my-token)` if the project keeps its colours in a
 * stylesheet of its own. The project gives the dark value itself, because the library cannot tell how
 * bright a colour it did not define should be on a dark background.
 */
export interface ThemedColor {
    readonly light: string
    readonly dark: string
}

/** The glyphs the dataset picker can draw — SegmentedControl's own small set. */
export type DatasetIcon = "factory" | "home" | "region"

/** One project mark in the header. `href`, when given, makes the logo a link */
export interface ProjectLogo {
    readonly component: Component<{ height: number }>
    readonly href?: string
}

/**
 * One slider tab.
 *
 * Use the id of a preset tab (`electricity`, `warmte`, `mobility`) to change that tab, or a new id to add
 * one. Without [icon] and [accentColor], a preset tab keeps its look and a new tab gets a neutral one.
 */
export interface InputTab {
    readonly id: string
    /** The name on the tab's button, and the title of a page without its own. Left out, a preset tab keeps
     *  its normal name and a new tab shows its id. */
    readonly label?: ProjectLabel
    /** Glyph on the tab's button: one of the library's looks, or a component of the project's own. */
    readonly icon?: TypeIconId | Component<{ size: number }>
    /** Colour of the tab's button and its card. */
    readonly accentColor?: ThemedColor
    /** The pages the pager steps through, in order. Left out, a preset tab keeps its normal pages. */
    readonly pages?: readonly InputPage[]
}

/** One tab of a project's own results column: a button in the tab row and the card it opens. */
export interface ResultTab {
    readonly id: string
    /** The name on the tab's button, and the title of the card. */
    readonly label: ProjectLabel
    /** One line under the title that says what the card shows. */
    readonly note?: ProjectLabel
    /** Glyph on the tab's button and the card: the name of one of the library's result icons. */
    readonly icon?: string
    /** What the card holds. */
    readonly component: Component<any>
    readonly props?: Record<string, unknown>
}

/** Keep a preset tab with its own pages, name and look. A preset tab missing from `inputTabs` is hidden. */
export function presetTab(id: string): InputTab {
    return { id }
}

/** One step of a tab's pager: a card of controls with a title. */
export interface InputPage {
    /** Left out, the page carries the tab's label. */
    readonly label?: ProjectLabel
    /** Built-in and project-own controls alike, in the order they are drawn. See [ControlEntry]. */
    readonly controls: readonly ControlEntry[]
    /**
     * A control of the project's own at the right of the page's title, such as an info button that says
     * what the whole page is for. It reads the same context as the controls on the page.
     */
    readonly besideTitle?: ControlEntry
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
