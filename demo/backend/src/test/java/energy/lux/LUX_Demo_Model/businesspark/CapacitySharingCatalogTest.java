package energy.lux.LUX_Demo_Model.businesspark;

import energy.lux.dto.CapacityPicture;
import energy.lux.dto.CapacitySharingControl;
import energy.lux.dto.CapacitySharingRefusalReason;
import energy.lux.loader.Loader;
import energy.lux.loader.User;
import energy.lux.mapper.CapacitySharingMapper;
import energy.lux.uiservices.capacitysharing.CapacitySharingEffects;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.engine.*;
import energy.lux.engine.gridconnections.*;

import java.util.*;
import org.junit.jupiter.api.*;

/**
 * G4-5 gate test for the hub configurator's control catalogue and for what a capacity-sharing contract
 * actually moves. Same pinning discipline as {@link CompanyInputsTest}.
 *
 * <p>What it pins, and why each one is worth pinning:
 * <ul>
 *   <li><b>The ranges are the source's.</b> All 8 live {@code gr_nfatoSettings} controls are emitted with the
 *       min/max/step/default the G2 spec re-derived from {@code Level.level.xml}. A drifted default here would
 *       silently change what every user submits, and no anchor would notice.</li>
 *   <li><b>The capacity really moves.</b> After a contract the receiving connection's contracted delivery
 *       capacity goes UP by the shared amount and the sending one's goes DOWN by the same amount — read back
 *       from the engine's own getters, not echoed from the request. An endpoint being wired is not evidence
 *       that anything happened.</li>
 *   <li><b>The guard is the source's.</b> Null or identical connections throw {@code IllegalStateException}
 *       with the source's verbatim sentence, so the server can turn it into a friendly 400 without inventing
 *       wording.</li>
 *   <li><b>Clearing really clears.</b> After {@code removeAllCapacitySharingContracts} the capacity picture is
 *       back to the connections' own values — the "Verwijder alles" chip is derived from this, so if the flag
 *       and the capacity ever disagreed the UI would lie.</li>
 * </ul>
 *
 * <p>One model load for the whole class (~10 s), shared: the mutating tests clean up after themselves.
 */
public class CapacitySharingCatalogTest {

    /** 8 live controls = 6 Slider + 1 CheckBox + 1 RadioButtons (REMAKE_SPEC §gr_nfatoSettings, count reconciled). */
    private static final int EXPECT_CONTROLS = 8;

    private static EnergyModel em;
    private static GridConnection receiving;
    private static GridConnection sending;

    @BeforeAll
    static void loadBusinesspark() {
        SurveyProvider.assertFixture();
        em = Loader.builder().project(ProjectSettingsBuilder.getProjectSettings()).user(User.builder().build()).db(new DataReaderBusinesspark()).zormCompanyBuilder(new ZormCompanyBuilderBusinesspark()).build().loadAndBuild();
        em.f_runRapidSimulation();
        // Two distinct active company connections with room to move capacity around.
        List<GridConnection> candidates = new ArrayList<>();
        for (GCUtility gc : em.UtilityConnections) {
            if (gc.v_isActive && gc.v_liveConnectionMetaData.getDefaultContractedDeliveryCapacity_kW() > 200) {
                candidates.add(gc);
            }
            if (candidates.size() == 2) break;
        }
        assertEquals(2, candidates.size(), "the demo needs two company connections above 200 kW");
        receiving = candidates.get(0);
        sending = candidates.get(1);
    }

