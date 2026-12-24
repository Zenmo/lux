import { API_BASE } from "./client"
import { downloadBlob } from "./chartExport"

/**
 * Downloads the model and the results of its last simulated year as an ESDL file (TNO's Energy System Description
 * Language). Throws with the reason the server gives when it could not make the file.
 */
export async function downloadEsdl(dataset: string): Promise<void> {
    const query = new URLSearchParams({ dataset })
    const response = await fetch(`${API_BASE}/esdl-export?${query}`, { credentials: "include" })
    if (!response.ok) {
        throw new Error(await reasonOf(response))
    }
    downloadBlob(await response.blob(), esdlFileName(dataset, new Date()))
}

/** The name of the downloaded file: the model and the day, for example `Zandweerd_2026-12-17.esdl`. */
export function esdlFileName(dataset: string, day: Date): string {
    const pad = (value: number) => String(value).padStart(2, "0")
    const date = `${day.getFullYear()}-${pad(day.getMonth() + 1)}-${pad(day.getDate())}`
    return `${dataset.replace(/[^A-Za-z0-9_-]/g, "_")}_${date}.esdl`
}

async function reasonOf(response: Response): Promise<string> {
    try {
        const body: unknown = await response.json()
        if (body && typeof body === "object" && "error" in body && typeof body.error === "string") {
            return body.error
        }
    } catch {
        // Not the JSON the export answers with; the status says enough
    }
    return `${response.status} ${response.statusText}`.trim()
}
