package energy.lux.dto

import kotlin.js.JsExport
import kotlinx.serialization.Serializable

/**
 * The energy-hub configurator's state (`GET|POST /capacity-sharing`).
 *
 * This carries the `gr_nfatoSettings` control metadata, the contracts this session created, and the
 * engine's own "any contract at all?" flag. Field names match the legacy document, so the Svelte
 * frontend reads both shapes with one reader.
 *
 * One deliberate split: the old `default` key held two types (a boolean for the checkbox, a number
 * for the radio and the sliders). It now travels as [defaultBoolean] / [defaultNumeric]. One key
 * with two types is exactly the weak typing this migration removes.
 *
 * See [energy.lux.endpoints.CapacitySharingGetEndpoint],
 * [energy.lux.endpoints.CapacitySharingPostEndpoint] and `SimulationSession.getCapacitySharing`.
 */
@JsExport
@Serializable
data class CapacitySharingState(
    val controls: List<CapacitySharingControl> = emptyList(),
    val receivingPrompt: String = "",
    val contracts: List<CapacitySharingContract> = emptyList(),
    val hasContracts: Boolean = false,
    val flows: List<CapacitySharingFlowPair> = emptyList(),
) {
    /** JS interop */
    val controlsArray get() = controls.toTypedArray()

    /** JS interop */
    val contractsArray get() = contracts.toTypedArray()

    /** JS interop */
    val flowsArray get() = flows.toTypedArray()

    fun toJsonString(): String = encodeDto(serializer())
}

/**
 * One row of the `gr_nfatoSettings` control metadata. The rows run in the source's own top-to-bottom,
 * left-to-right order.
 *
 * Sliders and the radio carry [defaultNumeric] (the source's DefaultValueCodes). The checkbox carries
 * [defaultBoolean] instead. Only sliders carry ranges and a unit. Only the radio carries [options].
 */
@JsExport
@Serializable
data class CapacitySharingControl(
    val id: String,
    val kind: String,
    /** Which column of the modal the control belongs to: `week`, `weekend` or `none`. */
    val column: String,
    /** The Dutch label, copied word-for-word from the source — provenance for the frontend's own string table, not the shipped word. */
    val sourceLabel: String? = null,
    val min: Double? = null,
    val max: Double? = null,
    val step: Double? = null,
    val defaultNumeric: Double? = null,
    val defaultBoolean: Boolean? = null,
    val unit: String? = null,
    val options: List<String> = emptyList(),
) {
    /** JS interop */
    val optionsArray get() = options.toTypedArray()
}

/**
 * One contract this session created: who receives, who sends, and in which direction. The two 24-hour
 * profiles are the capacities as the receiving side sees them. `mode` is the direction radio's display
 * text (`Afname` / `Teruglevering` / `Beide`).
 */
@JsExport
@Serializable
data class CapacitySharingContract(
    val receivingId: String,
    val sendingId: String,
    val deliveryOrFeedin: Int,
    val mode: String,
    val weekendDistinction: Boolean,
    val weekCapacities_kW: List<Double> = emptyList(),
    val weekendCapacities_kW: List<Double> = emptyList(),
) {
    /** JS interop */
    val weekCapacitiesKwArray get() = weekCapacities_kW.toTypedArray()

    /** JS interop */
    val weekendCapacitiesKwArray get() = weekendCapacities_kW.toTypedArray()
}

/**
 * What one connection's capacity looks like before and after sharing. `defaultContracted*` is the
 * connection's own capacity. `contracted*` is what the engine now sees, shared capacity included.
 * The difference is exactly what the contract moved.
 */
@JsExport
@Serializable
data class CapacityPicture(
    val id: String?,
    val ownerID: String? = null,
    val defaultContractedDelivery_kW: Double = 0.0,
    val defaultContractedFeedin_kW: Double = 0.0,
    val contractedDelivery_kW: Double = 0.0,
    val contractedFeedin_kW: Double = 0.0,
    val currentSharedDelivery_kW: Double = 0.0,
    val currentSharedFeedin_kW: Double = 0.0,
    val hasContract: Boolean = false,
    val sharedDeliveryWeek_kW: List<Double> = emptyList(),
    val sharedDeliveryWeekend_kW: List<Double> = emptyList(),
    val sharedFeedinWeek_kW: List<Double> = emptyList(),
    val sharedFeedinWeekend_kW: List<Double> = emptyList(),
) {
    /** JS interop */
    val sharedDeliveryWeekKwArray get() = sharedDeliveryWeek_kW.toTypedArray()

    /** JS interop */
    val sharedDeliveryWeekendKwArray get() = sharedDeliveryWeekend_kW.toTypedArray()

    /** JS interop */
    val sharedFeedinWeekKwArray get() = sharedFeedinWeek_kW.toTypedArray()

    /** JS interop */
    val sharedFeedinWeekendKwArray get() = sharedFeedinWeekend_kW.toTypedArray()
}

