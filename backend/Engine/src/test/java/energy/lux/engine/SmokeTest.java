package energy.lux.engine;
import static org.junit.jupiter.api.Assertions.assertEquals;

import energy.lux.engine.energyassets.*;
import energy.lux.engine.optionlists.*;
import energy.lux.engine.utils.LUXMath;
import org.junit.jupiter.api.Test;

/**
 * Proves the headless-compiled Zero engine bytecode actually RUNS with no AnyLogic GUI/runtime:
 * exercises the profile sampler (ProfilePointer) and array math (LUXMath) — the innermost
 * per-timestep primitives of the simulation.
 *
 * <p>Ported 2026-07-25 from the lux-refactor spike gate program
 * {@code com.zenmo.zero.spike.SmokeTest#main} to a JUnit test (marathon plan 0.2). Same assertions,
 * same numbers; {@code System.exit(1)} became a failed assertion.
 */
public class SmokeTest {

    @Test
    void headlessEngineBytecodeRuns() {
        // Build a synthetic 1-year, quarter-hourly demand profile (35040 points).
        double dt = 0.25;
        int n = (int) (8760 / dt);
        double[] profile = new double[n];
        for (int i = 0; i < n; i++) {
            double hourOfDay = (i * dt) % 24.0;
            profile[i] = 2.0 + Math.max(0, Math.sin((hourOfDay - 6) / 12.0 * Math.PI)) * 8.0; // kWh/quarter
        }

        // Profile sampling — the core of updateTimeseries.
        ProfilePointer profilePointer = new ProfilePointer(
                "demo demand", profile, dt, 0.0, OL_ProfileUnits.KWHPQUARTERHOUR);
        System.out.println("profile points        : " + profilePointer.getAllValues().length);
        System.out.printf("sample @ t=00:00 (h=0): %.3f kWh/qh%n", profilePointer.getValue(0.0));
        System.out.printf("sample @ t=12:00      : %.3f kWh/qh%n", profilePointer.getValue(12.0));
        System.out.printf("sample @ t=13:15      : %.3f kWh/qh%n", profilePointer.getValue(13.25));

        // Array math helper.
        System.out.printf("annual demand total   : %.1f kWh%n", LUXMath.sumArray(profile));

        assertEquals(n, profilePointer.getAllValues().length, "profile point count");
    }
}
