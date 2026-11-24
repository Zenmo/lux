// A document of the project's own, read from the engine.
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
