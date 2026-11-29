// A document of the project's own, read from the engine, and a calculation of its own, run by it.
//
// The engine's client (client.ts) knows the routes every LUX model has. A project whose model holds more, the
// sessions of a charging station for example, names a document in its backend (ProjectDataEndpoint) and reads
// it here by that name. What is in a document is between the project's backend and the project's frontend:
// the caller says which shape it expects, and nothing checks it.

import { API_BASE } from "./client"

/** The document [name] of [dataset], as the project's backend serves it. Throws when the engine has none. */
export async function readProjectData<T>(
    dataset: string,
    name: string,
): Promise<T> {
    const response = await fetch(
        `${API_BASE}/project-data/${encodeURIComponent(name)}?dataset=${encodeURIComponent(dataset)}`,
    )
    if (!response.ok) {
        throw new Error(
            `Project data "${name}" could not be read: ${response.status}`,
        )
    }
    return (await response.json()) as T
}

/**
 * The calculation [name] of [dataset], run by the project's backend with what [request] asks for (see
 * ProjectCalculationEndpoint). The engine holds the session while it runs, so a calculation of many runs is
 * asked for in parts. Throws when the engine has no such calculation, or could not do it.
 */
export async function runProjectCalculation<T>(
    dataset: string,
    name: string,
    request: Record<string, unknown>,
): Promise<T> {
    const response = await fetch(
        `${API_BASE}/project-calculation/${encodeURIComponent(name)}?dataset=${encodeURIComponent(dataset)}`,
        {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify(request),
        },
    )
    if (!response.ok) {
        throw new Error(
            `Project calculation "${name}" could not be run: ${response.status}`,
        )
    }
    return (await response.json()) as T
}
