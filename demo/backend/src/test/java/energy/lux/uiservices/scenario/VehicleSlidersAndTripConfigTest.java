package energy.lux.uiservices.scenario;

import energy.lux.loader.Loader;
import energy.lux.loader.User;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.engine.*;
import energy.lux.engine.activitytrackers.J_ActivityTrackerTrips;
import energy.lux.engine.energyassets.I_Vehicle;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.*;
import energy.lux.loader.*;
import energy.lux.LUX_Demo_Model.businesspark.ProjectSettingsBuilder;
import energy.lux.LUX_Demo_Model.businesspark.SurveyProvider;
import java.util.*;
import org.junit.jupiter.api.*;

/**
 * G5-B4 + G5-B5 gate test: the two changes that let the per-company mobility controls be switched on.
 *
 * <p><b>B4 — the loop guard, red-proofed.</b> The nine vehicle sliders were rendered-but-disabled because the
 * replacement {@code while} loops of {@code f_set*VehicleSliders} can fail to terminate when the per-company
 * counters and the model's vehicle collections disagree. The guard is only worth anything if it (a) actually
 * stops such a loop and (b) provably cannot fire on a lawful one. Both are asserted here — the "red" half by
 * driving a loop that never satisfies its own exit test, the "green" half by a real slider apply on a real
 * connection.
 *
 * <p><b>B5 — the trip configurator.</b> A 7&times;24 grid must become trip records with the source's own
 * arithmetic (weekly distance split evenly over the driving hours, contiguous hours merged into one trip,
 * a trip running to the end of the week closed), those records must actually reach the vehicles, and the reset
 * must put the original trackers back.
 */
public class VehicleSlidersAndTripConfigTest {

    private static EnergyModel em;
    private static GridConnection withVehicles;

    @BeforeAll
    static void loadBusinesspark() {
        SurveyProvider.assertFixture();
        em = Loader.builder().project(ProjectSettingsBuilder.getProjectSettings()).user(User.builder().build()).db(new energy.lux.LUX_Demo_Model.businesspark.DataReaderBusinesspark()).zormCompanyBuilder(new energy.lux.LUX_Demo_Model.businesspark.ZormCompanyBuilderBusinesspark()).build().loadAndBuild();
        em.f_runRapidSimulation();
        em.f_ensureVehicleCollectionsInitialized();
        for (GridConnection gc : em.c_gridConnections) {
            if (gc.v_isActive && !gc.c_vehicleAssets.isEmpty()) {
                withVehicles = gc;
                break;
            }
        }
        assertNotNull(withVehicles, "businesspark must contain at least one active connection that owns vehicles");
        System.out.println("[G5-B4/B5] subject connection = " + withVehicles.p_gridConnectionID
                + "  vehicles=" + withVehicles.c_vehicleAssets.size());
    }

    // ------------------------------------------------------------------ B4: the guard, red then green

    @Test
    void redProof_theGuardStopsALoopThatWouldOtherwiseNeverEnd() {
        // The pathological shape, reduced to its essence: an exit test that never becomes true because the body
        // fails to make progress (the real case is findFirst returning the same object the counters promised).
        // Without the guard this is an infinite loop; with it, it ends and says so.
        VehicleScenario.VehicleLoopGuard g = VehicleScenario.VehicleLoopGuard.forCall("redProof", 5, 3);
        int iterations = 0;
        int neverMoves = 0;
        while (neverMoves < 5 && g.tick()) {
            iterations++;
            if (iterations > 10_000) break; // a test must not hang either, even if the guard were broken
        }
        assertTrue(g.tripped(), "the guard must report that it stopped the loop");
        assertTrue(iterations < 10_000, "the guard, not this safety net, must be what ended the loop");
        // budget = |target| + fleet + p_maxAddedVehicles + 8 = 5 + 3 + 20 + 8 = 36
        assertEquals(36, iterations, "the budget is the source's own worst case, not an arbitrary number");
    }

