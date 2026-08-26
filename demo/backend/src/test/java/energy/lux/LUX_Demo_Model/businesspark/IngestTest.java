package energy.lux.LUX_Demo_Model.businesspark;

import energy.lux.loader.datareader.DataReader;
import energy.lux.loader.ProjectSettings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

public class IngestTest {

    @Test
    void ingestCountsMatchTheBusinessparkDataset() {
        ProjectSettings project = ProjectSettingsBuilder.getProjectSettings();
        try (DataReader z = new DataReaderBusinesspark()) {
            z.read(project, UserBuilder.getUser());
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
            assertEquals(35040, z.defaultProfiles_data.arguments_hr().size(), "profileRows");
            assertTrue(z.c_houseBuilding_data.isEmpty(), "houseBuildings must stay empty for BUSINESSPARK (2-way split)");

        }
        System.out.println("INGEST OK");
    }

}
