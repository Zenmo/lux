package energy.lux.mapper

import energy.lux.dto.CompanyControl
import energy.lux.dto.CompanyControlCoverage
import energy.lux.dto.CompanyControlGroup
import energy.lux.dto.CompanyOwnedConnection
import energy.lux.dto.CompanyResponse
import energy.lux.dto.StoredTripConfig
import energy.lux.engine.EnergyModel
import energy.lux.engine.gridconnections.GCUtility
import energy.lux.engine.gridconnections.GridConnection
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.I_ChargingManagement
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.J_ChargingManagementMaxAvailablePower
import energy.lux.engine.managementclasses.assetmanagements.curtailmanagements.I_CurtailManagement
import energy.lux.engine.optionlists.OL_Days
import energy.lux.engine.optionlists.OL_VehicleType
import energy.lux.uiservices.inputs.CompanyInputs
import energy.lux.uiservices.catalog.CompanyEffects
import energy.lux.uiservices.scenarios.TripConfiguration
import energy.lux.uiservices.scenarios.VehicleScenario

/**
 * Typed builder for the per-company catalogue (`GET /company`).
 *
 * Same document as [CompanyInputs.toMap] — same groups, same 43 controls, same field names — but
 * built directly as [CompanyResponse] instead of `Map<String, Object>`, so the endpoint call tree
 * stays strongly typed. The physics readers ([CompanyEffects], [VehicleScenario], [TripConfiguration])
 * are shared with the legacy path, so the numbers cannot drift from it.
 */
object CompanyMapper {

    private const val NO_PRESET_SELECTED = -1

    /**
     * [company] is the catalogue's company category — the screen this document belongs to. Taken as a
     * parameter rather than reached statically for the same reason [CatalogMapper] takes the whole
     * catalogue: when the category's 43 controls become `InputDef`s, this is the seam that changes.
     */
    fun toResponse(
        company: CompanyInputs,
        em: EnergyModel,
        gc: GridConnection,
    ): CompanyResponse {
        val groups = listOf(
            CompanyControlGroup("identity", "Geselecteerde Aansluiting", identityControls(gc)),
            CompanyControlGroup("scenario", "Scenario", scenarioControls(em, gc)),
            CompanyControlGroup("grid", "Aansluiting", gridControls(gc)),
            CompanyControlGroup("electricity", "Elektriciteit", electricityControls(em, gc)),
            CompanyControlGroup("heat", "Warmte", heatControls(gc)),
            CompanyControlGroup("mobility", "Transport", mobilityControls(em, gc)),
            CompanyControlGroup("tripconfig", "Rijtijden configureren", tripConfigControls(em, gc)),
            CompanyControlGroup("run", "Doorrekenen", runControls(gc)),
        )
        val emitted = groups.sumOf { it.controls.size }
        val live = groups.sumOf { g -> g.controls.count { it.served } }
        return CompanyResponse(
            id = gc.p_gridConnectionID,
            type = gc.javaClass.simpleName,
            active = gc.v_isActive,
            address = gc.p_address?.address,
            owner = gc.p_ownerID,
            physicalCapacity_kW = gc.v_liveConnectionMetaData.physicalCapacity_kW,
            contractedDelivery_kW = gc.v_liveConnectionMetaData.contractedDeliveryCapacity_kW,
            contractedFeedin_kW = gc.v_liveConnectionMetaData.contractedFeedinCapacity_kW,
            ownedConnections = ownedConnections(gc),
            groups = groups,
            coverage = CompanyControlCoverage(
                total = company.totalControls(),
                emitted = emitted,
                live = live,
                blocked = emitted - live,
            ),
        )
    }

    private fun ownedConnections(gc: GridConnection): List<CompanyOwnedConnection> {
        val owner = gc.p_owner ?: return emptyList()
        val out = ArrayList<CompanyOwnedConnection>()
        var i = 1
        for (owned in owner.f_getOwnedGridConnections()) {
            if (owned is GCUtility) {
                out.add(
                    CompanyOwnedConnection(
                        id = owned.p_gridConnectionID,
                        label = "Aansluiting $i: " + (owned.p_address?.address ?: owned.p_gridConnectionID),
                        selected = owned === gc,
                    )
                )
                i++
            }
        }
        return out
    }

