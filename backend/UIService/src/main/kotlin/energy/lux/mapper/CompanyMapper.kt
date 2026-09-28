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
import energy.lux.uiservices.inputs.InputDef
import energy.lux.uiservices.inputs.InputType
import energy.lux.uiservices.inputs.CompanyInputs
import energy.lux.uiservices.catalog.CompanyEffects
import energy.lux.uiservices.scenarios.TripConfiguration

/**
 * Builds the per-company catalogue document (`GET /company`) for one [CompanyInputs] and its connection.
 *
 * Layout and presentation only, mirroring what [CatalogMapper] does for the main interface. The 20 WRITABLE
 * controls come from [CompanyInputs] — their labels, bounds, values, options and refused options travel with
 * the effect that drives them, so a control's metadata cannot drift from its physics. The other 22 rows are
 * this file's own: the owner picker, the dev-navigation buttons, the scenario radio, the three
 * "open the configurator" buttons, the twelve trip-configurator rows and the two run composites. They write
 * nothing (the dialog writes through the separate `tripConfig` key of `POST /company`), so they are layout by
 * definition.
 *
 * ### Which widget a control is drawn with is decided HERE
 *
 * [InputType] describes the VALUE domain — continuous, boolean, or a discrete index into `options`. The
 * company screen's `kind` names a WIDGET, and the two are not the same axis: the main interface draws an
 * `ENUM` as a dropdown and this screen draws the same shape as a radio group. So the definition says what a
 * control IS and this file says how it is rendered — which is exactly the split [CatalogMapper] already
 * keeps with `GROUP_ORDER`.
 * Same document as [CompanyInputs.toMap] — same groups, same 43 controls, same field names — but
 * built directly as [CompanyResponse] instead of `Map<String, Object>`, so the endpoint call tree
 * stays strongly typed. The physics readers ([CompanyEffects], [VehicleScenario], [TripConfiguration])
 * are shared with the legacy path, so the numbers cannot drift from it.
 */
object CompanyMapper {

    /** Every control of the screen, live or not — the denominator of the coverage statement. */
    const val TOTAL_CONTROLS = 42

    /** [InputType] (what the value IS) to this screen's `kind` (how it is DRAWN). See the class comment. */
    private fun widgetFor(d: InputDef): String = when (d.kind()) {
        InputType.SLIDER -> "slider"
        InputType.CHECKBOX -> "checkbox"
        InputType.ENUM -> "radio"
        else -> throw IllegalArgumentException("unknown input kind for ${d.id()}")
    }

