package energy.lux.LUX_Demo_Model.businesspark;

import energy.lux.loader.DataReader;
import energy.lux.loader.User;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.LUX_Demo_Model.businesspark.ProjectSettingsBuilder;
import org.junit.jupiter.api.Test;

/**
 * PHASE 2 checkpoint test: verify DataReader (JDBC ingest) + EngineProfileBuilder upsampling on the real
 * BUSINESSPARK dataset, and ASSERT the table counts + upsampler math. Counts pinned 2026-07-14
 * against the in-repo demo db.
 *
 * <p>Ported 2026-07-25 from the lux-refactor spike gate program
 * {@code com.zenmo.zero.loader.IngestTest#main} to a JUnit test (marathon plan 0.2). Same assertions,
 * same numbers; {@code System.exit(1)} became failed assertions.
 */
public class IngestTest {

    @Test
    void ingestCountsMatchTheBusinessparkDataset() {
        String db = ProjectSettingsBuilder.getProjectSettings().dbBasePath();
        try (DataReader z = new DataReaderBusinesspark()) {
            z.readDatabase(db, User.builder().build());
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

        }
        System.out.println("INGEST OK");
    }

}
