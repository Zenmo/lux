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
    ): ResultsData = ResultsData(
        scope = scope,
        scenarioUUID = scenarioUUID,
        engineVersion = results.engineVersion ?: "",
        timeParameters = timeParameters(results.timeParameters),
        kpis = kpis(results.kpis),
        yearBalance_kW = results.yearBalance_kW?.toTypedArray() ?: emptyArray(),
        peaks = peaks(results.peaks),
        summerWeek = weekSlice(results.summerWeek),
        winterWeek = weekSlice(results.winterWeek),
        sankey = sankey(results.sankey),
        netLoad = netLoad(results.netLoad),
        batteries = batteries(results.batteries),
        co2 = co2(results.co2),
        costs = costs(results.costs),
        assetFlows = results.assetFlows.map(::assetFlow).toTypedArray(),
        carrierBalances = results.carrierBalances.map(::carrierBalance).toTypedArray(),
        gto = gto(results.gto),
        gelijktijdigheid = simultaneity(results.gelijktijdigheid),
        gridConnections = results.gridConnections.map(::gridConnection).toTypedArray(),
        members = members,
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

    private fun peaks(dto: PeakPeriodsDto?): PeakPeriods = PeakPeriods(
        offtakeWeek_h = dto?.offtakeWeek_h,
        offtakeDay_h = dto?.offtakeDay_h,
        feedinWeek_h = dto?.feedinWeek_h,
        feedinDay_h = dto?.feedinDay_h,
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
        selfConsumed_MWh = dto?.selfConsumed_MWh,
        importElectricity_MWh = dto?.importElectricity_MWh,
        importMethane_MWh = dto?.importMethane_MWh,
        importPetroleum_MWh = dto?.importPetroleum_MWh,
        importHeat_MWh = dto?.importHeat_MWh,
        importHydrogen_MWh = dto?.importHydrogen_MWh,
        exportElectricity_MWh = dto?.exportElectricity_MWh,
        exportHydrogen_MWh = dto?.exportHydrogen_MWh,
    )

    private fun netLoad(dto: NetLoadDto?): NetLoad = NetLoad(
        total = durationCurve(dto?.total),
        summer = durationCurve(dto?.summer),
        winter = durationCurve(dto?.winter),
        daytime = durationCurve(dto?.daytime),
        nighttime = durationCurve(dto?.nighttime),
        weekday = durationCurve(dto?.weekday),
        weekend = durationCurve(dto?.weekend),
        contractedDeliveryCapacity_kW = dto?.contractedDeliveryCapacity_kW,
        contractedFeedinCapacity_kW = dto?.contractedFeedinCapacity_kW,
        deliveryCapacityKnown = dto?.deliveryCapacityKnown ?: false,
        feedinCapacityKnown = dto?.feedinCapacityKnown ?: false,
        peakDelivery_kW = dto?.peakDelivery_kW,
        peakFeedin_kW = dto?.peakFeedin_kW,
        growthFactor_fr = dto?.growthFactor_fr,
        requiredBatteryCapacity_kWh = dto?.requiredBatteryCapacity_kWh,
    )

    private fun durationCurve(dto: LoadCurveDto?): DurationCurve = DurationCurve(
        kW = dto?.kW?.toTypedArray(),
        hours = dto?.hours ?: 0.0,
    )

    private fun batteries(dto: BatteriesDto?): Batteries? {
        if (dto == null) return null
        return Batteries(
            capacity_MWh = dto.capacity_MWh,
            cyclesTotal = dto.cyclesTotal,
            cyclesSummerWeek = dto.cyclesSummerWeek,
            cyclesWinterWeek = dto.cyclesWinterWeek,
            lifetime_yr = dto.lifetime_yr,
            summerWeek = dto.summerWeek?.let(::batteryWeek),
            winterWeek = dto.winterWeek?.let(::batteryWeek),
        )
    }

    private fun batteryWeek(dto: BatteryWeekDto?): BatteryWeek? {
        if (dto == null) return null
        return BatteryWeek(
            label = dto.label ?: "",
            soc_fr = dto.soc_fr?.toTypedArray(),
        )
    }

    private fun co2(dto: Co2Dto?): Co2Totals? {
        if (dto == null) return null
        return Co2Totals(
            carriers = dto.carriers.map {
                Co2Carrier(
                    carrier = it.carrier ?: "",
                    monthly_kg = it.monthly_kg?.toTypedArray() ?: emptyArray(),
                    total_kg = it.total_kg,
                )
            }.toTypedArray(),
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
    )

    private fun carrierBalance(dto: CarrierBalanceDto): CarrierBalance = CarrierBalance(
        carrier = dto.carrier ?: "",
        series_kW = dto.series_kW?.toTypedArray() ?: emptyArray(),
        resolution_h = dto.resolution_h,
    )

    private fun gto(dto: GtoDto?): GtoTotals? {
        if (dto == null) return null
        return GtoTotals(
            hasOriginalRun = dto.hasOriginalRun ?: false,
            scope = dto.scope ?: "",
            memberCount = dto.memberCount ?: 0,
            gtoDelivery_kW = dto.gtoDelivery_kW,
            gtoFeedin_kW = dto.gtoFeedin_kW,
            peakIndividualDelivery_kW = dto.peakIndividualDelivery_kW,
            peakIndividualFeedin_kW = dto.peakIndividualFeedin_kW,
            peakCollectiveDelivery_kW = dto.peakCollectiveDelivery_kW,
            peakCollectiveFeedin_kW = dto.peakCollectiveFeedin_kW,
            contractedDelivery_kW = dto.contractedDelivery_kW,
            contractedFeedin_kW = dto.contractedFeedin_kW,
        )
    }

    private fun simultaneity(dto: GelijktijdigheidDto?): SimultaneityTotals? {
        if (dto == null) return null
        return SimultaneityTotals(
            productionTotal_MWh = dto.productionTotal_MWh,
            import_MWh = dto.import_MWh,
            export_MWh = dto.export_MWh,
            totalCustomerDelivery_MWh = dto.totalCustomerDelivery_MWh,
            batteryPresent = dto.batteryPresent ?: false,
        )
    }

    private fun gridConnection(dto: ResultsGridConnectionDto): GridConnectionSummary = GridConnectionSummary(
        id = dto.id ?: "",
        scope = dto.scope ?: "",
        active = dto.active ?: false,
        type = dto.type,
        produced_MWh = dto.produced_MWh,
        consumed_MWh = dto.consumed_MWh,
        import_MWh = dto.import_MWh,
        export_MWh = dto.export_MWh,
        peakDelivery_kW = dto.peakDelivery_kW,
        peakFeedin_kW = dto.peakFeedin_kW,
    )
}
