package energy.lux.dto

import kotlin.js.JsExport

/**
 * Options for [createCapacitySharingRequest]. Every field is optional; a missing one keeps the DTO's own
 * default, so a bare `{action:"create", receivingId, sendingId}` still builds.
 */
@JsExport
external interface CapacitySharingRequestOptions {
    val action: String?
    val receivingId: String?
    val sendingId: String?
    val deliveryOrFeedin: Int?
    val weekendDistinction: Boolean?
    val weekStart_h: Int?
    val weekEnd_h: Int?
    val weekCapacity_kW: Int?
    val weekendStart_h: Int?
    val weekendEnd_h: Int?
    val weekendCapacity_kW: Int?
}

/** Helper function because JavaScript does not have named arguments. */
@JsExport
fun createCapacitySharingRequest(
    options: CapacitySharingRequestOptions,
): CapacitySharingRequest {
    val defaults = CapacitySharingRequest()
    return CapacitySharingRequest(
        action = options.action ?: defaults.action,
        receivingId = options.receivingId,
        sendingId = options.sendingId,
        deliveryOrFeedin = options.deliveryOrFeedin ?: defaults.deliveryOrFeedin,
        weekendDistinction = options.weekendDistinction ?: defaults.weekendDistinction,
        weekStart_h = options.weekStart_h ?: defaults.weekStart_h,
        weekEnd_h = options.weekEnd_h ?: defaults.weekEnd_h,
        weekCapacity_kW = options.weekCapacity_kW ?: defaults.weekCapacity_kW,
        weekendStart_h = options.weekendStart_h ?: defaults.weekendStart_h,
        weekendEnd_h = options.weekendEnd_h ?: defaults.weekendEnd_h,
        weekendCapacity_kW = options.weekendCapacity_kW ?: defaults.weekendCapacity_kW,
    )
}
