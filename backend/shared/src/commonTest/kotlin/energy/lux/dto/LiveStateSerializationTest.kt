package energy.lux.dto

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Instant

/**
 * The live-state wire contract: `Instant`/`Duration` ride as ISO-8601 strings
 * ("2026-01-01T00:00:00Z", "PT15M") via kotlinx-serialization's built-in serializers — the
 * shape the frontend will read off the stream, pinned here so it cannot drift silently.
 */
class LiveStateSerializationTest {

    @Test
    fun instantAndDurationRideAsIsoStrings() {
        val state = LiveState(
            running = true,
            secondsPerSimulatedDay = 0.5,
            timestamp = Instant.parse("2026-01-01T03:45:00Z"),
            timeStep = Duration.parseIsoString("PT15M"),
            loopCount = 2,
            subscriberCount = 3,
            error = null,
        )

        val encoded = dtoJson.encodeToString(LiveState.serializer(), state)

        assertTrue(encoded.contains("\"timestamp\":\"2026-01-01T03:45:00Z\""), encoded)
        assertTrue(encoded.contains("\"timeStep\":\"PT15M\""), encoded)
        assertTrue(encoded.contains("\"running\":true"), encoded)
        assertEquals(state, dtoJson.decodeFromString(LiveState.serializer(), encoded))
    }

    @Test
    fun anUnloadedSessionCarriesNulls() {
        val encoded = dtoJson.encodeToString(LiveState.serializer(), LiveState())

        assertTrue(encoded.contains("\"running\":false"), encoded)
        // dtoJson's encodeDefaults puts every absent block on the wire as an explicit null,
        // the same convention ResultsData follows, so a client never has to guess absence.
        assertTrue(encoded.contains("\"timestamp\":null"), encoded)
        assertTrue(encoded.contains("\"timeStep\":null"), encoded)
        assertTrue(encoded.contains("\"error\":null"), encoded)
    }
}
