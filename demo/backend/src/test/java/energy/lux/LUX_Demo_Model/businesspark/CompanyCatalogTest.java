package energy.lux.LUX_Demo_Model.businesspark;

import energy.lux.dto.CompanyControl;
import energy.lux.dto.CompanyControlCoverage;
import energy.lux.dto.CompanyControlGroup;
import energy.lux.dto.CompanyResponse;
import energy.lux.mapper.CompanyMapper;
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
 * <p><b>Which path this exercises.</b> The document assertions read {@link CompanyMapper#toResponse} — the
 * typed builder behind the live {@code GET /company} — NOT {@code CompanyCatalog.toMap}, which production
 * stopped calling when the endpoint moved to http4k and which is on its way out. The two were claimed to
 * emit the same document; only a comment said so, and nothing checked it. They are checked here now, so the
 * claim is a test rather than an assertion in prose. The mutation assertions still call
 * {@code CompanyCatalog.applyValues}, which is the live write path.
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
        CompanyResponse doc = document();
        List<CompanyControl> controls = flatten(doc);
        assertEquals(EXPECT_TOTAL, controls.size(), "every UI_company control must be emitted, live or not");

        CompanyControlCoverage coverage = doc.getCoverage();
        assertEquals(EXPECT_TOTAL, coverage.getTotal());
        assertEquals(EXPECT_TOTAL, coverage.getEmitted(), "emitted must reconcile with the declared total");
        assertEquals(EXPECT_LIVE, coverage.getLive());
        assertEquals(EXPECT_BLOCKED, coverage.getBlocked());

        // No id appears twice — a duplicate would inflate the coverage number without adding a control.
        long distinct = controls.stream().map(CompanyControl::getId).distinct().count();
        assertEquals(EXPECT_TOTAL, distinct, "control ids must be unique");
    }

    @Test
    void everyBlockedControlSaysWhyAndEveryLiveOneDoesNot() {
        for (CompanyControl c : flatten(document())) {
            String id = c.getId();
            if (c.getServed()) {
                assertNull(c.getReason(), id + " is live, so it must not carry a blocked-reason");
            } else {
                String reason = c.getReason();
                assertNotNull(reason, id + " is disabled and must say why on screen");
                assertTrue(reason.length() > 20, id + "'s reason must be an explanation, not a shrug");
            }
            // `source` is non-nullable on the DTO, so the old assertNotNull would pass vacuously; the check the
            // Java document actually made — that the row NAMES something — is that the string is not empty.
            assertFalse(c.getSource().isEmpty(), id + " must name the source function it stands for");
        }
    }

    @Test
    void theNineVehicleSlidersAreLiveAndCarryRealRangesNotAnInventedOne() {
        // G5-B4. These nine used to ship rendered-but-disabled with a hardcoded 0..500 range - an invented number,
        // on screen, unbadged. They are wired now that the replacement loops are bounded, and every range comes
        // from the source's own f_setCar/Van/TruckSliderPresets formulas over this connection's own fleet.
        List<CompanyControl> vehicles = flatten(document()).stream()
                .filter(c -> {
                    String id = c.getId();
                    return id.endsWith("CarsCompany") || id.endsWith("VansCompany") || id.endsWith("TrucksCompany");
                })
                .toList();
        assertEquals(9, vehicles.size(), "3 fuels x cars/vans/trucks");
        for (CompanyControl c : vehicles) {
            String id = c.getId();
            assertTrue(c.getServed(), id + " must be wired");
            assertNotNull(c.getValue(), id + " must report the connection's live count");
            assertNotNull(c.getBoundsSource(), id + " must say where its range comes from");
            assertNotNull(c.getMax(), id + " must carry an upper bound");
            assertNotNull(c.getMin(), id + " must carry a lower bound");
            double max = c.getMax();
            assertFalse(max == 500.0 && c.getMin() == 0.0,
                    id + " must not ship the old invented 0..500 range");
            assertTrue(max >= c.getValue(),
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

        for (CompanyControl c : flatten(document())) {
            if ("sl_GCCapacityCompany".equals(c.getId()) || "sl_GCCapacityCompany_Feedin".equals(c.getId())) {
                assertEquals(physical, c.getMax(), 1e-9, c.getId() + " max must be the physical capacity");
                assertEquals(0.0, c.getMin(), 1e-9);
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
        CompanyControl radio = flatten(document()).stream()
                .filter(c -> "rb_heatingTypePrivateUI".equals(c.getId())).findFirst().orElseThrow();
        assertTrue(radio.getServed(), "the heating radio is live for its four real types");
        assertEquals(List.of(4), radio.getDisabledOptions());
        assertNotNull(radio.getOptionReason(), "the refused option must say why on screen");

        double pv0 = CompanyEffects.installedPV_kW(company);
        assertThrows(IllegalArgumentException.class, () -> CompanyCatalog.applyValues(em, company, Map.of(
                "rb_heatingTypePrivateUI", 4.0,
                "sl_rooftopPVCompany", pv0 + 100)));
        assertEquals(pv0, CompanyEffects.installedPV_kW(company), 1e-9,
                "the valid half of a refused batch must not slip through");
    }

    /**
     * The live {@code GET /company} document for the subject connection.
     *
     * <p>{@code CompanyMapper} is a Kotlin {@code object}, so Java reaches it through {@code INSTANCE}; the
     * {@code areaScenario} argument has a Kotlin default but no {@code @JvmOverloads}, so it is passed
     * explicitly. {@code null} is what {@code SimulationSession} passes for a session that has not named a
     * scenario, which is the state this fixture loads in.
     */
    private static CompanyResponse document() {
        return CompanyMapper.INSTANCE.toResponse(em, company, CompanyCatalog.snapshot(company), null);
    }

    /** Every control row of the document, flattened out of its groups. */
    private static List<CompanyControl> flatten(CompanyResponse doc) {
        List<CompanyControl> out = new ArrayList<>();
        for (CompanyControlGroup g : doc.getGroups()) {
            out.addAll(g.getControls());
        }
        return out;
    }
}
