package energy.lux.service

import com.anylogic.engine.analysis.DataSet
import energy.lux.dto.AssetFlowCategory
import energy.lux.dto.Direction
import energy.lux.dto.EnergyCarrier
import energy.lux.dto.LiveDataEvent
import energy.lux.dto.LiveDataRequest
import energy.lux.dto.LiveTimeSeries
import energy.lux.dto.SplitOrSum
import energy.lux.dto.TimeSeriesMeta
import energy.lux.engine.dataclasses.J_LiveData
import energy.lux.engine.dataclasses.J_TimeParameters
import energy.lux.engine.datastructures.J_DataSetMap
import energy.lux.engine.optionlists.OL_AssetFlowCategories
import energy.lux.engine.optionlists.OL_EnergyCarriers
import kotlin.time.Instant
import kotlin.time.toKotlinDuration
import kotlin.time.toKotlinInstant

/**
 * Builds [LiveDataEvent]s from one `J_LiveData`.
 *
 * Datasets created mid-run are back-filled, so they are not index-aligned with each other: every
 * dataset is looked up by time (the x axis is hours since the run start), and a missing time reads as 0.
 */
internal object LiveDataReader {
    /** Time of the latest retained point, or null when the buffer is empty. */
    fun latest(liveData: J_LiveData, timeParameters: J_TimeParameters): Instant? {
        val timeAxis = liveData.data_totalDemand_kW
        return if (timeAxis.size() == 0) {
            null
        } else {
            val latestRunHour = timeAxis.getX(timeAxis.size() - 1)
            instantOfRunHour(latestRunHour, timeParameters)
        }
    }

    /**
     * The points after [after] (exclusive), or — when [after] is null — the points at or after
     * [from] (inclusive, clamped to the oldest retained point), or only the latest point when both
     * are null. Null when the buffer is empty or holds nothing new.
     *
     * `after` wins over `from`: once a cursor exists, the initial bound no longer applies.
     */
    fun read(
        liveData: J_LiveData,
        timeParameters: J_TimeParameters,
        request: LiveDataRequest,
        after: Instant?,
        from: Instant?,
    ): LiveDataEvent? {
        val runHours = selectRunHours(liveData.data_totalDemand_kW, timeParameters, after, from)
        if (runHours.isEmpty()) return null

        val dataSetCache = HashMap<DataSet, Map<Instant, Double>>()
        val timeSeries = ArrayList<LiveTimeSeries>()
        request.carrierSeries?.let {
            timeSeries.addAll(buildCarrierSeries(liveData, it, runHours, dataSetCache, timeParameters))
        }
        request.assetFlowSeries?.let {
            timeSeries.addAll(buildAssetFlowSeries(liveData, it, runHours, dataSetCache, timeParameters))
        }

        return LiveDataEvent(
            scope = request.scope,
            timeStamp = instantOfRunHour(runHours.first(), timeParameters),
            timeStep = timeParameters.timeStep.toKotlinDuration(),
            timeSeries = timeSeries,
        )
    }

    private fun selectRunHours(
        timeAxis: DataSet,
        timeParameters: J_TimeParameters,
        after: Instant?,
        from: Instant?,
    ): List<Double> {
        if (timeAxis.size() == 0) return emptyList()
        return when {
            after != null -> runHoursAfter(timeAxis, timeParameters, after)
            from != null -> runHoursFrom(timeAxis, timeParameters, from)
            else -> listOf(timeAxis.getX(timeAxis.size() - 1))
        }
    }

    private fun runHoursAfter(timeAxis: DataSet, timeParameters: J_TimeParameters, after: Instant): List<Double> =
        (timeAxis.size() - 1 downTo 0)
            .asSequence()
            .map(timeAxis::getX)
            .takeWhile { runHour -> instantOfRunHour(runHour, timeParameters) > after }
            .toList()
            .asReversed()

    private fun runHoursFrom(timeAxis: DataSet, timeParameters: J_TimeParameters, from: Instant): List<Double> =
        (timeAxis.size() - 1 downTo 0)
            .asSequence()
            .map(timeAxis::getX)
            .takeWhile { runHour -> instantOfRunHour(runHour, timeParameters) >= from }
            .toList()
            .asReversed()

