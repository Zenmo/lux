package energy.lux.service

import com.anylogic.engine.analysis.DataSet
import energy.lux.dto.AssetFlowCategory
import energy.lux.dto.Direction
import energy.lux.dto.EnergyCarrier
import energy.lux.dto.LiveDataEvent
import energy.lux.dto.LiveDataRequest
import energy.lux.dto.LiveTimeSeries
import energy.lux.engine.dataclasses.J_LiveData
import energy.lux.engine.dataclasses.J_TimeParameters
import energy.lux.engine.datastructures.J_DataSetMap
import energy.lux.engine.optionlists.OL_AssetFlowCategories
import energy.lux.engine.optionlists.OL_EnergyCarriers
import kotlin.time.toKotlinDuration
import kotlin.time.toKotlinInstant

/**
 * Builds [LiveDataEvent]s from one `J_LiveData`.
 *
 * Datasets created mid-run are back-filled, so they are not index-aligned with each other: every
 * dataset is looked up by its x value (hours since the run start), and a missing x reads as 0.
 */
internal object LiveDataReader {
    /** x of the latest retained point, or null when the buffer is empty. */
    fun latestX(liveData: J_LiveData): Double? {
        val axis = liveData.data_totalDemand_kW
        return if (axis.size() == 0) null else axis.getX(axis.size() - 1)
    }

    /**
     * The points after [afterX] (exclusive), or — when [afterX] is null — the points at or after
     * [fromX] (inclusive, clamped to the oldest retained point), or only the latest point when both
     * are null. Null when the buffer is empty or holds nothing new.
     *
     * `afterX` wins over `fromX`: once a cursor exists, the initial bound no longer applies.
     */
    fun read(
        liveData: J_LiveData,
        timeParameters: J_TimeParameters,
        request: LiveDataRequest,
        afterX: Double?,
        fromX: Double?,
    ): LiveDataEvent? {
        val axis = liveData.data_totalDemand_kW
        if (axis.size() == 0) return null
        val oldestX = axis.getX(0)
        val xs = when {
            afterX != null -> axisXs(axis).filter { it > afterX }
            fromX != null -> axisXs(axis).filter { it >= maxOf(fromX, oldestX) }
            else -> listOf(axis.getX(axis.size() - 1))
        }
        if (xs.isEmpty()) return null

        val cache = HashMap<DataSet, Map<Double, Double>>()
        val series = ArrayList<LiveTimeSeries>()
        series.addAll(carrierSeries(liveData, request, xs, cache))
        series.addAll(assetFlowSeries(liveData, request, xs, cache))

        return LiveDataEvent(
            scope = request.scope,
            id = request.id,
            timeStamp = timeParameters.instantOfRunHour(xs.first()).toKotlinInstant(),
            timeStep = timeParameters.timeStep.toKotlinDuration(),
            timeSeries = series,
        )
    }

    private fun axisXs(axis: DataSet): List<Double> =
        (0 until axis.size()).map(axis::getX)

    private fun carrierSeries(
        liveData: J_LiveData,
        request: LiveDataRequest,
        xs: List<Double>,
        cache: MutableMap<DataSet, Map<Double, Double>>,
    ): List<LiveTimeSeries> {
        val carriers = (request.energyCarriers ?: EnergyCarrier.entries.toSet()).mapNotNull { selected ->
            val engine = OL_EnergyCarriers.valueOf(selected.name)
            if (liveData.activeEnergyCarriers.contains(engine)) engine to selected else null
        }
        return request.directions.flatMap { direction ->
            if (request.groupByEnergyCarrier) {
                carriers.map { (engine, dto) ->
                    LiveTimeSeries(xs.map { x -> flow(liveData, cache, direction, engine, x) }, dto, direction, null)
                }
            } else {
                listOf(
                    LiveTimeSeries(
                        xs.map { x -> carriers.sumOf { (engine, _) -> flow(liveData, cache, direction, engine, x) } },
                        null,
                        direction,
                        null,
                    )
                )
            }
        }
    }

    private fun flow(
        liveData: J_LiveData,
        cache: MutableMap<DataSet, Map<Double, Double>>,
        direction: Direction,
        carrier: OL_EnergyCarriers,
        x: Double,
    ): Double {
        val demand = lookup(typed(liveData.dsm_liveDemand_kW), carrier, x, cache)
        val supply = lookup(typed(liveData.dsm_liveSupply_kW), carrier, x, cache)
        return when (direction) {
            Direction.CONSUMPTION -> demand
            Direction.PRODUCTION -> supply
            // Only electric batteries break the demand − supply identity (their charge and discharge
            // are neither consumption nor production), and they only affect electricity.
            Direction.DELIVERY ->
                if (carrier == OL_EnergyCarriers.ELECTRICITY) {
                    indexed(cache, liveData.data_liveElectricityBalance_kW)[x] ?: 0.0
                } else {
                    demand - supply
                }
        }
    }

    private fun assetFlowSeries(
        liveData: J_LiveData,
        request: LiveDataRequest,
        xs: List<Double>,
        cache: MutableMap<DataSet, Map<Double, Double>>,
    ): List<LiveTimeSeries> {
        val categories = request.assetFlowCategories.mapNotNull { selected ->
            val engine = OL_AssetFlowCategories.valueOf(selected.name)
            if (liveData.assetsMetaData.activeAssetFlows.contains(engine)) engine to selected else null
        }
        fun valuesOf(category: OL_AssetFlowCategories): List<Double> {
            val assetFlows = typed<OL_AssetFlowCategories>(liveData.dsm_liveAssetFlows_kW)
            val byX = if (assetFlows.keySet().contains(category)) {
                indexed(cache, assetFlows.get(category))
            } else {
                emptyMap()
            }
            return xs.map { byX[it] ?: 0.0 }
        }
        return if (request.groupByAssetFlowCategory) {
            categories.map { (engine, dto) -> LiveTimeSeries(valuesOf(engine), null, null, dto) }
        } else if (categories.isEmpty()) {
            emptyList()
        } else {
            val grouped = categories.map { (engine, _) -> valuesOf(engine) }
            listOf(LiveTimeSeries(xs.indices.map { i -> grouped.sumOf { it[i] } }, null, null, null))
        }
    }

    private fun lookup(
        map: J_DataSetMap<OL_EnergyCarriers>,
        carrier: OL_EnergyCarriers,
        x: Double,
        cache: MutableMap<DataSet, Map<Double, Double>>,
    ): Double {
        if (!map.keySet().contains(carrier)) return 0.0
        return indexed(cache, map.get(carrier))[x] ?: 0.0
    }

    private fun indexed(cache: MutableMap<DataSet, Map<Double, Double>>, dataSet: DataSet): Map<Double, Double> =
        cache.getOrPut(dataSet) { (0 until dataSet.size()).associate { dataSet.getX(it) to dataSet.getY(it) } }

    /** The engine declares these maps raw; their keys are the enum of the call site. */
    @Suppress("UNCHECKED_CAST")
    private fun <E : Enum<E>> typed(map: J_DataSetMap<*>): J_DataSetMap<E> = map as J_DataSetMap<E>
}
