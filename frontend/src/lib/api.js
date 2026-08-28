// Client for the headless-engine slider-catalog JSON API (spike/.../server/CatalogServer, docs/ui/ARCHITECTURE.md §2b).
// When the engine server is running (powershell spike/tools/run_server.ps1) the app is LIVE: sliders drive
// POST /values -> recompute -> updated KPIs/charts. When it is not reachable, App.svelte falls back to the
// static frontend/public/data/*.json snapshots (read-only, no sliders).

import { DefaultLuxClient } from 'lux-shared'

const API_BASE = (import.meta.env?.VITE_ENGINE_API ?? 'http://localhost:8080').replace(/\/$/, '')

/** Kotlin/JS API client shared with the JVM backend. */
export const client = new DefaultLuxClient(API_BASE)

// ── The typesafe API (http4k + shared Kotlin DTOs) ────────────────────────────────────────────────────────
// Everything below this line goes through `client`, so the shape is the one compiled from
// backend/shared/.../dto — server and browser cannot drift. Everything below the NEXT banner is still raw
// `fetch` against the legacy CatalogServer, which the new server deliberately falls through to.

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
 * expensive year run stays behind "Jaar doorrekenen".
 */
export function applyValues(dataset, values) {
  return json(`${API_BASE}/values?dataset=${encodeURIComponent(dataset)}&recompute=false`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ values }),
  })
}

/**
 * On-demand per-scope detail (L4.4): one GridConnection (`type: 'gc'`) or GridNode (`type: 'node'`) with its
 * KPIs, week-slices, duurkrommes en (L5.3) het per-GC kostenblok. Throws 404 for an unknown id.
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
 * G4-④ — the per-connection CONTROL CATALOGUE of the company screen (CatalogServer.handleCompany):
 * all 43 controls of the remake's UI_company with, per control, either a live value or the reason it is not
 * served yet. Built per grid connection, so it is re-read after every company mutation. 404 for an unknown id.
 */
export function getCompany(dataset, id) {
  return json(`${API_BASE}/company?dataset=${encodeURIComponent(dataset)}&id=${encodeURIComponent(id)}`)
}

/**
 * G4-④ — the GC-ADDRESSED mutation: apply company-control values to ONE connection, recompute the year once,
 * and return the normal results payload PLUS `company` (the refreshed catalogue) and `appliedCompanyValues`
 * (the ids that were actually applied). Values whose control is blocked-honest are ignored by the server, so
 * this cannot reach unported physics. `values` is `{ controlId: number }`.
 *
 * @param {string} dataset
 * @param {string} id
 * @param {Record<string, number>} values
 * @param {Record<string, unknown> | null} [tripConfig] G5-B5 — the trip configurator's own write
 */
export function postCompany(dataset, id, values, tripConfig = null) {
  const body = { id, values }
  // G5-B5: the trip configurator's write. `values` is Number-only by contract, so a 7x24 boolean grid could
  // never have travelled through it; `tripConfig` is its own additive key next to it.
  if (tripConfig) body.tripConfig = tripConfig
  return json(`${API_BASE}/company?dataset=${encodeURIComponent(dataset)}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  })
}

/**
 * G4-⑤ — the hub configurator's control metadata + contract state (CatalogServer.handleCapacitySharing):
 * the 8 live `gr_nfatoSettings` controls with the source's own ranges, the contracts this session created, and
 * the per-connection capacity picture (own capacity vs. what the contract added).
 */
export function getCapacitySharing(dataset) {
  return json(`${API_BASE}/capacity-sharing?dataset=${encodeURIComponent(dataset)}`)
}

/**
 * The hub configurator's ONE mutating call — `{action:'create', …}` runs the ported wizard
 * (`f_constructCapacitySharingArrays` → `f_checkCapacitySharingContract` → `f_setCapacitySharingContract`) and
 * one rapid run; `{action:'clear'}` removes every contract. Unlike POST /coop this LEAVES STATE BEHIND: a
 * contract is real capacity on both connections until it is cleared.
 *
 * The engine's refusals travel back as JSON with their verbatim message, so a 400/422 is not an exception here:
 * it resolves to `{ok:false, status, kind, error}` and the caller shows the engine's own sentence.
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