    private fun buildCarrierSeries(
        liveData: J_LiveData,
        carrierRequest: LiveDataRequest.CarrierSeries,
        runHours: List<Double>,
        dataSetCache: MutableMap<DataSet, Map<Instant, Double>>,
        timeParameters: J_TimeParameters,
    ): List<LiveTimeSeries> {
        val activeCarriers = selectActiveCarriers(liveData, carrierRequest.energyCarriers)
        return carrierRequest.directions.flatMap { direction ->
            when (carrierRequest.splitOrSum) {
                SplitOrSum.SPLIT -> splitCarrierSeries(liveData, direction, activeCarriers, runHours, dataSetCache, timeParameters)
                SplitOrSum.SUM -> summedCarrierSeries(liveData, direction, activeCarriers, runHours, dataSetCache, timeParameters)
            }
        }
    }

    private fun selectActiveCarriers(
        liveData: J_LiveData,
        selectedCarriers: Set<EnergyCarrier>,
    ): List<Pair<OL_EnergyCarriers, EnergyCarrier>> =
        selectedCarriers.mapNotNull { selectedCarrier ->
            val engineCarrier = OL_EnergyCarriers.valueOf(selectedCarrier.name)
            if (liveData.activeEnergyCarriers.contains(engineCarrier)) engineCarrier to selectedCarrier else null
        }

    private fun splitCarrierSeries(
        liveData: J_LiveData,
        direction: Direction,
        activeCarriers: List<Pair<OL_EnergyCarriers, EnergyCarrier>>,
        runHours: List<Double>,
        dataSetCache: MutableMap<DataSet, Map<Instant, Double>>,
        timeParameters: J_TimeParameters,
    ): List<LiveTimeSeries> =
        activeCarriers.map { (engineCarrier, dtoCarrier) ->
            LiveTimeSeries(
                runHours.map { runHour -> carrierFlowAtRunHour(liveData, dataSetCache, direction, engineCarrier, runHour, timeParameters) },
                TimeSeriesMeta.CarrierMeta(direction, listOf(dtoCarrier)),
            )
        }

    private fun summedCarrierSeries(
        liveData: J_LiveData,
        direction: Direction,
        activeCarriers: List<Pair<OL_EnergyCarriers, EnergyCarrier>>,
        runHours: List<Double>,
        dataSetCache: MutableMap<DataSet, Map<Instant, Double>>,
        timeParameters: J_TimeParameters,
    ): List<LiveTimeSeries> {
        if (activeCarriers.isEmpty()) return emptyList()
        return listOf(
            LiveTimeSeries(
                runHours.map { runHour ->
                    activeCarriers.sumOf { (engineCarrier, _) ->
                        carrierFlowAtRunHour(liveData, dataSetCache, direction, engineCarrier, runHour, timeParameters)
                    }
                },
                TimeSeriesMeta.CarrierMeta(direction, activeCarriers.map { (_, dtoCarrier) -> dtoCarrier }),
            )
        )
    }

    private fun carrierFlowAtRunHour(
        liveData: J_LiveData,
        dataSetCache: MutableMap<DataSet, Map<Instant, Double>>,
        direction: Direction,
        carrier: OL_EnergyCarriers,
        runHour: Double,
        timeParameters: J_TimeParameters,
    ): Double {
        val demand_kW = lookupCarrierFlow(liveData.dsm_liveDemand_kW, carrier, runHour, dataSetCache, timeParameters)
        val supply_kW = lookupCarrierFlow(liveData.dsm_liveSupply_kW, carrier, runHour, dataSetCache, timeParameters)
        return when (direction) {
            Direction.CONSUMPTION -> demand_kW
            Direction.PRODUCTION -> supply_kW
            // Only electric batteries break the demand − supply identity (their charge and discharge
            // are neither consumption nor production), and they only affect electricity.
            Direction.DELIVERY ->
                if (carrier == OL_EnergyCarriers.ELECTRICITY) {
                    val valuesByInstant = indexByInstant(dataSetCache, liveData.data_liveElectricityBalance_kW, timeParameters)
                    valuesByInstant[instantOfRunHour(runHour, timeParameters)] ?: 0.0
                } else {
                    demand_kW - supply_kW
                }
        }
    }

