package energy.lux.service

import energy.lux.dto.*
import energy.lux.mapper.CarrierBlocks

/**
 * Strongly typed mapper from [energy.lux.mapper.ResultsBuilder] blocks to the [ResultsData] wire contract.
 */
object ResultsDataMapper {

    fun toResultsData(
        scope: ResultsScope,
        scenarioUUID: String? = null,
        engineVersion: String = "zero-headless-phase2",
        timeParameters: TimeParametersDto? = null,
        kpis: ResultsKpis = ResultsKpis(),
        yearBalance_kW: List<Double>? = null,
        yearBalanceDaily_kW: List<Double>? = null,
        summerWeek: WeekSliceDto? = null,
        winterWeek: WeekSliceDto? = null,
        sankey: SankeyDto? = null,
        netLoad: NetLoadGrowthPotentialDto? = null,
        co2: Co2Dto? = null,
        costs: ModelCostsDto? = null,
        assetFlows: List<AssetFlowDto> = emptyList(),
        carrierBalances: List<CarrierBalanceDto> = emptyList(),
        gridConnections: Array<GridConnectionSummary> = emptyArray(),
        gridNodes: Array<GridNodeSummary> = emptyArray(),
        members: Array<MemberSlices> = emptyArray(),
        groupContract: GroupContract? = null,
        carrierBlocks: CarrierBlocks = CarrierBlocks(),
    ): ResultsData = ResultsData(
        scope = scope,
        scenarioUUID = scenarioUUID,
        engineVersion = engineVersion,
        timeParameters = timeParameters(timeParameters),
        kpis = kpis,
        yearBalance_kW = yearBalance_kW?.toTypedArray() ?: emptyArray(),
        yearBalanceDaily_kW = yearBalanceDaily_kW?.toTypedArray() ?: emptyArray(),
        summerWeek = weekSlice(summerWeek),
        winterWeek = weekSlice(winterWeek),
        sankey = sankey(sankey),
        netLoad = netLoad(netLoad),
        co2 = co2(co2),
        costs = costs(costs),
        assetFlows = assetFlows.map(::assetFlow).toTypedArray(),
        carrierBalances = carrierBalances.map(::carrierBalance).toTypedArray(),
        gridConnections = gridConnections,
        gridNodes = gridNodes,
        members = members,
        groupContract = groupContract,
        heatTotals = carrierBlocks.heatTotals,
        carrierTotals = carrierBlocks.carrierTotals,
        carrierProfiles = carrierBlocks.carrierProfiles,
    )

    private fun timeParameters(dto: TimeParametersDto?): ResultsTimeParameters = ResultsTimeParameters(
        timeStep_h = dto?.timeStep_h ?: 0.25,
        runStartTime_h = dto?.runStartTime_h ?: 0.0,
        runEndTime_h = dto?.runEndTime_h ?: 0.0,
        steps = dto?.steps ?: 0,
        startYear = dto?.startYear,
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
}
