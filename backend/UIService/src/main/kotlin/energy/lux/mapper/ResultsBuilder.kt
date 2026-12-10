package energy.lux.mapper

import energy.lux.dto.*
import energy.lux.engine.EnergyModel
import energy.lux.engine.GridNode
import energy.lux.engine.actors.EnergyCoop
import energy.lux.engine.dataclasses.J_RapidRunData
import energy.lux.engine.dataclasses.J_TimeParameters
import energy.lux.engine.datastructures.ZeroAccumulator
import energy.lux.engine.gis.GIS_Object
import energy.lux.engine.gridconnections.GridConnection
import energy.lux.engine.optionlists.OL_AssetFlowCategories
import energy.lux.engine.optionlists.OL_EnergyCarriers
import energy.lux.uiservices.charts.CapexMaintenanceChart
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
import energy.lux.uiservices.maplayers.GridImpactLayer
import energy.lux.uiservices.maplayers.SelfConsumptionLayer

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
        members: List<GridConnection>? = null,
    ): ModelCostsDto {
        val tariffsAvailable = energyModel.avgc_data.economicAVGC()?.gridOperatorTariffs != null
        val energy = if (members == null) {
            EnergyCostsChart.of(energyModel, rapidRunData, comparison.second)
        } else {
            EnergyCostsChart.ofConnections(energyModel, members, comparison.first == CurrentSituation.COMPARED)
        }
        val energyChange_eurpyr = energy.variant(EnergyCostVat.EXCLUDING_VAT).allCarriers.netCosts.change_eur
        val saving_eurpyr = if (comparison.first == CurrentSituation.COMPARED) {
            -((energyChange_eurpyr ?: 0.0) + (connection?.total?.change_eur ?: 0.0))
        } else {
            null
        }
        val capexMaintenance = CapexMaintenanceChart.of(energyModel, rapidRunData, comparison.second)
        return ModelCostsDto(
            tariffsAvailable = tariffsAvailable,
            currentSituation = comparison.first,
            energy = energy,
            capexMaintenance = capexMaintenance,
            connection = connection,
            total = totalCostsDto(connection?.total?.scenario_eur, energy, capexMaintenance, saving_eurpyr, connection?.vat_fr ?: 0.0),
        )
    }

    fun areaCostsDto(energyModel: EnergyModel, rapidRunData: J_RapidRunData): ModelCostsDto =
        modelCostsDto(energyModel, rapidRunData, connection = ConnectionCostsChart.ofConnections(energyModel, energyModel.c_gridConnections, false), members = energyModel.c_gridConnections)
            .copy(totalOverTime = groupTotalOverTime(energyModel, energyModel.c_gridConnections, null, rapidRunData))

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
        val costs = groupCostsDto(energyModel, coop, members, comparison)
        // A coop behind one connection of its own already is one connection: no group contract to compare with
        if (coop.p_hasOwnConnection) {
            return costs
        }
        val energy = costs.energy ?: return costs
        val capexMaintenance = costs.capexMaintenance ?: return costs
        val connectionGto = ConnectionCostsChart.ofGroup(energyModel, members)
        val connectionGto_eurpyr = connectionGto?.let { (it.total.scenario_eur ?: 0.0) + (it.smallConnections_eur ?: 0.0) }
        val current = costs.totalOverTime?.firstOrNull { it.run == CostRun.CURRENT }
        val withGto = if (connectionGto == null) null else current?.copy(run = CostRun.CURRENT_WITH_GTO, connection_eurpyr = finiteOrNull(connectionGto_eurpyr), connectionVat_eurpyr = finiteOrNull((connectionGto_eurpyr ?: 0.0) * connectionGto.vat_fr) ?: 0.0)
        return costs.copy(
            connectionGto = connectionGto,
            totalGto = totalCostsDto(connectionGto_eurpyr, energy, capexMaintenance, null, connectionGto?.vat_fr ?: 0.0),
            totalOverTime = costs.totalOverTime?.plus(listOfNotNull(withGto)),
        )
    }

    fun groupCostsDto(
        energyModel: EnergyModel,
        coop: EnergyCoop,
        members: List<GridConnection>,
        comparison: Pair<CurrentSituation, J_RapidRunData?>,
    ): ModelCostsDto {
        if (coop.p_hasOwnConnection) {
            return ownConnectionCoopCostsDto(energyModel, coop, comparison)
        }
        return modelCostsDto(energyModel, coop.v_rapidRunData, comparison, ConnectionCostsChart.ofConnections(energyModel, members, comparison.first == CurrentSituation.COMPARED), members)
            .copy(totalOverTime = groupTotalOverTime(energyModel, members, coop.v_originalRapidRunData, coop.v_rapidRunData))
    }

    /**
     * The costs of a coop behind one grid connection of its own, like a single connection: billed on the
     * capacities of that connection, and paying energy tax at the brackets of the coop's total use. Its members'
     * own connections do not count.
     */
    private fun ownConnectionCoopCostsDto(
        energyModel: EnergyModel,
        coop: EnergyCoop,
        comparison: Pair<CurrentSituation, J_RapidRunData?>,
    ): ModelCostsDto =
        modelCostsDto(energyModel, coop.v_rapidRunData, comparison, ConnectionCostsChart.of(energyModel, coop.v_rapidRunData, comparison.second))
            .copy(totalOverTime = totalOverTime(energyModel, listOf(CostRun.ORIGINAL to coop.v_originalRapidRunData, CostRun.CURRENT to coop.v_rapidRunData)) { _, results -> ConnectionCostsChart.of(energyModel, results, null)?.total?.scenario_eur })

    @JvmOverloads
    fun gcCostsDto(
        energyModel: EnergyModel,
        rapidRunData: J_RapidRunData,
        comparison: Pair<CurrentSituation, J_RapidRunData?> = CurrentSituation.NOT_KEPT to null,
        gridConnection: GridConnection? = null,
    ): ModelCostsDto {
        val costs = modelCostsDto(energyModel, rapidRunData, comparison, connectionCostsDto(energyModel, rapidRunData, comparison.second))
        return if (gridConnection == null) {
            costs
        } else {
            costs.copy(totalOverTime = totalOverTime(energyModel, listOf(CostRun.ORIGINAL to gridConnection.v_originalRapidRunData, CostRun.CURRENT to rapidRunData)) { _, results -> ConnectionCostsChart.of(energyModel, results, null)?.total?.scenario_eur })
        }
    }

    fun totalOverTime(
        energyModel: EnergyModel,
        runs: List<Pair<CostRun, J_RapidRunData?>>,
        energyOf: (CostRun, J_RapidRunData) -> EnergyCosts = { _, results -> EnergyCostsChart.of(energyModel, results, null) },
        connectionOf: (CostRun, J_RapidRunData) -> Double?,
    ): Array<TotalCostsOverTime> {
        val original = runs.firstOrNull { it.first == CostRun.ORIGINAL }?.second
        return runs.mapNotNull { (run, results) -> results?.let { totalOverTimeOf(energyModel, run, it, original, energyOf(run, it), connectionOf(run, it)) } }.toTypedArray()
    }

    private fun totalOverTimeOf(energyModel: EnergyModel, run: CostRun, results: J_RapidRunData, original: J_RapidRunData?, energy: EnergyCosts, connection_eurpyr: Double?): TotalCostsOverTime {
        val energy_eurpyr = energy.variant(EnergyCostVat.EXCLUDING_VAT).allCarriers.netCosts.scenario_eur ?: 0.0
        val energyWithVat_eurpyr = energy.variant(EnergyCostVat.INCLUDING_VAT).allCarriers.netCosts.scenario_eur ?: 0.0
        val capexMaintenance = CapexMaintenanceChart.of(energyModel, results, original)
        val investment_eur = capexMaintenance.assets.sumOf { maxOf(0.0, it.investment_eur - (it.currentSituationInvestment_eur ?: 0.0)) }
        val maintenance_eurpyr = capexMaintenance.assets.sumOf { it.maintenancePerYear_eurpyr }
        val connectionVat_fr = energyModel.avgc_data.economicAVGC()?.getVAT_connectionCosts_fr() ?: 0.0
        return TotalCostsOverTime(
            run = run,
            investment_eur = finiteOrNull(investment_eur) ?: 0.0,
            energy_eurpyr = finiteOrNull(energy_eurpyr) ?: 0.0,
            connection_eurpyr = finiteOrNull(connection_eurpyr),
            maintenance_eurpyr = finiteOrNull(maintenance_eurpyr) ?: 0.0,
            investmentVat_eur = finiteOrNull(investment_eur * capexMaintenance.vat_fr) ?: 0.0,
            energyVat_eurpyr = finiteOrNull(energyWithVat_eurpyr - energy_eurpyr) ?: 0.0,
            maintenanceVat_eurpyr = finiteOrNull(maintenance_eurpyr * capexMaintenance.vat_fr) ?: 0.0,
            connectionVat_eurpyr = connection_eurpyr?.let { finiteOrNull(it * connectionVat_fr) } ?: 0.0,
        )
    }

    private fun groupTotalOverTime(energyModel: EnergyModel, members: List<GridConnection>, original: J_RapidRunData?, current: J_RapidRunData?): Array<TotalCostsOverTime> =
        totalOverTime(
            energyModel,
            listOf(CostRun.ORIGINAL to original, CostRun.CURRENT to current),
            energyOf = { run, _ -> EnergyCostsChart.ofConnections(energyModel, members, java.util.function.Function<GridConnection, J_RapidRunData?> { member -> memberResultsOf(run, member) }) },
        ) { run, _ ->
            ConnectionCostsChart.ofConnections(energyModel, members, java.util.function.Function<GridConnection, J_RapidRunData?> { member -> memberResultsOf(run, member) })?.total?.scenario_eur
        }

    private fun memberResultsOf(run: CostRun, member: GridConnection): J_RapidRunData? =
        when (run) {
            CostRun.ORIGINAL -> member.v_originalRapidRunData
            CostRun.CURRENT, CostRun.CURRENT_WITH_GTO -> member.v_rapidRunData
        }

    fun connectionCostsDto(energyModel: EnergyModel, rapidRunData: J_RapidRunData, currentSituation: J_RapidRunData?): ConnectionCosts? =
        ConnectionCostsChart.of(energyModel, rapidRunData, currentSituation)

    @JvmOverloads
    fun totalCostsDto(connection_eurpyr: Double?, energy: EnergyCosts, capexMaintenance: CapexMaintenance, saving_eurpyr: Double?, connectionVat_fr: Double = 0.0): TotalCostsDto {
        val energy_eurpyr = energy.variant(EnergyCostVat.EXCLUDING_VAT).allCarriers.netCosts.scenario_eur ?: 0.0
        val energyWithVat_eurpyr = energy.variant(EnergyCostVat.INCLUDING_VAT).allCarriers.netCosts.scenario_eur ?: 0.0
        val capexMaintenance_eurpyr = capexMaintenance.variant(EnergyCostVat.EXCLUDING_VAT).tickedAssets(CapexMaintenanceAssetType.entries.toTypedArray()).costsPerYear_eurpyr ?: 0.0
        val capexMaintenanceWithVat_eurpyr = capexMaintenance.variant(EnergyCostVat.INCLUDING_VAT).tickedAssets(CapexMaintenanceAssetType.entries.toTypedArray()).costsPerYear_eurpyr ?: 0.0
        val assets = capexMaintenance.assets
        return TotalCostsDto(
            energy_eurpyr = finiteOrNull(energy_eurpyr),
            connection_eurpyr = finiteOrNull(connection_eurpyr),
            capexMaintenance_eurpyr = finiteOrNull(capexMaintenance_eurpyr),
            total_eurpyr = finiteOrNull(energy_eurpyr + (connection_eurpyr ?: 0.0) + capexMaintenance_eurpyr),
            savingOnEnergyAndConnection_eurpyr = finiteOrNull(saving_eurpyr),
            addedInvestment_eur = saving_eurpyr?.let { finiteOrNull(assets.sumOf { maxOf(0.0, it.investment_eur - (it.currentSituationInvestment_eur ?: 0.0)) }) },
            addedMaintenancePerYear_eurpyr = saving_eurpyr?.let { finiteOrNull(assets.sumOf { it.maintenancePerYear_eurpyr - (it.currentSituationMaintenancePerYear_eurpyr ?: 0.0) }) },
            energyVat_eurpyr = finiteOrNull(energyWithVat_eurpyr - energy_eurpyr),
            capexMaintenanceVat_eurpyr = finiteOrNull(capexMaintenanceWithVat_eurpyr - capexMaintenance_eurpyr),
            connectionVat_eurpyr = connection_eurpyr?.let { finiteOrNull(it * connectionVat_fr) },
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
            originalPeakDelivery_kW = gridConnection.v_originalRapidRunData?.let { finiteOrNull(it.peakDelivery_kW) },
            originalPeakFeedin_kW = gridConnection.v_originalRapidRunData?.let { finiteOrNull(it.peakFeedin_kW) },
        )
    }

    fun gridNodeSummary(gridNode: GridNode): GridNodeSummary {
        val accumulator = nodeBalanceAccumulator(gridNode)
        return GridNodeSummary(
            id = gridNode.p_gridNodeID ?: "",
            parentId = gridNode.p_parentNodeID,
            type = (gridNode.p_nodeType ?: gridNode.p_heatNodeType)?.toString(),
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

    fun buildingSummary(building: GIS_Object): BuildingSummary =
        BuildingSummary(
            id = building.p_id ?: "",
            consumed_MWh = ElectricityConsumptionLayer.consumedOf(building),
            selfConsumption_fr = SelfConsumptionLayer.selfConsumptionOf(building),
            offtakeLoad_fr = CongestionLayer.offtakeLoadOf(building),
            feedinLoad_fr = CongestionLayer.feedinLoadOf(building),
            peakDelivery_kW = GridImpactLayer.peakDeliveryOf(building),
            peakFeedin_kW = GridImpactLayer.peakFeedinOf(building),
            originalPeakDelivery_kW = GridImpactLayer.originalPeakDeliveryOf(building),
            originalPeakFeedin_kW = GridImpactLayer.originalPeakFeedinOf(building),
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
