package energy.lux.service

import energy.lux.engine.EnergyModel
import energy.lux.engine.gis.GIS_Object
import energy.lux.engine.optionlists.OL_GISObjectType
import energy.lux.engine.optionlists.OL_ParkingSpaceType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * `GET /geo` and the parking spaces the Parkeertype overlay paints (issue #129).
 *
 * The overlay colours a parking polygon by its own `OL_ParkingSpaceType`, so the type has to survive the trip
 * from the loader to the browser. The AnyLogic original is exactly where it did not: its loader switched on
 * the type and stored two `java.awt.Color`s, after which PRIVATE, DISABLED and KISS_AND_RIDE were one colour
 * and no longer told apart. These tests pin the three properties that stops it happening again — the type is
 * served, every enum value survives distinctly, and a space without a type is served as null rather than
 * silently becoming a class.
 */
class GeoParkingSpacesTest {

    private fun EnergyModel.addParking(
        id: String,
        type: OL_ParkingSpaceType?,
        wkt: String = "Polygon ((4.7030 52.5128, 4.7033 52.5128, 4.7033 52.5130, 4.7030 52.5130, 4.7030 52.5128))",
    ): GIS_Object = add_pop_GIS_Objects().also {
        it.p_id = id
        it.p_GISObjectType = OL_GISObjectType.PARKING
        it.p_parkingSpaceType = type
        it.p_GISRegion_coords = wkt
        it.p_latitude = 52.5128
        it.p_longitude = 4.7030
        it.p_annotation = "Parkeerplek: $type"
    }

    @Test
    fun aParkingSpaceTravelsWithItsTypeAndItsRing() {
        val em = EnergyModel()
        em.addParking("P1", OL_ParkingSpaceType.ELECTRIC)

        val geo = testSession(em).getGeo()

        assertEquals(1, geo.parkingSpaces.size)
        val space = geo.parkingSpaces[0]
        assertEquals("P1", space.id)
        assertEquals("ELECTRIC", space.type)
        // The ring is [lat, lon] pairs, the same wire shape the buildings and regions use.
        assertEquals(5, space.polygon?.size)
        assertEquals(listOf(52.5128, 4.7030), space.polygon?.first())
    }

    @Test
    fun allFiveTypesStayDistinct() {
        val em = EnergyModel()
        for (type in OL_ParkingSpaceType.entries) em.addParking("P-$type", type)

        val geo = testSession(em).getGeo()

        // Five rows, five different type strings — the property the original lost by storing colours.
        assertEquals(OL_ParkingSpaceType.entries.map { it.name }, geo.parkingSpaces.map { it.type })
    }

    @Test
    fun aSpaceWithoutATypeIsServedAsNullNotAsAClass() {
        val em = EnergyModel()
        em.addParking("P-untyped", null)

        val geo = testSession(em).getGeo()

        assertEquals(1, geo.parkingSpaces.size)
        assertNull(geo.parkingSpaces[0].type)
    }

    @Test
    fun aSpaceWithoutAUsableRingIsDropped() {
        val em = EnergyModel()
        em.addParking("P-good", OL_ParkingSpaceType.PUBLIC)
        em.addParking("P-blank", OL_ParkingSpaceType.PUBLIC, wkt = "")

        val geo = testSession(em).getGeo()

        assertEquals(listOf("P-good"), geo.parkingSpaces.map { it.id })
    }

    @Test
    fun otherGisObjectsAreNotParkingSpaces() {
        val em = EnergyModel()
        em.add_pop_GIS_Objects().also {
            it.p_id = "N1"
            it.p_GISObjectType = OL_GISObjectType.NEIGHBOURHOOD
            it.p_GISRegion_coords = "Polygon ((4.70 52.51, 4.71 52.51, 4.71 52.52, 4.70 52.52, 4.70 52.51))"
        }

        val geo = testSession(em).getGeo()

        assertTrue(geo.parkingSpaces.isEmpty())
    }
}
