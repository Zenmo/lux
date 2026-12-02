package energy.lux.service

import energy.lux.engine.EnergyModel
import energy.lux.engine.dataclasses.J_Address
import energy.lux.engine.gridconnections.GCUtility
import energy.lux.mapper.ResultsBuilder
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * A connection is shown by a name, not by its id. The engine decides the name; this checks that the row the
 * interface reads carries it, and the map too.
 */
class ConnectionNameTest {

    @Test
    fun theConnectionRowCarriesTheNameTheEngineGivesIt() {
        val company = GCUtility().apply {
            p_gridConnectionID = "addressuid.0505010000050472"
            p_address = J_Address("Rijksstraatweg", 52, null, null, "3316EH", "Dordrecht")
        }

        val row = ResultsBuilder().gridConnectionSummary(company)

        assertEquals("addressuid.0505010000050472", row.id)
        assertEquals("Rijksstraatweg 52", row.name)
    }

    // The map is read again after every change, so it knows a connection before the year has been run for it.
    @Test
    fun theMapCarriesTheSameName() {
        val energyModel = EnergyModel()
        val company = GCUtility().apply {
            p_gridConnectionID = "addressuid.0505010000050472"
            p_address = J_Address("Rijksstraatweg", 52, null, null, "3316EH", "Dordrecht")
            p_latitude = 51.7953
            p_longitude = 4.6781
        }
        // The map lists a connection through its map object, here its building.
        company.c_connectedGISObjects.add(energyModel.add_pop_GIS_Buildings())
        energyModel.c_gridConnections.add(company)

        val onTheMap = testSession(energyModel).getGeo().connections.single()

        assertEquals("addressuid.0505010000050472", onTheMap.id)
        assertEquals("Rijksstraatweg 52", onTheMap.name)
    }
}
