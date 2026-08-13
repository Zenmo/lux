package energy.lux.loader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.engine.J_ProfilePointer;
import energy.lux.engine.optionlists.OL_ProfileUnits;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.loader.datarecords.ProjectData;
import energy.lux.loader.temporary.DemoData;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * PHASE 2 checkpoint test: verify ZeroDatabase (JDBC ingest) + EngineProfileBuilder upsampling on the real
 * BUSINESSPARK dataset, and ASSERT the table counts + upsampler math. Counts pinned 2026-07-14
 * against the in-repo demo db.
 *
 * <p>Ported 2026-07-25 from the lux-refactor spike gate program
 * {@code com.zenmo.zero.loader.IngestTest#main} to a JUnit test (marathon plan 0.2). Same assertions,
 * same numbers; {@code System.exit(1)} became failed assertions.
 */
public class IngestTest {

    @Test
    void ingestCountsAndUpsamplerMath() {
        String db = DemoData.businessparkDb();
        try (ZeroDatabase z = new ZeroDatabase(db, ProjectData.businesspark())) {
            z.readDatabase();
            System.out.println("gridnodes=" + z.c_gridNode_data.size()
                    + " solar=" + z.c_solarfarm_data.size() + " wind=" + z.c_windfarm_data.size()
                    + " battery=" + z.c_battery_data.size() + " electrolyser=" + z.c_electrolyser_data.size()
                    + " charging=" + z.c_chargingstation_data.size());
            System.out.println("companyBuildings=" + z.c_companyBuilding_data.size()
                    + " remainingBuildings=" + z.c_remainingBuilding_data.size()
                    + " chargerProfiles=" + z.c_chargerProfiles_data.size()
                    + " profileRows=" + z.defaultProfiles_data.arguments_hr().size());

            // ---- ingest counts (observed 2026-07-14, BUSINESSPARK demo db) ----
            assertEquals(38, z.c_gridNode_data.size(), "gridnodes");
            assertEquals(2, z.c_solarfarm_data.size(), "solar");
            assertEquals(4, z.c_windfarm_data.size(), "wind");
            assertEquals(1, z.c_battery_data.size(), "battery");
            assertEquals(1, z.c_electrolyser_data.size(), "electrolyser");
            assertEquals(1, z.c_chargingstation_data.size(), "charging");
            assertEquals(219, z.c_companyBuilding_data.size(), "companyBuildings");
            assertEquals(552, z.c_remainingBuilding_data.size(), "remainingBuildings");
            assertEquals(79, z.c_chargerProfiles_data.size(), "chargerProfiles");
            assertEquals(8760, z.defaultProfiles_data.arguments_hr().size(), "profileRows");
            assertTrue(z.c_houseBuilding_data.isEmpty(), "houseBuildings must stay empty for BUSINESSPARK (2-way split)");

            // ---- upsampler check on the PV 35deg-south profile (hourly -> 0.25h) ----
            double[] argH = toArr(z.defaultProfiles_data.arguments_hr());
            double[] pv = toArr(z.defaultProfiles_data.PVProductionProfile35DegSouth_fr());
            // f_createProfilePointer now takes the J_TimeParameters rather than a bare step; only getTimeStep_h()
            // is read, so a minimal 0.25 h instance is enough to exercise the upsampler.
            J_TimeParameters tp = new J_TimeParameters(0.25, 2023, new double[13], 0, 8760, 0, 0);
            J_ProfilePointer pp = EngineProfileBuilder.f_createProfilePointer("pv35s", argH, pv, OL_ProfileUnits.NORMALIZEDPOWER, null, tp);
            System.out.println("-- upsampler (PV 35S) --");
            System.out.printf("   args[0]=%.3f args[last]=%.3f n_hourly=%d%n", argH[0], argH[argH.length - 1], argH.length);
            System.out.printf("   noon interp: pv[12]=%.5f pv[13]=%.5f%n", pv[12], pv[13]);
            assertEquals(8760, argH.length, "hourly args");
            assertEquals(35040, pp.getAllValues().length, "quarter-hour points");

            // Linear interpolation inside the year.
            double expQ = pv[12] + (pv[13] - pv[12]) * 0.25;
            System.out.printf("   getValue(12.25)=%.6f expected(linear)=%.6f%n", pp.getValue(12.25), expQ);
            assertEquals(expQ, pp.getValue(12.25), 1e-12, "upsampler linear interp at t=12.25");

            // Year-boundary REPEAT wrap: t=8759.25 must interpolate hour0->hour1, NOT clamp to pv[8759].
            double expWrap = pv[0] + (pv[1] - pv[0]) * 0.25;
            System.out.printf("   getValue(8759.25)=%.6f expected(wrap)=%.6f%n", pp.getValue(8759.25), expWrap);
            assertEquals(expWrap, pp.getValue(8759.25), 1e-12, "upsampler REPEAT-wrap at t=8759.25");
            assertEquals(pv[8759], pp.getValue(8759.00), 1e-12, "upsampler value at t=8759.00");
        }
        System.out.println("INGEST OK");
    }

    static double[] toArr(List<Double> l) { double[] a = new double[l.size()]; for (int i = 0; i < a.length; i++) a[i] = l.get(i); return a; }
}
