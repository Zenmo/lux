package energy.lux.mapper

import energy.lux.dto.*
import energy.lux.engine.EnergyModel
import energy.lux.engine.GridNode
import energy.lux.engine.dataclasses.J_RapidRunData
import energy.lux.engine.dataclasses.J_TimeParameters
import energy.lux.engine.datastructures.J_AccumulatorMap
import energy.lux.engine.J_LoadDurationCurves
import energy.lux.engine.J_PeakWindows
import energy.lux.engine.datastructures.ZeroAccumulator
import energy.lux.engine.gridconnections.GCHouse
import energy.lux.engine.gridconnections.GridConnection
import energy.lux.engine.optionlists.OL_AssetFlowCategories
import energy.lux.engine.optionlists.OL_EnergyCarriers
import energy.lux.engine.utils.LUXMath
import energy.lux.uiservices.results.RapidRunSerializer
import java.util.ArrayList

private const val HOURS_PER_DAY = 24.0

/**
 * Builds strongly-typed sub-DTOs for results, scope, and coop payloads.
 */
class ResultsBuilder {

    fun timeParametersDto(energyModel: EnergyModel): TimeParametersDto {
        val timeParameters = energyModel.p_timeParameters ?: return TimeParametersDto()
        val timeStep_h = timeParameters.timeStep_h
        val runStartTime_h = timeParameters.runStartTime_h
        val runEndTime_h = timeParameters.runEndTime_h
        val steps = if (timeStep_h > 0) Math.round((runEndTime_h - runStartTime_h) / timeStep_h).toInt() else 0
        return TimeParametersDto(
            timeStep_h = finiteOrNull(timeStep_h),
            runStartTime_h = finiteOrNull(runStartTime_h),
            runEndTime_h = finiteOrNull(runEndTime_h),
            steps = steps,
            startYear = timeParameters.startYear,
        )
    }

    fun resultsKpisDto(energyModel: EnergyModel): ResultsKpisDto {
        val closure = energyModel.v_totalEnergyImport_MWh + energyModel.v_totalEnergyProduced_MWh -
            (energyModel.v_totalEnergyExport_MWh + energyModel.v_totalEnergyConsumed_MWh + energyModel.v_totalDeltaStoredEnergy_MWh)
        return ResultsKpisDto(
            totalEnergyProduced_MWh = finiteOrNull(energyModel.v_totalEnergyProduced_MWh),
            totalEnergyConsumed_MWh = finiteOrNull(energyModel.v_totalEnergyConsumed_MWh),
            totalEnergyImport_MWh = finiteOrNull(energyModel.v_totalEnergyImport_MWh),
            totalEnergyExport_MWh = finiteOrNull(energyModel.v_totalEnergyExport_MWh),
            totalEnergyCurtailed_MWh = finiteOrNull(energyModel.v_totalEnergyCurtailed_MWh),
            totalElectricityProduced_MWh = finiteOrNull(energyModel.v_totalElectricityProduced_MWh),
            totalElectricityConsumed_MWh = finiteOrNull(energyModel.v_totalElectricityConsumed_MWh),
            totalElectricitySelfConsumed_MWh = finiteOrNull(energyModel.v_totalElectricitySelfConsumed_MWh),
            individualSelfConsumption_fr = finiteOrNull(energyModel.v_individualSelfConsumption_fr),
            collectiveSelfConsumption_fr = finiteOrNull(energyModel.v_collectiveSelfConsumption_fr),
            individualSelfSufficiency_fr = finiteOrNull(energyModel.v_individualSelfSufficiency_fr),
            totalEnergySelfConsumed_MWh = finiteOrNull(energyModel.v_totalEnergySelfConsumed_MWh),
            modelSelfConsumption_fr = finiteOrNull(energyModel.v_modelSelfConsumption_fr),
            modelSelfSufficiency_fr = finiteOrNull(energyModel.v_modelSelfSufficiency_fr),
            batteryStoredEnergyDelta_MWh = finiteOrNull(energyModel.v_batteryStoredEnergyDeltaSinceStart_MWh),
            energyBalanceClosure_MWh = finiteOrNull(closure),
        )
    }

    fun rapidRunResultsKpisDto(rapidRunData: J_RapidRunData?): ResultsKpisDto? {
        if (rapidRunData == null) return null
        val consumedElectricity = rapidRunData.totalElectricityConsumed_MWh
        val producedElectricity = rapidRunData.totalElectricityProduced_MWh
        val consumedEnergy = rapidRunData.totalEnergyConsumed_MWh
        val selfConsumedEnergy = rapidRunData.totalEnergySelfConsumed_MWh
        val selfConsumedElectricity = rapidRunData.totalElectricitySelfConsumed_MWh
        return ResultsKpisDto(
            totalEnergyProduced_MWh = finiteOrNull(rapidRunData.totalEnergyProduced_MWh),
            totalEnergyConsumed_MWh = finiteOrNull(consumedEnergy),
            totalEnergyImport_MWh = finiteOrNull(rapidRunData.totalEnergyImport_MWh),
            totalEnergyExport_MWh = finiteOrNull(rapidRunData.totalEnergyExport_MWh),
            totalEnergyCurtailed_MWh = finiteOrNull(rapidRunData.totalEnergyCurtailed_MWh),
            totalElectricityProduced_MWh = finiteOrNull(producedElectricity),
            totalElectricityConsumed_MWh = finiteOrNull(consumedElectricity),
            totalElectricitySelfConsumed_MWh = finiteOrNull(selfConsumedElectricity),
            individualSelfConsumption_fr = null,
            collectiveSelfConsumption_fr = if (producedElectricity > 0) finiteOrNull(selfConsumedElectricity / producedElectricity) else null,
            individualSelfSufficiency_fr = null,
            totalEnergySelfConsumed_MWh = finiteOrNull(selfConsumedEnergy),
            modelSelfConsumption_fr = if (producedElectricity > 0) finiteOrNull(selfConsumedElectricity / producedElectricity) else null,
            modelSelfSufficiency_fr = if (consumedEnergy > 0) finiteOrNull(selfConsumedEnergy / consumedEnergy) else null,
            batteryStoredEnergyDelta_MWh = null,
            energyBalanceClosure_MWh = null,
        )
    }

