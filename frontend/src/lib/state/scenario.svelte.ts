import type { LabelKey } from "../i18n/labels"

/** Read-only view of the scenario state exposed to components. */
export type ScenarioView = Readonly<
    Pick<
        ScenarioState,
        | "scenarioUUID"
        | "stagedScenario"
        | "loadingScenario"
        | "savingScenario"
        | "scenarioSaved"
        | "saveScenarioError"
    >
>

/**
 * Hold the active scenario selection, staged scenario transition, and scenario save state.
 */
export class ScenarioState {
    /** Identify the scenario currently applied in the backend session, or null when in Custom state. */
    #scenarioUUID = $state<string | null>(null)
    /** Hold the Custom sentinel or a scenario UUID while a scenario pick is being applied. */
    #stagedScenario = $state<string | null>(null)
    /** Indicate that a scenario preset is currently replacing the model on the backend. */
    #loadingScenario = $state<boolean>(false)
    /** Indicate that a scenario save request is currently in flight. */
    #savingScenario = $state<boolean>(false)
    /** Indicate whether the last save request stored the scenario. */
    #scenarioSaved = $state<boolean>(false)
    /** Store the localization key of the last scenario save failure, if any. */
    #saveScenarioError = $state<LabelKey | null>(null)

    constructor(scenarioUUID: string | null = null) {
        this.#scenarioUUID = scenarioUUID
    }

    get scenarioUUID(): string | null {
        return this.#scenarioUUID
    }

    get stagedScenario(): string | null {
        return this.#stagedScenario
    }

    get loadingScenario(): boolean {
        return this.#loadingScenario
    }

    get savingScenario(): boolean {
        return this.#savingScenario
    }

    get scenarioSaved(): boolean {
        return this.#scenarioSaved
    }

    get saveScenarioError(): LabelKey | null {
        return this.#saveScenarioError
    }

    /** Synchronize the active scenario UUID from a catalog, standings, or results response. */
    applyScenarioState = (source: { scenarioUUID?: string | null }): void => {
        this.#scenarioUUID = source.scenarioUUID ?? null
    }

    setStagedScenario = (scenarioUUID: string | null): void => {
        this.#stagedScenario = scenarioUUID
    }

    setLoadingScenario = (loading: boolean): void => {
        this.#loadingScenario = loading
    }

    setSavingScenario = (saving: boolean): void => {
        this.#savingScenario = saving
    }

    setScenarioSaved = (saved: boolean): void => {
        this.#scenarioSaved = saved
    }

    setSaveError = (errorKey: LabelKey | null): void => {
        this.#saveScenarioError = errorKey
    }
}
