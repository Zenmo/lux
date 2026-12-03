package energy.lux.uiservices.capacitysharing;
import static com.anylogic.engine.UtilitiesArray.max;

import energy.lux.dto.CapacitySharingRefusalReason;
import energy.lux.engine.*;
import energy.lux.engine.dataclasses.contracts.J_CapacitySharingContract;
import energy.lux.engine.gridconnections.GridConnection;
import java.util.ArrayList;
import java.util.List;

/**
 * FAITHFUL port of the NFATO / capacity-sharing wizard bodies from {@code Agents/tabEHub/Code/Functions.java}
 * and the {@code button_confirm_capacitySharingContract} / {@code button_remove_capacitySharingContracts}
 * ActionCodes in {@code Agents/tabEHub/Levels/Level.level.xml}.
 *
 * <p><b>The engine side was already done.</b> {@link J_CapacitySharingContract} is a verbatim port whose
 * constructor registers itself on both GCs, {@code J_ConnectionMetaData.getContractedDeliveryCapacity_kW()}
 * already adds the shared capacity, and {@code GridConnection.f_calculateEnergyBalance} already calls
 * {@code updateGridCapacitySharingManager} every tick. What was missing — and is ported here — is only the
 * wizard: slider values -> two 24h arrays, the capacity check, and contract creation/removal.
 * (docs/ui/TAB_SPEC.md:255 claimed the engine had no equivalent; that was stale, measured 2026-07-17.)
 *
 * <p><b>What is faithful.</b> {@link #constructCapacitySharingArrays} is verbatim including the night-wrap
 * branch and the {@code (int)} truncation of the slider values; {@link #checkCapacitySharingContract} keeps
 * the source's per-mode branching, its {@code max(max(week), max(weekend))} reduction and its comparison
 * against the DEFAULT (unshared) contracted capacity; {@link #setCapacitySharingContract} keeps the
 * delivery/feedin/both switch and the {@code IllegalStateException} on an invalid radio index. The
 * bug-compatible aliasing of the source is preserved too: with the weekend distinction off,
 * {@code weekendCapacities} is the SAME array instance as {@code weekCapacities} (source r.210), so the
 * contract stores one array under two fields.
 *
 * <p><b>What is stripped / reconstructed — see the report, none of it silent:</b>
 * <ul>
 *   <li>GERECONSTRUEERD: {@code zero_Interface.f_setErrorScreen(...)} + {@code return false} becomes a
 *       {@link CheckResult} carrying the source's verbatim message. The server turns it into a structured
 *       error; the source's mixed error idiom (throw for null/equal GCs, error screen for insufficient
 *       capacity) is otherwise preserved exactly.</li>
 *   <li>STRIPPED: the trailing {@code f_setScenarioToCustom()} + {@code f_resetSettings()} of both
 *       ActionCodes — same convention as the collection-wide input effects: the server applies the batch and then runs
 *       {@code em.f_runRapidSimulation()} ONCE.</li>
 *   <li>NOT PORTED: {@code f_checkGISRegion} (source r.44-72) — an AnyLogic hit-test over
 *       {@code pop_GIS_Buildings.gisRegion.contains(x,y)}. That is presentation, not physics; the frontend
 *       owns the BAG shapes and supplies {@code p_gridConnectionID} directly. Owner decision 2026-07-17.</li>
 * </ul>
 *
 * <p>Governance: engine physics — faithful, bug-for-bug, not autonomously "improved" (CLAUDE.md).
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
public final class CapacitySharingEffects {

    private CapacitySharingEffects() {}

    /** Radio index of {@code rb_capacitySharingDeliveryOrFeedin} (source default = 2). */
    public static final int DELIVERY = 0;
    public static final int FEED_IN = 1;
    public static final int BOTH = 2;

    /**
     * G3-U3b — the UI-remake's ONLY data-carrying tabEHub delta: {@code rb_capacitySharingDeliveryOrFeedin}'s
     * option texts were translated to Dutch ("Delivery" / "Feed in" / "Both" -> "Afname" / "Teruglevering" /
     * "Beide"). Indices and the default (2 = BOTH) are UNCHANGED — the constants above and
     * {@code CapacitySharingTest.radioIndicesMatchTheSource()} still hold. Exposed here in radio order so the
     * frontend can render the control from data when capacity sharing gets a UI; it has none today.
     * Moves to the middle layer when the design lands (Track K).
     */
    public static final List<String> DELIVERY_OR_FEEDIN_OPTIONS = List.of("Afname", "Teruglevering", "Beide");

    /** {@code cb_capacitySharingWeekendDistinction} label — remake capitalised it (was "verschil week & weekend"). */
    public static final String WEEKEND_DISTINCTION_LABEL = "Verschil week & weekend";

    /**
     * {@code t_capacitySharingRecievingGC}'s initial text in the remake. FLAGGED, NOT FIXED: the source's own
     * reset function still writes the OLD sentence ("Klik op een gebouw dat capaciteit gaat ontvangen"), so
     * after the first reset the panel shows different wording than on entry. Bug-compatible per the
     * faithfulness rule; see REMAKE_SPEC - tabMobility + tabEHub, gr_nfatoSettings.
     */
    public static final String RECEIVING_GC_PROMPT = "Klik het bedrijf dat capaciteit gaat ontvangen";

    /**
     * Outcome of {@link #checkCapacitySharingContract}. GERECONSTRUEERD: the source calls
     * {@code zero_Interface.f_setErrorScreen(msg, 0, 0)} and returns {@code false}; headless there is no
     * error screen, so the verbatim message travels with the result instead. Next to it travel which
     * refusal it is and the values it names, so the screen can write the sentence in the chosen language.
     */
    public record CheckResult(boolean ok, String message, String reason, String sender, double requested_kW) {
        static final CheckResult OK = new CheckResult(true, null, null, null, 0);
        static CheckResult fail(String message, String reason, String sender, double requested_kW) {
            return new CheckResult(false, message, reason, sender, requested_kW);
        }
    }

    /**
     * The guard against a missing connection or one picked twice. It is still an {@link IllegalStateException},
     * so it is caught as before; its own type lets the endpoint say which refusal it is.
     */
    public static final class PickTwoException extends IllegalStateException {
        public PickTwoException(String message) {
            super(message);
        }
    }

    /**
     * f_constructCapacitySharingArrays (tabEHub/Functions.java:144). Verbatim, with the slider reads lifted
     * to parameters: {@code (int) sl_capacitySharingWeek*.getValue()} truncation is preserved by the
     * {@code int} parameter types, and the caller does the same {@code (int)} cast on the raw slider value.
     *
     * <p>Returns {@code {weekCapacities, weekendCapacities}}. Bug-compat: when {@code weekendDistinction} is
     * false the source assigns {@code weekendCapacities = weekCapacities} (r.210) — the SAME instance, not a
     * copy. Kept.
     */
    public static double[][] constructCapacitySharingArrays(int weekStart_h, int weekEnd_h, int weekCapacity_kW,
                                                            boolean weekendDistinction,
                                                            int weekendStart_h, int weekendEnd_h, int weekendCapacity_kW) {
        double[] weekCapacities = new double[24];
        double[] weekendCapacities = new double[24];

        if (weekStart_h < weekEnd_h) {
            for (int i = 0; i < weekStart_h; i++) {
                weekCapacities[i] = 0;
            }
            for (int j = weekStart_h; j < weekEnd_h; j++) {
                weekCapacities[j] = weekCapacity_kW;
            }
            for (int k = weekEnd_h; k < 24; k++) {
                weekCapacities[k] = 0;
            }
        } else { // If the start time is higher than the end time we share capacity at night
            for (int i = 0; i < weekEnd_h; i++) {
                weekCapacities[i] = weekCapacity_kW;
            }
            for (int j = weekEnd_h; j < weekStart_h; j++) {
                weekCapacities[j] = 0;
            }
            for (int k = weekStart_h; k < 24; k++) {
                weekCapacities[k] = weekCapacity_kW;
            }
        }

        if (weekendDistinction) {
            if (weekendStart_h < weekendEnd_h) {
                for (int i = 0; i < weekendStart_h; i++) {
                    weekendCapacities[i] = 0;
                }
                for (int j = weekendStart_h; j < weekendEnd_h; j++) {
                    weekendCapacities[j] = weekendCapacity_kW;
                }
                for (int k = weekendEnd_h; k < 24; k++) {
                    weekendCapacities[k] = 0;
                }
            } else { // If the start time is higher than the end time we share capacity at night
                for (int i = 0; i < weekendEnd_h; i++) {
                    weekendCapacities[i] = weekendCapacity_kW;
                }
                for (int j = weekendEnd_h; j < weekendStart_h; j++) {
                    weekendCapacities[j] = 0;
                }
                for (int k = weekendStart_h; k < 24; k++) {
                    weekendCapacities[k] = weekendCapacity_kW;
                }
            }
        } else {
            // no distinction means the settings are the same during the weekend
            weekendCapacities = weekCapacities;
        }

        return new double[][]{weekCapacities, weekendCapacities};
    }

    /**
     * f_checkCapacitySharingContract (tabEHub/Functions.java:74). Verbatim, except that the two
     * {@code f_setErrorScreen} + {@code return false} paths become {@link CheckResult#fail} carrying the
     * source's message verbatim.
     *
     * <p>Bug-compat kept: the source compares against {@code getDefaultContractedDeliveryCapacity_kW()} — the
     * sending GC's capacity BEFORE any sharing — while subtracting the capacity already shared per hour. The
     * {@code IllegalStateException} on null/identical GCs is the source's own (r.76-78), so clicking Voltooi
     * before picking two buildings throws rather than showing an error screen.
     */
    public static CheckResult checkCapacitySharingContract(GridConnection receivingGC, GridConnection sendingGC,
                                                           int deliveryOrFeedin,
                                                           double[] weekCapacities, double[] weekendCapacities) {
        if (receivingGC == null || sendingGC == null || receivingGC == sendingGC) {
            throw new PickTwoException("Invalid Capacity sharing contract settings, Please select two (different) gridconnections.");
        }

        double[] weekTestDelivery = new double[24];
        double[] weekendTestDelivery = new double[24];
        double[] weekTestFeedin = new double[24];
        double[] weekendTestFeedin = new double[24];

        double maxSharedDeliveryCapacity_kW;
        double maxSharedFeedinCapacity_kW;

        switch (deliveryOrFeedin) {
            case DELIVERY:
                for (int i = 0; i < 24; i++) {
                    weekTestDelivery[i] = weekCapacities[i] - sendingGC.v_liveConnectionMetaData.getSharedDeliveryCapacityAtHourOfWeekDay_kW(i);
                    weekendTestDelivery[i] = weekendCapacities[i] - sendingGC.v_liveConnectionMetaData.getSharedDeliveryCapacityAtHourOfWeekendDay_kW(i);
                }
                maxSharedDeliveryCapacity_kW = Math.max(max(weekTestDelivery), max(weekendTestDelivery));

                // Check if sendingGC has enough capacity with the original connection capacity
                if (maxSharedDeliveryCapacity_kW > sendingGC.v_liveConnectionMetaData.getDefaultContractedDeliveryCapacity_kW()) {
                    return CheckResult.fail("Invalid Capacity Sharing settings, " + sendingGC.p_ownerID
                            + " does not have a delivery capacity of " + maxSharedDeliveryCapacity_kW + " kW available",
                            CapacitySharingRefusalReason.CAPACITY_SHARING_DELIVERY, sendingGC.p_ownerID, maxSharedDeliveryCapacity_kW);
                }
                return CheckResult.OK;
            case FEED_IN:
                for (int i = 0; i < 24; i++) {
                    weekTestFeedin[i] = weekCapacities[i] - sendingGC.v_liveConnectionMetaData.getSharedFeedinCapacityAtHourOfWeekDay_kW(i);
                    weekendTestFeedin[i] = weekendCapacities[i] - sendingGC.v_liveConnectionMetaData.getSharedFeedinCapacityAtHourOfWeekendDay_kW(i);
                }
                maxSharedFeedinCapacity_kW = Math.max(max(weekTestFeedin), max(weekendTestFeedin));

                // Check if gc2 has enough capacity with the original connection capacity
                if (maxSharedFeedinCapacity_kW > sendingGC.v_liveConnectionMetaData.getDefaultContractedFeedinCapacity_kW()) {
                    return CheckResult.fail("Invalid Non-Firm ATO Settings, " + sendingGC.p_ownerID
                            + " does not have a feed in capacity of " + maxSharedFeedinCapacity_kW + " kW available",
                            CapacitySharingRefusalReason.NON_FIRM_ATO_FEEDIN, sendingGC.p_ownerID, maxSharedFeedinCapacity_kW);
                }
                return CheckResult.OK;
            case BOTH:
                for (int i = 0; i < 24; i++) {
                    weekTestDelivery[i] = weekCapacities[i] - sendingGC.v_liveConnectionMetaData.getSharedDeliveryCapacityAtHourOfWeekDay_kW(i);
                    weekendTestDelivery[i] = weekendCapacities[i] - sendingGC.v_liveConnectionMetaData.getSharedDeliveryCapacityAtHourOfWeekendDay_kW(i);
                }
                for (int i = 0; i < 24; i++) {
                    weekTestFeedin[i] = weekCapacities[i] - sendingGC.v_liveConnectionMetaData.getSharedFeedinCapacityAtHourOfWeekDay_kW(i);
                    weekendTestFeedin[i] = weekendCapacities[i] - sendingGC.v_liveConnectionMetaData.getSharedFeedinCapacityAtHourOfWeekendDay_kW(i);
                }

                maxSharedDeliveryCapacity_kW = Math.max(max(weekTestDelivery), max(weekendTestDelivery));
                maxSharedFeedinCapacity_kW = Math.max(max(weekTestFeedin), max(weekendTestFeedin));

                // Check if sendingGC has enough capacity with the original connection capacity
                if (maxSharedDeliveryCapacity_kW > sendingGC.v_liveConnectionMetaData.getDefaultContractedDeliveryCapacity_kW()) {
                    return CheckResult.fail("Invalid Non-Firm ATO Settings, " + sendingGC.p_ownerID
                            + " does not have a delivery capacity of " + maxSharedDeliveryCapacity_kW + " kW available",
                            CapacitySharingRefusalReason.NON_FIRM_ATO_DELIVERY, sendingGC.p_ownerID, maxSharedDeliveryCapacity_kW);
                } else if (maxSharedFeedinCapacity_kW > sendingGC.v_liveConnectionMetaData.getDefaultContractedFeedinCapacity_kW()) {
                    return CheckResult.fail("Invalid Non-Firm ATO Settings, " + sendingGC.p_ownerID
                            + " does not have a feed in capacity of " + maxSharedFeedinCapacity_kW + " kW available",
                            CapacitySharingRefusalReason.NON_FIRM_ATO_FEEDIN, sendingGC.p_ownerID, maxSharedFeedinCapacity_kW);
                }
                return CheckResult.OK;
            default:
                throw new IllegalStateException("Invalid Setting in rb_deliveryOrFeedin");
        }
    }

    /**
     * f_setCapacitySharingContract (tabEHub/Functions.java:1). Verbatim. The constructed contract registers
     * itself on both GCs and runs its first {@code update()} — that is the source's behaviour too; the return
     * value is discarded exactly as in the source (which declares {@code boolean} and never returns).
     */
    public static void setCapacitySharingContract(EnergyModel em, GridConnection receivingGC, GridConnection sendingGC,
                                                  int deliveryOrFeedin,
                                                  double[] weekCapacities, double[] weekendCapacities) {
        double[] sharedWeekDeliveryCapacity_kW = new double[24];
        double[] sharedWeekendDeliveryCapacity_kW = new double[24];
        double[] sharedWeekFeedinCapacity_kW = new double[24];
        double[] sharedWeekendFeedinCapacity_kW = new double[24];

        switch (deliveryOrFeedin) {
            case DELIVERY: // Delivery
                // Set the variables of the GCs
                for (int i = 0; i < 24; i++) {
                    sharedWeekDeliveryCapacity_kW[i] = weekCapacities[i];
                    sharedWeekendDeliveryCapacity_kW[i] = weekendCapacities[i];
                }
                break;

            case FEED_IN: // Feed In
                // Set the variables of the GCs
                for (int i = 0; i < 24; i++) {
                    sharedWeekFeedinCapacity_kW[i] = weekCapacities[i];
                    sharedWeekendFeedinCapacity_kW[i] = weekendCapacities[i];
                }
                break;

            case BOTH: // Both
                // Set the variables of the GCs
                for (int i = 0; i < 24; i++) {
                    sharedWeekDeliveryCapacity_kW[i] = weekCapacities[i];
                    sharedWeekendDeliveryCapacity_kW[i] = weekendCapacities[i];
                    sharedWeekFeedinCapacity_kW[i] = weekCapacities[i];
                    sharedWeekendFeedinCapacity_kW[i] = weekendCapacities[i];
                }
                break;

            default:
                throw new IllegalStateException("Invalid Setting in rb_deliveryOrFeedin");
        }

        new J_CapacitySharingContract(receivingGC, sendingGC, sharedWeekDeliveryCapacity_kW, sharedWeekendDeliveryCapacity_kW,
                sharedWeekFeedinCapacity_kW, sharedWeekendFeedinCapacity_kW, em.p_timeVariables);
        // (stripped: f_setTab(HUB) + f_resetCapacitySharingSettings + f_setScenarioToCustom + f_resetSettings
        //  — UI flow + the per-action recompute; the server batches one f_runRapidSimulation)
    }

    /**
     * button_remove_capacitySharingContracts ActionCode (tabEHub/Levels/Level.level.xml:180-191). Verbatim
     * loop; the {@code setEnabled(false)} flip and the {@code f_setScenarioToCustom}/{@code f_resetSettings}
     * tail are UI and are stripped — the frontend derives the enabled state from
     * {@code hasCapacitySharingContract()} instead.
     */
    public static void removeAllCapacitySharingContracts(EnergyModel em) {
        for (GridConnection GC : em.f_getActiveGridConnections()) {
            GC.v_liveConnectionMetaData.clearSharedCapacityManagers();
        }
    }

    /**
     * Every contract the model carries, first-seen order, each one once: a contract registers itself on BOTH
     * the receiving and the sending connection, so the same object is reached twice while walking them.
     */
    public static List<J_CapacitySharingContract> getAllCapacitySharingContracts(EnergyModel em) {
        List<J_CapacitySharingContract> contracts = new ArrayList<>();
        for (GridConnection GC : em.f_getActiveGridConnections()) {
            for (J_CapacitySharingContract contract : GC.v_liveConnectionMetaData.getCapacitySharingContracts()) {
                if (!containsIdentical(contracts, contract)) {
                    contracts.add(contract);
                }
            }
        }
        return contracts;
    }

    private static boolean containsIdentical(List<J_CapacitySharingContract> contracts, J_CapacitySharingContract contract) {
        for (J_CapacitySharingContract existing : contracts) {
            if (existing == contract) {
                return true;
            }
        }
        return false;
    }

    /** True when any active GC carries a contract — the headless stand-in for the remove button's enabled flip. */
    public static boolean hasAnyCapacitySharingContract(EnergyModel em) {
        for (GridConnection GC : em.f_getActiveGridConnections()) {
            if (GC.v_liveConnectionMetaData.hasCapacitySharingContract()) return true;
        }
        return false;
    }
}
