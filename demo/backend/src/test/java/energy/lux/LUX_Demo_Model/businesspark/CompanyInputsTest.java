package energy.lux.LUX_Demo_Model.businesspark;

import energy.lux.dto.CompanyControl;
import energy.lux.dto.CompanyControlCoverage;
import energy.lux.dto.CompanyControlGroup;
import energy.lux.dto.CompanyResponse;
import energy.lux.mapper.CompanyMapper;
import energy.lux.uiservices.engineinterfaces.electricity.CompanyPVUtil;
import energy.lux.uiservices.engineinterfaces.grid.CapacityUtil;
import energy.lux.uiservices.engineinterfaces.heat.HeatReductionIncreaseUtil;
import energy.lux.uiservices.engineinterfaces.heat.companyDashboard.CompanyHeatingSystemsRadioButton;
import energy.lux.uiservices.inputs.CompanyInputs;
import energy.lux.uiservices.inputs.CompanyInputsFactory;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.loader.Loader;
import energy.lux.loader.User;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.engine.*;
import energy.lux.engine.gridconnections.*;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;

import java.util.*;
import org.junit.jupiter.api.*;

/**
 * G4-4 gate test for the per-company screen's control catalogue and its GC-addressed mutations.
 *
 * <p>What it pins, and why each one is worth pinning:
 * <ul>
 *   <li><b>The denominator.</b> {@code UI_company}'s controls must ALL be emitted, live or not. A screen
 *       that quietly drops the ones it cannot serve is exactly the "coverage looks fine" failure the
 *       marathon plan's scope-honesty rule exists to prevent. A control with nothing to act on for the
 *       connection is left out on purpose: a company without heating gets no heat controls.</li>
 *   <li><b>The coverage split.</b> Asserted as numbers, so when a gap closes or a row turns out not to be
 *       a control at all, this test says so instead of the claim drifting in a note.</li>
 *   <li><b>Blocked means explained.</b> Every {@code served:false} row carries a non-empty reason; every
 *       {@code served:true} row carries none. A disabled control without a reason is a lie by omission.</li>
 *   <li><b>The mutation is real.</b> A company PV change must move that connection's produced MWh — the
 *       endpoint being wired is not evidence that anything happens.</li>
 *   <li><b>The door is narrow.</b> {@code applyValue} must ignore ids it does not serve, so a hand-made
 *       request cannot reach unported physics.</li>
 * </ul>
 *
 * <p><b>Which path this exercises.</b> Both halves of the live {@code /company} endpoint: the document
 * assertions read {@link CompanyMapper#toResponse} and the mutation assertions drive
 * {@link CompanyInputs#applyValue}.
 *
 * <p>One {@link CompanyInputs} for the whole class, as the server keeps one in its catalogue: the definitions
 * hold no connection, every call passes the subject connection in.
 *
 * <p>One model load for the whole class (~10 s). The structural assertions do not depend on values, so the
 * mutating test can share it.
 */
public class CompanyInputsTest {

    /**
     * 43 = the 40 native {@code <Control>} elements of {@code UI_company}, the two drawn shapes that have a real
     * click handler, and the physical capacity slider, which {@code UI_company} did not have.
     * {@code gr_GCisPausedScreenText} is not counted: it is the text of the "this connection is paused" popup,
     * whose OK button is {@code button_errorOK}.
     */
    private static final int EXPECT_TOTAL = 43;
    /** Blocked: only the three AnyLogic-IDE navigation buttons, which have no web equivalent. */
    private static final int EXPECT_LIVE = 40;
    private static final int EXPECT_BLOCKED = EXPECT_TOTAL - EXPECT_LIVE;

