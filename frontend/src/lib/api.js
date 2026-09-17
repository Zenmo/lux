// Client for the headless engine's slider-catalog JSON API. When the engine server is reachable the app
// is LIVE: sliders drive POST /values -> recompute -> updated KPIs/charts. When it isn't, App.svelte falls
// back to the static frontend/public/data/*.json snapshots (read-only, no sliders).

import { DefaultLuxClient, capacitySharingRequestFromJs } from 'lux-shared'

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
 * The four scopes are one call because they are one screen: the column draws the same charts for the whole
 * area, for one grid connection, for a building total and for one transformer. The first three differ only
 * in which rapid-run object the engine reads. The payload's own `scope` block says which it is and which
 * charts that scope cannot answer.
 *
 * A TRANSFORMER is the scope with no rapid-run object at all: it meters one net balance and answers only the
 * two blocks that come off it. Its `scope` block carries the node's type and carrier too, since there the
 * carrier is a property of the thing being read rather than a choice the reader has.
 *
 * Nothing is recomputed: the engine model behind this server and behind the legacy catalog server is the same
 * object in the same process, so this is read AFTER a slider write to pick up what that write produced.
 *
 * @param {string} dataset
 * @param {{ kind?: 'model' | 'gc' | 'coop' | 'node', id?: string | null, ids?: readonly string[] }} [scope]
 *   omit for the whole area; `{kind:'gc', id}` for one connection; `{kind:'coop', id, ids}` for a building
 *   total over at least two connections; `{kind:'node', id}` for one transformer/station.
 * @returns {Promise<import('lux-shared').ResultsData>}
 */
export function getResultsData(dataset, scope) {
  if (scope?.kind === 'gc' && scope.id) return client.fetchConnectionResultsData(dataset, scope.id)
  if (scope?.kind === 'coop' && (scope.ids?.length ?? 0) >= 2) {
    return client.fetchCoopResultsData(dataset, scope.id ?? null, [...scope.ids])
  }
  if (scope?.kind === 'node' && scope.id) return client.fetchNodeResultsData(dataset, scope.id)
  return client.fetchResultsData(dataset)
}

/**
 * Slider metadata + current values + scenario list for a dataset (`GET /catalog`).
 * Throws if the server is unreachable.
 */
export async function getCatalog(dataset) {
  return JSON.parse((await client.fetchCatalog(dataset)).toJsonString())
}

// ── The legacy CatalogServer reads (raw fetch, untyped JSON) ──────────────────────────────────────────────

async function json(url, opts) {
  const response = await fetch(url, opts)
  if (!response.ok) throw new Error(`${response.status} ${response.statusText}`)
  return response.json()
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
 * The company screen's per-connection control catalogue: every control with either a live value or the
 * reason it isn't served yet. Built per grid connection, so it's re-read after every company mutation.
 * Throws 404 for an unknown id.
 */
export async function getCompany(dataset, id) {
  return JSON.parse((await client.fetchCompany(dataset, id)).toJsonString())
}

/**
 * Apply company-control values to ONE connection, recompute the year once, and return the normal results
 * payload plus `company` (the refreshed catalogue) and `appliedCompanyValues` (the ids actually applied).
 * The server ignores values for any control that isn't served, so this can't reach unimplemented behavior.
 *
 * The typed `POST /company` nests the bulk results under `results`; this flattens them back onto the top
 * level so callers keep reading `res.scenario` and handing `res` to `onresults` like the legacy shape.
 *
 * @param {string} dataset
 * @param {string} id
 * @param {Record<string, number>} values
 * @param {Record<string, unknown> | null} [tripConfig] The trip configurator's own write — kept as a
 *   separate key because `values` is number-only by contract and can't carry its 7x24 boolean grid.
 */
export async function postCompany(dataset, id, values, tripConfig = null) {
  const controlIds = Object.keys(values ?? {})
  const nums = controlIds.map((k) => values[k])
  const res = tripConfig
    ? await client.postCompany(
        dataset, id, controlIds, nums,
        tripConfig.vehicleType ?? null,
        tripConfig.matrix ?? null,
        tripConfig.weeklyTravelDistance_km ?? null,
        tripConfig.dailyDistinction ?? null,
        tripConfig.activeDays ?? null,
        tripConfig.reset ?? null,
      )
    : await client.postCompany(dataset, id, controlIds, nums)
  const dto = JSON.parse(res.toJsonString())
  return { ...dto.results, company: dto.company,
    appliedCompanyValues: dto.appliedCompanyValues, appliedTripConfig: dto.appliedTripConfig }
}

/**
 * The energy-hub configurator's control metadata and contract state: the live controls with their ranges,
 * the contracts this session created, and the per-connection capacity picture (own capacity vs. what the
 * contract added).
 */
export async function getCapacitySharing(dataset) {
  return JSON.parse((await client.fetchCapacitySharing(dataset)).toJsonString())
}

/**
 * The hub configurator's one mutating call — `{action:'create', …}` validates and creates a contract plus
 * one rapid run; `{action:'clear'}` removes every contract. Unlike POST /coop this leaves state behind: a
 * contract is real capacity on both connections until it's cleared.
 *
 * When the engine rejects the request, the answer comes back as data rather than an HTTP
 * exception: a rejection resolves to `{ok:false, status, kind, error}` so the caller can show the
 * engine's error message.
 */
export async function postCapacitySharing(dataset, body) {
  if (body?.action === 'clear') {
    const response = await client.clearCapacitySharingContracts(dataset)
    return mapCapacitySharingResponse(response)
  }

  const response = await client.createCapacitySharingContract(
    dataset,
    capacitySharingRequestFromJs(body),
  )
  return mapCapacitySharingResponse(response)
}

/**
 * @param response {import("lux-shared").CapacitySharingPostResponse}
 */
function mapCapacitySharingResponse(response) {
  const dto = JSON.parse(response.toJsonString())
  if (!dto.ok) return { ok: false, status: dto.status, kind: dto.kind ?? 'unknown', error: dto.error ?? `${dto.status}` }
  return { ok: true, ...dto.state, contract: dto.contract, results: dto.results }
}

/**
 * The energy hub this session holds, with the slider catalogue its tabs serve (`GET /energy-hub`).
 * `{configured:false}` when there is no hub — that is a state, not an error.
 */
export async function getEnergyHub(dataset) {
  return JSON.parse((await client.fetchEnergyHub(dataset)).toJsonString())
}

/**
 * Put a hub together from the connections picked on the map, and get back the catalogue its
 * Electricity / Heat / Mobility tabs serve — the SAME slider ids as the main screen, over the hub's members
 * only. A group with no connection in the hub is simply absent.
 */
export async function configureEnergyHub(dataset, memberIds) {
  return JSON.parse((await client.configureEnergyHub(dataset, [...memberIds])).toJsonString())
}

/**
 * Apply hub slider values. Its own route on purpose: the ids are the model catalogue's ids, so which
 * catalogue a value is written to can never be implicit. Does not recompute the year — that stays behind
 * `postValues`, exactly as `applyValues` does for the main screen.
 */
export async function applyEnergyHubValues(dataset, values) {
  const ids = Object.keys(values)
  const response = await client.applyEnergyHubValues(dataset, ids, ids.map((id) => values[id]))
  return JSON.parse(response.toJsonString())
}

/** Take the hub down (`{action:'clear'}`). */
export async function clearEnergyHub(dataset) {
  return JSON.parse((await client.clearEnergyHub(dataset)).toJsonString())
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
