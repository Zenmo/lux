package energy.lux.dto

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/**
 * What the connection costs type works out where it is read, on made-up amounts: the year amount of each cost
 * part, the total, and the contracted capacity times its price.
 */
class ConnectionCostsTest {

    @Test
    fun theYearAmountOfAPartIsItsMonthsAddedUp() {
        val transport = ConnectionCostPartAmounts(ConnectionCostPart.TRANSPORT, arrayOf(25.0, 35.0), currentSituation_eur = 70.0)

        assertEquals(60.0, transport.amount.scenario_eur)
        assertEquals(70.0, transport.amount.currentSituation_eur)
        assertEquals(-10.0, transport.amount.change_eur)
        assertEquals(true, transport.amount.changeIsFavourable)
    }

    @Test
    fun theTotalAddsUpAllPartsAndTheirCurrentSituation() {
        val costs = ConnectionCosts(
            billing = ConnectionCostBilling.LARGE_CONNECTION,
            parts = arrayOf(
                ConnectionCostPartAmounts(ConnectionCostPart.PHYSICAL_CONNECTION, arrayOf(10.0, 10.0), 20.0),
                ConnectionCostPartAmounts(ConnectionCostPart.TRANSPORT, arrayOf(25.0, 35.0), 50.0),
            ),
        )
        assertEquals(80.0, costs.total.scenario_eur)
        assertEquals(70.0, costs.total.currentSituation_eur)
        assertEquals(false, costs.total.changeIsFavourable)

        val partlyCompared = ConnectionCosts(
            billing = ConnectionCostBilling.LARGE_CONNECTION,
            parts = arrayOf(
                ConnectionCostPartAmounts(ConnectionCostPart.PHYSICAL_CONNECTION, arrayOf(10.0), 20.0),
                ConnectionCostPartAmounts(ConnectionCostPart.TRANSPORT, arrayOf(25.0), null),
            ),
        )
        assertNull(partlyCompared.total.currentSituation_eur)
    }

    @Test
    fun theContractedCapacityTimesItsPriceIsWorkedOut() {
        assertEquals(1500.0, ConnectionCostBasis(contractedCapacity_kW = 100.0, contractPrice_eurpkWpyr = 15.0).contractCapacityAmount_eurpyr)
        assertNull(ConnectionCostBasis(physicalCapacity_kW = 17.0).contractCapacityAmount_eurpyr)
    }
}
