package energy.lux.dto

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class LiveDataSerializationTest {

    @Test
    fun scopeLabelsOnTheWire() {
        assertEquals("""{"kind":"model"}""", dtoJson.encodeToString(LiveDataScope.serializer(), LiveDataScope.Model()))
        assertEquals("""{"kind":"gc","gridConnectionId":"SF1"}""", dtoJson.encodeToString(LiveDataScope.serializer(), LiveDataScope.GridConnectionScope("SF1")))
        assertEquals("""{"kind":"coop","coopId":"hub-1"}""", dtoJson.encodeToString(LiveDataScope.serializer(), LiveDataScope.CoopScope("hub-1")))
        assertEquals("""{"kind":"node","gridNodeId":"SF-TR1"}""", dtoJson.encodeToString(LiveDataScope.serializer(), LiveDataScope.GridNodeScope("SF-TR1")))
    }

    @Test
    fun scopeRoundTrips() {
        val scopes: List<LiveDataScope> = listOf(
            LiveDataScope.Model(),
            LiveDataScope.GridConnectionScope("SF1"),
            LiveDataScope.CoopScope("hub-1"),
            LiveDataScope.GridNodeScope("SF-TR1"),
        )
        for (scope in scopes) {
            val decoded = dtoJson.decodeFromString(LiveDataScope.serializer(), dtoJson.encodeToString(LiveDataScope.serializer(), scope))
            assertEquals(scope, decoded)
        }
    }

    @Test
    fun eventRoundTrips() {
        val event = LiveDataEvent(
            scope = LiveDataScope.Model(),
            timeStamp = Instant.parse("2023-01-01T00:15:00Z"),
            timeStep = 15.minutes,
            timeSeries = listOf(
                LiveTimeSeries(listOf(1.0, 2.0), TimeSeriesMeta.CarrierMeta(Direction.DELIVERY, listOf(EnergyCarrier.ELECTRICITY))),
                LiveTimeSeries(listOf(3.0), TimeSeriesMeta.AssetFlowMeta(listOf(AssetFlowCategory.pvProductionElectric_kW))),
            ),
        )
        val decoded = dtoJson.decodeFromString(LiveDataEvent.serializer(), dtoJson.encodeToString(LiveDataEvent.serializer(), event))
        assertEquals(event, decoded)
    }

    @Test
    fun requestRoundTrips() {
        val request = LiveDataRequest(
            scope = LiveDataScope.Model(),
            carrierSeries = LiveDataRequest.CarrierSeries(
                directions = setOf(Direction.DELIVERY),
                energyCarriers = setOf(EnergyCarrier.ELECTRICITY),
                splitOrSum = SplitOrSum.SPLIT,
            ),
            assetFlowSeries = LiveDataRequest.AssetFlowSeries(
                assetFlowCategories = setOf(AssetFlowCategory.pvProductionElectric_kW),
                splitOrSum = SplitOrSum.SUM,
            ),
            lookBackDuration = 3.days,
        )
        val decoded = dtoJson.decodeFromString(LiveDataRequest.serializer(), dtoJson.encodeToString(LiveDataRequest.serializer(), request))
        assertEquals(request, decoded)
    }

    @Test
    fun requestDefaults() {
        val request = LiveDataRequest(
            LiveDataScope.Model(),
            carrierSeries = LiveDataRequest.CarrierSeries(),
        )
        assertEquals(Direction.entries.toSet(), request.carrierSeries?.directions)
        assertEquals(EnergyCarrier.entries.toSet(), request.carrierSeries?.energyCarriers)
        assertEquals(null, request.assetFlowSeries)
        assertEquals(7.days, request.lookBackDuration)
    }
}