    private static final CompanyInputs INPUTS = new CompanyInputsFactory().create();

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
    void catalogueEmitsEveryControlOfTheScreen() {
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
                () -> INPUTS.applyValue(em, "sl_electricCarsCompany", 100000.0, company));
        assertEquals(before, company.c_vehicleAssets.size(), "a refused vehicle target must change nothing");
    }

    @Test
    void capacitySetterTouchesOnlyTheSideItNames() {
        double delivery0 = company.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW();
        double feedin0 = company.v_liveConnectionMetaData.getContractedFeedinCapacity_kW();
        double physical0 = company.v_liveConnectionMetaData.getPhysicalCapacity_kW();

        CapacityUtil.setGCCapacity_kW(company, delivery0 - 17, CapacityUtil.DELIVERY);
        assertEquals(delivery0 - 17, company.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW(), 1e-9);
        assertEquals(feedin0, company.v_liveConnectionMetaData.getContractedFeedinCapacity_kW(), 1e-9,
                "FEEDIN must not move when DELIVERY is set");
        assertEquals(physical0, company.v_liveConnectionMetaData.getPhysicalCapacity_kW(), 1e-9,
                "PHYSICAL must not move when DELIVERY is set");

        CapacityUtil.setGCCapacity_kW(company, delivery0, CapacityUtil.DELIVERY); // restore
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
                () -> CapacityUtil.setGCCapacity_kW(company, physical + 1, CapacityUtil.DELIVERY));
        assertTrue(boom.getMessage().contains("never be higher than physical"), boom.getMessage());

        // ENGINE WART, pinned rather than fixed: the setter writes its fields BEFORE it validates them, so the
        // rejected value is still sitting on the connection (and the parent-coop propagation was skipped).
        // Verbatim-ported code stays verbatim; the catalogue layer is what makes sure this is never reached.
        assertEquals(physical + 1, company.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW(), 1e-9,
                "documents the write-then-check order of J_ConnectionMetaData.setCapacities_kW");
        CapacityUtil.setGCCapacity_kW(company, delivery0, CapacityUtil.DELIVERY); // restore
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
        // Refused before the engine setter runs, because that setter writes the value before it checks it.
        double physical_kW = company.v_liveConnectionMetaData.getPhysicalCapacity_kW();
        double deliveryBefore_kW = company.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW();

        assertThrows(IllegalArgumentException.class,
                () -> INPUTS.applyValue(em, "sl_GCCapacityCompany", physical_kW + 1, company));

        assertEquals(deliveryBefore_kW, company.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW(), 1e-9);
    }

    @Test
    void aCompanyPVChangeMovesThatConnectionsProduction() {
        double pv0 = CompanyPVUtil.companyPV_kWp(company);
        double produced0 = company.getRapidRunData().getTotalElectricityProduced_MWh();

        assertTrue(INPUTS.applyValue(em, "sl_rooftopPVCompany", pv0 + 500, company));
        assertEquals(pv0 + 500, CompanyPVUtil.companyPV_kWp(company), 1e-9, "the asset must carry the new kWp");

        em.f_runRapidSimulation();
        double produced1 = company.getRapidRunData().getTotalElectricityProduced_MWh();
        assertTrue(produced1 > produced0 + 1e-6,
                "500 kWp extra rooftop PV must raise this connection's production: " + produced0 + " -> " + produced1);
        System.out.printf("[G4-4] per-GC PV %.1f -> %.1f kWp: produced %.4f -> %.4f MWh%n",
                pv0, pv0 + 500, produced0, produced1);

        // restore, so the shared model is left as found for any later assertion
        INPUTS.applyValue(em, "sl_rooftopPVCompany", pv0, company);
        em.f_runRapidSimulation();
        assertEquals(pv0, CompanyPVUtil.companyPV_kWp(company), 1e-9);
    }

    @Test
    void unknownAndDisplayOnlyIdsAreIgnoredByApplyValue() {
        // Not "throws" - ignored. A control with no engine door behind it (the three AnyLogic-IDE navigation
        // buttons, the dialog's own checkboxes) and an id that does not exist at all both change nothing.
        for (String id : List.of("button1", "cb_configureVehicleTripsMonday", "not_a_control_at_all")) {
            assertFalse(INPUTS.applyValue(em, id, 1.0, company), id + " must not reach engine physics");
        }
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

        var heatingBefore = company.f_getCurrentHeatingType();
        assertThrows(IllegalArgumentException.class,
                () -> INPUTS.applyValue(em, "rb_heatingTypePrivateUI", 4.0, company));
        assertThrows(IllegalArgumentException.class,
                () -> INPUTS.applyValue(em, "rb_heatingTypePrivateUI", 5.0, company), "past the last option");
        assertEquals(heatingBefore, company.f_getCurrentHeatingType(), "a refused option must change nothing");
    }

    @Test
    void aCompanyWithoutHeatingOpensWithoutHeatControls() {
        // Two survey companies of the business park have no heating and no gas. Their screen opens without the
        // heating choice and the heat saving slider, and a heating type sent anyway is refused.
        GridConnection unheated = null;
        for (GCUtility gc : em.UtilityConnections) {
            if (gc.f_getCurrentHeatingType() == OL_GridConnectionHeatingType.NONE) {
                unheated = gc;
                break;
            }
        }
        assertNotNull(unheated, "businesspark must hold a company without heating");
        GridConnection subject = unheated;
        System.out.println("[G4-4] company without heating = " + subject.p_gridConnectionID
                + "  owner=" + subject.p_ownerID);

        CompanyResponse doc = CompanyMapper.INSTANCE.toResponse(INPUTS, em, subject);
        CompanyControlGroup heat = doc.getGroups().stream()
                .filter(g -> "heat".equals(g.getId())).findFirst().orElseThrow();
        assertTrue(heat.getControls().isEmpty(), "a company without heating has no heat controls on its screen");
        assertEquals(EXPECT_TOTAL - 2, flatten(doc).size(), "every other control is still on the screen");

        // Each of the four heating types the choice can build.
        for (int option = 0; option < 4; option++) {
            double value = option;
            IllegalArgumentException refused = assertThrows(IllegalArgumentException.class,
                    () -> INPUTS.applyValue(em, "rb_heatingTypePrivateUI", value, subject));
            assertTrue(refused.getMessage().contains("geen verwarming"), refused.getMessage());
        }
        assertEquals(OL_GridConnectionHeatingType.NONE, subject.f_getCurrentHeatingType(),
                "a refused choice must change nothing");
        assertTrue(subject.c_heatingAssets.isEmpty(), "a refused choice must not build a heating installation");
    }

    @Test
    void aCompanyWithoutHeatDemandShowsItsHeatingButCannotChangeIt() {
        // Two survey companies have a hybrid heat pump whose heat use is read from their gas data, so they have no
        // heat demand of their own. Their screen still shows the heating choice, but another heating type is
        // refused: a new heating system would be sized on a heat demand they do not have.
        GridConnection noDemand = null;
        for (GCUtility gc : em.UtilityConnections) {
            if (gc.f_getCurrentHeatingType() != OL_GridConnectionHeatingType.NONE
                    && !HeatReductionIncreaseUtil.hasHeatDemand(gc)) {
                noDemand = gc;
                break;
            }
        }
        assertNotNull(noDemand, "businesspark must hold a company with heating but no heat demand");
        GridConnection subject = noDemand;
        System.out.println("[G4-4] company without heat demand = " + subject.p_gridConnectionID
                + "  owner=" + subject.p_ownerID + "  heating=" + subject.f_getCurrentHeatingType());

        List<CompanyControl> controls = flatten(CompanyMapper.INSTANCE.toResponse(INPUTS, em, subject));
        CompanyControl radio = controls.stream()
                .filter(c -> "rb_heatingTypePrivateUI".equals(c.getId())).findFirst().orElseThrow();
        assertTrue(controls.stream().noneMatch(c -> "sl_heatDemandCompanyReduction".equals(c.getId())),
                "without heat demand there is nothing for the heat saving slider to change");

        var heatingBefore = subject.f_getCurrentHeatingType();
        int heatingAssetsBefore = subject.c_heatingAssets.size();
        int current = (int) Math.round(radio.getValue());
        for (int option = 0; option < 4; option++) {
            if (option == current) {
                continue;
            }
            double value = option;
            IllegalArgumentException refused = assertThrows(IllegalArgumentException.class,
                    () -> INPUTS.applyValue(em, "rb_heatingTypePrivateUI", value, subject));
            assertTrue(refused.getMessage().contains("warmtevraag"), refused.getMessage());
        }
        assertEquals(heatingBefore, subject.f_getCurrentHeatingType(), "a refused choice must change nothing");
        assertEquals(heatingAssetsBefore, subject.c_heatingAssets.size(),
                "a refused choice must not build a heating installation");
    }

    @Test
    void aCompanyOnCustomHeatingShowsItsHeatingButCannotLeaveIt() {
        // "Custom" is refused as a choice because the engine can not build it. A company that is on "Custom" can
        // not leave it either, because it could never come back: the radio is shown, but disabled with the
        // reason, and every other option is refused. A hydrogen burner is shown as "Custom", and unlike a
        // loaded custom system it can be built here, so it stands in for one.
        GridConnection gasHeated = null;
        for (GCUtility gc : em.UtilityConnections) {
            if (gc != company && gc.f_getCurrentHeatingType() == OL_GridConnectionHeatingType.GAS_BURNER
                    && HeatReductionIncreaseUtil.hasHeatDemand(gc)) {
                gasHeated = gc;
                break;
            }
        }
        assertNotNull(gasHeated, "businesspark must hold a gas-heated company with heat demand");
        GridConnection subject = gasHeated;
        assertFalse(heatingRadio(subject).getDisabled(), "a company on a buildable option can change it");

        CompanyHeatingSystemsRadioButton.setCompanyHeatingType(em, subject, OL_GridConnectionHeatingType.HYDROGENBURNER);
        try {
            CompanyControl radio = heatingRadio(subject);
            assertEquals(4.0, radio.getValue(), "a hydrogen burner is shown as Custom");
            assertTrue(radio.getServed(), "the radio is still shown");
            assertTrue(radio.getDisabled(), "a company on Custom can not change its heating");
            assertNotNull(radio.getDisabledReason(), "the disabled radio must say why on screen");

            for (int option = 0; option < 4; option++) {
                double value = option;
                IllegalArgumentException refused = assertThrows(IllegalArgumentException.class,
                        () -> INPUTS.applyValue(em, "rb_heatingTypePrivateUI", value, subject));
                assertTrue(refused.getMessage().contains("can not be changed"), refused.getMessage());
            }
            assertEquals(OL_GridConnectionHeatingType.HYDROGENBURNER, subject.f_getCurrentHeatingType(),
                    "a refused choice must change nothing");
        } finally {
            CompanyHeatingSystemsRadioButton.setCompanyHeatingType(em, subject, OL_GridConnectionHeatingType.GAS_BURNER);
        }
    }

    @Test
    void aCompanyControlActsOnExactlyOneConnection() {
        InputDefDefault pv = INPUTS.getInputObjects().stream()
                .filter(d -> "sl_rooftopPVCompany".equals(d.id())).findFirst().orElseThrow();
        assertThrows(IllegalArgumentException.class, () -> pv.reader().read(em, List.of()));
        assertThrows(IllegalArgumentException.class, () -> pv.reader().read(em, List.of(company, company)));
    }

    @Test
    void theScenarioRadioOnlyAcceptsItsTwoPresets() {
        assertThrows(IllegalArgumentException.class,
                () -> INPUTS.applyValue(em, CompanyInputs.SCENARIO_RADIO_ID, 2.0, company));
    }

    @Test
    void everyScenarioOptionHasItsOwnInfoText() {
        CompanyControl radio = flatten(document()).stream()
                .filter(c -> CompanyInputs.SCENARIO_RADIO_ID.equals(c.getId())).findFirst().orElseThrow();
        for (List<String> texts : List.of(radio.getOptionInfoDutch(), radio.getOptionInfoEnglish())) {
            assertEquals(radio.getOptions().size(), texts.size());
            assertTrue(texts.stream().noneMatch(String::isBlank));
        }
    }

    @Test
    void eachChangeLandsOnTopOfTheOneBeforeIt() {
        // What replaced the fixed apply order: changes land in the order they are made. The future plan
        // overwrites a PV change made before it, and a PV change made after it stands.
        GridConnection tracked = null;
        for (GCUtility gc : em.UtilityConnections) {
            var future = em.c_scenarioMap_Future.get(gc.p_uid);
            if (gc != company && gc.v_isActive && future != null && future.getIsActiveInFuture()
                    && future.getPlannedPV_kW() != null) {
                tracked = gc;
                break;
            }
        }
        assertNotNull(tracked, "businesspark must hold an active company with a future plan");
        double planned_kWp = em.c_scenarioMap_Future.get(tracked.p_uid).getPlannedPV_kW();

        INPUTS.applyValue(em, "sl_rooftopPVCompany", planned_kWp + 50, tracked);
        INPUTS.applyValue(em, CompanyInputs.SCENARIO_RADIO_ID, 1.0, tracked);
        assertEquals(planned_kWp, CompanyPVUtil.companyPV_kWp(tracked), 1e-9);

        INPUTS.applyValue(em, "sl_rooftopPVCompany", planned_kWp + 50, tracked);
        assertEquals(planned_kWp + 50, CompanyPVUtil.companyPV_kWp(tracked), 1e-9);
    }

    /**
     * The live {@code GET /company} document for the subject connection. {@code CompanyMapper} is a Kotlin
     * {@code object}, so Java reaches it through {@code INSTANCE}.
     */
    private static CompanyResponse document() {
        return CompanyMapper.INSTANCE.toResponse(INPUTS, em, company);
    }

    /** The heating radio on the screen of one connection. */
    private static CompanyControl heatingRadio(GridConnection gc) {
        return flatten(CompanyMapper.INSTANCE.toResponse(INPUTS, em, gc)).stream()
                .filter(c -> "rb_heatingTypePrivateUI".equals(c.getId())).findFirst().orElseThrow();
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
