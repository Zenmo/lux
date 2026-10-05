package energy.lux.service

import energy.lux.engine.EnergyModel
import energy.lux.engine.gridconnections.GridConnection
import energy.lux.engine.optionlists.OL_GISObjectType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/**
 * `GET /geo` and the installed PV the "PV opwek" map layer colours by (issue #337).
 *
 * The layer shows how much PV stands on a building, not how much it generated in a year. The number comes from
 * the model as it is now, so the map can show it before a year has been simulated.
 */
class GeoInstalledPvTest {

    private val ring = "Polygon ((4.7030 52.5128, 4.7033 52.5128, 4.7033 52.5130, 4.7030 52.5130, 4.7030 52.5128))"

    private fun EnergyModel.addConnection(id: String, installedPV_kW: Double, active: Boolean = true): GridConnection =
        add_pop_gridConnections().also {
            it.p_gridConnectionID = id
            it.v_isActive = active
            it.p_latitude = 52.5128
            it.p_longitude = 4.7030
            it.v_liveAssetsMetaData.totalInstalledPVPower_kW = installedPV_kW
            if (active) c_gridConnections.add(it)
        }

    @Test
    fun aBuildingCarriesThePvOfItsActiveConnections() {
        val em = EnergyModel()
        val building = em.add_pop_GIS_Buildings()
        building.p_id = "PAND-1"
        building.p_GISObjectType = OL_GISObjectType.BUILDING
        building.c_containedGridConnections.add(em.addConnection("GC-1", 6.0))
        building.c_containedGridConnections.add(em.addConnection("GC-2", 4.5))
        building.c_containedGridConnections.add(em.addConnection("GC-OFF", 30.0, active = false))

        val geo = testSession(em).getGeo()

        assertEquals(1, geo.buildings.size)
        assertEquals(10.5, geo.buildings[0].installedPVPower_kW, 1e-9)
    }

    @Test
    fun aBuildingWithoutPvCarriesZero() {
        val em = EnergyModel()
        val building = em.add_pop_GIS_Buildings()
        building.p_id = "PAND-1"
        building.p_GISObjectType = OL_GISObjectType.BUILDING
        building.c_containedGridConnections.add(em.addConnection("GC-1", 0.0))

        val geo = testSession(em).getGeo()

        assertEquals(0.0, geo.buildings[0].installedPVPower_kW, 1e-9)
    }

    @Test
    fun aSolarFarmCarriesItsOwnPv() {
        val em = EnergyModel()
        val solarFarm = em.addConnection("SF-1", 5000.0)
        solarFarm.c_connectedGISObjects.add(
            em.add_pop_GIS_Objects().also {
                it.p_id = "SF-1-area"
                it.p_GISObjectType = OL_GISObjectType.SOLARFARM
                it.p_GISRegion_coords = ring
            },
        )

        val geo = testSession(em).getGeo()

        val served = geo.connections.single { it.id == "SF-1" }
        assertEquals("SOLARFARM", served.gisType)
        assertEquals(5000.0, served.installedPVPower_kW!!, 1e-9)
    }

    @Test
    fun aConnectionWithoutAShapeOfItsOwnCarriesNoPv() {
        // A connection inside a building is drawn as that building, and the building carries the total.
        val em = EnergyModel()
        em.addConnection("GC-1", 6.0)

        val geo = testSession(em).getGeo()

        assertNull(geo.connections.single { it.id == "GC-1" }.installedPVPower_kW)
    }
}
