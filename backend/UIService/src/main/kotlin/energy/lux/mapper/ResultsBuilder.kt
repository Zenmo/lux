package energy.lux.mapper

import energy.lux.dto.*
import energy.lux.engine.EnergyModel
import energy.lux.engine.GridNode
import energy.lux.engine.actors.EnergyCoop
import energy.lux.engine.dataclasses.J_RapidRunData
import energy.lux.engine.dataclasses.J_TimeParameters
import energy.lux.engine.datastructures.ZeroAccumulator
import energy.lux.engine.gis.GIS_Building
import energy.lux.engine.gridconnections.GridConnection
import energy.lux.engine.optionlists.OL_AssetFlowCategories
import energy.lux.engine.optionlists.OL_EnergyCarriers
import energy.lux.uiservices.charts.Co2Chart
import energy.lux.uiservices.charts.ConnectionCostsChart
import energy.lux.uiservices.charts.EnergyCostsChart
import energy.lux.uiservices.charts.LoadDurationCurveChart
import energy.lux.uiservices.charts.NetLoadHeatmapChart
import energy.lux.uiservices.charts.ProfilesChart
import energy.lux.uiservices.charts.SankeyChart
import energy.lux.uiservices.charts.TotalsChart
import energy.lux.uiservices.maplayers.CongestionLayer
import energy.lux.uiservices.maplayers.ElectricityConsumptionLayer
import energy.lux.uiservices.results.RapidRunSerializer

private const val HOURS_PER_DAY = 24.0

/**
 * Builds strongly-typed sub-DTOs for results payloads.
 */
class ResultsBuilder {

    fun timeParametersDto(energyModel: EnergyModel): TimeParametersDto {
        val timeParameters = energyModel.p_timeParameters ?: return TimeParametersDto()

        return TimeParametersDto(
            timeStep_h = finiteOrNull(timeParameters.timeStep_h),
            runStartTime_h = finiteOrNull(timeParameters.runStartTime_h),
            runEndTime_h = finiteOrNull(timeParameters.runEndTime_h),
            steps = timeParameters.numberOfTimeSteps,
            startYear = timeParameters.startYear,
        )
    }

