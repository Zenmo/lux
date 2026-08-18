package energy.lux.LUX_Demo_Model.businesspark;

import energy.lux.uiservices.catalog.CompanyEffects;
import energy.lux.uiservices.catalog.CompanyCatalog;
import energy.lux.loader.Loader;
import energy.lux.loader.User;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.engine.*;
import energy.lux.engine.dataclasses.J_ConnectionMetaData;
import energy.lux.engine.gridconnections.*;
import energy.lux.loader.*;
import energy.lux.LUX_Demo_Model.businesspark.ProjectSettingsBuilder;
import java.util.*;
import org.junit.jupiter.api.*;

/**
 * G4-4 gate test for the per-company screen's control catalogue and its GC-addressed mutations.
 *
 * <p>What it pins, and why each one is worth pinning:
 * <ul>
 *   <li><b>The denominator.</b> {@code UI_company} has 43 controls; the catalogue must EMIT all 43. A screen
 *       that quietly drops the controls it cannot serve is exactly the "coverage looks fine" failure the
 *       marathon plan's scope-honesty rule exists to prevent.</li>
 *   <li><b>The coverage split.</b> 13 live / 30 blocked, asserted as numbers. When a gap closes the number
 *       moves and this test says so, instead of the claim drifting in a note.</li>
 *   <li><b>Blocked means explained.</b> Every {@code served:false} row carries a non-empty reason; every
 *       {@code served:true} row carries none. A disabled control without a reason is a lie by omission.</li>
 *   <li><b>The mutation is real.</b> A company PV change must move that connection's produced MWh — the
 *       endpoint being wired is not evidence that anything happens.</li>
 *   <li><b>The door is narrow.</b> {@code applyValues} must ignore ids it does not serve, so a hand-made
 *       request cannot reach unported physics.</li>
 * </ul>
 *
 * <p>One model load for the whole class (~10 s). The structural assertions do not depend on values, so the
 * mutating test can share it.
 */
public class CompanyCatalogTest {

    /** The 43 = 40 native {@code <Control>} elements + 3 hand-drawn composite controls (REMAKE_SPEC §4.1). */
    private static final int EXPECT_TOTAL = 43;
    /**
     * G5 (B3+B4+B5): was 13. The three "not ported" reasons on the scenario radio, the heating radio and the
     * activate/pause control were measured STALE (the functions they named are ported); the nine vehicle sliders
     * are wired now that their replacement loops are bounded; and the fifteen trip-configurator controls are
     * wired now that f_confirmVehicleTripsConfiguration is ported. What is left blocked is the three
     * AnyLogic-IDE navigation buttons, which have no web equivalent and never will.
     */
    private static final int EXPECT_LIVE = 40;
    private static final int EXPECT_BLOCKED = EXPECT_TOTAL - EXPECT_LIVE;

    private static EnergyModel em;
    private static GridConnection company;

    @BeforeAll
    static void loadBusinesspark() {
        SurveyProvider.assertFixture();
        em = Loader.builder().project(ProjectSettingsBuilder.getProjectSettings()).user(User.builder().build()).db(new DataReaderBusinesspark()).zormCompanyBuilder(new ZormCompanyBuilderBusinesspark()).build().loadAndBuild();
        em.f_runRapidSimulation();
        // A real, active company connection with roof surface — the screen's subject.
        for (GCUtility gc : em.UtilityConnections) {
            if (gc.v_isActive && gc.p_roofSurfaceArea_m2 > 0) {
                company = gc;
                break;
            }
        }
        assertNotNull(company, "businesspark must contain at least one active company connection with a roof");
        System.out.println("[G4-4] subject connection = " + company.p_gridConnectionID
                + "  owner=" + company.p_ownerID + "  roof=" + company.p_roofSurfaceArea_m2 + " m2");
    }

    @Test
    void catalogueEmitsAllFortyThreeControlsOfTheScreen() {
        Map<String, Object> doc = CompanyCatalog.toMap(em, company, CompanyCatalog.snapshot(company));
        List<Map<String, Object>> controls = flatten(doc);
        assertEquals(EXPECT_TOTAL, controls.size(), "every UI_company control must be emitted, live or not");

        @SuppressWarnings("unchecked")
        Map<String, Object> coverage = (Map<String, Object>) doc.get("coverage");
        assertEquals(EXPECT_TOTAL, coverage.get("total"));
        assertEquals(EXPECT_TOTAL, coverage.get("emitted"), "emitted must reconcile with the declared total");
        assertEquals(EXPECT_LIVE, coverage.get("live"));
        assertEquals(EXPECT_BLOCKED, coverage.get("blocked"));

        // No id appears twice — a duplicate would inflate the coverage number without adding a control.
        long distinct = controls.stream().map(c -> (String) c.get("id")).distinct().count();
        assertEquals(EXPECT_TOTAL, distinct, "control ids must be unique");
    }