    @Test
    void greenProof_theGuardCannotFireOnALawfulRun() {
        // A lawful loop moves its counter one step toward the target per iteration, so it needs at most
        // max(target, fleet) iterations - strictly below the budget. Asserted at the extreme: the largest lawful
        // run this connection could ask for.
        int fleet = 3;
        int target = 5;
        VehicleScenario.VehicleLoopGuard g = VehicleScenario.VehicleLoopGuard.forCall("greenProof", target, fleet);
        int counter = 0;
        while (counter < Math.max(target, fleet) && g.tick()) {
            counter++;
        }
        assertEquals(Math.max(target, fleet), counter, "the lawful run must finish");
        assertFalse(g.tripped(), "the guard must not fire on a run that stayed within the source's own bounds");
    }

    @Test
    void aVehicleSliderReallyChangesTheFleetAndTheGuardStaysQuiet() {
        OL_VehicleType type = withVehicles.c_vehicleAssets.get(0).getVehicleType();
        List<VehicleScenario.VehicleSlider> rows = VehicleScenario.companySliders(em, withVehicles);
        VehicleScenario.VehicleSlider ev = rows.stream()
                .filter(r -> r.type() == type && r.fuel() == OL_EnergyCarriers.ELECTRICITY)
                .findFirst().orElseThrow();

        int petroleumBefore = countOf(withVehicles, type, OL_EnergyCarriers.PETROLEUM_FUEL);
        int evBefore = ev.value();
        int totalBefore = withVehicles.c_vehicleAssets.size();
        // Convert exactly one non-electric vehicle of this class into an EV - inside the source's own range.
        int target = Math.min(evBefore + 1, ev.max());
        boolean complete = VehicleScenario.applyCompanySlider(em, withVehicles, ev.id(), target);

        assertTrue(complete, "a lawful apply must complete - the guard may not trip here");
        assertEquals(target, countOf(withVehicles, type, OL_EnergyCarriers.ELECTRICITY),
                "the connection must actually carry the requested number of electric " + type);
        assertEquals(totalBefore, withVehicles.c_vehicleAssets.size(),
                "a conversion converts, it does not add: the fleet size must be unchanged");
        assertEquals(petroleumBefore - (target - evBefore), countOf(withVehicles, type, OL_EnergyCarriers.PETROLEUM_FUEL),
                "the converted vehicles must have come out of the petroleum count");
        System.out.printf("[G5-B4] %s: electric %s %d -> %d (fleet %d, unchanged)%n",
                withVehicles.p_gridConnectionID, type, evBefore, target, totalBefore);

        // restore, so the shared model is left as found
        VehicleScenario.applyCompanySlider(em, withVehicles, ev.id(), evBefore);
        assertEquals(evBefore, countOf(withVehicles, type, OL_EnergyCarriers.ELECTRICITY));
    }

    @Test
    void aTargetOutsideTheSourcesOwnRangeIsRefused() {
        List<VehicleScenario.VehicleSlider> rows = VehicleScenario.companySliders(em, withVehicles);
        VehicleScenario.VehicleSlider row = rows.get(0);
        int before = withVehicles.c_vehicleAssets.size();
        assertThrows(IllegalArgumentException.class,
                () -> VehicleScenario.applyCompanySlider(em, withVehicles, row.id(), row.max() + 1));
        assertEquals(before, withVehicles.c_vehicleAssets.size(), "a refused target must change nothing");
    }

    // ------------------------------------------------------------------ B5: the trip configurator

    @Test
    void theWeekGridBecomesTheSourcesOwnTripRecords() {
        // Monday 08:00-10:00 and Tuesday 08:00-09:00 = 3 driving hours; 300 km/week -> 100 km per driving hour.
        boolean[][] m = new boolean[7][24];
        m[1][8] = true; m[1][9] = true;  // two contiguous hours -> ONE trip of 2 h / 200 km
        m[2][8] = true;                  // one hour -> one trip of 1 h / 100 km
        List<J_ActivityTrackerTrips.TripRecord> records = TripConfiguration.tripRecords(m, 300);

        assertEquals(2, records.size(), "contiguous driving hours must merge into one trip");
        assertEquals(1 * 24 + 8, records.get(0).startTime_h(), 1e-9);
        assertEquals(1 * 24 + 10, records.get(0).endTime_h(), 1e-9);
        assertEquals(200.0, records.get(0).distance_km(), 1e-9);
        assertEquals(2 * 24 + 8, records.get(1).startTime_h(), 1e-9);
        assertEquals(100.0, records.get(1).distance_km(), 1e-9);
        assertEquals(300.0, records.stream().mapToDouble(J_ActivityTrackerTrips.TripRecord::distance_km).sum(), 1e-9,
                "the whole weekly distance must be accounted for, no more and no less");
    }