    @Test
    void catalogueEmitsTheEightControlsWithTheSourcesRanges() {
        List<CapacitySharingControl> controls = CapacitySharingMapper.INSTANCE.controls();
        assertEquals(EXPECT_CONTROLS, controls.size());

        Map<String, CapacitySharingControl> byId = new java.util.LinkedHashMap<>();
        for (CapacitySharingControl c : controls) {
            byId.put(c.getId(), c);
        }

        // The three slider triples, verbatim from the spec table.
        assertSlider(byId, "sl_capacitySharingWeekStartTime", "week", 0, 24, 1, 8, "uur");
        assertSlider(byId, "sl_capacitySharingWeekEndTime", "week", 0, 24, 1, 20, "uur");
        assertSlider(byId, "sl_capacitySharingWeekCapacity", "week", 0, 2000, 10, 100, "kW");
        assertSlider(byId, "sl_capacitySharingWeekendStartTime", "weekend", 0, 24, 1, 8, "uur");
        assertSlider(byId, "sl_capacitySharingWeekendEndTime", "weekend", 0, 24, 1, 20, "uur");
        assertSlider(byId, "sl_capacitySharingWeekendCapacity", "weekend", 0, 2000, 10, 100, "kW");

        CapacitySharingControl radio = byId.get("rb_capacitySharingDeliveryOrFeedin");
        assertNotNull(radio);
        assertEquals(CapacitySharingEffects.BOTH, radio.getDefaultNumeric().intValue(), "DefaultValueCode 2 = Beide");
        assertEquals(List.of("Afname", "Teruglevering", "Beide"), radio.getOptions(),
                "the remake translated the three option texts; the INDICES did not move");

        CapacitySharingControl checkbox = byId.get("cb_capacitySharingWeekendDistinction");
        assertNotNull(checkbox);
        assertEquals(Boolean.FALSE, checkbox.getDefaultBoolean());
        assertEquals(CapacitySharingEffects.WEEKEND_DISTINCTION_LABEL, checkbox.getSourceLabel());
    }

    @Test
    void aContractMovesCapacityFromTheSenderToTheReceiver() {
        try {
            double receiverOwn = receiving.v_liveConnectionMetaData.getDefaultContractedDeliveryCapacity_kW();
            double senderOwn = sending.v_liveConnectionMetaData.getDefaultContractedDeliveryCapacity_kW();
            double shared = 150;

            // A 24-hour window, so the "current hour" of the model is always inside it and the signed
            // getter has a value to report whatever time the last rapid run ended on.
            double[][] arrays = CapacitySharingEffects.constructCapacitySharingArrays(
                    0, 24, (int) shared, false, 0, 24, (int) shared);
            assertEquals(24, arrays[0].length);
            for (double v : arrays[0]) assertEquals(shared, v, 0.0, "a 0-24 window shares in every hour");

            CapacitySharingEffects.CheckResult check = CapacitySharingEffects.checkCapacitySharingContract(
                    receiving, sending, CapacitySharingEffects.DELIVERY, arrays[0], arrays[1]);
            assertTrue(check.ok(), () -> "the check refused a contract the demo should allow: " + check.message());

            CapacitySharingEffects.setCapacitySharingContract(
                    em, receiving, sending, CapacitySharingEffects.DELIVERY, arrays[0], arrays[1]);

            assertTrue(CapacitySharingEffects.hasAnyCapacitySharingContract(em));
            assertTrue(receiving.v_liveConnectionMetaData.hasCapacitySharingContract());
            assertTrue(sending.v_liveConnectionMetaData.hasCapacitySharingContract());

            // The measured claim the screen makes: +shared on the receiver, -shared on the sender.
            assertEquals(receiverOwn + shared, receiving.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW(), 1e-9);
            assertEquals(senderOwn - shared, sending.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW(), 1e-9);
            assertEquals(shared, receiving.v_liveConnectionMetaData.getCurrentSharedDeliveryCapacity_kW(), 1e-9);
            assertEquals(-shared, sending.v_liveConnectionMetaData.getCurrentSharedDeliveryCapacity_kW(), 1e-9);

            // The capacity picture the endpoint serves says the same thing.
            CapacityPicture picture = CapacitySharingMapper.INSTANCE.capacityPicture(receiving);
            assertEquals(receiverOwn, picture.getDefaultContractedDelivery_kW(), 1e-9);
            assertEquals(receiverOwn + shared, picture.getContractedDelivery_kW(), 1e-9);
            assertTrue(picture.getHasContract());

            // …and clearing puts both connections back on their own capacity.
            CapacitySharingEffects.removeAllCapacitySharingContracts(em);
            assertFalse(CapacitySharingEffects.hasAnyCapacitySharingContract(em));
            assertEquals(receiverOwn, receiving.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW(), 1e-9);
            assertEquals(senderOwn, sending.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW(), 1e-9);
        } finally {
            CapacitySharingEffects.removeAllCapacitySharingContracts(em);
        }
    }

