// The frontend's one engine client. `VITE_ENGINE_API` overrides the base URL; everything the app reads
// from the engine goes through this instance, so the shapes are compiled from backend/shared/.../dto.

import { DefaultLuxClient } from "lux-shared"

export let API_BASE = (
    import.meta.env?.VITE_ENGINE_API ?? "http://localhost:8080"
).replace(/\/$/, "")

/** Base URL prefix for static dataset files when mounted via the orchestrator. */
export let ASSET_BASE = ""

/** Kotlin/JS API client shared with the JVM backend. */
export let client = new DefaultLuxClient(API_BASE)

/**
 * Configure the engine API client and static asset base URL to point at the session proxy URL
 * provided by the orchestrator client library.
 */
export function setBaseUrl(baseUrl: string): void {
    const normalized = baseUrl.replace(/\/+$/, "")
    API_BASE = normalized
    ASSET_BASE = normalized
    client.close()
    client = new DefaultLuxClient(normalized)
}

/**
 * Resolve a relative static asset path (such as `data/Demo_Woonwijk.chargers.geojson`)
 * against the session proxy base URL when mounted by the orchestrator.
 */
export function resolveAssetUrl(relativePath: string): string {
    const normalizedPath = relativePath.replace(/^\/+/, "")
    return ASSET_BASE ? `${ASSET_BASE}/${normalizedPath}` : normalizedPath
}
