package energy.lux.service

import com.anylogic.engine.analysis.DataSet
import energy.lux.dto.AssetFlowCategory
import energy.lux.dto.AssetFlowSide
import energy.lux.dto.Direction
import energy.lux.dto.EnergyCarrier
import energy.lux.dto.EnergyTotal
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
 * Where a stream reads from: live data of its own, with the connections of a group, or a transformer's load.
 */
internal sealed interface LiveSource {
    class OwnLiveData(val liveData: J_LiveData, val members: List<LiveMember> = emptyList()) : LiveSource

    /** A transformer keeps only its load, in the carrier of the node. */
    class GridNodeLoad(val load_kW: DataSet, val carrier: EnergyCarrier) : LiveSource
}

/** One connection of a group, with the name the stream gives it. */
internal class LiveMember(val gridConnectionId: String, val name: String, val liveData: J_LiveData)

/**
 * Builds [LiveDataEvent]s from one `J_LiveData`.
 *
 * Datasets created mid-run are back-filled, so they are not index-aligned with each other: every
 * dataset is looked up by time (the x axis is hours since the run start), and a missing time reads as 0.
 */
internal object LiveDataReader {
    /** Time of the latest retained point, or null when the buffer is empty. */
    fun latest(liveData: J_LiveData, timeParameters: J_TimeParameters): Instant? =
        latestOf(liveData.data_totalDemand_kW, timeParameters)

    fun latest(source: LiveSource, timeParameters: J_TimeParameters): Instant? =
        when (source) {
            is LiveSource.OwnLiveData -> latest(source.liveData, timeParameters)
            is LiveSource.GridNodeLoad -> latestOf(source.load_kW, timeParameters)
        }

    private fun latestOf(timeAxis: DataSet, timeParameters: J_TimeParameters): Instant? =
        if (timeAxis.size() == 0) {
            null
        } else {
            val latestRunHour = timeAxis.getX(timeAxis.size() - 1)
            instantOfRunHour(latestRunHour, timeParameters)
        }

    fun read(
        source: LiveSource,
        timeParameters: J_TimeParameters,
        request: LiveDataRequest,
        after: Instant?,
        from: Instant?,
    ): LiveDataEvent? =
        when (source) {
            is LiveSource.OwnLiveData -> read(source.liveData, timeParameters, request, after, from, source.members)
            is LiveSource.GridNodeLoad -> readGridNode(source, timeParameters, request, after, from)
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
        members: List<LiveMember> = emptyList(),
    ): LiveDataEvent? {
        val runHours = selectRunHours(liveData.data_totalDemand_kW, timeParameters, after, from)
        if (runHours.isEmpty()) return null

        val dataSetCache = HashMap<DataSet, Map<Instant, Double>>()
        val timeSeries = ArrayList<LiveTimeSeries>()
        request.carrierSeries?.let {
            timeSeries.addAll(buildCarrierSeries(liveData, members, it, runHours, dataSetCache, timeParameters))
        }
        request.assetFlowSeries?.let {
            timeSeries.addAll(
                if (it.perGridConnection) {
                    memberAssetFlowSeries(members, it, runHours, dataSetCache, timeParameters)
                } else {
                    buildAssetFlowSeries(liveData, it, runHours, dataSetCache, timeParameters)
                }
            )
        }
        request.energySeries?.let {
            timeSeries.addAll(
                if (it.perGridConnection) {
                    members.flatMap { member ->
                        buildEnergySeries(member.liveData, it, runHours, dataSetCache, timeParameters) { energyTotal ->
                            TimeSeriesMeta.GridConnectionEnergyMeta(member.gridConnectionId, member.name, energyTotal)
                        }
                    }
                } else {
                    buildEnergySeries(liveData, it, runHours, dataSetCache, timeParameters, TimeSeriesMeta::EnergyMeta)
                }
            )
        }

        return LiveDataEvent(
            scope = request.scope,
            timeStamp = instantOfRunHour(runHours.first(), timeParameters),
            timeStep = timeParameters.timeStep.toKotlinDuration(),
            timeSeries = timeSeries,
        )
    }

