package energy.lux.LUX_Demo_Model.businesspark;

import energy.lux.loader.Loader;
import energy.lux.loader.User;
import energy.lux.parity.ParityHarness;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.LUX_Demo_Model.businesspark.ProjectSettingsBuilder;
import org.junit.jupiter.api.Test;

/**
 * PHASE 2 milestone test: load BUSINESSPARK (production topology) headless, run f_runRapidSimulation,
 * and ASSERT the structural invariants + the regression anchors.
 *
 * <p>Regression anchors (2026-08-19, re-pinned when the default profiles went from hourly to
 * quarter-hourly; consumed re-pinned 2026-10-09 when trips moved onto the run's timeline and a trip arriving
 * Sunday 23:46 stopped keeping its vehicle away for good; consumed re-pinned again 2026-11-20 when a year
 * started to count 8760/168 ≈ 52.14 weeks of trips instead of 52; consumed re-pinned 2026-11-24 when survey companies
 * with PV and only delivery data got their own use of solar power counted again): consumed 47946.131126725115 / produced
 * 37702.50027810964 MWh — against the in-repo demo db. These are the same
 * anchors {@code energy.lux.parity.AnchorTest} pins on the parity path; this test pins them on the RAW
 * loader path (no scenario apply), so the two together prove the BUSINESSPARK "Huidige situatie" scenario
 * apply is the idempotent no-op it claims to be.
 *
 * <p>Prerequisite: the survey fixture (SurveyProvider.DEFAULT_FIXTURE, DEMO data committed in-repo at
 * spike/fixtures/) must be present — without it the survey GCs load differently (223 instead of 225 grid
 * connections) and the anchors shift. {@link SurveyProvider#assertFixture()} says so out loud rather than letting
 * a missing fixture look like a physics regression.
 *
 * <p>Ported 2026-07-25 from the lux-refactor spike gate program
 * {@code com.zenmo.zero.loader.RunTest#main} to a JUnit test (marathon plan 0.2). Same assertions, same
 * numbers, one deliberate tightening: the balance closure tolerance goes 1e-6 -> 1e-9 MWh (plan 0.2; the
 * measured worst case is -7.28e-11, i.e. 13.7x headroom).
 */
public class RunTest {
    /** Regression anchors, bit-exact (Double.doubleToLongBits comparison — JUnit's no-delta assertEquals). */
    static final double EXPECT_CONSUMED_MWh = 47946.131126725115;
    static final double EXPECT_PRODUCED_MWh = 37702.50027810964;
    /** Plan 0.2 sentinel: 1e-9 MWh, against a measured worst case of -7.28e-11 MWh. */
    static final double BALANCE_TOLERANCE_MWh = 1e-9;

    @Test
    void businessparkLoadsRunsAndHitsItsAnchors() {
        SurveyProvider.assertFixture();
        Loader loader = Loader.builder().project(ProjectSettingsBuilder.getProjectSettings()).user(User.builder().build()).db(new DataReaderBusinesspark()).zormCompanyBuilder(new ZormCompanyBuilderBusinesspark()).build();
        EnergyModel em = loader.loadAndBuild();

        System.out.println("=== model built ===");
        System.out.println("gridNodes=" + em.pop_gridNodes.size()
                + " gridConnections=" + em.c_gridConnections.size()
                + " connectionOwners=" + em.pop_connectionOwners.size()
                + " gridOperators=" + em.pop_gridOperators.size()
                + " energyAssets=" + em.c_energyAssets.size());
        System.out.println("execList=" + em.c_gridNodeExecutionList.size()
                + " (reverse aliases same=" + (em.c_gridNodeExecutionList == em.c_gridNodeExecutionListReverse) + ")");

        long t0 = System.currentTimeMillis();
        em.f_runRapidSimulation();
        long dt = System.currentTimeMillis() - t0;

        System.out.println("=== KPIs ===");
        System.out.printf("run wall-clock: %.1f s%n", dt / 1000.0);
        System.out.println("totalEnergyConsumed_MWh   = " + em.v_totalEnergyConsumed_MWh);
        System.out.println("totalEnergyProduced_MWh   = " + em.v_totalEnergyProduced_MWh);
        System.out.println("totalEnergyImport_MWh     = " + em.v_totalEnergyImport_MWh);
        System.out.println("totalEnergyExport_MWh     = " + em.v_totalEnergyExport_MWh);
        System.out.println("totalDeltaStoredEnergy_MWh= " + em.v_totalDeltaStoredEnergy_MWh);
        System.out.println("rapidRunData present = " + (em.v_rapidRunData != null));

        // ---- assertions (observed 2026-07-14 on the BUSINESSPARK demo db + survey fixture) ----
        assertEquals(38, em.pop_gridNodes.size(), "gridNodes");
        // By default a grid node brings only its position to the map, no shape of its own.
        assertEquals(38, em.pop_gridNodes.stream().filter(gn -> gn.gisObject != null && gn.gisObject.p_GISRegion_coords == null).count(),
                "grid nodes with a position and no shape");
        assertEquals(225, em.c_gridConnections.size(), "gridConnections (225 = with the survey fixture; 223 = fixture missing)");
        assertEquals(230, em.pop_connectionOwners.size(), "connectionOwners");
        assertEquals(1, em.pop_gridOperators.size(), "gridOperators");
        assertEquals(1491, em.c_energyAssets.size(), "energyAssets");
        assertEquals(38, em.c_gridNodeExecutionList.size(), "execList");
        assertSame(em.c_gridNodeExecutionListReverse, em.c_gridNodeExecutionList, "execList reverse must alias the same list");
        // Every row of the cable file is in the model, also the cables that are stored in several pieces.
        long cables = em.pop_GIS_Objects.stream()
                .filter(o -> o.p_GISObjectType == OL_GISObjectType.LV_CABLE || o.p_GISObjectType == OL_GISObjectType.MV_CABLE)
                .count();
        assertEquals(125, cables, "cables");
        assertNotNull(em.v_rapidRunData, "rapidRunData must be present after the run");

        // Same closure identity as ParityHarness.checkBalanceIntegrity / EnergyModel's own balance check.
        double closure = em.v_totalEnergyImport_MWh + em.v_totalEnergyProduced_MWh
                - (em.v_totalEnergyExport_MWh + em.v_totalEnergyConsumed_MWh + em.v_totalDeltaStoredEnergy_MWh);
        System.out.printf("balance closure           = %.3e MWh (tol %.0e)%n", closure, BALANCE_TOLERANCE_MWh);
        assertTrue(Math.abs(closure) <= BALANCE_TOLERANCE_MWh,
                () -> String.format("balance closure %.3e MWh exceeds tolerance %.0e", closure, BALANCE_TOLERANCE_MWh));

        // Bit-exact: JUnit's assertEquals(double,double) with no delta compares doubleToLongBits.
        assertEquals(EXPECT_CONSUMED_MWh, em.v_totalEnergyConsumed_MWh, "BUSINESSPARK consumed anchor (bit-exact)");
        assertEquals(EXPECT_PRODUCED_MWh, em.v_totalEnergyProduced_MWh, "BUSINESSPARK produced anchor (bit-exact)");

        System.out.println("RUN OK");
    }
}
