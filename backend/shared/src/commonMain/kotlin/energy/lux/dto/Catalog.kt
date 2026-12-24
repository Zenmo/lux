package energy.lux.dto

import kotlin.js.JsExport
import kotlinx.serialization.Serializable

/**
 * Response body of [energy.lux.endpoints.CatalogEndpoint]: the slider catalogue for one dataset —
 * scenario list, current values and the tab → group → slider layout (`GET /catalog?dataset=...`).
 *
 * A served value is read live from the model, so it is one the engine actually holds. The slider
 * definitions resemble `CustomGcControl` and `CompanyControl` but have some differences.
 *
 * See [energy.lux.endpoints.CatalogEndpoint] and `SimulationSession.getCatalog`.
 */
@JsExport
@Serializable
data class CatalogResponse(
    val scenarioUUID: String? = null,
    val scenarios: List<ScenarioMetaData>,
    val settings: CatalogSettings,
    val tabs: List<CatalogTab>,
    /** Problems the engine ran into while loading the model, which it loaded anyway: codes from [LoadWarnings]. */
    val loadWarnings: List<String> = emptyList(),
    /** The buttons that add and remove the assets a user draws on the map, in the order the screen shows them.
     *  They are not in any group: the screen draws them itself, under the collective sliders. */
    val customGcButtons: List<CatalogSlider> = emptyList(),
) {
    /** JS interop */
    val scenariosArray get() = scenarios.toTypedArray()

    /** JS interop */
    val tabsArray get() = tabs.toTypedArray()

    /** JS interop */
    val loadWarningsArray get() = loadWarnings.toTypedArray()

    /** JS interop */
    val customGcButtonsArray get() = customGcButtons.toTypedArray()

    /** Resolve the localized display name of a scenario UUID from the catalog metadata. */
    fun scenarioNameOf(scenarioUUID: String?, language: String): String? {
        if (scenarioUUID == null) return null
        val metadata = scenarios.find { it.scenarioUUID == scenarioUUID } ?: return null
        return if (language == "en") metadata.scenarioNameEnglish else metadata.scenarioNameDutch
    }

    /** Check whether a scenario UUID exists in the catalog served by the backend. */
    fun isServedScenario(scenarioUUID: String?): Boolean {
        return scenarioUUID != null && scenarios.any { it.scenarioUUID == scenarioUUID }
    }

    fun toJsonString(): String = encodeDto(serializer())
}

/** Codes for problems the engine ran into while loading a model, which it loaded anyway. */
@JsExport
object LoadWarnings {
    /** The building service (BAG) could not be reached, so some buildings may be missing from the model. */
    const val BAG_API_OFFLINE = "BAG_API_OFFLINE"
}

@JsExport
@Serializable
data class CatalogTab(
    val id: String,
    val label: String,
    val groups: List<CatalogGroup>,
) {
    /** JS interop */
    val groupsArray get() = groups.toTypedArray()
}

@JsExport
@Serializable
data class CatalogGroup(
    val id: String,
    val label: String,
    val sliders: List<CatalogSlider>,
) {
    /** JS interop */
    val slidersArray get() = sliders.toTypedArray()
}

/** The input kinds the catalog serves (`InputType` on the engine side). */
@JsExport
@Serializable
enum class CatalogInputKind {
    SLIDER,
    CHECKBOX,
    ENUM,
    BUTTON,
}

/**
 * One row of a catalog group. `kind` decides the widget: `SLIDER` reads `min`/`max`/`step`/`unit`,
 * `ENUM` reads `options` (value = selected index), `CHECKBOX` is 0/1. A `BUTTON` holds no value and only
 * comes in [CatalogResponse.customGcButtons].
 */
@JsExport
@Serializable
data class CatalogSlider(
    val id: String,
    val labelDutch: String,
    val labelEnglish: String,
    val group: String,
    val min: Double,
    val max: Double,
    val step: Double,
    val unit: String? = null,
    val kind: CatalogInputKind,
    val options: List<String> = emptyList(),
    val value: Double,
    val disabled: Boolean = false,
    val disabledReason: String? = null,
    val shown: Boolean = true,
    val infoDutch: String? = null,
    val infoEnglish: String? = null,
    val disabledOptions: List<Int> = emptyList(),
    val optionReason: String? = null,
) {
    /** JS interop */
    val optionsArray get() = options.toTypedArray()

    /** JS interop */
    val disabledOptionsArray get() = disabledOptions.toTypedArray()
}

/**
 * The `settings` block of `GET /catalog`. Time values are read off the live model; the rest off
 * the project's own settings. `source` tags each field's provenance (`model` vs `project`).
 */
@JsExport
@Serializable
data class CatalogSettings(
    val timeStep_h: Double,
    val summerWeekNumber: Int,
    val winterWeekNumber: Int,
    val simDuration_h: Double,
    val isPublicModel: Boolean,
    val source: Map<String, String>,
    /** Some companies of the model keep their data hidden, so totals over a few connections could single them out. */
    val hasHiddenCompanyData: Boolean = false,
)
