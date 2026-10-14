package energy.lux.service

import energy.lux.dto.*

/**
 * Strongly typed mapper from [ResultsResponse] -> [ResultsData] wire contract.
 */
object ResultsDataMapper {

    fun toResultsData(
        results: ResultsResponse,
        scenarioUUID: String?,
        scope: ResultsScope,
        members: Array<MemberSlices> = emptyArray(),
        groupContract: GroupContract? = null,
    ): ResultsData = ResultsData(
        scope = scope,
        scenarioUUID = scenarioUUID,
        engineVersion = results.engineVersion ?: "",
        timeParameters = timeParameters(results.timeParameters),
        kpis = kpis(results.kpis),
        yearBalance_kW = results.yearBalance_kW?.toTypedArray() ?: emptyArray(),
        yearBalanceDaily_kW = results.yearBalanceDaily_kW?.toTypedArray() ?: emptyArray(),
        summerWeek = weekSlice(results.summerWeek),
        winterWeek = weekSlice(results.winterWeek),
        sankey = sankey(results.sankey),
        netLoad = netLoad(results.netLoad),
        co2 = co2(results.co2),
        costs = costs(results.costs),
        assetFlows = results.assetFlows.map(::assetFlow).toTypedArray(),
        carrierBalances = results.carrierBalances.map(::carrierBalance).toTypedArray(),
        gridConnections = results.gridConnections.map(::gridConnection).toTypedArray(),
        gridNodes = results.gridNodes.map(::gridNode).toTypedArray(),
        members = members,
        groupContract = groupContract,
    )

    private fun timeParameters(dto: TimeParametersDto?): ResultsTimeParameters = ResultsTimeParameters(
        timeStep_h = dto?.timeStep_h ?: 0.25,
        runStartTime_h = dto?.runStartTime_h ?: 0.0,
        runEndTime_h = dto?.runEndTime_h ?: 0.0,
        steps = dto?.steps ?: 0,
        startYear = dto?.startYear,
    )

    private fun kpis(dto: ResultsKpisDto?): ResultsKpis = ResultsKpis(
        totalEnergyProduced_MWh = dto?.totalEnergyProduced_MWh,
        totalEnergyConsumed_MWh = dto?.totalEnergyConsumed_MWh,
        totalEnergyImport_MWh = dto?.totalEnergyImport_MWh,
        totalEnergyExport_MWh = dto?.totalEnergyExport_MWh,
        totalEnergyCurtailed_MWh = dto?.totalEnergyCurtailed_MWh,
        totalElectricityProduced_MWh = dto?.totalElectricityProduced_MWh,
        totalElectricityConsumed_MWh = dto?.totalElectricityConsumed_MWh,
        totalElectricitySelfConsumed_MWh = dto?.totalElectricitySelfConsumed_MWh,
        individualSelfConsumption_fr = dto?.individualSelfConsumption_fr,
        collectiveSelfConsumption_fr = dto?.collectiveSelfConsumption_fr,
        individualSelfSufficiency_fr = dto?.individualSelfSufficiency_fr,
        totalEnergySelfConsumed_MWh = dto?.totalEnergySelfConsumed_MWh,
        modelSelfConsumption_fr = dto?.modelSelfConsumption_fr,
        modelSelfSufficiency_fr = dto?.modelSelfSufficiency_fr,
        batteryStoredEnergyDelta_MWh = dto?.batteryStoredEnergyDelta_MWh,
        energyBalanceClosure_MWh = dto?.energyBalanceClosure_MWh,
    )

    private fun weekSlice(dto: WeekSliceDto?): WeekSlice = WeekSlice(
        production_kW = dto?.production_kW?.toTypedArray(),
        consumption_kW = dto?.consumption_kW?.toTypedArray(),
        flows = dto?.flows?.map(::weekFlow)?.toTypedArray() ?: emptyArray(),
    )

