package energy.lux.server

import energy.lux.dto.ResultsData
import energy.lux.dto.ResultsScope
import energy.lux.dto.dtoJson
import energy.lux.engine.EnergyModel
import energy.lux.engine.GridNode
import energy.lux.engine.gridconnections.GridConnection
import energy.lux.engine.optionlists.OL_EnergyCarriers
import energy.lux.engine.optionlists.OL_GridNodeType
import energy.lux.service.testSessionService
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Status.Companion.OK
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Test

/**
 * What a station's results say lies below it: the stations at every level under it and the connections they
 * feed that are switched on. The map lights these up while the station is selected.
 */
class GridNodeDownstreamTest {

    private fun EnergyModel.node(id: String, type: OL_GridNodeType, parent: GridNode? = null): GridNode =
        add_pop_gridNodes().also {
            it.energyModel = this
            it.p_gridNodeID = id
            it.p_nodeType = type
            it.p_energyCarrier = OL_EnergyCarriers.ELECTRICITY
            it.p_parentNodeID = parent?.p_gridNodeID
            parent?.f_connectToChild(it)
        }

    private fun EnergyModel.connection(id: String, parent: GridNode, active: Boolean = true): GridConnection =
        add_pop_gridConnections().also {
            it.p_gridConnectionID = id
            it.v_isActive = active
            parent.f_connectToChild(it)
        }

    private fun scopeOf(em: EnergyModel, gridNodeId: String): ResultsScope.NodeScope {
        em.b_isInitialized = true
        val response = createHandler(testSessionService(em))(
            Request(GET, "/results-data?dataset=businesspark&scope=node&id=$gridNodeId"),
        )
        assertEquals(OK, response.status, response.bodyString())
        val results = dtoJson.decodeFromString(ResultsData.serializer(), response.bodyString())
        return assertInstanceOf(ResultsScope.NodeScope::class.java, results.scope)
    }

    @Test
    fun aStationNamesEverythingBelowIt() {
        val em = EnergyModel()
        val hv = em.node("HS", OL_GridNodeType.HVMV)
        val mv = em.node("MS", OL_GridNodeType.MVMV, hv)
        val lv1 = em.node("LS-1", OL_GridNodeType.MVLV, mv)
        val lv2 = em.node("LS-2", OL_GridNodeType.MVLV, mv)
        val lvlv = em.node("LSLS", OL_GridNodeType.LVLV, lv1)
        val elsewhere = em.node("LS-3", OL_GridNodeType.MVLV, hv)
        em.connection("GC-MS", mv)
        em.connection("GC-1", lv1)
        em.connection("GC-2", lv2)
        em.connection("GC-3", lvlv)
        em.connection("GC-ELSEWHERE", elsewhere)

        val scope = scopeOf(em, "MS")

        assertEquals(setOf("LS-1", "LS-2", "LSLS"), scope.downstreamGridNodeIds.toSet())
        assertEquals(setOf("GC-MS", "GC-1", "GC-2", "GC-3"), scope.downstreamGridConnectionIds.toSet())
    }

    @Test
    fun aSwitchedOffConnectionIsLeftOut() {
        val em = EnergyModel()
        val lv = em.node("LS", OL_GridNodeType.MVLV)
        em.connection("ON", lv)
        em.connection("OFF", lv, active = false)

        val scope = scopeOf(em, "LS")

        assertEquals(listOf<String>(), scope.downstreamGridNodeIds.toList())
        assertEquals(listOf("ON"), scope.downstreamGridConnectionIds.toList())
    }
}
