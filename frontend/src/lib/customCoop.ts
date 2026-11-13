import { client } from "./client.js"

export class CustomCoop {
    #queue: Promise<unknown> = Promise.resolve()
    #held = false
    readonly #getDataset: () => string

    constructor(getDataset: () => string) {
        this.#getDataset = getDataset
    }

    #inOrder<T>(request: () => Promise<T>): Promise<T> {
        const next = this.#queue.then(request, request)
        this.#queue = next.catch(() => {})
        return next
    }

    async configureCustomCoop(ids: readonly string[]): Promise<string | null> {
        const dataset = this.#getDataset()
        this.#held = true
        const state = await this.#inOrder(() => client.configureCustomCoop(dataset, [...ids]))
        return state?.coopId ?? null
    }

    configureEnergyHub(ids: readonly string[]) {
        const dataset = this.#getDataset()
        this.#held = true
        return this.#inOrder(() => client.configureEnergyHub(dataset, [...ids]))
    }

    removeCustomCoop(): void {
        if (this.#held) {
            this.removeCustomCoopOf(this.#getDataset())
        }
    }

    removeCustomCoopOf(dataset: string): void {
        this.#held = false
        this.#inOrder(() => client.removeCustomCoop(dataset)).catch((error) => {
            console.error("[custom-coop] remove failed", error)
        })
    }
}
