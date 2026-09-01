package energy.lux.loader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * {@link GISBuilder#f_createGISObject3DTokens} — the 3D sibling of the verbatim 2D parser.
 *
 * <p>The lat/lon swap is what most of this file is about. WKT writes {@code lon lat z} and the rest of the
 * codebase is lat-first, so every point is reordered on the way in. The 2D parser does the same swap within
 * PAIRS; getting the triple version wrong (or reusing the pair loop) produces geometry that is mirrored and
 * at nonsense heights, so it is asserted on real coordinates where lat and lon are far enough apart to tell.
 */
public class GISBuilder3DTokensTest {

    private static final double TOL = 1e-9;

    /** One square surface at 6 m, from the businesspark data's own corner of the world. */
    private static final String ONE_SURFACE =
            "MULTIPOLYGON Z (((4.63440535 51.77034760 6.00, 4.63467747 51.77041075 6.00, "
                    + "4.63473352 51.77031809 6.00, 4.63440535 51.77034760 6.00)))";

    @Test
    void parsesPointsAsLatLonHeight() {
        List<List<double[]>> surfaces = GISBuilder.f_createGISObject3DTokens(ONE_SURFACE);

        assertEquals(1, surfaces.size());
        double[] s = surfaces.get(0).get(0);
        assertEquals(12, s.length, "4 points x 3 components");

        // Lat first, lon second — the reverse of how WKT wrote them.
        assertEquals(51.77034760, s[0], TOL, "lat");
        assertEquals(4.63440535, s[1], TOL, "lon");
        assertEquals(6.00, s[2], TOL, "height");

        assertEquals(51.77041075, s[3], TOL);
        assertEquals(4.63467747, s[4], TOL);
    }

    @Test
    void latitudeIsNeverMistakenForLongitude() {
        // The failure this guards against is silent: swapped output is still well-formed, just mirrored.
        // In the Netherlands lat is ~52 and lon is ~4, so a swap is unmistakable numerically.
        for (List<double[]> surf : GISBuilder.f_createGISObject3DTokens(ONE_SURFACE)) {
            double[] surface = surf.get(0);
            for (int i = 0; i < surface.length; i += 3) {
                assertTrue(surface[i] > 50 && surface[i] < 54, "component 0 should be a NL latitude");
                assertTrue(surface[i + 1] > 3 && surface[i + 1] < 8, "component 1 should be a NL longitude");
            }
        }
    }

    @Test
    void keepsEverySurfaceOfAMultipolygon() {
        String threeSurfaces =
                "MULTIPOLYGON Z (((4.60 51.70 0, 4.61 51.70 0, 4.61 51.71 0, 4.60 51.70 0)), "
                        + "((4.60 51.70 0, 4.61 51.70 0, 4.61 51.70 5, 4.60 51.70 0)), "
                        + "((4.60 51.70 5, 4.61 51.70 5, 4.61 51.71 5, 4.60 51.70 5)))";

        List<List<double[]>> surfaces = GISBuilder.f_createGISObject3DTokens(threeSurfaces);

        assertEquals(3, surfaces.size(), "a shell is many surfaces; none may be collapsed away");
        assertEquals(0.0, surfaces.get(0).get(0)[2], TOL);
        assertEquals(5.0, surfaces.get(2).get(0)[2], TOL);
    }

    @Test
    void keepsHolesAsFurtherRingsOfTheSameSurface() {
        // Real LoD2.2 roofs have openings, and they carry area — 3DBAG gives one measured roof an outline
        // of 1660.6 m2 with four holes worth 57.6 m2. Dropping them (which this parser used to do, copying
        // the 2D function) overstates that roof by 3.6 %, straight onto the area PV reads.
        String withHole =
                "MULTIPOLYGON Z (((4.60 51.70 3, 4.62 51.70 3, 4.62 51.72 3, 4.60 51.70 3), "
                        + "(4.605 51.705 3, 4.615 51.705 3, 4.615 51.715 3, 4.605 51.705 3)))";

        List<List<double[]>> surfaces = GISBuilder.f_createGISObject3DTokens(withHole);

        assertEquals(1, surfaces.size(), "a hole is a ring OF a surface, never a surface of its own");
        assertEquals(2, surfaces.get(0).size(), "outline plus one hole");
        assertEquals(4.60, surfaces.get(0).get(0)[1], TOL, "ring 0 is the outline");
        assertEquals(4.605, surfaces.get(0).get(1)[1], TOL, "ring 1 is the hole");
    }

    @Test
    void holesAndSurfacesDoNotBleedBetweenPolygons() {
        // The parser tracks nesting depth, so a hole belonging to the first polygon must not be attributed
        // to the second. Two polygons, one hole, and only the first may own it.
        String twoWithOneHole =
                "MULTIPOLYGON Z (((4.60 51.70 3, 4.62 51.70 3, 4.62 51.72 3, 4.60 51.70 3), "
                        + "(4.605 51.705 3, 4.615 51.705 3, 4.615 51.715 3, 4.605 51.705 3)), "
                        + "((4.70 51.80 9, 4.72 51.80 9, 4.72 51.82 9, 4.70 51.80 9)))";

        List<List<double[]>> surfaces = GISBuilder.f_createGISObject3DTokens(twoWithOneHole);

        assertEquals(2, surfaces.size());
        assertEquals(2, surfaces.get(0).size(), "the first surface keeps its hole");
        assertEquals(1, surfaces.get(1).size(), "the second surface has none");
        assertEquals(9.0, surfaces.get(1).get(0)[2], TOL, "and is the one at 9 m");
    }

    @Test
    void aDegenerateHoleIsDroppedWithoutLosingItsSurface() {
        // A hole too small to bound anything is simply absent; the roof it was in still renders.
        String badHole =
                "MULTIPOLYGON Z (((4.60 51.70 3, 4.62 51.70 3, 4.62 51.72 3, 4.60 51.70 3), "
                        + "(4.605 51.705 3, 4.615 51.705 3)))";

        List<List<double[]>> surfaces = GISBuilder.f_createGISObject3DTokens(badHole);

        assertEquals(1, surfaces.size());
        assertEquals(1, surfaces.get(0).size(), "outline survives, the unusable hole does not");
    }

    @Test
    void acceptsASinglePolygonToo() {
        // Coordinates sit one paren shallower than in a MULTIPOLYGON.
        List<List<double[]>> surfaces = GISBuilder.f_createGISObject3DTokens(
                "POLYGON Z ((4.60 51.70 2, 4.61 51.70 2, 4.61 51.71 2, 4.60 51.70 2))");

        assertEquals(1, surfaces.size());
        assertEquals(51.70, surfaces.get(0).get(0)[0], TOL);
        assertEquals(2.0, surfaces.get(0).get(0)[2], TOL);
    }

    @Test
    void blankInputIsEmptyNotAnError() {
        // A building with no 3D geometry is normal — most panden in a model will not have one.
        assertEquals(0, GISBuilder.f_createGISObject3DTokens(null).size());
        assertEquals(0, GISBuilder.f_createGISObject3DTokens("").size());
        assertEquals(0, GISBuilder.f_createGISObject3DTokens("   ").size());
    }

    @Test
    void degenerateSurfacesAreSkipped() {
        // Two points cannot bound a surface. Skipped rather than emitted as an unrenderable sliver.
        List<List<double[]>> surfaces = GISBuilder.f_createGISObject3DTokens(
                "MULTIPOLYGON Z (((4.60 51.70 0, 4.61 51.70 0)), "
                        + "((4.60 51.70 0, 4.61 51.70 0, 4.61 51.71 0, 4.60 51.70 0)))");

        assertEquals(1, surfaces.size());
    }

    @Test
    void twoDimensionalInputIsRejected() {
        // A 2D string in the 3D column is bad data. Defaulting the height to 0 would flatten the building
        // silently; failing loudly points at the row that is wrong.
        RuntimeException e = assertThrows(RuntimeException.class, () ->
                GISBuilder.f_createGISObject3DTokens(
                        "MULTIPOLYGON Z (((4.60 51.70, 4.61 51.70, 4.61 51.71, 4.60 51.70)))"));
        assertTrue(e.getMessage().contains("3D coordinate"), e.getMessage());
    }

    @Test
    void nonPolygonInputIsRejected() {
        assertThrows(RuntimeException.class, () ->
                GISBuilder.f_createGISObject3DTokens("LINESTRING Z (4.60 51.70 0, 4.61 51.70 0)"));
    }
}