    /**
     * A transformer's load as the net flow of its carrier. It has no other series, so a request for anything
     * else reads nothing.
     */
    private fun readGridNode(
        source: LiveSource.GridNodeLoad,
        timeParameters: J_TimeParameters,
        request: LiveDataRequest,
        after: Instant?,
        from: Instant?,
    ): LiveDataEvent? {
        val runHours = selectRunHours(source.load_kW, timeParameters, after, from)
        if (runHours.isEmpty()) return null

        val carrierRequest = request.carrierSeries
        val timeSeries =
            if (carrierRequest != null
                && Direction.NET_LOAD in carrierRequest.directions
                && source.carrier in carrierRequest.energyCarriers
            ) {
                val load_kW = indexByInstant(HashMap(), source.load_kW, timeParameters)
                listOf(
                    LiveTimeSeries(
                        runHours.map { runHour -> load_kW[instantOfRunHour(runHour, timeParameters)] ?: 0.0 },
                        TimeSeriesMeta.CarrierMeta(Direction.NET_LOAD, listOf(source.carrier)),
                    )
                )
            } else {
                emptyList()
            }

        return LiveDataEvent(
            scope = request.scope,
            timeStamp = instantOfRunHour(runHours.first(), timeParameters),
            timeStep = timeParameters.timeStep.toKotlinDuration(),
            timeSeries = timeSeries,
        )
    }

