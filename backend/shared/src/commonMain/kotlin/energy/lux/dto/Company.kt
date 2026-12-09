package energy.lux.dto

import kotlin.js.JsExport
import kotlinx.serialization.Serializable

/**
 * Per-company screen (`GET|POST /company`).
 *
 * The catalogue is the remake's `UI_company` screen served as data: every control with either a live
 * value (`served: true`) or the reason it cannot be served yet (`served: false` + `reason`). Field names
 * are the ones the Svelte frontend reads; the 20 writable rows are built from their `CompanyInputs`
 * definitions, the rest is layout in `CompanyMapper`.
 *
 * See [energy.lux.endpoints.CompanyGetEndpoint] / [energy.lux.endpoints.CompanyPostEndpoint] and
 * `SimulationSession.getCompany` / `updateCompany`.
 */
@JsExport
@Serializable
data class CompanyResponse(
    val id: String,
    val type: String,
    val active: Boolean,
    val address: String? = null,
    val owner: String? = null,
    val physicalCapacity_kW: Double = 0.0,
    val contractedDelivery_kW: Double = 0.0,
    val contractedFeedin_kW: Double = 0.0,
    val ownedConnections: List<CompanyOwnedConnection> = emptyList(),
    val groups: List<CompanyControlGroup> = emptyList(),
    val coverage: CompanyControlCoverage = CompanyControlCoverage(),
) {
    /** JS interop */
    val ownedConnectionsArray get() = ownedConnections.toTypedArray()

    /** JS interop */
    val groupsArray get() = groups.toTypedArray()

    fun toJsonString(): String = encodeDto(serializer())
}

/**
 * One row of the `cb_selectGC` owner-connection picker: the owner's other UTILITY connections in the
 * source's own order and display form (`"Aansluiting i: <adres>"`).
 *
 * Built by [energy.lux.mapper.CompanyMapper] (ported from the source's `f_setComboBoxOwnedGC`); served
 * by [energy.lux.endpoints.CompanyGetEndpoint]. `selected` marks the connection this catalogue was built
 * for. Empty when the connection has no owner (production/battery slider GCs) — which is what disables
 * the combo on screen. The name keeps the source's own "owned GC" term on purpose.
 */
@JsExport
@Serializable
data class CompanyOwnedConnection(
    val id: String,
    val label: String,
    val selected: Boolean = false,
)

/**
 * One named stack of controls, as the AnyLogic screen groups them (`identity`, `scenario`, `grid`,
 * `electricity`, `heat`, `mobility`, `tripconfig`, `run`).
 *
 * Built by [energy.lux.mapper.CompanyMapper]; served by [energy.lux.endpoints.CompanyGetEndpoint]. The
 * Svelte portal reads the groups in its own order, so a group id the frontend does not know still
 * renders instead of silently disappearing.
 */
@JsExport
@Serializable
data class CompanyControlGroup(
    val id: String,
    val label: String,
    val controls: List<CompanyControl> = emptyList(),
) {
    /** JS interop */
    val controlsArray get() = controls.toTypedArray()
}

/**
 * Live/blocked counters over the screen's controls. `total` is the denominator the port audits against
 * (`CompanyMapper.TOTAL_CONTROLS`); `emitted` must equal it — a mismatch is a bug, and it is visible.
 *
 * Built by [energy.lux.mapper.CompanyMapper]; served by [energy.lux.endpoints.CompanyGetEndpoint].
 */
@JsExport
@Serializable
data class CompanyControlCoverage(
    val total: Int = 42,
    val emitted: Int = 0,
    val live: Int = 0,
    val blocked: Int = 0,
)

/**
 * One row of the catalogue. `kind` is one of `slider|checkbox|radio|combo|button|editbox|composite`
 * (the AnyLogic control kinds; `composite` is a hand-drawn control with its own click code).
 *
 * Numeric `value` holds every kind's knob position: slider positions as doubles, checkbox/radio/
 * composite states as 0/1, the weekly-distance editbox as double or null when nothing was configured.
 */