    private fun weekFlow(dto: WeekFlowDto): WeekFlow = WeekFlow(
        category = dto.category ?: "",
        series_kW = dto.series_kW?.toTypedArray() ?: emptyArray(),
    )

    private fun sankey(dto: SankeyDto?): SankeyTotals = SankeyTotals(
        flows = dto?.flows?.toTypedArray() ?: emptyArray(),
    )

    private fun netLoad(dto: NetLoadGrowthPotentialDto?): NetLoadGrowthPotential = NetLoadGrowthPotential(
        loadDurationCurveCharts = dto?.loadDurationCurveCharts?.map(::loadDurationCurveChart)?.toTypedArray()
            ?: emptyArray(),
        contractedDeliveryCapacity_kW = dto?.contractedDeliveryCapacity_kW,
        contractedFeedinCapacity_kW = dto?.contractedFeedinCapacity_kW,
        deliveryCapacityKnown = dto?.deliveryCapacityKnown ?: false,
        feedinCapacityKnown = dto?.feedinCapacityKnown ?: false,
        peakDelivery_kW = dto?.peakDelivery_kW,
        peakFeedin_kW = dto?.peakFeedin_kW,
        growthFactor_fr = dto?.growthFactor_fr,
        requiredBatteryCapacity_kWh = dto?.requiredBatteryCapacity_kWh,
    )

    private fun loadDurationCurveChart(dto: LoadDurationCurveChartDto): LoadDurationCurveChart =
        LoadDurationCurveChart(
            periodGrouped = dto.periodGrouped,
            curves = dto.curves.map(::loadDurationCurve).toTypedArray(),
            peakDelivery_kW = dto.peakDelivery_kW,
            peakFeedin_kW = dto.peakFeedin_kW,
            deliveryLimitUsed_pct = dto.deliveryLimitUsed_pct,
            feedinLimitUsed_pct = dto.feedinLimitUsed_pct,
            overDeliveryLimit_h = dto.overDeliveryLimit_h,
            overFeedinLimit_h = dto.overFeedinLimit_h,
            axisEnd_h = dto.axisEnd_h,
        )

    private fun loadDurationCurve(dto: LoadDurationCurveDto): LoadDurationCurve = LoadDurationCurve(
        period = dto.period,
        kW = dto.kW?.toTypedArray(),
        hours = dto.hours ?: 0.0,
        time_h = dto.time_h?.toTypedArray(),
        peakDelivery_kW = dto.peakDelivery_kW,
        peakFeedin_kW = dto.peakFeedin_kW,
    )

    private fun co2(dto: Co2Dto?): Co2Totals? {
        if (dto == null) return null
        return Co2Totals(
            carriers = dto.carriers.map {
                Co2Carrier(
                    carrier = it.carrier ?: "",
                    monthly_kg = it.monthly_kg?.toTypedArray() ?: emptyArray(),
                    total_kg = it.total_kg,
                    share_pct = it.share_pct,
                )
            }.toTypedArray(),
            monthly_kg = dto.monthly_kg?.toTypedArray() ?: emptyArray(),
            total_kg = dto.total_kg,
        )
    }

