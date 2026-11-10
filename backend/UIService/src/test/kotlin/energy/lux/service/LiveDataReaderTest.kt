package energy.lux.service

import com.anylogic.engine.analysis.DataSet
import energy.lux.dto.AssetFlowCategory
import energy.lux.dto.Direction
import energy.lux.dto.EnergyCarrier
import energy.lux.dto.LiveDataRequest
import energy.lux.dto.LiveDataScope
import energy.lux.dto.SplitOrSum
import energy.lux.dto.TimeSeriesMeta
import energy.lux.engine.EnergyModel
import energy.lux.engine.dataclasses.J_TimeParameters
import energy.lux.engine.optionlists.OL_AssetFlowCategories
import energy.lux.engine.optionlists.OL_EnergyCarriers
import energy.lux.uiservices.charts.GroupMembers
import kotlin.time.Instant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LiveDataReaderTest {
    private val timeParameters = J_TimeParameters(0.25, 2023, 0.0, 8760.0, 18, 49)
    private val janFirst = Instant.parse("2022-12-31T23:00:00Z")

    @Test
    fun enumsMatchTheEngineLiterals() {
        assertEquals(
            OL_EnergyCarriers.values().map { it.name }.toSet(),
            EnergyCarrier.entries.map { it.name }.toSet(),
        )
        assertEquals(
            OL_AssetFlowCategories.values().map { it.name },
            AssetFlowCategory.entries.map { it.name },
        )
    }

    @Test
    fun netLoadFollowsTheElectricityBalance() {
        // At 00:15 a battery charges 1 kW: demand − supply is 7, the balance is 8.
        val event = read(carrierSeries = carrierSeries(directions = setOf(Direction.NET_LOAD), splitOrSum = SplitOrSum.SPLIT))!!

        assertEquals(listOf(6.0, 8.0, 2.0, 7.0), valuesOf(event, EnergyCarrier.ELECTRICITY, Direction.NET_LOAD))
        assertEquals(janFirst, event.timeStamp)
    }

    @Test
    fun consumptionAndProduction() {
        val event = read(
            carrierSeries = carrierSeries(
                directions = setOf(Direction.CONSUMPTION, Direction.PRODUCTION),
                splitOrSum = SplitOrSum.SPLIT,
            )
        )!!

        assertEquals(listOf(10.0, 12.0, 8.0, 9.0), valuesOf(event, EnergyCarrier.ELECTRICITY, Direction.CONSUMPTION))
        assertEquals(listOf(4.0, 5.0, 6.0, 2.0), valuesOf(event, EnergyCarrier.ELECTRICITY, Direction.PRODUCTION))
    }

    @Test
    fun heatNetLoadIsDemandMinusSupply() {
        val event = read(
            carrierSeries = carrierSeries(
                directions = setOf(Direction.NET_LOAD),
                carriers = setOf(EnergyCarrier.HEAT),
                splitOrSum = SplitOrSum.SPLIT,
            )
        )!!

        assertEquals(listOf(4.0, 3.0, 2.0, 1.0), valuesOf(event, EnergyCarrier.HEAT, Direction.NET_LOAD))
    }

    @Test
    fun summedSeriesAddTheSelectedCarriers() {
        val event = read(carrierSeries = carrierSeries(directions = setOf(Direction.CONSUMPTION), splitOrSum = SplitOrSum.SUM))!!

        assertEquals(1, event.timeSeries.size)
        assertEquals(
            setOf(EnergyCarrier.ELECTRICITY, EnergyCarrier.HEAT),
            (event.timeSeries[0].meta as TimeSeriesMeta.CarrierMeta).energyCarriers.toSet(),
        )
        assertEquals(listOf(15.0, 17.0, 13.0, 14.0), event.timeSeries[0].values_kW)
    }

    @Test
    fun theCarrierFilterNarrowsBothShapes() {
        val split = read(
            carrierSeries = carrierSeries(
                directions = setOf(Direction.NET_LOAD),
                carriers = setOf(EnergyCarrier.HEAT),
                splitOrSum = SplitOrSum.SPLIT,
            )
        )!!
        val summed = read(
            carrierSeries = carrierSeries(
                directions = setOf(Direction.NET_LOAD),
                carriers = setOf(EnergyCarrier.HEAT),
                splitOrSum = SplitOrSum.SUM,
            )
        )!!

        assertEquals(listOf(EnergyCarrier.HEAT), split.timeSeries.map { (it.meta as TimeSeriesMeta.CarrierMeta).energyCarriers.single() })
        assertEquals(listOf(4.0, 3.0, 2.0, 1.0), summed.timeSeries[0].values_kW)
    }

    @Test
    fun assetFlowsSplitAndSummed() {
        val split = read(
            assetFlows = assetFlowSeries(
                categories = setOf(AssetFlowCategory.pvProductionElectric_kW, AssetFlowCategory.spaceHeating_kW),
                splitOrSum = SplitOrSum.SPLIT,
            )
        )!!
        val summed = read(
            assetFlows = assetFlowSeries(
                categories = setOf(AssetFlowCategory.pvProductionElectric_kW, AssetFlowCategory.spaceHeating_kW),
                splitOrSum = SplitOrSum.SUM,
            )
        )!!

        assertEquals(listOf(3.0, 4.0, 0.0, 1.0), valuesOfCategory(split, AssetFlowCategory.pvProductionElectric_kW))
        assertEquals(listOf(1.0, 1.0, 2.0, 2.0), valuesOfCategory(split, AssetFlowCategory.spaceHeating_kW))
        assertEquals(1, summed.timeSeries.size)
        assertEquals(
            setOf(AssetFlowCategory.pvProductionElectric_kW, AssetFlowCategory.spaceHeating_kW),
            (summed.timeSeries[0].meta as TimeSeriesMeta.AssetFlowMeta).assetFlowCategories.toSet(),
        )
        assertEquals(listOf(4.0, 5.0, 2.0, 3.0), summed.timeSeries[0].values_kW)
    }

    @Test
    fun anInactiveCategoryIsSkipped() {
        val event = read(assetFlows = assetFlowSeries(categories = setOf(AssetFlowCategory.hotWaterConsumption_kW)))!!

        assertTrue(event.timeSeries.isEmpty())
        assertEquals(janFirst, event.timeStamp)
    }

    @Test
    fun noCursorMeansOnlyTheLatestPoint() {
        val event = read(
            carrierSeries = carrierSeries(directions = setOf(Direction.NET_LOAD), splitOrSum = SplitOrSum.SPLIT),
            from = null,
        )!!

        assertEquals(listOf(7.0), valuesOf(event, EnergyCarrier.ELECTRICITY, Direction.NET_LOAD))
        assertEquals(Instant.parse("2023-01-01T00:45:00+01:00"), event.timeStamp)
    }

    @Test
    fun theCursorExcludesSeenPoints() {
        val event = read(
            carrierSeries = carrierSeries(directions = setOf(Direction.NET_LOAD), splitOrSum = SplitOrSum.SPLIT),
            after = Instant.parse("2023-01-01T00:15:00+01:00"),
        )!!

        assertEquals(listOf(2.0, 7.0), valuesOf(event, EnergyCarrier.ELECTRICITY, Direction.NET_LOAD))
        assertEquals(Instant.parse("2023-01-01T00:30:00+01:00"), event.timeStamp)
    }

    @Test
    fun fromIncludesTheBoundaryPoint() {
        val event = read(
            carrierSeries = carrierSeries(directions = setOf(Direction.NET_LOAD), splitOrSum = SplitOrSum.SPLIT),
            from = Instant.parse("2023-01-01T00:15:00+01:00"),
        )!!

        assertEquals(listOf(8.0, 2.0, 7.0), valuesOf(event, EnergyCarrier.ELECTRICITY, Direction.NET_LOAD))
        assertEquals(Instant.parse("2023-01-01T00:15:00+01:00"), event.timeStamp)
    }

    @Test
    fun timeGoingBackwardsReadsNothing() {
        assertNull(
            read(
                carrierSeries = carrierSeries(directions = setOf(Direction.NET_LOAD), splitOrSum = SplitOrSum.SPLIT),
                after = Instant.parse("2023-01-01T10:00:00+01:00"),
            )
        )
    }

    @Test
    fun aBackFilledDatasetReadsZeroForMissingTime() {
        val model = filledModel()
        // The supply dataset missed 00:30, as if it was created mid-run and back-filled the rest.
        val supply = DataSet(672)
        supply.add(0.0, 4.0)
        supply.add(0.25, 5.0)
        supply.add(0.75, 2.0)
        model.v_liveData.dsm_liveSupply_kW.put(OL_EnergyCarriers.ELECTRICITY, supply)

        val event = LiveDataReader.read(
            model.v_liveData, timeParameters,
            LiveDataRequest(
                scope = LiveDataScope.Model(),
                carrierSeries = carrierSeries(
                    directions = setOf(Direction.PRODUCTION),
                    carriers = setOf(EnergyCarrier.ELECTRICITY),
                    splitOrSum = SplitOrSum.SPLIT,
                ),
            ),
            after = null, from = Instant.parse("2020-01-01T00:00:00Z"),
        )!!

        assertEquals(listOf(4.0, 5.0, 0.0, 2.0), valuesOf(event, EnergyCarrier.ELECTRICITY, Direction.PRODUCTION))
    }

    @Test
    fun aCarrierStreamsOnlyOnTheSideWhereItFlows() {
        // Gas is only used, but the engine keeps an empty production dataset for it as well.
        val liveData = filledModel().v_liveData
        liveData.activeEnergyCarriers.add(OL_EnergyCarriers.METHANE)
        liveData.activeConsumptionEnergyCarriers.add(OL_EnergyCarriers.METHANE)
        val gas = DataSet(672)
        listOf(2.0, 2.0, 3.0, 3.0).forEachIndexed { i, v -> gas.add(i * 0.25, v) }
        liveData.dsm_liveDemand_kW.put(OL_EnergyCarriers.METHANE, gas)
        liveData.dsm_liveSupply_kW.put(OL_EnergyCarriers.METHANE, DataSet(672))

        val event = LiveDataReader.read(
            liveData, timeParameters,
            LiveDataRequest(
                scope = LiveDataScope.Model(),
                carrierSeries = carrierSeries(
                    directions = setOf(Direction.CONSUMPTION, Direction.PRODUCTION),
                    carriers = setOf(EnergyCarrier.METHANE),
                ),
            ),
            after = null, from = everything,
        )!!

        assertEquals(listOf(Direction.CONSUMPTION), event.timeSeries.map { (it.meta as TimeSeriesMeta.CarrierMeta).direction })
        assertEquals(listOf(2.0, 2.0, 3.0, 3.0), valuesOf(event, EnergyCarrier.METHANE, Direction.CONSUMPTION))
    }

    @Test
    fun aBuildingTotalAddsUpItsConnections() {
        val sum = LiveDataReader.sumOf(listOf(filledModel().v_liveData, filledModel().v_liveData))

        val event = LiveDataReader.read(
            sum, timeParameters,
            LiveDataRequest(
                scope = LiveDataScope.GridConnectionsScope(listOf("A", "B")),
                carrierSeries = carrierSeries(directions = setOf(Direction.CONSUMPTION, Direction.NET_LOAD)),
                assetFlowSeries = assetFlowSeries(categories = setOf(AssetFlowCategory.pvProductionElectric_kW)),
            ),
            after = null, from = everything,
        )!!

        assertEquals(listOf(20.0, 24.0, 16.0, 18.0), valuesOf(event, EnergyCarrier.ELECTRICITY, Direction.CONSUMPTION))
        assertEquals(listOf(12.0, 16.0, 4.0, 14.0), valuesOf(event, EnergyCarrier.ELECTRICITY, Direction.NET_LOAD))
        assertEquals(listOf(6.0, 8.0, 0.0, 2.0), valuesOfCategory(event, AssetFlowCategory.pvProductionElectric_kW))
    }

    @Test
    fun eachConnectionOfAGroupGetsItsOwnElectricity() {
        val bakery = filledModel().v_liveData
        val garage = filledModel().v_liveData
        // The garage uses 1 kW more at every point.
        val garageDemand = DataSet(672)
        listOf(11.0, 13.0, 9.0, 10.0).forEachIndexed { i, v -> garageDemand.add(i * 0.25, v) }
        garage.dsm_liveDemand_kW.put(OL_EnergyCarriers.ELECTRICITY, garageDemand)
        // The bakery's English name differs, so the test sees which name goes where.
        val members = listOf(
            LiveMember("A", GroupMembers.Name("Bakkerij", "Bakery"), bakery),
            LiveMember("B", GroupMembers.Name("Garage", "Garage"), garage),
        )

        val event = LiveDataReader.read(
            LiveDataReader.sumOf(listOf(bakery, garage)), timeParameters,
            LiveDataRequest(
                scope = LiveDataScope.GridConnectionsScope(listOf("A", "B")),
                carrierSeries = LiveDataRequest.CarrierSeries(setOf(Direction.CONSUMPTION, Direction.NET_LOAD), setOf(EnergyCarrier.ELECTRICITY), perGridConnection = true),
            ),
            after = null, from = everything, members = members,
        )!!

        val metas = event.timeSeries.map { it.meta as TimeSeriesMeta.GridConnectionMeta }
        assertEquals(listOf("A", "A", "B", "B"), metas.map { it.gridConnectionId })
        assertEquals(listOf("Bakkerij", "Bakkerij", "Garage", "Garage"), metas.map { it.name })
        assertEquals(listOf("Bakery", "Bakery", "Garage", "Garage"), metas.map { it.nameEnglish })
        assertEquals(listOf(10.0, 12.0, 8.0, 9.0), valuesOfConnection(event, "A", Direction.CONSUMPTION))
        assertEquals(listOf(11.0, 13.0, 9.0, 10.0), valuesOfConnection(event, "B", Direction.CONSUMPTION))
        assertEquals(listOf(6.0, 8.0, 2.0, 7.0), valuesOfConnection(event, "B", Direction.NET_LOAD))
    }

    @Test
    fun aTransformerStreamsItsLoadOnly() {
        val load = DataSet(672)
        listOf(50.0, -20.0, 30.0, 10.0).forEachIndexed { i, v -> load.add(i * 0.25, v) }
        val source = LiveSource.GridNodeLoad(load, EnergyCarrier.ELECTRICITY)

        val event = LiveDataReader.read(
            source, timeParameters,
            LiveDataRequest(
                scope = LiveDataScope.GridNodeScope("T1"),
                carrierSeries = carrierSeries(),
                assetFlowSeries = assetFlowSeries(),
            ),
            after = null, from = everything,
        )!!

        assertEquals(1, event.timeSeries.size)
        assertEquals(listOf(50.0, -20.0, 30.0, 10.0), valuesOf(event, EnergyCarrier.ELECTRICITY, Direction.NET_LOAD))
        assertEquals(Instant.parse("2023-01-01T00:45:00+01:00"), LiveDataReader.latest(source, timeParameters))
    }

    private val everything = Instant.parse("2020-01-01T00:00:00Z")

    private fun valuesOfConnection(event: energy.lux.dto.LiveDataEvent, gridConnectionId: String, direction: Direction) =
        event.timeSeries.first {
            val meta = it.meta as TimeSeriesMeta.GridConnectionMeta
            meta.gridConnectionId == gridConnectionId && meta.direction == direction
        }.values_kW

    private fun carrierSeries(
        directions: Set<Direction> = Direction.entries.toSet(),
        carriers: Set<EnergyCarrier> = EnergyCarrier.entries.toSet(),
        splitOrSum: SplitOrSum = SplitOrSum.SPLIT,
    ) = LiveDataRequest.CarrierSeries(directions, carriers, splitOrSum)

    private fun assetFlowSeries(
        categories: Set<AssetFlowCategory> = AssetFlowCategory.entries.toSet(),
        splitOrSum: SplitOrSum = SplitOrSum.SPLIT,
    ) = LiveDataRequest.AssetFlowSeries(categories, splitOrSum)

    private fun read(
        carrierSeries: LiveDataRequest.CarrierSeries? = null,
        assetFlows: LiveDataRequest.AssetFlowSeries? = null,
        after: Instant? = null,
        // Everything retained, unless the test says otherwise.
        from: Instant? = Instant.parse("2020-01-01T00:00:00Z"),
    ) = LiveDataReader.read(
        filledModel().v_liveData, timeParameters,
        LiveDataRequest(
            scope = LiveDataScope.Model(),
            carrierSeries = carrierSeries,
            assetFlowSeries = assetFlows,
        ),
        after,
        from,
    )

    private fun valuesOf(
        event: energy.lux.dto.LiveDataEvent,
        carrier: EnergyCarrier,
        direction: Direction,
    ) = event.timeSeries.first {
        val meta = it.meta
        meta is TimeSeriesMeta.CarrierMeta && meta.energyCarriers == listOf(carrier) && meta.direction == direction
    }.values_kW

    private fun valuesOfCategory(event: energy.lux.dto.LiveDataEvent, category: AssetFlowCategory) =
        event.timeSeries.first {
            val meta = it.meta
            meta is TimeSeriesMeta.AssetFlowMeta && meta.assetFlowCategories == listOf(category)
        }.values_kW

    /**
     * Four points at 00:00/00:15/00:30/00:45. Electricity demand is 10/12/8/9, supply 4/5/6/2 and the
     * balance 6/8/2/7 — at 00:15 a battery charges 1 kW. Heat demand is 5 everywhere, supply 1/2/3/4.
     */
    private fun filledModel(): EnergyModel {
        val model = EnergyModel()
        model.p_timeParameters = timeParameters
        val liveData = model.v_liveData
        val demands = listOf(10.0, 12.0, 8.0, 9.0)
        val supplies = listOf(4.0, 5.0, 6.0, 2.0)
        val balances = listOf(6.0, 8.0, 2.0, 7.0)
        val heatDemands = listOf(5.0, 5.0, 5.0, 5.0)
        val heatSupplies = listOf(1.0, 2.0, 3.0, 4.0)
        val demand = DataSet(672)
        val supply = DataSet(672)
        val total = DataSet(672)
        val balance = DataSet(672)
        val heatDemand = DataSet(672)
        val heatSupply = DataSet(672)
        demands.forEachIndexed { i, _ ->
            val x = i * 0.25
            demand.add(x, demands[i])
            supply.add(x, supplies[i])
            total.add(x, demands[i])
            balance.add(x, balances[i])
            heatDemand.add(x, heatDemands[i])
            heatSupply.add(x, heatSupplies[i])
        }
        liveData.activeEnergyCarriers.add(OL_EnergyCarriers.HEAT)
        liveData.activeConsumptionEnergyCarriers.add(OL_EnergyCarriers.HEAT)
        liveData.activeProductionEnergyCarriers.add(OL_EnergyCarriers.HEAT)
        liveData.dsm_liveDemand_kW.put(OL_EnergyCarriers.ELECTRICITY, demand)
        liveData.dsm_liveSupply_kW.put(OL_EnergyCarriers.ELECTRICITY, supply)
        liveData.dsm_liveDemand_kW.put(OL_EnergyCarriers.HEAT, heatDemand)
        liveData.dsm_liveSupply_kW.put(OL_EnergyCarriers.HEAT, heatSupply)
        liveData.data_totalDemand_kW = total
        liveData.data_liveElectricityBalance_kW = balance
        liveData.assetsMetaData.activeAssetFlows.add(OL_AssetFlowCategories.pvProductionElectric_kW)
        liveData.assetsMetaData.activeAssetFlows.add(OL_AssetFlowCategories.spaceHeating_kW)
        val pv = DataSet(672)
        val heating = DataSet(672)
        listOf(3.0, 4.0, 0.0, 1.0).forEachIndexed { i, v -> pv.add(i * 0.25, v) }
        listOf(1.0, 1.0, 2.0, 2.0).forEachIndexed { i, v -> heating.add(i * 0.25, v) }
        liveData.dsm_liveAssetFlows_kW.put(OL_AssetFlowCategories.pvProductionElectric_kW, pv)
        liveData.dsm_liveAssetFlows_kW.put(OL_AssetFlowCategories.spaceHeating_kW, heating)
        return model
    }
}
