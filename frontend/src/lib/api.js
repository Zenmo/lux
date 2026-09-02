// Client for the headless engine's slider-catalog JSON API. When the engine server is reachable the app
// is LIVE: sliders drive POST /values -> recompute -> updated KPIs/charts. When it isn't, App.svelte falls
// back to the static frontend/public/data/*.json snapshots (read-only, no sliders).

import { DefaultLuxClient } from 'lux-shared'

const API_BASE = (import.meta.env?.VITE_ENGINE_API ?? 'http://localhost:8080').replace(/\/$/, '')

/** Kotlin/JS API client shared with the JVM backend. */
export const client = new DefaultLuxClient(API_BASE)

// ── The typesafe API (shared Kotlin DTOs) ─────────────────────────────────────────────────────────────────
// Everything below this line goes through `client`, so the shape is compiled from backend/shared/.../dto —
// server and browser cannot drift. Everything below the next banner is raw `fetch` against the legacy
// catalog endpoints, which the typed server deliberately falls through to.

/**
 * The results column's whole payload, for ONE SCOPE, as of the last rapid run (`GET /results-data`).
 *
 * The three scopes are one call because they are one screen: the column draws the same charts for the whole
 * area, for one grid connection and for a building total, and those differ only in which rapid-run object
 * the engine reads. The payload's own `scope` block says which it is and which charts that scope cannot
 * answer.
 *
 * Nothing is recomputed: the engine model behind this server and behind the legacy catalog server is the same
 * object in the same process, so this is read AFTER a slider write to pick up what that write produced.
 *
 * @param {string} dataset
 * @param {{ kind?: 'model' | 'gc' | 'coop', id?: string | null, ids?: readonly string[] }} [scope]
 *   omit for the whole area; `{kind:'gc', id}` for one connection; `{kind:'coop', id, ids}` for a building
 *   total over at least two connections.
 * @returns {Promise<import('lux-shared').ResultsData>}
 */
export function getResultsData(dataset, scope) {
  if (scope?.kind === 'gc' && scope.id) return client.fetchConnectionResultsData(dataset, scope.id)
  if (scope?.kind === 'coop' && (scope.ids?.length ?? 0) >= 2) {
    return client.fetchCoopResultsData(dataset, scope.id ?? null, [...scope.ids])
  }
  return client.fetchResultsData(dataset)
}

// ── The legacy CatalogServer reads (raw fetch, untyped JSON) ──────────────────────────────────────────────

async function json(url, opts) {
  const response = await fetch(url, opts)
  if (!response.ok) throw new Error(`${response.status} ${response.statusText}`)
  return response.json()
}

/**
 * De ENERGIEHUB-scope van issue #155: de leden van de hub, op `/catalog` en `/values`.
 *
 * Leeg of weggelaten betekent het HELE MODEL, wat elke aanroep is die er vóór #155 al was. De motor bouwt bij
 * een gevulde lijst dezelfde catalogus over alleen die aansluitingen (`SliderScope`), precies zoals de bron een
 * tweede `UI_Tabs` bouwt voor het hub-dashboard.
 *
 * IN DE BODY, NIET IN DE URL — gemeten, niet uit voorzorg. De eerste versie hing de lijst als `?ids=a,b,c`
 * achter de URL. Een hub die je met het filter samenstelt door "Bedrijfspanden" te kiezen — precies de weg die
 * #155 vraagt — is op het bedrijventerrein 221 aansluitingen, en hun ids zijn BAG-adres-uids
 * (`addressuid.0505010000050506`), dus die URL werd ~9 600 tekens en de motor antwoordde 404: de
 * request-regel is bij `com.sun.net.httpserver` veel korter begrensd. Een hub is een VERZAMELING zonder
 * bovengrens, en die hoort in een body. `POST /coop` doet dat met zijn ledenlijst al net zo.
 */
const hasScope = (ids) => Array.isArray(ids) && ids.length > 0

/**
 * Slider metadata + current values + scenario list for a dataset. Throws if the server is unreachable.
 *
 * Met `ids` (de leden van een energiehub) komt dezelfde catalogus terug over alleen die aansluitingen, plus
 * twee sleutels die alleen daar betekenis hebben: `scopeIds` (wat de motor er echt van maakte) en
 * `sliderGcIds` (de eigen collectieve slider-aansluitingen van de hub die op dit moment ACTIEF zijn — die
 * horen bij de groep waarvan de resultatenkolom de uitkomst tekent).
 */
export function getCatalog(dataset, ids = null) {
  const url = `${API_BASE}/catalog?dataset=${encodeURIComponent(dataset)}`
  if (!hasScope(ids)) return json(url)
  return json(url, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ ids }),
  })
}

/** Current toUiJson payload (KPIs + series + per-GC) without recomputing. */
export async function getResults(dataset) {
  return JSON.parse((await client.fetchResults(dataset)).toJsonString())
}

/** Geographic topology for the map layer: grid nodes (lat/lon + parent) + connections (lat/lon). Static per dataset. */
export async function getGeo(dataset) {
  return JSON.parse((await client.fetchGeo(dataset)).toJsonString())
}

/**
 * LoD2.2 building shells for the 3D view (`GET /buildings-3d`) — a SIBLING of `/geo`, not part of it.
 *
 * Deliberately not fetched with the rest of the map data. This runs to megabytes on a large model and the
 * 3D view is off by default, so it is read the first time someone switches to it and never on a plain
 * dataset switch. `lib/map/roofs.js` is the only caller.
 *
 * Returns `{ anchorLat, anchorLon, buildings: [{ id, surfaces }] }`. Each surface is
 * `{ outer, holes }` — an outline plus any openings in it, both as rings of `[lat, lon, height_m]`.
 * Holes are usually empty and never decorative: a roof measured without them is overstated. The anchor
 * is the model's scene origin — see the server-side DTO for why the payload carries one.
 */
