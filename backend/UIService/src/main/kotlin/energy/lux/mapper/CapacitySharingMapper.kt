package energy.lux.mapper

import energy.lux.dto.CapacityPicture
import energy.lux.dto.CapacitySharingContract as CapacitySharingContractDto
import energy.lux.dto.CapacitySharingControl
import energy.lux.dto.CapacitySharingFlowPair
import energy.lux.dto.CapacitySharingRequest
import energy.lux.dto.CapacitySharingState
import energy.lux.engine.EnergyModel
import energy.lux.engine.dataclasses.contracts.CapacitySharingContract
import energy.lux.engine.gridconnections.GridConnection
import energy.lux.uiservices.capacitysharing.CapacitySharingCatalog
import energy.lux.uiservices.capacitysharing.CapacitySharingEffects

/**
 * Typed builder for the energy hub configurator's state (`GET /capacity-sharing`).
 */
object CapacitySharingMapper {
    private val defaults = CapacitySharingRequest()

    /**
     * Control metadata plus everything about the contracts, all of it read off the engine: the contracts
     * themselves, the flag behind the "Verwijder alles" chip, and the per-contract capacity pictures. The
     * model is the only copy — a session-side list could only ever disagree with the connections the
     * physics actually runs on, and would not survive the model being replaced by a scenario.
     */
    fun state(em: EnergyModel): CapacitySharingState {
        val contracts = CapacitySharingEffects.getAllCapacitySharingContracts(em).map(::toContract)
        return CapacitySharingState(
            controls = controls(),
            receivingPrompt = CapacitySharingEffects.RECEIVING_GC_PROMPT,
            contracts = contracts,
            hasContracts = CapacitySharingEffects.hasAnyCapacitySharingContract(em),
            flows = contracts.map { contract ->
                CapacitySharingFlowPair(
                    receiving = capacityPicture(CapacitySharingCatalog.requireGc(em, contract.receivingId)),
                    sending = capacityPicture(CapacitySharingCatalog.requireGc(em, contract.sendingId)),
                )
            },
        )
    }

    /**
     * One engine contract as the wire DTO. The engine keeps a weekday and a weekend profile for delivery
     * and for feed-in; which pair carries the capacity is what the radio index said when the contract was
     * signed, so it is read back from there. An all-zero contract cannot say which it was and reports the
     * default (BOTH); the weekend distinction is read as "the two profiles differ", which is what the
     * capacities themselves say.
     */
    private fun toContract(contract: CapacitySharingContract): CapacitySharingContractDto {
        val weekDelivery = (0..23).map { contract.getSharedDeliveryCapacityAtHourOfWeekDay_kW(it) }
        val weekendDelivery = (0..23).map { contract.getSharedDeliveryCapacityAtHourOfWeekendDay_kW(it) }
        val weekFeedin = (0..23).map { contract.getSharedFeedinCapacityAtHourOfWeekDay_kW(it) }
        val weekendFeedin = (0..23).map { contract.getSharedFeedinCapacityAtHourOfWeekendDay_kW(it) }
        val sharesDelivery = weekDelivery.any { it != 0.0 } || weekendDelivery.any { it != 0.0 }
        val sharesFeedin = weekFeedin.any { it != 0.0 } || weekendFeedin.any { it != 0.0 }
        val deliveryOrFeedin = when {
            sharesDelivery && !sharesFeedin -> CapacitySharingEffects.DELIVERY
            sharesFeedin && !sharesDelivery -> CapacitySharingEffects.FEED_IN
            else -> CapacitySharingEffects.BOTH
        }
        val week = if (sharesDelivery) weekDelivery else weekFeedin
        val weekend = if (sharesDelivery) weekendDelivery else weekendFeedin
        return CapacitySharingContractDto(
            receivingId = contract.receivingGC.p_gridConnectionID,
            sendingId = contract.sendingGC.p_gridConnectionID,
            deliveryOrFeedin = deliveryOrFeedin,
            mode = CapacitySharingEffects.DELIVERY_OR_FEEDIN_OPTIONS[deliveryOrFeedin],
            weekendDistinction = week != weekend,
            weekCapacities_kW = week,
            weekendCapacities_kW = weekend,
        )
    }

