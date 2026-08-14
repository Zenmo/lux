package energy.lux.dto

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.serialization.json.Json

class RapidRunResultSerializationTest {

    @Test
    fun defaultResultRoundTrips() {
        val original = DefaultRapidRunResult(
            totalEnergyConsumed_MWh = 12.5,
            totalEnergyProduced_MWh = 8.25,
        )
        val encoded = Json.encodeToString(DefaultRapidRunResult.serializer(), original)
        val decoded = Json.decodeFromString(DefaultRapidRunResult.serializer(), encoded)
        assertEquals(original, decoded)
    }
}
