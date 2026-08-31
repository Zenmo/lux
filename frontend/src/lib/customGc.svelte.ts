// Issue #156 — DRAWING ENERGY ASSETS ONTO THE MAP, the click side.
//
// This file is the state machine of the `tabElectricity` custom-GC flow: which button was pressed, which
// corners have been clicked, what sentence stands in the band above the map, and whether 'Voltooien' may be
// pressed. It does NOT talk to the server — App.svelte does, exactly as with `ehub.svelte.ts`. What lives
// here is what the source keeps in `v_addCustomGCType`, `b_customGCPolygonCreated`,
// `c_tempSavedPointCoordinatesCustomGC` and `f_setForcedClickScreenMessageText`.
//
// THE CLICK CHAIN, from the source (Zero_Interface.f_clickOnMap + tabElectricity):
//   1. Zonnepark/Windpark/Buurtbatterij -> v_currentUIMode = ADD_CUSTOMGC, v_addCustomGCType = <type>
//   2. PHASE 1 (`!b_customGCPolygonCreated`) -> f_addCustomGCLocationSelection(clickx, clicky)
//        - solar park: every click is a corner; from three on, 'Voltooien' appears, checks the shape for
//          self-intersection and moves to phase 2;
//        - wind park / neighbourhood battery: ONE click is enough (the source draws their shape itself — a
//          1000 m2 circle and a 400 m2 square) and sets `b_customGCPolygonCreated = true` at once.
//   3. PHASE 2 -> f_addCustomGCTransformerSelection: a click on a substation creates the connection.
//   4. Verwijderen -> REMOVE_CUSTOMGC; a click on one of YOUR OWN assets removes it, a click on anything
//      else ends the mode (f_removeCustomGCSelection).
// Cancelling is f_stopCustomGCCreation and works in any phase.

import { setUiMode } from './uimode.svelte'
import { t, tf } from './i18n/labels'

/** The three things that can be drawn — the same names the server answers with. */
export type CustomGcKind = 'SOLARFARM' | 'WINDFARM' | 'BATTERY'

/** `b_customGCPolygonCreated`: false = collecting corners, true = picking a substation. */
export type DrawPhase = 'polygon' | 'transformer'

/** One corner, as the map hands it over. */
export interface Vertex {
  readonly lat: number
  readonly lng: number
}

/** One self-drawn asset, as `GET /custom-gc` returns it. */
export interface CustomGcEntry {
  readonly id: string
  readonly kind: CustomGcKind
  readonly name: string
}

/** One row on the settings page — deliberately the same shape as a catalog slider. */
export interface CustomGcControl {
  readonly id: string
  readonly label: string
  readonly kind: 'SLIDER' | 'CHECKBOX' | 'ENUM'
  readonly unit: string
  readonly min: number
  readonly max: number
  readonly step: number
  readonly value: number
  readonly options?: readonly string[]
}

/** The settings page of one asset (`gr_customGC*Settings`). */
export interface CustomGcSettings {
  readonly id: string
  readonly kind: CustomGcKind
  readonly name: string
  readonly gridNodeId: string | null
  readonly readouts: Readonly<Record<string, number>>
  readonly controls: readonly CustomGcControl[]
}

export interface CustomGcState {
  /** null = nothing going on; ADD/REMOVE mirror OL_UIMode.ADD_CUSTOMGC / REMOVE_CUSTOMGC. */
  mode: 'ADD' | 'REMOVE' | null
  /** `v_addCustomGCType`. */
  kind: CustomGcKind | null
  /** `b_customGCPolygonCreated`, as the two names the source actually means. */
  phase: DrawPhase
  /** `c_tempSavedPointCoordinatesCustomGC`. */
  vertices: Vertex[]
  /** Everything this session has drawn, from the server. */
  assets: CustomGcEntry[]
  /** The settings page of the selected asset, or null when no self-drawn asset is selected. */
  settings: CustomGcSettings | null
  /** A refusal to show: the source's self-intersection message, or whatever the server said. */
  error: string | null
  busy: boolean
}

