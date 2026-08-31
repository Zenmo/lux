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
 * expensive year run stays behind "Jaar doorrekenen".
 */
export function applyValues(dataset, values, ids = null) {
  return json(`${API_BASE}/values?dataset=${encodeURIComponent(dataset)}&recompute=false`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(hasScope(ids) ? { values, ids } : { values }),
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
