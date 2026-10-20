package energy.lux.server

import energy.lux.dto.AssetDataResponse
import energy.lux.dto.BuildingAssetData
import energy.lux.dto.BuildingType
import energy.lux.dto.EnergyLabel
import energy.lux.dto.ParkingSpaceType
import energy.lux.dto.dtoJson
import energy.lux.engine.EnergyModel
import energy.lux.engine.GridNode
import energy.lux.engine.gridconnections.GCHouse
import energy.lux.engine.gridconnections.GCUtility
import energy.lux.engine.gridconnections.GridConnection
import energy.lux.engine.optionlists.OL_GISObjectType
import energy.lux.engine.optionlists.OL_GridConnectionEnergyLabel
import energy.lux.engine.optionlists.OL_GridNodeType
import energy.lux.service.testSessionService
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Status.Companion.OK
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/**
 * What `GET /asset-data` tells the map layers about a building: its type, worst energy label, oldest build
 * year, parking kind and grid loop. The server works these out, so the map only picks a colour.
 */
class AssetDataMapLayersTest {

    // Switched on, but left out of the model's list of active connections: houses there get sliders, which
    // need the area's data this test has no use for. The building rules only look inside the building.
    private fun <T : GridConnection> active(connection: T): T =
        connection.also { it.v_isActive = true }

    private fun EnergyModel.building(vararg connections: GridConnection): BuildingAssetData {
        val building = add_pop_GIS_Buildings()
        building.p_id = "PAND-1"
        building.p_GISObjectType = OL_GISObjectType.BUILDING
        connections.forEach { building.c_containedGridConnections.add(it) }
        return get(this).buildings.single()
    }

    private fun get(em: EnergyModel): AssetDataResponse {
        val response = createHandler(testSessionService(em))(Request(GET, "/asset-data?dataset=businesspark"))
        assertEquals(OK, response.status)
        return dtoJson.decodeFromString(AssetDataResponse.serializer(), response.bodyString())
    }

    private fun EnergyModel.labelled(label: OL_GridConnectionEnergyLabel): GridConnection =
        active(add_pop_gridConnections()).also { it.p_energyLabel = label }

    private fun EnergyModel.builtIn(year: Int): GridConnection =
        active(add_pop_gridConnections()).also { it.p_buildYear = year }

    private fun house(driveway: Boolean): GridConnection =
        active(GCHouse()).also { it.p_eigenOprit = driveway }

    private fun EnergyModel.company(detailed: Boolean): GridConnection =
        active(GCUtility()).also {
            it.p_owner = add_pop_connectionOwners().also { owner -> owner.p_detailedCompany = detailed }
        }

    private fun EnergyModel.node(id: String, type: OL_GridNodeType, parentId: String? = null): GridNode =
        add_pop_gridNodes().also {
            it.p_gridNodeID = id
            it.p_nodeType = type
            it.p_parentNodeID = parentId
        }

    @Test
    fun theWorstKnownLabelWins() {
        val em = EnergyModel()
        val building = em.building(
            em.labelled(OL_GridConnectionEnergyLabel.B),
            em.labelled(OL_GridConnectionEnergyLabel.E),
            em.labelled(OL_GridConnectionEnergyLabel.NONE),
        )

        assertEquals(EnergyLabel.E, building.energyLabel)
    }

    @Test
    fun aSwitchedOffConnectionDoesNotCount() {
        val em = EnergyModel()
        val switchedOff = em.add_pop_gridConnections().also {
            it.v_isActive = false
            it.p_energyLabel = OL_GridConnectionEnergyLabel.G
        }
        val building = em.building(em.labelled(OL_GridConnectionEnergyLabel.C), switchedOff)

        assertEquals(EnergyLabel.C, building.energyLabel)
    }

    @Test
    fun aBuildingWithoutAKnownLabelHasNone() {
        val em = EnergyModel()
        val building = em.building(em.labelled(OL_GridConnectionEnergyLabel.UNKNOWN))

        assertNull(building.energyLabel)
    }

    @Test
    fun theOldestBuildYearWins() {
        val em = EnergyModel()
        val building = em.building(em.builtIn(1970), em.builtIn(1950), em.builtIn(0))

        assertEquals(1950, building.buildYear)
    }

    @Test
    fun oneHouseWithoutADrivewayMakesTheBuildingPublicParking() {
        val em = EnergyModel()

        assertEquals(ParkingSpaceType.PUBLIC, em.building(house(true), house(false)).parkingSpaceType)
    }

    @Test
    fun housesThatAllHaveADrivewayArePrivateParking() {
        val em = EnergyModel()

        assertEquals(ParkingSpaceType.PRIVATE, em.building(house(true), house(true)).parkingSpaceType)
    }

    @Test
    fun aBuildingWithoutHousesHasNoParkingKind() {
        val em = EnergyModel()

        assertNull(em.building(em.company(false)).parkingSpaceType)
    }

    @Test
    fun aHouseAndACompanyMakeAMixedBuilding() {
        val em = EnergyModel()

        assertEquals(BuildingType.MIXED, em.building(house(true), em.company(false)).buildingType)
    }

    @Test
    fun oneSurveyedCompanyMakesADetailedCompany() {
        val em = EnergyModel()

        assertEquals(
            BuildingType.DETAILED_COMPANY,
            em.building(em.company(false), em.company(true), em.company(false)).buildingType,
        )
    }

    @Test
    fun everythingUnderARingGetsThatRing() {
        val em = EnergyModel()
        em.node("HS", OL_GridNodeType.HVMV)
        em.node("RING-1", OL_GridNodeType.SUBMV, parentId = "HS")
        val transformer = em.node("T-1", OL_GridNodeType.MVLV, parentId = "RING-1")
        val connection = active(em.add_pop_gridConnections()).also {
            it.p_gridConnectionID = "GC-1"
            it.p_parentNodeElectric = transformer
            em.c_gridConnections.add(it)
        }

        val building = em.building(connection)
        val body = get(em)

        assertEquals("RING-1", building.gridLoopId)
        assertEquals("RING-1", body.gridConnections.single { it.id == "GC-1" }.gridLoopId)
        assertEquals("RING-1", body.gridNodes.single { it.id == "T-1" }.gridLoopId)
        assertEquals("RING-1", body.gridNodes.single { it.id == "RING-1" }.gridLoopId)
        assertNull(body.gridNodes.single { it.id == "HS" }.gridLoopId)
    }
}