    fun resultsKpis(energyModel: EnergyModel): ResultsKpis {
        val closure = energyModel.v_totalEnergyImport_MWh + energyModel.v_totalEnergyProduced_MWh -
            (energyModel.v_totalEnergyExport_MWh + energyModel.v_totalEnergyConsumed_MWh + energyModel.v_totalDeltaStoredEnergy_MWh)
        return ResultsKpis(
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

    fun rapidRunResultsKpis(rapidRunData: J_RapidRunData?): ResultsKpis {
        if (rapidRunData == null) return ResultsKpis()
        val consumedElectricity = rapidRunData.totalElectricityConsumed_MWh
        val producedElectricity = rapidRunData.totalElectricityProduced_MWh
        val consumedEnergy = rapidRunData.totalEnergyConsumed_MWh
        val selfConsumedEnergy = rapidRunData.totalEnergySelfConsumed_MWh
        val selfConsumedElectricity = rapidRunData.totalElectricitySelfConsumed_MWh
        return ResultsKpis(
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

    fun profiles(rapidRunData: J_RapidRunData, timeParameters: J_TimeParameters, members: List<GridConnection> = emptyList()): Profiles =
        ProfilesChart.of(rapidRunData, timeParameters, members)

    fun nodeProfiles(gridNode: GridNode, timeParameters: J_TimeParameters): Profiles =
        ProfilesChart.ofGridNode(nodeBalanceAccumulator(gridNode), timeParameters)

    fun totals(rapidRunData: J_RapidRunData, timeParameters: J_TimeParameters, group: Boolean): Totals =
        TotalsChart.of(rapidRunData, timeParameters, group)

    fun netLoadHeatmap(
        balance: ZeroAccumulator?,
        timeStep_h: Double,
        netLoad: NetLoadGrowthPotentialDto?,
        household: Boolean = false,
    ): NetLoadHeatmap =
        NetLoadHeatmapChart.of(
            balance?.timeSeries_kW,
            timeStep_h,
            netLoad?.contractedDeliveryCapacity_kW,
            netLoad?.contractedFeedinCapacity_kW,
            household,
        )

    fun nodeNetLoadHeatmap(gridNode: GridNode, timeStep_h: Double, netLoad: NetLoadGrowthPotentialDto?): NetLoadHeatmap =
        netLoadHeatmap(nodeBalanceAccumulator(gridNode), timeStep_h, netLoad)

    fun sankeyDto(rapidRunData: J_RapidRunData?): SankeyDto? =
        rapidRunData?.let { SankeyChart.of(it) }

    fun netLoadDto(rapidRunData: J_RapidRunData, timeStep_h: Double): NetLoadGrowthPotentialDto =
        LoadDurationCurveChart.of(rapidRunData, timeStep_h)

    /**
     * The group contract numbers of a group of connections, as the engine holds them after the last year run.
     * The current situation is left out when the engine has none for this group.
     */
    fun groupContract(coop: EnergyCoop, timeParameters: J_TimeParameters): GroupContract? {
        val scenario = coop.v_rapidRunData ?: return null
        val currentSituation = coop.v_originalRapidRunData
        return GroupContract(
            delivery = GroupContractDirection(
                scenario = GroupContractValues(
                    groupContractCapacity_kW = finiteOrNull(coop.f_getGroupContractDeliveryCapacity_kW(scenario, timeParameters)),
                    cumulativeIndividualPeak_kW = finiteOrNull(coop.v_cumulativeIndividualPeakDelivery_kW),
                    collectivePeak_kW = finiteOrNull(scenario.peakDelivery_kW),
                    cumulativeContractedCapacity_kW = finiteOrNull(scenario.connectionMetaData?.contractedDeliveryCapacity_kW),
                ),
                currentSituation = currentSituation?.let {
                    GroupContractValues(
                        groupContractCapacity_kW = finiteOrNull(coop.f_getGroupContractDeliveryCapacity_kW(it, timeParameters)),
                        cumulativeIndividualPeak_kW = finiteOrNull(coop.v_cumulativeIndividualPeakDeliveryOriginal_kW),
                        collectivePeak_kW = finiteOrNull(it.peakDelivery_kW),
                        cumulativeContractedCapacity_kW = finiteOrNull(it.connectionMetaData?.contractedDeliveryCapacity_kW),
                    )
                },
            ),
            feedin = GroupContractDirection(
                scenario = GroupContractValues(
                    groupContractCapacity_kW = finiteOrNull(coop.f_getGroupContractFeedinCapacity_kW(scenario, timeParameters)),
                    cumulativeIndividualPeak_kW = finiteOrNull(coop.v_cumulativeIndividualPeakFeedin_kW),
                    collectivePeak_kW = finiteOrNull(scenario.peakFeedin_kW),
                    cumulativeContractedCapacity_kW = finiteOrNull(scenario.connectionMetaData?.contractedFeedinCapacity_kW),
                ),
                currentSituation = currentSituation?.let {
                    GroupContractValues(
                        groupContractCapacity_kW = finiteOrNull(coop.f_getGroupContractFeedinCapacity_kW(it, timeParameters)),
                        cumulativeIndividualPeak_kW = finiteOrNull(coop.v_cumulativeIndividualPeakFeedinOriginal_kW),
                        collectivePeak_kW = finiteOrNull(it.peakFeedin_kW),
                        cumulativeContractedCapacity_kW = finiteOrNull(it.connectionMetaData?.contractedFeedinCapacity_kW),
                    )
                },
            ),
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

    fun nodeResultsLoadDto(gridNode: GridNode, timeParameters: J_TimeParameters): NetLoadGrowthPotentialDto? =
        LoadDurationCurveChart.ofGridNode(gridNode, timeParameters)

    fun co2Dto(energyModel: EnergyModel, rapidRunData: J_RapidRunData): Co2Dto =
        Co2Chart.of(energyModel, rapidRunData)

    fun nodeCo2Dto(energyModel: EnergyModel, gridNode: GridNode): Co2Dto? =
        Co2Chart.ofGridNode(energyModel, gridNode)

    /**
     * What the cost charts of a connection compare with: its current situation, as the model keeps it for a
     * company that delivered its own data. While the scenario still is that current situation there is
     * nothing to compare.
     */
    fun currentSituationOf(gridConnection: GridConnection): Pair<CurrentSituation, J_RapidRunData?> {
        val currentSituation = gridConnection.v_originalRapidRunData ?: return CurrentSituation.NOT_KEPT to null
        return if (currentSituation === gridConnection.v_rapidRunData) {
            CurrentSituation.SAME_AS_SCENARIO to null
        } else {
            CurrentSituation.COMPARED to currentSituation
        }
    }

    /**
     * What the cost charts of a group compare with. A group has a current situation when every member has
     * one, and it is the same as the scenario as long as that goes for every member.
     */
    fun currentSituationOf(coop: EnergyCoop, members: List<GridConnection>): Pair<CurrentSituation, J_RapidRunData?> {
        val currentSituation = coop.v_originalRapidRunData ?: return CurrentSituation.NOT_KEPT to null
        val unchanged = members.filter { it.v_isActive }.all { it.v_originalRapidRunData === it.v_rapidRunData }
        return if (unchanged) CurrentSituation.SAME_AS_SCENARIO to null else CurrentSituation.COMPARED to currentSituation
    }

    fun modelCostsDto(
        energyModel: EnergyModel,
        rapidRunData: J_RapidRunData,
        comparison: Pair<CurrentSituation, J_RapidRunData?> = CurrentSituation.NOT_KEPT to null,
        connection: ConnectionCosts? = null,
    ): ModelCostsDto {
        val tariffsAvailable = energyModel.avgc_data.economicAVGC()?.gridOperatorTariffs != null
        val energy = energyCostsDto(energyModel, rapidRunData, comparison.second)
        return ModelCostsDto(
            tariffsAvailable = tariffsAvailable,
            currentSituation = comparison.first,
            energy = energy,
            capexOpex = capexOpexDto(energyModel, rapidRunData),
            connection = connection,
            total = totalCostsDto(energyModel, rapidRunData, connection?.total?.scenario_eur, energy),
        )
    }

    fun areaCostsDto(energyModel: EnergyModel, rapidRunData: J_RapidRunData): ModelCostsDto =
        modelCostsDto(energyModel, rapidRunData, connection = ConnectionCostsChart.ofConnections(energyModel, energyModel.c_gridConnections, false))

    /**
     * The costs of the group of an energy hub: those of [groupCostsDto], with every member charged on its own,
     * plus the same with a group contract (GTO) for the large members and the small ones charged on their own.
     */
    fun energyHubCostsDto(
        energyModel: EnergyModel,
        coop: EnergyCoop,
        members: List<GridConnection>,
        comparison: Pair<CurrentSituation, J_RapidRunData?>,
    ): ModelCostsDto {
        val rapidRunData = coop.v_rapidRunData
        val costs = groupCostsDto(energyModel, coop, members, comparison)
        val energy = costs.energy ?: return costs
        val connectionGto = ConnectionCostsChart.ofGroup(energyModel, coop, members)
        val connectionGto_eurpyr = ConnectionCostsChart.smallMembersTotal_eur(energyModel, members)?.let { (connectionGto?.total?.scenario_eur ?: 0.0) + it }
        return costs.copy(
            connectionGto = connectionGto,
            totalGto = totalCostsDto(energyModel, rapidRunData, connectionGto_eurpyr, energy),
        )
    }

    fun groupCostsDto(
        energyModel: EnergyModel,
        coop: EnergyCoop,
        members: List<GridConnection>,
        comparison: Pair<CurrentSituation, J_RapidRunData?>,
    ): ModelCostsDto =
        modelCostsDto(energyModel, coop.v_rapidRunData, comparison, ConnectionCostsChart.ofConnections(energyModel, members, comparison.first == CurrentSituation.COMPARED))

    fun gcCostsDto(
        energyModel: EnergyModel,
        rapidRunData: J_RapidRunData,
        comparison: Pair<CurrentSituation, J_RapidRunData?> = CurrentSituation.NOT_KEPT to null,
    ): ModelCostsDto {
        val tariffsAvailable = energyModel.avgc_data.economicAVGC()?.gridOperatorTariffs != null
        val energy = energyCostsDto(energyModel, rapidRunData, comparison.second)
        val capexOpex = capexOpexDto(energyModel, rapidRunData)
        val connection = connectionCostsDto(energyModel, rapidRunData, comparison.second)
        val total = totalCostsDto(energyModel, rapidRunData, connection?.total?.scenario_eur, energy)
        return ModelCostsDto(
            tariffsAvailable = tariffsAvailable,
            currentSituation = comparison.first,
            energy = energy,
            capexOpex = capexOpex,
            connection = connection,
            total = total,
        )
    }

    fun energyCostsDto(energyModel: EnergyModel, rapidRunData: J_RapidRunData, currentSituation: J_RapidRunData?): EnergyCosts =
        EnergyCostsChart.of(energyModel, rapidRunData, currentSituation)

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

    fun connectionCostsDto(energyModel: EnergyModel, rapidRunData: J_RapidRunData, currentSituation: J_RapidRunData?): ConnectionCosts? =
        ConnectionCostsChart.of(energyModel, rapidRunData, currentSituation)

    fun totalCostsDto(
        energyModel: EnergyModel,
        rapidRunData: J_RapidRunData,
        connection_eurpyr: Double?,
        energy: EnergyCosts,
    ): TotalCostsDto {
        val energy_eurpyr = energy.variant(EnergyCostVat.INCLUDING_VAT).allCarriers.netCosts.scenario_eur ?: 0.0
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
        return TotalCostsDto(
            energy_eurpyr = finiteOrNull(energy_eurpyr),
            connection_eurpyr = finiteOrNull(connection_eurpyr),
            capexOpex_eurpyr = finiteOrNull(capexOpex_eurpyr),
            total_eurpyr = finiteOrNull(energy_eurpyr + (connection_eurpyr ?: 0.0) + capexOpex_eurpyr),
        )
    }

    fun gridConnectionSummary(gridConnection: GridConnection): GridConnectionSummary {
        val connectionRapidRun = gridConnection.rapidRunData
        return GridConnectionSummary(
            id = gridConnection.p_gridConnectionID ?: "",
            name = gridConnection.displayName,
            scope = gridConnection.scope?.toString() ?: "",
            active = gridConnection.v_isActive,
            type = gridConnection.javaClass.simpleName,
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

    fun gridNodeSummary(gridNode: GridNode): GridNodeSummary {
        val accumulator = nodeBalanceAccumulator(gridNode)
        return GridNodeSummary(
            id = gridNode.p_gridNodeID ?: "",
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
            offtakeLoad_fr = CongestionLayer.offtakeLoadOf(gridNode),
            feedinLoad_fr = CongestionLayer.feedinLoadOf(gridNode),
        )
    }

    fun buildingSummary(building: GIS_Building): BuildingSummary =
        BuildingSummary(
            id = building.p_id ?: "",
            consumed_MWh = ElectricityConsumptionLayer.consumedOf(building),
            offtakeLoad_fr = CongestionLayer.offtakeLoadOf(building),
            feedinLoad_fr = CongestionLayer.feedinLoadOf(building),
        )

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