    @Test
    void identicalOrNullConnectionsThrowTheSourcesSentence() {
        double[] hours = new double[24];
        String expected = "Invalid Capacity sharing contract settings, Please select two (different) gridconnections.";

        assertEquals(expected, assertThrows(IllegalStateException.class, () ->
                CapacitySharingEffects.checkCapacitySharingContract(
                        receiving, receiving, CapacitySharingEffects.BOTH, hours, hours)).getMessage());
        assertEquals(expected, assertThrows(IllegalStateException.class, () ->
                CapacitySharingEffects.checkCapacitySharingContract(
                        null, sending, CapacitySharingEffects.BOTH, hours, hours)).getMessage());
        assertEquals(expected, assertThrows(IllegalStateException.class, () ->
                CapacitySharingEffects.checkCapacitySharingContract(
                        receiving, null, CapacitySharingEffects.BOTH, hours, hours)).getMessage());
    }

    @Test
    void anOversizedContractIsRefusedWithTheSourcesMessage() {
        double senderOwn = sending.v_liveConnectionMetaData.getDefaultContractedDeliveryCapacity_kW();
        int tooMuch = (int) (senderOwn + 1000);
        double[][] arrays = CapacitySharingEffects.constructCapacitySharingArrays(
                8, 20, tooMuch, false, 8, 20, tooMuch);

        CapacitySharingEffects.CheckResult check = CapacitySharingEffects.checkCapacitySharingContract(
                receiving, sending, CapacitySharingEffects.DELIVERY, arrays[0], arrays[1]);
        assertFalse(check.ok());
        assertNotNull(check.message());
        // The source's own wording, including the owner id it names and its "Capacity Sharing" spelling in the
        // DELIVERY branch (the other two branches say "Non-Firm ATO" — that inconsistency is preserved).
        assertTrue(check.message().startsWith("Invalid Capacity Sharing settings, "), check.message());
        assertTrue(check.message().contains("does not have a delivery capacity of"), check.message());
        // Which refusal it is and the values its sentence names, so the screen can write it in either language.
        assertEquals(CapacitySharingRefusalReason.CAPACITY_SHARING_DELIVERY, check.reason());
        assertEquals(sending.p_ownerID, check.sender());
        assertEquals(tooMuch, check.requested_kW(), 1e-9);
        assertTrue(check.message().contains(check.sender() + " does not have"), check.message());
        assertFalse(CapacitySharingEffects.hasAnyCapacitySharingContract(em), "a refused check must not create anything");
    }

    /** One slider row, checked against the spec table field by field. */
    private static void assertSlider(Map<String, CapacitySharingControl> byId, String id, String column,
                                     double min, double max, double step, double def, String unit) {
        CapacitySharingControl c = byId.get(id);
        assertNotNull(c, id + " is missing from the catalogue");
        assertEquals("slider", c.getKind(), id);
        assertEquals(column, c.getColumn(), id);
        assertEquals(min, c.getMin(), 0.0, id + " min");
        assertEquals(max, c.getMax(), 0.0, id + " max");
        assertEquals(step, c.getStep(), 0.0, id + " step");
        assertEquals(def, c.getDefaultNumeric(), 0.0, id + " default");
        assertEquals(unit, c.getUnit(), id + " unit");
    }
}
