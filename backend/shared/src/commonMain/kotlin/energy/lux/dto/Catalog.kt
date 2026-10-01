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
) {
    /** JS interop */
    val scenariosArray get() = scenarios.toTypedArray()

    /** JS interop */
    val tabsArray get() = tabs.toTypedArray()

    fun toJsonString(): String = encodeDto(serializer())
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

/** The three input kinds the catalog serves (`InputType` on the engine side). */
@JsExport
@Serializable
enum class CatalogInputKind {
    SLIDER,
    CHECKBOX,
    ENUM,
}

/**
 * One row of a catalog group. `kind` decides the widget: `SLIDER` reads `min`/`max`/`step`/`unit`,
 * `ENUM` reads `options` (value = selected index), `CHECKBOX` is 0/1.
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
    val resultsUISelectedChartTypes_Energy: List<String>,
    val resultsUISelectedChartTypes_Economic: List<String>,
    val resultsUISelectedChartTypes_Sustainability: List<String>,
    val activeMapOverlayTypes: List<String>,
    val source: Map<String, String>,
) {
    /** JS interop */
    val energyChartTypesArray get() = resultsUISelectedChartTypes_Energy.toTypedArray()

    /** JS interop */
    val economicChartTypesArray get() = resultsUISelectedChartTypes_Economic.toTypedArray()

    /** JS interop */
    val sustainabilityChartTypesArray get() = resultsUISelectedChartTypes_Sustainability.toTypedArray()

    /** JS interop */
    val activeMapOverlayTypesArray get() = activeMapOverlayTypes.toTypedArray()
}
