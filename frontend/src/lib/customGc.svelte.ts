import { setUiMode } from "./uimode.svelte"
import { t, tf } from "./i18n/labels"

// The solar parks, wind parks and batteries a user draws on the map. The server builds, checks and sizes them;
// this store only holds what the user is drawing right now and what the server last answered.

export type CustomGcKind = "SOLARFARM" | "WINDFARM" | "BATTERY"

export type DrawPhase = "polygon" | "transformer"

export interface Vertex {
    readonly lat: number
    readonly lng: number
}

/** How one kind is put on the map, as the server says: drawn corner by corner as an area, or with one click. */
export interface CustomGcKindRule {
    readonly kind: CustomGcKind
    readonly area: boolean
}

export interface CustomGcControl {
    readonly id: string
    readonly label: string
    readonly kind: "SLIDER" | "CHECKBOX" | "ENUM"
    readonly unit: string
    readonly min: number
    readonly max: number
    readonly step: number
    readonly value: number
    readonly options?: readonly string[]
}

/** A number the settings page shows but does not let the user change, like the size of a drawn area. */
export interface CustomGcReadout {
    readonly id: string
    readonly value: number
    readonly unit: string
    readonly decimals: number
}

export interface CustomGcSettings {
    readonly id: string
    readonly kind: CustomGcKind
    readonly name: string
    readonly gridNodeId: string | null
    readonly readouts: readonly CustomGcReadout[]
    /** Only the settings that apply right now; the server leaves out the rest. */
    readonly controls: readonly CustomGcControl[]
    /** Whether the year has been run since the asset was drawn. */
    readonly hasResults: boolean
}

export interface CustomGcState {
    mode: "ADD" | "REMOVE" | null
    kind: CustomGcKind | null
    phase: DrawPhase
    /** The corners the user has clicked so far. */
    vertices: Vertex[]
    /** The drawing rules the server gave for this project. */
    kinds: CustomGcKindRule[]
    minCorners: number
    /** The settings page on screen, as the server last answered it. */
    settings: CustomGcSettings | null
    error: string | null
    busy: boolean
}

export const customGcState = $state<CustomGcState>({
    mode: null,
    kind: null,
    phase: "polygon",
    vertices: [],
    kinds: [],
    minCorners: 0,
    settings: null,
    error: null,
    busy: false,
})

/** Takes over the drawing rules the server sends for the loaded project. */
export function applyRules(
    rules: {
        kinds?: readonly CustomGcKindRule[]
        minCorners?: number
    } | null,
): void {
    customGcState.kinds = [...(rules?.kinds ?? [])]
    customGcState.minCorners = rules?.minCorners ?? 0
}

/** Is this kind drawn corner by corner, rather than placed with one click? */
export function isDrawnAsArea(kind: CustomGcKind | null): boolean {
    return customGcState.kinds.some((rule) => rule.kind === kind && rule.area)
}

export function startAdd(kind: CustomGcKind): void {
    // Without the server's rule for this kind there is no telling how it is drawn.
    if (!customGcState.kinds.some((rule) => rule.kind === kind)) {
        return
    }
    if (!setUiMode("ADD_CUSTOMGC")) {
        return
    }
    customGcState.mode = "ADD"
    customGcState.kind = kind
    customGcState.phase = "polygon"
    customGcState.vertices = []
    customGcState.error = null
}

export function startRemove(): void {
    if (!setUiMode("REMOVE_CUSTOMGC")) {
        return
    }
    customGcState.mode = "REMOVE"
    customGcState.kind = null
    customGcState.phase = "polygon"
    customGcState.vertices = []
    customGcState.error = null
}

export function stopDrawing(): void {
    customGcState.mode = null
    customGcState.kind = null
    customGcState.phase = "polygon"
    customGcState.vertices = []
    customGcState.error = null
    setUiMode("DEFAULT")
}

export function addVertex(lat: number, lng: number): void {
    customGcState.error = null
    customGcState.vertices = [...customGcState.vertices, { lat, lng }]
    if (!isDrawnAsArea(customGcState.kind)) {
        customGcState.phase = "transformer"
    }
}

export function canFinishPolygon(): boolean {
    return (
        customGcState.mode === "ADD"
        && customGcState.phase === "polygon"
        && isDrawnAsArea(customGcState.kind)
        && customGcState.vertices.length >= customGcState.minCorners
    )
}

/** The server accepted the drawn area: next, the user picks the transformer it hangs off. */
export function acceptPolygon(): void {
    customGcState.phase = "transformer"
    customGcState.error = null
}

/** The server refused the drawn area: start the drawing over, and say why. */
export function rejectPolygon(message: string): void {
    customGcState.vertices = []
    customGcState.phase = "polygon"
    customGcState.error = message
}

/** The sentence for a reason the server gives to refuse a drawn area. */
export function areaProblemText(problem: string): string {
    return problem === "LINES_CROSS"
        ? t("customgc.draw.selfIntersecting")
        : tf("customgc.err.failed", { message: problem })
}

export function promptText(): string {
    if (customGcState.mode === "REMOVE") {
        return t("customgc.remove.prompt")
    }
    if (customGcState.phase === "transformer") {
        return t("customgc.pick.transformer")
    }
    if (!isDrawnAsArea(customGcState.kind)) {
        return t("customgc.pick.location")
    }
    const missing = customGcState.minCorners - customGcState.vertices.length
    if (missing > 1) {
        return tf("customgc.draw.needMore", { n: missing })
    }
    if (missing === 1) {
        return t("customgc.draw.needOne")
    }
    return tf("customgc.draw.ready", { n: customGcState.vertices.length })
}

export function bannerTitle(): string {
    return t(
        customGcState.mode === "REMOVE"
            ? "customgc.remove.title"
            : "customgc.add.title",
    )
}

/** Shows the settings page the server answered with, or none. */
export function showSettings(settings: CustomGcSettings | null): void {
    customGcState.settings = settings
}