    private fun buildAssetFlowSeries(
        liveData: J_LiveData,
        assetFlowRequest: LiveDataRequest.AssetFlowSeries,
        runHours: List<Double>,
        dataSetCache: MutableMap<DataSet, Map<Instant, Double>>,
        timeParameters: J_TimeParameters,
    ): List<LiveTimeSeries> {
        val activeCategories = selectActiveCategories(liveData, assetFlowRequest.assetFlowCategories)
        return when (assetFlowRequest.splitOrSum) {
            SplitOrSum.SPLIT -> splitAssetFlowSeries(liveData, activeCategories, runHours, dataSetCache, timeParameters)
            SplitOrSum.SUM -> summedAssetFlowSeries(liveData, activeCategories, runHours, dataSetCache, timeParameters)
        }
    }

    private fun selectActiveCategories(
        liveData: J_LiveData,
        selectedCategories: Set<AssetFlowCategory>,
    ): List<Pair<OL_AssetFlowCategories, AssetFlowCategory>> =
        selectedCategories.mapNotNull { selectedCategory ->
            val engineCategory = OL_AssetFlowCategories.valueOf(selectedCategory.name)
            if (liveData.assetsMetaData.activeAssetFlows.contains(engineCategory)) engineCategory to selectedCategory else null
        }

    private fun splitAssetFlowSeries(
        liveData: J_LiveData,
        activeCategories: List<Pair<OL_AssetFlowCategories, AssetFlowCategory>>,
        runHours: List<Double>,
        dataSetCache: MutableMap<DataSet, Map<Instant, Double>>,
        timeParameters: J_TimeParameters,
    ): List<LiveTimeSeries> =
        activeCategories.map { (engineCategory, dtoCategory) ->
            LiveTimeSeries(
                assetFlowValues(liveData, engineCategory, runHours, dataSetCache, timeParameters),
                TimeSeriesMeta.AssetFlowMeta(listOf(dtoCategory)),
            )
        }

    private fun summedAssetFlowSeries(
        liveData: J_LiveData,
        activeCategories: List<Pair<OL_AssetFlowCategories, AssetFlowCategory>>,
        runHours: List<Double>,
        dataSetCache: MutableMap<DataSet, Map<Instant, Double>>,
        timeParameters: J_TimeParameters,
    ): List<LiveTimeSeries> {
        if (activeCategories.isEmpty()) return emptyList()
        val seriesPerCategory = activeCategories.map { (engineCategory, _) ->
            assetFlowValues(liveData, engineCategory, runHours, dataSetCache, timeParameters)
        }
        return listOf(
            LiveTimeSeries(
                runHours.indices.map { i -> seriesPerCategory.sumOf { categoryValues -> categoryValues[i] } },
                TimeSeriesMeta.AssetFlowMeta(activeCategories.map { (_, dtoCategory) -> dtoCategory }),
            )
        )
    }

    private fun assetFlowValues(
        liveData: J_LiveData,
        category: OL_AssetFlowCategories,
        runHours: List<Double>,
        dataSetCache: MutableMap<DataSet, Map<Instant, Double>>,
        timeParameters: J_TimeParameters,
    ): List<Double> {
        val assetFlows = liveData.dsm_liveAssetFlows_kW
        val valuesByInstant = if (assetFlows.keySet().contains(category)) {
            indexByInstant(dataSetCache, assetFlows.get(category), timeParameters)
        } else {
            emptyMap()
        }
        return runHours.map { runHour -> valuesByInstant[instantOfRunHour(runHour, timeParameters)] ?: 0.0 }
    }

    private fun instantOfRunHour(runHour: Double, timeParameters: J_TimeParameters): Instant =
        timeParameters.instantOfRunHour(runHour).toKotlinInstant()

    private fun lookupCarrierFlow(
        dataSetMap: J_DataSetMap<OL_EnergyCarriers>,
        carrier: OL_EnergyCarriers,
        runHour: Double,
        dataSetCache: MutableMap<DataSet, Map<Instant, Double>>,
        timeParameters: J_TimeParameters,
    ): Double {
        if (!dataSetMap.keySet().contains(carrier)) return 0.0
        val valuesByInstant = indexByInstant(dataSetCache, dataSetMap.get(carrier), timeParameters)
        return valuesByInstant[instantOfRunHour(runHour, timeParameters)] ?: 0.0
    }

    private fun indexByInstant(
        dataSetCache: MutableMap<DataSet, Map<Instant, Double>>,
        dataSet: DataSet,
        timeParameters: J_TimeParameters,
    ): Map<Instant, Double> =
        dataSetCache.getOrPut(dataSet) {
            (0 until dataSet.size()).associate { i ->
                instantOfRunHour(dataSet.getX(i), timeParameters) to dataSet.getY(i)
            }
        }
}