    private fun identityControls(gc: GridConnection): List<CompanyControl> = listOf(
        combo("cb_selectGC", "Geselecteerde Aansluiting:", true, null, "f_selectDifferentOwnedGC(index)"),
        button("button_returnToMainUI", "Terug naar hoofdscherm", true, null, "zero_Interface.va_Interface.navigateTo()"),
        button("button1", "Go to GC in engine", false, WHY_DEV_NAV, "p_gridConnection.va_gridConnection.navigateTo()"),
        button("button2", "Go to Building in engine", false, WHY_DEV_NAV, "GIS_Building.va_building.navigateTo()"),
        button("button3", "Go to Owner in engine", false, WHY_DEV_NAV, "p_owner.va_ConnectionOwner.navigateTo()"),
    )

    /**
     * The per-company scenario radio, which is a PRESET button and not a state: pressing "Toekomstplannen"
     * applies this connection's own future record ({@code CompanyScenarioEffects.applyFutureToCompany}, a
     * verbatim port of {@code f_setScenarioFuture}), and nothing about the area scenario decides which position
     * it shows. It is served with no option selected, because none of them describes where the connection is.
     *
     * <p>A connection the loader gave no scenario record ({@code scenarioTracked: false}) has nothing either
     * preset could apply, and the row says so instead of pretending the choice does something.
     */
    private fun scenarioControls(em: EnergyModel, gc: GridConnection): List<CompanyControl> {
        val tracked = em.c_scenarioMap_Current.containsKey(gc.p_uid) ||
            em.c_scenarioMap_Future.containsKey(gc.p_uid)
        val control = radio(
            "rb_scenariosPrivateUI", "Selecteer een scenario",
            listOf("Huidige situatie", "Toekomstplannen"),
            NO_PRESET_SELECTED,
            true, null, "f_setScenario(rb_scenariosPrivateUI.getValue())",
        ).copy(
            scenarioTracked = tracked,
            disabledOptions = if (!tracked) listOf(0, 1) else emptyList(),
            optionReason = if (!tracked) {
                "Deze aansluiting heeft geen eigen scenario-record in het projectbestand " +
                    "(alleen bedrijven met enquete-/toekomstgegevens hebben er een), dus Huidig en " +
                    "Toekomstplannen zijn voor deze aansluiting niet gedefinieerd."
            } else null,
        )
        return listOf(control)
    }

    private fun gridControls(gc: GridConnection): List<CompanyControl> = listOf(
        slider(
            "sl_GCCapacityCompany", "Contr. capaciteit (af.)", "kW",
            0.0, gc.v_liveConnectionMetaData.physicalCapacity_kW, 1.0,
            gc.v_liveConnectionMetaData.contractedDeliveryCapacity_kW,
            true, null, "f_setGCCapacity(GC, v, \"DELIVERY\")",
        ),
        slider(
            "sl_GCCapacityCompany_Feedin", "Contr. capaciteit (te.)", "kW",
            0.0, gc.v_liveConnectionMetaData.physicalCapacity_kW, 1.0,
            gc.v_liveConnectionMetaData.contractedFeedinCapacity_kW,
            true, null, "f_setGCCapacity(GC, v, \"FEEDIN\")",
        ),
        checkbox(
            "cb_curtailmentCompany", "Curtailment opwek",
            gc.f_isAssetManagementActive(I_CurtailManagement::class.java),
            true, null, "f_setExternalAssetManagement(new J_CurtailManagementContractCapacity(...))",
        ),
    )

