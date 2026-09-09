package energy.lux.dto

import kotlin.js.JsExport

/**
 * Build a [CapacitySharingRequest] from a plain JavaScript object, for
 * [energy.lux.client.LuxClient.createCapacitySharingContract].
 */
@JsExport
fun capacitySharingRequestFromJs(o: dynamic): CapacitySharingRequest {
    if (o == null) {
        throw Exception("capacitySharingRequestFromJs argument is null")
    }

    val defaults = CapacitySharingRequest()

    return CapacitySharingRequest(
        action = o.action as? String ?: defaults.action,
        receivingId = o.receivingId as? String,
        sendingId = o.sendingId as? String,
        deliveryOrFeedin = (o.deliveryOrFeedin as? Number)?.toInt() ?: defaults.deliveryOrFeedin,
        weekendDistinction = o.weekendDistinction as? Boolean ?: defaults.weekendDistinction,
        weekStart_h = (o.weekStart_h as? Number)?.toInt() ?: defaults.weekStart_h,
        weekEnd_h = (o.weekEnd_h as? Number)?.toInt() ?: defaults.weekEnd_h,
        weekCapacity_kW = (o.weekCapacity_kW as? Number)?.toInt() ?: defaults.weekCapacity_kW,
        weekendStart_h = (o.weekendStart_h as? Number)?.toInt() ?: defaults.weekendStart_h,
        weekendEnd_h = (o.weekendEnd_h as? Number)?.toInt() ?: defaults.weekendEnd_h,
        weekendCapacity_kW = (o.weekendCapacity_kW as? Number)?.toInt() ?: defaults.weekendCapacity_kW,
    )
}