    fun scopeKpisDto(rapidRunData: J_RapidRunData?): ScopeKpisDto? {
        if (rapidRunData == null) return null
        return ScopeKpisDto(
            produced_MWh = finiteOrNull(rapidRunData.totalElectricityProduced_MWh),
            consumed_MWh = finiteOrNull(rapidRunData.totalElectricityConsumed_MWh),
            import_MWh = finiteOrNull(rapidRunData.totalEnergyImport_MWh),
            export_MWh = finiteOrNull(rapidRunData.totalEnergyExport_MWh),
            peakDelivery_kW = finiteOrNull(rapidRunData.peakDelivery_kW),
            peakFeedin_kW = finiteOrNull(rapidRunData.peakFeedin_kW),
            selfConsumed_MWh = finiteOrNull(rapidRunData.totalEnergySelfConsumed_MWh),
            curtailed_MWh = finiteOrNull(rapidRunData.totalEnergyCurtailed_MWh),
        )
    }

    fun weekSliceDto(
        production: J_AccumulatorMap<*>?,
        consumption: J_AccumulatorMap<*>?,
        flows: J_AccumulatorMap<OL_AssetFlowCategories>? = null,
        rapidRunData: J_RapidRunData? = null,
    ): WeekSliceDto {
        @Suppress("UNCHECKED_CAST")
        val productionMap = production as? J_AccumulatorMap<OL_EnergyCarriers>
        @Suppress("UNCHECKED_CAST")
        val consumptionMap = consumption as? J_AccumulatorMap<OL_EnergyCarriers>
        val productionAcc = productionMap?.get(OL_EnergyCarriers.ELECTRICITY)
        val consumptionAcc = consumptionMap?.get(OL_EnergyCarriers.ELECTRICITY)
        val productionSeries = seriesOf(productionAcc)
        val consumptionSeries = seriesOf(consumptionAcc)
        val flowDtos = mutableListOf<WeekFlowDto>()
        if (flows != null && rapidRunData != null) {
            for (flowCategory in rapidRunData.assetsMetaData.activeAssetFlows) {
                val accumulator = flows.get(flowCategory) ?: continue
                val series = seriesOf(accumulator)
                flowDtos.add(WeekFlowDto(flowCategory.toString(), series?.toList()))
            }
        }
        return WeekSliceDto(
            production_kW = productionSeries?.toList(),
            consumption_kW = consumptionSeries?.toList(),
            flows = flowDtos,
        )
    }

    /**
     * The week on the summer side: the week of highest feed-in, cut out of the year data. Without a full-year
     * profile there is nothing to cut it from, and it is the engine's fixed summer week.
     */
    fun summerWeekDto(rapidRunData: J_RapidRunData): WeekSliceDto {
        val peakWeeks = peakWeeksOf(rapidRunData)
            ?: return weekSliceDto(
                rapidRunData.am_summerWeekProductionAccumulators_kW,
                rapidRunData.am_summerWeekConsumptionAccumulators_kW,
                rapidRunData.am_assetFlowsSummerWeek_kW,
                rapidRunData,
            )
        return peakWeekSliceDto(rapidRunData, peakWeeks.feedinWeekStart_h)
    }

    /** The week on the winter side: the week of highest offtake. See [summerWeekDto]. */
    fun winterWeekDto(rapidRunData: J_RapidRunData): WeekSliceDto {
        val peakWeeks = peakWeeksOf(rapidRunData)
            ?: return weekSliceDto(
                rapidRunData.am_winterWeekProductionAccumulators_kW,
                rapidRunData.am_winterWeekConsumptionAccumulators_kW,
                rapidRunData.am_assetFlowsWinterWeek_kW,
                rapidRunData,
            )
        return peakWeekSliceDto(rapidRunData, peakWeeks.deliveryWeekStart_h)
    }

    /**
     * One connection's part of its group's two weeks. The days are the group's, so the connections of a group
     * add up to the group's own weeks.
     */
    fun memberWeeks(member: J_RapidRunData?, group: J_RapidRunData): Pair<WeekSlice, WeekSlice> {
        if (member == null) return WeekSlice() to WeekSlice()
        val peakWeeks = peakWeeksOf(group)
        if (peakWeeks == null) {
            return memberWeek(member.am_summerWeekProductionAccumulators_kW, member.am_summerWeekConsumptionAccumulators_kW) to
                memberWeek(member.am_winterWeekProductionAccumulators_kW, member.am_winterWeekConsumptionAccumulators_kW)
        }
        if (!member.storeTotalAssetFlows) return WeekSlice() to WeekSlice()
        return memberPeakWeek(member, peakWeeks.feedinWeekStart_h) to memberPeakWeek(member, peakWeeks.deliveryWeekStart_h)
    }

