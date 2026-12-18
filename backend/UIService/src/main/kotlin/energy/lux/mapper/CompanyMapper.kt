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
import energy.lux.engine.optionlists.OL_Days
import energy.lux.engine.optionlists.OL_VehicleType
import energy.lux.uiservices.inputs.CompanyInputs
import energy.lux.uiservices.inputs.InputDefDefault
import energy.lux.uiservices.inputs.InputType
import energy.lux.uiservices.scenarios.CompanyScenarioRadioButton
import energy.lux.uiservices.scenarios.TripConfiguration
import energy.lux.uiservices.scenarios.VehicleScenario

/**
 * Builds the per-company catalogue document (`GET /company`) for one [CompanyInputs] and its connection.
 *
 * Layout and presentation only, mirroring what [CatalogMapper] does for the main interface. The 20 WRITABLE
 * controls come from [CompanyInputs] — their labels, bounds, values, options and refused options travel with
 * the effect that drives them, so a control's metadata cannot drift from its physics. The other 23 rows are
 * this file's own: the owner picker, the back button, the three dev-navigation buttons, the scenario radio,
 * the three "open the configurator" buttons, the twelve trip-configurator rows and the two run composites.
 * They write nothing (the dialog writes through the separate `tripConfig` key of `POST /company`), so they are
 * layout by definition.
 *
 * ### Which widget a control is drawn with is decided HERE
 *
 * [InputType] describes the VALUE domain — continuous, boolean, a discrete index into `options`, or none for a button. The
 * company screen's `kind` names a WIDGET, and the two are not the same axis: the main interface draws an
 * `ENUM` as a dropdown and this screen draws the same shape as a radio group. So the definition says what a
 * control IS and this file says how it is rendered — which is exactly the split [CatalogMapper] already
 * keeps with `GROUP_ORDER`.
 */
object CompanyMapper {

    /** Every control of the screen, live or not — the denominator of the coverage statement. */
    const val TOTAL_CONTROLS = 43

    private const val NO_PRESET_SELECTED = -1

    /** [InputType] (what the value IS) to this screen's `kind` (how it is DRAWN). See the class comment. */
    private fun widgetFor(d: InputDefDefault): String = when (d.kind()) {
        InputType.SLIDER -> "slider"
        InputType.CHECKBOX -> "checkbox"
        InputType.ENUM -> "radio"
        else -> throw IllegalArgumentException("unknown input kind for ${d.id()}")
    }