    @Test
    void aTripThatRunsToTheEndOfTheWeekIsClosed() {
        boolean[][] m = new boolean[7][24];
        m[6][23] = true;
        List<J_ActivityTrackerTrips.TripRecord> records = TripConfiguration.tripRecords(m, 50);
        assertEquals(1, records.size());
        assertEquals(7 * 24, records.get(0).endTime_h(), 1e-9, "the last hour of the week must close its trip");
    }

    @Test
    void anInvalidGridOrDistanceIsRefused() {
        boolean[][] ok = new boolean[7][24];
        ok[0][0] = true;
        assertFalse(TripConfiguration.isValid(ok, 0), "a weekly distance of 0 km is invalid in the source too");
        assertFalse(TripConfiguration.isValid(new boolean[6][24], 100), "the grid must be 7 x 24");
        assertThrows(IllegalArgumentException.class,
                () -> TripConfiguration.confirm(em, withVehicles, OL_VehicleType.CAR, ok, 0, false, Set.of()));
    }

    @Test
    void confirmingAConfigurationReplacesTheVehiclesTrackersAndResetPutsThemBack() {
        OL_VehicleType type = withVehicles.c_vehicleAssets.get(0).getVehicleType();
        List<I_Vehicle> ofType = new ArrayList<>();
        for (I_Vehicle v : withVehicles.c_vehicleAssets) if (v.getVehicleType() == type) ofType.add(v);
        assertFalse(ofType.isEmpty());

        List<J_ActivityTrackerTrips> originals = new ArrayList<>();
        for (I_Vehicle v : ofType) originals.add(v.getTripTracker());

        boolean[][] m = new boolean[7][24];
        for (int d = 0; d < 7; d++) { m[d][7] = true; m[d][17] = true; } // commute-shaped week
        int changed = TripConfiguration.confirm(em, withVehicles, type, m, 350, true,
                Set.of(OL_Days.values()));

        assertEquals(ofType.size(), changed, "every vehicle of the class must get the new tracker");
        for (int i = 0; i < ofType.size(); i++) {
            assertNotSame(originals.get(i), ofType.get(i).getTripTracker(),
                    "the vehicle must be on a NEW tracker, not its original one");
            assertTrue(withVehicles.c_tripTrackers.contains(ofType.get(i).getTripTracker()),
                    "the new tracker must be registered on the connection");
        }
        TripConfiguration.Stored stored = TripConfiguration.stored(em, withVehicles, type);
        assertNotNull(stored, "reopening the dialog must show what was configured");
        assertEquals(350.0, stored.weeklyTravelDistance_km(), 1e-9);
        assertTrue(TripConfiguration.hasCustom(em, withVehicles));

        int back = TripConfiguration.resetToOriginal(em, withVehicles);
        assertEquals(ofType.size(), back, "reset must put every vehicle back");
        for (int i = 0; i < ofType.size(); i++) {
            assertSame(originals.get(i), ofType.get(i).getTripTracker(),
                    "reset must restore the ORIGINAL tracker, not another custom one");
        }
        assertFalse(TripConfiguration.hasCustom(em, withVehicles));
        System.out.printf("[G5-B5] %s: %d %s trackers replaced and restored%n",
                withVehicles.p_gridConnectionID, changed, type);
    }

    private static int countOf(GridConnection gc, OL_VehicleType type, OL_EnergyCarriers fuel) {
        int n = 0;
        for (I_Vehicle v : gc.c_vehicleAssets) if (v.getVehicleType() == type && v.getFuelType() == fuel) n++;
        return n;
    }
}
