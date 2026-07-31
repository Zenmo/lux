package energy.lux.spike;

import energy.lux.Engine.DataClasses.J_FlowPacket;
import energy.lux.Engine.DataClasses.J_TimeParameters;
import energy.lux.Engine.DataClasses.J_TimeVariables;
import energy.lux.Engine.DataStructures.J_FlowsMap;

import energy.lux.Engine.EnergyAssets.*;
import energy.lux.Engine.OptionLists.*;

import energy.lux.Engine.*;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleUnaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Micro-model RUNTIME smoke (MIGRATION_PLAN_FABLE §7 Phase 1.4): a hand-built "grid connection"
 * (a minimal I_AssetOwner) holding two consumption energy assets, stepped through one day.
 * Each step samples the profiles, computes each asset's J_FlowPacket, and aggregates them into a
 * connection-level J_FlowsMap — the exact per-GC pattern of GridConnection.f_operateFixedAssets.
 * Proves the ASSEMBLED engine's physics (J_EAProfile, J_ProfilePointer, J_FlowsMap, time model) RUNS,
 * without the AnyLogic agent lifecycle (no onCreate / Engine / Experiment).
 *
 * <p>Ported 2026-07-25 from the lux-refactor spike gate program
 * {@code com.zenmo.zero.spike.MicroModelTest#main} to a JUnit test (marathon plan 0.2). Same
 * assertions, same numbers; {@code System.exit(1)} became a failed assertion.
 */
public class MicroModelTest {

    /** Minimal grid-connection stand-in: the 3-method asset-owner contract. */
    static final class Owner implements I_AssetOwner {
        final List<J_EA> assets = new ArrayList<>();
        public void f_connectToJ_EA(J_EA ea, J_TimeParameters tp) { assets.add(ea); }
        public void f_removeTheJ_EA(J_EA ea) { assets.remove(ea); }
        public boolean f_isActive() { return true; }
    }

    static J_ProfilePointer profile(String name, double dt, DoubleUnaryOperator kwhPerQuarterByHour) {
        int n = (int) (8760 / dt);
        double[] a = new double[n];
        for (int i = 0; i < n; i++) a[i] = kwhPerQuarterByHour.applyAsDouble((i * dt) % 24);
        return new J_ProfilePointer(name, a, dt, 0, OL_ProfileUnits.KWHPQUARTERHOUR);
    }

    @Test
    void microModelEngineRuns() {
        double dt = 0.25; // 15-min steps
        double[] monthStartHours = {0, 744, 1416, 2160, 2880, 3624, 4344, 5088, 5832, 6552, 7296, 8016, 8760};
        J_TimeParameters tp = new J_TimeParameters(dt, 2023, monthStartHours, 0, 8760, 26, 2);
        J_TimeVariables tv = new J_TimeVariables();
        Owner gc = new Owner();

        // Two real energy assets on the connection: a flat base load + a daytime office load.
        new J_EAProfile(gc, OL_EnergyCarriers.ELECTRICITY,
                profile("base", dt, h -> 0.25),                                   // 0.25 kWh/qtr -> 1.0 kW
                OL_AssetFlowCategories.fixedConsumptionElectric_kW, tp);
        new J_EAProfile(gc, OL_EnergyCarriers.ELECTRICITY,
                profile("office", dt, h -> Math.max(0, Math.sin((h - 6) / 12 * Math.PI)) * 2.0), // peak 2 kWh/qtr -> 8 kW
                OL_AssetFlowCategories.fixedConsumptionElectric_kW, tp);

        double totalEnergy_kWh = 0, peak_kW = 0;
        int peakStep = 0;
        System.out.printf("%-5s %-6s %-9s%n", "step", "hour", "load_kW");
        for (int step = 0; step < 96; step++) {         // one day
            double t_h = step * dt;
            J_FlowsMap gcFlows = new J_FlowsMap();
            gcFlows.put(OL_EnergyCarriers.ELECTRICITY, 0.0);
            tv.updateTimeVariables(step, tp);
            for (J_EA ea : gc.assets) {                 // aggregate each asset's flows (GridConnection pattern)
                J_EAProfile p = (J_EAProfile) ea;
                p.getProfilePointer().updateValue(t_h);
                J_FlowPacket fp = p.f_updateAllFlows(tv);
                gcFlows.put(OL_EnergyCarriers.ELECTRICITY,
                        gcFlows.get(OL_EnergyCarriers.ELECTRICITY) + fp.flowsMap.get(OL_EnergyCarriers.ELECTRICITY));
            }
            double load_kW = gcFlows.get(OL_EnergyCarriers.ELECTRICITY);
            totalEnergy_kWh += load_kW * dt;
            if (load_kW > peak_kW) { peak_kW = load_kW; peakStep = step; }
            if (step % 8 == 0) System.out.printf("%-5d %-6.2f %-9.3f%n", step, t_h, load_kW);
        }
        System.out.printf("%nday total consumption : %.2f kWh%n", totalEnergy_kWh);
        System.out.printf("peak load             : %.3f kW at %.2f h%n", peak_kW, peakStep * dt);

        // Sanity: base is always 1.0 kW; office peaks at 8.0 kW at noon -> peak 9.0 kW.
        assertEquals(9.0, peak_kW, 1e-9, "peak load of base(1 kW) + office(8 kW at noon)");
        org.junit.jupiter.api.Assertions.assertTrue(totalEnergy_kWh > 0, "day total must be positive");
        assertEquals(2, gc.assets.size(), "two assets on the connection");
    }
}