    /**
     * [company] is the catalogue's company category — the screen this document belongs to. Its definitions
     * hold no connection: every reader and range reader is handed [gc], the connection whose screen is open.
     */
    fun toResponse(
        company: CompanyInputs,
        em: EnergyModel,
        gc: GridConnection,
    ): CompanyResponse {
        val gcs = listOf(gc)
        val vehicleBoundsSource = VehicleScenario.companySliderBoundsSource(em, gc)
        val byGroup = company.inputObjects.groupBy { it.group() }
        // A control that has nothing to act on for this connection is left out.
        fun defsOf(group: String): List<CompanyControl> =
            (byGroup[group] ?: emptyList())
                .filter { it.shown()?.read(em, gcs) != false }
                .map { fromDef(it, em, gcs, vehicleBoundsSource) }

        val groups = listOf(
            CompanyControlGroup("identity", "Geselecteerde Aansluiting", identityControls()),
            CompanyControlGroup("scenario", "Scenario", scenarioControls(em, gc)),
            CompanyControlGroup("grid", "Aansluiting", defsOf("grid")),
            CompanyControlGroup("electricity", "Elektriciteit", defsOf("electricity")),
            CompanyControlGroup("heat", "Warmte", defsOf("heat")),
            CompanyControlGroup("mobility", "Transport", defsOf("mobility") + tripMenuButtons(em, gc)),
            CompanyControlGroup("tripconfig", "Rijtijden configureren", tripConfigControls(em, gc)),
            CompanyControlGroup("run", "Doorrekenen", runControls()),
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
                total = TOTAL_CONTROLS,
                emitted = emitted,
                live = live,
                blocked = emitted - live,
            ),
        )
    }

    /**
     * One writable control, off its definition — this screen's counterpart of `CatalogMapper.toSlider`.
     *
     * The bounds-carrying fields are emitted for sliders only, as the document has always done: a checkbox
     * has a `min`/`max`/`step` on the definition (0..1) because every [InputDefDefault] does, but sending them would
     * be noise the screen has never read. As in [CatalogMapper], the bounds come from the range reader when
     * there is one, and a reader that cannot produce a finite number falls back to the declared default.
     */
    private fun fromDef(
        d: InputDefDefault,
        em: EnergyModel,
        gcs: List<GridConnection>,
        vehicleBoundsSource: String,
    ): CompanyControl {
        val slider = d.kind() == InputType.SLIDER
        val liveRange = if (slider) d.range()?.read(em, gcs) else null
        val raw = d.reader()?.read(em, gcs) ?: Double.NaN
        // A connection on an option the engine can not build again can not leave it either, so the control is
        // shown disabled, with the refused option's reason. CompanyInputs.applyValue refuses the change as well.
        val onRefusedOption = CompanyInputs.isOnRefusedOption(em, d, gcs)
        return CompanyControl(
            id = d.id(),
            kind = widgetFor(d),
            labelDutch = d.labelDutch(),
            labelEnglish = d.labelEnglish(),
            served = true,
            reason = null,
            unit = if (slider) d.unit() else null,
            min = if (slider) liveRange?.get(0) ?: d.min() else null,
            max = if (slider) liveRange?.get(1) ?: d.max() else null,
            step = if (slider) d.step() else null,
            value = if (raw.isFinite()) raw else d.defaultValue(),
            options = d.options() ?: emptyList(),
            disabledOptions = d.disabledOptions(),
            optionReason = d.optionReason(),
            disabled = onRefusedOption,
            disabledReason = if (onRefusedOption) d.optionReason() else null,
            infoDutch = d.infoDutch(),
            infoEnglish = d.infoEnglish(),
            // The one row annotation InputDefDefault has no slot for, and the only one the nine vehicle sliders
            // share: whether their bounds came from the project's scenario record or from the live fleet.
            boundsSource = if (d.id() in CompanyInputs.vehicleSliderIds()) vehicleBoundsSource else null,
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

    private fun identityControls(): List<CompanyControl> = listOf(
        combo("cb_selectGC", "Geselecteerde Aansluiting:", "Selected grid connection:", true, null),
        button("button_returnToMainUI", "Terug naar hoofdscherm", "Back to main screen", true, null),
        button("button1", "Go to GC in engine", "Go to GC in engine", false, WHY_DEV_NAV),
        button("button2", "Go to Building in engine", "Go to Building in engine", false, WHY_DEV_NAV),
        button("button3", "Go to Owner in engine", "Go to Owner in engine", false, WHY_DEV_NAV),
    )

    /**
     * The per-company scenario radio, which is a PRESET button and not a state: pressing "Toekomstplannen"
     * applies this connection's own future record, and nothing about the area scenario decides which position
     * it shows. It is served with no option selected, because none of them describes where the connection is.
     * Its options are the [CompanyScenarioRadioButton]s, which [CompanyInputs.applyValue] applies by position.
     *
     * A connection the loader gave no scenario record (`scenarioTracked: false`) has nothing either preset
     * could apply, and the row says so instead of pretending the choice does something.
     */
    private fun scenarioControls(em: EnergyModel, gc: GridConnection): List<CompanyControl> {
        val tracked = em.c_scenarioMap_Current.containsKey(gc.p_uid) ||
            em.c_scenarioMap_Future.containsKey(gc.p_uid)
        val scenarios = CompanyScenarioRadioButton.entries
        val control = radio(
            CompanyInputs.SCENARIO_RADIO_ID, "Selecteer een scenario", "Select a scenario",
            scenarios.map { it.scenarioNameDutch },
            NO_PRESET_SELECTED,
            true, null,
        ).copy(
            optionInfoDutch = scenarios.map { it.scenarioInfoDutch },
            optionInfoEnglish = scenarios.map { it.scenarioInfoEnglish },
            scenarioTracked = tracked,
            disabledOptions = if (!tracked) scenarios.indices.toList() else emptyList(),
            optionReason = if (!tracked) {
                "Deze aansluiting heeft geen eigen scenario-record in het projectbestand " +
                    "(alleen bedrijven met enquete-/toekomstgegevens hebben er een), dus Huidig en " +
                    "Toekomstplannen zijn voor deze aansluiting niet gedefinieerd."
            } else null,
        )
        return listOf(control)
    }

    /**
     * The three "open the configurator" buttons. Each carries the stored week grid for its vehicle class (null
     * when none was set), so reopening the dialog shows what was configured — the port of
     * `f_initializeVehicleTripsConfigurationMenuButtons`.
     */
    private fun tripMenuButtons(em: EnergyModel, gc: GridConnection): List<CompanyControl> =
        listOf(OL_VehicleType.CAR, OL_VehicleType.VAN, OL_VehicleType.TRUCK).map { t ->
            button(
                "button_openVehicleTripsConfigurationMenu_" + t.toString().lowercase(),
                "Configureer rijtijden (" + TRIP_MENU_LABELS.getValue(t).first + ")",
                "Configure driving times (" + TRIP_MENU_LABELS.getValue(t).second + ")",
                true, null,
            ).copy(
                vehicleType = t.toString(),
                vehicleCount = vehiclesOfType(gc, t),
                stored = storedTripConfig(em, gc, t),
            )
        }

    /**
     * The twelve trip-configurator controls. The confirm, cancel and reset buttons and the weekly-distance box
     * are the dialog's own; the engine work behind them is reached through the `tripConfig` key of
     * `POST /company`, never through `values` — which is why none of them is an [InputDefDefault].
     */
    private fun tripConfigControls(em: EnergyModel, gc: GridConnection): List<CompanyControl> {
        val out = ArrayList<CompanyControl>()
        // The dialog is per vehicle class; the checkbox row shows the CAR configuration when one exists, which
        // is the class the source's menu opens on first. Every class's own grid rides on its open-button above.
        val stored = TripConfiguration.stored(em, gc, OL_VehicleType.CAR)
        out.add(
            checkbox(
                "cb_configureVehicleTrips_dailyDistinction", "Verschil per dag", "Differentiate per day",
                stored != null && stored.dailyDistinctionEnabled(),
                true, null,
            )
        )
        val days = listOf(
            TripDay("cb_configureVehicleTripsMonday", "Maandag", "Monday", OL_Days.MONDAY),
            TripDay("cb_configureVehicleTripsTuesday", "Dinsdag", "Tuesday", OL_Days.TUESDAY),
            TripDay("cb_configureVehicleTripsWednesday", "Woensdag", "Wednesday", OL_Days.WEDNESDAY),
            TripDay("cb_configureVehicleTripsThursday", "Donderdag", "Thursday", OL_Days.THURSDAY),
            TripDay("cb_configureVehicleTripsFriday", "Vrijdag", "Friday", OL_Days.FRIDAY),
            TripDay("cb_configureVehicleTripsSaturday", "Zaterdag", "Saturday", OL_Days.SATURDAY),
            TripDay("cb_configureVehicleTripsSunday", "Zondag", "Sunday", OL_Days.SUNDAY),
        )
        for (d in days) {
            // No stored configuration = every day active, which is the source's default grid — not a guess.
            val on = stored == null || stored.activeDays().isEmpty() || stored.activeDays().contains(d.day)
            out.add(checkbox(d.id, d.labelDutch, d.labelEnglish, on, true, null))
        }
        out.add(
            button(
                "button_confirm_configureVehicleTrips", "Voltooi voertuig rijtijden configuratie",
                "Finish vehicle driving times configuration", true, null,
            )
        )
        // "Annuleren" is deliberately the one row with no engine call: closing the dialog changes nothing,
        // which is exactly what f_closeVehicleTripsConfigurationMenu does.
        out.add(button("button_cancel_configureVehicleTrips", "Annuleren", "Cancel", true, null))
        out.add(
            button("button_configureVehicleTrips_reset", "reset values", "Reset values", true, null)
                .copy(value = if (TripConfiguration.hasCustom(em, gc)) 1.0 else 0.0) // nothing stored = nothing to reset
        )
        out.add(
            CompanyControl(
                id = "eb_configureVehicleTrips_weeklyDistance_km",
                kind = "editbox",
                labelDutch = "Weekafstand",
                labelEnglish = "Week distance",
                served = true,
                reason = null,
                unit = "km",
                value = stored?.weeklyTravelDistance_km(),
            )
        )
        return out
    }

    /** The two run composites. Neither writes anything. */
    private fun runControls(): List<CompanyControl> = listOf(
        composite("gr_simulateYearToCalculateKPIs", "Simuleer jaar voor KPI's", "Simulate year for KPIs", true, null),
        composite("button_errorOK", "OK", "OK", true, null),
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

    private data class TripDay(val id: String, val labelDutch: String, val labelEnglish: String, val day: OL_Days)

    private fun base(id: String, kind: String, labelDutch: String, labelEnglish: String, served: Boolean, reason: String?) =
        CompanyControl(
            id = id,
            kind = kind,
            labelDutch = labelDutch,
            labelEnglish = labelEnglish,
            served = served,
            reason = reason,
        )

    private fun checkbox(
        id: String,
        labelDutch: String,
        labelEnglish: String,
        value: Boolean,
        served: Boolean,
        reason: String?,
    ) = base(id, "checkbox", labelDutch, labelEnglish, served, reason).copy(value = if (value) 1.0 else 0.0)

    private fun radio(
        id: String,
        labelDutch: String,
        labelEnglish: String,
        options: List<String>,
        value: Int,
        served: Boolean,
        reason: String?,
    ) = base(id, "radio", labelDutch, labelEnglish, served, reason).copy(options = options, value = value.toDouble())

    private fun combo(id: String, labelDutch: String, labelEnglish: String, served: Boolean, reason: String?) =
        base(id, "combo", labelDutch, labelEnglish, served, reason)

    private fun button(id: String, labelDutch: String, labelEnglish: String, served: Boolean, reason: String?) =
        base(id, "button", labelDutch, labelEnglish, served, reason)

    private fun composite(id: String, labelDutch: String, labelEnglish: String, served: Boolean, reason: String?) =
        base(id, "composite", labelDutch, labelEnglish, served, reason)

    private const val WHY_DEV_NAV =
        "AnyLogic-only: springt naar het agent-venster van de aansluiting/het pand/de eigenaar in de " +
            "AnyLogic-ontwikkelomgeving. Heeft in een webinterface geen equivalent."

    private val TRIP_MENU_LABELS = mapOf(
        OL_VehicleType.CAR to ("auto's" to "cars"),
        OL_VehicleType.VAN to ("busjes" to "vans"),
        OL_VehicleType.TRUCK to ("trucks" to "trucks"),
    )
}