/** The capacity pictures of one contract's two parties. */
@JsExport
@Serializable
data class CapacitySharingFlowPair(
    val receiving: CapacityPicture,
    val sending: CapacityPicture,
)

/**
 * Request body of `POST /capacity-sharing`: the hub configurator's ONE mutating action.
 *
 * `action` is `create` or `clear`. A missing action means `create`, as before. `create` checks the
 * form fields, creates a contract, and runs one rapid run. `clear` removes every contract. The slider
 * fields carry the source's defaults, so a bare `{action:"create", receivingId, sendingId}` still builds.
 */
@JsExport
@Serializable
data class CapacitySharingRequest(
    val action: String = "create",
    val receivingId: String? = null,
    val sendingId: String? = null,
    /** Constant is defined in [energy.lux.uiservices.capacitysharing.CapacitySharingEffects] */
    val deliveryOrFeedin: Int = 2,
    val weekendDistinction: Boolean = false,
    val weekStart_h: Int = 8,
    val weekEnd_h: Int = 20,
    val weekCapacity_kW: Int = 100,
    val weekendStart_h: Int = 8,
    val weekendEnd_h: Int = 20,
    val weekendCapacity_kW: Int = 100,
) {
    fun toJsonString(): String = encodeDto(serializer())
}

/**
 * A rejected request, in the engine's own words. `kind` is `guard` when a connection is missing or
 * picked twice (the source itself throws here) or `capacity` when the check fails (which used to pop
 * up an error screen).
 *
 * For a refusal the screen knows, `reason` says which one it is, and `sender` and `requested_kW` carry
 * the values its sentence names, so the screen can write that sentence in the chosen language.
 */
@JsExport
@Serializable
data class CapacitySharingRefusal(
    val kind: String? = null,
    val error: String? = null,
    /** Which known refusal this is, from [CapacitySharingRefusalReason]; null for any other. */
    val reason: String? = null,
    /** The owner of the connection that would give the capacity. */
    val sender: String? = null,
    /** The most capacity the contract would ask of the sender in any hour. */
    val requested_kW: Double? = null,
) {
    fun toJsonString(): String = encodeDto(serializer())
}

/** The refusals the screen can write in the chosen language; see [CapacitySharingRefusal.reason]. */
@JsExport
object CapacitySharingRefusalReason {
    /** Two different connections have to be picked. */
    const val PICK_TWO = "pickTwo"

    /** The sender has too little delivery capacity, with only delivery shared. */
    const val CAPACITY_SHARING_DELIVERY = "capacitySharingDelivery"

    /** The sender has too little delivery capacity, with delivery and feed-in shared. */
    const val NON_FIRM_ATO_DELIVERY = "nonFirmAtoDelivery"

    /** The sender has too little feed-in capacity. */
    const val NON_FIRM_ATO_FEEDIN = "nonFirmAtoFeedin"
}

/**
 * Response body of `POST /capacity-sharing` on success: the refreshed state, the contract that was
 * just created (null for `clear`), and the fresh bulk results.
 */
@JsExport
@Serializable
data class CapacitySharingMutation(
    val state: CapacitySharingState = CapacitySharingState(),
    val contract: CapacitySharingContract? = null,
    val results: ResultsData = ResultsData(),
) {
    fun toJsonString(): String = encodeDto(serializer())
}

/**
 * What [energy.lux.client.LuxClient]'s capacity-sharing POST methods return.
 *
 * Read `ok` first. On success this carries the updated state. When the engine rejects the request it
 * carries the rejection instead, so the caller can show the engine's own sentence without catching an
 * exception.
 */
@JsExport
@Serializable
data class CapacitySharingPostResponse(
    val ok: Boolean,
    val status: Int,
    val kind: String? = null,
    val error: String? = null,
    /** See [CapacitySharingRefusal.reason]. */
    val reason: String? = null,
    /** See [CapacitySharingRefusal.sender]. */
    val sender: String? = null,
    /** See [CapacitySharingRefusal.requested_kW]. */
    val requested_kW: Double? = null,
    val state: CapacitySharingState? = null,
    val contract: CapacitySharingContract? = null,
    val results: ResultsData? = null,
) {
    fun toJsonString(): String = encodeDto(serializer())
}
