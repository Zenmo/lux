// Client for the headless engine's slider-catalog JSON API: sliders drive POST /values -> recompute ->
// updated KPIs/charts.

import {
    DefaultLuxClient,
    capacitySharingRequestFromJs,
    type CapacitySharingPostResponse,
} from "lux-shared"
import type { Dataset, DatasetList, GeoResponse } from "lux-shared"

const API_BASE = (
    import.meta.env?.VITE_ENGINE_API ?? "http://localhost:8080"
).replace(/\/$/, "")

/** Kotlin/JS API client shared with the JVM backend. */
export const client = new DefaultLuxClient(API_BASE)

// ── The typesafe API (shared Kotlin DTOs) ─────────────────────────────────────────────────────────────────
// Everything here goes through `client`, so the shape is compiled from backend/shared/.../dto —
// server and browser cannot drift.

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
 * Nothing is recomputed: the model behind this read is the same in-process object the write routes
 * mutate, so this is read AFTER a slider write to pick up what that write produced.
 *
 * Omit `scope` for the whole area; `{kind:'gc', id}` for one connection; `{kind:'coop', id, ids}` for a
 * building total over at least two connections; `{kind:'coop', coopId}` for a selection the server is
 * HOLDING — a hub or a committed filter, which sends one id instead of its whole membership;
 * `{kind:'node', id}` for one transformer/station.
 */
export function getResultsData(
    dataset: string,
    scope?: {
        kind?: "model" | "gc" | "coop" | "node"
        id?: string | null
        ids?: readonly string[]
        coopId?: string | null
    },
) {
    if (scope?.kind === "gc" && scope.id) {
        return client.fetchConnectionResultsData(dataset, scope.id)
    }
    if (scope?.kind === "coop" && scope.coopId) {
        return client.fetchHeldCoopResultsData(dataset, scope.coopId)
    }
    if (scope?.kind === "coop" && (scope.ids?.length ?? 0) >= 2) {
        return client.fetchCoopResultsData(dataset, scope.id ?? null, [
            ...(scope.ids ?? []),
        ])
    }
    if (scope?.kind === "node" && scope.id) {
        return client.fetchNodeResultsData(dataset, scope.id)
    }
    return client.fetchResultsData(dataset)
}

/** The datasets the server serves, in its own order (`GET /datasets`). */
export async function getDatasets(): Promise<readonly Dataset[]> {
    const list: DatasetList = await client.fetchDatasets()
    return list.datasetArray
}

/**
 * Slider metadata + current values + scenario list for a dataset (`GET /catalog`).
 * Throws if the server is unreachable.
 */
export async function getCatalog(
    dataset: string,
    coopId: string | null = null,
) {
    return JSON.parse(
        (await client.fetchCatalog(dataset, coopId)).toJsonString(),
    )
}

/** Current results payload (KPIs + series + per-GC) without recomputing. */
export async function getResults(dataset: string) {
    return JSON.parse((await client.fetchResults(dataset)).toJsonString())
}

