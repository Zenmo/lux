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
  const r = await fetch(url, opts)
  if (!r.ok) throw new Error(`${r.status} ${r.statusText}`)
  return r.json()
}

/** Slider metadata + current values + scenario list for a dataset. Throws if the server is unreachable. */
export function getCatalog(dataset) {
  return json(`${API_BASE}/catalog?dataset=${encodeURIComponent(dataset)}`)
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
 */
export function postValues(dataset, body) {
  return json(`${API_BASE}/values?dataset=${encodeURIComponent(dataset)}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  })
}

/**
 * Apply slider values WITHOUT recomputing the year, and get back the engine's own slider standings
 * (`{ scenario, values }`). This is what a released knob calls: the source converts vehicles (or whatever the
 * slider drives) immediately, so the other sliders of that class have to show the real fleet at once. The
 * expensive year run stays behind the separate recompute action.
 */
export function applyValues(dataset, values) {
  return json(`${API_BASE}/values?dataset=${encodeURIComponent(dataset)}&recompute=false`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ values }),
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
  const r = await fetch(`${API_BASE}/capacity-sharing?dataset=${encodeURIComponent(dataset)}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  })
  const payload = await r.json().catch(() => ({}))
  if (!r.ok) return { ok: false, status: r.status, kind: payload.kind ?? 'unknown', error: payload.error ?? `${r.status} ${r.statusText}` }
  return { ok: true, ...payload }
}


/**
 * Issue #156 — this session's self-drawn energy assets (`GET /custom-gc`), and with `id` the settings page
 * of one of them. Goes through the typed client, so the shape cannot drift from the server's;
 * `toJsonString()` afterwards because Kotlin/JS exports a `List` as a `KtList` while the rest of this app
 * reads plain arrays — the same detour as `getGeo`.
 *
 * @param {string} dataset
 * @param {string} [id] one self-drawn connection
 */
export async function getCustomGcs(dataset, id) {
  return JSON.parse((await client.fetchCustomGcs(dataset, id ?? null)).toJsonString())
}

/**
 * Put an energy asset on the map. A solar park carries the drawn shape along as a FLAT
 * `[lat, lon, lat, lon, …]` array; a wind park or neighbourhood battery carries only the clicked point,
 * because the engine draws their shape itself (a 1000 m2 circle, a 400 m2 square).
 *
 * @param {string} dataset
 * @param {'SOLARFARM'|'WINDFARM'|'BATTERY'} kind
 * @param {string} gridNodeId the substation that was clicked
 * @param {{ polygon?: number[], lat?: number|null, lon?: number|null }} [where]
 */
export async function addCustomGc(dataset, kind, gridNodeId, where = {}) {
  const res = await client.addCustomGc(
    dataset, kind, gridNodeId, where.polygon ?? [], where.lat ?? null, where.lon ?? null)
  return JSON.parse(res.toJsonString())
}

/** Remove ONE self-drawn asset. Refuses anything that was not drawn here. */
export async function removeCustomGc(dataset, id) {
  return JSON.parse((await client.removeCustomGc(dataset, id)).toJsonString())
}

/** f_deleteAllCustomGCs — the "Verwijder alles" button. */
export async function removeAllCustomGcs(dataset) {
  return JSON.parse((await client.removeAllCustomGcs(dataset)).toJsonString())
}

/**
 * Apply values from one asset's settings page. Does NOT recompute the year: that stays behind
 * "Jaar doorrekenen", exactly as it does for a released slider.
 *
 * @param {string} dataset
 * @param {string} id
 * @param {Record<string, number>} values
 */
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
