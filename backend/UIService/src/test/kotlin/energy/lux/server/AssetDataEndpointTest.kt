package energy.lux.server

import energy.lux.dto.AssetDataResponse
import energy.lux.dto.dtoJson
import energy.lux.engine.EnergyModel
import energy.lux.engine.I_AssetOwner
import energy.lux.engine.J_ProfilePointer
import energy.lux.engine.dataclasses.J_TimeParameters
import energy.lux.engine.energyassets.J_EA
import energy.lux.engine.energyassets.J_EAProduction
import energy.lux.engine.gridconnections.GridConnection
import energy.lux.engine.optionlists.OL_EnergyAssetType
import energy.lux.engine.optionlists.OL_EnergyCarriers
import energy.lux.engine.optionlists.OL_GISObjectType
import energy.lux.engine.optionlists.OL_GridNodeProfileLoaderType
import energy.lux.engine.optionlists.OL_ProfileUnits
import energy.lux.service.testSessionService
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Status.Companion.OK
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * `GET /asset-data` and the installed PV the "PV opwek" map layer colours by (issue #337).
 *
 * The layer shows how much PV stands on a building, not how much it generated in a year. The number comes from
 * the model as it is now, so the map can show it before a year has been simulated.
 */
class AssetDataEndpointTest {

    /** Lets a PV asset be made without the connection wiring it into the model, which needs a full setup. */
    private val noOwner = object : I_AssetOwner {
        override fun f_connectToJ_EA(ea: J_EA, timeParameters: J_TimeParameters?) {}
        override fun f_removeTheJ_EA(ea: J_EA) {}
        override fun f_isActive() = true
    }

    private fun GridConnection.placePV(capacity_kW: Double) {
        val profile = J_ProfilePointer(null, null, 0.25, 0.0, OL_ProfileUnits.NORMALIZEDPOWER)
        c_productionAssets.add(
            J_EAProduction(noOwner, OL_EnergyAssetType.PHOTOVOLTAIC, null, OL_EnergyCarriers.ELECTRICITY, capacity_kW, null, profile)
        )
    }

    private fun EnergyModel.addConnection(id: String, installedPV_kW: Double, active: Boolean = true): GridConnection =
        add_pop_gridConnections().also {
            it.p_gridConnectionID = id
            it.v_isActive = active
            if (installedPV_kW > 0) it.placePV(installedPV_kW)
            if (active) c_gridConnections.add(it)
        }

    private fun EnergyModel.underGridNode(connection: GridConnection, profileType: OL_GridNodeProfileLoaderType) {
        connection.p_parentNodeElectric = add_pop_gridNodes().also { it.p_profileType = profileType }
    }

    private fun EnergyModel.addBuilding(id: String, vararg connections: GridConnection) {
        val building = add_pop_GIS_Buildings()
        building.p_id = id
        building.p_GISObjectType = OL_GISObjectType.BUILDING
        connections.forEach { building.c_containedGridConnections.add(it) }
    }

    private fun get(em: EnergyModel): AssetDataResponse {
        val response = createHandler(testSessionService(em))(Request(GET, "/asset-data?dataset=businesspark"))
        assertEquals(OK, response.status)
        return dtoJson.decodeFromString(AssetDataResponse.serializer(), response.bodyString())
    }

    @Test
    fun aBuildingCarriesThePvOfItsActiveConnections() {
        val em = EnergyModel()
        em.addBuilding(
            "PAND-1",
            em.addConnection("GC-1", 6.0),
            em.addConnection("GC-2", 4.5),
            em.addConnection("GC-OFF", 30.0, active = false),
        )

        val body = get(em)

        assertEquals(1, body.buildings.size)
        assertEquals("PAND-1", body.buildings[0].id)
        assertEquals(10.5, body.buildings[0].installedPVPower_kW, 1e-9)
    }

    @Test
    fun aBuildingWithoutPvCarriesZero() {
        val em = EnergyModel()
        em.addBuilding("PAND-1", em.addConnection("GC-1", 0.0))

        val body = get(em)

        assertEquals(0.0, body.buildings[0].installedPVPower_kW, 1e-9)
    }

    @Test
    fun aBuildingWithNoActiveConnectionIsNotListed() {
        // The same rule `/geo` applies, so the two routes cannot disagree about which buildings exist.
        val em = EnergyModel()
        em.addBuilding("PAND-1", em.addConnection("GC-OFF", 30.0, active = false))

        val body = get(em)

        assertTrue(body.buildings.isEmpty())
    }

    @Test
    fun aConnectionCarriesItsOwnPv() {
        // A solar farm is no building: the map draws it by its own shape and colours it by its own PV.
        val em = EnergyModel()
        em.addConnection("SF-1", 5000.0)

        val body = get(em)

        assertEquals(5000.0, body.gridConnections.single { it.id == "SF-1" }.installedPVPower_kW, 1e-9)
    }

    @Test
    fun panelsInsideAMeasuredLoadAreCarriedToo() {
        // The measured load of the grid node already holds what these panels produce, so the model places no
        // PV on the connection. The map still has to show that the roof has panels.
        val em = EnergyModel()
        val netLoad = em.addConnection("GC-1", 0.0)
        netLoad.v_scenarioMetaData.initialPV_kW = 4.0
        em.underGridNode(netLoad, OL_GridNodeProfileLoaderType.NET_LOAD_ON_VIRTUAL_GC)
        val includePv = em.addConnection("GC-2", 0.0)
        includePv.v_scenarioMetaData.initialPV_kW = 2.5
        em.underGridNode(includePv, OL_GridNodeProfileLoaderType.PREPROCESSED_LOAD_ON_VIRTUAL_GC)
        em.addBuilding("PAND-1", netLoad, includePv)

        val body = get(em)

        assertEquals(6.5, body.buildings[0].installedPVPower_kW, 1e-9)
        assertEquals(4.0, body.gridConnections.single { it.id == "GC-1" }.installedPVPower_kW, 1e-9)
    }

    @Test
    fun placedPvComesOnTopOfThePanelsInsideAMeasuredLoad() {
        // PV placed later, by a slider for instance, is not in the measured load.
        val em = EnergyModel()
        val connection = em.addConnection("GC-1", 3.0)
        connection.v_scenarioMetaData.initialPV_kW = 4.0
        em.underGridNode(connection, OL_GridNodeProfileLoaderType.NET_LOAD_ON_VIRTUAL_GC)
        em.addBuilding("PAND-1", connection)

        val body = get(em)

        assertEquals(7.0, body.buildings[0].installedPVPower_kW, 1e-9)
    }

    @Test
    fun panelsOnlyInTheDataDoNotCountWithoutAMeasuredLoad() {
        // Without a measured load the model places the panels itself. With none placed, they have been taken away.
        val em = EnergyModel()
        val noProfile = em.addConnection("GC-1", 0.0)
        em.underGridNode(noProfile, OL_GridNodeProfileLoaderType.NO_PROFILE)
        val excludePv = em.addConnection("GC-2", 0.0)
        em.underGridNode(excludePv, OL_GridNodeProfileLoaderType.PREPROCESSED_LOAD_DISTRIBUTED_OVER_GCS)
        val withoutGridNode = em.addConnection("GC-3", 0.0)
        listOf(noProfile, excludePv, withoutGridNode).forEach { it.v_scenarioMetaData.initialPV_kW = 4.0 }
        em.addBuilding("PAND-1", noProfile, excludePv, withoutGridNode)

        val body = get(em)

        assertEquals(0.0, body.buildings[0].installedPVPower_kW, 1e-9)
    }

    @Test
    fun aConnectionThatIsSwitchedOffIsNotListed() {
        val em = EnergyModel()
        em.addConnection("GC-1", 6.0)
        em.addConnection("GC-OFF", 30.0, active = false)

        val body = get(em)

        assertEquals(listOf("GC-1"), body.gridConnections.map { it.id })
    }
}
