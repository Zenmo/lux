import type { CatalogResponse } from "lux-shared"
import type { LabelKey } from "../i18n/labels"
import { langState } from "../i18n/lang.svelte"

/** Sentinel entry used in the unrun edit set when a scenario preset is picked. */
export const SCENARIO_EDIT = "(scenario)"

/**
 * Hold the active scenario selection, staged scenario transition, and scenario save state.
 */
export class ScenarioState {
    /** Identify the scenario currently applied in the backend session, or null when in Custom state. */
    scenarioUUID = $state<string | null>(null)
    /** Hold the Custom sentinel or a scenario UUID while a scenario pick is being applied. */
    stagedScenario = $state<string | null>(null)
    /** Indicate that a scenario preset is currently replacing the model on the backend. */
    loadingScenario = $state<boolean>(false)
    /** Indicate that a scenario save request is currently in flight. */
    savingScenario = $state<boolean>(false)
    /** Store the localization key of the last scenario to save failure, if any. */
    saveScenarioError = $state<LabelKey | null>(null)

    /** Synchronize the active scenario UUID from a catalog, standings, or results response. */
    applyScenarioState = (source: { scenarioUUID?: string | null }): void => {
        this.scenarioUUID = source.scenarioUUID ?? null
    }

    /** Resolve the localized display name of a scenario UUID from the catalog metadata. */
    scenarioNameOf = (
        scenarioUUID: string | null,
        fromCatalog: CatalogResponse | null,
    ): string | null => {
        if (!scenarioUUID) {
            return null
        }
        const metadata = fromCatalog?.scenariosArray.find(
            (scenario) => scenario.scenarioUUID === scenarioUUID,
        )
        if (!metadata) {
            return null
        }
        return langState.current === "en"
            ? metadata.scenarioNameEnglish
            : metadata.scenarioNameDutch
    }

    /** Check whether a scenario UUID exists in the catalog served by the backend. */
    isServedScenario = (
        scenarioUUID: string | null,
        catalog: CatalogResponse | null,
    ): boolean => {
        return !!catalog?.scenariosArray.some(
            (scenario) => scenario.scenarioUUID === scenarioUUID,
        )
    }

    /** Clear any displayed scenario save error. */
    clearSaveError = (): void => {
        this.saveScenarioError = null
    }
}