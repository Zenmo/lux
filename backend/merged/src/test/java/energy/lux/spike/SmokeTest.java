package energy.lux.spike;

import energy.lux.Engine.EnergyAssets.*;
import energy.lux.Engine.OptionLists.*;

import energy.lux.Engine.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Proves the headless-compiled Zero engine bytecode actually RUNS with no AnyLogic GUI/runtime:
 * exercises the profile sampler (J_ProfilePointer), array math (LUXMath), and asset-flow
 * aggregation (J_AssetFlows) — the innermost per-timestep primitives of the simulation.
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

        // Profile sampling — the core of f_updateTimeseries.
        J_ProfilePointer pp = new J_ProfilePointer(
                "demo demand", profile, dt, 0.0, OL_ProfileUnits.KWHPQUARTERHOUR);
        System.out.println("profile points        : " + pp.getAllValues().length);
        System.out.printf("sample @ t=00:00 (h=0): %.3f kWh/qh%n", pp.getValue(0.0));
        System.out.printf("sample @ t=12:00      : %.3f kWh/qh%n", pp.getValue(12.0));
        System.out.printf("sample @ t=13:15      : %.3f kWh/qh%n", pp.getValue(13.25));

        // Array math helper.
        System.out.printf("annual demand total   : %.1f kWh%n", LUXMath.sumArray(profile));

        // Asset-flow aggregation — how per-asset flows sum up a grid connection.
        J_AssetFlows a = new J_AssetFlows();
        a.setFlows(5, 0, 0, 0, 0, 0, 0, 3, 0, 0, 0, 0, 0, 0); // fixedConsumption=5kW, pvProduction=3kW
        J_AssetFlows b = new J_AssetFlows();
        b.setFlows(2, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0); // fixedConsumption=2kW, pvProduction=1kW
        a.addFlows(b);
        System.out.printf("aggregated fixedCons  : %.1f kW (expect 7.0)%n", a.fixedConsumptionElectric_kW);
        System.out.printf("aggregated pvProd     : %.1f kW (expect 4.0)%n", a.pvProductionElectric_kW);

        assertEquals(7.0, a.fixedConsumptionElectric_kW, 1e-9, "aggregated fixedConsumptionElectric_kW");
        assertEquals(4.0, a.pvProductionElectric_kW, 1e-9, "aggregated pvProductionElectric_kW");
        assertEquals(n, pp.getAllValues().length, "profile point count");
    }
}