    @Test
    void everyBlockedControlSaysWhyAndEveryLiveOneDoesNot() {
        Map<String, Object> doc = CompanyCatalog.toMap(em, company, CompanyCatalog.snapshot(company));
        for (Map<String, Object> c : flatten(doc)) {
            String id = (String) c.get("id");
            boolean served = Boolean.TRUE.equals(c.get("served"));
            if (served) {
                assertNull(c.get("reason"), id + " is live, so it must not carry a blocked-reason");
            } else {
                Object reason = c.get("reason");
                assertNotNull(reason, id + " is disabled and must say why on screen");
                assertTrue(((String) reason).length() > 20, id + "'s reason must be an explanation, not a shrug");
            }
            assertNotNull(c.get("source"), id + " must name the source function it stands for");
        }
    }

    @Test
    void theNineVehicleSlidersAreLiveAndCarryRealRangesNotAnInventedOne() {
        // G5-B4. These nine used to ship rendered-but-disabled with a hardcoded 0..500 range - an invented number,
        // on screen, unbadged. They are wired now that the replacement loops are bounded, and every range comes
        // from the source's own f_setCar/Van/TruckSliderPresets formulas over this connection's own fleet.
        Map<String, Object> doc = CompanyCatalog.toMap(em, company, CompanyCatalog.snapshot(company));
        List<Map<String, Object>> vehicles = flatten(doc).stream()
                .filter(c -> {
                    String id = (String) c.get("id");
                    return id.endsWith("CarsCompany") || id.endsWith("VansCompany") || id.endsWith("TrucksCompany");
                })
                .toList();
        assertEquals(9, vehicles.size(), "3 fuels x cars/vans/trucks");
        for (Map<String, Object> c : vehicles) {
            String id = (String) c.get("id");
            assertTrue(Boolean.TRUE.equals(c.get("served")), id + " must be wired");
            assertNotNull(c.get("value"), id + " must report the connection's live count");
            assertNotNull(c.get("boundsSource"), id + " must say where its range comes from");
            double max = ((Number) c.get("max")).doubleValue();
            assertFalse(max == 500.0 && ((Number) c.get("min")).doubleValue() == 0.0,
                    id + " must not ship the old invented 0..500 range");
            assertTrue(max >= ((Number) c.get("value")).doubleValue(),
                    id + " max (" + max + ") must not sit below its own current value");
        }
    }

    @Test
    void aVehicleSliderTargetOutsideItsOwnRangeIsRefusedBeforeAnythingMoves() {
        // G5-B4. The bound is the source's own slider range; a request past it is refused rather than allowed to
        // drive the replacement loops into territory the counters cannot support.
        int before = company.c_vehicleAssets.size();
        assertThrows(IllegalArgumentException.class,
                () -> CompanyCatalog.applyValues(em, company, Map.of("sl_electricCarsCompany", 100000.0)));
        assertEquals(before, company.c_vehicleAssets.size(), "a refused vehicle target must change nothing");
    }

    @Test
    void capacitySetterTouchesOnlyTheSideItNames() {
        double delivery0 = company.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW();
        double feedin0 = company.v_liveConnectionMetaData.getContractedFeedinCapacity_kW();
        double physical0 = company.v_liveConnectionMetaData.getPhysicalCapacity_kW();

        CompanyEffects.setGCCapacity(company, delivery0 - 17, CompanyEffects.DELIVERY);
        assertEquals(delivery0 - 17, company.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW(), 1e-9);
        assertEquals(feedin0, company.v_liveConnectionMetaData.getContractedFeedinCapacity_kW(), 1e-9,
                "FEEDIN must not move when DELIVERY is set");
        assertEquals(physical0, company.v_liveConnectionMetaData.getPhysicalCapacity_kW(), 1e-9,
                "PHYSICAL must not move when DELIVERY is set");

        CompanyEffects.setGCCapacity(company, delivery0, CompanyEffects.DELIVERY); // restore
        assertEquals(delivery0, company.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW(), 1e-9);
    }

    @Test
    void theEngineItselfCapsAContractAtThePhysicalCapacity() {
        // Not our rule — J_ConnectionMetaData.setCapacities_kW throws. This is WHY the two capacity sliders' max
        // is the physical capacity (f_setGCCapacitySliderPresets does the same): a UI that allowed more would
        // hand the user a RuntimeException. Pinned so the range can never silently widen.
        double physical = company.v_liveConnectionMetaData.getPhysicalCapacity_kW();
        double delivery0 = company.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW();

        RuntimeException boom = assertThrows(RuntimeException.class,
                () -> CompanyEffects.setGCCapacity(company, physical + 1, CompanyEffects.DELIVERY));
        assertTrue(boom.getMessage().contains("never be higher than physical"), boom.getMessage());

        // ENGINE WART, pinned rather than fixed: the setter writes its fields BEFORE it validates them, so the
        // rejected value is still sitting on the connection (and the parent-coop propagation was skipped).
        // Verbatim-ported code stays verbatim; the catalogue layer is what makes sure this is never reached.
        assertEquals(physical + 1, company.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW(), 1e-9,
                "documents the write-then-check order of J_ConnectionMetaData.setCapacities_kW");
        CompanyEffects.setGCCapacity(company, delivery0, CompanyEffects.DELIVERY); // restore
        assertEquals(delivery0, company.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW(), 1e-9);

        Map<String, Object> doc = CompanyCatalog.toMap(em, company, CompanyCatalog.snapshot(company));
        for (Map<String, Object> c : flatten(doc)) {
            if ("sl_GCCapacityCompany".equals(c.get("id")) || "sl_GCCapacityCompany_Feedin".equals(c.get("id"))) {
                assertEquals(physical, (Double) c.get("max"), 1e-9, c.get("id") + " max must be the physical capacity");
                assertEquals(0.0, (Double) c.get("min"), 1e-9);
            }
        }
    }

