package energy.lux.dto

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/**
 * The total costs chart, which the cost block works out from the other three charts, on made-up amounts.
 */
class TotalCostsTest {

    private val solarPanels = arrayOf(CapexOpexAssetType.PHOTOVOLTAIC)

    private fun costs(compared: Boolean, withConnection: Boolean = true) = Costs(
        currentSituation = if (compared) CurrentSituation.COMPARED else CurrentSituation.NOT_KEPT,
        energy = EnergyCosts(
            vat_fr = 0.21,
            carriers = arrayOf(
                EnergyCostCarrier(
                    "ELECTRICITY",
                    EnergyCostAmounts(arrayOf(600.0), arrayOf(100.0), 700.0.takeIf { compared }, 50.0.takeIf { compared }),
                ),
            ),
        ),
        capexOpex = CapexOpex(
            arrayOf(
                CapexOpexAsset(
                    asset = CapexOpexAssetType.PHOTOVOLTAIC,
                    count = 4.0,
                    lifetime_yr = 25.0,
                    investment_eur = 5_000.0,
                    opexPerYear_eurpyr = 40.0,
                    currentSituationInvestment_eur = 2_500.0.takeIf { compared },
                    currentSituationOpexPerYear_eurpyr = 20.0.takeIf { compared },
                ),
            ),
            savingOnEnergyAndConnection_eurpyr = 150.0.takeIf { compared },
        ),
        connection = if (withConnection) {
            ConnectionCosts(
                billing = ConnectionCostBilling.LARGE_CONNECTION,
                parts = arrayOf(ConnectionCostPartAmounts(ConnectionCostPart.TRANSPORT, arrayOf(300.0), 320.0.takeIf { compared })),
            )
        } else {
            null
        },
    )

    @Test
    fun theTotalIsEnergyWithoutBtwConnectionAndTheTickedAssets() {
        val total = costs(compared = true).total(solarPanels)!!

        // Energy without btw, net of what is fed back in.
        assertEquals(500.0, total.parts[0].amount.scenario_eur)
        assertEquals(650.0, total.parts[0].amount.currentSituation_eur)
        assertEquals(300.0, total.parts[1].amount.scenario_eur)
        // The investment spread over the lifetime, plus the running costs.
        assertEquals(5_000.0 / 25.0 + 40.0, total.parts[2].amount.scenario_eur)
        assertEquals(2_500.0 / 25.0 + 20.0, total.parts[2].amount.currentSituation_eur)
        assertEquals(500.0 + 300.0 + 240.0, total.total.scenario_eur)
        assertEquals(650.0 + 320.0 + 120.0, total.total.currentSituation_eur)
        assertEquals(true, total.total.changeIsFavourable)

        // Ticking the solar panels off leaves their costs out.
        assertEquals(0.0, costs(compared = true).total(emptyArray())!!.parts[2].amount.scenario_eur)
    }

    @Test
    fun withoutACurrentSituationOnlyTheScenarioIsGiven() {
        val total = costs(compared = false).total(solarPanels)!!

        total.parts.forEach { assertNull(it.amount.currentSituation_eur) }
        assertNull(total.total.currentSituation_eur)
        assertNull(total.total.changeIsFavourable)
    }

    @Test
    fun withoutConnectionCostsThereIsNoTotal() {
        assertNull(costs(compared = true, withConnection = false).total(solarPanels))
    }
}