    /** Where the peak weeks and peak days of a scope start. Null when it has no electricity balance. */
    fun peakWindowsDto(rapidRunData: J_RapidRunData?): PeakWindowsDto? =
        peakWindowsOf(rapidRunData)?.let(::peakWindowsDto)

    /** The same for a grid node, from its own balance. Null before the first rapid run. */
    fun nodePeakWindowsDto(gridNode: GridNode): PeakWindowsDto? {
        val accumulator = nodeBalanceAccumulator(gridNode)
        if (accumulator == null || !accumulator.hasTimeSeries) return null
        return peakWindowsDto(J_PeakWindows(accumulator.timeSeries_kW, accumulator.signalResolution_h))
    }

    private fun peakWindowsDto(peakWindows: J_PeakWindows): PeakWindowsDto =
        PeakWindowsDto(
            deliveryWeekStart_h = finiteOrNull(peakWindows.deliveryWeekStart_h),
            deliveryDayStart_h = finiteOrNull(peakWindows.deliveryDayStart_h),
            feedinWeekStart_h = finiteOrNull(peakWindows.feedinWeekStart_h),
            feedinDayStart_h = finiteOrNull(peakWindows.feedinDayStart_h),
        )

    private fun peakWindowsOf(rapidRunData: J_RapidRunData?): J_PeakWindows? {
        if (rapidRunData == null) return null
        val balance = rapidRunData.am_totalBalanceAccumulators_kW?.get(OL_EnergyCarriers.ELECTRICITY)
        if (balance == null || !balance.hasTimeSeries) return null
        return rapidRunData.peakWindows
    }

    /** The peak weeks of a scope whose week blocks are peak weeks. Null when they are the fixed weeks. */
    private fun peakWeeksOf(rapidRunData: J_RapidRunData): J_PeakWindows? =
        if (rapidRunData.storeTotalAssetFlows) peakWindowsOf(rapidRunData) else null

    /** One week of the year: every device, and the devices that use and that supply electricity added up. */
    private fun peakWeekSliceDto(rapidRunData: J_RapidRunData, start_h: Double): WeekSliceDto {
        val end_h = start_h + J_PeakWindows.WEEK_h
        val flowDtos = mutableListOf<WeekFlowDto>()
        for (flowCategory in rapidRunData.assetsMetaData.activeAssetFlows) {
            rapidRunData.am_assetFlowsAccumulators_kW?.get(flowCategory) ?: continue
            // rounded like the year series, so the week is the same numbers as that stretch of the year
            val series = RapidRunSerializer.roundedSeries(rapidRunData.getAssetFlowProfile_kW(flowCategory, start_h, end_h))
            flowDtos.add(WeekFlowDto(flowCategory.toString(), series?.toList()))
        }
        return WeekSliceDto(
            production_kW = rapidRunData.getElectricityProductionProfile_kW(start_h, end_h).toList(),
            consumption_kW = rapidRunData.getElectricityConsumptionProfile_kW(start_h, end_h).toList(),
            flows = flowDtos,
        )
    }

    private fun memberPeakWeek(member: J_RapidRunData, start_h: Double): WeekSlice {
        val end_h = start_h + J_PeakWindows.WEEK_h
        return WeekSlice(
            production_kW = member.getElectricityProductionProfile_kW(start_h, end_h).toTypedArray(),
            consumption_kW = member.getElectricityConsumptionProfile_kW(start_h, end_h).toTypedArray(),
        )
    }

    private fun memberWeek(production: J_AccumulatorMap<*>?, consumption: J_AccumulatorMap<*>?): WeekSlice {
        @Suppress("UNCHECKED_CAST")
        val productionAccumulator = (production as? J_AccumulatorMap<OL_EnergyCarriers>)?.get(OL_EnergyCarriers.ELECTRICITY)
        @Suppress("UNCHECKED_CAST")
        val consumptionAccumulator = (consumption as? J_AccumulatorMap<OL_EnergyCarriers>)?.get(OL_EnergyCarriers.ELECTRICITY)
        return WeekSlice(
            production_kW = productionAccumulator?.timeSeries_kW?.toTypedArray(),
            consumption_kW = consumptionAccumulator?.timeSeries_kW?.toTypedArray(),
        )
    }

    fun sankeyDto(rapidRunData: J_RapidRunData?): SankeyDto? {
        if (rapidRunData == null) return null
        return SankeyDto(
            selfConsumed_MWh = finiteOrNull(rapidRunData.totalEnergySelfConsumed_MWh),
            importElectricity_MWh = finiteOrNull(RapidRunSerializer.importMWh(rapidRunData, OL_EnergyCarriers.ELECTRICITY)),
            importMethane_MWh = finiteOrNull(RapidRunSerializer.importMWh(rapidRunData, OL_EnergyCarriers.METHANE)),
            importPetroleum_MWh = finiteOrNull(RapidRunSerializer.importMWh(rapidRunData, OL_EnergyCarriers.PETROLEUM_FUEL)),
            importHeat_MWh = finiteOrNull(RapidRunSerializer.importMWh(rapidRunData, OL_EnergyCarriers.HEAT)),
            importHydrogen_MWh = finiteOrNull(RapidRunSerializer.importMWh(rapidRunData, OL_EnergyCarriers.HYDROGEN)),
            exportElectricity_MWh = finiteOrNull(RapidRunSerializer.exportMWh(rapidRunData, OL_EnergyCarriers.ELECTRICITY)),
            exportHydrogen_MWh = finiteOrNull(RapidRunSerializer.exportMWh(rapidRunData, OL_EnergyCarriers.HYDROGEN)),
        )
    }

