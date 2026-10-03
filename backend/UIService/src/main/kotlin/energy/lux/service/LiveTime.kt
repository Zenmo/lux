package energy.lux.service

import java.time.Year
import java.time.ZoneId
import kotlin.math.roundToLong
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Instant
import kotlin.time.toKotlinInstant

/** LUX simulation years start at Jan 1 00:00 Europe/Amsterdam. */
private val SIMULATION_ZONE: ZoneId = ZoneId.of("Europe/Amsterdam")

private const val NANOS_PER_HOUR = 3_600_000_000_000.0

/**
 * Start of the model year, the fixed point every hour offset in the engine is measured from.
 */
internal fun startOfYear(year: Int): Instant =
    Year.of(year).atMonth(1).atDay(1).atStartOfDay(SIMULATION_ZONE).toInstant().toKotlinInstant()

/**
 * The engine's hour offset from the start of the year as a real instant. Nanosecond precision keeps
 * fractional time steps and fractional run starts from drifting.
 */
internal fun instantFromHourOffset(year: Int, hourOffset: Double): Instant =
    startOfYear(year) + (hourOffset * NANOS_PER_HOUR).roundToLong().nanoseconds
