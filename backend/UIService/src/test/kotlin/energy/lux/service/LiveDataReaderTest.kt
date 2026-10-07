package energy.lux.service

import com.anylogic.engine.analysis.DataSet
import energy.lux.dto.AssetFlowCategory
import energy.lux.dto.Direction
import energy.lux.dto.EnergyCarrier
import energy.lux.dto.LiveDataRequest
import energy.lux.dto.LiveDataScope
import energy.lux.engine.EnergyModel
import energy.lux.engine.dataclasses.J_TimeParameters
import energy.lux.engine.optionlists.OL_AssetFlowCategories
import energy.lux.engine.optionlists.OL_EnergyCarriers
import kotlin.time.Instant
import kotlin.time.toJavaInstant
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
            OL_EnergyCarriers.values().map { it.name },
            EnergyCarrier.entries.map { it.name },
        )
        assertEquals(
            OL_AssetFlowCategories.values().map { it.name },
            AssetFlowCategory.entries.map { it.name },
        )
    }

    @Test
    fun deliveryFollowsTheElectricityBalance() {
        // At x=0.25 a battery charges 1 kW: demand − supply is 7, the balance is 8.
        val event = read(directions = setOf(Direction.DELIVERY), grouped = true)!!

        assertEquals(listOf(6.0, 8.0, 2.0, 7.0), valuesOf(event, EnergyCarrier.ELECTRICITY))
        assertEquals(janFirst, event.timeStamp)
    }

    @Test
    fun consumptionAndProduction() {
        val event = read(directions = setOf(Direction.CONSUMPTION, Direction.PRODUCTION), grouped = true)!!

        assertEquals(listOf(10.0, 12.0, 8.0, 9.0), valuesOf(event, EnergyCarrier.ELECTRICITY, Direction.CONSUMPTION))
        assertEquals(listOf(4.0, 5.0, 6.0, 2.0), valuesOf(event, EnergyCarrier.ELECTRICITY, Direction.PRODUCTION))
    }

    @Test
    fun heatDeliveryIsDemandMinusSupply() {
        val event = read(directions = setOf(Direction.DELIVERY), carriers = setOf(EnergyCarrier.HEAT), grouped = true)!!

        assertEquals(listOf(4.0, 3.0, 2.0, 1.0), valuesOf(event, EnergyCarrier.HEAT))
    }

    @Test
    fun summedSeriesAddTheSelectedCarriers() {
        val event = read(directions = setOf(Direction.CONSUMPTION), grouped = false)!!

        assertEquals(1, event.timeSeries.size)
        assertNull(event.timeSeries[0].energyCarrier)
        assertEquals(listOf(15.0, 17.0, 13.0, 14.0), event.timeSeries[0].values_kW)
    }

    @Test
    fun theCarrierFilterNarrowsBothShapes() {
        val grouped = read(directions = setOf(Direction.DELIVERY), carriers = setOf(EnergyCarrier.HEAT), grouped = true)!!
        val summed = read(directions = setOf(Direction.DELIVERY), carriers = setOf(EnergyCarrier.HEAT), grouped = false)!!

        assertEquals(listOf(EnergyCarrier.HEAT), grouped.timeSeries.map { it.energyCarrier })
        assertEquals(listOf(4.0, 3.0, 2.0, 1.0), summed.timeSeries[0].values_kW)
    }

    @Test
    fun assetFlowsGroupedAndSummed() {
        val grouped = read(assetFlows = setOf(AssetFlowCategory.pvProductionElectric_kW, AssetFlowCategory.spaceHeating_kW))!!
        val summed = read(
            assetFlows = setOf(AssetFlowCategory.pvProductionElectric_kW, AssetFlowCategory.spaceHeating_kW),
            groupAssets = false,
        )!!

        assertEquals(listOf(3.0, 4.0, 0.0, 1.0), valuesOfCategory(grouped, AssetFlowCategory.pvProductionElectric_kW))
        assertEquals(listOf(1.0, 1.0, 2.0, 2.0), valuesOfCategory(grouped, AssetFlowCategory.spaceHeating_kW))
        assertEquals(1, summed.timeSeries.size)
        assertNull(summed.timeSeries[0].assetFlowCategory)
        assertEquals(listOf(4.0, 5.0, 2.0, 3.0), summed.timeSeries[0].values_kW)
    }

    @Test
    fun anInactiveCategoryIsSkipped() {
        val event = read(assetFlows = setOf(AssetFlowCategory.hotWaterConsumption_kW))!!

        assertTrue(event.timeSeries.isEmpty())
        assertEquals(janFirst, event.timeStamp)
    }

    @Test
    fun noCursorMeansOnlyTheLatestPoint() {
        val event = read(directions = setOf(Direction.DELIVERY), grouped = true, fromDateTime = null)!!

        assertEquals(listOf(7.0), valuesOf(event, EnergyCarrier.ELECTRICITY))
        assertEquals(Instant.parse("2023-01-01T00:45:00+01:00"), event.timeStamp)
    }

    @Test
    fun theCursorExcludesSeenPoints() {
        val event = read(directions = setOf(Direction.DELIVERY), grouped = true, afterX = 0.25)!!

        assertEquals(listOf(2.0, 7.0), valuesOf(event, EnergyCarrier.ELECTRICITY))
        assertEquals(Instant.parse("2023-01-01T00:30:00+01:00"), event.timeStamp)
    }

    @Test
    fun timeGoingBackwardsReadsNothing() {
        assertNull(read(directions = setOf(Direction.DELIVERY), grouped = true, afterX = 10.0))
    }

    @Test
    fun fromDateTimeBeforeTheOldestStartsAtTheOldest() {
        val event = read(
            directions = setOf(Direction.DELIVERY),
            grouped = true,
            fromDateTime = Instant.parse("2022-12-30T00:00:00Z"),
        )!!

        assertEquals(listOf(6.0, 8.0, 2.0, 7.0), valuesOf(event, EnergyCarrier.ELECTRICITY))
    }

    @Test
    fun fromDateTimeInsideStartsThere() {
        val event = read(
            directions = setOf(Direction.DELIVERY),
            grouped = true,
            fromDateTime = Instant.parse("2023-01-01T00:30:00+01:00"),
        )!!

        assertEquals(listOf(2.0, 7.0), valuesOf(event, EnergyCarrier.ELECTRICITY))
    }

    @Test
    fun fromDateTimeAfterTheLatestWaits() {
        assertNull(
            read(
                directions = setOf(Direction.DELIVERY),
                grouped = true,
                fromDateTime = Instant.parse("2024-01-01T00:00:00Z"),
            )
        )
    }

    @Test
    fun aBackFilledDatasetReadsZeroForMissingX() {
        val model = filledModel()
        // The supply dataset missed x=0.5, as if it was created mid-run and back-filled the rest.
        val supply = DataSet(672)
        supply.add(0.0, 4.0)
        supply.add(0.25, 5.0)
        supply.add(0.75, 2.0)
        model.v_liveData.dsm_liveSupply_kW.put(OL_EnergyCarriers.ELECTRICITY, supply)

        val event = LiveDataReader.read(
            model.v_liveData, timeParameters,
            LiveDataRequest(
                scope = LiveDataScope.ENERGY_MODEL,
                directions = setOf(Direction.PRODUCTION),
                energyCarriers = setOf(EnergyCarrier.ELECTRICITY),
                groupByEnergyCarrier = true,
            ),
            afterX = null, fromX = timeParameters.runHourOfInstant(Instant.parse("2020-01-01T00:00:00Z").toJavaInstant()),
        )!!

        assertEquals(listOf(4.0, 5.0, 0.0, 2.0), valuesOf(event, EnergyCarrier.ELECTRICITY, Direction.PRODUCTION))
    }

    private fun read(
        directions: Set<Direction> = emptySet(),
        carriers: Set<EnergyCarrier>? = null,
        grouped: Boolean = false,
        assetFlows: Set<AssetFlowCategory> = emptySet(),
        groupAssets: Boolean = true,
        afterX: Double? = null,
        // Everything retained, unless the test says otherwise.
        fromDateTime: Instant? = Instant.parse("2020-01-01T00:00:00Z"),
    ) = LiveDataReader.read(
        filledModel().v_liveData, timeParameters,
        LiveDataRequest(
            scope = LiveDataScope.ENERGY_MODEL,
            directions = directions,
            energyCarriers = carriers,
            groupByEnergyCarrier = grouped,
            assetFlowCategories = assetFlows,
            groupByAssetFlowCategory = groupAssets,
        ),
        afterX,
        fromDateTime?.let { timeParameters.runHourOfInstant(it.toJavaInstant()) },
    )

    private fun valuesOf(
        event: energy.lux.dto.LiveDataEvent,
        carrier: EnergyCarrier,
        direction: Direction = Direction.DELIVERY,
    ) = event.timeSeries.first { it.energyCarrier == carrier && it.direction == direction }.values_kW

    private fun valuesOfCategory(event: energy.lux.dto.LiveDataEvent, category: AssetFlowCategory) =
        event.timeSeries.first { it.assetFlowCategory == category }.values_kW

    /**
     * Four points at x = 0, 0.25, 0.5, 0.75. Electricity demand is 10/12/8/9, supply 4/5/6/2 and the
     * balance 6/8/2/7 — at x=0.25 a battery charges 1 kW. Heat demand is 5 everywhere, supply 1/2/3/4.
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