    /**
     * The 8 live controls, in the source's own top-to-bottom, left-to-right order.
     *
     * Defaults come from [CapacitySharingRequest], so the served form and the accepted body can never
     * disagree. The six capacity/time sliders carry no ActionCode in the source. They are only read at
     * confirm time, so there is deliberately no per-slider setter. The whole panel is one batched submit.
     */
    fun controls(): List<CapacitySharingControl> = listOf(
        CapacitySharingControl(
            id = "cb_capacitySharingWeekendDistinction",
            kind = "checkbox",
            column = CapacitySharingCatalog.COLUMN_NONE,
            sourceLabel = CapacitySharingEffects.WEEKEND_DISTINCTION_LABEL,
            defaultBoolean = defaults.weekendDistinction,
        ),
        CapacitySharingControl(
            id = "rb_capacitySharingDeliveryOrFeedin",
            kind = "radio",
            column = CapacitySharingCatalog.COLUMN_NONE,
            defaultNumeric = defaults.deliveryOrFeedin.toDouble(),
            options = CapacitySharingEffects.DELIVERY_OR_FEEDIN_OPTIONS,
        ),
        slider("sl_capacitySharingWeekStartTime", CapacitySharingCatalog.COLUMN_WEEK, "Start tijd (uur)", 0.0, 24.0, 1.0, defaults.weekStart_h.toDouble(), "uur"),
        slider("sl_capacitySharingWeekEndTime", CapacitySharingCatalog.COLUMN_WEEK, "Eind tijd (uur)", 0.0, 24.0, 1.0, defaults.weekEnd_h.toDouble(), "uur"),
        slider("sl_capacitySharingWeekCapacity", CapacitySharingCatalog.COLUMN_WEEK, "Capaciteit (kW)", 0.0, 2000.0, 10.0, defaults.weekCapacity_kW.toDouble(), "kW"),
        slider("sl_capacitySharingWeekendStartTime", CapacitySharingCatalog.COLUMN_WEEKEND, "Start tijd (uur)", 0.0, 24.0, 1.0, defaults.weekendStart_h.toDouble(), "uur"),
        slider("sl_capacitySharingWeekendEndTime", CapacitySharingCatalog.COLUMN_WEEKEND, "Eind tijd (uur)", 0.0, 24.0, 1.0, defaults.weekendEnd_h.toDouble(), "uur"),
        slider("sl_capacitySharingWeekendCapacity", CapacitySharingCatalog.COLUMN_WEEKEND, "Capaciteit (kW)", 0.0, 2000.0, 10.0, defaults.weekendCapacity_kW.toDouble(), "kW"),
    )

    /**
     * The capacity picture of one connection, before and after sharing.
     *
     * `defaultContracted*` is the connection's own capacity. `contracted*` is what the engine now sees,
     * shared capacity included. The difference is exactly what the contract moved. The 24-hour arrays
     * are the contract's own week/weekend profiles as the receiving side sees them.
     */
    fun capacityPicture(gc: GridConnection): CapacityPicture {
        val meta = gc.v_liveConnectionMetaData
        return CapacityPicture(
            id = gc.p_gridConnectionID,
            ownerID = gc.p_ownerID,
            defaultContractedDelivery_kW = meta.defaultContractedDeliveryCapacity_kW,
            defaultContractedFeedin_kW = meta.defaultContractedFeedinCapacity_kW,
            contractedDelivery_kW = meta.contractedDeliveryCapacity_kW,
            contractedFeedin_kW = meta.contractedFeedinCapacity_kW,
            currentSharedDelivery_kW = meta.currentSharedDeliveryCapacity_kW,
            currentSharedFeedin_kW = meta.currentSharedFeedinCapacity_kW,
            hasContract = meta.hasCapacitySharingContract(),
            sharedDeliveryWeek_kW = hours(gc, delivery = true, weekDay = true),
            sharedDeliveryWeekend_kW = hours(gc, delivery = true, weekDay = false),
            sharedFeedinWeek_kW = hours(gc, delivery = false, weekDay = true),
            sharedFeedinWeekend_kW = hours(gc, delivery = false, weekDay = false),
        )
    }

    /** The 24 hourly values of one direction/day-kind, summed over every contract this connection carries. */
    private fun hours(gc: GridConnection, delivery: Boolean, weekDay: Boolean): List<Double> {
        val meta = gc.v_liveConnectionMetaData
        return List(24) { h ->
            if (delivery) {
                if (weekDay) meta.getSharedDeliveryCapacityAtHourOfWeekDay_kW(h)
                else meta.getSharedDeliveryCapacityAtHourOfWeekendDay_kW(h)
            } else {
                if (weekDay) meta.getSharedFeedinCapacityAtHourOfWeekDay_kW(h)
                else meta.getSharedFeedinCapacityAtHourOfWeekendDay_kW(h)
            }
        }
    }

    private fun slider(
        id: String,
        column: String,
        sourceLabel: String,
        min: Double,
        max: Double,
        step: Double,
        default: Double,
        unit: String,
    ) = CapacitySharingControl(
        id = id,
        kind = "slider",
        column = column,
        sourceLabel = sourceLabel,
        min = min,
        max = max,
        step = step,
        defaultNumeric = default,
        unit = unit,
    )
}
