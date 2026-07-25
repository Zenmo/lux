package energy.lux.catalog;

import energy.lux.loader.HeadlessLoader;
import energy.lux.loader.ProjectConfig;
import energy.lux.model.EnergyModel;
import energy.lux.model.GCUtility;
import energy.lux.model.GridConnection;
import energy.lux.testsupport.DemoData;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
    private static final int EXPECT_LIVE = 13;
    private static final int EXPECT_BLOCKED = EXPECT_TOTAL - EXPECT_LIVE;

    private static EnergyModel em;
    private static GridConnection company;

    @BeforeAll
    static void loadBusinesspark() {
        DemoData.assertFixture();
        em = new HeadlessLoader(DemoData.businessparkDb(), ProjectConfig.businesspark()).loadAndBuild();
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
    void theNineVehicleSlidersAreRenderedButDeliberatelyNotWired() {
        // The standing do-not-expose decision (infinite loop in f_set*VehicleSliders' replacement while-loops),
        // unchanged by the remake — REMAKE_SPEC - tabMobility. They must be VISIBLE and DISABLED, not absent.
        Map<String, Object> doc = CompanyCatalog.toMap(em, company, CompanyCatalog.snapshot(company));
        List<String> vehicleIds = flatten(doc).stream()
                .map(c -> (String) c.get("id"))
                .filter(id -> id.endsWith("CarsCompany") || id.endsWith("VansCompany") || id.endsWith("TrucksCompany"))
                .toList();
        assertEquals(9, vehicleIds.size(), "3 fuels x cars/vans/trucks");
        for (Map<String, Object> c : flatten(doc)) {
            if (vehicleIds.contains((String) c.get("id"))) {
                assertFalse(Boolean.TRUE.equals(c.get("served")), c.get("id") + " must stay unwired");
            }
        }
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
    void blockedIdsAreIgnoredByApplyValues() {
        // Not "throws" — ignored. A blocked control simply has no door, so a request naming it changes nothing.
        List<String> applied = CompanyCatalog.applyValues(em, company, Map.of(
                "sl_electricCarsCompany", 42.0,
                "rb_heatingTypePrivateUI", 2.0,
                "cb_configureVehicleTripsMonday", 1.0,
                "not_a_control_at_all", 1.0));
        assertEquals(List.of(), applied, "no blocked or unknown id may reach engine physics");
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