    private fun electricityControls(
        em: EnergyModel,
        gc: GridConnection,
    ): List<CompanyControl> {
        val initialPV_kW = gc.v_liveAssetsMetaData.initialPV_kW ?: 0.0
        val initialBattery_kWh = (gc.v_liveAssetsMetaData.initialBatteryStorageCapacity_MWh ?: 0.0) * 1000.0
        var pvMin = Math.round(initialPV_kW).toDouble()
        var pvMax = Math.round(CompanyEffects.roofPVPotential_kW(em, gc)).toDouble()
        if (pvMax <= pvMin) pvMax = pvMin + 1000
        val batMin = Math.round(initialBattery_kWh).toDouble()
        val batMax = maxOf(batMin * 2, 1000 + 1000 * Math.ceil(initialPV_kW / 1000.0))
        return listOf(
            slider(
                "sl_rooftopPVCompany", "PV vermogen", "kW", pvMin, pvMax, 1.0,
                CompanyEffects.installedPV_kW(gc), true, null, "f_setPVSystem(GC, v)",
            ),
            slider(
                "sl_batteryCompany", "Batterij capaciteit", "kWh", batMin, batMax, 1.0,
                CompanyEffects.installedBattery_kWh(gc), true, null, "f_setBattery(GC, v)",
            ),
            slider(
                "sl_electricityDemandCompanyReduction", "Besparing elektriciteit", "%",
                SAVINGS_MIN, SAVINGS_MAX, 1.0, CompanyEffects.electricitySavingsPct(gc),
                true, null, "SliderEffects.setDemandReduction(em, v, [GC])",
            ),
        )
    }

    private fun heatControls(gc: GridConnection): List<CompanyControl> {
        val heat = radio(
            "rb_heatingTypePrivateUI", "Warmte",
            listOf("HR ketel aardgas", "Hybride warmtepomp", "Elek. warmtepomp", "Warmtenet", "Custom"),
            heatingRadioIndex(gc), true, null, "f_setHeatingType(GC, type)",
        ).copy(
            disabledOptions = listOf(4),
            optionReason = WHY_HEATING_CUSTOM,
        )
        return listOf(
            heat,
            slider(
                "sl_heatDemandCompanyReduction", "Besparing warmte", "%",
                SAVINGS_MIN, SAVINGS_MAX, 1.0, CompanyEffects.heatSavingsPct(gc),
                true, null, "SliderEffects.setHeatDemandReduction(em, v, [GC])",
            ),
        )
    }

    private fun mobilityControls(em: EnergyModel, gc: GridConnection): List<CompanyControl> {
        val out = ArrayList<CompanyControl>()
        out.add(
            slider(
                "sl_mobilityDemandCompanyReduction", "Besparing transport", "%",
                SAVINGS_MIN, SAVINGS_MAX, 1.0, CompanyEffects.transportSavingsPct(gc),
                true, null, "SliderEffects.setMobilityDemandReduction(em, v, [GC])",
            )
        )
        out.add(
            checkbox(
                "cb_smartChargingCompany", "Slim laden", smartChargingOn(gc),
                true, null, "f_addChargingManagement(MAX_POWER | SIMPLE)",
            )
        )
        for (v in VehicleScenario.companySliders(em, gc)) {
            out.add(
                slider(
                    v.id(), VEHICLE_LABELS.getValue(v.id()), "voertuigen",
                    v.min().toDouble(), v.max().toDouble(), 1.0, v.value().toDouble(),
                    true, null, "f_set" + fuelName(v.fuel()) + "VehicleSliders(GC, " + v.type() + ", n)",
                ).copy(boundsSource = v.boundsSource())
            )
        }
        for (t in listOf(OL_VehicleType.CAR, OL_VehicleType.VAN, OL_VehicleType.TRUCK)) {
            out.add(
                button(
                    "button_openVehicleTripsConfigurationMenu_" + t.toString().lowercase(),
                    "Configureer rijtijden (" + TRIP_MENU_LABELS.getValue(t) + ")",
                    true, null, "f_openVehicleTripsConfigurationMenu($t)",
                ).copy(
                    vehicleType = t.toString(),
                    vehicleCount = vehiclesOfType(gc, t),
                    stored = storedTripConfig(em, gc, t),
                )
            )
        }
        return out
    }

