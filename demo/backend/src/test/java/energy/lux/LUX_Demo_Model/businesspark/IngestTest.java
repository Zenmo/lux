package energy.lux.LUX_Demo_Model.businesspark;

import energy.lux.loader.datareader.DataReader;
import energy.lux.uiservices.ProjectSettings;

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

            // ---- the 3D side-car reached the building rows ----
            // This guards an ORDERING dependency that is otherwise silent. readBuilding3DData fills
            // map_building3D, and f_buildingRecordBuilder joins against it while building each (immutable)
            // BuildingData. Run the readers in the wrong order and every building quietly gets a null
            // polygon_3d -- no exception, just no 3D anywhere and an empty 3D view. A missing side-car is
            // legitimately normal, so neither reader can treat emptiness as an error itself.
            assertEquals(150, z.map_building3D.size(), "side-car rows read");
            long co = z.c_companyBuilding_data.stream().filter(b -> b.polygon_3d() != null).count();
            long re = z.c_remainingBuilding_data.stream().filter(b -> b.polygon_3d() != null).count();
            // More rows than panden: the Buildings sheet is one row per ADDRESS, and a pand with several
            // addresses repeats. 149 of these panden are drawn, which is what /buildings-3d serves.
            assertEquals(205, co, "company building rows carrying a 3D shell");
            assertEquals(3, re, "remaining building rows carrying one (never drawn -- they have no GCs)");
        }
        System.out.println("INGEST OK");
    }

}