    fun loadCurveDto(rawSeries: DoubleArray?, timeStep_h: Double): LoadCurveDto =
        LoadCurveDto(
            kW = RapidRunSerializer.downsample(rawSeries, RapidRunSerializer.CURVE_MAX_POINTS)?.toList(),
            hours = if (rawSeries == null || rawSeries.isEmpty()) 0.0 else (rawSeries.size - 1) * timeStep_h,
        )

    fun loadCurveDto(dataSet: com.anylogic.engine.analysis.DataSet?): LoadCurveDto {
        if (dataSet == null || dataSet.size() == 0) {
            return LoadCurveDto(null, 0.0)
        }
        val pointCount = dataSet.size()
        val yValues = DoubleArray(pointCount) { index -> dataSet.getY(index) }
        return LoadCurveDto(
            kW = RapidRunSerializer.downsample(yValues, RapidRunSerializer.CURVE_MAX_POINTS)?.toList(),
            hours = dataSet.getX(pointCount - 1),
        )
    }

    fun netLoadDto(rapidRunData: J_RapidRunData, timeStep_h: Double): NetLoadDto {
        val loadDurationCurves = rapidRunData.loadDurationCurves
        val connectionMetaData = rapidRunData.connectionMetaData
        val flexPotential = rapidRunData.flexPotential
        val growthFactor = flexPotential.first
        val batteryCapacity = flexPotential.second
        return NetLoadDto(
            total = loadCurveDto(loadDurationCurves.loadDuractionCurveTotal_kW, timeStep_h),
            summer = loadCurveDto(loadDurationCurves.ds_loadDurationCurveSummer_kW),
            winter = loadCurveDto(loadDurationCurves.ds_loadDurationCurveWinter_kW),
            daytime = loadCurveDto(loadDurationCurves.ds_loadDurationCurveDaytime_kW),
            nighttime = loadCurveDto(loadDurationCurves.ds_loadDurationCurveNighttime_kW),
            weekday = loadCurveDto(loadDurationCurves.ds_loadDurationCurveWeekday_kW),
            weekend = loadCurveDto(loadDurationCurves.ds_loadDurationCurveWeekend_kW),
            contractedDeliveryCapacity_kW = connectionMetaData?.let { finiteOrNull(it.contractedDeliveryCapacity_kW) },
            contractedFeedinCapacity_kW = connectionMetaData?.let { finiteOrNull(it.contractedFeedinCapacity_kW) },
            deliveryCapacityKnown = connectionMetaData?.contractedDeliveryCapacityKnown,
            feedinCapacityKnown = connectionMetaData?.contractedFeedinCapacityKnown,
            peakDelivery_kW = finiteOrNull(rapidRunData.peakDelivery_kW),
            peakFeedin_kW = finiteOrNull(rapidRunData.peakFeedin_kW),
            growthFactor_fr = if (growthFactor != null && growthFactor.isFinite()) growthFactor else null,
            requiredBatteryCapacity_kWh = if (batteryCapacity != null && batteryCapacity.isFinite()) batteryCapacity else null,
            capacity_kW = null,
        )
    }

    fun nodeLoadDto(gridNode: GridNode, timeParameters: J_TimeParameters): NetLoadDto? {
        val accumulator = RapidRunSerializer.nodeBalanceAcc(gridNode) ?: return null
        val loadDurationCurves = J_LoadDurationCurves(accumulator.timeSeries_kW, timeParameters)
        return NetLoadDto(
            total = loadCurveDto(loadDurationCurves.loadDuractionCurveTotal_kW, timeParameters.timeStep_h),
            summer = loadCurveDto(loadDurationCurves.ds_loadDurationCurveSummer_kW),
            winter = loadCurveDto(loadDurationCurves.ds_loadDurationCurveWinter_kW),
            daytime = loadCurveDto(loadDurationCurves.ds_loadDurationCurveDaytime_kW),
            nighttime = loadCurveDto(loadDurationCurves.ds_loadDurationCurveNighttime_kW),
            weekday = loadCurveDto(loadDurationCurves.ds_loadDurationCurveWeekday_kW),
            weekend = loadCurveDto(loadDurationCurves.ds_loadDurationCurveWeekend_kW),
            contractedDeliveryCapacity_kW = null,
            contractedFeedinCapacity_kW = null,
            deliveryCapacityKnown = null,
            feedinCapacityKnown = null,
            peakDelivery_kW = null,
            peakFeedin_kW = null,
            growthFactor_fr = null,
            requiredBatteryCapacity_kWh = null,
            capacity_kW = finiteOrNull(gridNode.p_capacity_kW),
        )
    }

    /**
     * A node's own chronological balance over the year, `+` offtake and `−` feed-in — the same convention as
     * the model's `yearBalance_kW`, and the only chronological series a transformer has. Null before the
     * first rapid run, when the accumulator behind it does not exist yet.
     */
    fun nodeYearBalanceDto(gridNode: GridNode): List<Double>? =
        nodeBalanceAccumulator(gridNode)?.timeSeries_kW?.toList()

    fun nodeYearBalanceDailyDto(gridNode: GridNode): List<Double>? =
        dailySeriesOf(nodeBalanceAccumulator(gridNode))

    fun yearBalanceDailyDto(rapidRunData: J_RapidRunData?): List<Double>? =
        dailySeriesOf(rapidRunData?.am_totalBalanceAccumulators_kW?.get(OL_EnergyCarriers.ELECTRICITY))