    private fun tripConfigControls(em: EnergyModel, gc: GridConnection): List<CompanyControl> {
        val out = ArrayList<CompanyControl>()
        val stored = TripConfiguration.stored(em, gc, OL_VehicleType.CAR)
        out.add(
            checkbox(
                "cb_configureVehicleTrips_dailyDistinction", "Verschil per dag",
                stored != null && stored.dailyDistinctionEnabled(),
                true, null, "f_activateDailyDifferenceButtons(b)",
            )
        )
        val days = listOf(
            Triple("cb_configureVehicleTripsMonday", "Maandag", OL_Days.MONDAY),
            Triple("cb_configureVehicleTripsTuesday", "Dinsdag", OL_Days.TUESDAY),
            Triple("cb_configureVehicleTripsWednesday", "Woensdag", OL_Days.WEDNESDAY),
            Triple("cb_configureVehicleTripsThursday", "Donderdag", OL_Days.THURSDAY),
            Triple("cb_configureVehicleTripsFriday", "Vrijdag", OL_Days.FRIDAY),
            Triple("cb_configureVehicleTripsSaturday", "Zaterdag", OL_Days.SATURDAY),
            Triple("cb_configureVehicleTripsSunday", "Zondag", OL_Days.SUNDAY),
        )
        for ((id, label, day) in days) {
            val on = stored == null || stored.activeDays().isEmpty() || stored.activeDays().contains(day)
            out.add(checkbox(id, label, on, true, null, "f_enableSingleDay(b, $day)"))
        }
        out.add(
            button(
                "button_confirm_configureVehicleTrips", "Voltooi voertuig rijtijden configuratie",
                true, null, "f_confirmVehicleTripsConfiguration(type)",
            )
        )
        out.add(
            button(
                "button_cancel_configureVehicleTrips", "Annuleren",
                true, null, "f_closeVehicleTripsConfigurationMenu()",
            )
        )
        out.add(
            button(
                "button_configureVehicleTrips_reset", "reset values",
                true, null, "f_resetAllVehiclesToOriginalTripTracker()",
            ).copy(value = if (TripConfiguration.hasCustom(em, gc)) 1.0 else 0.0)
        )
        out.add(
            CompanyControl(
                id = "eb_configureVehicleTrips_weeklyDistance_km",
                kind = "editbox",
                label = "Weekafstand",
                served = true,
                reason = null,
                source = "eb_configureVehicleTrips_weeklyDistance_km.getDoubleValue()",
                unit = "km",
                value = stored?.weeklyTravelDistance_km(),
            )
        )
        return out
    }

    private fun runControls(gc: GridConnection): List<CompanyControl> = listOf(
        composite(
            "gr_simulateYearToCalculateKPIs", "Simuleer jaar voor KPI's",
            true, null, "f_rapidRunFromCompanyUI()",
        ),
        composite("button_errorOK", "OK", true, null, "gr_errorScreen.setVisible(false)"),
        composite(
            "gr_GCisPausedScreenText",
            if (gc.v_isActive) "Aansluiting pauzeren" else "Aansluiting activeren",
            true, null, "f_setActive(b, timeParameters, timeVariables)",
        ).copy(value = if (gc.v_isActive) 1.0 else 0.0),
    )

    private fun storedTripConfig(em: EnergyModel, gc: GridConnection, type: OL_VehicleType): StoredTripConfig? {
        val stored = TripConfiguration.stored(em, gc, type) ?: return null
        return StoredTripConfig(
            matrix = stored.matrix().map { row -> row.toList() },
            weeklyTravelDistance_km = stored.weeklyTravelDistance_km(),
            dailyDistinctionEnabled = stored.dailyDistinctionEnabled(),
            activeDays = stored.activeDays().map { it.toString() },
        )
    }

    private fun vehiclesOfType(gc: GridConnection, type: OL_VehicleType): Int =
        gc.c_vehicleAssets.count { it.vehicleType == type }

    private fun heatingRadioIndex(gc: GridConnection): Int = when (gc.f_getCurrentHeatingType()) {
        energy.lux.engine.optionlists.OL_GridConnectionHeatingType.GAS_BURNER -> 0
        energy.lux.engine.optionlists.OL_GridConnectionHeatingType.HYBRID_HEATPUMP -> 1
        energy.lux.engine.optionlists.OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP -> 2
        energy.lux.engine.optionlists.OL_GridConnectionHeatingType.DISTRICTHEAT,
        energy.lux.engine.optionlists.OL_GridConnectionHeatingType.LT_DISTRICTHEAT -> 3
        else -> 4
    }