    /**
     * [company] is the catalogue's company category — the screen this document belongs to. Taken as a
     * parameter rather than reached statically for the same reason [CatalogMapper] takes the whole
     * catalogue: when the category's 43 controls become `InputDef`s, this is the seam that changes.
     */
    fun toResponse(
        company: CompanyInputs,
        em: EnergyModel,
        gc: GridConnection,
        inputs: CompanyInputs,
        areaScenario: String? = null,
    ): CompanyResponse {
        val byGroup = inputs.inputObjects.groupBy { it.group() }
        fun defsOf(group: String): List<CompanyControl> =
            (byGroup[group] ?: emptyList()).map { fromDef(it, em, inputs) }

        val groups = listOf(
            CompanyControlGroup("identity", "Geselecteerde Aansluiting", identityControls()),
            CompanyControlGroup("scenario", "Scenario", scenarioControls(em, gc, areaScenario)),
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
     * One writable control, off its definition.
     *
     * The bounds-carrying fields are emitted for sliders only, as the document has always done: a checkbox
     * has a `min`/`max`/`step` on the definition (0..1) because every [InputDef] does, but sending them would
     * be noise the screen has never read. A reader that cannot produce a finite number falls back to the
     * declared default, the same substitution [CatalogMapper] makes.
     */
    private fun fromDef(d: InputDef, em: EnergyModel, inputs: CompanyInputs): CompanyControl {
        val slider = d.kind() == InputType.SLIDER
        val raw = d.reader()?.read(em) ?: Double.NaN
        return CompanyControl(
            id = d.id(),
            kind = widgetFor(d),
            label = d.label(),
            served = true,
            reason = null,
            unit = if (slider) d.unit() else null,
            min = if (slider) d.min() else null,
            max = if (slider) d.max() else null,
            step = if (slider) d.step() else null,
            value = if (raw.isFinite()) raw else d.defaultValue(),
            options = d.options() ?: emptyList(),
            disabledOptions = d.disabledOptions(),
            optionReason = d.optionReason(),
            // The one row annotation InputDef has no slot for, and the only one the nine vehicle sliders
            // share: whether their bounds came from the project's scenario record or from the live fleet.
            boundsSource = if (d.id() in CompanyInputs.vehicleSliderIds()) inputs.vehicleBoundsSource else null,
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
        combo("cb_selectGC", "Geselecteerde Aansluiting:", true, null),
        button("button_returnToMainUI", "Terug naar hoofdscherm", true, null),
        button("button1", "Go to GC in engine", false, WHY_DEV_NAV),
        button("button2", "Go to Building in engine", false, WHY_DEV_NAV),
        button("button3", "Go to Owner in engine", false, WHY_DEV_NAV),
    )

    /**
     * The per-company scenario radio. Reworking per-company scenarios is out of scope for the CompanyInputs
     * refactor, so this row is unchanged: it is still built here rather than from a definition, and
     * [CompanyInputs.applyValues] still applies it by id.
     */
    private fun scenarioControls(em: EnergyModel, gc: GridConnection, areaScenario: String?): List<CompanyControl> {
        val tracked = em.c_scenarioMap_Current.containsKey(gc.p_uid) ||
            em.c_scenarioMap_Future.containsKey(gc.p_uid)
        val control = radio(
            CompanyInputs.SCENARIO_RADIO_ID, "Selecteer een scenario",
            listOf("Huidige situatie", "Toekomstplannen", "Custom"),
            scenarioRadioIndex(areaScenario),
            true, null,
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

    /**
     * The three "open the configurator" buttons. Each carries the stored week grid for its vehicle class (null
     * when none was set), so reopening the dialog shows what was configured — the port of
     * `f_initializeVehicleTripsConfigurationMenuButtons`.
     */
    private fun tripMenuButtons(em: EnergyModel, gc: GridConnection): List<CompanyControl> =
        listOf(OL_VehicleType.CAR, OL_VehicleType.VAN, OL_VehicleType.TRUCK).map { t ->
            button(
                "button_openVehicleTripsConfigurationMenu_" + t.toString().lowercase(),
                "Configureer rijtijden (" + TRIP_MENU_LABELS.getValue(t) + ")",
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
     * `POST /company`, never through `values` — which is why none of them is an [InputDef].
     */
    private fun tripConfigControls(em: EnergyModel, gc: GridConnection): List<CompanyControl> {
        val out = ArrayList<CompanyControl>()
        // The dialog is per vehicle class; the checkbox row shows the CAR configuration when one exists, which
        // is the class the source's menu opens on first. Every class's own grid rides on its open-button above.
        val stored = TripConfiguration.stored(em, gc, OL_VehicleType.CAR)
        out.add(
            checkbox(
                "cb_configureVehicleTrips_dailyDistinction", "Verschil per dag",
                stored != null && stored.dailyDistinctionEnabled(),
                true, null,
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
            // No stored configuration = every day active, which is the source's default grid — not a guess.
            val on = stored == null || stored.activeDays().isEmpty() || stored.activeDays().contains(day)
            out.add(checkbox(id, label, on, true, null))
        }
        out.add(button("button_confirm_configureVehicleTrips", "Voltooi voertuig rijtijden configuratie", true, null))
        // "Annuleren" is deliberately the one row with no engine call: closing the dialog changes nothing,
        // which is exactly what f_closeVehicleTripsConfigurationMenu does.
        out.add(button("button_cancel_configureVehicleTrips", "Annuleren", true, null))
        out.add(
            button("button_configureVehicleTrips_reset", "reset values", true, null)
                .copy(value = if (TripConfiguration.hasCustom(em, gc)) 1.0 else 0.0) // nothing stored = nothing to reset
        )
        out.add(
            CompanyControl(
                id = "eb_configureVehicleTrips_weeklyDistance_km",
                kind = "editbox",
                label = "Weekafstand",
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
        composite("gr_simulateYearToCalculateKPIs", "Simuleer jaar voor KPI's", true, null),
        composite("button_errorOK", "OK", true, null),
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

    /**
     * The radio index the source's own `f_setScenario` leaves behind: 0 for the current situation, 1 for the
     * future plans, 2 (Custom) for anything else — including every named area scenario that is not one of
     * those two, because for a single company those differ from "Huidig" only through manual state.
     */
    private fun scenarioRadioIndex(areaScenario: String?): Int = when (areaScenario) {
        "Huidige situatie" -> 0
        "Toekomstplannen" -> 1
        else -> 2
    }

    private fun base(id: String, kind: String, label: String, served: Boolean, reason: String?) =
        CompanyControl(id = id, kind = kind, label = label, served = served, reason = reason)

    private fun checkbox(id: String, label: String, value: Boolean, served: Boolean, reason: String?) =
        base(id, "checkbox", label, served, reason).copy(value = if (value) 1.0 else 0.0)

    private fun radio(id: String, label: String, options: List<String>, value: Int, served: Boolean, reason: String?) =
        base(id, "radio", label, served, reason).copy(options = options, value = value.toDouble())

    private fun combo(id: String, label: String, served: Boolean, reason: String?) =
        base(id, "combo", label, served, reason)

    private fun button(id: String, label: String, served: Boolean, reason: String?) =
        base(id, "button", label, served, reason)

    private fun composite(id: String, label: String, served: Boolean, reason: String?) =
        base(id, "composite", label, served, reason)

    private const val WHY_DEV_NAV =
        "AnyLogic-only: springt naar het agent-venster van de aansluiting/het pand/de eigenaar in de " +
            "AnyLogic-ontwikkelomgeving. Heeft in een webinterface geen equivalent."

    private val TRIP_MENU_LABELS = mapOf(
        OL_VehicleType.CAR to "auto's",
        OL_VehicleType.VAN to "busjes",
        OL_VehicleType.TRUCK to "trucks",
    )
}
