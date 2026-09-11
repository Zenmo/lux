package energy.lux.LUX_Demo_Model.businesspark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.uiservices.ProjectSettings;
import energy.lux.loader.datareader.DataReader;
import energy.lux.loader.datarecords.BuildingData;
import energy.lux.loader.datarecords.RoofSurfaceData;
import org.junit.jupiter.api.Test;

/**
 * The businesspark project's real roof-plane file, read the way the loader reads it.
 *
 * <p>Reads through {@link DataReader} rather than building the whole model — the same granularity as
 * {@link IngestTest}, and enough to prove the file is found, parsed and attached to the right panden.
 * Mapping those rows onto {@code GIS_Building} has its own test in the Loader.
 *
 * <p>Asserts on SHAPE, not on exact counts. The numbers come from a 3DBAG fetch and will move when the
 * data is regenerated; what must hold is that planes exist, are complete, and are physically possible.
 */
public class RoofSurfaceDataTest {

    @Test
    void roofPlanesAreReadAndAttachedToTheirPanden() {
        ProjectSettings project = ProjectSettingsBuilder.getProjectSettings();
        try (DataReader z = new DataReaderBusinesspark()) {
            z.read(project, UserBuilder.getUser());

            int planes = z.map_roofSurfaces.values().stream().mapToInt(java.util.List::size).sum();
            System.out.println("panden with roof data=" + z.map_roofSurfaces.size() + " planes=" + planes);

            assertTrue(z.map_roofSurfaces.size() > 100,
                    "expected roof data on most modelled panden, got " + z.map_roofSurfaces.size());
            assertTrue(planes > z.map_roofSurfaces.size(),
                    "a pand should average more than one roof plane");

            double area = 0;
            for (java.util.List<RoofSurfaceData> list : z.map_roofSurfaces.values()) {
                for (RoofSurfaceData r : list) {
                    assertTrue(r.area_m2() != null && r.area_m2() > 0, "plane with no area: " + r.building_id());
                    assertTrue(r.azimuth_deg() >= 0 && r.azimuth_deg() <= 360, "azimuth out of range: " + r.azimuth_deg());
                    assertTrue(r.tilt_deg() >= 0 && r.tilt_deg() <= 90, "tilt out of range: " + r.tilt_deg());
                    area += r.area_m2();
                }
            }
            assertTrue(area > 10_000, "total roof area implausibly small: " + area);
        }
    }

    @Test
    void theRowsReachTheBuildingsThatAskForThem() {
        ProjectSettings project = ProjectSettingsBuilder.getProjectSettings();
        try (DataReader z = new DataReaderBusinesspark()) {
            z.read(project, UserBuilder.getUser());

            long withPlanes = z.c_companyBuilding_data.stream()
                    .filter(b -> b.roof_surfaces() != null && !b.roof_surfaces().isEmpty())
                    .count();
            assertTrue(withPlanes > 0, "no company building picked up its roof planes");

            // Every building row must carry a list, never a null — callers should not have to check.
            for (BuildingData b : z.c_companyBuilding_data) {
                assertTrue(b.roof_surfaces() != null, "roof_surfaces must never be null: " + b.building_id());
            }
            for (BuildingData b : z.c_remainingBuilding_data) {
                assertTrue(b.roof_surfaces() != null, "roof_surfaces must never be null: " + b.building_id());
            }
        }
    }

    @Test
    void aPandsRowsAllCarryTheSameList() {
        // A pand with several addresses appears on several rows. Each carries the pand's full plane list,
        // and only the first row creates the GIS_Building — so this must not be per-address data.
        ProjectSettings project = ProjectSettingsBuilder.getProjectSettings();
        try (DataReader z = new DataReaderBusinesspark()) {
            z.read(project, UserBuilder.getUser());

            java.util.Map<String, Integer> seen = new java.util.HashMap<>();
            for (BuildingData b : z.c_companyBuilding_data) {
                if (b.building_id() == null || b.roof_surfaces().isEmpty()) continue;
                Integer previous = seen.put(b.building_id(), b.roof_surfaces().size());
                if (previous != null) {
                    assertEquals(previous.intValue(), b.roof_surfaces().size(),
                            "two rows of pand " + b.building_id() + " disagree on its roof planes");
                }
            }
        }
    }
}