    private fun smartChargingOn(gc: GridConnection): Boolean {
        if (!gc.f_isAssetManagementActive(I_ChargingManagement::class.java)) return false
        val management = gc.f_getExternalAssetManagement(I_ChargingManagement::class.java)
        return management is J_ChargingManagementMaxAvailablePower
    }

    private fun fuelName(fuel: energy.lux.engine.optionlists.OL_EnergyCarriers): String = when (fuel) {
        energy.lux.engine.optionlists.OL_EnergyCarriers.ELECTRICITY -> "Electric"
        energy.lux.engine.optionlists.OL_EnergyCarriers.HYDROGEN -> "Hydrogen"
        else -> "PetroleumFuel"
    }

    private fun base(
        id: String,
        kind: String,
        label: String,
        served: Boolean,
        reason: String?,
        source: String,
    ) = CompanyControl(id = id, kind = kind, label = label, served = served, reason = reason, source = source)

    private fun slider(
        id: String,
        label: String,
        unit: String,
        min: Double,
        max: Double,
        step: Double,
        value: Double,
        served: Boolean,
        reason: String?,
        source: String,
    ) = base(id, "slider", label, served, reason, source).copy(
        unit = unit, min = min, max = max, step = step,
        value = if (value.isNaN()) null else value,
    )

    private fun checkbox(
        id: String,
        label: String,
        value: Boolean,
        served: Boolean,
        reason: String?,
        source: String,
    ) = base(id, "checkbox", label, served, reason, source).copy(value = if (value) 1.0 else 0.0)

    private fun radio(
        id: String,
        label: String,
        options: List<String>,
        value: Int,
        served: Boolean,
        reason: String?,
        source: String,
    ) = base(id, "radio", label, served, reason, source).copy(options = options, value = value.toDouble())

    private fun combo(id: String, label: String, served: Boolean, reason: String?, source: String) =
        base(id, "combo", label, served, reason, source)

    private fun button(id: String, label: String, served: Boolean, reason: String?, source: String) =
        base(id, "button", label, served, reason, source)

    private fun composite(id: String, label: String, served: Boolean, reason: String?, source: String) =
        base(id, "composite", label, served, reason, source)

    private const val SAVINGS_MIN = -50.0
    private const val SAVINGS_MAX = 50.0

    private const val WHY_DEV_NAV =
            "AnyLogic-only: springt naar het agent-venster van de aansluiting/het pand/de eigenaar in de " +
                "AnyLogic-ontwikkelomgeving. Heeft in een webinterface geen equivalent."

    private const val WHY_HEATING_CUSTOM =
        "\"Custom\" is in de bron geen warmtetype dat gebouwd kan worden: f_setHeatingType heeft er geen " +
            "case voor, dus kiezen zou de warmte-installatie verwijderen zonder er een terug te zetten. " +
            "De vier echte types (HR-ketel, hybride WP, elektrische WP, warmtenet) werken wel."

    private val VEHICLE_LABELS = mapOf(
            "sl_electricCarsCompany" to "Auto's — Elektrisch",
            "sl_hydrogenCarsCompany" to "Auto's — Waterstof",
            "sl_petroleumFuelCarsCompany" to "Auto's — Fossiele brandstof",
            "sl_electricVansCompany" to "Busjes — Elektrisch",
            "sl_hydrogenVansCompany" to "Busjes — Waterstof",
            "sl_petroleumFuelVansCompany" to "Busjes — Fossiele brandstof",
            "sl_electricTrucksCompany" to "Trucks — Elektrisch",
            "sl_hydrogenTrucksCompany" to "Trucks — Waterstof",
            "sl_petroleumFuelTrucksCompany" to "Trucks — Fossiele brandstof",
        )

    private val TRIP_MENU_LABELS = mapOf(
        OL_VehicleType.CAR to "auto's",
        OL_VehicleType.VAN to "busjes",
        OL_VehicleType.TRUCK to "trucks",
    )
}