@JsExport
@Serializable
data class CompanyControl(
    val id: String,
    val kind: String,
    val labelDutch: String,
    val labelEnglish: String,
    val served: Boolean,
    val reason: String? = null,
    val unit: String? = null,
    val min: Double? = null,
    val max: Double? = null,
    val step: Double? = null,
    val value: Double? = null,
    val options: List<String> = emptyList(),
    /** Option indices this control cannot apply, even though the control itself is wired. */
    val disabledOptions: List<Int> = emptyList(),
    /** Why those options are refused. */
    val optionReason: String? = null,
    /**
     * The control is shown, but this connection can not change it: it is on one of the [disabledOptions], which
     * the engine can not build again (a company loaded with "Custom" heating).
     */
    val disabled: Boolean = false,
    /** Why [disabled]. */
    val disabledReason: String? = null,
    /** The ⓘ text of each option, in the order of [options]. */
    val optionInfoDutch: List<String> = emptyList(),
    /** [optionInfoDutch] in English. */
    val optionInfoEnglish: List<String> = emptyList(),
    /** The ⓘ text of this control. */
    val infoDutch: String? = null,
    /** [infoDutch] in English. */
    val infoEnglish: String? = null,
    /** Whether a vehicle slider's range came from the project's scenario record or the live fleet. */
    val boundsSource: String? = null,
    /** Does this connection have a per-company scenario record at all? (scenario radio only) */
    val scenarioTracked: Boolean? = null,
    /** Which vehicle class an "open the configurator" button belongs to. */
    val vehicleType: String? = null,
    /** How many vehicles of that class the connection owns. */
    val vehicleCount: Int? = null,
    /** The stored week grid for that class, or null when none was configured. */
    val stored: StoredTripConfig? = null,
) {
    /** JS interop */
    val optionsArray get() = options.toTypedArray()

    /** JS interop */
    val disabledOptionsArray get() = disabledOptions.toTypedArray()

    /** JS interop */
    val optionInfosDutchArray get() = optionInfoDutch.toTypedArray()

    /** JS interop */
    val optionInfosEnglishArray get() = optionInfoEnglish.toTypedArray()
}

/** One saved trip configuration, as the server hands it back for the dialog to re-render. */
@JsExport
@Serializable
data class StoredTripConfig(
    val matrix: List<List<Boolean>> = emptyList(),
    val weeklyTravelDistance_km: Double = 0.0,
    val dailyDistinctionEnabled: Boolean = false,
    val activeDays: List<String> = emptyList(),
) {
    /** JS interop */
    val matrixArray get() = matrix.map { it.toTypedArray() }.toTypedArray()

    /** JS interop */
    val activeDaysArray get() = activeDays.toTypedArray()
}

/**
 * Request body of `POST /company`: ONE change to connection [id]. Either a control ([inputId] with its
 * [value]) or a trip configuration, never both.
 */
@JsExport
@Serializable
data class CompanyRequest(
    val id: String? = null,
    val inputId: String? = null,
    val value: Double? = null,
    val tripConfig: TripConfigRequest? = null,
) {
    fun toJsonString(): String = encodeDto(serializer())
}

/**
 * The trip configurator's own write. Either `{reset: true}` (every vehicle back on its original trip
 * tracker) or a full grid for one vehicle class.
 */
@JsExport
@Serializable
data class TripConfigRequest(
    val vehicleType: String? = null,
    val matrix: List<List<Boolean>>? = null,
    val weeklyTravelDistance_km: Double? = null,
    val dailyDistinction: Boolean? = null,
    val activeDays: List<String>? = null,
    val reset: Boolean? = null,
)

/** What one trip-configurator write did. */
@JsExport
@Serializable
data class TripConfigResult(
    val action: String,
    val vehicleType: String? = null,
    val vehiclesChanged: Int = 0,
    val weeklyTravelDistance_km: Double? = null,
)

/**
 * Response body of `POST /company`: the re-read catalogue, and what a trip change did. There are no
 * results, because there is no rapid run.
 */
@JsExport
@Serializable
data class CompanyUpdateResponse(
    val company: CompanyResponse,
    val appliedTripConfig: TripConfigResult? = null,
) {
    fun toJsonString(): String = encodeDto(serializer())
}