/** Geographic topology for the map layer: grid nodes (lat/lon + parent) + connections (lat/lon). Static per dataset. */
export async function getGeo(dataset: string): Promise<GeoResponse> {
    return client.fetchGeo(dataset)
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
export async function getBuildings3d(dataset: string) {
    return JSON.parse((await client.fetchBuildings3d(dataset)).toJsonString())
}

/**
 * Apply slider values and/or a scenario, recompute the year once, and return the fresh results
 * (`POST /values`). `body` is `{ scenarioUUID?, values? }` — a scenario is addressed by the UUID the
 * catalog handed out, and Custom is its absence, so it is never posted.
 *
 * The typed route takes parallel id/value arrays rather than a map — a plain JS object does not
 * cross the Kotlin/JS boundary as a `Map`.
 */
export async function postValues(
    dataset: string,
    body: { scenarioUUID?: string | null; values?: Record<string, number> },
    coopId: string | null = null,
) {
    const values = body.values ?? {}
    const controlIds = Object.keys(values)
    const nums = controlIds.map((id) => values[id])
    const response = await client.postValues(
        dataset,
        body?.scenarioUUID ?? null,
        controlIds,
        nums,
        coopId,
    )
    return JSON.parse(response.toJsonString())
}

/**
 * Apply slider values WITHOUT recomputing the year (`POST /values?recompute=false`), and get back
 * the engine's own slider standings (`{ scenarioUUID, values, ranges }`). This is what a control calls
 * when its value is final (a released slider, a ticked checkbox, a picked option): the source converts
 * vehicles (or whatever the control drives) immediately, so the other sliders of that class have to show
 * the real fleet at once. The expensive year run stays behind the separate recompute action.
 */
export async function applyValues(
    dataset: string,
    values: Record<string, number>,
    coopId: string | null = null,
) {
    const controlIds = Object.keys(values ?? {})
    const nums = controlIds.map((id) => values[id])
    const response = await client.applyValues(dataset, controlIds, nums, coopId)
    return JSON.parse(response.toJsonString())
}

/**
 * Apply a scenario WITHOUT recomputing the year (`POST /values?recompute=false`), and get back the slider
 * standings its presets left (`{ scenarioUUID, values, ranges }`). This is all a scenario pick does: the run
 * waits for the Calculate button, an empty `postValues`, like any other change.
 */
export async function applyScenario(dataset: string, scenarioUUID: string) {
    const response = await client.applyScenario(dataset, scenarioUUID)
    return JSON.parse(response.toJsonString())
}

export async function saveScenario(dataset: string, name: string, overwrite = false) {
    const response = await client.saveScenario(dataset, name, overwrite)
    return JSON.parse(response.toJsonString())
}

/**
 * The company screen's per-connection control catalogue: every control with either a live value or the
 * reason it isn't served yet. Built per grid connection, so it's re-read after every company mutation.
 * Throws 404 for an unknown id.
 */
export async function getCompany(dataset: string, id: string) {
    return JSON.parse((await client.fetchCompany(dataset, id)).toJsonString())
}

/**
/**
 * Apply ONE company-control value to ONE connection (`POST /company`). The year is not run; the answer is
 * `{ company }`, the refreshed catalogue. The server ignores ids it does not serve.
 *
 * @param dataset
 * @param id the grid connection
 * @param inputId
 * @param value
 */
export async function applyCompanyValue(
    dataset: string,
    id: string,
    inputId: string,
    value: number,
) {
    const res = await client.applyCompanyValue(dataset, id, inputId, value)
    return JSON.parse(res.toJsonString())
}

/**
 * The trip configurator's write for ONE connection (`POST /company`): a week grid for one vehicle class, or
 * `{ reset: true }`. The year is not run; the answer is `{ company, appliedTripConfig }`.
 */
export async function applyTripConfig(
    dataset: string,
    id: string,
    tripConfig: TripConfig,
) {
    const res = await client.applyCompanyTripConfig(
        dataset,
        id,
        tripConfig.vehicleType ?? null,
        tripConfig.matrix ?? null,
        tripConfig.weeklyTravelDistance_km ?? null,
        tripConfig.dailyDistinction ?? null,
        tripConfig.activeDays ?? null,
        tripConfig.reset ?? null,
    )
    return JSON.parse(res.toJsonString())
}

/**
 * The trip configurator's own write, kept as a separate key because `values` is number-only by contract and
 * can't carry its 7x24 boolean grid. The fields mirror the `trip*` parameters of the typed `POST /company`.
 */
export type TripConfig = {
    vehicleType?: string | null
    matrix?: boolean[][] | null
    weeklyTravelDistance_km?: number | null
    dailyDistinction?: boolean | null
    activeDays?: string[] | null
    reset?: boolean | null
}

/**
 * The energy-hub configurator's control metadata and contract state: the live controls with their ranges,
 * the contracts this session created, and the per-connection capacity picture (own capacity vs. what the
 * contract added).
 */
export async function getCapacitySharing(dataset: string) {
    return JSON.parse(
        (await client.fetchCapacitySharing(dataset)).toJsonString(),
    )
}

/**
 * The hub configurator's one mutating call — `{action:'create', …}` validates and creates a contract plus
 * one rapid run; `{action:'clear'}` removes every contract. Unlike POST /coop this leaves state behind: a
 * contract is real capacity on both connections until it's cleared.
 *
 * When the engine rejects the request, the answer comes back as data rather than an HTTP
 * exception: a rejection resolves to `{ok:false, status, kind, error}` so the caller can show the
 * engine's error message.
 *
 * `body` stays a loose record: the contract fields are not modelled here, and the Kotlin/JS boundary takes
 * it as `any` anyway (`capacitySharingRequestFromJs`).
 */
export async function postCapacitySharing(
    dataset: string,
    body: Record<string, unknown>,
) {
    if (body?.action === "clear") {
        const response = await client.clearCapacitySharingContracts(dataset)
        return mapCapacitySharingResponse(response)
    }

    const response = await client.createCapacitySharingContract(
        dataset,
        capacitySharingRequestFromJs(body),
    )
    return mapCapacitySharingResponse(response)
}

function mapCapacitySharingResponse(response: CapacitySharingPostResponse) {
    const dto = JSON.parse(response.toJsonString())
    if (!dto.ok) {
        return {
            ok: false,
            status: dto.status,
            kind: dto.kind ?? "unknown",
            error: dto.error ?? `${dto.status}`,
        }
    }
    return {
        ok: true,
        ...dto.state,
        contract: dto.contract,
        results: dto.results,
    }
}

/**
 * The energy hub this session holds, with the slider catalogue its tabs serve (`GET /energy-hub`).
 * `{configured:false}` when there is no hub — that is a state, not an error.
 */
export async function getEnergyHub(dataset: string) {
    return JSON.parse((await client.fetchEnergyHub(dataset)).toJsonString())
}

/**
 * Put a hub together from the connections picked on the map, and get back the id of the coop the engine
 * holds it in. Its sliders are then `getCatalog(dataset, coopId)` — the SAME slider ids as the main screen,
 * read over the hub's members — and its values go out through `applyValues`/`postValues` with that id.
 */
export async function configureEnergyHub(dataset: string, memberIds: string[]) {
    return JSON.parse(
        (
            await client.configureEnergyHub(dataset, [...memberIds])
        ).toJsonString(),
    )
}

/** Take the hub down (`{action:'clear'}`). The coop goes with it; what its sliders did to the model stays. */
export async function clearEnergyHub(dataset: string) {
    return JSON.parse((await client.clearEnergyHub(dataset)).toJsonString())
}

/**
 * Make the current map selection STAND, and get back `{ coopId, memberIds }`.
 *
 * The results column then reads it as `getResultsData(dataset, {kind:'coop', coopId})` — one short id per
 * refresh instead of a few hundred connection ids.
 *
 * Unlike a hub, this does NOT scope the sliders: the rail keeps reading the whole area, because a filter is
 * a way of looking at the model rather than of editing part of it.
 */
export async function configureFilterCoop(
    dataset: string,
    memberIds: string[],
) {
    return JSON.parse(
        (
            await client.configureFilterCoop(dataset, [...memberIds])
        ).toJsonString(),
    )
}

/** Drop the committed selection, and its coop with it (`{action:'clear'}`). */
export async function clearFilterCoop(dataset: string) {
    return JSON.parse((await client.clearFilterCoop(dataset)).toJsonString())
}

export async function getCustomGcs(dataset: string, id?: string | null) {
    return JSON.parse(
        (await client.fetchCustomGcs(dataset, id ?? null)).toJsonString(),
    )
}

export async function addCustomGc(
    dataset: string,
    kind: string,
    gridNodeId: string,
    where: { polygon?: number[]; lat?: number; lon?: number } = {},
) {
    const res = await client.addCustomGc(
        dataset,
        kind,
        gridNodeId,
        where.polygon ?? [],
        where.lat ?? null,
        where.lon ?? null,
    )
    return JSON.parse(res.toJsonString())
}

export async function removeCustomGc(dataset: string, id: string) {
    return JSON.parse((await client.removeCustomGc(dataset, id)).toJsonString())
}

export async function removeAllCustomGcs(dataset: string) {
    return JSON.parse((await client.removeAllCustomGcs(dataset)).toJsonString())
}

export async function applyCustomGcValues(
    dataset: string,
    id: string,
    values: Record<string, number>,
) {
    const ids = Object.keys(values)
    const res = await client.applyCustomGcValues(
        dataset,
        id,
        ids,
        ids.map((k) => values[k]),
    )
    return JSON.parse(res.toJsonString())
}

export { API_BASE }
