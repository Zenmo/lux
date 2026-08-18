package energy.lux.LUX_Demo_Model;

import energy.lux.loader.Loader;
import energy.lux.parity.ParityHarness;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.engine.EnergyModel;

/**
 * The two things every anchor test asserts: the totals bit-identically, and the energy balance closed.
 *
 * <p><b>Why each anchor test is its own class.</b> The AnyLogic-compat stub holds ONE process-wide random
 * stream ({@code com.anylogic.engine.Agent.RNG}, {@code new Random(20240101L)}). It used never to be reset, so
 * a SECOND model built in the same JVM continued the stream where the first left off and landed on different
 * numbers: measured 2026-07-25 on BUSINESSPARK consumed_MWh, 47786.55129723124 in a fresh JVM,
 * 47665.876366483215 after one earlier BUSINESSPARK build, 47954.4487810076 after one earlier WOONWIJK build —
 * a 0.35 % spread from execution order alone. Since 2026-07-25 every model load restarts that stream at its
 * seed ({@code Agent.resetRandomStream()} at the top of {@code Loader.loadAndBuild}), so build order no
 * longer moves any number; {@link energy.lux.parity.RngResetOrderIndependenceTest} builds three models in one
 * JVM to prove it. One class per model + {@code forkEvery = 1} stays as heap isolation and as a second line of
 * defence should the reset be rolled back ({@code Agent.RESET_RNG_PER_MODEL_LOAD = false}).
 */
public final class AnchorCheck {

    private AnchorCheck() {}

    /** Plan 0.2 sentinel: 1e-9 MWh, against a measured worst case of −7.28e-11 MWh (13.7× headroom). */
    public static final double BALANCE_TOLERANCE_MWh = 1e-9;

    /** The scenario the anchors are defined on — the ParityHarness 5th argument. */
    public static final String SCENARIO = "Huidige situatie";

    /** Bit-exact: JUnit's {@code assertEquals(double,double)} with no delta compares {@code doubleToLongBits}. */
    public static void assertAnchors(String project, EnergyModel em, double expectedConsumed, double expectedProduced) {
        assertEquals(expectedConsumed, em.v_totalEnergyConsumed_MWh, project + " consumed anchor (bit-exact)");
        assertEquals(expectedProduced, em.v_totalEnergyProduced_MWh, project + " produced anchor (bit-exact)");
    }

    public static void assertBalanceCloses(String project, EnergyModel em) {
        double c = closure(em);
        assertTrue(Math.abs(c) <= BALANCE_TOLERANCE_MWh,
                () -> String.format("%s balance closure %.4e MWh exceeds tolerance %.0e MWh"
                                + " (import %.6f + produced %.6f − export %.6f − consumed %.6f − Δstored %.6f)",
                        project, c, BALANCE_TOLERANCE_MWh,
                        em.v_totalEnergyImport_MWh, em.v_totalEnergyProduced_MWh, em.v_totalEnergyExport_MWh,
                        em.v_totalEnergyConsumed_MWh, em.v_totalDeltaStoredEnergy_MWh));
    }

    /** import + produced − (export + consumed + Δstored) — the engine's own closure identity. */
    public static double closure(EnergyModel em) {
        return em.v_totalEnergyImport_MWh + em.v_totalEnergyProduced_MWh
                - (em.v_totalEnergyExport_MWh + em.v_totalEnergyConsumed_MWh + em.v_totalDeltaStoredEnergy_MWh);
    }

    public static void report(String project, EnergyModel em, long t0_ms) {
        System.out.printf("=== ANCHORS %s (%s) — %.1f s ===%n", project, SCENARIO,
                (System.currentTimeMillis() - t0_ms) / 1000.0);
        System.out.println("gridConnections = " + em.c_gridConnections.size()
                + "   energyAssets = " + em.c_energyAssets.size());
        System.out.println("consumed_MWh    = " + em.v_totalEnergyConsumed_MWh);
        System.out.println("produced_MWh    = " + em.v_totalEnergyProduced_MWh);
        System.out.println("import_MWh      = " + em.v_totalEnergyImport_MWh);
        System.out.println("export_MWh      = " + em.v_totalEnergyExport_MWh);
        System.out.println("deltaStored_MWh = " + em.v_totalDeltaStoredEnergy_MWh);
        System.out.printf("balance closure = %.4e MWh (tol %.0e)%n", closure(em), BALANCE_TOLERANCE_MWh);
        System.out.printf("peak heap in use= %.2f GB%n",
                (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / 1073741824.0);
    }
}
