package energy.lux.dto

import kotlin.js.JsExport

/**
 * Options for [createTripConfigRequest]. `matrix` is a plain JavaScript array of 7 rows of 24 booleans;
 * `activeDays` is a plain JavaScript array of day names.
 */
@JsExport
external interface TripConfigRequestOptions {
    val vehicleType: String?
    val matrix: Array<Array<Boolean>>?
    val weeklyTravelDistance_km: Double?
    val dailyDistinction: Boolean?
    val activeDays: Array<String>?
    val reset: Boolean?
}

/** Helper function because plain JavaScript arrays do not cross the boundary as `List`s. */
@JsExport
fun createTripConfigRequest(options: TripConfigRequestOptions): TripConfigRequest =
    TripConfigRequest(
        vehicleType = options.vehicleType,
        matrix = options.matrix?.map { it.toList() },
        weeklyTravelDistance_km = options.weeklyTravelDistance_km,
        dailyDistinction = options.dailyDistinction,
        activeDays = options.activeDays?.toList(),
        reset = options.reset,
    )