    private fun costs(dto: ModelCostsDto?): Costs? {
        if (dto == null) return null
        return Costs(
            tariffsAvailable = dto.tariffsAvailable ?: false,
            energy = dto.energy?.let { energyCostsDto ->
                EnergyCosts(
                    carriers = energyCostsDto.carriers.map {
                        EnergyCostCarrier(
                            carrier = it.carrier ?: "",
                            monthlyImport_eur = it.monthlyImport_eur?.toTypedArray() ?: emptyArray(),
                            monthlyExport_eur = it.monthlyExport_eur?.toTypedArray() ?: emptyArray(),
                            totalImport_eur = it.totalImport_eur,
                            totalExport_eur = it.totalExport_eur,
                        )
                    }.toTypedArray(),
                )
            },
            capexOpex = dto.capexOpex?.let { capexOpexDto ->
                CapexOpex(
                    assets = capexOpexDto.assets.map {
                        CapexOpexAsset(
                            asset = it.asset ?: "",
                            count = it.count,
                            capacity_kW = it.capacity_kW,
                            lifetime_yr = it.lifetime_yr,
                            capex_eurpyr = it.capex_eurpyr,
                            opex_eurpyr = it.opex_eurpyr,
                        )
                    }.toTypedArray(),
                )
            },
            connection = dto.connection?.let { connectionCostsDto ->
                ConnectionCosts(
                    physical_eurpyr = connectionCostsDto.physical_eurpyr,
                    contract_eurpyr = connectionCostsDto.contract_eurpyr,
                    transport_eur = connectionCostsDto.transport_eur,
                    peak_eur = connectionCostsDto.peak_eur,
                    total_eur = connectionCostsDto.total_eur,
                    monthlyPhysical_eur = connectionCostsDto.monthlyPhysical_eur,
                    monthlyContract_eur = connectionCostsDto.monthlyContract_eur,
                    monthlyTransport_eur = connectionCostsDto.monthlyTransport_eur?.toTypedArray() ?: emptyArray(),
                    monthlyPeak_eur = connectionCostsDto.monthlyPeak_eur?.toTypedArray() ?: emptyArray(),
                )
            },
            total = dto.total?.let { totalCostsDto ->
                TotalCosts(
                    energy_eurpyr = totalCostsDto.energy_eurpyr,
                    connection_eurpyr = totalCostsDto.connection_eurpyr,
                    capexOpex_eurpyr = totalCostsDto.capexOpex_eurpyr,
                    total_eurpyr = totalCostsDto.total_eurpyr,
                )
            },
        )
    }

    private fun assetFlow(dto: AssetFlowDto): AssetFlow = AssetFlow(
        category = dto.category ?: "",
        integral_MWh = dto.integral_MWh,
        series_kW = dto.series_kW?.toTypedArray() ?: emptyArray(),
        resolution_h = dto.resolution_h,
        full = dto.full ?: false,
        dailySeries_kW = dto.dailySeries_kW?.toTypedArray() ?: emptyArray(),
    )

    private fun carrierBalance(dto: CarrierBalanceDto): CarrierBalance = CarrierBalance(
        carrier = dto.carrier ?: "",
        series_kW = dto.series_kW?.toTypedArray() ?: emptyArray(),
        resolution_h = dto.resolution_h,
    )

    private fun gridConnection(dto: ResultsGridConnectionDto): GridConnectionSummary = GridConnectionSummary(
        id = dto.id ?: "",
        name = dto.name,
        scope = dto.scope ?: "",
        active = dto.active ?: false,
        type = dto.type,
        energyLabel = dto.energyLabel,
        eigenOprit = dto.eigenOprit,
        buildYear = dto.buildYear,
        detailed = dto.detailed,
        vehicleCount = dto.vehicleCount,
        evCount = dto.evCount,
        produced_MWh = dto.produced_MWh,
        consumed_MWh = dto.consumed_MWh,
        import_MWh = dto.import_MWh,
        export_MWh = dto.export_MWh,
        peakDelivery_kW = dto.peakDelivery_kW,
        peakFeedin_kW = dto.peakFeedin_kW,
    )

    private fun gridNode(dto: ResultsGridNodeDto): GridNodeSummary = GridNodeSummary(
        id = dto.id ?: "",
        parentId = dto.parentId,
        type = dto.type,
        carrier = dto.carrier,
        capacity_kW = dto.capacity_kW,
        import_MWh = dto.import_MWh,
        export_MWh = dto.export_MWh,
        excessImport_MWh = dto.excessImport_MWh,
        excessExport_MWh = dto.excessExport_MWh,
        peakLoad_kW = dto.peakLoad_kW,
        peakFeedin_kW = dto.peakFeedin_kW,
    )
}