export async function getBuildings3d(dataset) {
  return JSON.parse((await client.fetchBuildings3d(dataset)).toJsonString())
}

/**
 * Apply slider values and/or a scenario, recompute once, and return the fresh toUiJson payload
 * (with `scenario` + `appliedValues`). `body` is `{ scenario?, values? }`.
 *
 * Met `ids` (in de body) gaan de waarden door de hub-catalogus in plaats van die van het model. Een
 * `scenario` is daar NIET toegestaan (de motor antwoordt 400): een scenario is een model-brede
 * voorinstelling — "pas Toekomstplannen toe op deze zes aansluitingen" bestaat in de bron niet.
 */
export function postValues(dataset, body, ids = null) {
  return json(`${API_BASE}/values?dataset=${encodeURIComponent(dataset)}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(hasScope(ids) ? { ...body, ids } : body),
  })
}

/**
 * Apply slider values WITHOUT recomputing the year, and get back the engine's own slider standings
 * (`{ scenario, values }`). This is what a released knob calls: the source converts vehicles (or whatever the
 * slider drives) immediately, so the other sliders of that class have to show the real fleet at once. The
 * expensive year run stays behind the separate recompute action.
 */
export function applyValues(dataset, values, ids = null) {
  return json(`${API_BASE}/values?dataset=${encodeURIComponent(dataset)}&recompute=false`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(hasScope(ids) ? { values, ids } : { values }),
  })
}

/**
 * On-demand per-scope detail: one GridConnection (`type: 'gc'`) or GridNode (`type: 'node'`) with its
 * KPIs, week-slices, duration curves, and per-connection cost block. Throws 404 for an unknown id.
 */
export async function getScope(dataset, type, id) {
  return JSON.parse((await client.fetchScope(dataset, type, id)).toJsonString())
}

/**
 * On-demand aggregation over several GridConnections: temporary EnergyCoop over the given ids.
 */
export async function getCoop(dataset, ids) {
  return JSON.parse((await client.fetchCoop(dataset, Array.from(ids))).toJsonString())
}

/**
 * The company screen's per-connection control catalogue: every control with either a live value or the
 * reason it isn't served yet. Built per grid connection, so it's re-read after every company mutation.
 * Throws 404 for an unknown id.
 */
export function getCompany(dataset, id) {
  return json(`${API_BASE}/company?dataset=${encodeURIComponent(dataset)}&id=${encodeURIComponent(id)}`)
}

/**
 * Apply company-control values to ONE connection, recompute the year once, and return the normal results
 * payload plus `company` (the refreshed catalogue) and `appliedCompanyValues` (the ids actually applied).
 * The server ignores values for any control that isn't served, so this can't reach unimplemented behavior.
 *
 * @param {string} dataset
 * @param {string} id
 * @param {Record<string, number>} values
 * @param {Record<string, unknown> | null} [tripConfig] The trip configurator's own write — kept as a
 *   separate key because `values` is number-only by contract and can't carry its 7x24 boolean grid.
 */
export function postCompany(dataset, id, values, tripConfig = null) {
  const body = { id, values }
  if (tripConfig) body.tripConfig = tripConfig
  return json(`${API_BASE}/company?dataset=${encodeURIComponent(dataset)}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  })
}

/**
 * The energy-hub configurator's control metadata and contract state: the live controls with their ranges,
 * the contracts this session created, and the per-connection capacity picture (own capacity vs. what the
 * contract added).
 */
export function getCapacitySharing(dataset) {
  return json(`${API_BASE}/capacity-sharing?dataset=${encodeURIComponent(dataset)}`)
}

/**
 * The hub configurator's one mutating call — `{action:'create', …}` validates and creates a contract plus
 * one rapid run; `{action:'clear'}` removes every contract. Unlike POST /coop this leaves state behind: a
 * contract is real capacity on both connections until it's cleared.
 *
 * The engine's refusals come back as JSON with their own message rather than an HTTP exception: a 400/422
 * resolves to `{ok:false, status, kind, error}` so the caller can show the engine's own sentence.
 */
export async function postCapacitySharing(dataset, body) {
  const response = await fetch(`${API_BASE}/capacity-sharing?dataset=${encodeURIComponent(dataset)}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  })
  const payload = await response.json().catch(() => ({}))
  if (!response.ok) return { ok: false, status: response.status, kind: payload.kind ?? 'unknown', error: payload.error ?? `${response.status} ${response.statusText}` }
  return { ok: true, ...payload }
}

export async function getCustomGcs(dataset, id) {
  return JSON.parse((await client.fetchCustomGcs(dataset, id ?? null)).toJsonString())
}

export async function addCustomGc(dataset, kind, gridNodeId, where = {}) {
  const res = await client.addCustomGc(
    dataset, kind, gridNodeId, where.polygon ?? [], where.lat ?? null, where.lon ?? null)
  return JSON.parse(res.toJsonString())
}

export async function removeCustomGc(dataset, id) {
  return JSON.parse((await client.removeCustomGc(dataset, id)).toJsonString())
}

export async function removeAllCustomGcs(dataset) {
  return JSON.parse((await client.removeAllCustomGcs(dataset)).toJsonString())
}

export async function applyCustomGcValues(dataset, id, values) {
  const ids = Object.keys(values)
  const res = await client.applyCustomGcValues(dataset, id, ids, ids.map((k) => values[k]))
  return JSON.parse(res.toJsonString())
}

/** Probe whether the engine server is up (used to decide live vs. static-fallback mode). */
export async function isLive() {
  try {
    await client.fetchDatasets()
    return true
  } catch {
    return false
  }
}

export { API_BASE }