/** Fewest corners a solar park needs (`minNbRequiredVertices` in the source). */
export const MIN_VERTICES = 3

export const customGcState = $state<CustomGcState>({
  mode: null,
  kind: null,
  phase: 'polygon',
  vertices: [],
  assets: [],
  settings: null,
  error: null,
  busy: false,
})

/** Does this kind draw its own shape from one click? Wind park and battery do, solar park does not. */
export function isSingleClick(kind: CustomGcKind | null): boolean {
  return kind === 'WINDFARM' || kind === 'BATTERY'
}

/**
 * The three yellow buttons. Sets the mode and the kind; the map takes it from there.
 * Refuses silently when the mode may not be entered (setUiMode guards that itself).
 */
export function startAdd(kind: CustomGcKind): void {
  if (!setUiMode('ADD_CUSTOMGC')) return
  customGcState.mode = 'ADD'
  customGcState.kind = kind
  customGcState.phase = 'polygon'
  customGcState.vertices = []
  customGcState.error = null
}

/** The Verwijderen button. In the source it is only visible while there is something to remove. */
export function startRemove(): void {
  if (customGcState.assets.length === 0) return
  if (!setUiMode('REMOVE_CUSTOMGC')) return
  customGcState.mode = 'REMOVE'
  customGcState.kind = null
  customGcState.phase = 'polygon'
  customGcState.vertices = []
  customGcState.error = null
}

/** f_stopCustomGCCreation — back to DEFAULT, every temporary shape gone. */
export function stopDrawing(): void {
  customGcState.mode = null
  customGcState.kind = null
  customGcState.phase = 'polygon'
  customGcState.vertices = []
  customGcState.error = null
  setUiMode('DEFAULT')
}

/** f_resetCustomGCCreation — corners gone, but the mode stays (after a refused shape). */
export function resetDrawing(): void {
  customGcState.vertices = []
  customGcState.phase = 'polygon'
}

/**
 * PHASE 1, f_addCustomGCLocationSelection. A click is a corner — except for a wind park or a battery, where
 * one click IS the location and the engine draws the shape; those go straight on to the substation.
 */
export function addVertex(lat: number, lng: number): void {
  customGcState.error = null
  customGcState.vertices = [...customGcState.vertices, { lat, lng }]
  if (isSingleClick(customGcState.kind)) customGcState.phase = 'transformer'
}

/** May 'Voltooien' be pressed? Only for a drawn shape, and only from three corners on (source: VisibleCode). */
export function canFinishPolygon(): boolean {
  return customGcState.mode === 'ADD'
    && customGcState.phase === 'polygon'
    && !isSingleClick(customGcState.kind)
    && customGcState.vertices.length >= MIN_VERTICES
}

/**
 * The 'Voltooien' button. Exactly the OnClickCode of `gr_completeAddingCustomEAToMap`: if the lines cross,
 * the drawing is thrown away and the refusal appears; otherwise on to the substation.
 *
 * @returns true when the shape was accepted
 */
export function finishPolygon(): boolean {
  if (!canFinishPolygon()) return false
  if (arePolygonEdgesSelfIntersecting(customGcState.vertices)) {
    resetDrawing()
    customGcState.error = t('customgc.draw.selfIntersecting')
    return false
  }
  customGcState.phase = 'transformer'
  customGcState.error = null
  return true
}

/**
 * The sentence in the band above the map — `f_setForcedClickScreenMessageText`, with the source's own three
 * steps: this many corners still to go, one corner still to go, or "click Voltooien".
 */
export function promptText(): string {
  if (customGcState.mode === 'REMOVE') return t('customgc.remove.prompt')
  if (customGcState.phase === 'transformer') return t('customgc.pick.transformer')
  if (isSingleClick(customGcState.kind)) return t('customgc.pick.location')
  const missing = MIN_VERTICES - customGcState.vertices.length
  if (missing > 1) return tf('customgc.draw.needMore', { n: missing })
  if (missing === 1) return t('customgc.draw.needOne')
  return tf('customgc.draw.ready', { n: customGcState.vertices.length })
}