    @Test
    void anImpossibleCapacityIsRefusedBeforeTheModelIsTouchedAtAll() {
        // The whole batch is validated first, so the second (valid) value in this request must NOT be applied
        // either — all-or-nothing, which is what keeps the engine's write-then-check wart unreachable.
        double physical = company.v_liveConnectionMetaData.getPhysicalCapacity_kW();
        double delivery0 = company.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW();
        double pv0 = CompanyEffects.installedPV_kW(company);

        assertThrows(IllegalArgumentException.class, () -> CompanyCatalog.applyValues(em, company, Map.of(
                "sl_GCCapacityCompany", physical + 1,
                "sl_rooftopPVCompany", pv0 + 250)));

        assertEquals(delivery0, company.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW(), 1e-9);
        assertEquals(pv0, CompanyEffects.installedPV_kW(company), 1e-9,
                "the valid half of a refused batch must not slip through");
    }

    @Test
    void aCompanyPVChangeMovesThatConnectionsProduction() {
        double pv0 = CompanyEffects.installedPV_kW(company);
        double produced0 = company.getRapidRunData().getTotalElectricityProduced_MWh();

        List<String> applied = CompanyCatalog.applyValues(em, company, Map.of("sl_rooftopPVCompany", pv0 + 500));
        assertEquals(List.of("sl_rooftopPVCompany"), applied);
        assertEquals(pv0 + 500, CompanyEffects.installedPV_kW(company), 1e-9, "the asset must carry the new kWp");

        em.f_runRapidSimulation();
        double produced1 = company.getRapidRunData().getTotalElectricityProduced_MWh();
        assertTrue(produced1 > produced0 + 1e-6,
                "500 kWp extra rooftop PV must raise this connection's production: " + produced0 + " -> " + produced1);
        System.out.printf("[G4-4] per-GC PV %.1f -> %.1f kWp: produced %.4f -> %.4f MWh%n",
                pv0, pv0 + 500, produced0, produced1);

        // restore, so the shared model is left as found for any later assertion
        CompanyCatalog.applyValues(em, company, Map.of("sl_rooftopPVCompany", pv0));
        em.f_runRapidSimulation();
        assertEquals(pv0, CompanyEffects.installedPV_kW(company), 1e-9);
    }

    @Test
    void unknownAndDisplayOnlyIdsAreIgnoredByApplyValues() {
        // Not "throws" - ignored. A control with no engine door behind it (the three AnyLogic-IDE navigation
        // buttons, the dialog's own checkboxes) and an id that does not exist at all both change nothing.
        List<String> applied = CompanyCatalog.applyValues(em, company, Map.of(
                "button1", 1.0,
                "cb_configureVehicleTripsMonday", 1.0,
                "not_a_control_at_all", 1.0));
        assertEquals(List.of(), applied, "no display-only or unknown id may reach engine physics");
    }

    @Test
    void theOneUndefinedHeatingOptionIsRefusedAndTheFourRealOnesAreOffered() {
        // G5-B3. The heating radio is live for its four buildable types; option 4 ("Custom") has no case in
        // f_setHeatingType, so picking it would strip the heating installation and build nothing back. It is
        // refused at the door, and the row says so on screen.
        Map<String, Object> doc = CompanyCatalog.toMap(em, company, CompanyCatalog.snapshot(company));
        Map<String, Object> radio = flatten(doc).stream()
                .filter(c -> "rb_heatingTypePrivateUI".equals(c.get("id"))).findFirst().orElseThrow();
        assertTrue(Boolean.TRUE.equals(radio.get("served")), "the heating radio is live for its four real types");
        assertEquals(List.of(4), radio.get("disabledOptions"));
        assertNotNull(radio.get("optionReason"), "the refused option must say why on screen");

        double pv0 = CompanyEffects.installedPV_kW(company);
        assertThrows(IllegalArgumentException.class, () -> CompanyCatalog.applyValues(em, company, Map.of(
                "rb_heatingTypePrivateUI", 4.0,
                "sl_rooftopPVCompany", pv0 + 100)));
        assertEquals(pv0, CompanyEffects.installedPV_kW(company), 1e-9,
                "the valid half of a refused batch must not slip through");
    }

    /** Every control row of the document, flattened out of its groups. */
    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> flatten(Map<String, Object> doc) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object g : (List<Object>) doc.get("groups")) {
            out.addAll((List<Map<String, Object>>) (List<?>) ((Map<String, Object>) g).get("controls"));
        }
        return out;
    }
}
