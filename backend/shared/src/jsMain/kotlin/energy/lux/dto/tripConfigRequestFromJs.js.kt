package energy.lux.dto

import kotlin.js.JsExport

/**
 * Options for [createTripConfigRequest]. `matrix` is a plain JavaScript array of 7 rows of 24 booleans;
 * `activeDays` is a plain JavaScript array of day names.
 */
@JsExport
external interface TripConfigRequestOptions {
    val vehicleType: String?
    val matrix: dynamic
    val weeklyTravelDistance_km: Double?
    val dailyDistinction: Boolean?
    val activeDays: dynamic
    val reset: Boolean?
}

/** Helper function because plain JavaScript arrays do not cross the boundary as `List`s. */
@JsExport
fun createTripConfigRequest(options: TripConfigRequestOptions): TripConfigRequest {
    val matrix = if (options.matrix == null) {
        null
    } else {
        val rows = options.matrix as Array<dynamic>
        rows.map { row ->
            val cells = row as Array<dynamic>
            cells.map { cell -> cell as Boolean }
        }
    }
    val activeDays = if (options.activeDays == null) {
        null
    } else {
        val days = options.activeDays as Array<dynamic>
        days.map { day -> day as String }
    }
    return TripConfigRequest(
        vehicleType = options.vehicleType,
        matrix = matrix,
        weeklyTravelDistance_km = options.weeklyTravelDistance_km,
        dailyDistinction = options.dailyDistinction,
        activeDays = activeDays,
        reset = options.reset,
    )
}
