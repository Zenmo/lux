import { setUiMode } from "./uimode.svelte"
import { t, tf, type LabelKey } from "./i18n/labels"

export type CustomGcKind = "SOLARFARM" | "WINDFARM" | "BATTERY"

export type DrawPhase = "polygon" | "transformer"

export interface Vertex {
    readonly lat: number
    readonly lng: number
}

export interface CustomGcEntry {
    readonly id: string
    readonly kind: CustomGcKind
    readonly name: string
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

export interface CustomGcSettings {
    readonly id: string
    readonly kind: CustomGcKind
    readonly name: string
    readonly gridNodeId: string | null
    readonly readouts: Readonly<Record<string, number>>
    readonly controls: readonly CustomGcControl[]
}

export interface CustomGcState {
    mode: "ADD" | "REMOVE" | null
    kind: CustomGcKind | null
    phase: DrawPhase
    vertices: Vertex[]
    assets: CustomGcEntry[]
    settings: CustomGcSettings | null
    error: string | null
    busy: boolean
}

export const MIN_VERTICES = 3

export const customGcState = $state<CustomGcState>({
    mode: null,
    kind: null,
    phase: "polygon",
    vertices: [],
    assets: [],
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
    if (customGcState.assets.length === 0) {
        return
    }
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
        && customGcState.vertices.length >= MIN_VERTICES
    )
}

export function finishPolygon(): boolean {
    if (!canFinishPolygon()) {
        return false
    }
    if (arePolygonEdgesSelfIntersecting(customGcState.vertices)) {
        resetDrawing()
        customGcState.error = t("customgc.draw.selfIntersecting")
        return false
    }
    customGcState.phase = "transformer"
    customGcState.error = null
    return true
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
    const missing = MIN_VERTICES - customGcState.vertices.length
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
    return customGcState.vertices.length >= MIN_VERTICES
        ? customGcState.vertices
        : []
}

export function applyServerState(
    payload: {
        assets?: readonly CustomGcEntry[]
        settings?: CustomGcSettings | null
    } | null,
): void {
    if (!payload) {
        return
    }
    customGcState.assets = [...(payload.assets ?? [])]
    if (payload.settings !== undefined) {
        customGcState.settings = payload.settings
    }
}

export function isCustomAsset(gcId: string | null | undefined): boolean {
    return !!gcId && customGcState.assets.some((a) => a.id === gcId)
}

export function arePolygonEdgesSelfIntersecting(
    vertices: readonly Vertex[],
): boolean {
    const n = vertices.length
    if (n < 4) {
        return false
    }
    for (let i = 0; i < n; i++) {
        const p1 = vertices[i]
        const q1 = vertices[(i + 1) % n]
        for (let j = i + 2; j < n; j++) {
            if (i === 0 && j === n - 1) {
                continue
            } // adjacent: those share a corner
            const p2 = vertices[j]
            const q2 = vertices[(j + 1) % n]
            if (areSegmentsIntersecting(p1, q1, p2, q2)) {
                return true
            }
        }
    }
    return false
}

function areSegmentsIntersecting(
    p1: Vertex,
    q1: Vertex,
    p2: Vertex,
    q2: Vertex,
): boolean {
    const o1 = orientation(p1, q1, p2)
    const o2 = orientation(p1, q1, q2)
    const o3 = orientation(p2, q2, p1)
    const o4 = orientation(p2, q2, q1)
    if (o1 !== o2 && o3 !== o4) {
        return true
    }
    if (o1 === 0 && isPointOnSegment(p1, p2, q1)) {
        return true
    }
    if (o2 === 0 && isPointOnSegment(p1, q2, q1)) {
        return true
    }
    if (o3 === 0 && isPointOnSegment(p2, p1, q2)) {
        return true
    }
    if (o4 === 0 && isPointOnSegment(p2, q1, q2)) {
        return true
    }
    return false
}

function isPointOnSegment(p: Vertex, q: Vertex, r: Vertex): boolean {
    return (
        q.lat <= Math.max(p.lat, r.lat)
        && q.lat >= Math.min(p.lat, r.lat)
        && q.lng <= Math.max(p.lng, r.lng)
        && q.lng >= Math.min(p.lng, r.lng)
    )
}

function orientation(p: Vertex, q: Vertex, r: Vertex): 0 | 1 | 2 {
    const val =
        (q.lng - p.lng) * (r.lat - q.lat) - (q.lat - p.lat) * (r.lng - q.lng)
    if (Math.abs(val) < 1e-12) {
        return 0
    }
    return val > 0 ? 1 : 2
}