    // Time comparisons run through `instantOfRunHour` per point; that is a ZonedDateTime
    // calculation per dataset point under the session lock. If this shows up in measurements,
    // the filter could compare x (hours since the run start) and convert the bounds once —
    // that ordering matches the time ordering exactly.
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
        members: List<LiveMember>,
        carrierRequest: LiveDataRequest.CarrierSeries,
        runHours: List<Double>,
        dataSetCache: MutableMap<DataSet, Map<Instant, Double>>,
        timeParameters: J_TimeParameters,
    ): List<LiveTimeSeries> =
        if (carrierRequest.perGridConnection) {
            members.flatMap { member ->
                carrierSeriesOf(member.liveData, carrierRequest, runHours, dataSetCache, timeParameters) { direction, carriers ->
                    TimeSeriesMeta.GridConnectionMeta(member.gridConnectionId, member.name, direction, carriers)
                }
            }
        } else {
            carrierSeriesOf(liveData, carrierRequest, runHours, dataSetCache, timeParameters, TimeSeriesMeta::CarrierMeta)
        }

    private fun carrierSeriesOf(
        liveData: J_LiveData,
        carrierRequest: LiveDataRequest.CarrierSeries,
        runHours: List<Double>,
        dataSetCache: MutableMap<DataSet, Map<Instant, Double>>,
        timeParameters: J_TimeParameters,
        meta: (Direction, List<EnergyCarrier>) -> TimeSeriesMeta,
    ): List<LiveTimeSeries> =
        carrierRequest.directions.flatMap { direction ->
            val activeCarriers = selectActiveCarriers(liveData, direction, carrierRequest.energyCarriers)
            when (carrierRequest.splitOrSum) {
                SplitOrSum.SPLIT -> splitCarrierSeries(liveData, direction, activeCarriers, runHours, dataSetCache, timeParameters, meta)
                SplitOrSum.SUM -> summedCarrierSeries(liveData, direction, activeCarriers, runHours, dataSetCache, timeParameters, meta)
            }
        }

    /**
     * The selected carriers that flow in [direction]. The engine keeps a dataset on both sides for every
     * carrier, so a carrier that is only used would otherwise also stream a production of zero. What is used
     * can be imported and what is produced can be exported, as the year results count them.
     */
    private fun selectActiveCarriers(
        liveData: J_LiveData,
        direction: Direction,
        selectedCarriers: Set<EnergyCarrier>,
    ): List<Pair<OL_EnergyCarriers, EnergyCarrier>> {
        val activeCarriers = when (direction) {
            Direction.CONSUMPTION, Direction.IMPORT -> liveData.activeConsumptionEnergyCarriers
            Direction.PRODUCTION, Direction.EXPORT -> liveData.activeProductionEnergyCarriers
            Direction.NET_LOAD -> liveData.activeEnergyCarriers
        }
        return selectedCarriers.mapNotNull { selectedCarrier ->
            val engineCarrier = OL_EnergyCarriers.valueOf(selectedCarrier.name)
            if (activeCarriers.contains(engineCarrier)) engineCarrier to selectedCarrier else null
        }
    }

    private fun splitCarrierSeries(
        liveData: J_LiveData,
        direction: Direction,
        activeCarriers: List<Pair<OL_EnergyCarriers, EnergyCarrier>>,
        runHours: List<Double>,
        dataSetCache: MutableMap<DataSet, Map<Instant, Double>>,
        timeParameters: J_TimeParameters,
        meta: (Direction, List<EnergyCarrier>) -> TimeSeriesMeta,
    ): List<LiveTimeSeries> =
        activeCarriers.map { (engineCarrier, dtoCarrier) ->
            LiveTimeSeries(
                runHours.map { runHour -> carrierFlowAtRunHour(liveData, dataSetCache, direction, engineCarrier, runHour, timeParameters) },
                meta(direction, listOf(dtoCarrier)),
            )
        }

    private fun summedCarrierSeries(
        liveData: J_LiveData,
        direction: Direction,
        activeCarriers: List<Pair<OL_EnergyCarriers, EnergyCarrier>>,
        runHours: List<Double>,
        dataSetCache: MutableMap<DataSet, Map<Instant, Double>>,
        timeParameters: J_TimeParameters,
        meta: (Direction, List<EnergyCarrier>) -> TimeSeriesMeta,
    ): List<LiveTimeSeries> {
        if (activeCarriers.isEmpty()) return emptyList()
        return listOf(
            LiveTimeSeries(
                runHours.map { runHour ->
                    activeCarriers.sumOf { (engineCarrier, _) ->
                        carrierFlowAtRunHour(liveData, dataSetCache, direction, engineCarrier, runHour, timeParameters)
                    }
                },
                meta(direction, activeCarriers.map { (_, dtoCarrier) -> dtoCarrier }),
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
        // Only electric batteries break the demand − supply identity (their charge and discharge
        // are neither consumption nor production), and they only affect electricity.
        val netLoad_kW = {
            if (carrier == OL_EnergyCarriers.ELECTRICITY) {
                val valuesByInstant = indexByInstant(dataSetCache, liveData.data_liveElectricityBalance_kW, timeParameters)
                valuesByInstant[instantOfRunHour(runHour, timeParameters)] ?: 0.0
            } else {
                demand_kW - supply_kW
            }
        }
        return when (direction) {
            Direction.CONSUMPTION -> demand_kW
            Direction.PRODUCTION -> supply_kW
            Direction.NET_LOAD -> netLoad_kW()
            Direction.IMPORT -> maxOf(0.0, netLoad_kW())
            Direction.EXPORT -> maxOf(0.0, -netLoad_kW())
        }
    }

    /**
     * The energy of every carrier together, in the order of [EnergyTotal]: the final energy the assets use and the
     * primary energy produced, as the engine keeps them live.
     */
    private fun buildEnergySeries(
        liveData: J_LiveData,
        energyRequest: LiveDataRequest.EnergySeries,
        runHours: List<Double>,
        dataSetCache: MutableMap<DataSet, Map<Instant, Double>>,
        timeParameters: J_TimeParameters,
        meta: (EnergyTotal) -> TimeSeriesMeta,
    ): List<LiveTimeSeries> =
        energyRequest.energyTotals.sortedBy { it.ordinal }.map { energyTotal ->
            val dataSet = when (energyTotal) {
                EnergyTotal.FINAL_ENERGY_CONSUMPTION -> liveData.data_totalDemand_kW
                EnergyTotal.PRIMARY_ENERGY_PRODUCTION -> liveData.data_totalSupply_kW
            }
            val valuesByInstant = indexByInstant(dataSetCache, dataSet, timeParameters)
            LiveTimeSeries(
                runHours.map { runHour -> valuesByInstant[instantOfRunHour(runHour, timeParameters)] ?: 0.0 },
                meta(energyTotal),
            )
        }

    /**
     * Each connection of a group with its own flows of the requested categories summed per side, consumption
     * first: the group's picture cut up by connection. A side the connection has none of its categories on
     * sends nothing.
     */
    private fun memberAssetFlowSeries(
        members: List<LiveMember>,
        assetFlowRequest: LiveDataRequest.AssetFlowSeries,
        runHours: List<Double>,
        dataSetCache: MutableMap<DataSet, Map<Instant, Double>>,
        timeParameters: J_TimeParameters,
    ): List<LiveTimeSeries> =
        members.flatMap { member ->
            val active = selectActiveCategories(member.liveData, assetFlowRequest.assetFlowCategories)
            listOf(AssetFlowSide.CONSUMPTION, AssetFlowSide.PRODUCTION).mapNotNull { side ->
                val onSide = active.filter { (_, dtoCategory) -> dtoCategory.side == side }
                if (onSide.isEmpty()) return@mapNotNull null
                val perCategory = onSide.map { (engineCategory, _) ->
                    assetFlowValues(member.liveData, engineCategory, runHours, dataSetCache, timeParameters)
                }
                LiveTimeSeries(
                    runHours.indices.map { i -> perCategory.sumOf { values -> values[i] } },
                    TimeSeriesMeta.GridConnectionAssetFlowMeta(
                        member.gridConnectionId,
                        member.name,
                        onSide.map { (_, dtoCategory) -> dtoCategory },
                    ),
                )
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