    /**
     * [nodeLoadDto]'s curves for the RESULTS COLUMN, which draws a limit rather than reading a capacity field.
     *
     * A transformer's capacity comes from the grid data, so unlike a connection's contracted capacity it is
     * never an estimate: the envelope is marked KNOWN and the column draws it as a solid line. The peaks are
     * magnitudes, the convention [netLoadDto] uses (`J_RapidRunData.getPeakFeedin_kW` is `max(0, -lowest)`),
     * and not the signed minimum [gridNodeDto] reports.
     */
    fun nodeResultsLoadDto(gridNode: GridNode, timeParameters: J_TimeParameters): NetLoadDto? {
        val curves = nodeLoadDto(gridNode, timeParameters) ?: return null
        val accumulator = RapidRunSerializer.nodeBalanceAcc(gridNode)
        return curves.copy(
            contractedDeliveryCapacity_kW = curves.capacity_kW,
            contractedFeedinCapacity_kW = curves.capacity_kW,
            deliveryCapacityKnown = true,
            feedinCapacityKnown = true,
            peakDelivery_kW = accumulator?.let { finiteOrNull(maxOf(0.0, it.maxPower_kW)) },
            peakFeedin_kW = accumulator?.let { finiteOrNull(maxOf(0.0, -it.minPower_kW)) },
        )
    }

