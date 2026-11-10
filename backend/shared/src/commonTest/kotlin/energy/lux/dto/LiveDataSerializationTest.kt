package energy.lux.dto

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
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
        assertEquals(
            """{"kind":"gcs","gridConnectionIds":["A","B"]}""",
            dtoJson.encodeToString(LiveDataScope.serializer(), LiveDataScope.GridConnectionsScope(listOf("A", "B"))),
        )
    }

    @Test
    fun scopeRoundTrips() {
        val scopes: List<LiveDataScope> = listOf(
            LiveDataScope.Model(),
            LiveDataScope.GridConnectionScope("SF1"),
            LiveDataScope.CoopScope("hub-1"),
            LiveDataScope.GridNodeScope("SF-TR1"),
            LiveDataScope.GridConnectionsScope(listOf("A", "B")),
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
                LiveTimeSeries(listOf(1.0, 2.0), TimeSeriesMeta.CarrierMeta(Direction.NET_LOAD, listOf(EnergyCarrier.ELECTRICITY))),
                LiveTimeSeries(listOf(3.0), TimeSeriesMeta.AssetFlowMeta(listOf(AssetFlowCategory.pvProductionElectric_kW))),
                LiveTimeSeries(
                    listOf(4.0),
                    TimeSeriesMeta.GridConnectionMeta(
                        "A", "Batterij (energiehub)", "Battery (energy hub)", Direction.CONSUMPTION, listOf(EnergyCarrier.ELECTRICITY),
                    ),
                ),
            ),
        )
        val decoded = dtoJson.decodeFromString(LiveDataEvent.serializer(), dtoJson.encodeToString(LiveDataEvent.serializer(), event))
        assertEquals(event, decoded)
    }

    @Test
    fun aSideTotalAddsUpTheSeriesOfThatSide() {
        val event = LiveDataEvent(
            scope = LiveDataScope.Model(),
            timeStamp = Instant.parse("2023-01-01T00:15:00Z"),
            timeStep = 15.minutes,
            timeSeries = listOf(
                LiveTimeSeries(listOf(1.0, 2.0), TimeSeriesMeta.AssetFlowMeta(listOf(AssetFlowCategory.fixedConsumptionElectric_kW))),
                LiveTimeSeries(listOf(3.0, 4.0), TimeSeriesMeta.AssetFlowMeta(listOf(AssetFlowCategory.evChargingPower_kW))),
                LiveTimeSeries(listOf(5.0, 6.0), TimeSeriesMeta.AssetFlowMeta(listOf(AssetFlowCategory.pvProductionElectric_kW))),
                LiveTimeSeries(listOf(7.0, 8.0), TimeSeriesMeta.CarrierMeta(Direction.CONSUMPTION, listOf(EnergyCarrier.METHANE))),
                LiveTimeSeries(listOf(-9.0, 9.0), TimeSeriesMeta.CarrierMeta(Direction.NET_LOAD, listOf(EnergyCarrier.ELECTRICITY))),
            ),
        )

        assertEquals(listOf(11.0, 14.0), event.sideTotal_kW(AssetFlowSide.CONSUMPTION).toList())
        assertEquals(listOf(5.0, 6.0), event.sideTotal_kW(AssetFlowSide.PRODUCTION).toList())
    }

    @Test
    fun requestRoundTrips() {
        val request = LiveDataRequest(
            scope = LiveDataScope.CoopScope("coop"),
            carrierSeries = LiveDataRequest.CarrierSeries(
                directions = setOf(Direction.NET_LOAD),
                energyCarriers = setOf(EnergyCarrier.ELECTRICITY),
                splitOrSum = SplitOrSum.SPLIT,
                perGridConnection = true,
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

    @Test
    fun aSeriesPerConnectionNeedsAGroup() {
        assertFailsWith<IllegalArgumentException> {
            LiveDataRequest(LiveDataScope.Model(), carrierSeries = LiveDataRequest.CarrierSeries(perGridConnection = true))
        }
    }

    @Test
    fun aDecodedSeriesPerConnectionNeedsAGroup() {
        assertFailsWith<IllegalArgumentException> {
            dtoJson.decodeFromString(LiveDataRequest.serializer(), """{"scope":{"kind":"model"},"carrierSeries":{"perGridConnection":true}}""")
        }
    }
}
