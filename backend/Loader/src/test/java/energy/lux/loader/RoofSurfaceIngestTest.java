package energy.lux.loader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gis.GIS_Building;
import energy.lux.loader.datarecords.BuildingData;
import energy.lux.loader.datarecords.RoofSurfaceData;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Roof planes from the file schema onto the engine object.
 *
 * <p>What is under test is the narrowing: the file carries {@code building_id} and {@code plane_index}
 * because a flat table needs a join key, and neither reaches the engine, where the parent supplies the
 * first and list position the second.
 */
public class RoofSurfaceIngestTest {

    private static final double TOL = 1e-9;

    private static RoofSurfaceData plane(int index, Double area, Double azimuth, Double tilt, Double height) {
        return RoofSurfaceData.builder()
                .building_id("PAND-1")
                .plane_index(index)
                .area_m2(area)
                .azimuth_deg(azimuth)
                .tilt_deg(tilt)
                .height_m(height)
                .build();
    }

    private static GIS_Building build(List<RoofSurfaceData> planes) {
        EnergyModel em = new EnergyModel();
        BuildingData data = BuildingData.builder()
                .building_id("PAND-1")
                .polygon_area_m2(100.0)
                .address_floor_surface_m2(80.0)
                .roof_surfaces(planes)
                .build();
        return new GISBuilder().f_createGISBuilding(data, em.add_pop_gridConnections(), em);
    }

    @Test
    void planesReachTheBuildingInFileOrder() {
        GIS_Building b = build(List.of(
                plane(0, 479.58, 273.17, 1.23, 7.86),
                plane(1, 119.50, 93.15, 2.46, 7.64)));

        assertEquals(2, b.roofSurfaces.size());
        assertEquals(479.58, b.roofSurfaces.get(0).area_m2, TOL);
        assertEquals(273.17, b.roofSurfaces.get(0).azimuth_deg, TOL);
        assertEquals(1.23, b.roofSurfaces.get(0).tilt_deg, TOL);
        assertEquals(7.86, b.roofSurfaces.get(0).height_m, TOL);
        // Position IS the index; the file's plane_index does not travel.
        assertEquals(119.50, b.roofSurfaces.get(1).area_m2, TOL);
    }

    @Test
    void aBuildingWithoutRoofDataGetsAnEmptyListNotANull() {
        // Most projects ship no roof file at all. Callers must never have to null-check this.
        assertTrue(build(List.of()).roofSurfaces.isEmpty());
        assertTrue(build(null).roofSurfaces.isEmpty());
    }

    @Test
    void anIncompletePlaneIsSkippedRatherThanDefaulted() {
        // A missing azimuth defaulted to 0 would make an unknown roof face due north in any PV sum, and
        // nothing downstream could tell that apart from a roof that genuinely does.
        GIS_Building b = build(List.of(
                plane(0, 479.58, 273.17, 1.23, 7.86),
                plane(1, 119.50, null, 2.46, 7.64),      // no orientation
                plane(2, null, 93.15, 2.46, 7.64),       // no area
                plane(3, 42.0, 180.0, 30.0, 5.0)));

        assertEquals(2, b.roofSurfaces.size(), "only the two complete planes survive");
        assertEquals(479.58, b.roofSurfaces.get(0).area_m2, TOL);
        assertEquals(42.0, b.roofSurfaces.get(1).area_m2, TOL);
    }
}
