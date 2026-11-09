package energy.lux.service

import energy.lux.engine.EnergyModel
import energy.lux.engine.gridconnections.GCHouse
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType
import energy.lux.uiservices.engineinterfaces.heat.HeatNetworkUtil
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The heat network boxes when there are no homes to act on: they read "off", and ticking them does not add a heat
 * network to the model.
 *
 * What the boxes do to real homes is checked against the residential demo in `demo/backend`'s
 * `HouseholdHeatNetworkTest`.
 */
class HeatNetworkUtilTest {

    private val noHomes = emptyList<GCHouse>()

    @Test
    fun withoutHomesTheBoxesReadOff() {
        assertEquals(0.0, HeatNetworkUtil.heatNetworkActive(noHomes, OL_GridConnectionHeatingType.DISTRICTHEAT))
        assertEquals(0.0, HeatNetworkUtil.heatNetworkActive(noHomes, OL_GridConnectionHeatingType.LT_DISTRICTHEAT))
    }

    @Test
    fun withoutHomesTickingAddsNoHeatNetwork() {
        val em = EnergyModel()
        HeatNetworkUtil.setHeatNetwork(em, noHomes, OL_GridConnectionHeatingType.DISTRICTHEAT, true)
        HeatNetworkUtil.setHeatNetwork(em, noHomes, OL_GridConnectionHeatingType.LT_DISTRICTHEAT, true)
        assertTrue(em.pop_gridNodes.isEmpty())
    }
}
