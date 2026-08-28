package energy.lux.server

import energy.lux.dto.Buildings3dResponse
import energy.lux.dto.dtoJson
import energy.lux.engine.EnergyModel
import energy.lux.engine.gis.GIS_Building
import energy.lux.engine.gis.GIS_Object
import energy.lux.engine.optionlists.OL_GISObjectType
import energy.lux.service.testSessionService
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Status.Companion.OK
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * `GET /buildings-3d` — the sibling route that serves LoD2.2 shells for the 3D view.
 *
 * Builds its model by hand rather than loading a dataset: what is under test is the WKT → DTO mapping and
 * the anchor rule, and a real dataset would cost minutes to prove the same two things. The parser itself has
 * its own test in the Loader.
 */
class Buildings3dEndpointTest {

    /** A shell of two surfaces — a flat ground ring and a flat roof 7 m up. */
    private val twoSurfaces =
        "MULTIPOLYGON Z (((4.63440535 51.77034760 0.00, 4.63467747 51.77041075 0.00, " +
            "4.63473352 51.77031809 0.00, 4.63440535 51.77034760 0.00)), " +
            "((4.63440535 51.77034760 7.00, 4.63467747 51.77041075 7.00, " +
            "4.63473352 51.77031809 7.00, 4.63440535 51.77034760 7.00)))"

    private fun modelWith(
        vararg buildings: Pair<String, String?>,
        regionAt: Pair<Double, Double>? = null,
        active: Boolean = true,
    ): EnergyModel {
        val em = EnergyModel()
        for ((id, wkt) in buildings) {
            val b: GIS_Building = em.add_pop_GIS_Buildings()
            b.p_id = id
            b.p_GISObjectType = OL_GISObjectType.BUILDING
            b.GISRegion_coords_3D = wkt
            // A building is drawn only while one of its connections is active, so every fixture needs one.
            val gc = em.add_pop_gridConnections()
            gc.v_isActive = active
            b.c_containedGridConnections.add(gc)
        }
        if (regionAt != null) {
            val r: GIS_Object = em.add_pop_GIS_Objects()
            r.p_id = "BU-TEST"
            r.p_GISObjectType = OL_GISObjectType.REGION
            r.p_latitude = regionAt.first
            r.p_longitude = regionAt.second
        }
        return em
    }

    private fun get(em: EnergyModel): Buildings3dResponse {
        val response = createHandler(testSessionService(em))(Request(GET, "/buildings-3d?dataset=businesspark"))
        assertEquals(OK, response.status)
        return dtoJson.decodeFromString(Buildings3dResponse.serializer(), response.bodyString())
    }

    @Test
    fun servesSurfacesAsLatLonHeightTriples() {
        val body = get(modelWith("PAND-1" to twoSurfaces, regionAt = 51.7673 to 4.6384))

        assertEquals(1, body.buildings.size)
        val building = body.buildings[0]
        assertEquals("PAND-1", building.id)
        assertEquals(2, building.surfaces.size, "both surfaces survive")

        val firstPoint = building.surfaces[0].outer[0]
        assertEquals(3, firstPoint.size, "inner list is a triple, not a pair")
        assertEquals(51.77034760, firstPoint[0], 1e-9, "lat")
        assertEquals(4.63440535, firstPoint[1], 1e-9, "lon")
        assertEquals(0.0, firstPoint[2], 1e-9, "height")

        assertEquals(7.0, building.surfaces[1].outer[0][2], 1e-9, "the roof surface keeps its height")
    }

    @Test
    fun holesTravelWithTheirSurface() {
        // The roof of pand 0505100000064601 really is one surface with four openings in it. Serving the
        // outline alone overstates that roof by 3.6 %, and roof area is what the PV calculation reads.
        val roofWithHole =
            "MULTIPOLYGON Z (((4.60 51.70 8, 4.62 51.70 8, 4.62 51.72 8, 4.60 51.70 8), " +
                "(4.605 51.705 8, 4.615 51.705 8, 4.615 51.715 8, 4.605 51.705 8)))"

        val body = get(modelWith("PAND-1" to roofWithHole, regionAt = 51.7 to 4.6))

        val surface = body.buildings[0].surfaces.single()
        assertEquals(1, surface.holes.size, "the opening survives as a hole, not as its own surface")
        assertEquals(4.605, surface.holes[0][0][1], 1e-9, "and carries the inner ring's coordinates")
        assertEquals(4.60, surface.outer[0][1], 1e-9, "while `outer` stays the outline")
    }

    @Test
    fun aSurfaceWithoutHolesSaysSoRatherThanOmittingTheField() {
        // Most surfaces have none. The field is always present and empty, so a reader never has to
        // distinguish "no holes" from "holes not served".
        val body = get(modelWith("PAND-1" to twoSurfaces, regionAt = 51.7 to 4.6))

        assertTrue(body.buildings[0].surfaces.all { it.holes.isEmpty() })
    }