/** The band's heading: adding or removing. */
export function bannerTitle(): string {
  return t(customGcState.mode === 'REMOVE' ? 'customgc.remove.title' : 'customgc.add.title')
}

/** The preview shape the map draws — only from three points on, as in the source. */
export function previewRing(): Vertex[] {
  return customGcState.vertices.length >= MIN_VERTICES ? customGcState.vertices : []
}

/** Take in the server's answer: the list and, when it came along, the settings page. */
export function applyServerState(payload: {
  assets?: readonly CustomGcEntry[]
  settings?: CustomGcSettings | null
} | null): void {
  if (!payload) return
  customGcState.assets = [...(payload.assets ?? [])]
  if (payload.settings !== undefined) customGcState.settings = payload.settings
}

/** Is this an asset this session drew itself? Decides whether the settings page opens. */
export function isCustomAsset(gcId: string | null | undefined): boolean {
  return !!gcId && customGcState.assets.some((a) => a.id === gcId)
}

// ── GISUtil.arePolygonEdgesSelfIntersecting, ported ───────────────────────────────────────────────────────
// These four functions ALSO exist in the engine (backend/Engine/.../utils/GISUtil.java), and that is
// deliberate: the source runs this check on the 'Voltooien' button, so BEFORE anything reaches the engine,
// which lets the user fix the shape where they drew it. Checking only on the server would move the refusal
// to after the substation is picked — a different order from the original. The engine checks it too
// (CustomGcService.requireRing), because the endpoint is reachable without this screen. Two checks, one
// answer: it is a pure yes/no question about the user's own clicks, not a shared calculation that can drift.

/** Do two non-adjacent edges cross? Fewer than four corners cannot, by definition. */
export function arePolygonEdgesSelfIntersecting(vertices: readonly Vertex[]): boolean {
  const n = vertices.length
  if (n < 4) return false
  for (let i = 0; i < n; i++) {
    const p1 = vertices[i]
    const q1 = vertices[(i + 1) % n]
    for (let j = i + 2; j < n; j++) {
      if (i === 0 && j === n - 1) continue // adjacent: those share a corner
      const p2 = vertices[j]
      const q2 = vertices[(j + 1) % n]
      if (areSegmentsIntersecting(p1, q1, p2, q2)) return true
    }
  }
  return false
}

function areSegmentsIntersecting(p1: Vertex, q1: Vertex, p2: Vertex, q2: Vertex): boolean {
  const o1 = orientation(p1, q1, p2)
  const o2 = orientation(p1, q1, q2)
  const o3 = orientation(p2, q2, p1)
  const o4 = orientation(p2, q2, q1)
  if (o1 !== o2 && o3 !== o4) return true
  if (o1 === 0 && isPointOnSegment(p1, p2, q1)) return true
  if (o2 === 0 && isPointOnSegment(p1, q2, q1)) return true
  if (o3 === 0 && isPointOnSegment(p2, p1, q2)) return true
  if (o4 === 0 && isPointOnSegment(p2, q1, q2)) return true
  return false
}

/** Does q lie on segment pr? The same bounding-box test the engine uses. */
function isPointOnSegment(p: Vertex, q: Vertex, r: Vertex): boolean {
  return q.lat <= Math.max(p.lat, r.lat) && q.lat >= Math.min(p.lat, r.lat)
    && q.lng <= Math.max(p.lng, r.lng) && q.lng >= Math.min(p.lng, r.lng)
}

/** 0 = collinear, 1 = clockwise, 2 = counterclockwise. */
function orientation(p: Vertex, q: Vertex, r: Vertex): 0 | 1 | 2 {
  const val = (q.lng - p.lng) * (r.lat - q.lat) - (q.lat - p.lat) * (r.lng - q.lng)
  // The engine uses DoubleCompare.equalsZero; on degrees, 1e-12 is far below anything a mouse click produces
  // and far above the rounding noise of the product above.
  if (Math.abs(val) < 1e-12) return 0
  return val > 0 ? 1 : 2
}