    fun co2Dto(energyModel: EnergyModel, rapidRunData: J_RapidRunData): Co2Dto {
        val carrierOrder = arrayOf(
            OL_EnergyCarriers.ELECTRICITY,
            OL_EnergyCarriers.METHANE,
            OL_EnergyCarriers.PETROLEUM_FUEL,
            OL_EnergyCarriers.HEAT,
            OL_EnergyCarriers.HYDROGEN,
            OL_EnergyCarriers.IRON_POWDER,
        )
        val carrierDtos = mutableListOf<Co2CarrierDto>()
        for (carrier in carrierOrder) {
            if (!rapidRunData.activeConsumptionEnergyCarriers.contains(carrier)) continue
            if (carrier == OL_EnergyCarriers.HEAT && !rapidRunData.assetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.districtHeatDelivery_kW)) continue
            val accumulator = rapidRunData.am_totalBalanceAccumulators_kW?.get(carrier) ?: continue
            carrierDtos.add(co2CarrierDto(energyModel, accumulator, carrier))
        }
        return Co2Dto(carrierDtos)
    }

    fun nodeCo2Dto(energyModel: EnergyModel, gridNode: GridNode): Co2Dto? {
        val accumulator = RapidRunSerializer.nodeBalanceAcc(gridNode) ?: return null
        val carrier =
            if (gridNode.p_energyCarrier == OL_EnergyCarriers.HEAT) OL_EnergyCarriers.HEAT else OL_EnergyCarriers.ELECTRICITY
        return Co2Dto(listOf(co2CarrierDto(energyModel, accumulator, carrier)))
    }

    private fun co2CarrierDto(
        energyModel: EnergyModel,
        accumulator: ZeroAccumulator,
        carrier: OL_EnergyCarriers,
    ): Co2CarrierDto {
        val monthlyKilograms = RapidRunSerializer.monthlyCo2Of(
            energyModel,
            accumulator.timeSeries_kW,
            accumulator.signalResolution_h,
            carrier,
        )
        var totalKilograms = 0.0
        for (monthlyValue in monthlyKilograms) totalKilograms += monthlyValue
        return Co2CarrierDto(carrier.toString(), monthlyKilograms.toList(), finiteOrNull(totalKilograms))
    }

    fun modelCostsDto(energyModel: EnergyModel, rapidRunData: J_RapidRunData): ModelCostsDto {
        val tariffsAvailable = energyModel.avgc_data.economicAVGC()?.gridOperatorTariffs != null
        return ModelCostsDto(
            tariffsAvailable = tariffsAvailable,
            energy = energyCostsDto(energyModel, rapidRunData),
            capexOpex = capexOpexDto(energyModel, rapidRunData),
            connection = null,
            total = null,
        )
    }

    fun gcCostsDto(energyModel: EnergyModel, rapidRunData: J_RapidRunData): ModelCostsDto {
        val tariffsAvailable = energyModel.avgc_data.economicAVGC()?.gridOperatorTariffs != null
        val energy = energyCostsDto(energyModel, rapidRunData)
        val capexOpex = capexOpexDto(energyModel, rapidRunData)
        val connection = connectionCostsDto(energyModel, rapidRunData)
        val total = totalCostsDto(energyModel, rapidRunData, connection)
        return ModelCostsDto(
            tariffsAvailable = tariffsAvailable,
            energy = energy,
            capexOpex = capexOpex,
            connection = connection,
            total = total,
        )
    }

    fun energyCostsDto(energyModel: EnergyModel, rapidRunData: J_RapidRunData): EnergyCostsDto {
        val carrierDtos = mutableListOf<EnergyCostCarrierDto>()
        for (carrier in RapidRunSerializer.EC_ORDER) {
            if (!rapidRunData.activeEnergyCarriers.contains(carrier)) continue
            if (carrier == OL_EnergyCarriers.HEAT && !rapidRunData.assetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.districtHeatDelivery_kW)) continue
            val accumulator = rapidRunData.am_totalBalanceAccumulators_kW?.get(carrier) ?: continue
            val balanceSeries = accumulator.timeSeries_kW
            val resolution_h = accumulator.signalResolution_h
            val importCosts = RapidRunSerializer.f_calculateMonthlyEnergyImportCosts_eur(energyModel, balanceSeries, resolution_h, carrier)
            val exportRevenue = RapidRunSerializer.f_calculateMonthlyEnergyExportRevenue_eur(energyModel, balanceSeries, resolution_h, carrier)
            carrierDtos.add(
                EnergyCostCarrierDto(
                    carrier = carrier.toString(),
                    monthlyImport_eur = importCosts.toList(),
                    monthlyExport_eur = exportRevenue.toList(),
                    totalImport_eur = finiteOrNull(LUXMath.sumArray(importCosts)),
                    totalExport_eur = finiteOrNull(LUXMath.sumArray(exportRevenue)),
                )
            )
        }
        return EnergyCostsDto(carrierDtos)
    }

    fun capexOpexDto(energyModel: EnergyModel, rapidRunData: J_RapidRunData): CapexOpexDto {
        val assetDtos = mutableListOf<CapexOpexAssetDto>()
        val economicData = energyModel.avgc_data.economicAVGC()
        for (assetType in RapidRunSerializer.ASSET_ORDER) {
            if (!rapidRunData.assetsMetaData.activeAssets.contains(assetType)) continue
            val numberOfAssets = rapidRunData.assetsMetaData.getNumberOfActiveAssets(assetType)
            val assetCapacity_kW = rapidRunData.assetsMetaData.getActiveAssetCapacity_kW(assetType)
            val assetExpectedLifeTime_yr = economicData.getAvgAssetLifeTime_yr(assetType)
            var capex_eurpyr = 0.0
            var opex_eurpyr = 0.0
            if (numberOfAssets > 0) {
                capex_eurpyr = (assetCapacity_kW * economicData.getAvgAssetSizeDependentCAPEX_eurpkW(assetType) +
                    numberOfAssets * economicData.getAvgAssetBaseCAPEX_eur(assetType)) / assetExpectedLifeTime_yr
                opex_eurpyr = assetCapacity_kW * economicData.getAvgAssetSizeDependentOPEX_eurpkWpyr(assetType) +
                    numberOfAssets * economicData.getAvgAssetBaseOPEX_eurpyr(assetType)
            }
            assetDtos.add(
                CapexOpexAssetDto(
                    asset = assetType.toString(),
                    count = finiteOrNull(numberOfAssets),
                    capacity_kW = finiteOrNull(assetCapacity_kW),
                    lifetime_yr = finiteOrNull(assetExpectedLifeTime_yr),
                    capex_eurpyr = finiteOrNull(capex_eurpyr),
                    opex_eurpyr = finiteOrNull(opex_eurpyr),
                )
            )
        }
        return CapexOpexDto(assetDtos)
    }

    fun connectionCostsDto(energyModel: EnergyModel, rapidRunData: J_RapidRunData): ConnectionCostsDto? {
        val tariffs = energyModel.avgc_data.economicAVGC()?.gridOperatorTariffs ?: return null
        val accumulator = rapidRunData.am_totalBalanceAccumulators_kW?.get(OL_EnergyCarriers.ELECTRICITY) ?: return null
        val netLoad_kW = accumulator.timeSeries_kW
        val connectionMetaData = rapidRunData.connectionMetaData

        val physical_eurpyr = tariffs.getPhysicalCapacityCost_eurpyr(connectionMetaData)
        val contract_eurpyr = tariffs.getContractCapacityCost_eurpyr(connectionMetaData)
        val monthlyDelivery_kWh = RapidRunSerializer.f_calculateMonthlyElectricityDelivery_kWh(energyModel, netLoad_kW)
        val monthlyPeak_kW = RapidRunSerializer.f_calculateMonthlyPeakElectricityDelivery_kW(energyModel, netLoad_kW)
        val transport_eur = tariffs.getTransportCost_eur(connectionMetaData, LUXMath.sumArray(monthlyDelivery_kWh))
        val peak_eur = tariffs.getMonthlyPeakCost_eur(connectionMetaData, LUXMath.sumArray(monthlyPeak_kW))

        val monthlyTransport_eur = DoubleArray(12) { monthIndex ->
            tariffs.getTransportCost_eur(connectionMetaData, monthlyDelivery_kWh[monthIndex])
        }
        val monthlyPeak_eur = DoubleArray(12) { monthIndex ->
            tariffs.getMonthlyPeakCost_eur(connectionMetaData, monthlyPeak_kW[monthIndex])
        }

        return ConnectionCostsDto(
            physical_eurpyr = finiteOrNull(physical_eurpyr),
            contract_eurpyr = finiteOrNull(contract_eurpyr),
            transport_eur = finiteOrNull(transport_eur),
            peak_eur = finiteOrNull(peak_eur),
            total_eur = finiteOrNull(physical_eurpyr + contract_eurpyr + transport_eur + peak_eur),
            monthlyPhysical_eur = finiteOrNull(physical_eurpyr / 12.0),
            monthlyContract_eur = finiteOrNull(contract_eurpyr / 12.0),
            monthlyTransport_eur = monthlyTransport_eur.toList(),
            monthlyPeak_eur = monthlyPeak_eur.toList(),
        )
    }

    fun totalCostsDto(energyModel: EnergyModel, rapidRunData: J_RapidRunData, connection: ConnectionCostsDto?): TotalCostsDto? {
        if (connection == null || connection.total_eur == null) return null
        val monthlyImport_eur = DoubleArray(12)
        val monthlyExport_eur = DoubleArray(12)
        for (carrier in rapidRunData.activeEnergyCarriers) {
            if (carrier == OL_EnergyCarriers.HEAT && !rapidRunData.assetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.districtHeatDelivery_kW)) continue
            val accumulator = rapidRunData.am_totalBalanceAccumulators_kW?.get(carrier) ?: continue
            val importCosts = RapidRunSerializer.f_calculateMonthlyEnergyImportCosts_eur(energyModel, accumulator.timeSeries_kW, accumulator.signalResolution_h, carrier)
            val exportRevenue = RapidRunSerializer.f_calculateMonthlyEnergyExportRevenue_eur(energyModel, accumulator.timeSeries_kW, accumulator.signalResolution_h, carrier)
            for (monthIndex in 0 until 12) {
                monthlyImport_eur[monthIndex] += importCosts[monthIndex]
                monthlyExport_eur[monthIndex] += exportRevenue[monthIndex]
            }
        }
        var energy_eurpyr = 0.0
        for (monthIndex in 0 until 12) energy_eurpyr += (monthlyImport_eur[monthIndex] - monthlyExport_eur[monthIndex])
        var capexOpex_eurpyr = 0.0
        val economicData = energyModel.avgc_data.economicAVGC()
        for (assetType in RapidRunSerializer.ASSET_ORDER) {
            if (!rapidRunData.assetsMetaData.activeAssets.contains(assetType)) continue
            val count = rapidRunData.assetsMetaData.getNumberOfActiveAssets(assetType)
            if (count > 0) {
                val assetCapacity = rapidRunData.assetsMetaData.getActiveAssetCapacity_kW(assetType)
                capexOpex_eurpyr += (assetCapacity * economicData.getAvgAssetSizeDependentCAPEX_eurpkW(assetType) +
                    count * economicData.getAvgAssetBaseCAPEX_eur(assetType)) / economicData.getAvgAssetLifeTime_yr(assetType)
                capexOpex_eurpyr += assetCapacity * economicData.getAvgAssetSizeDependentOPEX_eurpkWpyr(assetType) +
                    count * economicData.getAvgAssetBaseOPEX_eurpyr(assetType)
            }
        }
        val connection_eurpyr = connection.total_eur ?: 0.0
        return TotalCostsDto(
            energy_eurpyr = finiteOrNull(energy_eurpyr),
            connection_eurpyr = finiteOrNull(connection_eurpyr),
            capexOpex_eurpyr = finiteOrNull(capexOpex_eurpyr),
            total_eurpyr = finiteOrNull(energy_eurpyr + connection_eurpyr + capexOpex_eurpyr),
        )
    }

    fun assetFlowsDto(rapidRunData: J_RapidRunData?, timeParameters: J_TimeParameters?): List<AssetFlowDto> {
        val flows = mutableListOf<AssetFlowDto>()
        if (rapidRunData == null) return flows
        val full = rapidRunData.storeTotalAssetFlows
        val duration_h = if (timeParameters != null) timeParameters.runEndTime_h - timeParameters.runStartTime_h else 0.0
        for (flowCategory in rapidRunData.assetsMetaData.activeAssetFlows) {
            val accumulator = rapidRunData.am_assetFlowsAccumulators_kW?.get(flowCategory) ?: continue
            val series = RapidRunSerializer.roundedSeries(seriesOf(accumulator))
            val resolution = if (series != null && series.isNotEmpty()) finiteOrNull(duration_h / series.size) else null
            flows.add(
                AssetFlowDto(
                    category = flowCategory.toString(),
                    integral_MWh = finiteOrNull(accumulator.integral_MWh),
                    series_kW = series?.toList(),
                    resolution_h = resolution,
                    full = full,
                    dailySeries_kW = dailySeriesOf(accumulator),
                )
            )
        }
        return flows
    }

    /**
     * Every active carrier's year balance, in [RapidRunSerializer.EC_ORDER] (`c_defaultOrderEC`).
     *
     * Two rules from `ChartProfielen.f_getEnergyDataObjectExportMap`: a carrier counts only when it is in
     * `activeEnergyCarriers`, and HEAT only with real district-heat delivery — its accumulator exists
     * whenever a heat asset does, but the original exports heat as an asset flow, not a carrier.
     *
     * Resolution is measured off the array against the run duration, as in [assetFlowsDto].
     */
    fun carrierBalancesDto(rapidRunData: J_RapidRunData?, timeParameters: J_TimeParameters?): List<CarrierBalanceDto> {
        val balances = mutableListOf<CarrierBalanceDto>()
        if (rapidRunData == null) return balances
        val duration_h = if (timeParameters != null) timeParameters.runEndTime_h - timeParameters.runStartTime_h else 0.0
        val hasDistrictHeat = rapidRunData.assetsMetaData.activeAssetFlows
            .contains(OL_AssetFlowCategories.districtHeatDelivery_kW)
        for (carrier in RapidRunSerializer.EC_ORDER) {
            if (!rapidRunData.activeEnergyCarriers.contains(carrier)) continue
            if (carrier == OL_EnergyCarriers.HEAT && !hasDistrictHeat) continue
            val accumulator = rapidRunData.am_totalBalanceAccumulators_kW?.get(carrier) ?: continue
            val series = RapidRunSerializer.roundedSeries(seriesOf(accumulator)) ?: continue
            if (series.isEmpty()) continue
            balances.add(
                CarrierBalanceDto(
                    carrier = carrier.toString(),
                    series_kW = series.toList(),
                    resolution_h = finiteOrNull(duration_h / series.size),
                )
            )
        }
        return balances
    }

    fun gridConnectionDto(gridConnection: GridConnection): ResultsGridConnectionDto {
        val connectionRapidRun = gridConnection.rapidRunData
        return ResultsGridConnectionDto(
            id = gridConnection.p_gridConnectionID,
            scope = gridConnection.scope.toString(),
            active = gridConnection.v_isActive,
            type = gridConnection.javaClass.simpleName,
            energyLabel = gridConnection.p_energyLabel?.toString(),
            eigenOprit = (gridConnection as? GCHouse)?.p_eigenOprit,
            buildYear = if (gridConnection.p_buildYear > 0) gridConnection.p_buildYear else null,
            detailed = gridConnection.p_owner?.p_detailedCompany,
            vehicleCount = gridConnection.c_vehicleAssets.size,
            evCount = gridConnection.c_electricVehicles.size,
            produced_MWh = connectionRapidRun?.let { finiteOrNull(it.totalElectricityProduced_MWh) },
            consumed_MWh = connectionRapidRun?.let { finiteOrNull(it.totalElectricityConsumed_MWh) },
            import_MWh = connectionRapidRun?.let { finiteOrNull(it.totalEnergyImport_MWh) },
            export_MWh = connectionRapidRun?.let { finiteOrNull(it.totalEnergyExport_MWh) },
            peakDelivery_kW = connectionRapidRun?.let { finiteOrNull(it.peakDelivery_kW) },
            peakFeedin_kW = connectionRapidRun?.let { finiteOrNull(it.peakFeedin_kW) },
        )
    }

    fun gridNodeDto(gridNode: GridNode): ResultsGridNodeDto {
        val accumulator = RapidRunSerializer.nodeBalanceAcc(gridNode)
        return ResultsGridNodeDto(
            id = gridNode.p_gridNodeID,
            parentId = gridNode.p_parentNodeID,
            type = gridNode.p_nodeType?.toString(),
            carrier = gridNode.p_energyCarrier?.toString(),
            capacity_kW = finiteOrNull(gridNode.p_capacity_kW),
            import_MWh = finiteOrNull(gridNode.v_totalImport_MWh),
            export_MWh = finiteOrNull(gridNode.v_totalExport_MWh),
            excessImport_MWh = finiteOrNull(gridNode.v_annualExcessImport_MWh),
            excessExport_MWh = finiteOrNull(gridNode.v_annualExcessExport_MWh),
            peakLoad_kW = accumulator?.let { finiteOrNull(it.maxPower_kW) },
            peakFeedin_kW = accumulator?.let { finiteOrNull(it.minPower_kW) },
        )
    }

    fun nodePeriodsDto(gridNode: GridNode): NodePeriodsDto =
        NodePeriodsDto(
            summerWeek = periodDto(gridNode.v_summerWeekImport_MWh, gridNode.v_summerWeekExport_MWh, gridNode.v_summerWeekExcessImport_MWh, gridNode.v_summerWeekExcessExport_MWh),
            winterWeek = periodDto(gridNode.v_winterWeekImport_MWh, gridNode.v_winterWeekExport_MWh, gridNode.v_winterWeekExcessImport_MWh, gridNode.v_winterWeekExcessExport_MWh),
            daytime = periodDto(gridNode.v_daytimeImport_MWh, gridNode.v_daytimeExport_MWh, gridNode.v_daytimeExcessImport_MWh, gridNode.v_daytimeExcessExport_MWh),
            nighttime = periodDto(gridNode.v_nighttimeImport_MWh, gridNode.v_nighttimeExport_MWh, gridNode.v_nighttimeExcessImport_MWh, gridNode.v_nighttimeExcessExport_MWh),
            weekday = periodDto(gridNode.v_weekdayImport_MWh, gridNode.v_weekdayExport_MWh, gridNode.v_weekdayExcessImport_MWh, gridNode.v_weekdayExcessExport_MWh),
            weekend = periodDto(gridNode.v_weekendImport_MWh, gridNode.v_weekendExport_MWh, gridNode.v_weekendExcessImport_MWh, gridNode.v_weekendExcessExport_MWh),
        )

    private fun periodDto(
        import_MWh: Double,
        export_MWh: Double,
        excessImport_MWh: Double,
        excessExport_MWh: Double,
    ): NodePeriodDto =
        NodePeriodDto(
            import_MWh = finiteOrNull(import_MWh),
            export_MWh = finiteOrNull(export_MWh),
            excessImport_MWh = finiteOrNull(excessImport_MWh),
            excessExport_MWh = finiteOrNull(excessExport_MWh),
        )

    private fun seriesOf(accumulator: ZeroAccumulator?): DoubleArray? =
        accumulator?.timeSeries_kW

    private fun dailySeriesOf(accumulator: ZeroAccumulator?): List<Double>? {
        if (accumulator == null || !accumulator.hasTimeSeries) return null
        val dailyAverages = try {
            accumulator.getDataSet(0.0, HOURS_PER_DAY)
        } catch (e: RuntimeException) {
            return null
        }
        return List(dailyAverages.size()) { dailyAverages.getY(it) }
    }

    private fun nodeBalanceAccumulator(gridNode: GridNode): ZeroAccumulator? =
        when (gridNode.p_energyCarrier) {
            OL_EnergyCarriers.ELECTRICITY -> gridNode.acc_annualElectricityBalance_kW
            OL_EnergyCarriers.HEAT -> gridNode.acc_annualHeatBalance_kW
            else -> throw IllegalStateException(
                "grid node ${gridNode.p_gridNodeID} keeps no balance for carrier ${gridNode.p_energyCarrier}",
            )
        }

    private fun finiteOrNull(value: Double?): Double? =
        if (value != null && value.isFinite()) value else null
}
