import { setUiMode } from "./uimode.svelte"
import { t, tf, type LabelKey } from "./i18n/labels"
import type { CustomGcResponse, CustomGcSettings } from "lux-shared"

export type CustomGcKind = "SOLARFARM" | "WINDFARM" | "BATTERY"

export type DrawPhase = "polygon" | "transformer"

export interface Vertex {
    readonly lat: number
    readonly lng: number
}

export interface CustomGcState {
    mode: "ADD" | "REMOVE" | null
    kind: CustomGcKind | null
    phase: DrawPhase
    vertices: Vertex[]
    minCorners: number
    settings: CustomGcSettings | null
    error: string | null
    busy: boolean
}

export const customGcState = $state<CustomGcState>({
    mode: null,
    kind: null,
    phase: "polygon",
    vertices: [],
    minCorners: 0,
    settings: null,
    error: null,
    busy: false,
})

export function isSingleClick(kind: CustomGcKind | null): boolean {
    return kind === "WINDFARM" || kind === "BATTERY"
}

export function startAdd(kind: CustomGcKind): void {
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

export function resetDrawing(): void {
    customGcState.vertices = []
    customGcState.phase = "polygon"
}

export function addVertex(lat: number, lng: number): void {
    customGcState.error = null
    customGcState.vertices = [...customGcState.vertices, { lat, lng }]
    if (isSingleClick(customGcState.kind)) {
        customGcState.phase = "transformer"
    }
}

export function canFinishPolygon(): boolean {
    return (
        customGcState.mode === "ADD"
        && customGcState.phase === "polygon"
        && !isSingleClick(customGcState.kind)
        && customGcState.vertices.length >= customGcState.minCorners
    )
}

/** Takes the server's answer on the drawn shape: on to picking a transformer, or start drawing again. */
export function finishPolygon(shapeProblem: string | null): void {
    if (shapeProblem === "LINES_CROSS") {
        resetDrawing()
        customGcState.error = t("customgc.draw.selfIntersecting")
        return
    }
    if (shapeProblem) {
        return
    }
    customGcState.phase = "transformer"
    customGcState.error = null
}

const PICK_TRANSFORMER_PROMPT_BY_KIND: Record<CustomGcKind, LabelKey> = {
    SOLARFARM: "customgc.pick.transformer.SOLARFARM",
    WINDFARM: "customgc.pick.transformer.WINDFARM",
    BATTERY: "customgc.pick.transformer.BATTERY",
}

export function promptText(): string {
    if (customGcState.mode === "REMOVE") {
        return t("customgc.remove.prompt")
    }
    if (customGcState.phase === "transformer") {
        if (!customGcState.kind) {
            throw new Error(
                "a substation is being picked, but no asset kind is set",
            )
        }
        return t(PICK_TRANSFORMER_PROMPT_BY_KIND[customGcState.kind])
    }
    if (isSingleClick(customGcState.kind)) {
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

export function previewRing(): Vertex[] {
    return customGcState.minCorners > 0
        && customGcState.vertices.length >= customGcState.minCorners
        ? customGcState.vertices
        : []
}

export function applyServerState(payload: CustomGcResponse | null): void {
    if (!payload) {
        return
    }
    customGcState.minCorners = payload.minCorners
    customGcState.settings = payload.settings ?? null
}