    @Test
    fun aBuildingWithNoActiveConnectionIsNotDrawn() {
        // A scenario can pause a connection. Its building must leave the map with it — and come back when
        // the connection does, without the user touching the 2D/3D toggle.
        val body = get(modelWith("PAND-1" to twoSurfaces, regionAt = 51.7 to 4.6, active = false))

        assertTrue(body.buildings.isEmpty())
    }

    @Test
    fun aBuildingWithNoConnectionsAtAllIsNotDrawn() {
        // REMAINING_BUILDING entries carry geometry but no connections. Nothing ties them to the model.
        val em = EnergyModel()
        val b = em.add_pop_GIS_Buildings()
        b.p_id = "PAND-1"
        b.p_GISObjectType = OL_GISObjectType.REMAINING_BUILDING
        b.GISRegion_coords_3D = twoSurfaces
        val r = em.add_pop_GIS_Objects()
        r.p_GISObjectType = OL_GISObjectType.REGION
        r.p_latitude = 51.7
        r.p_longitude = 4.6

        assertTrue(get(em).buildings.isEmpty())
    }

    @Test
    fun oneActiveConnectionIsEnough() {
        // Buildings with several addresses are the norm; only one of them needs to still be switched on.
        val em = modelWith("PAND-1" to twoSurfaces, regionAt = 51.7 to 4.6, active = false)
        val extra = em.add_pop_gridConnections()
        extra.v_isActive = true
        em.pop_GIS_Buildings[0].c_containedGridConnections.add(extra)

        assertEquals(1, get(em).buildings.size)
    }

    @Test
    fun anchorIsTheRegionNeighbourhood() {
        val body = get(modelWith("PAND-1" to twoSurfaces, regionAt = 51.7673 to 4.6384))

        assertEquals(51.7673, body.anchorLat, 1e-9)
        assertEquals(4.6384, body.anchorLon, 1e-9)
    }

    @Test
    fun anchorFallsBackToTheGeometryWhenNoRegionIsLoaded() {
        // A project with no REGION row still has to render somewhere other than null island.
        val em = modelWith("PAND-1" to twoSurfaces)
        em.pop_GIS_Buildings[0].p_latitude = 51.5
        em.pop_GIS_Buildings[0].p_longitude = 4.5

        val body = get(em)

        assertEquals(51.5, body.anchorLat, 1e-9)
        assertEquals(4.5, body.anchorLon, 1e-9)
    }

    @Test
    fun buildingsWithoutGeometryAreOmitted() {
        // Most panden in a model have no 3D. Empty entries would be pure payload with nothing to draw.
        val body = get(modelWith("PAND-1" to twoSurfaces, "PAND-2" to null, "PAND-3" to "", regionAt = 51.7 to 4.6))

        assertEquals(1, body.buildings.size)
        assertEquals("PAND-1", body.buildings[0].id)
    }

    @Test
    fun oneMalformedBuildingDoesNotSinkTheResponse() {
        // Same rule the 2D path follows: an unparseable shape yields an honest nothing for that building
        // rather than a 500 that hides every other building in the model.
        val body = get(modelWith("BAD" to "MULTIPOLYGON Z (((nonsense)))", "PAND-1" to twoSurfaces, regionAt = 51.7 to 4.6))

        assertEquals(1, body.buildings.size)
        assertEquals("PAND-1", body.buildings[0].id)
    }

    @Test
    fun aPandHeldTwiceIsServedOnce() {
        // pop_GIS_Buildings really does hold the same pand twice when its addresses straddle the project's
        // company/remaining split — measured on businesspark: 151 entries, 149 distinct panden. Both copies
        // carry the same shell, so serving both draws it twice and the copies z-fight.
        val body = get(modelWith("PAND-1" to twoSurfaces, "PAND-1" to twoSurfaces, regionAt = 51.7 to 4.6))

        assertEquals(1, body.buildings.size)
    }

    @Test
    fun aPandWhoseFirstCopyHasNoGeometryStillGetsServed() {
        // Only one of the two copies may carry the WKT, and iteration order is not guaranteed to put it
        // first. Claiming the id on the empty copy would lose the building entirely.
        val body = get(modelWith("PAND-1" to null, "PAND-1" to twoSurfaces, regionAt = 51.7 to 4.6))

        assertEquals(1, body.buildings.size)
        assertEquals(2, body.buildings[0].surfaces.size)
    }

    @Test
    fun emptyModelStillAnswers() {
        val response = createHandler(testSessionService(EnergyModel()))(
            Request(GET, "/buildings-3d?dataset=businesspark"),
        )

        assertEquals(OK, response.status)
        assertTrue(response.bodyString().contains("buildings"))
        assertTrue(response.bodyString().contains("anchorLat"))
    }
}
